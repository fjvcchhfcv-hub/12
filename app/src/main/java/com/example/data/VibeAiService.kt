package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "VibeAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class VibeAiService {
    private val captionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy short title under 60 characters"),
            "caption" to Schema.string(description = "Engaging social media caption under 180 characters"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "3 to 6 relevant lowercase hashtags without the # symbol"
            ),
        )
    )

    private val toxicitySchema = Schema.obj(
        properties = mapOf(
            "flagged" to Schema.boolean(description = "True if comment is toxic, hateful, harassing, threatening, or abusive"),
            "reason" to Schema.string(description = "Brief friendly explanation if flagged, otherwise empty string"),
            "kinderSuggestion" to Schema.string(description = "A respectful rewrite if flagged, otherwise empty string"),
        )
    )

    private fun captionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = captionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun toxicityConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = toxicitySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryCaptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = captionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCaptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = captionConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryModerationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = toxicityConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModerationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = toxicityConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun suggestCaptionAndHashtags(
        bitmap: Bitmap?,
        topicHint: String,
        kind: String,
        languageCode: String,
    ): Result<CaptionSuggestion> {
        return try {
            val langInstruction = if (languageCode == "bn") {
                "Respond in natural Bangla (বাংলা) for title and caption, with clean English or Bangla hashtags."
            } else {
                "Respond in engaging, modern English suitable for a social video/photo platform."
            }
            val prompt = content {
                if (bitmap != null) {
                    image(bitmap)
                }
                text(
                    "You are writing copy for a Vibe $kind post. " +
                        "Topic hint: ${topicHint.ifBlank { "creative visual moment" }}. " +
                        "$langInstruction Return JSON matching the schema."
                )
            }
            val jsonStr = runWithFallback(primaryCaptionModel, fallbackCaptionModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (jsonStr.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response."))
            }
            val obj = JSONObject(jsonStr)
            val title = obj.optString("title", "Fresh Vibe")
            val caption = obj.optString("caption", "")
            val tagsArr = obj.optJSONArray("hashtags")
            val tags = buildList {
                if (tagsArr != null) {
                    for (i in 0 until tagsArr.length()) {
                        val t = tagsArr.optString(i).trim().removePrefix("#").lowercase()
                        if (t.isNotEmpty()) add(t)
                    }
                }
            }
            Result.success(CaptionSuggestion(title, caption, tags.take(8)))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Caption suggestion timed out", e)
            Result.failure(Exception("AI caption suggestion timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Caption suggestion failed", e)
            Result.failure(e)
        }
    }

    suspend fun checkCommentToxicity(commentText: String): Result<ToxicityResult> {
        return try {
            val promptText =
                "Analyze this social media comment for toxicity, hate speech, harassment, bullying, threats, or severe profanity. " +
                    "Constructive criticism or slang praise is NOT toxic. Comment: \"$commentText\""
            val jsonStr = runWithFallback(primaryModerationModel, fallbackModerationModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(promptText).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (jsonStr.isBlank()) {
                return Result.failure(IllegalStateException("Moderation returned an empty response."))
            }
            val obj = JSONObject(jsonStr)
            Result.success(
                ToxicityResult(
                    flagged = obj.optBoolean("flagged", false),
                    reason = obj.optString("reason", ""),
                    kinderSuggestion = obj.optString("kinderSuggestion", ""),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Toxicity check timed out", e)
            Result.failure(Exception("Moderation check timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Toxicity check failed", e)
            Result.failure(e)
        }
    }
}

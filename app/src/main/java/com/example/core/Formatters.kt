package com.example.core

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.R
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun formatCompactCount(count: Long): String {
    val safe = count.coerceAtLeast(0L)
    return when {
        safe >= 1_000_000L -> String.format(Locale.US, "%.1fM", safe / 1_000_000.0).removeSuffix(".0M")
            .let { if (it.endsWith("M")) it else "${it}M" }
        safe >= 1_000L -> {
            val v = safe / 1_000.0
            val formatted = String.format(Locale.US, "%.1f", v).removeSuffix(".0")
            "${formatted}K"
        }
        else -> safe.toString()
    }
}

fun formatRelativeTime(timestamp: Timestamp?, fallbackLabel: String = "Just now"): String {
    if (timestamp == null) return fallbackLabel
    val diffSec = ((System.currentTimeMillis() - timestamp.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "now"
        diffSec < 3600L -> "${diffSec / 60L}m"
        diffSec < 86400L -> "${diffSec / 3600L}h"
        diffSec < 604800L -> "${diffSec / 86400L}d"
        else -> SimpleDateFormat("MMM d", Locale.US).format(timestamp.toDate())
    }
}

fun currentDayKey(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

fun conversationIdFor(uidA: String, uidB: String): String =
    if (uidA <= uidB) "${uidA}_$uidB" else "${uidB}_$uidA"

fun followDocIdFor(followerUid: String, targetUid: String): String = "${followerUid}_$targetUid"

fun sanitizeDocId(raw: String): String =
    raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "item" }

fun mediaDrawableFor(mediaKey: String): Int = when (mediaKey) {
    "neon_city" -> R.drawable.img_post_neon_city
    "studio_music" -> R.drawable.img_post_studio_music
    "mountain_dusk" -> R.drawable.img_post_mountain_dusk
    "reel_stage_lights" -> R.drawable.img_reel_stage_lights
    else -> R.drawable.img_post_neon_city
}

fun avatarGradientFor(avatarKey: String): Brush = when (avatarKey) {
    "magenta" -> Brush.linearGradient(listOf(Color(0xFFE056FD), Color(0xFFFF4D8D)))
    "cyan" -> Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF6366F1)))
    "mint" -> Brush.linearGradient(listOf(Color(0xFF34D399), Color(0xFF06B6D4)))
    "amber" -> Brush.linearGradient(listOf(Color(0xFFFBBF24), Color(0xFFF97316)))
    "aurora" -> Brush.linearGradient(listOf(Color(0xFF9D5CFF), Color(0xFF38BDF8)))
    else -> Brush.linearGradient(listOf(Color(0xFF9D5CFF), Color(0xFFE056FD)))
}

fun parseHashtags(text: String): List<String> =
    Regex("#([a-zA-Z0-9_]+)").findAll(text)
        .map { it.groupValues[1].lowercase(Locale.US) }
        .distinct()
        .take(20)
        .toList()

fun parseMentions(text: String): List<String> =
    Regex("@([a-zA-Z0-9_.]+)").findAll(text)
        .map { it.groupValues[1].lowercase(Locale.US) }
        .distinct()
        .take(20)
        .toList()

fun deterministicViewsSeries(seed: String, totalViews: Long): List<Long> {
    val base = (totalViews / 14L).coerceAtLeast(18L)
    val hash = abs(seed.hashCode())
    return List(14) { idx ->
        val wave = 0.65 + ((hash + idx * 37) % 100) / 110.0
        val trend = 0.8 + (idx / 13.0) * 0.55
        (base * wave * trend).toLong().coerceAtLeast(5L)
    }
}

class ClientRateLimiter(private val cooldownMs: Long) {
    private var lastActionAt = 0L

    fun allow(): Boolean {
        val now = System.currentTimeMillis()
        return if (now - lastActionAt >= cooldownMs) {
            lastActionAt = now
            true
        } else {
            false
        }
    }

    fun remainingSeconds(): Int {
        val left = cooldownMs - (System.currentTimeMillis() - lastActionAt)
        return ((left + 999L) / 1000L).toInt().coerceAtLeast(1)
    }
}

package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.VibeText
import com.example.core.mediaDrawableFor
import com.example.ui.VibeUiState
import com.example.ui.components.VibeMediaVisual
import com.example.ui.theme.VibeMagenta
import com.example.ui.theme.VibeViolet

@Composable
fun CreateScreen(
    state: VibeUiState,
    strings: VibeText,
    onClearRemix: () -> Unit,
    onSuggestCaption: (Bitmap?, topicHint: String, kind: String) -> Unit,
    onPublish: (
        kind: String,
        title: String,
        caption: String,
        mediaKey: String,
        mediaUri: String,
        whoCanComment: String,
        contentWarning: String,
    ) -> Unit,
) {
    val context = LocalContext.current
    val remixSource = state.remixSourcePost
    var kind by remember(remixSource?.id) { mutableStateOf(if (remixSource != null) "reel" else "post") }
    var selectedMediaKey by remember { mutableStateOf("neon_city") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var title by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    var whoCanComment by remember { mutableStateOf("everyone") }
    var sensitiveEnabled by remember { mutableStateOf(false) }

    val mediaPresets = listOf(
        "neon_city" to "Neon City",
        "studio_music" to "Studio",
        "mountain_dusk" to "Alpine Dusk",
        "reel_stage_lights" to "Stage Lights",
    )

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedUri = uri
    }

    LaunchedEffect(state.lastCaptionSuggestion) {
        val sug = state.lastCaptionSuggestion ?: return@LaunchedEffect
        title = sug.title
        val tagLine = sug.hashtags.joinToString(" ") { "#$it" }
        caption = listOf(sug.caption, tagLine).filter { it.isNotBlank() }.joinToString("\n\n")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(strings.create, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            if (remixSource != null) {
                IconButton(onClick = onClearRemix) {
                    Icon(Icons.Filled.Close, contentDescription = "Cancel remix")
                }
            }
        }

        if (remixSource != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Icon(Icons.Filled.Repeat, null, tint = VibeMagenta, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${strings.remixOf} @${remixSource.authorHandle} · Side-by-side layout",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        // Kind selector
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("post" to "Post", "reel" to "Reel", "video" to "Video", "story" to "Story").forEach { (id, label) ->
                FilterChip(
                    selected = kind == id,
                    onClick = { kind = id },
                    label = { Text(label) },
                    modifier = Modifier.testTag("create_kind_$id")
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        // Preview (side-by-side if remixing!)
        if (remixSource != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(210.dp)) {
                Box(modifier = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(18.dp))) {
                    VibeMediaVisual(remixSource.mediaKey, remixSource.mediaUri, "Original", Modifier.fillMaxSize())
                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                    ) {
                        Text("@${remixSource.authorHandle}", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(18.dp)).border(1.5.dp, VibeViolet, RoundedCornerShape(18.dp))) {
                    VibeMediaVisual(selectedMediaKey, pickedUri?.toString().orEmpty(), "Your remix", Modifier.fillMaxSize())
                    Surface(
                        color = VibeViolet,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                    ) {
                        Text("You", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            ) {
                VibeMediaVisual(
                    mediaKey = selectedMediaKey,
                    mediaUri = pickedUri?.toString().orEmpty(),
                    contentDescription = "Selected media preview",
                    modifier = Modifier.fillMaxSize()
                )
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick media", color = Color.White)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(mediaPresets) { (key, label) ->
                val selected = pickedUri == null && selectedMediaKey == key
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            pickedUri = null
                            selectedMediaKey = key
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(
                            label,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        // Gemini AI Caption Suggestion button
        Button(
            onClick = {
                val bitmap = runCatching {
                    val uri = pickedUri
                    if (uri != null) {
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    } else {
                        BitmapFactory.decodeResource(context.resources, mediaDrawableFor(selectedMediaKey))
                    }
                }.getOrNull()?.let { src ->
                    val maxDim = 768
                    if (src.width > maxDim || src.height > maxDim) {
                        val scale = maxDim.toFloat() / maxOf(src.width, src.height)
                        Bitmap.createScaledBitmap(src, (src.width * scale).toInt().coerceAtLeast(1), (src.height * scale).toInt().coerceAtLeast(1), true)
                    } else src
                }
                onSuggestCaption(bitmap, title.ifBlank { caption.ifBlank { selectedMediaKey } }, kind)
            },
            enabled = !state.isAiBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Brush.horizontalGradient(listOf(VibeViolet, VibeMagenta)), RoundedCornerShape(14.dp))
                .testTag("ai_suggest_caption_btn")
        ) {
            if (state.isAiBusy) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Generating with Gemini...", color = Color.White)
            } else {
                Icon(Icons.Filled.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.suggestCaption, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }

        if (state.aiError != null) {
            Spacer(Modifier.height(8.dp))
            Text(state.aiError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        if (kind != "story") {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(100) },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_title_input")
            )
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = caption,
            onValueChange = { caption = it.take(800) },
            label = { Text("Caption, #hashtags & @mentions") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth().testTag("create_caption_input")
        )

        if (kind != "story") {
            Spacer(Modifier.height(12.dp))
            Text("Who can comment", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("everyone" to "Everyone", "followers" to "Followers", "nobody" to "Off").forEach { (id, label) ->
                    FilterChip(
                        selected = whoCanComment == id,
                        onClick = { whoCanComment = id },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Add content warning", style = MaterialTheme.typography.bodyMedium)
                    Text("Blurs media until viewers tap to reveal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = sensitiveEnabled, onCheckedChange = { sensitiveEnabled = it })
            }
        }

        if (state.isUploading) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { state.uploadProgress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
            )
        }

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                onPublish(
                    kind,
                    title,
                    caption,
                    selectedMediaKey,
                    pickedUri?.toString().orEmpty(),
                    whoCanComment,
                    if (sensitiveEnabled) "Sensitive content" else "",
                )
            },
            enabled = !state.isUploading && (caption.isNotBlank() || title.isNotBlank() || kind == "story"),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("create_publish_btn")
        ) {
            Text(strings.publish, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
    }
}

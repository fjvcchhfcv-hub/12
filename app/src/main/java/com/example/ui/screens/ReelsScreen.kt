package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.VibeText
import com.example.core.formatCompactCount
import com.example.data.Post
import com.example.ui.VibeUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VibeAvatar
import com.example.ui.components.VibeMediaVisual
import com.example.ui.theme.VibeMagenta
import com.example.ui.theme.VibeRose
import com.example.ui.theme.VibeViolet
import kotlinx.coroutines.delay

@Composable
fun ReelsScreen(
    state: VibeUiState,
    currentUserId: String,
    defaultMuted: Boolean,
    strings: VibeText,
    onAuthorClick: (String) -> Unit,
    onFollowClick: (Post) -> Unit,
    onLikeClick: (Post) -> Unit,
    onCommentClick: (Post) -> Unit,
    onSaveClick: (Post) -> Unit,
    onShareClick: (Post) -> Unit,
    onRemixClick: (Post) -> Unit,
    onRecordView: (Post) -> Unit,
) {
    val reels = remember(state.allPosts) {
        state.allPosts.filter { it.kind == "reel" }.ifEmpty { state.allPosts }
    }
    if (reels.isEmpty()) {
        EmptyStateView(
            icon = Icons.Filled.PlayArrow,
            title = "No reels yet",
            subtitle = "Tap + to create the very first vertical reel on Vibe.",
            modifier = Modifier.fillMaxSize().background(Color.Black)
        )
        return
    }

    val pagerState = rememberPagerState(pageCount = { reels.size })
    var muted by remember(defaultMuted) { mutableStateOf(defaultMuted) }

    LaunchedEffect(pagerState.currentPage, reels.size) {
        reels.getOrNull(pagerState.currentPage)?.let(onRecordView)
    }

    VerticalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize().background(Color.Black).testTag("reels_pager")
    ) { page ->
        val reel = reels[page]
        val isLiked = reel.id in state.likedPostIds
        val isSaved = reel.id in state.savedRecords.keys
        val isFollowing = reel.authorId in state.followingIds
        var paused by remember(reel.id) { mutableStateOf(false) }
        var showHeartBurst by remember(reel.id) { mutableStateOf(false) }
        var progress by remember(reel.id) { mutableStateOf(0f) }

        val heartScale by animateFloatAsState(
            targetValue = if (showHeartBurst) 1.25f else 0.3f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "heartBurst"
        )

        LaunchedEffect(paused, pagerState.currentPage, page) {
            if (pagerState.currentPage != page) return@LaunchedEffect
            while (!paused) {
                delay(120L)
                progress = if (progress >= 1f) 0f else (progress + 0.008f).coerceAtMost(1f)
            }
        }

        LaunchedEffect(showHeartBurst) {
            if (showHeartBurst) {
                delay(650L)
                showHeartBurst = false
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(reel.id) {
                    detectTapGestures(
                        onTap = { paused = !paused },
                        onDoubleTap = {
                            if (!isLiked) onLikeClick(reel)
                            showHeartBurst = true
                        }
                    )
                }
        ) {
            VibeMediaVisual(
                mediaKey = reel.mediaKey,
                mediaUri = reel.mediaUri,
                contentDescription = reel.title.ifBlank { reel.caption },
                modifier = Modifier.fillMaxSize()
            )
            // Legibility scrims
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.48f),
                            0.35f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.85f)
                        )
                    )
            )

            // Top bar: Reels title + Mute toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    strings.reels,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = { muted = !muted },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f))
                ) {
                    Icon(
                        imageVector = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (muted) "Unmute" else "Mute",
                        tint = Color.White
                    )
                }
            }

            // Center Pause indicator & Double-tap heart burst
            AnimatedVisibility(
                visible = paused && !showHeartBurst,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(68.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Filled.Pause, contentDescription = "Paused", tint = Color.White, modifier = Modifier.size(36.dp))
                }
            }

            AnimatedVisibility(
                visible = showHeartBurst,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = VibeMagenta,
                    modifier = Modifier.size(96.dp).scale(heartScale)
                )
            }

            // Right-side action rail
            val displayLikes = reel.likesCount + if (isLiked && reel.id.startsWith("demo_")) 1L else 0L
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 52.dp)
            ) {
                ReelRailAction(
                    icon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    label = formatCompactCount(displayLikes),
                    tint = if (isLiked) VibeRose else Color.White,
                    onClick = { onLikeClick(reel) }
                )
                ReelRailAction(
                    icon = Icons.Filled.ChatBubble,
                    label = formatCompactCount(reel.commentsCount),
                    tint = Color.White,
                    onClick = { onCommentClick(reel) }
                )
                ReelRailAction(
                    icon = Icons.Filled.Share,
                    label = formatCompactCount(reel.sharesCount),
                    tint = Color.White,
                    onClick = { onShareClick(reel) }
                )
                ReelRailAction(
                    icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    label = if (isSaved) strings.saved else strings.save,
                    tint = if (isSaved) VibeViolet else Color.White,
                    onClick = { onSaveClick(reel) }
                )
                ReelRailAction(
                    icon = Icons.Filled.Repeat,
                    label = strings.remix,
                    tint = VibeMagenta,
                    onClick = { onRemixClick(reel) }
                )
            }

            // Bottom metadata: creator, remix badge, caption, audio, views, progress bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 84.dp, bottom = 18.dp)
            ) {
                if (reel.remixOfHandle.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Repeat, null, tint = VibeMagenta, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${strings.remixOf} @${reel.remixOfHandle}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onAuthorClick(reel.authorId) }
                ) {
                    VibeAvatar(name = reel.authorName, avatarKey = reel.authorAvatarKey, size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("@${reel.authorHandle}", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (reel.authorVerified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedBadge()
                    }
                    if (reel.authorId != currentUserId) {
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            color = if (isFollowing) Color.White.copy(alpha = 0.2f) else VibeViolet,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.clickable { onFollowClick(reel) }
                        ) {
                            Text(
                                text = if (isFollowing) strings.followingBtn else strings.follow,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = reel.caption,
                    color = Color.White.copy(alpha = 0.94f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.GraphicEq, null, tint = VibeViolet, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = reel.audioLabel.ifBlank { "Original Audio" },
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${formatCompactCount(reel.viewsCount)} ${strings.views}",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            // Progress bar hugging bottom edge
            LinearProgressIndicator(
                progress = { progress },
                color = VibeViolet,
                trackColor = Color.White.copy(alpha = 0.24f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }
    }
}

@Composable
private fun ReelRailAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .size(width = 56.dp, height = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
}

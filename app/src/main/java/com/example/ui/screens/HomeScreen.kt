package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.VibeText
import com.example.data.Post
import com.example.data.StoryItem
import com.example.data.VibeTab
import com.example.ui.VibeUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FeedPostCard
import com.example.ui.components.SkeletonPostCard
import com.example.ui.components.VibeAvatar
import com.example.ui.components.VibeMediaVisual
import com.example.ui.theme.VibeCyan
import com.example.ui.theme.VibeMagenta
import com.example.ui.theme.VibeRose
import com.example.ui.theme.VibeViolet
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: VibeUiState,
    currentUserId: String,
    seenStoryIds: Set<String>,
    hiddenPostIds: Set<String>,
    strings: VibeText,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onSetFeedMode: (String) -> Unit,
    onStoryClick: (StoryItem) -> Unit,
    onAddStoryClick: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onFollowClick: (Post) -> Unit,
    onLikeClick: (Post) -> Unit,
    onCommentClick: (Post) -> Unit,
    onSaveClick: (Post) -> Unit,
    onShareClick: (Post) -> Unit,
    onRemixClick: (Post) -> Unit,
    onInsightsClick: (Post) -> Unit,
    onHidePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
) {
    val posts = remember(state.allPosts, state.feedMode, state.followingIds, hiddenPostIds) {
        val visible = state.allPosts.filter { it.id !in hiddenPostIds && it.kind != "reel" }
        val filtered = if (state.feedMode == "following") {
            visible.filter { it.authorId in state.followingIds || it.authorId == currentUserId }
        } else visible
        filtered.ifEmpty { if (state.feedMode == "explore") state.allPosts.filter { it.id !in hiddenPostIds } else emptyList() }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Top Brand Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp)
        ) {
            Text(
                text = "Vibe",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .padding(start = 6.dp, top = 4.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(VibeViolet, VibeMagenta)))
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("home_search_btn")) {
                Icon(Icons.Filled.Search, contentDescription = strings.searchHint)
            }
            IconButton(onClick = onOpenNotifications, modifier = Modifier.testTag("home_notif_btn")) {
                Box {
                    Icon(Icons.Filled.Notifications, contentDescription = strings.notifications)
                    if (state.unreadNotificationsCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(VibeRose)
                        )
                    }
                }
            }
        }

        // Following / Explore segmented pill
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            ModePill(
                label = strings.explore,
                selected = state.feedMode == "explore",
                tag = "feed_explore_pill",
                onClick = { onSetFeedMode("explore") }
            )
            ModePill(
                label = strings.following,
                selected = state.feedMode == "following",
                tag = "feed_following_pill",
                onClick = { onSetFeedMode("following") }
            )
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Stories Bar
                item(key = "stories_bar") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item(key = "your_story") {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(70.dp)
                                    .clickable { onAddStoryClick() }
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    VibeAvatar(
                                        name = state.myProfile?.displayName ?: "You",
                                        avatarKey = state.myProfile?.avatarKey ?: "violet",
                                        size = 56.dp,
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Add story", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    strings.yourStory,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        items(state.allStories, key = { it.id }) { story ->
                            val seen = story.id in seenStoryIds
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(70.dp)
                                    .clickable { onStoryClick(story) }
                            ) {
                                VibeAvatar(
                                    name = story.authorName,
                                    avatarKey = story.authorAvatarKey,
                                    size = 56.dp,
                                    ringGradient = if (!seen) Brush.linearGradient(listOf(VibeViolet, VibeMagenta, VibeCyan)) else null,
                                    seenRing = seen
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    story.authorName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (seen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (state.feedError != null) {
                    item(key = "feed_error_banner") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                state.feedError,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                if (state.isRefreshing) {
                    items(2) { SkeletonPostCard() }
                } else if (posts.isEmpty()) {
                    item(key = "empty_feed") {
                        EmptyStateView(
                            icon = Icons.Filled.Explore,
                            title = strings.emptyFeedTitle,
                            subtitle = strings.emptyFeedTip,
                            modifier = Modifier.padding(top = 48.dp)
                        )
                    }
                } else {
                    items(posts, key = { it.id }) { post ->
                        FeedPostCard(
                            post = post,
                            isOwner = post.authorId == currentUserId,
                            isLiked = post.id in state.likedPostIds,
                            isSaved = post.id in state.savedRecords.keys,
                            isFollowing = post.authorId in state.followingIds,
                            hideViewCounts = state.myProfile?.hideViewCounts ?: false,
                            strings = strings,
                            onAuthorClick = { onAuthorClick(post.authorId) },
                            onFollowClick = { onFollowClick(post) },
                            onLikeClick = { onLikeClick(post) },
                            onCommentClick = { onCommentClick(post) },
                            onSaveClick = { onSaveClick(post) },
                            onShareClick = { onShareClick(post) },
                            onRemixClick = { onRemixClick(post) },
                            onInsightsClick = { onInsightsClick(post) },
                            onHideClick = { onHidePost(post) },
                            onReportClick = { onReportPost(post) },
                            onDeleteClick = { onDeletePost(post) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModePill(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .height(38.dp)
            .testTag(tag)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun StoryViewerDialog(
    stories: List<StoryItem>,
    initialStory: StoryItem,
    currentUserId: String,
    strings: VibeText,
    onDismiss: () -> Unit,
    onReply: (StoryItem, String) -> Unit,
) {
    var index by remember { mutableStateOf(stories.indexOfFirst { it.id == initialStory.id }.coerceAtLeast(0)) }
    val story = stories.getOrNull(index) ?: initialStory
    var progress by remember(index) { mutableStateOf(0f) }
    var replyText by remember { mutableStateOf("") }

    LaunchedEffect(index) {
        progress = 0f
        while (progress < 1f) {
            delay(60L)
            progress = (progress + 0.012f).coerceAtMost(1f)
        }
        if (index < stories.lastIndex) index++ else onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            VibeMediaVisual(
                mediaKey = story.mediaKey,
                contentDescription = story.caption,
                modifier = Modifier.fillMaxSize()
            )
            // Left/Right tap zones
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxSize().clickable { if (index > 0) index-- })
                Box(modifier = Modifier.weight(1f).fillMaxSize().clickable { if (index < stories.lastIndex) index++ else onDismiss() })
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.65f), 0.3f to Color.Transparent, 0.72f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f)))
            )

            // Top progress + author
            Column(modifier = Modifier.fillMaxWidth().padding(top = 42.dp, start = 14.dp, end = 14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    stories.forEachIndexed { idx, _ ->
                        val p = when {
                            idx < index -> 1f
                            idx == index -> progress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { p },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VibeAvatar(name = story.authorName, avatarKey = story.authorAvatarKey, size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(story.authorName, color = Color.White, style = MaterialTheme.typography.titleSmall)
                        Text("@${story.authorHandle}", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = strings.cancel, tint = Color.White)
                    }
                }
            }

            // Bottom caption + reply or owner viewers count
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 28.dp)
            ) {
                if (story.caption.isNotBlank()) {
                    Text(story.caption, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                }
                if (story.authorId == currentUserId) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Visibility, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${story.viewerCount} viewers", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            placeholder = { Text("Reply to @${story.authorHandle}...", color = Color.White.copy(alpha = 0.65f)) },
                            singleLine = true,
                            shape = RoundedCornerShape(999.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White.copy(alpha = 0.7f),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (replyText.isNotBlank()) {
                                    onReply(story, replyText)
                                    replyText = ""
                                }
                            },
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(VibeViolet)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Reply", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

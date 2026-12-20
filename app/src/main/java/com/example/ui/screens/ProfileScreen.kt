package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.VibeText
import com.example.core.avatarGradientFor
import com.example.core.formatCompactCount
import com.example.data.Post
import com.example.data.UserProfile
import com.example.ui.VibeUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VibeAvatar
import com.example.ui.components.VibeMediaVisual
import com.example.ui.theme.VibeCyan
import com.example.ui.theme.VibeMagenta
import com.example.ui.theme.VibeViolet

@Composable
fun ProfileScreen(
    state: VibeUiState,
    profileUser: UserProfile,
    isSelf: Boolean,
    strings: VibeText,
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onEditProfile: (displayName: String, username: String, bio: String, link: String, avatarKey: String) -> Unit,
    onFollowClick: () -> Unit,
    onMessageClick: () -> Unit,
    onBlockClick: () -> Unit,
    onOpenInsights: (Post) -> Unit,
    onOpenComments: (Post) -> Unit,
) {
    if (!isSelf && onBack != null) {
        BackHandler { onBack() }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }

    val targetUid = profileUser.userId.ifBlank { profileUser.id }
    val userPosts = remember(state.allPosts, targetUid) {
        state.allPosts.filter { it.authorId == targetUid }
    }
    val userReels = remember(userPosts) { userPosts.filter { it.kind == "reel" } }
    val savedPosts = remember(state.allPosts, state.savedRecords) {
        state.allPosts.filter { it.id in state.savedRecords.keys }
    }
    val taggedPosts = remember(state.allPosts, profileUser.username) {
        state.allPosts.filter { it.mentions.any { m -> m.equals(profileUser.username, true) } }
    }

    val displayed = when (selectedTab) {
        1 -> userReels
        2 -> if (isSelf) savedPosts else emptyList()
        3 -> taggedPosts
        else -> userPosts
    }
    val isFollowing = targetUid in state.followingIds

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Top Header Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (onBack != null && !isSelf) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Text(
                "@${profileUser.username}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isSelf) {
                IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("open_settings_btn")) {
                    Icon(Icons.Filled.Settings, contentDescription = strings.settings)
                }
            } else {
                IconButton(onClick = onBlockClick) {
                    Icon(Icons.Filled.Block, contentDescription = strings.block, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(3) }) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VibeAvatar(
                            name = profileUser.displayName,
                            avatarKey = profileUser.avatarKey,
                            size = 72.dp,
                            ringGradient = Brush.linearGradient(listOf(VibeViolet, VibeMagenta, VibeCyan))
                        )
                        Spacer(Modifier.width(18.dp))
                        Row(horizontalArrangement = Arrangement.SpaceAround, modifier = Modifier.weight(1f)) {
                            ProfileStat(formatCompactCount(userPosts.size.toLong().coerceAtLeast(profileUser.postsCount)), strings.postsTab)
                            ProfileStat(formatCompactCount(profileUser.followersCount), strings.followersCap)
                            ProfileStat(formatCompactCount(profileUser.followingCount), strings.following)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(profileUser.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (profileUser.verified) {
                            Spacer(Modifier.width(5.dp))
                            VerifiedBadge()
                        }
                    }
                    if (profileUser.bio.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(profileUser.bio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (profileUser.link.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Link, null, tint = VibeCyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(profileUser.link, style = MaterialTheme.typography.labelSmall, color = VibeCyan)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        if (isSelf) {
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("edit_profile_btn")
                            ) { Text(strings.editProfile) }
                            Button(
                                onClick = onOpenSettings,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text(strings.settings) }
                        } else {
                            Button(
                                onClick = onFollowClick,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (isFollowing) strings.followingBtn else strings.follow) }
                            OutlinedButton(
                                onClick = onMessageClick,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text(strings.message) }
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    val tabs = listOf(
                        Icons.Filled.GridOn to strings.postsTab,
                        Icons.Filled.PlayCircle to strings.reelsTab,
                        Icons.Filled.Bookmark to strings.savedTab,
                        Icons.Filled.Tag to strings.taggedTab,
                    )
                    TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent) {
                        tabs.forEachIndexed { idx, (icon, label) ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp)) },
                            )
                        }
                    }
                }
            }

            if (displayed.isEmpty()) {
                item(span = { GridItemSpan(3) }) {
                    EmptyStateView(
                        icon = Icons.Filled.GridOn,
                        title = "Nothing in this tab",
                        subtitle = if (isSelf) "Create a post, reel, or save favorites to build your grid." else "No items to show yet."
                    )
                }
            } else {
                items(displayed, key = { "${selectedTab}_${it.id}" }) { post ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(0.82f)
                            .clickable {
                                if (isSelf) onOpenInsights(post) else onOpenComments(post)
                            }
                    ) {
                        VibeMediaVisual(post.mediaKey, post.mediaUri, post.title, Modifier.fillMaxSize())
                        if (post.kind == "reel" || post.kind == "video") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                Text(formatCompactCount(post.viewsCount), color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        val avatarKeys = listOf("violet", "magenta", "cyan", "mint", "amber", "aurora")
        var name by remember { mutableStateOf(profileUser.displayName) }
        var handle by remember { mutableStateOf(profileUser.username) }
        var bio by remember { mutableStateOf(profileUser.bio) }
        var link by remember { mutableStateOf(profileUser.link) }
        var avatar by remember { mutableStateOf(profileUser.avatarKey) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(strings.editProfile) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        avatarKeys.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(avatarGradientFor(key))
                                    .border(if (key == avatar) 2.dp else 0.dp, Color.White, CircleShape)
                                    .clickable { avatar = key }
                            )
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.displayName) }, singleLine = true)
                    OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text(strings.username) }, singleLine = true)
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, maxLines = 2)
                    OutlinedTextField(value = link, onValueChange = { link = it }, label = { Text("Link") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showEditDialog = false
                    onEditProfile(name, handle, bio, link, avatar)
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ProfileStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

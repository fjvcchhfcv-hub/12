package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.VibeText
import com.example.core.formatCompactCount
import com.example.data.Post
import com.example.ui.VibeUiState
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VibeAvatar
import com.example.ui.components.VibeMediaVisual

@Composable
fun SearchExploreScreen(
    state: VibeUiState,
    recentSearches: List<String>,
    strings: VibeText,
    onBack: () -> Unit,
    onRecordSearch: (String) -> Unit,
    onClearRecent: () -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenPost: (Post) -> Unit,
) {
    BackHandler { onBack() }
    var query by remember { mutableStateOf("") }
    val clean = query.trim().removePrefix("#").removePrefix("@")

    val matchedUsers = remember(clean, state.allCreators) {
        if (clean.isBlank()) state.allCreators.take(5)
        else state.allCreators.filter {
            it.username.contains(clean, true) || it.displayName.contains(clean, true)
        }
    }
    val matchedPosts = remember(clean, state.allPosts) {
        if (clean.isBlank()) state.allPosts.sortedByDescending { it.viewsCount }
        else state.allPosts.filter {
            it.caption.contains(clean, true) ||
                it.title.contains(clean, true) ||
                it.hashtags.any { tag -> tag.contains(clean, true) }
        }
    }
    val trendingTags = remember(state.allPosts) {
        state.allPosts.flatMap { it.hashtags }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }.take(8)
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchHint) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1f).padding(end = 10.dp).testTag("search_input")
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (recentSearches.isNotEmpty() && query.isBlank()) {
                item(span = { GridItemSpan(3) }) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Recent", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = onClearRecent) { Text("Clear") }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recentSearches) { item ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.clickable { query = item }
                                ) {
                                    Text(item, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (trendingTags.isNotEmpty()) {
                item(span = { GridItemSpan(3) }) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(trendingTags) { tag ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.clickable {
                                    query = "#$tag"
                                    onRecordSearch("#$tag")
                                }
                            ) {
                                Text(
                                    "#$tag",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (matchedUsers.isNotEmpty()) {
                item(span = { GridItemSpan(3) }) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Text("Creators", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        matchedUsers.forEach { user ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (query.isNotBlank()) onRecordSearch(query)
                                        onOpenUser(user.userId.ifBlank { user.id })
                                    }
                                    .padding(vertical = 8.dp)
                            ) {
                                VibeAvatar(name = user.displayName, avatarKey = user.avatarKey, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                        if (user.verified) {
                                            Spacer(Modifier.width(4.dp))
                                            VerifiedBadge()
                                        }
                                    }
                                    Text("@${user.username} · ${formatCompactCount(user.followersCount)} ${strings.followers}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Trending posts", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }

            items(matchedPosts, key = { "exp_${it.id}" }) { post ->
                Box(
                    modifier = Modifier
                        .aspectRatio(0.84f)
                        .clickable {
                            if (query.isNotBlank()) onRecordSearch(query)
                            onOpenPost(post)
                        }
                ) {
                    VibeMediaVisual(post.mediaKey, post.mediaUri, post.title, Modifier.fillMaxSize())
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

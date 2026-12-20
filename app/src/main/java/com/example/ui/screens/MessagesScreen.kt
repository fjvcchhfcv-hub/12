package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.VibeText
import com.example.core.formatRelativeTime
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.UserProfile
import com.example.ui.VibeUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VibeAvatar
import com.example.ui.components.VibeMediaVisual
import com.example.ui.theme.VibeCyan
import com.example.ui.theme.VibeRose

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MessagesScreen(
    state: VibeUiState,
    currentUserId: String,
    strings: VibeText,
    onOpenConversation: (Conversation) -> Unit,
    onStartChatWith: (UserProfile) -> Unit,
    onCloseChat: () -> Unit,
    onSendMessage: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
) {
    val activePeer = state.activeChatPeer
    if (activePeer != null && state.activeConversationId != null) {
        BackHandler { onCloseChat() }
        ChatThreadScreen(
            peer = activePeer,
            messages = state.activeMessages,
            currentUserId = currentUserId,
            strings = strings,
            onBack = onCloseChat,
            onSend = onSendMessage,
            onDelete = onDeleteMessage
        )
        return
    }

    var showNewChatSheet by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(strings.messages, style = MaterialTheme.typography.headlineMedium)
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { showNewChatSheet = true }
                    .testTag("new_chat_button")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                    Text(strings.newMessage, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Quick creators carousel
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.allCreators.filter { it.userId != currentUserId }.take(8), key = { it.userId.ifBlank { it.id } }) { peer ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(64.dp).clickable { onStartChatWith(peer) }
                ) {
                    VibeAvatar(name = peer.displayName, avatarKey = peer.avatarKey, size = 48.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(peer.username, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(top = 8.dp))

        if (state.conversations.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.ChatBubbleOutline,
                title = strings.messages,
                subtitle = strings.emptyMessages,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.conversations, key = { it.id }) { conv ->
                    val unread = conv.unreadCountFor(currentUserId)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenConversation(conv) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        VibeAvatar(name = conv.peerName(currentUserId), avatarKey = conv.peerAvatarKey(currentUserId), size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(conv.peerName(currentUserId), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                conv.lastMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (unread > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatRelativeTime(conv.updatedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (unread > 0) {
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(20.dp).clip(CircleShape).background(VibeRose)
                                ) {
                                    Text("$unread", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewChatSheet) {
        var filter by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showNewChatSheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
                Text(strings.newMessage, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text(strings.searchHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                val matches = state.allCreators.filter {
                    it.userId != currentUserId &&
                        (filter.isBlank() || it.username.contains(filter, true) || it.displayName.contains(filter, true))
                }
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(matches, key = { it.userId.ifBlank { it.id } }) { peer ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showNewChatSheet = false
                                    onStartChatWith(peer)
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            VibeAvatar(name = peer.displayName, avatarKey = peer.avatarKey, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(peer.displayName, style = MaterialTheme.typography.titleSmall)
                                Text("@${peer.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ChatThreadScreen(
    peer: UserProfile,
    messages: List<ChatMessage>,
    currentUserId: String,
    strings: VibeText,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ChatMessage?>(null) }
    val quickEmojis = listOf("🔥", "💜", "😂", "👏", "✨", "🎵")

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            VibeAvatar(name = peer.displayName, avatarKey = peer.avatarKey, size = 38.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(peer.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("@${peer.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.ChatBubbleOutline,
                        title = "Say hi to @${peer.username}",
                        subtitle = "Messages sync in real time with Firebase Firestore."
                    )
                }
            }
            items(messages, key = { it.id.ifBlank { it.text.hashCode().toString() } }) { msg ->
                val mine = msg.senderId == currentUserId
                Row(
                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (mine) 18.dp else 4.dp,
                            bottomEnd = if (mine) 4.dp else 18.dp
                        ),
                        modifier = Modifier
                            .widthIn(max = 270.dp)
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { if (mine) deleteTarget = msg }
                            )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (msg.kind == "post_share" && msg.sharedPostMediaKey.isNotBlank()) {
                                VibeMediaVisual(
                                    mediaKey = msg.sharedPostMediaKey,
                                    contentDescription = msg.sharedPostCaption,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(
                                text = msg.text,
                                color = if (mine) Color.White else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = formatRelativeTime(msg.createdAt),
                                    color = if (mine) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                                if (mine) {
                                    Spacer(Modifier.width(4.dp))
                                    val seenByPeer = msg.seenBy.size > 1
                                    Icon(
                                        Icons.Filled.DoneAll,
                                        contentDescription = if (seenByPeer) strings.seen else "Sent",
                                        tint = if (seenByPeer) VibeCyan else Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick emoji bar
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(quickEmojis) { emoji ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.height(36.dp).clickable { draft += emoji }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(emoji, fontSize = 16.sp)
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(strings.typeMessage) },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1f).testTag("chat_message_input")
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val t = draft.trim()
                    if (t.isNotEmpty()) {
                        onSend(t)
                        draft = ""
                    }
                },
                enabled = draft.isNotBlank(),
                modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
            }
        }
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("${strings.delete} message?") },
            confirmButton = {
                TextButton(onClick = {
                    val id = deleteTarget?.id.orEmpty()
                    deleteTarget = null
                    if (id.isNotBlank()) onDelete(id)
                }) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(strings.cancel) } }
        )
    }
}

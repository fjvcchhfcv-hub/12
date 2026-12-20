package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.VibeText
import com.example.core.formatRelativeTime
import com.example.data.AppNotification
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.VibeCyan
import com.example.ui.theme.VibeMagenta
import com.example.ui.theme.VibeRose
import com.example.ui.theme.VibeViolet

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    strings: VibeText,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onOpenActor: (String) -> Unit,
) {
    BackHandler { onBack() }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(strings.notifications, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (notifications.any { !it.read }) {
                TextButton(onClick = onMarkAllRead) { Text(strings.markAllRead) }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (notifications.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.NotificationsNone,
                title = strings.notifications,
                subtitle = strings.emptyNotifications,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(notifications, key = { it.id.ifBlank { it.previewText.hashCode().toString() } }) { notif ->
                    val (icon, tint) = when (notif.kind) {
                        "like" -> Icons.Filled.Favorite to VibeRose
                        "comment" -> Icons.Filled.ChatBubble to VibeCyan
                        "follow" -> Icons.Filled.PersonAdd to VibeViolet
                        "mention" -> Icons.Filled.AlternateEmail to VibeCyan
                        "remix" -> Icons.Filled.Repeat to VibeMagenta
                        else -> Icons.Filled.ChatBubble to VibeViolet
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (!notif.read) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent)
                            .clickable { onOpenActor(notif.actorUid) }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f))
                        ) {
                            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "@${notif.actorHandle} ${notif.previewText}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (!notif.read) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(formatRelativeTime(notif.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!notif.read) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(VibeViolet))
                        }
                    }
                }
            }
        }
    }
}

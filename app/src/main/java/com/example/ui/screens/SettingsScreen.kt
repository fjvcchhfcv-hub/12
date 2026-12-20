package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.VibeText
import com.example.data.LocalPrefsSnapshot
import com.example.data.UserProfile
import com.example.ui.VibeUiState

@Composable
fun SettingsScreen(
    state: VibeUiState,
    prefs: LocalPrefsSnapshot,
    strings: VibeText,
    onBack: () -> Unit,
    onSetTheme: (String) -> Unit,
    onSetLanguage: (String) -> Unit,
    onTogglePrivacy: (String, Any) -> Unit,
    onToggleNotif: (String, Boolean) -> Unit,
    onUpdatePlayback: (autoplay: Boolean?, wifiOnly: Boolean?, dataSaver: Boolean?, defaultMuted: Boolean?, quality: String?) -> Unit,
    onUnblock: (UserProfile) -> Unit,
    onUnmute: (UserProfile) -> Unit,
    onAddCollection: (String) -> Unit,
    onClearHistory: () -> Unit,
    onLogOut: () -> Unit,
    onLogOutAllDevices: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    BackHandler { onBack() }
    val profile = state.myProfile ?: UserProfile()
    val priv = state.privateSettings
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showAddCollection by remember { mutableStateOf(false) }
    var newCollectionName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(strings.settings, style = MaterialTheme.typography.titleLarge)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Appearance
            SettingsSection(strings.theme) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("dark" to strings.darkTheme, "light" to strings.lightTheme, "system" to strings.systemTheme).forEach { (id, label) ->
                        FilterChip(
                            selected = prefs.themeMode == id,
                            onClick = { onSetTheme(id) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("theme_$id")
                        )
                    }
                }
            }

            // Language (English / বাংলা)
            SettingsSection(strings.language) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.languageCode == "en",
                        onClick = { onSetLanguage("en") },
                        label = { Text("English") },
                        modifier = Modifier.testTag("lang_en")
                    )
                    FilterChip(
                        selected = prefs.languageCode == "bn",
                        onClick = { onSetLanguage("bn") },
                        label = { Text("বাংলা (Bangla)") },
                        modifier = Modifier.testTag("lang_bn")
                    )
                }
            }

            // Privacy & Safety
            SettingsSection(strings.privacy) {
                ToggleRow(strings.privateAccount, profile.accountPrivate) {
                    onTogglePrivacy("accountPrivate", it)
                }
                ToggleRow("Show activity status", profile.showActivityStatus) {
                    onTogglePrivacy("showActivityStatus", it)
                }
                ToggleRow("Hide view counts", profile.hideViewCounts) {
                    onTogglePrivacy("hideViewCounts", it)
                }
                Text("Who can message me", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("everyone", "followers", "nobody").forEach { opt ->
                        FilterChip(
                            selected = profile.whoCanMessage == opt,
                            onClick = { onTogglePrivacy("whoCanMessage", opt) },
                            label = { Text(opt.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }

            // Notifications
            SettingsSection(strings.notifications) {
                ToggleRow("Likes", priv.notifLikes) { onToggleNotif("notifLikes", it) }
                ToggleRow("Comments", priv.notifComments) { onToggleNotif("notifComments", it) }
                ToggleRow("Follows", priv.notifFollows) { onToggleNotif("notifFollows", it) }
                ToggleRow("Mentions", priv.notifMentions) { onToggleNotif("notifMentions", it) }
                ToggleRow("Remixes", priv.notifRemixes) { onToggleNotif("notifRemixes", it) }
                ToggleRow("Messages", priv.notifMessages) { onToggleNotif("notifMessages", it) }
            }

            // Playback
            SettingsSection(strings.playback) {
                ToggleRow(strings.autoplay, prefs.autoplayEnabled) { onUpdatePlayback(it, null, null, null, null) }
                ToggleRow(strings.wifiOnly, prefs.autoplayWifiOnly) { onUpdatePlayback(null, it, null, null, null) }
                ToggleRow(strings.dataSaver, prefs.dataSaverEnabled) { onUpdatePlayback(null, null, it, null, null) }
                ToggleRow(strings.defaultMuted, prefs.defaultMuted) { onUpdatePlayback(null, null, null, it, null) }
                Text("Video quality", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("auto", "1080p", "720p", "480p").forEach { q ->
                        FilterChip(
                            selected = prefs.videoQuality == q,
                            onClick = { onUpdatePlayback(null, null, null, null, q) },
                            label = { Text(q.uppercase()) }
                        )
                    }
                }
            }

            // Blocked & Muted
            SettingsSection("${strings.blockedUsers} & ${strings.mutedUsers}") {
                if (state.blockedUsers.isEmpty() && state.mutedUsers.isEmpty()) {
                    Text("No blocked or muted users.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.blockedUsers.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("@${entry.username} (Blocked)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            onUnblock(UserProfile(id = entry.targetUid, userId = entry.targetUid, username = entry.username, displayName = entry.displayName))
                        }) { Text("Unblock") }
                    }
                }
                state.mutedUsers.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("@${entry.username} (Muted)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            onUnmute(UserProfile(id = entry.targetUid, userId = entry.targetUid, username = entry.username, displayName = entry.displayName))
                        }) { Text("Unmute") }
                    }
                }
            }

            // Saved Collections & Activity
            SettingsSection(strings.activity) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("${strings.savedCollections}: ${prefs.savedCollections.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { showAddCollection = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add collection")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("${strings.watchHistory}: ${state.watchHistory.size} items", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearHistory, enabled = state.watchHistory.isNotEmpty()) {
                        Text(strings.clearHistory)
                    }
                }
            }

            // Help, Terms & About
            SettingsSection(strings.about) {
                Text(
                    "Vibe v1.0.0 · Native Android Edition",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { showTermsDialog = true }) {
                    Text(strings.termsPrivacy)
                }
            }

            // Account Actions
            SettingsSection("Account") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onLogOut() }.padding(vertical = 8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, null, tint = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(12.dp))
                    Text(strings.logOut, style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onLogOutAllDevices() }.padding(vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.Devices, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(strings.logOutAllDevices, style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { showDeleteConfirm = true }.padding(vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(12.dp))
                    Text(strings.deleteAccount, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddCollection) {
        AlertDialog(
            onDismissRequest = { showAddCollection = false },
            title = { Text("New collection") },
            text = {
                OutlinedTextField(
                    value = newCollectionName,
                    onValueChange = { newCollectionName = it },
                    label = { Text("Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val name = newCollectionName.trim()
                    showAddCollection = false
                    newCollectionName = ""
                    if (name.isNotEmpty()) onAddCollection(name)
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAddCollection = false }) { Text(strings.cancel) } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("${strings.deleteAccount}?") },
            text = { Text("This deletes your Vibe profile and private settings from Firestore and signs you out. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(strings.delete) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancel) } }
        )
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text(strings.termsPrivacy) },
            text = {
                Text(
                    "Your public profile, posts, and stories are visible based on your privacy settings. " +
                        "Messages are strictly isolated to conversation participants via Firestore Security Rules. " +
                        "Email and playback preferences stay inside your private owner-only settings document.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { TextButton(onClick = { showTermsDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.core.vibeStringsFor
import com.example.data.Post
import com.example.data.UserProfile
import com.example.data.VibeAiService
import com.example.data.VibePreferences
import com.example.data.VibeRepository
import com.example.data.VibeTab
import com.example.data.signOutUser
import com.example.ui.VibeViewModel
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.InsightsBottomSheet
import com.example.ui.components.ReportDialog
import com.example.ui.components.ShareBottomSheet
import com.example.ui.components.VibeBottomBar
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingProfileScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.SearchExploreScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoryViewerDialog
import com.example.ui.theme.VibeTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            VibeRootApp()
        }
    }
}

@Composable
private fun VibeRootApp() {
    val context = LocalContext.current
    val prefs = remember { VibePreferences(context.applicationContext) }
    val localPrefs by prefs.snapshotFlow.collectAsStateWithLifecycle(initialValue = com.example.data.LocalPrefsSnapshot())
    val strings = remember(localPrefs.languageCode) { vibeStringsFor(localPrefs.languageCode) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    VibeTheme(
        themeMode = localPrefs.themeMode,
        isBengali = localPrefs.languageCode == "bn"
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    strings = strings,
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                )
            } else {
                key(user.uid) {
                    AuthenticatedVibeApp(
                        currentUserId = user.uid,
                        email = user.email.orEmpty(),
                        displayName = user.displayName.orEmpty(),
                        strings = strings,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedVibeApp(
    currentUserId: String,
    email: String,
    displayName: String,
    strings: com.example.core.VibeText,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: VibeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                VibeViewModel(
                    repository = VibeRepository(db),
                    preferences = VibePreferences(app),
                    aiService = VibeAiService(),
                    currentUserId = currentUserId,
                    initialEmail = email,
                    initialDisplayName = displayName,
                )
            }
        }
    )

    val state by viewModel.state.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var sharePost by remember { mutableStateOf<Post?>(null) }
    var insightsPost by remember { mutableStateOf<Post?>(null) }
    var reportPost by remember { mutableStateOf<Post?>(null) }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeMessage()
    }

    if (!state.profileLoaded) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            CircularProgressIndicator()
        }
        return
    }

    if (state.myProfile == null || state.myProfile?.onboardingComplete == false) {
        OnboardingProfileScreen(
            defaultDisplayName = displayName,
            strings = strings,
            onSubmit = { handle, name, avatarKey, bio ->
                viewModel.completeOnboarding(handle, name, avatarKey, bio)
            }
        )
        return
    }

    val isFullScreenOverlay = state.showSearch || state.showNotifications || state.showSettings || state.selectedProfileUid != null

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!isFullScreenOverlay && state.activeConversationId == null) {
                VibeBottomBar(
                    activeTab = state.activeTab,
                    unreadMessages = state.unreadMessagesCount,
                    strings = strings,
                    onSelect = { viewModel.selectTab(it) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(
                    if (state.activeTab == VibeTab.REELS && !isFullScreenOverlay) {
                        Modifier
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    }
                )
        ) {
            when {
                state.showSettings -> {
                    SettingsScreen(
                        state = state,
                        prefs = localPrefs,
                        strings = strings,
                        onBack = { viewModel.closeOverlays() },
                        onSetTheme = { viewModel.setThemeMode(it) },
                        onSetLanguage = { viewModel.setLanguage(it) },
                        onTogglePrivacy = { f, v -> viewModel.togglePrivacySetting(f, v) },
                        onToggleNotif = { f, v -> viewModel.toggleNotifSetting(f, v) },
                        onUpdatePlayback = { a, w, d, m, q -> viewModel.updatePlaybackSetting(a, w, d, m, q) },
                        onUnblock = { viewModel.blockUser(it, block = false) },
                        onUnmute = { viewModel.muteUser(it, mute = false) },
                        onAddCollection = { viewModel.createCollection(it) },
                        onClearHistory = { viewModel.clearWatchHistory() },
                        onLogOut = { signOutUser(credentialManager, scope) },
                        onLogOutAllDevices = { viewModel.logOutAllDevices { signOutUser(credentialManager, scope) } },
                        onDeleteAccount = { viewModel.deleteAccount { signOutUser(credentialManager, scope) } },
                    )
                }

                state.showSearch -> {
                    SearchExploreScreen(
                        state = state,
                        recentSearches = localPrefs.recentSearches,
                        strings = strings,
                        onBack = { viewModel.closeOverlays() },
                        onRecordSearch = { viewModel.recordSearch(it) },
                        onClearRecent = { viewModel.clearRecentSearches() },
                        onOpenUser = { viewModel.openUserProfile(it) },
                        onOpenPost = { viewModel.openComments(it) },
                    )
                }

                state.showNotifications -> {
                    NotificationsScreen(
                        notifications = state.notifications,
                        strings = strings,
                        onBack = { viewModel.closeOverlays() },
                        onMarkAllRead = { viewModel.markAllNotificationsRead() },
                        onOpenActor = { viewModel.openUserProfile(it) },
                    )
                }

                state.selectedProfileUid != null -> {
                    val uid = state.selectedProfileUid!!
                    val peer = state.allCreators.firstOrNull { it.userId == uid || it.id == uid }
                        ?: UserProfile(id = uid, userId = uid, username = "creator", displayName = "Creator")
                    ProfileScreen(
                        state = state,
                        profileUser = peer,
                        isSelf = false,
                        strings = strings,
                        onBack = { viewModel.closeOverlays() },
                        onOpenSettings = { viewModel.openSettings() },
                        onEditProfile = { _, _, _, _, _ -> },
                        onFollowClick = { viewModel.toggleFollow(peer.userId.ifBlank { peer.id }, peer.username) },
                        onMessageClick = { viewModel.openChatWith(peer) },
                        onBlockClick = { viewModel.blockUser(peer, block = true) },
                        onOpenInsights = { insightsPost = it },
                        onOpenComments = { viewModel.openComments(it) },
                    )
                }

                else -> {
                    Crossfade(targetState = state.activeTab, label = "tabCrossfade") { tab ->
                        when (tab) {
                            VibeTab.HOME -> HomeScreen(
                                state = state,
                                currentUserId = currentUserId,
                                seenStoryIds = localPrefs.seenStoryIds,
                                hiddenPostIds = localPrefs.hiddenPostIds,
                                strings = strings,
                                onRefresh = { viewModel.refreshFeed() },
                                onOpenSearch = { viewModel.openSearch() },
                                onOpenNotifications = { viewModel.openNotifications() },
                                onSetFeedMode = { viewModel.setFeedMode(it) },
                                onStoryClick = { viewModel.openStory(it) },
                                onAddStoryClick = { viewModel.selectTab(VibeTab.CREATE) },
                                onAuthorClick = { viewModel.openUserProfile(it) },
                                onFollowClick = { viewModel.toggleFollow(it.authorId, it.authorHandle) },
                                onLikeClick = { viewModel.toggleLike(it) },
                                onCommentClick = { viewModel.openComments(it) },
                                onSaveClick = { viewModel.toggleSave(it) },
                                onShareClick = { sharePost = it },
                                onRemixClick = { viewModel.startRemix(it) },
                                onInsightsClick = { insightsPost = it },
                                onHidePost = { viewModel.hidePost(it.id) },
                                onReportPost = { reportPost = it },
                                onDeletePost = { viewModel.deletePost(it.id) },
                            )

                            VibeTab.REELS -> ReelsScreen(
                                state = state,
                                currentUserId = currentUserId,
                                defaultMuted = localPrefs.defaultMuted,
                                strings = strings,
                                onAuthorClick = { viewModel.openUserProfile(it) },
                                onFollowClick = { viewModel.toggleFollow(it.authorId, it.authorHandle) },
                                onLikeClick = { viewModel.toggleLike(it) },
                                onCommentClick = { viewModel.openComments(it) },
                                onSaveClick = { viewModel.toggleSave(it) },
                                onShareClick = { sharePost = it },
                                onRemixClick = { viewModel.startRemix(it) },
                                onRecordView = { viewModel.recordView(it) },
                            )

                            VibeTab.CREATE -> CreateScreen(
                                state = state,
                                strings = strings,
                                onClearRemix = { viewModel.clearRemix() },
                                onSuggestCaption = { bmp, hint, kind -> viewModel.suggestCaption(bmp, hint, kind) },
                                onPublish = { kind, title, caption, mediaKey, mediaUri, whoCanComment, warning ->
                                    viewModel.publishContent(kind, title, caption, mediaKey, mediaUri, whoCanComment, warning) {
                                        viewModel.selectTab(if (kind == "reel") VibeTab.REELS else VibeTab.HOME)
                                    }
                                }
                            )

                            VibeTab.MESSAGES -> MessagesScreen(
                                state = state,
                                currentUserId = currentUserId,
                                strings = strings,
                                onOpenConversation = { viewModel.openConversation(it) },
                                onStartChatWith = { viewModel.openChatWith(it) },
                                onCloseChat = { viewModel.closeActiveChat() },
                                onSendMessage = { viewModel.sendChatMessage(it) },
                                onDeleteMessage = { viewModel.deleteChatMessage(it) },
                            )

                            VibeTab.PROFILE -> ProfileScreen(
                                state = state,
                                profileUser = viewModel.currentAuthorOrFallback(),
                                isSelf = true,
                                strings = strings,
                                onOpenSettings = { viewModel.openSettings() },
                                onEditProfile = { name, handle, bio, link, avatar ->
                                    viewModel.updateProfile(name, handle, bio, link, avatar)
                                },
                                onFollowClick = {},
                                onMessageClick = {},
                                onBlockClick = {},
                                onOpenInsights = { insightsPost = it },
                                onOpenComments = { viewModel.openComments(it) },
                            )
                        }
                    }
                }
            }
        }
    }

    // Active Overlays & Sheets
    state.activeStory?.let { story ->
        StoryViewerDialog(
            stories = state.allStories,
            initialStory = story,
            currentUserId = currentUserId,
            strings = strings,
            onDismiss = { viewModel.closeStory() },
            onReply = { s, msg -> viewModel.replyToStory(s, msg) }
        )
    }

    state.activeCommentsPost?.let { post ->
        CommentsBottomSheet(
            post = post,
            comments = state.commentsForActivePost,
            likedCommentIds = state.likedCommentIds,
            isAiBusy = state.isAiBusy,
            aiError = state.aiError,
            pendingToxic = state.pendingToxicCheck,
            strings = strings,
            onDismiss = { viewModel.closeComments() },
            onSendComment = { text, bypass -> viewModel.submitCommentWithAiCheck(post, text, bypassAi = bypass) },
            onToggleCommentLike = { viewModel.toggleCommentLike(it) },
            onDismissToxic = { viewModel.dismissToxicDialog() }
        )
    }

    sharePost?.let { post ->
        ShareBottomSheet(
            post = post,
            creators = state.allCreators.filter { it.userId != currentUserId },
            strings = strings,
            onDismiss = { sharePost = null },
            onSendToPeer = { peer -> viewModel.sharePostToPeer(post, peer) },
            onFeedback = { /* copied via system clipboard */ }
        )
    }

    insightsPost?.let { post ->
        InsightsBottomSheet(
            post = post,
            strings = strings,
            onDismiss = { insightsPost = null }
        )
    }

    reportPost?.let { post ->
        ReportDialog(
            targetLabel = "post",
            strings = strings,
            onDismiss = { reportPost = null },
            onSubmit = { reason, details ->
                viewModel.submitReport("post", post.id, reason, details)
                reportPost = null
            }
        )
    }
}

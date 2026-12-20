package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ClientRateLimiter
import com.example.core.parseHashtags
import com.example.core.parseMentions
import com.example.data.AppNotification
import com.example.data.CaptionSuggestion
import com.example.data.ChatMessage
import com.example.data.Comment
import com.example.data.Conversation
import com.example.data.DemoSeedData
import com.example.data.LocalPrefsSnapshot
import com.example.data.ModerationEntry
import com.example.data.Post
import com.example.data.SaveRecord
import com.example.data.StoryItem
import com.example.data.ToxicityResult
import com.example.data.UserPrivateSettings
import com.example.data.UserProfile
import com.example.data.VibeAiService
import com.example.data.VibePreferences
import com.example.data.VibeRepository
import com.example.data.VibeTab
import com.example.data.WatchHistoryEntry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "VibeViewModel"

data class VibeUiState(
    val activeTab: VibeTab = VibeTab.HOME,
    val selectedProfileUid: String? = null,
    val activeConversationId: String? = null,
    val activeChatPeer: UserProfile? = null,
    val showSearch: Boolean = false,
    val showNotifications: Boolean = false,
    val showSettings: Boolean = false,
    val remixSourcePost: Post? = null,
    val activeStory: StoryItem? = null,
    val myProfile: UserProfile? = null,
    val profileLoaded: Boolean = false,
    val privateSettings: UserPrivateSettings = UserPrivateSettings(),
    val cloudPosts: List<Post> = emptyList(),
    val cloudStories: List<StoryItem> = emptyList(),
    val cloudUsers: List<UserProfile> = emptyList(),
    val followingIds: Set<String> = emptySet(),
    val likedPostIds: Set<String> = emptySet(),
    val likedCommentIds: Set<String> = emptySet(),
    val localExtraComments: Map<String, List<Comment>> = emptyMap(),
    val savedRecords: Map<String, SaveRecord> = emptyMap(),
    val conversations: List<Conversation> = emptyList(),
    val activeMessages: List<ChatMessage> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val blockedUsers: List<ModerationEntry> = emptyList(),
    val mutedUsers: List<ModerationEntry> = emptyList(),
    val watchHistory: List<WatchHistoryEntry> = emptyList(),
    val isRefreshing: Boolean = false,
    val feedMode: String = "explore", // "following" | "explore"
    val feedError: String? = null,
    val statusMessage: String? = null,
    val isAiBusy: Boolean = false,
    val aiError: String? = null,
    val lastCaptionSuggestion: CaptionSuggestion? = null,
    val uploadProgress: Float = 0f,
    val isUploading: Boolean = false,
    val pendingToxicCheck: ToxicityResult? = null,
    val pendingCommentText: String = "",
    val pendingCommentPostId: String = "",
    val pendingCommentParentId: String = "",
    val commentsForActivePost: List<Comment> = emptyList(),
    val activeCommentsPost: Post? = null,
) {
    val allCreators: List<UserProfile>
        get() {
            val map = linkedMapOf<String, UserProfile>()
            myProfile?.let { map[it.userId.ifBlank { it.id }] = it }
            cloudUsers.forEach { map[it.userId.ifBlank { it.id }] = it }
            DemoSeedData.creators.forEach { map.putIfAbsent(it.userId, it) }
            return map.values.toList()
        }

    val allPosts: List<Post>
        get() {
            val blocked = blockedUsers.map { it.targetUid }.toSet()
            val muted = mutedUsers.map { it.targetUid }.toSet()
            val combined = (cloudPosts + DemoSeedData.posts)
                .distinctBy { it.id }
                .filter { it.authorId !in blocked && it.authorId !in muted }
            return combined
        }

    val allStories: List<StoryItem>
        get() {
            val blocked = blockedUsers.map { it.targetUid }.toSet()
            return (cloudStories + DemoSeedData.stories)
                .distinctBy { it.id }
                .filter { it.authorId !in blocked }
        }

    val unreadNotificationsCount: Int
        get() = notifications.count { !it.read }

    val unreadMessagesCount: Int
        get() {
            val uid = myProfile?.userId.orEmpty()
            return if (uid.isBlank()) 0 else conversations.sumOf { it.unreadCountFor(uid).toInt() }
        }
}

class VibeViewModel(
    private val repository: VibeRepository,
    private val preferences: VibePreferences,
    private val aiService: VibeAiService,
    val currentUserId: String,
    private val initialEmail: String,
    private val initialDisplayName: String,
) : ViewModel() {

    private val _state = MutableStateFlow(VibeUiState())
    val state: StateFlow<VibeUiState> = _state.asStateFlow()

    val localPrefs: StateFlow<LocalPrefsSnapshot> = preferences.snapshotFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalPrefsSnapshot())

    private val postRateLimiter = ClientRateLimiter(cooldownMs = 5_000L)
    private val commentRateLimiter = ClientRateLimiter(cooldownMs = 2_500L)

    private var commentsJob: Job? = null
    private var messagesJob: Job? = null

    init {
        startObservers()
    }

    private fun unwrapFirestoreError(error: Throwable, fallback: String): String {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        Log.w(TAG, "Stream error: $fallback", fsErr ?: error)
        return (fsErr ?: error).localizedMessage ?: fallback
    }

    private fun startObservers() {
        viewModelScope.launch {
            repository.observeMyProfile(currentUserId)
                .catch { e ->
                    val msg = unwrapFirestoreError(e, "Failed to load profile.")
                    _state.update { it.copy(profileLoaded = true, feedError = msg) }
                }
                .collect { profile ->
                    _state.update { it.copy(myProfile = profile, profileLoaded = true) }
                }
        }
        viewModelScope.launch {
            repository.observePrivateSettings(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "Failed to load settings.") }
                .collect { settings ->
                    if (settings != null) {
                        _state.update { it.copy(privateSettings = settings) }
                    }
                }
        }
        viewModelScope.launch {
            repository.observePublicPosts(currentUserId)
                .catch { e ->
                    val msg = unwrapFirestoreError(e, "Offline — showing cached vibe feed.")
                    _state.update { it.copy(feedError = msg) }
                }
                .collect { posts -> _state.update { it.copy(cloudPosts = posts, feedError = null) } }
        }
        viewModelScope.launch {
            repository.observeStories(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "Stories unavailable.") }
                .collect { stories -> _state.update { it.copy(cloudStories = stories) } }
        }
        viewModelScope.launch {
            repository.observePublicUsers(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "Creators unavailable.") }
                .collect { users -> _state.update { it.copy(cloudUsers = users) } }
        }
        viewModelScope.launch {
            repository.observeMyFollowing(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "Following list unavailable.") }
                .collect { edges ->
                    _state.update { it.copy(followingIds = edges.map { e -> e.targetUid }.toSet()) }
                }
        }
        viewModelScope.launch {
            repository.observeSaved(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "Saved items unavailable.") }
                .collect { list ->
                    _state.update { it.copy(savedRecords = list.associateBy { r -> r.postId }) }
                }
        }
        viewModelScope.launch {
            repository.observeConversations(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "Messages unavailable.") }
                .collect { convs -> _state.update { it.copy(conversations = convs) } }
        }
        viewModelScope.launch {
            repository.observeNotifications(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "Notifications unavailable.") }
                .collect { items -> _state.update { it.copy(notifications = items) } }
        }
        viewModelScope.launch {
            repository.observeBlocks(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "Blocks unavailable.") }
                .collect { items -> _state.update { it.copy(blockedUsers = items) } }
        }
        viewModelScope.launch {
            repository.observeMutes(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "Mutes unavailable.") }
                .collect { items -> _state.update { it.copy(mutedUsers = items) } }
        }
        viewModelScope.launch {
            repository.observeWatchHistory(currentUserId)
                .catch { e -> unwrapFirestoreError(e, "History unavailable.") }
                .collect { items -> _state.update { it.copy(watchHistory = items) } }
        }
    }

    // --- Navigation ---
    fun selectTab(tab: VibeTab) {
        _state.update {
            it.copy(
                activeTab = tab,
                showSearch = false,
                showNotifications = false,
                showSettings = false,
                selectedProfileUid = null,
                activeConversationId = if (tab != VibeTab.MESSAGES) null else it.activeConversationId,
                activeChatPeer = if (tab != VibeTab.MESSAGES) null else it.activeChatPeer,
                remixSourcePost = if (tab != VibeTab.CREATE) null else it.remixSourcePost,
            )
        }
    }

    fun openSearch() = _state.update { it.copy(showSearch = true, showNotifications = false, showSettings = false) }
    fun openNotifications() = _state.update { it.copy(showNotifications = true, showSearch = false, showSettings = false) }
    fun openSettings() = _state.update { it.copy(showSettings = true, showSearch = false, showNotifications = false) }
    fun closeOverlays() = _state.update {
        it.copy(showSearch = false, showNotifications = false, showSettings = false, selectedProfileUid = null)
    }

    fun openUserProfile(userId: String) {
        _state.update {
            it.copy(
                selectedProfileUid = if (userId == currentUserId) null else userId,
                activeTab = if (userId == currentUserId) VibeTab.PROFILE else it.activeTab,
                showSearch = false,
            )
        }
    }

    fun startRemix(post: Post) {
        _state.update {
            it.copy(
                remixSourcePost = post,
                activeTab = VibeTab.CREATE,
                showSearch = false,
                showNotifications = false,
                showSettings = false,
            )
        }
    }

    fun clearRemix() = _state.update { it.copy(remixSourcePost = null) }

    fun setFeedMode(mode: String) = _state.update { it.copy(feedMode = mode) }

    fun refreshFeed() {
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }
            delay(650L)
            _state.update { it.copy(isRefreshing = false) }
        }
    }

    fun consumeMessage() = _state.update { it.copy(statusMessage = null) }
    fun clearAiState() = _state.update { it.copy(aiError = null, lastCaptionSuggestion = null) }

    fun currentAuthorOrFallback(): UserProfile {
        return _state.value.myProfile ?: UserProfile(
            id = currentUserId,
            userId = currentUserId,
            username = "viber_${currentUserId.take(5).lowercase()}",
            displayName = initialDisplayName.ifBlank { "Vibe Creator" },
            avatarKey = "violet",
            onboardingComplete = true,
        )
    }

    // --- Onboarding / Profile ---
    fun completeOnboarding(username: String, displayName: String, avatarKey: String, bio: String) {
        viewModelScope.launch {
            val result = repository.ensureUserProfile(
                displayName = displayName.ifBlank { initialDisplayName },
                username = username,
                avatarKey = avatarKey,
                bio = bio,
                onboardingComplete = true,
                email = initialEmail,
            )
            result.onSuccess {
                _state.update { it.copy(statusMessage = "Welcome to Vibe!") }
            }.onFailure { e ->
                _state.update { it.copy(statusMessage = e.localizedMessage ?: "Could not save profile.") }
            }
        }
    }

    fun updateProfile(displayName: String, username: String, bio: String, link: String, avatarKey: String) {
        val cleanHandle = username.trim().lowercase().replace(Regex("[^a-z0-9._]"), "").take(24)
        if (cleanHandle.length < 2) {
            _state.update { it.copy(statusMessage = "Username must be at least 2 characters.") }
            return
        }
        viewModelScope.launch {
            repository.updateProfileFields(
                mapOf(
                    "displayName" to displayName.trim().take(40).ifBlank { cleanHandle },
                    "username" to cleanHandle,
                    "bio" to bio.trim().take(200),
                    "link" to link.trim().take(200),
                    "avatarKey" to avatarKey,
                )
            ).onSuccess {
                _state.update { it.copy(statusMessage = "Profile updated") }
            }.onFailure { e ->
                _state.update { it.copy(statusMessage = e.localizedMessage ?: "Failed to update profile.") }
            }
        }
    }

    // --- Feed Engagement (Optimistic UI) ---
    fun toggleLike(post: Post) {
        val already = post.id in _state.value.likedPostIds
        _state.update {
            val next = if (already) it.likedPostIds - post.id else it.likedPostIds + post.id
            it.copy(likedPostIds = next)
        }
        viewModelScope.launch {
            repository.toggleLike(post.id, already, post.id.startsWith("demo_"))
            if (!already) repository.addWatchHistory(post)
        }
    }

    fun toggleFollow(targetUid: String, targetHandle: String) {
        if (targetUid == currentUserId) return
        val currently = targetUid in _state.value.followingIds
        _state.update {
            val next = if (currently) it.followingIds - targetUid else it.followingIds + targetUid
            it.copy(followingIds = next)
        }
        viewModelScope.launch {
            repository.toggleFollow(currentAuthorOrFallback(), targetUid, targetHandle, currently)
                .onSuccess {
                    val label = if (currently) "Unfollowed @$targetHandle" else "Following @$targetHandle"
                    _state.update { it.copy(statusMessage = label) }
                }
        }
    }

    fun toggleSave(post: Post, collectionName: String = "Favorites") {
        val existing = _state.value.savedRecords[post.id]
        val shouldRemove = existing != null && existing.collectionName == collectionName
        viewModelScope.launch {
            repository.toggleSave(post.id, collectionName, shouldRemove)
                .onSuccess {
                    _state.update {
                        it.copy(
                            statusMessage = if (shouldRemove) "Removed from saved" else "Saved to $collectionName"
                        )
                    }
                }
        }
    }

    fun recordView(post: Post) {
        viewModelScope.launch {
            repository.recordDailyView(post)
            repository.addWatchHistory(post)
        }
    }

    fun createCollection(name: String) {
        viewModelScope.launch {
            preferences.addCollection(name)
            _state.update { it.copy(statusMessage = "Created collection \"$name\"") }
        }
    }

    // --- Stories ---
    fun openStory(story: StoryItem) {
        _state.update { it.copy(activeStory = story) }
        viewModelScope.launch { preferences.markStorySeen(story.id) }
    }

    fun closeStory() = _state.update { it.copy(activeStory = null) }

    fun replyToStory(story: StoryItem, message: String) {
        if (message.isBlank()) return
        val peer = _state.value.allCreators.firstOrNull { it.userId == story.authorId }
            ?: UserProfile(id = story.authorId, userId = story.authorId, username = story.authorHandle, displayName = story.authorName, avatarKey = story.authorAvatarKey)
        viewModelScope.launch {
            repository.sendMessage(currentAuthorOrFallback(), peer, message, kind = "story_reply")
                .onSuccess {
                    _state.update { it.copy(statusMessage = "Reply sent to @${story.authorHandle}") }
                }
        }
    }

    // --- Comments & AI Toxicity Moderation ---
    fun openComments(post: Post) {
        commentsJob?.cancel()
        _state.update { it.copy(activeCommentsPost = post, commentsForActivePost = emptyList()) }
        if (post.id.startsWith("demo_")) {
            val base = DemoSeedData.demoComments[post.id].orEmpty()
            val extra = _state.value.localExtraComments[post.id].orEmpty()
            _state.update { it.copy(commentsForActivePost = extra + base) }
            return
        }
        commentsJob = viewModelScope.launch {
            repository.observeComments(currentUserId, post.id)
                .catch { e -> unwrapFirestoreError(e, "Comments unavailable.") }
                .collect { list -> _state.update { it.copy(commentsForActivePost = list) } }
        }
    }

    fun closeComments() {
        commentsJob?.cancel()
        _state.update { it.copy(activeCommentsPost = null, pendingToxicCheck = null) }
    }

    fun toggleCommentLike(commentId: String) {
        _state.update {
            val next = if (commentId in it.likedCommentIds) it.likedCommentIds - commentId else it.likedCommentIds + commentId
            it.copy(likedCommentIds = next)
        }
    }

    fun submitCommentWithAiCheck(post: Post, text: String, parentCommentId: String = "", bypassAi: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (!commentRateLimiter.allow()) {
            _state.update { it.copy(statusMessage = "Slow down — wait ${commentRateLimiter.remainingSeconds()}s before commenting.") }
            return
        }
        if (bypassAi) {
            commitComment(post, clean, parentCommentId)
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isAiBusy = true, aiError = null) }
            val result = aiService.checkCommentToxicity(clean)
            _state.update { it.copy(isAiBusy = false) }
            result.onSuccess { mod ->
                if (mod.flagged) {
                    _state.update {
                        it.copy(
                            pendingToxicCheck = mod,
                            pendingCommentText = clean,
                            pendingCommentPostId = post.id,
                            pendingCommentParentId = parentCommentId,
                        )
                    }
                } else {
                    commitComment(post, clean, parentCommentId)
                }
            }.onFailure { err ->
                // Surface transparent error while still letting user see why moderation failed
                _state.update { it.copy(aiError = err.localizedMessage ?: "AI check unavailable; posting paused.") }
            }
        }
    }

    fun dismissToxicDialog() = _state.update { it.copy(pendingToxicCheck = null) }

    private fun commitComment(post: Post, text: String, parentCommentId: String) {
        val author = currentAuthorOrFallback()
        _state.update { it.copy(pendingToxicCheck = null) }
        if (post.id.startsWith("demo_")) {
            val newComment = Comment(
                id = "local_${System.currentTimeMillis()}",
                postId = post.id,
                authorId = currentUserId,
                authorHandle = author.username,
                authorName = author.displayName,
                authorAvatarKey = author.avatarKey,
                parentCommentId = parentCommentId,
                text = text,
                likesCount = 0L,
            )
            _state.update {
                val updated = listOf(newComment) + it.localExtraComments[post.id].orEmpty()
                val map = it.localExtraComments + (post.id to updated)
                it.copy(
                    localExtraComments = map,
                    commentsForActivePost = updated + DemoSeedData.demoComments[post.id].orEmpty(),
                    statusMessage = "Comment posted",
                )
            }
            return
        }
        viewModelScope.launch {
            repository.addComment(post.id, author, text, parentCommentId, isDemoPost = false)
                .onSuccess { _state.update { it.copy(statusMessage = "Comment posted") } }
                .onFailure { e -> _state.update { it.copy(statusMessage = e.localizedMessage ?: "Failed to post comment.") } }
        }
    }

    // --- Create Post / Reel / Story + Gemini AI Caption ---
    fun suggestCaption(bitmap: Bitmap?, topicHint: String, kind: String) {
        viewModelScope.launch {
            _state.update { it.copy(isAiBusy = true, aiError = null, lastCaptionSuggestion = null) }
            val result = aiService.suggestCaptionAndHashtags(
                bitmap = bitmap,
                topicHint = topicHint,
                kind = kind,
                languageCode = localPrefs.value.languageCode,
            )
            _state.update {
                result.fold(
                    onSuccess = { sug -> it.copy(isAiBusy = false, lastCaptionSuggestion = sug) },
                    onFailure = { err -> it.copy(isAiBusy = false, aiError = err.localizedMessage ?: "AI suggestion failed.") }
                )
            }
        }
    }

    fun publishContent(
        kind: String,
        title: String,
        caption: String,
        mediaKey: String,
        mediaUri: String,
        whoCanComment: String,
        contentWarning: String,
        onComplete: () -> Unit,
    ) {
        if (!postRateLimiter.allow()) {
            _state.update { it.copy(statusMessage = "Please wait ${postRateLimiter.remainingSeconds()}s before posting again.") }
            return
        }
        val author = currentAuthorOrFallback()
        val remixSrc = _state.value.remixSourcePost
        viewModelScope.launch {
            _state.update { it.copy(isUploading = true, uploadProgress = 0.25f) }
            delay(250L)
            _state.update { it.copy(uploadProgress = 0.65f) }
            val res = if (kind == "story") {
                repository.createStory(author, mediaKey, caption).map { "story" }
            } else {
                repository.createPost(
                    author = author,
                    kind = kind,
                    title = title,
                    caption = caption,
                    hashtags = parseHashtags(caption),
                    mentions = parseMentions(caption),
                    mediaKey = mediaKey,
                    mediaUri = mediaUri,
                    audioLabel = if (remixSrc != null) "Remix · ${remixSrc.authorHandle}" else "Original Audio · ${author.username}",
                    durationLabel = if (kind == "reel") "0:24" else if (kind == "video") "04:12" else "",
                    whoCanComment = whoCanComment,
                    contentWarning = contentWarning,
                    remixOfPostId = remixSrc?.id.orEmpty(),
                    remixOfHandle = remixSrc?.authorHandle.orEmpty(),
                )
            }
            _state.update { it.copy(uploadProgress = 1f) }
            delay(200L)
            _state.update {
                it.copy(
                    isUploading = false,
                    uploadProgress = 0f,
                    remixSourcePost = null,
                    lastCaptionSuggestion = null,
                    statusMessage = res.fold(
                        onSuccess = { "${kind.replaceFirstChar { c -> c.uppercase() }} published!" },
                        onFailure = { e -> e.localizedMessage ?: "Upload failed." }
                    )
                )
            }
            if (res.isSuccess) onComplete()
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess { _state.update { it.copy(statusMessage = "Post deleted") } }
        }
    }

    // --- Chat / Messages ---
    fun openChatWith(peer: UserProfile) {
        messagesJob?.cancel()
        val peerId = peer.userId.ifBlank { peer.id }
        val convId = if (currentUserId <= peerId) "${currentUserId}_$peerId" else "${peerId}_$currentUserId"
        _state.update {
            it.copy(
                activeTab = VibeTab.MESSAGES,
                activeConversationId = convId,
                activeChatPeer = peer,
                selectedProfileUid = null,
                showSearch = false,
                activeMessages = emptyList(),
            )
        }
        messagesJob = viewModelScope.launch {
            repository.observeMessages(currentUserId, convId)
                .catch { e -> unwrapFirestoreError(e, "Unable to load messages.") }
                .collect { msgs -> _state.update { it.copy(activeMessages = msgs) } }
        }
    }

    fun openConversation(conv: Conversation) {
        val peerUid = conv.peerUid(currentUserId)
        val peer = _state.value.allCreators.firstOrNull { it.userId == peerUid }
            ?: UserProfile(
                id = peerUid,
                userId = peerUid,
                username = conv.peerHandle(currentUserId),
                displayName = conv.peerName(currentUserId),
                avatarKey = conv.peerAvatarKey(currentUserId),
            )
        viewModelScope.launch { repository.markConversationRead(conv) }
        openChatWith(peer)
    }

    fun closeActiveChat() {
        messagesJob?.cancel()
        _state.update { it.copy(activeConversationId = null, activeChatPeer = null, activeMessages = emptyList()) }
    }

    fun sendChatMessage(text: String, sharedPost: Post? = null) {
        val peer = _state.value.activeChatPeer ?: return
        if (text.isBlank() && sharedPost == null) return
        viewModelScope.launch {
            repository.sendMessage(
                me = currentAuthorOrFallback(),
                peer = peer,
                text = text,
                kind = if (sharedPost != null) "post_share" else "text",
                sharedPost = sharedPost,
            ).onFailure { e ->
                _state.update { it.copy(statusMessage = e.localizedMessage ?: "Failed to send message.") }
            }
        }
    }

    fun sharePostToPeer(post: Post, peer: UserProfile) {
        viewModelScope.launch {
            repository.sendMessage(
                me = currentAuthorOrFallback(),
                peer = peer,
                text = post.title.ifBlank { post.caption.take(80) },
                kind = "post_share",
                sharedPost = post,
            ).onSuccess {
                _state.update { it.copy(statusMessage = "Sent to @${peer.username}") }
            }
        }
    }

    fun deleteChatMessage(messageId: String) {
        val convId = _state.value.activeConversationId ?: return
        viewModelScope.launch {
            repository.deleteMessage(convId, messageId)
        }
    }

    // --- Search, Notifications, Settings & Moderation ---
    fun recordSearch(query: String) {
        viewModelScope.launch { preferences.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { preferences.clearRecentSearches() }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markNotificationsRead(_state.value.notifications)
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
            repository.updatePrivateSettings(mapOf("themeMode" to mode))
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            preferences.setLanguage(code)
            repository.updatePrivateSettings(mapOf("languageCode" to code))
        }
    }

    fun togglePrivacySetting(field: String, value: Any) {
        viewModelScope.launch {
            val map = mutableMapOf<String, Any>(field to value)
            if (field == "accountPrivate" && value is Boolean) {
                map["profileVisibility"] = if (value) "private" else "public"
            }
            repository.updateProfileFields(map)
        }
    }

    fun toggleNotifSetting(field: String, value: Boolean) {
        viewModelScope.launch {
            repository.updatePrivateSettings(mapOf(field to value))
        }
    }

    fun updatePlaybackSetting(
        autoplay: Boolean? = null,
        wifiOnly: Boolean? = null,
        dataSaver: Boolean? = null,
        defaultMuted: Boolean? = null,
        quality: String? = null,
    ) {
        viewModelScope.launch {
            preferences.updatePlayback(autoplay, wifiOnly, dataSaver, defaultMuted, quality)
            val map = mutableMapOf<String, Any>()
            autoplay?.let { map["autoplayEnabled"] = it }
            wifiOnly?.let { map["autoplayWifiOnly"] = it }
            dataSaver?.let { map["dataSaverEnabled"] = it }
            defaultMuted?.let { map["defaultMuted"] = it }
            quality?.let { map["videoQuality"] = it }
            if (map.isNotEmpty()) repository.updatePrivateSettings(map)
        }
    }

    fun logOutAllDevices(onDone: () -> Unit) {
        viewModelScope.launch {
            val nextEpoch = _state.value.privateSettings.sessionEpoch + 1L
            repository.updatePrivateSettings(mapOf("sessionEpoch" to nextEpoch))
            _state.update { it.copy(statusMessage = "All device sessions invalidated.") }
            onDone()
        }
    }

    fun deleteAccount(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAccountData()
                .onSuccess { onDone() }
                .onFailure { e -> _state.update { it.copy(statusMessage = e.localizedMessage ?: "Account deletion failed.") } }
        }
    }

    fun hidePost(postId: String) {
        viewModelScope.launch {
            preferences.hidePost(postId)
            _state.update { it.copy(statusMessage = "Post hidden from your feed.") }
        }
    }

    fun blockUser(target: UserProfile, block: Boolean = true) {
        viewModelScope.launch {
            repository.toggleBlock(target, block)
                .onSuccess {
                    _state.update {
                        it.copy(statusMessage = if (block) "Blocked @${target.username}" else "Unblocked @${target.username}")
                    }
                }
        }
    }

    fun muteUser(target: UserProfile, mute: Boolean = true) {
        viewModelScope.launch {
            repository.toggleMute(target, mute)
                .onSuccess {
                    _state.update {
                        it.copy(statusMessage = if (mute) "Muted @${target.username}" else "Unmuted @${target.username}")
                    }
                }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, reason, details)
                .onSuccess { _state.update { it.copy(statusMessage = "Report submitted. Thank you for keeping Vibe safe.") } }
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            repository.clearWatchHistory(_state.value.watchHistory)
                .onSuccess { _state.update { it.copy(statusMessage = "Watch history cleared.") } }
        }
    }
}

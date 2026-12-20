package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val link: String = "",
    val avatarKey: String = "violet",
    val avatarUri: String = "",
    val accountPrivate: Boolean = false,
    val profileVisibility: String = "public",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val verified: Boolean = false,
    val showActivityStatus: Boolean = true,
    val hideViewCounts: Boolean = false,
    val whoCanMessage: String = "everyone",
    val whoCanComment: String = "everyone",
    val onboardingComplete: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserPrivateSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val phone: String = "",
    val notifLikes: Boolean = true,
    val notifComments: Boolean = true,
    val notifFollows: Boolean = true,
    val notifMentions: Boolean = true,
    val notifRemixes: Boolean = true,
    val notifMessages: Boolean = true,
    val autoplayEnabled: Boolean = true,
    val autoplayWifiOnly: Boolean = false,
    val dataSaverEnabled: Boolean = false,
    val defaultMuted: Boolean = true,
    val videoQuality: String = "auto",
    val themeMode: String = "dark",
    val languageCode: String = "en",
    val sessionEpoch: Long = 1L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorHandle: String = "",
    val authorName: String = "",
    val authorAvatarKey: String = "violet",
    val authorVerified: Boolean = false,
    val kind: String = "post", // "post" | "reel" | "video"
    val title: String = "",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val mentions: List<String> = emptyList(),
    val mediaKey: String = "neon_city",
    val mediaUri: String = "",
    val audioLabel: String = "",
    val durationLabel: String = "",
    val whoCanComment: String = "everyone",
    val contentWarning: String = "",
    val remixOfPostId: String = "",
    val remixOfHandle: String = "",
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val savesCount: Long = 0L,
    val sharesCount: Long = 0L,
    val remixesCount: Long = 0L,
    val viewsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorHandle: String = "",
    val authorName: String = "",
    val authorAvatarKey: String = "violet",
    val parentCommentId: String = "",
    val text: String = "",
    val likesCount: Long = 0L,
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SaveRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    val collectionName: String = "Favorites",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val targetUid: String = "",
    val followerHandle: String = "",
    val targetHandle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoryItem(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorHandle: String = "",
    val authorName: String = "",
    val authorAvatarKey: String = "violet",
    val mediaKey: String = "neon_city",
    val caption: String = "",
    val visibility: String = "public",
    val expiresAtMillis: Long = 0L,
    val viewerCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoryViewer(
    @DocumentId val id: String = "",
    val viewerUid: String = "",
    val viewerHandle: String = "",
    val viewerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val userAId: String = "",
    val userAName: String = "",
    val userAHandle: String = "",
    val userAAvatarKey: String = "violet",
    val userBId: String = "",
    val userBName: String = "",
    val userBHandle: String = "",
    val userBAvatarKey: String = "cyan",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val unreadForA: Long = 0L,
    val unreadForB: Long = 0L,
    val typingUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun peerUid(currentUid: String): String = if (userAId == currentUid) userBId else userAId
    fun peerName(currentUid: String): String = if (userAId == currentUid) userBName else userAName
    fun peerHandle(currentUid: String): String = if (userAId == currentUid) userBHandle else userAHandle
    fun peerAvatarKey(currentUid: String): String = if (userAId == currentUid) userBAvatarKey else userAAvatarKey
    fun unreadCountFor(currentUid: String): Long = if (userAId == currentUid) unreadForA else unreadForB
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val participantIds: List<String> = emptyList(),
    val kind: String = "text", // "text" | "photo" | "post_share" | "story_reply"
    val text: String = "",
    val sharedPostId: String = "",
    val sharedPostCaption: String = "",
    val sharedPostMediaKey: String = "",
    val mediaUri: String = "",
    val seenBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val actorUid: String = "",
    val actorHandle: String = "",
    val actorName: String = "",
    val kind: String = "like", // "like" | "comment" | "follow" | "mention" | "remix" | "message"
    val targetPostId: String = "",
    val previewText: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ModerationEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetUid: String = "",
    val username: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    val title: String = "",
    val authorHandle: String = "",
    val mediaKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowRequest(
    @DocumentId val id: String = "",
    val targetUid: String = "",
    val requesterUid: String = "",
    val requesterHandle: String = "",
    val requesterName: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CaptionSuggestion(
    val title: String,
    val caption: String,
    val hashtags: List<String>,
)

data class ToxicityResult(
    val flagged: Boolean,
    val reason: String,
    val kinderSuggestion: String,
)

enum class VibeTab {
    HOME,
    REELS,
    CREATE,
    MESSAGES,
    PROFILE
}

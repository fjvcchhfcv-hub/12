package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.conversationIdFor
import com.example.core.currentDayKey
import com.example.core.followDocIdFor
import com.example.core.handleFirestoreError
import com.example.core.sanitizeDocId
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VibeRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    private fun <T> safeSnapshotFlow(
        uid: String,
        path: String,
        source: Flow<T>,
    ): Flow<T> = source.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- User Profile & Private Settings ---
    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("users").document(uid).snapshots().map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
            )
        )
    }

    fun observePublicUsers(uid: String): Flow<List<UserProfile>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("users")
                    .whereEqualTo("profileVisibility", "public")
                    .limit(40)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
            )
        )
    }

    fun observePrivateSettings(uid: String): Flow<UserPrivateSettings?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid/private/settings"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("users").document(uid).collection("private").document("settings")
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(UserPrivateSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } else null
                    }
            )
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        username: String,
        avatarKey: String,
        bio: String = "",
        link: String = "",
        onboardingComplete: Boolean = true,
        email: String = "",
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleanHandle = username.trim().lowercase().replace(Regex("[^a-z0-9._]"), "").take(24)
                .ifBlank { "viber_${uid.take(6).lowercase()}" }
            val cleanName = displayName.trim().take(40).ifBlank { cleanHandle }
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "username" to cleanHandle,
                    "displayName" to cleanName,
                    "bio" to bio.trim().take(200),
                    "link" to link.trim().take(200),
                    "avatarKey" to avatarKey.ifBlank { "violet" },
                    "accountPrivate" to false,
                    "profileVisibility" to "public",
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "verified" to false,
                    "showActivityStatus" to true,
                    "hideViewCounts" to false,
                    "whoCanMessage" to "everyone",
                    "whoCanComment" to "everyone",
                    "onboardingComplete" to onboardingComplete,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            } else {
                ref.update(
                    mapOf(
                        "username" to cleanHandle,
                        "displayName" to cleanName,
                        "bio" to bio.trim().take(200),
                        "link" to link.trim().take(200),
                        "avatarKey" to avatarKey.ifBlank { "violet" },
                        "onboardingComplete" to onboardingComplete,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            if (email.isNotBlank()) {
                updatePrivateSettings(mapOf("email" to email.take(150)))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(updates: Map<String, Any>): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val safe = updates.toMutableMap().apply {
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            ref.update(safe).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePrivateSettings(updates: Map<String, Any>): Result<Unit> {
        var docPath = "users/unknown/private/settings"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("private").document("settings")
            docPath = ref.path
            val payload = updates.toMutableMap().apply {
                this["userId"] = uid
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(payload).await()
            } else {
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Posts & Reels ---
    fun observePublicPosts(uid: String): Flow<List<Post>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "posts"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("posts")
                    .whereEqualTo("visibility", "public")
                    .limit(50)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    suspend fun createPost(
        author: UserProfile,
        kind: String,
        title: String,
        caption: String,
        hashtags: List<String>,
        mentions: List<String>,
        mediaKey: String,
        mediaUri: String,
        audioLabel: String,
        durationLabel: String,
        whoCanComment: String,
        contentWarning: String,
        remixOfPostId: String,
        remixOfHandle: String,
    ): Result<String> {
        var docPath = "posts"
        return try {
            val uid = requireUserId()
            val ref = db.collection("posts").document()
            docPath = ref.path
            val payload = mapOf(
                "authorId" to uid,
                "authorHandle" to author.username.ifBlank { "viber" },
                "authorName" to author.displayName.ifBlank { "Vibe Creator" },
                "authorAvatarKey" to author.avatarKey.ifBlank { "violet" },
                "authorVerified" to author.verified,
                "kind" to kind,
                "title" to title.trim().take(110),
                "caption" to caption.trim().take(900),
                "hashtags" to hashtags.take(20),
                "mentions" to mentions.take(20),
                "mediaKey" to mediaKey.ifBlank { "neon_city" },
                "mediaUri" to mediaUri.take(450),
                "audioLabel" to audioLabel.take(110).ifBlank { "Original Audio · ${author.username}" },
                "durationLabel" to durationLabel.take(20),
                "whoCanComment" to whoCanComment,
                "contentWarning" to contentWarning.trim().take(100),
                "remixOfPostId" to remixOfPostId.take(120),
                "remixOfHandle" to remixOfHandle.take(36),
                "visibility" to if (author.accountPrivate) "private" else "public",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "savesCount" to 0L,
                "sharesCount" to 0L,
                "remixesCount" to 0L,
                "viewsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            // Best-effort bump author postsCount
            try {
                db.collection("users").document(uid)
                    .update("postsCount", FieldValue.increment(1L), "updatedAt", FieldValue.serverTimestamp())
                    .await()
            } catch (_: Exception) {
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val docPath = "posts/$postId"
        return try {
            requireUserId()
            db.collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(postId: String, currentlyLiked: Boolean, isDemoPost: Boolean): Result<Unit> {
        val path = "posts/$postId/likes"
        return try {
            val uid = requireUserId()
            if (isDemoPost) return Result.success(Unit)
            val likeRef = db.collection("posts").document(postId).collection("likes").document(uid)
            val postRef = db.collection("posts").document(postId)
            if (currentlyLiked) {
                likeRef.delete().await()
                postRef.update(
                    "likesCount", FieldValue.increment(-1L),
                    "updatedAt", FieldValue.serverTimestamp(),
                ).await()
            } else {
                likeRef.set(
                    mapOf("userId" to uid, "postId" to postId, "createdAt" to FieldValue.serverTimestamp())
                ).await()
                postRef.update(
                    "likesCount", FieldValue.increment(1L),
                    "updatedAt", FieldValue.serverTimestamp(),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordDailyView(post: Post): Result<Unit> {
        if (post.id.startsWith("demo_")) return Result.success(Unit)
        val dayKey = currentDayKey()
        var path = "posts/${post.id}/views"
        return try {
            val uid = requireUserId()
            val viewKey = sanitizeDocId("${uid}_$dayKey")
            val viewRef = db.collection("posts").document(post.id).collection("views").document(viewKey)
            path = viewRef.path
            val existing = viewRef.get().await()
            if (!existing.exists()) {
                viewRef.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to post.id,
                        "dayKey" to dayKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                db.collection("posts").document(post.id).update(
                    "viewsCount", FieldValue.increment(1L),
                    "updatedAt", FieldValue.serverTimestamp(),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Comments ---
    fun observeComments(uid: String, postId: String): Flow<List<Comment>> = flow {
        if (uid.isBlank() || postId.startsWith("demo_")) {
            emit(emptyList())
            return@flow
        }
        val path = "posts/$postId/comments"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("posts").document(postId).collection("comments")
                    .whereEqualTo("visibility", "public")
                    .limit(60)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    suspend fun addComment(
        postId: String,
        author: UserProfile,
        text: String,
        parentCommentId: String = "",
        isDemoPost: Boolean = false,
    ): Result<Unit> {
        if (isDemoPost) return Result.success(Unit)
        var docPath = "posts/$postId/comments"
        return try {
            val uid = requireUserId()
            val ref = db.collection("posts").document(postId).collection("comments").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorHandle" to author.username.ifBlank { "viber" },
                    "authorName" to author.displayName.ifBlank { "Vibe User" },
                    "authorAvatarKey" to author.avatarKey.ifBlank { "violet" },
                    "parentCommentId" to parentCommentId,
                    "text" to text.trim().take(480),
                    "likesCount" to 0L,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            db.collection("posts").document(postId).update(
                "commentsCount", FieldValue.increment(1L),
                "updatedAt", FieldValue.serverTimestamp(),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Saved Collections ---
    fun observeSaved(uid: String): Flow<List<SaveRecord>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/saves"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("users").document(uid).collection("saves")
                    .snapshots()
                    .map { it.toObjects(SaveRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            )
        )
    }

    suspend fun toggleSave(postId: String, collectionName: String, currentlySaved: Boolean): Result<Unit> {
        var path = "users/unknown/saves/$postId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeDocId(postId)
            val ref = db.collection("users").document(uid).collection("saves").document(safeId)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to safeId,
                        "collectionName" to collectionName.trim().take(36).ifBlank { "Favorites" },
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Follows ---
    fun observeMyFollowing(uid: String): Flow<List<FollowEdge>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "follows"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("follows")
                    .whereEqualTo("followerUid", uid)
                    .snapshots()
                    .map { it.toObjects(FollowEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            )
        )
    }

    suspend fun toggleFollow(
        me: UserProfile,
        targetUid: String,
        targetHandle: String,
        currentlyFollowing: Boolean,
    ): Result<Unit> {
        var path = "follows"
        return try {
            val uid = requireUserId()
            if (uid == targetUid) return Result.success(Unit)
            val edgeId = sanitizeDocId(followDocIdFor(uid, targetUid))
            val ref = db.collection("follows").document(edgeId)
            path = ref.path
            if (currentlyFollowing) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "followerUid" to uid,
                        "targetUid" to targetUid,
                        "followerHandle" to me.username.ifBlank { "viber" },
                        "targetHandle" to targetHandle.ifBlank { "creator" },
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                if (!targetUid.startsWith("demo_")) {
                    createNotification(
                        recipientUid = targetUid,
                        actor = me,
                        kind = "follow",
                        previewText = "started following you",
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Stories ---
    fun observeStories(uid: String): Flow<List<StoryItem>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "stories"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("stories")
                    .whereEqualTo("visibility", "public")
                    .limit(30)
                    .snapshots()
                    .map { snap ->
                        val now = System.currentTimeMillis()
                        snap.toObjects(StoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .filter { it.expiresAtMillis > now }
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    suspend fun createStory(
        author: UserProfile,
        mediaKey: String,
        caption: String,
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val ref = db.collection("stories").document()
            path = ref.path
            ref.set(
                mapOf(
                    "authorId" to uid,
                    "authorHandle" to author.username.ifBlank { "viber" },
                    "authorName" to author.displayName.ifBlank { "Vibe User" },
                    "authorAvatarKey" to author.avatarKey.ifBlank { "violet" },
                    "mediaKey" to mediaKey.ifBlank { "neon_city" },
                    "caption" to caption.trim().take(200),
                    "visibility" to if (author.accountPrivate) "private" else "public",
                    "expiresAtMillis" to System.currentTimeMillis() + 24L * 3600_000L,
                    "viewerCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Conversations & Messages ---
    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("conversations")
                    .whereArrayContains("participantIds", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    fun observeMessages(uid: String, convId: String): Flow<List<ChatMessage>> = flow {
        if (uid.isBlank() || convId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations/$convId/messages"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("conversations").document(convId).collection("messages")
                    .whereArrayContains("participantIds", uid)
                    .limit(100)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    suspend fun sendMessage(
        me: UserProfile,
        peer: UserProfile,
        text: String,
        kind: String = "text",
        sharedPost: Post? = null,
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val peerId = peer.userId.ifBlank { peer.id }
            val convId = sanitizeDocId(conversationIdFor(uid, peerId))
            val convRef = db.collection("conversations").document(convId)
            path = convRef.path
            val participants = listOf(uid, peerId).sorted()
            val userA = if (participants[0] == uid) me else peer
            val userB = if (participants[0] == uid) peer else me
            val preview = when (kind) {
                "post_share" -> "Shared a post: ${sharedPost?.title.orEmpty().ifBlank { "Vibe" }}"
                "story_reply" -> "Replied to story: $text"
                else -> text
            }.take(200)

            val snap = convRef.get().await()
            if (!snap.exists()) {
                convRef.set(
                    mapOf(
                        "participantIds" to participants,
                        "userAId" to participants[0],
                        "userAName" to userA.displayName.ifBlank { userA.username },
                        "userAHandle" to userA.username.ifBlank { "user" },
                        "userAAvatarKey" to userA.avatarKey.ifBlank { "violet" },
                        "userBId" to participants[1],
                        "userBName" to userB.displayName.ifBlank { userB.username },
                        "userBHandle" to userB.username.ifBlank { "user" },
                        "userBAvatarKey" to userB.avatarKey.ifBlank { "cyan" },
                        "lastMessage" to preview,
                        "lastSenderId" to uid,
                        "unreadForA" to if (participants[0] == uid) 0L else 1L,
                        "unreadForB" to if (participants[1] == uid) 0L else 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val unreadField = if (participants[0] == uid) "unreadForB" else "unreadForA"
                convRef.update(
                    mapOf(
                        "lastMessage" to preview,
                        "lastSenderId" to uid,
                        unreadField to FieldValue.increment(1L),
                        "typingUid" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val msgRef = convRef.collection("messages").document()
            path = msgRef.path
            val msgMap = mapOf(
                "senderId" to uid,
                "participantIds" to participants,
                "kind" to kind,
                "text" to text.trim().take(900),
                "sharedPostId" to (sharedPost?.id ?: ""),
                "sharedPostCaption" to (sharedPost?.caption?.take(200) ?: ""),
                "sharedPostMediaKey" to (sharedPost?.mediaKey ?: ""),
                "seenBy" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            msgRef.set(msgMap).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(convId: String, messageId: String): Result<Unit> {
        val path = "conversations/$convId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations").document(convId)
                .collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conv: Conversation): Result<Unit> {
        val path = "conversations/${conv.id}"
        return try {
            val uid = requireUserId()
            val unreadField = if (conv.userAId == uid) "unreadForA" else "unreadForB"
            db.collection("conversations").document(conv.id).update(
                mapOf(unreadField to 0L, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Notifications ---
    fun observeNotifications(uid: String): Flow<List<AppNotification>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "notifications"
        emitAll(
            safeSnapshotFlow(
                uid,
                path,
                db.collection("notifications")
                    .whereEqualTo("recipientUid", uid)
                    .limit(50)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    suspend fun createNotification(
        recipientUid: String,
        actor: UserProfile,
        kind: String,
        previewText: String,
        targetPostId: String = "",
    ): Result<Unit> {
        var path = "notifications"
        return try {
            val uid = requireUserId()
            val ref = db.collection("notifications").document()
            path = ref.path
            ref.set(
                mapOf(
                    "recipientUid" to recipientUid,
                    "actorUid" to uid,
                    "actorHandle" to actor.username.ifBlank { "viber" },
                    "actorName" to actor.displayName.ifBlank { "Vibe User" },
                    "kind" to kind,
                    "targetPostId" to targetPostId,
                    "previewText" to previewText.take(200),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationsRead(items: List<AppNotification>): Result<Unit> {
        return try {
            requireUserId()
            items.filter { !it.read && it.id.isNotBlank() }.forEach { notif ->
                db.collection("notifications").document(notif.id).update("read", true).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }
    }

    // --- Moderation & Safety ---
    fun observeBlocks(uid: String): Flow<List<ModerationEntry>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            safeSnapshotFlow(
                uid,
                "users/$uid/blocks",
                db.collection("users").document(uid).collection("blocks").snapshots()
                    .map { it.toObjects(ModerationEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            )
        )
    }

    fun observeMutes(uid: String): Flow<List<ModerationEntry>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            safeSnapshotFlow(
                uid,
                "users/$uid/mutes",
                db.collection("users").document(uid).collection("mutes").snapshots()
                    .map { it.toObjects(ModerationEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            )
        )
    }

    fun observeWatchHistory(uid: String): Flow<List<WatchHistoryEntry>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            safeSnapshotFlow(
                uid,
                "users/$uid/watchHistory",
                db.collection("users").document(uid).collection("watchHistory").snapshots()
                    .map { snap ->
                        snap.toObjects(WatchHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    suspend fun toggleBlock(target: UserProfile, block: Boolean): Result<Unit> {
        var path = "users/unknown/blocks"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeDocId(target.userId.ifBlank { target.id })
            val ref = db.collection("users").document(uid).collection("blocks").document(safeId)
            path = ref.path
            if (block) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "targetUid" to safeId,
                        "username" to target.username.take(30),
                        "displayName" to target.displayName.take(45),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMute(target: UserProfile, mute: Boolean): Result<Unit> {
        var path = "users/unknown/mutes"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeDocId(target.userId.ifBlank { target.id })
            val ref = db.collection("users").document(uid).collection("mutes").document(safeId)
            path = ref.path
            if (mute) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "targetUid" to safeId,
                        "username" to target.username.take(30),
                        "displayName" to target.displayName.take(45),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetType: String, targetId: String, reason: String, details: String): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val ref = db.collection("reports").document()
            path = ref.path
            ref.set(
                mapOf(
                    "reporterUid" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId.take(120),
                    "reason" to reason.take(100),
                    "details" to details.take(450),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addWatchHistory(post: Post): Result<Unit> {
        var path = "users/unknown/watchHistory"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeDocId(post.id)
            val ref = db.collection("users").document(uid).collection("watchHistory").document(safeId)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "postId" to safeId,
                    "title" to post.title.ifBlank { post.caption }.take(110),
                    "authorHandle" to post.authorHandle.take(30),
                    "mediaKey" to post.mediaKey.take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearWatchHistory(entries: List<WatchHistoryEntry>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("watchHistory")
            entries.forEach { if (it.id.isNotBlank()) col.document(it.id).delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "watchHistory")
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("private").document("settings").delete().await()
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users")
            Result.failure(e)
        }
    }
}

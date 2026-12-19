package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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
import kotlin.math.max

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Bạn cần đăng nhập bằng Google trước khi thực hiện thao tác này.")
        }
        return uid
    }

    private fun isValidHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.isEmpty() || (trimmed.startsWith("https://") && trimmed.length <= HtzkConstants.MAX_URL_LENGTH)
    }

    private fun sanitizeHandle(raw: String, fallbackSeed: String): String {
        val cleaned = raw.lowercase()
            .replace(Regex("[^a-z0-9._]"), "")
            .trim('.', '_')
            .take(HtzkConstants.MAX_HANDLE_LENGTH)
        return if (cleaned.length >= 2) cleaned else "htzk_${fallbackSeed.take(6).lowercase()}"
    }

    private fun sanitizeTags(rawTags: List<String>, content: String): List<String> {
        val extracted = Regex("#([\\p{L}0-9_]+)")
            .findAll(content)
            .map { it.groupValues[1] }
            .toList()
        return (rawTags + extracted)
            .map { it.trim().removePrefix("#").take(32) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(HtzkConstants.MAX_TAGS)
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, operation: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, operation, path)
            }
            throw error
        }

    fun observePosts(currentUserId: String): Flow<List<SocialPost>> = flow {
        val path = "posts"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeProfiles(currentUserId: String): Flow<List<MemberProfile>> = flow {
        val path = "profiles"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MemberProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followerCount }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeMyProfile(currentUserId: String): Flow<MemberProfile?> = flow {
        val path = "profiles/$currentUserId"
        emitAll(
            db.collection("profiles").document(currentUserId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(MemberProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(currentUserId, OperationType.GET, path)
        )
    }

    fun observeLikedPostIds(currentUserId: String): Flow<Set<String>> = flow {
        val path = "users/$currentUserId/likedPosts"
        emitAll(
            db.collection("users").document(currentUserId).collection("likedPosts")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeBookmarkedPostIds(currentUserId: String): Flow<Set<String>> = flow {
        val path = "users/$currentUserId/bookmarks"
        emitAll(
            db.collection("users").document(currentUserId).collection("bookmarks")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeFollowing(currentUserId: String): Flow<List<FollowingRecord>> = flow {
        val path = "users/$currentUserId/following"
        emitAll(
            db.collection("users").document(currentUserId).collection("following")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FollowingRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeNotifications(currentUserId: String): Flow<List<ActivityNotification>> = flow {
        val path = "users/$currentUserId/notifications"
        emitAll(
            db.collection("users").document(currentUserId).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ActivityNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeComments(currentUserId: String, postId: String): Flow<List<PostComment>> = flow {
        if (postId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("visibility", "public")
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    suspend fun ensureUserInitialized(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val emailValue = user.email?.takeIf { it.isNotBlank() && it.length <= 254 }
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "email" to emailValue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.set(payload).await()
            }

            val profileRef = db.collection("profiles").document(uid)
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                val displayName = user.displayName
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.take(HtzkConstants.MAX_DISPLAY_NAME_LENGTH)
                    ?: "Thành viên HTZK"
                val emailPrefix = user.email?.substringBefore("@") ?: displayName
                val handle = sanitizeHandle(emailPrefix, uid)
                val photoUrl = user.photoUrl?.toString()?.takeIf { isValidHttpsUrl(it) && it.isNotEmpty() }

                val profilePayload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "handle" to handle,
                    "bio" to "Thành viên chính thức của cộng đồng HTZK Team.",
                    "avatarUrl" to photoUrl,
                    "role" to "Thành viên",
                    "coverKey" to "hero",
                    "visibility" to "public",
                    "followerCount" to 0L,
                    "followingCount" to 0L,
                    "postCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                profileRef.set(profilePayload).await()

                // Send welcome notification (best-effort so it never blocks profile setup)
                try {
                    val notifRef = db.collection("users").document(uid)
                        .collection("notifications").document("welcome_htzk")
                    val welcomePayload = mapOf<String, Any>(
                        "actorId" to uid,
                        "actorName" to "HTZK Team",
                        "type" to "welcome",
                        "message" to "Chào mừng bạn gia nhập mạng xã hội thương hiệu HTZK Team! Hãy đăng bài viết đầu tiên.",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    notifRef.set(welcomePayload).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.CREATE, "users/$uid/notifications/welcome_htzk")
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "profiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        role: String,
        coverKey: String,
        workplace: String = "",
        education: String = "",
        currentCity: String = "",
        hometown: String = "",
        relationship: String = "",
        website: String = "",
        socialLinks: String = "",
        birthday: String = "",
        phone: String = "",
        featuredNote: String = "",
        hobbies: List<String> = emptyList(),
        avatarData: String? = null,
        coverData: String? = null
    ): Result<Unit> {
        var path = "profiles/unknown"
        return try {
            val uid = requireUserId()
            path = "profiles/$uid"
            val cleanName = displayName.trim()
            require(cleanName.length in 1..HtzkConstants.MAX_DISPLAY_NAME_LENGTH) {
                "Tên hiển thị phải từ 1 đến 60 ký tự."
            }
            val cleanHandle = sanitizeHandle(handle, uid)
            val cleanBio = bio.trim().take(HtzkConstants.MAX_BIO_LENGTH)
            val validRole = if (role in HtzkConstants.MEMBER_ROLES) role else "Thành viên"
            val validCover = if (coverKey in HtzkConstants.PROFILE_COVER_KEYS) coverKey else "hero"
            val validRelationship = if (relationship in HtzkConstants.RELATIONSHIP_OPTIONS) relationship else ""
            val cleanWebsite = website.trim()
            require(isValidHttpsUrl(cleanWebsite)) {
                "Website phải bắt đầu bằng https://."
            }
            val cleanHobbies = hobbies
                .map { it.trim().take(HtzkConstants.MAX_HOBBY_LENGTH) }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .take(HtzkConstants.MAX_HOBBIES)

            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "handle" to cleanHandle,
                "bio" to cleanBio,
                "role" to validRole,
                "coverKey" to validCover,
                "workplace" to workplace.trim().take(HtzkConstants.MAX_WORKPLACE_LENGTH),
                "education" to education.trim().take(HtzkConstants.MAX_EDUCATION_LENGTH),
                "currentCity" to currentCity.trim().take(HtzkConstants.MAX_CITY_LENGTH),
                "hometown" to hometown.trim().take(HtzkConstants.MAX_CITY_LENGTH),
                "relationship" to validRelationship,
                "website" to cleanWebsite,
                "socialLinks" to socialLinks.trim().take(HtzkConstants.MAX_SOCIAL_LENGTH),
                "birthday" to birthday.trim().take(HtzkConstants.MAX_BIRTHDAY_LENGTH),
                "phone" to phone.trim().take(HtzkConstants.MAX_PHONE_LENGTH),
                "featuredNote" to featuredNote.trim().take(HtzkConstants.MAX_NOTE_LENGTH),
                "hobbies" to cleanHobbies,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarData != null) {
                require(avatarData.length <= 160_000) { "Ảnh đại diện quá lớn." }
                updates["avatarData"] = avatarData
            }
            if (coverData != null) {
                require(coverData.length <= 220_000) { "Ảnh bìa quá lớn." }
                updates["coverData"] = coverData
            }

            db.collection("profiles").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createPost(
        author: MemberProfile,
        content: String,
        category: String,
        coverKey: String,
        mediaUrl: String,
        selectedTags: List<String>
    ): Result<String> {
        var path = "posts"
        return try {
            val uid = requireUserId()
            val cleanContent = content.trim()
            require(cleanContent.length in 1..HtzkConstants.MAX_CONTENT_LENGTH) {
                "Nội dung bài viết phải từ 1 đến 1000 ký tự."
            }
            val cleanUrl = mediaUrl.trim()
            require(isValidHttpsUrl(cleanUrl)) {
                "Đường dẫn ảnh phải bắt đầu bằng https:// và tối đa 500 ký tự."
            }
            val validCategory = if (category in HtzkConstants.POST_CATEGORIES) category else "Thảo luận"
            val validCover = if (coverKey in HtzkConstants.COVER_KEYS) coverKey else "none"
            val tags = sanitizeTags(selectedTags, cleanContent)

            val postRef = db.collection("posts").document()
            path = postRef.path
            val profileRef = db.collection("profiles").document(uid)

            val postPayload = mapOf<String, Any?>(
                "authorId" to uid,
                "authorName" to author.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                "authorHandle" to author.handle.ifBlank { "htzk" }.take(30),
                "authorRole" to author.role.ifBlank { "Thành viên" }.take(30),
                "authorAvatarUrl" to author.avatarUrl.takeIf { it.isNotBlank() && isValidHttpsUrl(it) },
                "content" to cleanContent,
                "category" to validCategory,
                "coverKey" to validCover,
                "mediaUrl" to cleanUrl.takeIf { it.isNotBlank() },
                "tags" to tags,
                "visibility" to "public",
                "likeCount" to 0L,
                "commentCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(postRef, postPayload)
            batch.update(
                profileRef,
                mapOf(
                    "postCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(postRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePost(
        postId: String,
        content: String,
        category: String,
        coverKey: String,
        mediaUrl: String,
        selectedTags: List<String>
    ): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank())
            val cleanContent = content.trim()
            require(cleanContent.length in 1..HtzkConstants.MAX_CONTENT_LENGTH) {
                "Nội dung bài viết phải từ 1 đến 1000 ký tự."
            }
            val cleanUrl = mediaUrl.trim()
            require(isValidHttpsUrl(cleanUrl)) {
                "Đường dẫn ảnh phải bắt đầu bằng https:// và tối đa 500 ký tự."
            }
            val validCategory = if (category in HtzkConstants.POST_CATEGORIES) category else "Thảo luận"
            val validCover = if (coverKey in HtzkConstants.COVER_KEYS) coverKey else "none"
            val tags = sanitizeTags(selectedTags, cleanContent)

            db.collection("posts").document(postId).update(
                mapOf(
                    "content" to cleanContent,
                    "category" to validCategory,
                    "coverKey" to validCover,
                    "mediaUrl" to cleanUrl,
                    "tags" to tags,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String, currentPostCount: Long): Result<Unit> {
        val path = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank())
            val batch = db.batch()
            batch.delete(db.collection("posts").document(postId))
            batch.update(
                db.collection("profiles").document(uid),
                mapOf(
                    "postCount" to max(0L, currentPostCount - 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(
        post: SocialPost,
        actor: MemberProfile,
        currentlyLiked: Boolean
    ): Result<Unit> {
        val path = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(post.id)
            val likeRef = postRef.collection("likes").document(uid)
            val userLikeRef = db.collection("users").document(uid).collection("likedPosts").document(post.id)

            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.delete(userLikeRef)
                batch.update(
                    postRef,
                    mapOf(
                        "likeCount" to max(0L, post.likeCount - 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val marker = mapOf<String, Any>(
                    "userId" to uid,
                    "postId" to post.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(likeRef, marker)
                batch.set(userLikeRef, marker)
                batch.update(
                    postRef,
                    mapOf(
                        "likeCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            if (!currentlyLiked && post.authorId != uid && post.authorId.isNotBlank()) {
                sendNotificationBestEffort(
                    recipientId = post.authorId,
                    actorId = uid,
                    actorName = actor.displayName.ifBlank { "Thành viên HTZK" },
                    type = "like",
                    message = "đã thích bài viết của bạn trong HTZK Team.",
                    targetPostId = post.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(postId: String, currentlyBookmarked: Boolean): Result<Unit> {
        var path = "users/unknown/bookmarks/$postId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(postId)
            path = ref.path
            if (currentlyBookmarked) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun addComment(
        post: SocialPost,
        author: MemberProfile,
        text: String
    ): Result<Unit> {
        val path = "posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.length in 1..HtzkConstants.MAX_COMMENT_LENGTH) {
                "Bình luận phải từ 1 đến 500 ký tự."
            }
            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document()

            val commentPayload = mapOf<String, Any?>(
                "postId" to post.id,
                "authorId" to uid,
                "authorName" to author.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                "authorHandle" to author.handle.ifBlank { "htzk" }.take(30),
                "authorRole" to author.role.ifBlank { "Thành viên" }.take(30),
                "authorAvatarUrl" to author.avatarUrl.takeIf { it.isNotBlank() && isValidHttpsUrl(it) },
                "text" to cleanText,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(commentRef, commentPayload)
            batch.update(
                postRef,
                mapOf(
                    "commentCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            if (post.authorId != uid && post.authorId.isNotBlank()) {
                sendNotificationBestEffort(
                    recipientId = post.authorId,
                    actorId = uid,
                    actorName = author.displayName.ifBlank { "Thành viên HTZK" },
                    type = "comment",
                    message = "đã bình luận: \"${cleanText.take(60)}\"",
                    targetPostId = post.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(post: SocialPost, commentId: String): Result<Unit> {
        val path = "posts/${post.id}/comments/$commentId"
        return try {
            requireUserId()
            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document(commentId)
            val batch = db.batch()
            batch.delete(commentRef)
            batch.update(
                postRef,
                mapOf(
                    "commentCount" to max(0L, post.commentCount - 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        target: MemberProfile,
        actor: MemberProfile,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        val path = "profiles/${target.userId}"
        return try {
            val uid = requireUserId()
            require(target.userId.isNotBlank() && target.userId != uid)
            val followRef = db.collection("users").document(uid)
                .collection("following").document(target.userId)
            val targetProfileRef = db.collection("profiles").document(target.userId)
            val myProfileRef = db.collection("profiles").document(uid)

            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(followRef)
                batch.update(
                    targetProfileRef,
                    mapOf(
                        "followerCount" to max(0L, target.followerCount - 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    myProfileRef,
                    mapOf(
                        "followingCount" to max(0L, actor.followingCount - 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    followRef,
                    mapOf(
                        "userId" to uid,
                        "targetUserId" to target.userId,
                        "targetName" to target.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                        "targetHandle" to target.handle.ifBlank { "htzk" }.take(30),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    targetProfileRef,
                    mapOf(
                        "followerCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    myProfileRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            if (!currentlyFollowing) {
                sendNotificationBestEffort(
                    recipientId = target.userId,
                    actorId = uid,
                    actorName = actor.displayName.ifBlank { "Thành viên HTZK" },
                    type = "follow",
                    message = "đã bắt đầu theo dõi bạn.",
                    targetPostId = null
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
            path = ref.path
            ref.update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        if (unreadIds.isEmpty()) return Result.success(Unit)
        var path = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("notifications")
            path = col.path
            val batch = db.batch()
            unreadIds.take(40).forEach { id ->
                batch.update(col.document(id), "read", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun sendNotificationBestEffort(
        recipientId: String,
        actorId: String,
        actorName: String,
        type: String,
        message: String,
        targetPostId: String?
    ) {
        try {
            val notifRef = db.collection("users").document(recipientId)
                .collection("notifications").document()
            val payload = mapOf<String, Any?>(
                "actorId" to actorId,
                "actorName" to actorName.take(60),
                "type" to type,
                "message" to message.take(240),
                "targetPostId" to targetPostId?.takeIf { it.isNotBlank() },
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            notifRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$recipientId/notifications")
        }
    }
}

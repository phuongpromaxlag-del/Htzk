package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object HtzkConstants {
    val POST_CATEGORIES = listOf("Nổi bật", "Dự án", "Sự kiện", "Thảo luận")
    val MEMBER_ROLES = listOf("Thành viên", "Creator", "Designer", "Developer", "Media", "Community")
    val RELATIONSHIP_OPTIONS = listOf(
        "",
        "Độc thân",
        "Đang hẹn hò",
        "Đã kết hôn",
        "Phức tạp",
        "Chỉ tập trung sự nghiệp"
    )
    val COVER_KEYS = listOf("none", "hero", "spotlight", "event", "squad")
    val PROFILE_COVER_KEYS = listOf("hero", "spotlight", "event", "squad")
    val SUGGESTED_TAGS = listOf("HTZKTeam", "ThietKe", "Gaming", "CongNghe", "SuKien", "SangTao")
    val SUGGESTED_HOBBIES = listOf(
        "Thiết kế", "Lập trình", "Gaming", "Âm nhạc",
        "Nhiếp ảnh", "Video", "Du lịch", "Cà phê", "Thể thao", "Đọc sách"
    )

    const val MAX_CONTENT_LENGTH = 1000
    const val MAX_COMMENT_LENGTH = 500
    const val MAX_MESSAGE_LENGTH = 1000
    const val MAX_BIO_LENGTH = 300
    const val MAX_DISPLAY_NAME_LENGTH = 60
    const val MAX_HANDLE_LENGTH = 30
    const val MAX_WORKPLACE_LENGTH = 100
    const val MAX_EDUCATION_LENGTH = 100
    const val MAX_CITY_LENGTH = 80
    const val MAX_SOCIAL_LENGTH = 160
    const val MAX_BIRTHDAY_LENGTH = 30
    const val MAX_PHONE_LENGTH = 25
    const val MAX_NOTE_LENGTH = 120
    const val MAX_URL_LENGTH = 500
    const val MAX_TAGS = 8
    const val MAX_HOBBIES = 8
    const val MAX_HOBBY_LENGTH = 30
    const val MAX_AVATAR_BASE64_CHARS = 150_000
    const val MAX_COVER_BASE64_CHARS = 210_000
    const val MAX_ATTACHMENT_BASE64_CHARS = 240_000
}

@Keep
@IgnoreExtraProperties
data class MemberProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val avatarData: String = "",
    val coverData: String = "",
    val role: String = "Thành viên",
    val coverKey: String = "hero",
    val workplace: String = "",
    val education: String = "",
    val currentCity: String = "",
    val hometown: String = "",
    val relationship: String = "",
    val website: String = "",
    val socialLinks: String = "",
    val birthday: String = "",
    val phone: String = "",
    val featuredNote: String = "",
    val hobbies: List<String> = emptyList(),
    val visibility: String = "public",
    val followerCount: Long = 0L,
    val followingCount: Long = 0L,
    val postCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorRole: String = "Thành viên",
    val authorAvatarUrl: String = "",
    val content: String = "",
    val category: String = "Thảo luận",
    val coverKey: String = "none",
    val mediaUrl: String = "",
    val tags: List<String> = emptyList(),
    val visibility: String = "public",
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorRole: String = "Thành viên",
    val authorAvatarUrl: String = "",
    val text: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetUserId: String = "",
    val targetName: String = "",
    val targetHandle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityNotification(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val type: String = "welcome",
    val message: String = "",
    val targetPostId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val memberAId: String = "",
    val memberAName: String = "",
    val memberAHandle: String = "",
    val memberAAvatar: String = "",
    val memberBId: String = "",
    val memberBName: String = "",
    val memberBHandle: String = "",
    val memberBAvatar: String = "",
    val lastMessageText: String = "",
    val lastMessageType: String = "text",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherUserId(myUid: String): String = if (memberAId == myUid) memberBId else memberAId
    fun otherName(myUid: String): String = if (memberAId == myUid) memberBName else memberAName
    fun otherHandle(myUid: String): String = if (memberAId == myUid) memberBHandle else memberAHandle
    fun otherAvatar(myUid: String): String = if (memberAId == myUid) memberBAvatar else memberAAvatar
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val type: String = "text",
    val text: String = "",
    val attachmentUrl: String = "",
    val attachmentName: String = "",
    val attachmentSize: String = "",
    val attachmentMime: String = "",
    val attachmentData: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val callerId: String = "",
    val callerName: String = "",
    val callerAvatarUrl: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeAvatarUrl: String = "",
    val callType: String = "voice",
    val status: String = "ringing",
    val durationSeconds: Long = 0L,
    val offerSdp: String = "",
    val answerSdp: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherName(myUid: String): String = if (callerId == myUid) calleeName else callerName
    fun otherAvatar(myUid: String): String = if (callerId == myUid) calleeAvatarUrl else callerAvatarUrl
    fun otherId(myUid: String): String = if (callerId == myUid) calleeId else callerId
}

@Keep
@IgnoreExtraProperties
data class IceCandidateRecord(
    @DocumentId val id: String = "",
    val callId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
    val sdp: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

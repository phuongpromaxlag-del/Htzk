package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Bạn cần đăng nhập bằng Google trước khi nhắn tin.")
        }
        return uid
    }

    private fun isValidHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.isEmpty() || (trimmed.startsWith("https://") && trimmed.length <= HtzkConstants.MAX_URL_LENGTH)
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

    fun conversationIdFor(uidA: String, uidB: String): String =
        if (uidA <= uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"

    fun observeConversations(currentUserId: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantIds", currentUserId)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeMessages(currentUserId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        if (conversationId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantIds", currentUserId)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeCalls(currentUserId: String): Flow<List<CallRecord>> = flow {
        val path = "calls"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantIds", currentUserId)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    private fun buildSortedMembers(me: MemberProfile, other: MemberProfile): Pair<MemberProfile, MemberProfile> =
        if (me.userId <= other.userId) me to other else other to me

    private suspend fun upsertConversationHeader(
        convId: String,
        me: MemberProfile,
        other: MemberProfile,
        lastMessageText: String,
        lastMessageType: String
    ) {
        val convRef = db.collection("conversations").document(convId)
        val snap = convRef.get().await()
        val (memberA, memberB) = buildSortedMembers(me, other)
        val participantIds = listOf(memberA.userId, memberB.userId)
        val preview = lastMessageText.take(240)

        if (snap.exists()) {
            convRef.update(
                mapOf(
                    "memberAName" to memberA.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                    "memberAHandle" to memberA.handle.ifBlank { "htzk" }.take(30),
                    "memberAAvatar" to memberA.avatarUrl.takeIf { isValidHttpsUrl(it) }.orEmpty(),
                    "memberBName" to memberB.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                    "memberBHandle" to memberB.handle.ifBlank { "htzk" }.take(30),
                    "memberBAvatar" to memberB.avatarUrl.takeIf { isValidHttpsUrl(it) }.orEmpty(),
                    "lastMessageText" to preview,
                    "lastMessageType" to lastMessageType,
                    "lastSenderId" to me.userId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val payload = mapOf<String, Any?>(
                "participantIds" to participantIds,
                "memberAId" to memberA.userId,
                "memberAName" to memberA.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                "memberAHandle" to memberA.handle.ifBlank { "htzk" }.take(30),
                "memberAAvatar" to memberA.avatarUrl.takeIf { it.isNotBlank() && isValidHttpsUrl(it) },
                "memberBId" to memberB.userId,
                "memberBName" to memberB.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                "memberBHandle" to memberB.handle.ifBlank { "htzk" }.take(30),
                "memberBAvatar" to memberB.avatarUrl.takeIf { it.isNotBlank() && isValidHttpsUrl(it) },
                "lastMessageText" to preview,
                "lastMessageType" to lastMessageType,
                "lastSenderId" to me.userId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            convRef.set(payload).await()
        }
    }

    suspend fun sendMessage(
        me: MemberProfile,
        other: MemberProfile,
        type: String,
        text: String,
        attachmentUrl: String = "",
        attachmentName: String = "",
        attachmentSize: String = "",
        attachmentMime: String = "",
        attachmentData: String = ""
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            require(other.userId.isNotBlank() && other.userId != uid) {
                "Không thể tự nhắn tin cho chính mình."
            }
            val cleanUrl = attachmentUrl.trim()
            require(isValidHttpsUrl(cleanUrl)) {
                "Liên kết đính kèm phải bắt đầu bằng https://."
            }
            require(attachmentData.length <= 260_000) {
                "Tệp đính kèm quá lớn."
            }
            val convId = conversationIdFor(uid, other.userId)
            val (memberA, memberB) = buildSortedMembers(me, other)
            val participantIds = listOf(memberA.userId, memberB.userId)
            val cleanText = text.trim().take(HtzkConstants.MAX_MESSAGE_LENGTH)

            val preview = when (type) {
                "image" -> if (cleanText.isNotEmpty()) "📷 $cleanText" else "📷 Đã gửi một hình ảnh"
                "file" -> if (attachmentName.isNotEmpty()) "📎 $attachmentName" else "📎 Đã gửi một tệp"
                "call" -> cleanText.ifEmpty { "📞 Cuộc gọi HTZK" }
                else -> cleanText
            }
            require(preview.isNotEmpty()) { "Vui lòng nhập nội dung tin nhắn." }

            path = "conversations/$convId/messages"
            upsertConversationHeader(convId, me, other, preview, type)

            val msgRef = db.collection("conversations").document(convId).collection("messages").document()
            val payload = mapOf<String, Any?>(
                "conversationId" to convId,
                "participantIds" to participantIds,
                "senderId" to uid,
                "senderName" to me.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                "type" to type,
                "text" to cleanText,
                "attachmentUrl" to cleanUrl.takeIf { it.isNotBlank() },
                "attachmentName" to attachmentName.trim().take(120).takeIf { it.isNotBlank() },
                "attachmentSize" to attachmentSize.trim().take(40).takeIf { it.isNotBlank() },
                "attachmentMime" to attachmentMime.trim().take(100).takeIf { it.isNotBlank() },
                "attachmentData" to attachmentData.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            msgRef.set(payload).await()

            sendChatNotificationBestEffort(
                recipientId = other.userId,
                actorId = uid,
                actorName = me.displayName.ifBlank { "Thành viên HTZK" },
                type = if (type == "call") "call" else "message",
                message = when (type) {
                    "image" -> "đã gửi một hình ảnh cho bạn."
                    "file" -> "đã gửi tệp ${attachmentName.ifBlank { "đính kèm" }} cho bạn."
                    "call" -> "đã gọi cho bạn trên HTZK Team."
                    else -> "đã nhắn: \"${cleanText.take(60)}\""
                }
            )
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId)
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

    suspend fun startCall(
        me: MemberProfile,
        other: MemberProfile,
        callType: String
    ): Result<CallRecord> {
        var path = "calls"
        return try {
            val uid = requireUserId()
            require(other.userId.isNotBlank() && other.userId != uid)
            val validType = if (callType == "video") "video" else "voice"
            val convId = conversationIdFor(uid, other.userId)
            val (memberA, memberB) = buildSortedMembers(me, other)
            val participantIds = listOf(memberA.userId, memberB.userId)
            val callRef = db.collection("calls").document()
            path = callRef.path

            val payload = mapOf<String, Any?>(
                "conversationId" to convId,
                "participantIds" to participantIds,
                "callerId" to uid,
                "callerName" to me.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                "callerAvatarUrl" to me.avatarUrl.takeIf { it.isNotBlank() && isValidHttpsUrl(it) },
                "calleeId" to other.userId,
                "calleeName" to other.displayName.ifBlank { "Thành viên HTZK" }.take(60),
                "calleeAvatarUrl" to other.avatarUrl.takeIf { it.isNotBlank() && isValidHttpsUrl(it) },
                "callType" to validType,
                "status" to "ringing",
                "durationSeconds" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            callRef.set(payload).await()

            val label = if (validType == "video") "Cuộc gọi video" else "Cuộc gọi thoại"
            sendMessage(
                me = me,
                other = other,
                type = "call",
                text = "📞 $label đã bắt đầu"
            )

            Result.success(
                CallRecord(
                    id = callRef.id,
                    conversationId = convId,
                    participantIds = participantIds,
                    callerId = uid,
                    callerName = me.displayName,
                    callerAvatarUrl = me.avatarUrl,
                    calleeId = other.userId,
                    calleeName = other.displayName,
                    calleeAvatarUrl = other.avatarUrl,
                    callType = validType,
                    status = "ringing",
                    durationSeconds = 0L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(callId: String, status: String, durationSeconds: Long = 0L): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to status,
                    "durationSeconds" to durationSeconds.coerceAtLeast(0L),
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

    fun observeCall(currentUserId: String, callId: String): Flow<CallRecord?> = flow {
        if (callId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "calls/$callId"
        emitAll(
            db.collection("calls").document(callId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(currentUserId, OperationType.GET, path)
        )
    }

    suspend fun updateCallOffer(callId: String, offerSdp: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            require(offerSdp.isNotBlank() && offerSdp.length <= 20_000) { "SDP offer không hợp lệ." }
            db.collection("calls").document(callId).update(
                mapOf(
                    "offerSdp" to offerSdp,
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

    suspend fun updateCallAnswer(callId: String, answerSdp: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            require(answerSdp.isNotBlank() && answerSdp.length <= 20_000) { "SDP answer không hợp lệ." }
            db.collection("calls").document(callId).update(
                mapOf(
                    "answerSdp" to answerSdp,
                    "status" to "accepted",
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

    suspend fun addIceCandidate(
        callId: String,
        participantIds: List<String>,
        sdpMid: String?,
        sdpMLineIndex: Int,
        sdp: String
    ): Result<Unit> {
        val path = "calls/$callId/candidates"
        return try {
            val uid = requireUserId()
            if (sdp.isBlank() || sdp.length > 2_000) return Result.success(Unit)
            val candRef = db.collection("calls").document(callId).collection("candidates").document()
            val payload = mapOf<String, Any?>(
                "callId" to callId,
                "participantIds" to participantIds,
                "senderId" to uid,
                "sdpMid" to sdpMid?.take(64),
                "sdpMLineIndex" to sdpMLineIndex.coerceAtLeast(0),
                "sdp" to sdp,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            candRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeIceCandidates(currentUserId: String, callId: String): Flow<List<IceCandidateRecord>> = flow {
        if (callId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "calls/$callId/candidates"
        emitAll(
            db.collection("calls").document(callId).collection("candidates")
                .whereArrayContains("participantIds", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(IceCandidateRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    private suspend fun sendChatNotificationBestEffort(
        recipientId: String,
        actorId: String,
        actorName: String,
        type: String,
        message: String
    ) {
        try {
            val notifRef = db.collection("users").document(recipientId)
                .collection("notifications").document()
            notifRef.set(
                mapOf(
                    "actorId" to actorId,
                    "actorName" to actorName.take(60),
                    "type" to type,
                    "message" to message.take(240),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$recipientId/notifications")
        }
    }
}

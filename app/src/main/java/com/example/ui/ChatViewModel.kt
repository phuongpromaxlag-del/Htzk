package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.call.HtzkWebRtcManager
import com.example.data.CallRecord
import com.example.data.ChatMessage
import com.example.data.ChatRepository
import com.example.data.Conversation
import com.example.data.MemberProfile
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.VideoTrack

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val chatRepository: ChatRepository,
    val currentUserId: String,
    private val appContext: Context
) : ViewModel() {

    private val _activeConversationId = MutableStateFlow("")
    val activeConversationId: StateFlow<String> = _activeConversationId.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _chatFeedback = MutableStateFlow<String?>(null)
    val chatFeedback: StateFlow<String?> = _chatFeedback.asStateFlow()

    private val _activeCallOverride = MutableStateFlow<CallRecord?>(null)
    val activeCallOverride: StateFlow<CallRecord?> = _activeCallOverride.asStateFlow()

    // Live WebRTC call state
    private var webRtcManager: HtzkWebRtcManager? = null
    private var activeWebRtcCallId: String? = null
    private var callDocJob: Job? = null
    private var candidatesJob: Job? = null
    private var statusBridgeJob: Job? = null
    private var connectedBridgeJob: Job? = null
    private var localVideoBridgeJob: Job? = null
    private var remoteVideoBridgeJob: Job? = null

    private val _callConnectionLabel = MutableStateFlow("Đang chuẩn bị cuộc gọi…")
    val callConnectionLabel: StateFlow<String> = _callConnectionLabel.asStateFlow()

    private val _isCallAudioConnected = MutableStateFlow(false)
    val isCallAudioConnected: StateFlow<Boolean> = _isCallAudioConnected.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _eglContext = MutableStateFlow<EglBase.Context?>(null)
    val eglContext: StateFlow<EglBase.Context?> = _eglContext.asStateFlow()

    private fun <T> Flow<T>.asUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tag", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Không thể tải dữ liệu."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        chatRepository.observeConversations(currentUserId).asUiStateFlow("conversations")

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isBlank()) flowOf(emptyList())
                else chatRepository.observeMessages(currentUserId, convId)
            }
            .asUiStateFlow("messages")

    val callsState: StateFlow<List<CallRecord>> =
        chatRepository.observeCalls(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun conversationIdFor(otherUserId: String): String =
        chatRepository.conversationIdFor(currentUserId, otherUserId)

    fun openConversation(otherUserId: String) {
        if (otherUserId.isNotBlank() && otherUserId != currentUserId) {
            _activeConversationId.value = chatRepository.conversationIdFor(currentUserId, otherUserId)
        }
    }

    fun clearChatFeedback() {
        _chatFeedback.value = null
    }

    fun showFeedback(message: String) {
        _chatFeedback.value = message
    }

    fun sendMessage(
        me: MemberProfile,
        other: MemberProfile,
        type: String,
        text: String,
        attachmentUrl: String = "",
        attachmentName: String = "",
        attachmentSize: String = "",
        attachmentMime: String = "",
        attachmentData: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSending.value = true
            chatRepository.sendMessage(
                me = me,
                other = other,
                type = type,
                text = text,
                attachmentUrl = attachmentUrl,
                attachmentName = attachmentName,
                attachmentSize = attachmentSize,
                attachmentMime = attachmentMime,
                attachmentData = attachmentData
            ).onSuccess { convId ->
                _activeConversationId.value = convId
                onSuccess()
            }.onFailure {
                _chatFeedback.value = it.localizedMessage ?: "Không thể gửi tin nhắn."
            }
            _isSending.value = false
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            chatRepository.deleteMessage(conversationId, messageId)
                .onSuccess { _chatFeedback.value = "Đã thu hồi tin nhắn." }
                .onFailure { _chatFeedback.value = "Không thể xóa tin nhắn." }
        }
    }

    private fun startWebRtcSession(call: CallRecord, asCaller: Boolean) {
        if (activeWebRtcCallId == call.id && webRtcManager != null) return
        stopWebRtcSession()
        activeWebRtcCallId = call.id
        val videoEnabled = call.callType == "video"

        val manager = HtzkWebRtcManager(
            context = appContext,
            onLocalIceCandidate = { candidate ->
                viewModelScope.launch {
                    chatRepository.addIceCandidate(
                        callId = call.id,
                        participantIds = call.participantIds,
                        sdpMid = candidate.sdpMid,
                        sdpMLineIndex = candidate.sdpMLineIndex,
                        sdp = candidate.sdp
                    )
                }
            },
            onOfferCreated = { offerSdp ->
                viewModelScope.launch {
                    chatRepository.updateCallOffer(call.id, offerSdp)
                        .onFailure {
                            _chatFeedback.value = "Không thể gửi tín hiệu gọi thoại."
                        }
                }
            },
            onAnswerCreated = { answerSdp ->
                viewModelScope.launch {
                    chatRepository.updateCallAnswer(call.id, answerSdp)
                        .onFailure {
                            _chatFeedback.value = "Không thể gửi tín hiệu nghe máy."
                        }
                }
            },
            onError = { errMsg ->
                _chatFeedback.value = errMsg
            }
        )
        webRtcManager = manager
        _eglContext.value = manager.eglBase.eglBaseContext

        statusBridgeJob = viewModelScope.launch {
            manager.connectionLabel.collect { _callConnectionLabel.value = it }
        }
        connectedBridgeJob = viewModelScope.launch {
            manager.isConnected.collect { _isCallAudioConnected.value = it }
        }
        localVideoBridgeJob = viewModelScope.launch {
            manager.localVideoTrack.collect { _localVideoTrack.value = it }
        }
        remoteVideoBridgeJob = viewModelScope.launch {
            manager.remoteVideoTrack.collect { _remoteVideoTrack.value = it }
        }

        // Observe live call document for remote offer/answer & hangup
        var handledOffer = false
        var handledAnswer = false
        callDocJob = viewModelScope.launch {
            chatRepository.observeCall(currentUserId, call.id).collect { liveCall ->
                if (liveCall == null) return@collect
                if (liveCall.status == "ended" || liveCall.status == "declined") {
                    _activeCallOverride.value = null
                    stopWebRtcSession()
                    return@collect
                }
                if (asCaller) {
                    if (!handledAnswer && liveCall.answerSdp.isNotBlank()) {
                        handledAnswer = true
                        manager.applyRemoteAnswer(liveCall.answerSdp)
                    }
                } else {
                    if (!handledOffer && liveCall.offerSdp.isNotBlank()) {
                        handledOffer = true
                        manager.answerIncomingOffer(liveCall.offerSdp, videoEnabled)
                    }
                }
            }
        }

        // Observe remote ICE candidates
        candidatesJob = viewModelScope.launch {
            chatRepository.observeIceCandidates(currentUserId, call.id).collect { candidates ->
                candidates
                    .filter { it.senderId != currentUserId }
                    .forEach { cand ->
                        manager.addRemoteIceCandidate(
                            sdpMid = cand.sdpMid.takeIf { it.isNotBlank() },
                            sdpMLineIndex = cand.sdpMLineIndex,
                            sdp = cand.sdp
                        )
                    }
            }
        }

        if (asCaller) {
            manager.startAsCaller(videoEnabled)
        } else if (call.offerSdp.isNotBlank()) {
            handledOffer = true
            manager.answerIncomingOffer(call.offerSdp, videoEnabled)
        }
    }

    private fun stopWebRtcSession() {
        callDocJob?.cancel()
        candidatesJob?.cancel()
        statusBridgeJob?.cancel()
        connectedBridgeJob?.cancel()
        localVideoBridgeJob?.cancel()
        remoteVideoBridgeJob?.cancel()
        callDocJob = null
        candidatesJob = null
        statusBridgeJob = null
        connectedBridgeJob = null
        localVideoBridgeJob = null
        remoteVideoBridgeJob = null
        webRtcManager?.dispose()
        webRtcManager = null
        activeWebRtcCallId = null
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        _eglContext.value = null
        _isCallAudioConnected.value = false
        _callConnectionLabel.value = "Đang chuẩn bị cuộc gọi…"
    }

    fun setCallMuted(muted: Boolean) {
        webRtcManager?.setMuted(muted)
    }

    fun setCallSpeaker(enabled: Boolean) {
        webRtcManager?.setSpeakerphone(enabled)
    }

    fun setCallCameraEnabled(enabled: Boolean) {
        webRtcManager?.setCameraEnabled(enabled)
    }

    fun switchCallCamera() {
        webRtcManager?.switchCamera()
    }

    fun startCall(me: MemberProfile, other: MemberProfile, callType: String) {
        viewModelScope.launch {
            chatRepository.startCall(me, other, callType)
                .onSuccess { call ->
                    _activeCallOverride.value = call
                    startWebRtcSession(call, asCaller = true)
                }
                .onFailure {
                    _chatFeedback.value = it.localizedMessage ?: "Không thể bắt đầu cuộc gọi."
                }
        }
    }

    fun acceptCall(call: CallRecord) {
        viewModelScope.launch {
            _activeCallOverride.value = call.copy(status = "accepted")
            chatRepository.updateCallStatus(call.id, "accepted", 0L)
            startWebRtcSession(call.copy(status = "accepted"), asCaller = false)
        }
    }

    fun declineCall(call: CallRecord) {
        viewModelScope.launch {
            chatRepository.updateCallStatus(call.id, "declined", 0L)
            if (_activeCallOverride.value?.id == call.id) {
                _activeCallOverride.value = null
            }
            if (activeWebRtcCallId == call.id) {
                stopWebRtcSession()
            }
        }
    }

    fun endCall(call: CallRecord, durationSeconds: Long) {
        viewModelScope.launch {
            chatRepository.updateCallStatus(call.id, "ended", durationSeconds)
            if (_activeCallOverride.value?.id == call.id) {
                _activeCallOverride.value = null
            }
            stopWebRtcSession()
        }
    }

    override fun onCleared() {
        stopWebRtcSession()
        super.onCleared()
    }

    private companion object {
        const val TAG = "HtzkChatVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}

package com.example.call

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

class HtzkWebRtcManager(
    context: Context,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onOfferCreated: (String) -> Unit,
    private val onAnswerCreated: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    val eglBase: EglBase = EglBase.create()
    private val peerConnectionFactory: PeerConnectionFactory

    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerphone: Boolean = false
    private var remoteDescriptionSet = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private val addedCandidateKeys = mutableSetOf<String>()
    private var isVideoCall = false
    private var isDisposed = false

    private val _connectionLabel = MutableStateFlow("Đang khởi tạo âm thanh…")
    val connectionLabel: StateFlow<String> = _connectionLabel.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    init {
        ensureFactoryInitialized(appContext)
        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
    }

    private fun configureAudioForCall(enableSpeaker: Boolean) {
        try {
            previousAudioMode = audioManager.mode
            @Suppress("DEPRECATION")
            previousSpeakerphone = audioManager.isSpeakerphoneOn
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            setSpeakerphone(enableSpeaker)
        } catch (e: Exception) {
            Log.w(TAG, "AudioManager setup failed", e)
        }
    }

    fun setSpeakerphone(enabled: Boolean) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (enabled) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val devices = audioManager.availableCommunicationDevices
                val device = devices.firstOrNull { it.type == targetType }
                    // Tablets typically lack an earpiece; fall back to speaker so audio stays audible.
                    ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                if (device != null) {
                    audioManager.setCommunicationDevice(device)
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = enabled
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to switch speakerphone", e)
        }
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun setCameraEnabled(enabled: Boolean) {
        _localVideoTrack.value?.setEnabled(enabled)
    }

    fun switchCamera() {
        try {
            videoCapturer?.switchCamera(null)
        } catch (e: Exception) {
            Log.w(TAG, "Camera switch failed", e)
        }
    }

    private fun createPeerConnection(videoEnabled: Boolean): PeerConnection? {
        if (peerConnection != null) return peerConnection
        isVideoCall = videoEnabled
        remoteDescriptionSet = false
        pendingRemoteCandidates.clear()
        addedCandidateKeys.clear()
        configureAudioForCall(enableSpeaker = videoEnabled)

        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun4.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = peerConnectionFactory.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null && !isDisposed) {
                        onLocalIceCandidate(candidate)
                    }
                }

                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    Log.d(TAG, "ICE state: $state")
                    when (state) {
                        PeerConnection.IceConnectionState.CHECKING -> {
                            _connectionLabel.value = "Đang kết nối âm thanh trực tiếp…"
                        }
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> {
                            _isConnected.value = true
                            _connectionLabel.value = if (isVideoCall) "Đã kết nối video & âm thanh" else "Đã kết nối thoại trực tiếp"
                        }
                        PeerConnection.IceConnectionState.DISCONNECTED -> {
                            _isConnected.value = false
                            _connectionLabel.value = "Đang thử kết nối lại…"
                        }
                        PeerConnection.IceConnectionState.FAILED -> {
                            _isConnected.value = false
                            _connectionLabel.value = "Mạng chặn P2P (khuyên dùng chung Wi-Fi / 4G mở)"
                        }
                        PeerConnection.IceConnectionState.CLOSED -> {
                            _isConnected.value = false
                        }
                        else -> Unit
                    }
                }

                override fun onTrack(transceiver: org.webrtc.RtpTransceiver?) {
                    val track = transceiver?.receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onAddStream(stream: MediaStream?) {
                    val remoteVideo = stream?.videoTracks?.firstOrNull()
                    if (remoteVideo != null) {
                        _remoteVideoTrack.value = remoteVideo
                    }
                }

                override fun onSignalingChange(p0: PeerConnection.SignalingState?) = Unit
                override fun onIceConnectionReceivingChange(p0: Boolean) = Unit
                override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) = Unit
                override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) = Unit
                override fun onRemoveStream(p0: MediaStream?) = Unit
                override fun onDataChannel(p0: DataChannel?) = Unit
                override fun onRenegotiationNeeded() = Unit
                override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) = Unit
            }
        ) ?: run {
            onError("Không thể khởi tạo kết nối WebRTC.")
            return null
        }

        // Attach local microphone track with echo cancellation & noise suppression
        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
        }
        val aSource = peerConnectionFactory.createAudioSource(audioConstraints)
        audioSource = aSource
        val aTrack = peerConnectionFactory.createAudioTrack(AUDIO_TRACK_ID, aSource).apply {
            setEnabled(true)
        }
        localAudioTrack = aTrack
        pc.addTrack(aTrack, listOf(STREAM_ID))

        // Attach local camera track for video calls
        if (videoEnabled) {
            startLocalVideoTrack(pc)
        }

        peerConnection = pc
        return pc
    }

    private fun startLocalVideoTrack(pc: PeerConnection) {
        try {
            val enumerator: CameraEnumerator = if (runCatching { Camera2Enumerator.isSupported(appContext) }.getOrDefault(false)) {
                Camera2Enumerator(appContext)
            } else {
                Camera1Enumerator(true)
            }
            val deviceName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                ?: enumerator.deviceNames.firstOrNull()
                ?: return
            val capturer = enumerator.createCapturer(deviceName, null) ?: return
            val helper = SurfaceTextureHelper.create("HtzkCaptureThread", eglBase.eglBaseContext)
            val vSource = peerConnectionFactory.createVideoSource(capturer.isScreencast)
            capturer.initialize(helper, appContext, vSource.capturerObserver)
            capturer.startCapture(640, 480, 24)
            val vTrack = peerConnectionFactory.createVideoTrack(VIDEO_TRACK_ID, vSource).apply {
                setEnabled(true)
            }
            videoCapturer = capturer
            surfaceTextureHelper = helper
            videoSource = vSource
            _localVideoTrack.value = vTrack
            pc.addTrack(vTrack, listOf(STREAM_ID))
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start local video capturer", e)
            onError("Không thể mở camera, cuộc gọi tiếp tục bằng âm thanh.")
        }
    }

    fun startAsCaller(videoEnabled: Boolean) {
        val pc = createPeerConnection(videoEnabled) ?: return
        _connectionLabel.value = "Đang đổ chuông…"
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", videoEnabled.toString()))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || isDisposed) return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        onOfferCreated(desc.description)
                    }
                    override fun onSetFailure(error: String?) {
                        onError("Lỗi thiết lập cuộc gọi: ${error ?: "unknown"}")
                    }
                }, desc)
            }

            override fun onCreateFailure(error: String?) {
                onError("Không tạo được tín hiệu gọi: ${error ?: "unknown"}")
            }
        }, constraints)
    }

    fun applyRemoteAnswer(answerSdp: String) {
        val pc = peerConnection ?: return
        if (remoteDescriptionSet || answerSdp.isBlank()) return
        val desc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingCandidates(pc)
            }
            override fun onSetFailure(error: String?) {
                Log.w(TAG, "setRemoteDescription(answer) failed: $error")
            }
        }, desc)
    }

    fun answerIncomingOffer(offerSdp: String, videoEnabled: Boolean) {
        val pc = createPeerConnection(videoEnabled) ?: return
        _connectionLabel.value = "Đang kết nối âm thanh…"
        val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingCandidates(pc)
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", videoEnabled.toString()))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null || isDisposed) return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                onAnswerCreated(desc.description)
                            }
                            override fun onSetFailure(error: String?) {
                                onError("Lỗi trả lời cuộc gọi: ${error ?: "unknown"}")
                            }
                        }, desc)
                    }

                    override fun onCreateFailure(error: String?) {
                        onError("Không tạo được tín hiệu nghe máy: ${error ?: "unknown"}")
                    }
                }, constraints)
            }

            override fun onSetFailure(error: String?) {
                onError("Không đọc được tín hiệu gọi: ${error ?: "unknown"}")
            }
        }, remoteOffer)
    }

    fun addRemoteIceCandidate(sdpMid: String?, sdpMLineIndex: Int, sdp: String) {
        val key = "${sdpMid.orEmpty()}|$sdpMLineIndex|$sdp"
        if (!addedCandidateKeys.add(key)) return
        val candidate = IceCandidate(sdpMid, sdpMLineIndex, sdp)
        val pc = peerConnection
        if (pc != null && remoteDescriptionSet) {
            pc.addIceCandidate(candidate)
        } else {
            pendingRemoteCandidates.add(candidate)
        }
    }

    private fun flushPendingCandidates(pc: PeerConnection) {
        pendingRemoteCandidates.forEach { pc.addIceCandidate(it) }
        pendingRemoteCandidates.clear()
    }

    fun dispose() {
        if (isDisposed) return
        isDisposed = true
        // Close PeerConnection before disposing tracks/sources/factory to prevent native SIGSEGV on real devices.
        runCatching { videoCapturer?.stopCapture() }
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { peerConnectionFactory.dispose() }
        runCatching { eglBase.release() }

        // Restore audio mode cleanly
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = previousSpeakerphone
            }
            audioManager.mode = previousAudioMode
        } catch (_: Exception) {
        }
        peerConnection = null
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) = Unit
        override fun onSetFailure(error: String?) = Unit
    }

    companion object {
        private const val TAG = "HtzkWebRtc"
        private const val AUDIO_TRACK_ID = "htzk_audio_0"
        private const val VIDEO_TRACK_ID = "htzk_video_0"
        private const val STREAM_ID = "htzk_stream"

        @Volatile
        private var factoryInitialized = false

        private fun ensureFactoryInitialized(context: Context) {
            if (factoryInitialized) return
            synchronized(this) {
                if (!factoryInitialized) {
                    PeerConnectionFactory.initialize(
                        PeerConnectionFactory.InitializationOptions.builder(context)
                            .setEnableInternalTracer(false)
                            .createInitializationOptions()
                    )
                    factoryInitialized = true
                }
            }
        }
    }
}

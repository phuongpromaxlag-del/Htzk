package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.VolumeMute
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.CallRecord
import com.example.data.MemberProfile
import com.example.ui.components.HtzkAvatar
import com.example.ui.theme.HtzkCoral
import com.example.ui.theme.HtzkCyan
import com.example.ui.theme.HtzkMint
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.util.Locale

@Composable
fun CallOverlay(
    currentUserId: String,
    call: CallRecord,
    otherProfile: MemberProfile?,
    connectionLabel: String,
    isAudioConnected: Boolean,
    eglContext: EglBase.Context?,
    localVideoTrack: VideoTrack?,
    remoteVideoTrack: VideoTrack?,
    onSetMuted: (Boolean) -> Unit,
    onSetSpeaker: (Boolean) -> Unit,
    onSetCameraEnabled: (Boolean) -> Unit,
    onSwitchCamera: () -> Unit,
    onAccept: (CallRecord) -> Unit,
    onDecline: (CallRecord) -> Unit,
    onEnd: (CallRecord, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val isIncomingRinging = call.status == "ringing" && call.calleeId == currentUserId
    val otherName = otherProfile?.displayName?.ifBlank { call.otherName(currentUserId) }
        ?: call.otherName(currentUserId).ifBlank { "Thành viên HTZK" }
    val otherAvatarUrl = otherProfile?.avatarUrl?.ifBlank { call.otherAvatar(currentUserId) }
        ?: call.otherAvatar(currentUserId)
    val otherAvatarData = otherProfile?.avatarData ?: ""

    if (isIncomingRinging) {
        // Floating in-app incoming call banner
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.5.dp, HtzkCyan),
            shadowElevation = 10.dp,
            modifier = modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("incoming_call_banner")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HtzkAvatar(
                    displayName = otherName,
                    avatarUrl = otherAvatarUrl,
                    avatarData = otherAvatarData,
                    size = 48.dp,
                    showRing = true
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = otherName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (call.callType == "video") "Cuộc gọi video đến • HTZK" else "Cuộc gọi thoại đến • HTZK",
                        style = MaterialTheme.typography.bodySmall,
                        color = HtzkCyan
                    )
                }
                IconButton(
                    onClick = { onDecline(call) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(HtzkCoral)
                        .testTag("call_decline_button")
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "Từ chối cuộc gọi", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = { onAccept(call) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(HtzkMint)
                        .testTag("call_accept_button")
                ) {
                    Icon(
                        imageVector = if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                        contentDescription = "Chấp nhận cuộc gọi",
                        tint = Color.Black
                    )
                }
            }
        }
        return
    }

    var elapsedSeconds by remember(call.id, call.status) { mutableLongStateOf(0L) }
    var isMuted by remember(call.id) { mutableStateOf(false) }
    var isSpeakerOn by remember(call.id) { mutableStateOf(call.callType == "video") }
    var isCameraOn by remember(call.id) { mutableStateOf(call.callType == "video") }

    LaunchedEffect(call.id, call.status, isAudioConnected) {
        if (call.status == "accepted" || isAudioConnected) {
            while (true) {
                delay(1000L)
                elapsedSeconds += 1L
            }
        }
    }

    val pulse = rememberInfiniteTransition(label = "call_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "ring_scale"
    )

    val formattedDuration = remember(elapsedSeconds) {
        val m = elapsedSeconds / 60
        val s = elapsedSeconds % 60
        String.format(Locale.US, "%02d:%02d", m, s)
    }

    val statusText = when {
        call.status == "declined" -> "Cuộc gọi bị từ chối"
        call.status == "ended" -> "Cuộc gọi đã kết thúc"
        isAudioConnected -> "$connectionLabel • $formattedDuration"
        call.status == "accepted" -> "$connectionLabel • $formattedDuration"
        else -> connectionLabel
    }

    val isVideoCall = call.callType == "video"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1220), Color(0xFF0F172A), Color(0xFF0B0E14))
                )
            )
            .testTag("active_call_overlay")
    ) {
        // Remote full-screen video stream when available
        if (isVideoCall && eglContext != null && remoteVideoTrack != null) {
            WebRtcVideoView(
                track = remoteVideoTrack,
                eglContext = eglContext,
                mirror = false,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.45f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.55f)
                            )
                        )
                    )
            )
        }

        // Top status pill
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 20.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = (if (isAudioConnected) HtzkMint else HtzkCyan).copy(alpha = 0.18f),
                border = BorderStroke(1.dp, (if (isAudioConnected) HtzkMint else HtzkCyan).copy(alpha = 0.55f))
            ) {
                Text(
                    text = if (isVideoCall) "CUỘC GỌI VIDEO TRỰC TIẾP • HTZK" else "CUỘC GỌI THOẠI TRỰC TIẾP • HTZK",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAudioConnected) HtzkMint else HtzkCyan,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
        }

        // Center avatar for voice calls or waiting video
        if (!isVideoCall || remoteVideoTrack == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(
                                (if (isAudioConnected) HtzkMint else HtzkCyan).copy(alpha = 0.16f)
                            )
                    )
                    HtzkAvatar(
                        displayName = otherName,
                        avatarUrl = otherAvatarUrl,
                        avatarData = otherAvatarData,
                        size = 116.dp,
                        showRing = true
                    )
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = otherName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isAudioConnected) "Micro đang hoạt động • Nói chuyện trực tiếp" else statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isAudioConnected) HtzkMint else Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
        }

        // Local camera PiP preview for video calls
        if (isVideoCall && eglContext != null && localVideoTrack != null && isCameraOn) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, HtzkCyan),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(top = 88.dp, end = 16.dp)
                    .size(width = 104.dp, height = 148.dp)
            ) {
                WebRtcVideoView(
                    track = localVideoTrack,
                    eglContext = eglContext,
                    mirror = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Bottom real call controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .fillMaxWidth()
                .padding(bottom = 28.dp, start = 12.dp, end = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CallControlButton(
                icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                label = if (isMuted) "Bật mic" else "Tắt mic",
                active = isMuted,
                onClick = {
                    val next = !isMuted
                    isMuted = next
                    onSetMuted(next)
                }
            )
            CallControlButton(
                icon = if (isSpeakerOn) Icons.Filled.VolumeUp else Icons.Outlined.VolumeMute,
                label = if (isSpeakerOn) "Loa ngoài" else "Loa trong",
                active = isSpeakerOn,
                onClick = {
                    val next = !isSpeakerOn
                    isSpeakerOn = next
                    onSetSpeaker(next)
                }
            )
            if (isVideoCall) {
                CallControlButton(
                    icon = if (isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                    label = if (isCameraOn) "Tắt cam" else "Bật cam",
                    active = !isCameraOn,
                    onClick = {
                        val next = !isCameraOn
                        isCameraOn = next
                        onSetCameraEnabled(next)
                    }
                )
                CallControlButton(
                    icon = Icons.Filled.Cameraswitch,
                    label = "Đổi cam",
                    active = false,
                    onClick = onSwitchCamera
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = { onEnd(call, elapsedSeconds) },
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(HtzkCoral)
                        .testTag("call_end_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "Kết thúc cuộc gọi",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Kết thúc",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun WebRtcVideoView(
    track: VideoTrack,
    eglContext: EglBase.Context,
    mirror: Boolean,
    modifier: Modifier = Modifier
) {
    var rendererRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(track, rendererRef) {
        val renderer = rendererRef
        if (renderer != null) {
            track.addSink(renderer)
        }
        onDispose {
            if (renderer != null) {
                runCatching { track.removeSink(renderer) }
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                runCatching { init(eglContext, null) }
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setMirror(mirror)
                rendererRef = this
            }
        },
        update = { view ->
            view.setMirror(mirror)
        },
        onRelease = { view ->
            runCatching { track.removeSink(view) }
            runCatching { view.release() }
            rendererRef = null
        },
        modifier = modifier
    )
}

@Composable
private fun CallControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (active) Color.White else Color.White.copy(alpha = 0.16f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF0F172A) else Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f)
        )
    }
}

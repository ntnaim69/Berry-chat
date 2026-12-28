package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.WebRtcCallManager
import com.example.model.CallSession
import com.example.model.CallStatus
import com.example.model.PublicProfile
import com.example.ui.components.BerryAvatar
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.formatDurationSec
import com.example.ui.theme.BerryNeonCyan
import kotlinx.coroutines.flow.MutableStateFlow
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

private val CallDarkBg = Color(0xFF050C1B)
private val CallAnswerGreen = Color(0xFF10B981)
private val CallEndRed = Color(0xFFEF4444)

@Composable
fun CallScreen(
    call: CallSession,
    myUid: String,
    peerProfile: PublicProfile?,
    callManager: WebRtcCallManager?,
    elapsedSec: Int,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleScreenShare: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler { /* Block accidental back navigation during an active call */ }

    val fallbackBool = remember { MutableStateFlow(false) }
    val fallbackStr = remember { MutableStateFlow("Connecting…") }
    val fallbackTrack = remember { MutableStateFlow<VideoTrack?>(null) }

    val isMuted by (callManager?.isMuted ?: fallbackBool).collectAsStateWithLifecycle()
    val isSpeakerOn by (callManager?.isSpeakerOn ?: fallbackBool).collectAsStateWithLifecycle()
    val isCameraEnabled by (callManager?.isCameraEnabled ?: fallbackBool).collectAsStateWithLifecycle()
    val isScreenSharing by (callManager?.isScreenSharing ?: fallbackBool).collectAsStateWithLifecycle()
    val connectionState by (callManager?.connectionState ?: fallbackStr).collectAsStateWithLifecycle()
    val localVideoTrack by (callManager?.localVideoTrack ?: fallbackTrack).collectAsStateWithLifecycle()
    val remoteVideoTrack by (callManager?.remoteVideoTrack ?: fallbackTrack).collectAsStateWithLifecycle()

    val isIncomingRinging = !call.isCaller(myUid) && call.status == CallStatus.RINGING && callManager == null
    val isVideo = call.isVideo()
    val peerName = peerProfile?.fullName?.takeIf { it.isNotBlank() } ?: "My Chat Member"

    val statusText = when {
        isIncomingRinging -> if (isVideo) "Incoming video call…" else "Incoming audio call…"
        call.status == CallStatus.RINGING -> if (isVideo) "Calling (video)…" else "Calling…"
        connectionState == "Connected" -> formatDurationSec(elapsedSec)
        elapsedSec > 0 -> "${connectionState} • ${formatDurationSec(elapsedSec)}"
        else -> connectionState
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF071B40),
                        0.42f to Color(0xFF0C224A),
                        0.78f to Color(0xFF06132E),
                        1.0f to CallDarkBg,
                    ),
                ),
            )
            .testTag("call_screen"),
    ) {
        // Remote Video Surface
        if (isVideo && callManager != null && remoteVideoTrack != null) {
            WebRtcVideoSurface(
                track = remoteVideoTrack,
                eglContext = callManager.eglBase.eglBaseContext,
                mirror = false,
                overlay = false,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.55f),
                            0.3f to Color.Transparent,
                            0.7f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.65f),
                        ),
                    ),
            )
        } else {
            // Audio / Waiting centered avatar with double pulsing liquid-glass halo rings
            val transition = rememberInfiniteTransition(label = "callPulse")
            val scaleOuter by transition.animateFloat(
                initialValue = 1.0f,
                targetValue = if (call.status == CallStatus.RINGING) 1.32f else 1.12f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1500),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "outerHaloScale",
            )
            val scaleInner by transition.animateFloat(
                initialValue = 0.98f,
                targetValue = if (call.status == CallStatus.RINGING) 1.16f else 1.06f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1100),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "innerHaloScale",
            )
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(168.dp)
                            .scale(scaleOuter)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        BerryNeonCyan.copy(alpha = 0.16f),
                                        Color(0xFF0084FF).copy(alpha = 0.06f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .scale(scaleInner)
                            .clip(CircleShape)
                            .background(Color(0xFF0084FF).copy(alpha = 0.18f))
                            .border(1.dp, BerryNeonCyan.copy(alpha = 0.35f), CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .size(124.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, Color(0xFF38BDF8).copy(alpha = 0.85f), CircleShape)
                            .padding(4.dp),
                    ) {
                        BerryAvatar(
                            photoData = peerProfile?.photoData,
                            displayName = peerName,
                            size = 116.dp,
                            borderColor = CallDarkBg,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF93C5FD),
                )
            }
        }

        // Top caller badge when remote video is visible
        if (isVideo && remoteVideoTrack != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }

        if (isScreenSharing) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = BerryNeonCyan.copy(alpha = 0.22f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ScreenShare,
                        contentDescription = null,
                        tint = BerryNeonCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Sharing your screen",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Local Video PiP
        if (isVideo && callManager != null && localVideoTrack != null && isCameraEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 14.dp, end = 16.dp)
                    .size(width = 112.dp, height = 156.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .background(Color.Black),
            ) {
                WebRtcVideoSurface(
                    track = localVideoTrack,
                    eglContext = callManager.eglBase.eglBaseContext,
                    mirror = true,
                    overlay = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Bottom Controls
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isIncomingRinging) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CallActionButton(
                        icon = Icons.Rounded.CallEnd,
                        contentDescription = stringResource(R.string.cd_end_call),
                        label = "Decline",
                        background = CallEndRed,
                        sizeDp = 68,
                        tag = "call_decline_button",
                        onClick = onDecline,
                    )
                    CallActionButton(
                        icon = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        contentDescription = stringResource(R.string.cd_answer_call),
                        label = "Answer",
                        background = CallAnswerGreen,
                        sizeDp = 68,
                        tag = "call_answer_button",
                        onClick = onAccept,
                    )
                }
            } else {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(36.dp),
                    tintColor = Color(0xFF091A3A),
                    tintAlpha = 0.74f,
                    borderAlpha = 0.48f,
                    elevation = 16.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CallActionButton(
                            icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.cd_mute_mic),
                            label = if (isMuted) "Unmute" else "Mute",
                            background = if (isMuted) Color.White else Color.White.copy(alpha = 0.16f),
                            iconTint = if (isMuted) CallDarkBg else Color.White,
                            tag = "call_mute_button",
                            onClick = onToggleMute,
                        )
                        CallActionButton(
                            icon = if (isSpeakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeDown,
                            contentDescription = stringResource(R.string.cd_toggle_speaker),
                            label = "Speaker",
                            background = if (isSpeakerOn) Color.White else Color.White.copy(alpha = 0.16f),
                            iconTint = if (isSpeakerOn) CallDarkBg else Color.White,
                            tag = "call_speaker_button",
                            onClick = onToggleSpeaker,
                        )
                        if (isVideo) {
                            CallActionButton(
                                icon = if (isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                contentDescription = stringResource(R.string.cd_toggle_camera),
                                label = if (isCameraEnabled) "Cam" else "Cam Off",
                                background = if (!isCameraEnabled) Color.White else Color.White.copy(alpha = 0.16f),
                                iconTint = if (!isCameraEnabled) CallDarkBg else Color.White,
                                sizeDp = 48,
                                tag = "call_camera_button",
                                onClick = onToggleCamera,
                            )
                            CallActionButton(
                                icon = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.cd_switch_camera),
                                label = "Flip",
                                background = Color.White.copy(alpha = 0.16f),
                                sizeDp = 48,
                                tag = "call_switch_camera_button",
                                onClick = onSwitchCamera,
                            )
                        }
                        if (callManager != null) {
                            CallActionButton(
                                icon = if (isScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                                contentDescription = if (isScreenSharing) "Stop screen share" else "Share screen",
                                label = if (isScreenSharing) "Stop" else "Share",
                                background = if (isScreenSharing) BerryNeonCyan else Color.White.copy(alpha = 0.16f),
                                iconTint = if (isScreenSharing) CallDarkBg else Color.White,
                                sizeDp = 48,
                                tag = "call_screen_share_button",
                                onClick = onToggleScreenShare,
                            )
                        }
                        CallActionButton(
                            icon = Icons.Rounded.CallEnd,
                            contentDescription = stringResource(R.string.cd_end_call),
                            label = "End",
                            background = CallEndRed,
                            sizeDp = 48,
                            tag = "call_end_button",
                            onClick = onEnd,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallActionButton(
    icon: ImageVector,
    contentDescription: String,
    label: String,
    background: Color,
    iconTint: Color = Color.White,
    sizeDp: Int = 52,
    tag: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(background)
                .clickable(onClick = onClick)
                .testTag(tag),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size((sizeDp * 0.48f).dp),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.86f),
        )
    }
}

@Composable
private fun WebRtcVideoSurface(
    track: VideoTrack?,
    eglContext: EglBase.Context,
    mirror: Boolean,
    overlay: Boolean,
    modifier: Modifier = Modifier,
) {
    var rendererRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(rendererRef, track) {
        val r = rendererRef
        if (r != null && track != null) {
            runCatching { track.addSink(r) }
        }
        onDispose {
            if (r != null && track != null) {
                runCatching { track.removeSink(r) }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { rendererRef?.release() }
            rendererRef = null
        }
    }

    AndroidView(
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                init(eglContext, null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setMirror(mirror)
                if (overlay) setZOrderMediaOverlay(true)
                rendererRef = this
            }
        },
        modifier = modifier,
    )
}

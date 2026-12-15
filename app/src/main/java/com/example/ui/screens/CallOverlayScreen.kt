package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CallSession
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidGlassMeshBackground
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.UniversMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.cinematicBreathing
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.DynamicIslandDarkSurface
import com.example.ui.theme.IosGreen
import com.example.ui.theme.IosRed
import com.example.ui.viewmodel.ActiveCallUiState
import com.example.ui.viewmodel.CallConnectionPhase
import kotlinx.coroutines.flow.StateFlow
import org.webrtc.SurfaceViewRenderer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val CallStageBgBottom = Color(0xFF000000)
private val CallControlSurface = Color(0xFF202024)

@Composable
fun CallHostOverlay(
    currentUserId: String,
    incomingCall: CallSession?,
    callState: ActiveCallUiState,
    durationSecondsFlow: StateFlow<Long>? = null,
    audioLevelFlow: StateFlow<Float>? = null,
    onAcceptIncoming: (CallSession) -> Unit,
    onDeclineIncoming: (CallSession) -> Unit,
    onHangUp: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onCycleQuality: () -> Unit,
    onSetMinimized: (Boolean) -> Unit,
    onAttachLocalRenderer: (SurfaceViewRenderer) -> Unit,
    onDetachLocalRenderer: (SurfaceViewRenderer) -> Unit,
    onAttachRemoteRenderer: (SurfaceViewRenderer) -> Unit,
    onDetachRemoteRenderer: (SurfaceViewRenderer) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSession = callState.session

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = activeSession != null && !callState.isMinimized,
            enter = fadeIn(tween(220, easing = UniversMotion.FluidOutEasing)) +
                slideInVertically(tween(240, easing = UniversMotion.FluidOutEasing)) { it / 12 },
            exit = fadeOut(tween(180, easing = UniversMotion.FluidOutEasing)) +
                slideOutVertically(tween(200, easing = UniversMotion.FluidOutEasing)) { it / 12 }
        ) {
            if (activeSession != null) {
                BackHandler {
                    onSetMinimized(true)
                }
                ActiveCallFullScreen(
                    currentUserId = currentUserId,
                    session = activeSession,
                    callState = callState,
                    durationSecondsFlow = durationSecondsFlow,
                    audioLevelFlow = audioLevelFlow,
                    onHangUp = onHangUp,
                    onToggleMute = onToggleMute,
                    onToggleSpeaker = onToggleSpeaker,
                    onToggleCamera = onToggleCamera,
                    onSwitchCamera = onSwitchCamera,
                    onCycleQuality = onCycleQuality,
                    onMinimize = { onSetMinimized(true) },
                    onAttachLocalRenderer = onAttachLocalRenderer,
                    onDetachLocalRenderer = onDetachLocalRenderer,
                    onAttachRemoteRenderer = onAttachRemoteRenderer,
                    onDetachRemoteRenderer = onDetachRemoteRenderer
                )
            }
        }

        AnimatedVisibility(
            visible = activeSession != null && callState.isMinimized,
            enter = fadeIn(tween(180, easing = UniversMotion.FluidOutEasing)) +
                slideInVertically(tween(220, easing = UniversMotion.FluidOutEasing)) { -it },
            exit = fadeOut(tween(150, easing = UniversMotion.FluidOutEasing)) +
                slideOutVertically(tween(180, easing = UniversMotion.FluidOutEasing)) { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp, start = 16.dp, end = 16.dp)
        ) {
            if (activeSession != null) {
                MinimizedCallIslandBar(
                    currentUserId = currentUserId,
                    session = activeSession,
                    callState = callState,
                    durationSecondsFlow = durationSecondsFlow,
                    audioLevelFlow = audioLevelFlow,
                    onExpand = { onSetMinimized(false) },
                    onHangUp = onHangUp
                )
            }
        }

        AnimatedVisibility(
            visible = incomingCall != null && activeSession == null,
            enter = fadeIn(tween(220, easing = UniversMotion.FluidOutEasing)) +
                slideInVertically(tween(240, easing = UniversMotion.FluidOutEasing)) { -it / 8 },
            exit = fadeOut(tween(180, easing = UniversMotion.FluidOutEasing)) +
                slideOutVertically(tween(200, easing = UniversMotion.FluidOutEasing)) { -it / 8 }
        ) {
            if (incomingCall != null) {
                IncomingCallFullOverlay(
                    callSession = incomingCall,
                    onAccept = { onAcceptIncoming(incomingCall) },
                    onDecline = { onDeclineIncoming(incomingCall) }
                )
            }
        }
    }
}

@Composable
private fun NeutralCallBackdrop(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassMeshBackground(modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x66000000),
                            Color(0xAA000000)
                        )
                    )
                )
        )
    }
}

@Composable
private fun ActiveCallFullScreen(
    currentUserId: String,
    session: CallSession,
    callState: ActiveCallUiState,
    durationSecondsFlow: StateFlow<Long>?,
    audioLevelFlow: StateFlow<Float>?,
    onHangUp: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onCycleQuality: () -> Unit,
    onMinimize: () -> Unit,
    onAttachLocalRenderer: (SurfaceViewRenderer) -> Unit,
    onDetachLocalRenderer: (SurfaceViewRenderer) -> Unit,
    onAttachRemoteRenderer: (SurfaceViewRenderer) -> Unit,
    onDetachRemoteRenderer: (SurfaceViewRenderer) -> Unit
) {
    val haptics = rememberIosHaptics()
    val reduceMotion = LocalReduceMotion.current
    val peerName = session.peerNameFor(currentUserId)
    val peerPhoto = session.peerPhotoUrlFor(currentUserId)
    val isVideo = session.isVideoCall

    var cameraFlipCount by remember { mutableIntStateOf(0) }
    val cameraFlipAngle = remember { Animatable(0f) }
    LaunchedEffect(cameraFlipCount, reduceMotion) {
        if (cameraFlipCount > 0 && !reduceMotion) {
            cameraFlipAngle.animateTo(
                targetValue = cameraFlipCount * 180f,
                animationSpec = Motion.bouncySpring()
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CallStageBgBottom)
    ) {
        if (isVideo) {
            RemoteVideoRendererSurface(
                onAttach = onAttachRemoteRenderer,
                onDetach = onDetachRemoteRenderer,
                modifier = Modifier.fillMaxSize()
            )
            if (!callState.hasRemoteVideo || callState.phase != CallConnectionPhase.CONNECTED) {
                NeutralCallBackdrop()
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CalmAvatarCallStage(
                        name = peerName,
                        photoUrl = peerPhoto,
                        phase = callState.phase,
                        durationSecondsFlow = durationSecondsFlow,
                        audioLevelFlow = audioLevelFlow,
                        showVoiceEqualizer = false
                    )
                }
            }
        } else {
            NeutralCallBackdrop()
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CalmAvatarCallStage(
                    name = peerName,
                    photoUrl = peerPhoto,
                    phase = callState.phase,
                    durationSecondsFlow = durationSecondsFlow,
                    audioLevelFlow = audioLevelFlow,
                    showVoiceEqualizer = callState.phase == CallConnectionPhase.CONNECTED && !callState.isMuted
                )
            }
        }

        // Top Clean Call Bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptics.lightTap()
                    onMinimize()
                },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(CallControlSurface)
                    .testTag("call_minimize_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Minimize call",
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(12.dp)
                    )
                    CallPhaseOrDurationText(
                        phase = callState.phase,
                        durationSecondsFlow = durationSecondsFlow,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            if (isVideo) {
                Surface(
                    shape = CircleShape,
                    color = CallControlSurface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .minimumInteractiveComponentSize()
                        .clickable {
                            haptics.selectionTick()
                            onCycleQuality()
                        }
                        .testTag("call_quality_toggle_button")
                ) {
                    Text(
                        text = callState.qualityPreset.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Local Self-View PIP Card (Video Calls) with animated appear/disappear and 3D camera flip kick
        AnimatedVisibility(
            visible = isVideo && callState.isCameraEnabled,
            enter = fadeIn(Motion.fastTween()) + scaleIn(initialScale = 0.84f, animationSpec = Motion.defaultSpring()),
            exit = fadeOut(Motion.fastTween()) + scaleOut(targetScale = 0.84f, animationSpec = Motion.fastTween()),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 132.dp)
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        if (!reduceMotion) {
                            rotationY = cameraFlipAngle.value
                            cameraDistance = 14f * density
                        }
                    }
                    .size(width = 112.dp, height = 158.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(DynamicIslandDarkSurface)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) {
                LocalVideoRendererSurface(
                    onAttach = onAttachLocalRenderer,
                    onDetach = onDetachLocalRenderer,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptics.selectionTick()
                            cameraFlipCount += 1
                            onSwitchCamera()
                        }
                        .testTag("call_pip_flip_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = "Flip camera",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom Liquid Glass Control Bar
        GlassSurface(
            shape = RoundedCornerShape(30.dp),
            tintColor = Color(0xFF101012),
            tintAlpha = 0.56f,
            enableBlur = false,
            shadowElevation = 0.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallControlCircleButton(
                    icon = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    label = if (callState.isMuted) "Unmute" else "Mute",
                    active = callState.isMuted,
                    onClick = {
                        haptics.selectionTick()
                        onToggleMute()
                    },
                    testTag = "call_mute_button"
                )

                CallControlCircleButton(
                    icon = if (callState.isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    label = if (callState.isSpeakerOn) "Speaker" else "Audio",
                    active = callState.isSpeakerOn,
                    onClick = {
                        haptics.selectionTick()
                        onToggleSpeaker()
                    },
                    testTag = "call_speaker_button"
                )

                if (isVideo) {
                    CallControlCircleButton(
                        icon = if (callState.isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        label = if (callState.isCameraEnabled) "Video" else "Off",
                        active = !callState.isCameraEnabled,
                        onClick = {
                            haptics.selectionTick()
                            onToggleCamera()
                        },
                        testTag = "call_camera_button"
                    )

                    CallControlCircleButton(
                        icon = Icons.Rounded.Cameraswitch,
                        label = "Flip",
                        active = false,
                        onClick = {
                            haptics.selectionTick()
                            cameraFlipCount += 1
                            onSwitchCamera()
                        },
                        testTag = "call_flip_camera_button"
                    )
                }

                CallControlCircleButton(
                    icon = Icons.Rounded.CallEnd,
                    label = "End",
                    active = false,
                    containerColor = IosRed,
                    iconTint = Color.White,
                    onClick = {
                        haptics.impactMedium()
                        onHangUp()
                    },
                    testTag = "call_end_button"
                )
            }
        }
    }
}

@Composable
private fun IncomingCallFullOverlay(
    callSession: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val haptics = rememberIosHaptics()
    val reduceMotion = LocalReduceMotion.current

    Box(modifier = Modifier.fillMaxSize()) {
        NeutralCallBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(
                        if (callSession.isVideoCall) R.string.incoming_video_call
                        else R.string.incoming_voice_call
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.88f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                GlassSurface(
                    shape = CircleShape,
                    tintColor = Color(0xFF141418),
                    tintAlpha = 0.54f,
                    enableBlur = false,
                    shadowElevation = 0.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "End-to-end encrypted",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            CalmAvatarCallStage(
                name = callSession.callerName.orEmpty().ifBlank { "Member" },
                photoUrl = callSession.callerPhotoUrl,
                phase = CallConnectionPhase.RINGING_OUTGOING,
                durationSecondsFlow = null,
                audioLevelFlow = null,
                showVoiceEqualizer = false,
                staticLabelOverride = "Ringing…"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .bouncyPressScale(0.92f)
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(IosRed)
                                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .clickable {
                                    haptics.impactMedium()
                                    onDecline()
                                }
                                .testTag("incoming_call_decline_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = stringResource(R.string.decline_call),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.decline_call),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!reduceMotion) {
                            AcceptCallPulsingHalo()
                        }
                        Box(
                            modifier = Modifier
                                .bouncyPressScale(0.92f)
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(IosGreen)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .clickable {
                                    haptics.success()
                                    onAccept()
                                }
                                .testTag("incoming_call_accept_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (callSession.isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                contentDescription = stringResource(R.string.accept_call),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.accept_call),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.94f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun AcceptCallPulsingHalo() {
    val haloTransition = rememberInfiniteTransition(label = "accept_halo")
    val acceptHaloProgress = haloTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "accept_halo_progress"
    )
    Box(
        modifier = Modifier
            .size(68.dp)
            .graphicsLayer {
                val p = acceptHaloProgress.value
                val s = 1f + p * 0.36f
                scaleX = s
                scaleY = s
                alpha = (1f - p) * 0.55f
            }
            .border(2.dp, IosGreen, CircleShape)
    )
}

@Composable
private fun MinimizedCallIslandBar(
    currentUserId: String,
    session: CallSession,
    callState: ActiveCallUiState,
    durationSecondsFlow: StateFlow<Long>?,
    audioLevelFlow: StateFlow<Float>?,
    onExpand: () -> Unit,
    onHangUp: () -> Unit
) {
    val haptics = rememberIosHaptics()
    val reduceMotion = LocalReduceMotion.current
    val isConnected = callState.phase == CallConnectionPhase.CONNECTED

    GlassSurface(
        shape = CircleShape,
        tintColor = Color(0xFF101012),
        tintAlpha = 0.82f,
        enableBlur = false,
        shadowElevation = 0.dp,
        pressScale = 0.97f,
        onClick = {
            haptics.lightTap()
            onExpand()
        },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("minimized_call_pill")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = session.peerNameFor(currentUserId),
                photoUrl = session.peerPhotoUrlFor(currentUserId),
                size = 38.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.peerNameFor(currentUserId),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    PulsingLiveGreenDot(reduceMotion = reduceMotion)
                    MinimizedCallStatusText(
                        phase = callState.phase,
                        durationSecondsFlow = durationSecondsFlow
                    )
                }
            }
            if (isConnected && !callState.isMuted && !reduceMotion) {
                Box(modifier = Modifier.padding(end = 10.dp)) {
                    LiveVoiceEqualizerBars(audioLevelFlow = audioLevelFlow)
                }
            }
            Surface(
                shape = CircleShape,
                color = IosRed,
                modifier = Modifier
                    .bouncyPressScale(0.92f)
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable {
                        haptics.impactMedium()
                        onHangUp()
                    }
                    .testTag("minimized_call_hangup_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = stringResource(R.string.end_call),
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PulsingLiveGreenDot(reduceMotion: Boolean) {
    if (reduceMotion) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(IosGreen)
        )
        return
    }
    val pulseTransition = rememberInfiniteTransition(label = "island_live_dot")
    val dotAlpha = pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = Motion.SoftInOutEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )
    Box(
        modifier = Modifier
            .size(7.dp)
            .graphicsLayer { alpha = dotAlpha.value }
            .clip(CircleShape)
            .background(IosGreen)
    )
}

@Composable
private fun CallPhaseOrDurationText(
    phase: CallConnectionPhase,
    durationSecondsFlow: StateFlow<Long>?,
    style: TextStyle,
    color: Color,
    staticLabelOverride: String? = null
) {
    val label = if (staticLabelOverride != null) {
        staticLabelOverride
    } else if (phase == CallConnectionPhase.CONNECTED && durationSecondsFlow != null) {
        val durationSec by durationSecondsFlow.collectAsStateWithLifecycle()
        formatCallDuration(durationSec)
    } else {
        phase.label
    }
    Text(
        text = label,
        style = style,
        color = color
    )
}

@Composable
private fun MinimizedCallStatusText(
    phase: CallConnectionPhase,
    durationSecondsFlow: StateFlow<Long>?
) {
    val prefix = if (phase == CallConnectionPhase.CONNECTED && durationSecondsFlow != null) {
        val durationSec by durationSecondsFlow.collectAsStateWithLifecycle()
        formatCallDuration(durationSec)
    } else {
        phase.label
    }
    Text(
        text = "$prefix · Tap to return",
        style = MaterialTheme.typography.labelSmall,
        color = IosGreen,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun CalmAvatarCallStage(
    name: String,
    photoUrl: String?,
    phase: CallConnectionPhase,
    durationSecondsFlow: StateFlow<Long>?,
    audioLevelFlow: StateFlow<Float>?,
    showVoiceEqualizer: Boolean,
    staticLabelOverride: String? = null
) {
    val reduceMotion = LocalReduceMotion.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 24.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
            if (!reduceMotion) {
                CallSonarRippleCanvas(modifier = Modifier.fillMaxSize())
            }

            UserAvatar(
                name = name,
                photoUrl = photoUrl,
                size = 116.dp,
                showGlassRing = true,
                modifier = Modifier.cinematicBreathing(
                    enabled = !reduceMotion,
                    minScale = 0.985f,
                    maxScale = 1.03f,
                    durationMs = 2400
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = name,
            style = MaterialTheme.typography.headlineLarge,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(6.dp))

        CallPhaseOrDurationText(
            phase = phase,
            durationSecondsFlow = durationSecondsFlow,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.72f),
            staticLabelOverride = staticLabelOverride
        )

        if (showVoiceEqualizer) {
            Spacer(modifier = Modifier.height(16.dp))
            LiveVoiceEqualizerBars(audioLevelFlow = audioLevelFlow)
        }
    }
}

@Composable
private fun CallSonarRippleCanvas(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "call_ripple")
    val waveProgressState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave"
    )
    Canvas(modifier = modifier) {
        val waveProgress = waveProgressState.value
        val baseRadius = 60.dp.toPx()
        val strokeWidthPx = 1.1.dp.toPx()
        for (i in 0..2) {
            val progress = (waveProgress + i / 3f) % 1f
            val ringRadius = baseRadius * (1f + progress * 0.72f)
            val ringAlpha = (1f - progress) * (1f - progress) * 0.26f
            drawCircle(
                color = Color.White.copy(alpha = ringAlpha),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokeWidthPx)
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = baseRadius * 1.38f
            ),
            radius = baseRadius * 1.38f,
            center = center
        )
    }
}

@Composable
private fun LiveVoiceEqualizerBars(audioLevelFlow: StateFlow<Float>? = null) {
    val transition = rememberInfiniteTransition(label = "voice_eq")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eq_phase"
    )
    val sampledAudioLevel = if (audioLevelFlow != null) {
        audioLevelFlow.collectAsStateWithLifecycle().value
    } else {
        0.4f
    }
    val smoothedGainState = animateFloatAsState(
        targetValue = (0.35f + sampledAudioLevel * 1.15f).coerceIn(0.35f, 1.0f),
        animationSpec = tween(durationMillis = 180),
        label = "eq_audio_gain"
    )
    val offsets = remember { floatArrayOf(0.0f, 0.9f, 1.8f, 2.7f, 3.6f) }
    val barColor = remember { Color.White.copy(alpha = 0.65f) }

    Canvas(
        modifier = Modifier
            .width(42.dp)
            .height(20.dp)
    ) {
        val phase = phaseState.value
        val gain = smoothedGainState.value
        val barWidth = 3.5.dp.toPx()
        val gap = 4.5.dp.toPx()
        val minH = 6.dp.toPx()
        val extraH = 12.dp.toPx() * gain
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
        val totalW = offsets.size * barWidth + (offsets.size - 1) * gap
        val startX = (size.width - totalW) / 2f

        for (index in offsets.indices) {
            val factor = 0.35f + 0.65f * ((sin(phase + offsets[index]) + 1f) * 0.5f)
            val h = minH + extraH * factor
            val x = startX + index * (barWidth + gap)
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = corner
            )
        }
    }
}

@Composable
private fun CallControlCircleButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    containerColor: Color = if (active) Color.White else CallControlSurface,
    iconTint: Color = if (active) Color(0xFF111318) else Color.White
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            modifier = Modifier
                .bouncyPressScale(0.92f)
                .size(54.dp)
                .clip(CircleShape)
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = if (active) 0.55f else 0.20f),
                    shape = CircleShape
                )
                .clickable(onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.82f),
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun RemoteVideoRendererSurface(
    onAttach: (SurfaceViewRenderer) -> Unit,
    onDetach: (SurfaceViewRenderer) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember { SurfaceViewRenderer(context) }

    DisposableEffect(renderer) {
        onAttach(renderer)
        onDispose {
            onDetach(renderer)
        }
    }

    AndroidView(
        factory = { renderer },
        modifier = modifier
    )
}

@Composable
private fun LocalVideoRendererSurface(
    onAttach: (SurfaceViewRenderer) -> Unit,
    onDetach: (SurfaceViewRenderer) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember {
        SurfaceViewRenderer(context).apply {
            setZOrderMediaOverlay(true)
        }
    }

    DisposableEffect(renderer) {
        onAttach(renderer)
        onDispose {
            onDetach(renderer)
        }
    }

    AndroidView(
        factory = { renderer },
        modifier = modifier
    )
}

fun formatCallDuration(totalSeconds: Long): String {
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}


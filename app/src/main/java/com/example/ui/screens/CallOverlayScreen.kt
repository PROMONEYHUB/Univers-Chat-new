package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.SyncProblem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CallSession
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.viewmodel.ActiveCallUiState
import com.example.ui.viewmodel.CallConnectionPhase
import kotlinx.coroutines.flow.StateFlow
import org.webrtc.SurfaceViewRenderer
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CallHostOverlay(
    currentUserId: String,
    incomingCall: CallSession?,
    callState: ActiveCallUiState,
    durationSecondsFlow: StateFlow<Long>? = null,
    audioLevelFlow: StateFlow<Float>? = null,
    currentUserName: String = "You",
    currentUserPhotoUrl: String? = null,
    isInPipMode: Boolean = false,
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

    if (isInPipMode && activeSession != null) {
        PipVideoCallOverlay(
            currentUserId = currentUserId,
            session = activeSession,
            callState = callState,
            onAttachRemoteRenderer = onAttachRemoteRenderer,
            onDetachRemoteRenderer = onDetachRemoteRenderer,
            modifier = modifier
        )
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        val callReduceMotion = com.example.ui.components.useReduceMotion()
        AnimatedVisibility(
            visible = activeSession != null && !callState.isMinimized,
            enter = if (callReduceMotion) {
                fadeIn(tween(120))
            } else {
                fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                    slideInVertically(
                        androidx.compose.animation.core.spring(dampingRatio = 0.92f, stiffness = 320f)
                    ) { it / 12 }
            },
            exit = if (callReduceMotion) {
                fadeOut(tween(120))
            } else {
                fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                    slideOutVertically(
                        androidx.compose.animation.core.spring(dampingRatio = 0.96f, stiffness = 380f)
                    ) { it / 12 }
            }
        ) {
            if (activeSession != null) {
                BackHandler {
                    onSetMinimized(true)
                }
                ActiveCallFullScreen(
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserPhotoUrl = currentUserPhotoUrl,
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
            enter = fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(durationMillis = 200, easing = FastOutSlowInEasing)) { -it },
            exit = fadeOut(tween(durationMillis = 150, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(durationMillis = 160, easing = FastOutSlowInEasing)) { -it },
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
                    onExpand = { onSetMinimized(false) },
                    onHangUp = onHangUp
                )
            }
        }

        AnimatedVisibility(
            visible = incomingCall != null && activeSession == null,
            enter = fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing))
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
internal fun PipVideoCallOverlay(
    currentUserId: String,
    session: CallSession,
    callState: ActiveCallUiState,
    onAttachRemoteRenderer: (SurfaceViewRenderer) -> Unit,
    onDetachRemoteRenderer: (SurfaceViewRenderer) -> Unit,
    previewShowRenderers: Boolean = true,
    modifier: Modifier = Modifier
) {
    val peerName = session.peerNameFor(currentUserId)
    val peerPhoto = session.peerPhotoUrlFor(currentUserId)
    val dominantColor = rememberAvatarDominantColor(peerName, peerPhoto)
    val isPreview = LocalInspectionMode.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CallDarkStageBottom)
    ) {
        if (session.isVideoCall && previewShowRenderers && !isPreview) {
            RemoteVideoRendererSurface(
                onAttach = onAttachRemoteRenderer,
                onDetach = onDetachRemoteRenderer,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (!session.isVideoCall || !callState.hasRemoteVideo || callState.phase != CallConnectionPhase.CONNECTED) {
            CallDominantDarkBackdrop(dominantColor = dominantColor)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                UserAvatar(
                    name = peerName,
                    photoUrl = peerPhoto,
                    size = 56.dp,
                    showGlassRing = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (callState.phase == CallConnectionPhase.RECONNECTING) {
            Surface(
                shape = CircleShape,
                color = Color(0xE6000000),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SyncProblem,
                        contentDescription = null,
                        tint = CallBannerReconnectRed,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = stringResource(R.string.call_reconnecting_banner),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
internal fun ActiveCallFullScreen(
    currentUserId: String,
    currentUserName: String = "You",
    currentUserPhotoUrl: String? = null,
    session: CallSession,
    callState: ActiveCallUiState,
    durationSecondsFlow: StateFlow<Long>? = null,
    audioLevelFlow: StateFlow<Float>? = null,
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
    onDetachRemoteRenderer: (SurfaceViewRenderer) -> Unit,
    previewShowRenderers: Boolean = true,
    previewAudioLevel: Float = 0f,
    previewDurationSeconds: Long? = null,
    initialControlsVisible: Boolean = true
) {
    val haptics = rememberIosHaptics()
    val peerName = session.peerNameFor(currentUserId)
    val peerPhoto = session.peerPhotoUrlFor(currentUserId)
    val isVideo = session.isVideoCall
    val dominantColor = rememberAvatarDominantColor(peerName, peerPhoto)
    val isPreview = LocalInspectionMode.current

    var controlsVisible by remember(session.id, isVideo, initialControlsVisible) {
        mutableStateOf(initialControlsVisible)
    }

    val showingRemoteVideoFeed = isVideo &&
        callState.hasRemoteVideo &&
        callState.phase == CallConnectionPhase.CONNECTED

    val collectedDuration by (durationSecondsFlow?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(0L) })
    val effectiveDuration = previewDurationSeconds ?: collectedDuration

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CallDarkStageBottom)
            .then(
                if (isVideo) {
                    Modifier.pointerInput(isVideo) {
                        detectTapGestures {
                            controlsVisible = !controlsVisible
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // 1. Background / Remote Video Stage
        if (isVideo) {
            if (previewShowRenderers && !isPreview) {
                RemoteVideoRendererSurface(
                    onAttach = onAttachRemoteRenderer,
                    onDetach = onDetachRemoteRenderer,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (showingRemoteVideoFeed) {
                // Static studio preview backdrop when rendering simulated connected video preview
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    lerp(dominantColor, Color(0xFF1A1A1A), 0.65f),
                                    Color(0xFF141414),
                                    Color(0xFF000000)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    UserAvatar(
                        name = peerName,
                        photoUrl = peerPhoto,
                        size = 148.dp,
                        showGlassRing = true
                    )
                }
            }

            if (!showingRemoteVideoFeed) {
                CallDominantDarkBackdrop(dominantColor = dominantColor)
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CallCenterAvatarAndStatus(
                        name = peerName,
                        photoUrl = peerPhoto,
                        phase = callState.phase,
                        durationSeconds = effectiveDuration,
                        audioLevelFlow = audioLevelFlow,
                        staticAudioLevel = previewAudioLevel,
                        ringAccentColor = lerp(dominantColor, Color.White, 0.55f)
                    )
                }
            } else {
                // Subtle top/bottom gradient scrims fading with controls for contrast
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(durationMillis = 200, easing = FastOutSlowInEasing))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(160.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xAA000000), Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(200.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0xBB000000))
                                    )
                                )
                        )
                    }
                }
            }
        } else {
            CallDominantDarkBackdrop(dominantColor = dominantColor)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CallCenterAvatarAndStatus(
                    name = peerName,
                    photoUrl = peerPhoto,
                    phase = callState.phase,
                    durationSeconds = effectiveDuration,
                    audioLevelFlow = audioLevelFlow,
                    staticAudioLevel = previewAudioLevel,
                    ringAccentColor = lerp(dominantColor, Color.White, 0.55f)
                )
            }
        }

        // 2. Draggable 100x140dp Local Self-View Preview (Video Calls)
        if (isVideo) {
            DraggableCornerPipPreview(
                localUserName = currentUserName,
                localUserPhotoUrl = currentUserPhotoUrl,
                isCameraEnabled = callState.isCameraEnabled,
                controlsVisible = controlsVisible,
                topSafePadding = 104.dp,
                bottomSafePaddingWhenControlsVisible = 136.dp,
                bottomSafePaddingWhenControlsHidden = 28.dp,
                onFlipCamera = {
                    haptics.selectionTick()
                    onSwitchCamera()
                },
                videoContent = {
                    if (previewShowRenderers && !isPreview) {
                        LocalVideoRendererSurface(
                            onAttach = onAttachLocalRenderer,
                            onDetach = onDetachLocalRenderer,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFF0A0A0A), Color(0xFF000000))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            UserAvatar(
                                name = currentUserName,
                                photoUrl = currentUserPhotoUrl,
                                size = 44.dp,
                                showGlassRing = true
                            )
                        }
                    }
                }
            )
        }

        // 3. Top Call Header (Fades in/out on video tap)
        AnimatedVisibility(
            visible = !isVideo || controlsVisible,
            enter = fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 200, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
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
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(CallButtonNeutralDark.copy(alpha = 0.85f))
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
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color(0xFFFFFFFF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color(0xB3FFFFFF),
                            modifier = Modifier.size(12.dp)
                        )
                        CallPhaseOrDurationText(
                            phase = callState.phase,
                            durationSeconds = effectiveDuration,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color(0xCCFFFFFF)
                        )
                        if (callState.isMuted) {
                            CallMiniStateBadge(
                                icon = Icons.Rounded.MicOff,
                                label = "Muted"
                            )
                        }
                        if (callState.isSpeakerOn) {
                            CallMiniStateBadge(
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                label = "Speaker"
                            )
                        }
                    }
                }

                if (isVideo) {
                    Surface(
                        shape = CircleShape,
                        color = CallButtonNeutralDark.copy(alpha = 0.85f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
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
        }

        // 4. Connection Quality / Reconnecting Banner (always visible when triggered)
        CallConnectionStatusBanner(
            isReconnecting = callState.phase == CallConnectionPhase.RECONNECTING,
            isPoorConnection = callState.isPoorConnection && callState.phase == CallConnectionPhase.CONNECTED,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = if (!isVideo || controlsVisible) 74.dp else 14.dp, start = 16.dp, end = 16.dp)
        )

        // 5. Bottom Control Row (Fades in/out on video tap; 150ms scale & color toggles)
        AnimatedVisibility(
            visible = !isVideo || controlsVisible,
            enter = fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 200, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xF00A0A0A),
                border = BorderStroke(1.dp, Color(0xFF2E2E2E)),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallActionToggleButton(
                        icon = if (callState.isSpeakerOn) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        label = "Speaker",
                        active = callState.isSpeakerOn,
                        onClick = {
                            haptics.selectionTick()
                            onToggleSpeaker()
                        },
                        testTag = "call_speaker_button"
                    )

                    CallActionToggleButton(
                        icon = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = "Mute",
                        active = callState.isMuted,
                        onClick = {
                            haptics.selectionTick()
                            onToggleMute()
                        },
                        testTag = "call_mute_button"
                    )

                    CallActionToggleButton(
                        icon = if (isVideo && callState.isCameraEnabled) {
                            Icons.Rounded.Videocam
                        } else {
                            Icons.Rounded.VideocamOff
                        },
                        label = "Video",
                        active = isVideo && !callState.isCameraEnabled,
                        enabled = isVideo,
                        onClick = {
                            haptics.selectionTick()
                            onToggleCamera()
                        },
                        testTag = "call_camera_button"
                    )

                    if (isVideo) {
                        CallActionToggleButton(
                            icon = Icons.Rounded.Cameraswitch,
                            label = "Flip",
                            active = false,
                            onClick = {
                                haptics.selectionTick()
                                onSwitchCamera()
                            },
                            testTag = "call_flip_camera_button"
                        )
                    }

                    CallActionToggleButton(
                        icon = Icons.Rounded.CallEnd,
                        label = "End",
                        active = false,
                        inactiveContainerColor = CallButtonEndRed,
                        inactiveIconTint = Color.White,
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
}

@Composable
private fun CallCenterAvatarAndStatus(
    name: String,
    photoUrl: String?,
    phase: CallConnectionPhase,
    durationSeconds: Long,
    audioLevelFlow: StateFlow<Float>?,
    staticAudioLevel: Float,
    ringAccentColor: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 24.dp)
    ) {
        AudioLevelAvatarStage(
            name = name,
            photoUrl = photoUrl,
            audioLevelFlow = audioLevelFlow,
            isAudioActive = phase == CallConnectionPhase.CONNECTED,
            ringAccentColor = ringAccentColor,
            staticAudioLevel = staticAudioLevel,
            avatarSize = 132.dp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = name,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                letterSpacing = (-0.5).sp
            ),
            color = Color(0xFFFFFFFF),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(6.dp))

        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing))
            },
            label = "call_phase_status_transition"
        ) { currentPhase ->
            CallPhaseOrDurationText(
                phase = currentPhase,
                durationSeconds = durationSeconds,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = Color(0xCCFFFFFF)
            )
        }
    }
}

@Composable
private fun CallMiniStateBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF1A1A1A),
        border = BorderStroke(1.dp, Color(0xFF3A3A3A))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFFFFFFF),
                modifier = Modifier.size(10.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFFFFF),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CallPhaseOrDurationText(
    phase: CallConnectionPhase,
    durationSeconds: Long,
    style: androidx.compose.ui.text.TextStyle,
    color: Color
) {
    when (phase) {
        CallConnectionPhase.DIALING -> AnimatedDotsStatusText(
            baseLabel = stringResource(R.string.call_status_calling),
            style = style,
            color = color
        )
        CallConnectionPhase.RINGING_OUTGOING -> AnimatedDotsStatusText(
            baseLabel = stringResource(R.string.call_status_ringing),
            style = style,
            color = color
        )
        CallConnectionPhase.CONNECTING -> AnimatedDotsStatusText(
            baseLabel = stringResource(R.string.call_status_connecting),
            style = style,
            color = color
        )
        CallConnectionPhase.RECONNECTING -> Text(
            text = stringResource(R.string.call_status_reconnecting),
            style = style,
            color = CallBannerReconnectRed
        )
        CallConnectionPhase.CONNECTED -> Text(
            text = formatCallDuration(durationSeconds),
            style = style,
            color = color
        )
        else -> Text(
            text = phase.label,
            style = style,
            color = color
        )
    }
}

@Composable
internal fun IncomingCallFullOverlay(
    callSession: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    IncomingCallScreenContent(
        callerName = callSession.callerName.orEmpty().ifBlank { "Member" },
        callerPhotoUrl = callSession.callerPhotoUrl,
        isVideoCall = callSession.isVideoCall,
        onAccept = onAccept,
        onDecline = onDecline,
        declineTestTag = "incoming_call_decline_button",
        acceptTestTag = "incoming_call_accept_button"
    )
}

@Composable
fun IncomingCallScreenContent(
    callerName: String,
    callerPhotoUrl: String?,
    isVideoCall: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    declineTestTag: String = "incoming_call_decline_button",
    acceptTestTag: String = "incoming_call_accept_button",
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val dominantColor = rememberAvatarDominantColor(callerName, callerPhotoUrl)
    val ringColor = remember(dominantColor) { lerp(dominantColor, Color.White, 0.58f) }
    var acceptSwipeOffsetY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("incoming_call_full_screen")
    ) {
        CallDominantDarkBackdrop(dominantColor = dominantColor)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xB3000000),
                modifier = Modifier.border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.74f),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "End-to-end encrypted",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IncomingPulsingAvatarStage(
                    name = callerName,
                    photoUrl = callerPhotoUrl,
                    ringColor = ringColor,
                    avatarSize = 132.dp
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = callerName,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = Color(0xFFFFFFFF),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(
                        if (isVideoCall) R.string.call_incoming_video_subtitle
                        else R.string.call_incoming_voice_subtitle
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IncomingRoundActionButton(
                    icon = Icons.Rounded.CallEnd,
                    label = stringResource(R.string.decline_call),
                    containerColor = CallButtonEndRed,
                    reduceMotion = reduceMotion,
                    onClick = {
                        haptics.impactMedium()
                        onDecline()
                    },
                    testTag = declineTestTag
                )

                IncomingRoundActionButton(
                    icon = if (isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    label = stringResource(R.string.accept_call),
                    containerColor = CallButtonAcceptGreen,
                    reduceMotion = reduceMotion,
                    onClick = {
                        haptics.success()
                        onAccept()
                    },
                    testTag = acceptTestTag,
                    modifier = Modifier
                        .offset { IntOffset(0, acceptSwipeOffsetY.roundToInt()) }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (acceptSwipeOffsetY <= -64.dp.toPx()) {
                                        haptics.success()
                                        onAccept()
                                    }
                                    acceptSwipeOffsetY = 0f
                                },
                                onDragCancel = {
                                    acceptSwipeOffsetY = 0f
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    acceptSwipeOffsetY = (acceptSwipeOffsetY + dragAmount)
                                        .coerceIn(-96.dp.toPx(), 0f)
                                }
                            )
                        }
                )
            }
        }
    }
}

@Composable
private fun IncomingRoundActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.92f else 1f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "incoming_btn_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(containerColor)
                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        waitForUpOrCancellation()
                        pressed = false
                    }
                }
                .clickable(role = Role.Button, onClick = onClick)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (containerColor == CallButtonAcceptGreen) Color.Black else Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.9f),
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
internal fun MinimizedCallIslandBar(
    currentUserId: String,
    session: CallSession,
    callState: ActiveCallUiState,
    durationSecondsFlow: StateFlow<Long>?,
    onExpand: () -> Unit,
    onHangUp: () -> Unit,
    previewDurationSeconds: Long? = null
) {
    val haptics = rememberIosHaptics()
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val peerName = session.peerNameFor(currentUserId)
    val peerPhoto = session.peerPhotoUrlFor(currentUserId)
    val collectedDuration by (durationSecondsFlow?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(0L) })
    val effectiveDuration = previewDurationSeconds ?: collectedDuration

    Surface(
        shape = CircleShape,
        color = Color(0xF5000000),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clip(CircleShape)
            .clickable(role = Role.Button) {
                haptics.lightTap()
                onExpand()
            }
            .testTag("minimized_call_pill")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = peerName,
                photoUrl = peerPhoto,
                size = 38.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peerName,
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
                    MinimizedLiveStatusDot(
                        isReconnecting = callState.phase == CallConnectionPhase.RECONNECTING,
                        reduceMotion = reduceMotion
                    )
                    val prefix = if (callState.phase == CallConnectionPhase.CONNECTED) {
                        formatCallDuration(effectiveDuration)
                    } else if (callState.phase == CallConnectionPhase.DIALING) {
                        stringResource(R.string.call_status_calling) + "…"
                    } else {
                        callState.phase.label
                    }
                    val statusTint = if (callState.phase == CallConnectionPhase.RECONNECTING) {
                        CallBannerReconnectRed
                    } else {
                        CallButtonAcceptGreen
                    }
                    Text(
                        text = "$prefix · Tap to return",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = statusTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = {
                    haptics.impactMedium()
                    onHangUp()
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(CallButtonEndRed)
                    .testTag("minimized_call_hangup_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CallEnd,
                    contentDescription = stringResource(R.string.end_call),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MinimizedLiveStatusDot(
    isReconnecting: Boolean,
    reduceMotion: Boolean
) {
    val dotColor = if (isReconnecting) CallBannerReconnectRed else CallButtonAcceptGreen
    if (reduceMotion) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        return
    }
    val pulseTransition = rememberInfiniteTransition(label = "island_live_dot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )
    Box(
        modifier = Modifier
            .size(7.dp)
            .graphicsLayer { alpha = dotAlpha }
            .clip(CircleShape)
            .background(dotColor)
    )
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

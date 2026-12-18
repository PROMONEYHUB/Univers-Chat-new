package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.CallQualityPreset
import com.example.data.model.CallSession
import com.example.ui.theme.AppTheme
import com.example.ui.viewmodel.ActiveCallUiState
import com.example.ui.viewmodel.CallConnectionPhase

private const val PreviewMeId = "preview_me"
private const val PreviewPeerId = "preview_peer"

private fun sampleSession(isVideo: Boolean): CallSession = CallSession(
    id = "preview_call_1",
    callerId = PreviewMeId,
    callerName = "Jordan",
    calleeId = PreviewPeerId,
    calleeName = "Elena Vance",
    participantIds = listOf(PreviewMeId, PreviewPeerId),
    callType = if (isVideo) CallSession.TYPE_VIDEO else CallSession.TYPE_VOICE,
    qualityPreset = if (isVideo) CallQualityPreset.HD_720P.wireValue else CallQualityPreset.HD_VOICE.wireValue,
    status = CallSession.STATUS_ACCEPTED
)

@Composable
private fun PreviewActiveCallWrapper(
    darkTheme: Boolean,
    callState: ActiveCallUiState,
    audioLevel: Float = 0f,
    durationSeconds: Long = 142L,
    controlsVisible: Boolean = true
) {
    val session = callState.session ?: sampleSession(isVideo = false)
    AppTheme(darkTheme = darkTheme) {
        ActiveCallFullScreen(
            currentUserId = PreviewMeId,
            currentUserName = "Jordan",
            currentUserPhotoUrl = null,
            session = session,
            callState = callState,
            durationSecondsFlow = null,
            audioLevelFlow = null,
            onHangUp = {},
            onToggleMute = {},
            onToggleSpeaker = {},
            onToggleCamera = {},
            onSwitchCamera = {},
            onCycleQuality = {},
            onMinimize = {},
            onAttachLocalRenderer = {},
            onDetachLocalRenderer = {},
            onAttachRemoteRenderer = {},
            onDetachRemoteRenderer = {},
            previewShowRenderers = false,
            previewAudioLevel = audioLevel,
            previewDurationSeconds = durationSeconds,
            initialControlsVisible = controlsVisible
        )
    }
}

// 1. Incoming Voice Call
@Preview(name = "Incoming Voice - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewIncomingVoiceDark() {
    AppTheme(darkTheme = true) {
        IncomingCallScreenContent(
            callerName = "Elena Vance",
            callerPhotoUrl = null,
            isVideoCall = false,
            onAccept = {},
            onDecline = {}
        )
    }
}

@Preview(name = "Incoming Voice - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewIncomingVoiceLight() {
    AppTheme(darkTheme = false) {
        IncomingCallScreenContent(
            callerName = "Elena Vance",
            callerPhotoUrl = null,
            isVideoCall = false,
            onAccept = {},
            onDecline = {}
        )
    }
}

// 2. Incoming Video Call
@Preview(name = "Incoming Video - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewIncomingVideoDark() {
    AppTheme(darkTheme = true) {
        IncomingCallScreenContent(
            callerName = "Marcus Chen",
            callerPhotoUrl = null,
            isVideoCall = true,
            onAccept = {},
            onDecline = {}
        )
    }
}

@Preview(name = "Incoming Video - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewIncomingVideoLight() {
    AppTheme(darkTheme = false) {
        IncomingCallScreenContent(
            callerName = "Marcus Chen",
            callerPhotoUrl = null,
            isVideoCall = true,
            onAccept = {},
            onDecline = {}
        )
    }
}

// 3. Outgoing Calling...
@Preview(name = "Outgoing Calling - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewOutgoingCallingDark() {
    PreviewActiveCallWrapper(
        darkTheme = true,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = false),
            phase = CallConnectionPhase.DIALING,
            isOutgoing = true
        ),
        durationSeconds = 0L
    )
}

@Preview(name = "Outgoing Calling - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewOutgoingCallingLight() {
    PreviewActiveCallWrapper(
        darkTheme = false,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = false),
            phase = CallConnectionPhase.DIALING,
            isOutgoing = true
        ),
        durationSeconds = 0L
    )
}

// 4. Outgoing Ringing...
@Preview(name = "Outgoing Ringing - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewOutgoingRingingDark() {
    PreviewActiveCallWrapper(
        darkTheme = true,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = false),
            phase = CallConnectionPhase.RINGING_OUTGOING,
            isOutgoing = true
        ),
        durationSeconds = 0L
    )
}

@Preview(name = "Outgoing Ringing - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewOutgoingRingingLight() {
    PreviewActiveCallWrapper(
        darkTheme = false,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = false),
            phase = CallConnectionPhase.RINGING_OUTGOING,
            isOutgoing = true
        ),
        durationSeconds = 0L
    )
}

// 5. Connected Voice Call
@Preview(name = "Connected Voice - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewConnectedVoiceDark() {
    PreviewActiveCallWrapper(
        darkTheme = true,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = false),
            phase = CallConnectionPhase.CONNECTED,
            isSpeakerOn = true,
            isMuted = false
        ),
        audioLevel = 0.65f,
        durationSeconds = 187L
    )
}

@Preview(name = "Connected Voice - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewConnectedVoiceLight() {
    PreviewActiveCallWrapper(
        darkTheme = false,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = false),
            phase = CallConnectionPhase.CONNECTED,
            isSpeakerOn = false,
            isMuted = true
        ),
        audioLevel = 0.55f,
        durationSeconds = 187L
    )
}

// 6. Connected Video Call (Camera On, Controls Visible)
@Preview(name = "Connected Video On - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewConnectedVideoOnDark() {
    PreviewActiveCallWrapper(
        darkTheme = true,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = true),
            phase = CallConnectionPhase.CONNECTED,
            isSpeakerOn = true,
            isCameraEnabled = true,
            hasRemoteVideo = true
        ),
        durationSeconds = 245L,
        controlsVisible = true
    )
}

@Preview(name = "Connected Video On - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewConnectedVideoOnLight() {
    PreviewActiveCallWrapper(
        darkTheme = false,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = true),
            phase = CallConnectionPhase.CONNECTED,
            isSpeakerOn = true,
            isCameraEnabled = true,
            hasRemoteVideo = true
        ),
        durationSeconds = 245L,
        controlsVisible = true
    )
}

// 7. Connected Video Call (Camera Off -> Avatar Preview, Controls Hidden)
@Preview(name = "Connected Video Off Hidden - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewConnectedVideoOffHiddenDark() {
    PreviewActiveCallWrapper(
        darkTheme = true,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = true),
            phase = CallConnectionPhase.CONNECTED,
            isSpeakerOn = true,
            isCameraEnabled = false,
            hasRemoteVideo = true
        ),
        durationSeconds = 312L,
        controlsVisible = false
    )
}

@Preview(name = "Connected Video Off Hidden - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewConnectedVideoOffHiddenLight() {
    PreviewActiveCallWrapper(
        darkTheme = false,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = true),
            phase = CallConnectionPhase.CONNECTED,
            isSpeakerOn = true,
            isCameraEnabled = false,
            hasRemoteVideo = true
        ),
        durationSeconds = 312L,
        controlsVisible = false
    )
}

// 8. Poor Connection Banner
@Preview(name = "Poor Connection - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewPoorConnectionDark() {
    PreviewActiveCallWrapper(
        darkTheme = true,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = false),
            phase = CallConnectionPhase.CONNECTED,
            isPoorConnection = true
        ),
        audioLevel = 0.25f,
        durationSeconds = 94L
    )
}

@Preview(name = "Poor Connection - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewPoorConnectionLight() {
    PreviewActiveCallWrapper(
        darkTheme = false,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = false),
            phase = CallConnectionPhase.CONNECTED,
            isPoorConnection = true
        ),
        audioLevel = 0.25f,
        durationSeconds = 94L
    )
}

// 9. Reconnecting Banner
@Preview(name = "Reconnecting - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewReconnectingDark() {
    PreviewActiveCallWrapper(
        darkTheme = true,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = true),
            phase = CallConnectionPhase.RECONNECTING,
            isCameraEnabled = true,
            hasRemoteVideo = false
        ),
        durationSeconds = 118L
    )
}

@Preview(name = "Reconnecting - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PreviewReconnectingLight() {
    PreviewActiveCallWrapper(
        darkTheme = false,
        callState = ActiveCallUiState(
            session = sampleSession(isVideo = true),
            phase = CallConnectionPhase.RECONNECTING,
            isCameraEnabled = true,
            hasRemoteVideo = false
        ),
        durationSeconds = 118L
    )
}

// 10. Minimized Call Pill
@Preview(name = "Minimized Call Pill - Dark", showBackground = true, widthDp = 390)
@Composable
private fun PreviewMinimizedCallDark() {
    AppTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp)
        ) {
            MinimizedCallIslandBar(
                currentUserId = PreviewMeId,
                session = sampleSession(isVideo = false),
                callState = ActiveCallUiState(
                    session = sampleSession(isVideo = false),
                    phase = CallConnectionPhase.CONNECTED,
                    isMinimized = true
                ),
                durationSecondsFlow = null,
                onExpand = {},
                onHangUp = {},
                previewDurationSeconds = 75L
            )
        }
    }
}

@Preview(name = "Minimized Call Pill - Light", showBackground = true, widthDp = 390)
@Composable
private fun PreviewMinimizedCallLight() {
    AppTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp)
        ) {
            MinimizedCallIslandBar(
                currentUserId = PreviewMeId,
                session = sampleSession(isVideo = false),
                callState = ActiveCallUiState(
                    session = sampleSession(isVideo = false),
                    phase = CallConnectionPhase.CONNECTED,
                    isMinimized = true
                ),
                durationSecondsFlow = null,
                onExpand = {},
                onHangUp = {},
                previewDurationSeconds = 75L
            )
        }
    }
}

// 11. Picture-in-Picture (PiP) Window Mode
@Preview(name = "Video Call PiP - Dark", showBackground = true, widthDp = 160, heightDp = 280)
@Composable
private fun PreviewPipModeDark() {
    AppTheme(darkTheme = true) {
        Box(modifier = Modifier.size(width = 160.dp, height = 280.dp)) {
            PipVideoCallOverlay(
                currentUserId = PreviewMeId,
                session = sampleSession(isVideo = true),
                callState = ActiveCallUiState(
                    session = sampleSession(isVideo = true),
                    phase = CallConnectionPhase.CONNECTED,
                    hasRemoteVideo = false
                ),
                onAttachRemoteRenderer = {},
                onDetachRemoteRenderer = {},
                previewShowRenderers = false,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Preview(name = "Video Call PiP - Light", showBackground = true, widthDp = 160, heightDp = 280)
@Composable
private fun PreviewPipModeLight() {
    AppTheme(darkTheme = false) {
        Box(modifier = Modifier.size(width = 160.dp, height = 280.dp)) {
            PipVideoCallOverlay(
                currentUserId = PreviewMeId,
                session = sampleSession(isVideo = true),
                callState = ActiveCallUiState(
                    session = sampleSession(isVideo = true),
                    phase = CallConnectionPhase.RECONNECTING,
                    hasRemoteVideo = false
                ),
                onAttachRemoteRenderer = {},
                onDetachRemoteRenderer = {},
                previewShowRenderers = false,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

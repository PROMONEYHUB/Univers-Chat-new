package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calls.CallAudioController
import com.example.calls.WebRtcCallEngine
import com.example.data.model.CallQualityPreset
import com.example.data.model.CallSession
import com.example.data.model.CallTarget
import com.example.data.model.UserProfile
import com.example.data.repository.CallSignalingRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.webrtc.PeerConnection
import org.webrtc.SurfaceViewRenderer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

enum class CallConnectionPhase(val label: String) {
    IDLE("Idle"),
    DIALING("Dialing HD…"),
    RINGING_OUTGOING("Ringing…"),
    CONNECTING("Connecting encrypted stream…"),
    CONNECTED("HD Connected"),
    RECONNECTING("Reconnecting…"),
    ENDED("Call ended")
}

@Immutable
data class ActiveCallUiState(
    val session: CallSession? = null,
    val phase: CallConnectionPhase = CallConnectionPhase.IDLE,
    val isOutgoing: Boolean = true,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraEnabled: Boolean = true,
    val isFrontCamera: Boolean = true,
    val hasRemoteVideo: Boolean = false,
    val isMinimized: Boolean = false,
    val qualityPreset: CallQualityPreset = CallQualityPreset.HD_720P,
    val isPoorConnection: Boolean = false,
    val endReasonBanner: String? = null
)

class CallViewModel(
    appContext: Context,
    private val repository: CallSignalingRepository,
    val currentUserId: String
) : AndroidViewModel(appContext.applicationContext as Application) {

    private val audioController = CallAudioController(getApplication())

    private val rtcExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "UniversWebRtc").apply { isDaemon = true }
    }
    private val rtcDispatcher = rtcExecutor.asCoroutineDispatcher()
    private val rtcScope = CoroutineScope(SupervisorJob() + rtcDispatcher)

    private val _incomingCall = MutableStateFlow<CallSession?>(null)
    val incomingCall: StateFlow<CallSession?> = _incomingCall.asStateFlow()

    private val _callState = MutableStateFlow(ActiveCallUiState())
    val callState: StateFlow<ActiveCallUiState> = _callState.asStateFlow()

    private val _callDurationSeconds = MutableStateFlow(0L)
    val callDurationSeconds: StateFlow<Long> = _callDurationSeconds.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _callNotice = MutableStateFlow<String?>(null)
    val callNotice: StateFlow<String?> = _callNotice.asStateFlow()

    private data class PendingLocalIceCandidate(
        val callId: String,
        val participantIds: List<String>,
        val sdpMid: String,
        val sdpMLineIndex: Int,
        val candidate: String
    )

    @Volatile
    private var rtcEngine: WebRtcCallEngine? = null
    @Volatile
    private var pendingLocalRenderer: SurfaceViewRenderer? = null
    @Volatile
    private var pendingRemoteRenderer: SurfaceViewRenderer? = null

    private var callSetupJob: Job? = null
    private var iceSendParentJob: Job? = null
    private var sessionObserverJob: Job? = null
    private var candidatesObserverJob: Job? = null
    private var durationTimerJob: Job? = null
    private var audioLevelJob: Job? = null
    private var outgoingTimeoutJob: Job? = null

    private val candidateBufferLock = Any()
    private val pendingLocalCandidates = ArrayDeque<PendingLocalIceCandidate>()
    @Volatile
    private var activeCallId: String? = null
    @Volatile
    private var isCallSessionPublished: Boolean = false

    private val appliedCandidateIds = ConcurrentHashMap.newKeySet<String>()
    private var appliedRemoteAnswer = false
    private val blockedCallerIds = MutableStateFlow<Set<String>>(emptySet())

    private var incomingCallObserverJob: Job? = null

    fun updateBlockedUserIds(ids: Set<String>) {
        blockedCallerIds.value = ids
        val currentIncoming = _incomingCall.value
        val callerId = currentIncoming?.callerId
        if (callerId != null && callerId in ids) {
            _incomingCall.value = null
            rtcScope.launch { audioController.stopRinging() }
        }
    }

    fun startIncomingCallListener() {
        if (incomingCallObserverJob?.isActive == true) return
        incomingCallObserverJob = viewModelScope.launch {
            repository.observeIncomingRingingCalls(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Incoming call listener error", firestoreError ?: error)
                    _incomingCall.value = null
                    withContext(Dispatchers.IO) { audioController.stopRinging() }
                }
                .collect { ringingList ->
                    val currentActiveId = _callState.value.session?.id
                    val blocked = blockedCallerIds.value
                    val candidateCall = ringingList.firstOrNull { call ->
                        val cid = call.id
                        val caller = call.callerId
                        !cid.isNullOrBlank() &&
                            cid != currentActiveId &&
                            !call.isTerminal &&
                            (caller == null || caller !in blocked)
                    }
                    val prevIncoming = _incomingCall.value
                    _incomingCall.value = candidateCall
                    if (candidateCall != null && currentActiveId == null) {
                        if (prevIncoming?.id != candidateCall.id) {
                            withContext(Dispatchers.IO) { audioController.startRinging() }
                        }
                    } else {
                        withContext(Dispatchers.IO) { audioController.stopRinging() }
                    }
                }
        }
    }

    fun stopIncomingCallListener() {
        incomingCallObserverJob?.cancel()
        incomingCallObserverJob = null
        if (_incomingCall.value != null) {
            _incomingCall.value = null
            rtcScope.launch { audioController.stopRinging() }
        }
    }

    fun startOutgoingCall(
        callerProfile: UserProfile,
        target: CallTarget,
        isVideoCall: Boolean,
        preferredVideoPreset: CallQualityPreset = CallQualityPreset.HD_720P
    ) {
        if (_callState.value.session != null) {
            _callNotice.value = "Finish your current call before starting another."
            return
        }
        if (target.userId == currentUserId) {
            _callNotice.value = "You cannot start a call with yourself."
            return
        }

        val preset = if (isVideoCall) preferredVideoPreset else CallQualityPreset.HD_VOICE
        val callType = if (isVideoCall) CallSession.TYPE_VIDEO else CallSession.TYPE_VOICE
        val callId = repository.allocateCallId()

        appliedCandidateIds.clear()
        appliedRemoteAnswer = false
        synchronized(candidateBufferLock) {
            pendingLocalCandidates.clear()
            activeCallId = callId
            isCallSessionPublished = false
        }
        iceSendParentJob?.cancel()
        iceSendParentJob = SupervisorJob(viewModelScope.coroutineContext[Job])

        val provisionalSession = CallSession(
            id = callId,
            callerId = currentUserId,
            callerName = callerProfile.displayName,
            callerPhotoUrl = callerProfile.photoUrl,
            calleeId = target.userId,
            calleeName = target.displayName,
            calleePhotoUrl = target.photoUrl,
            participantIds = listOf(currentUserId, target.userId),
            conversationId = target.conversationId,
            callType = callType,
            qualityPreset = preset.wireValue,
            status = CallSession.STATUS_RINGING
        )

        _callDurationSeconds.value = 0L
        _audioLevel.value = 0f
        _callState.value = ActiveCallUiState(
            session = provisionalSession,
            phase = CallConnectionPhase.DIALING,
            isOutgoing = true,
            isMuted = false,
            isSpeakerOn = isVideoCall,
            isCameraEnabled = isVideoCall,
            isFrontCamera = true,
            hasRemoteVideo = false,
            isMinimized = false,
            qualityPreset = preset
        )

        callSetupJob?.cancel()
        callSetupJob = viewModelScope.launch {
            try {
                val offerSdp = withContext(rtcDispatcher) {
                    audioController.stopRinging()
                    audioController.startCallAudio(speakerOnByDefault = isVideoCall)
                    val engine = try {
                        createEngine(
                            callId = callId,
                            participantIds = listOf(currentUserId, target.userId),
                            isVideoCall = isVideoCall,
                            preset = preset
                        )
                    } catch (e: Throwable) {
                        Log.e(TAG, "Failed to initialize WebRTC engine for outgoing call", e)
                        throw IllegalStateException("Could not initialize call hardware.", e)
                    }
                    if (activeCallId != callId) {
                        runCatching { engine.dispose() }
                        throw CancellationException("Call aborted before engine ready")
                    }
                    rtcEngine = engine
                    pendingLocalRenderer?.let { engine.attachLocalRenderer(it) }
                    pendingRemoteRenderer?.let { engine.attachRemoteRenderer(it) }
                    engine.createOfferSdp()
                }
                if (activeCallId != callId) return@launch

                val created = repository.createCallSession(
                    callId = callId,
                    callerProfile = callerProfile,
                    target = target,
                    callType = callType,
                    qualityPreset = preset,
                    offerSdp = offerSdp
                ).getOrThrow()

                if (activeCallId != callId) {
                    repository.endCall(callId, asMissed = true)
                    return@launch
                }

                markCallSessionPublishedAndFlushCandidates(callId)

                _callState.update {
                    it.copy(
                        session = created,
                        phase = CallConnectionPhase.RINGING_OUTGOING
                    )
                }
                startSignalingObservers(callId)
                startOutgoingNoAnswerTimer(callId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to initiate outgoing call", e)
                _callNotice.value = e.localizedMessage ?: "Could not start HD call."
                cleanupCallResources()
            }
        }
    }

    suspend fun fetchIncomingCallSession(callId: String): CallSession? {
        val current = _incomingCall.value
        if (current != null && current.id == callId && !current.isTerminal) {
            return current
        }
        return repository.getCallSession(callId)?.takeIf { !it.isTerminal }
    }

    fun acceptIncomingCallById(callId: String) {
        val current = _incomingCall.value
        if (current != null && current.id == callId) {
            acceptIncomingCall(current)
            return
        }
        viewModelScope.launch {
            val session = repository.getCallSession(callId)
            if (session != null && !session.isTerminal) {
                acceptIncomingCall(session)
            }
        }
    }

    fun acceptIncomingCall(callSession: CallSession) {
        if (_callState.value.session != null) {
            _callNotice.value = "You are already on another call."
            return
        }
        val sessionId = callSession.id.orEmpty()
        if (sessionId.isBlank()) {
            _callNotice.value = "Invalid call session."
            return
        }
        val sessionParticipants = callSession.participantIds.orEmpty()
        val offerSdp = callSession.offerSdp
        if (offerSdp.isNullOrBlank()) {
            _callNotice.value = "Call offer expired."
            viewModelScope.launch { repository.declineCall(sessionId, sessionParticipants) }
            return
        }

        _incomingCall.value = null

        appliedCandidateIds.clear()
        appliedRemoteAnswer = true // Caller already sent offer; we are answering
        synchronized(candidateBufferLock) {
            pendingLocalCandidates.clear()
            activeCallId = sessionId
            isCallSessionPublished = false
        }
        iceSendParentJob?.cancel()
        iceSendParentJob = SupervisorJob(viewModelScope.coroutineContext[Job])

        val preset = callSession.qualityEnum()
        _callDurationSeconds.value = 0L
        _audioLevel.value = 0f
        _callState.value = ActiveCallUiState(
            session = callSession,
            phase = CallConnectionPhase.CONNECTING,
            isOutgoing = false,
            isMuted = false,
            isSpeakerOn = callSession.isVideoCall,
            isCameraEnabled = callSession.isVideoCall,
            isFrontCamera = true,
            hasRemoteVideo = false,
            isMinimized = false,
            qualityPreset = preset
        )

        callSetupJob?.cancel()
        callSetupJob = viewModelScope.launch {
            try {
                val answerSdp = withContext(rtcDispatcher) {
                    audioController.stopRinging()
                    audioController.startCallAudio(speakerOnByDefault = callSession.isVideoCall)
                    val engine = try {
                        createEngine(
                            callId = sessionId,
                            participantIds = sessionParticipants,
                            isVideoCall = callSession.isVideoCall,
                            preset = preset
                        )
                    } catch (e: Throwable) {
                        Log.e(TAG, "Failed to initialize WebRTC engine for incoming call", e)
                        throw IllegalStateException("Could not initialize call hardware.", e)
                    }
                    if (activeCallId != sessionId) {
                        runCatching { engine.dispose() }
                        throw CancellationException("Call aborted before engine ready")
                    }
                    rtcEngine = engine
                    pendingLocalRenderer?.let { engine.attachLocalRenderer(it) }
                    pendingRemoteRenderer?.let { engine.attachRemoteRenderer(it) }
                    engine.acceptRemoteOfferAndCreateAnswer(offerSdp)
                }
                if (activeCallId != sessionId) return@launch
                repository.acceptCall(sessionId, answerSdp).getOrThrow()
                if (activeCallId != sessionId) return@launch
                markCallSessionPublishedAndFlushCandidates(sessionId)
                startSignalingObservers(sessionId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to accept incoming call", e)
                _callNotice.value = e.localizedMessage ?: "Could not connect HD call."
                cleanupCallResources()
            }
        }
    }

    fun declineIncomingCall(callSession: CallSession) {
        _incomingCall.value = null
        rtcScope.launch { audioController.stopRinging() }
        val sessionId = callSession.id.orEmpty()
        if (sessionId.isBlank()) return
        val sessionParticipants = callSession.participantIds.orEmpty()
        viewModelScope.launch {
            repository.declineCall(sessionId, sessionParticipants)
        }
    }

    fun hangUp() {
        val current = _callState.value
        val callId = current.session?.id
        val participantIds = current.session?.participantIds.orEmpty()
        val wasPublished = isCallSessionPublished || !current.isOutgoing
        val wasNeverAnswered = current.isOutgoing &&
            (current.phase == CallConnectionPhase.DIALING || current.phase == CallConnectionPhase.RINGING_OUTGOING)

        cleanupCallResources()

        if (!callId.isNullOrBlank() && wasPublished) {
            viewModelScope.launch {
                repository.endCall(callId, asMissed = wasNeverAnswered, recipientIds = participantIds)
            }
        }
    }

    fun toggleMute() {
        val next = !_callState.value.isMuted
        _callState.update { it.copy(isMuted = next) }
        rtcScope.launch { rtcEngine?.setMicrophoneMuted(next) }
    }

    fun toggleSpeaker() {
        val next = !_callState.value.isSpeakerOn
        _callState.update { it.copy(isSpeakerOn = next) }
        rtcScope.launch { audioController.setSpeakerphone(next) }
    }

    fun toggleCamera() {
        val session = _callState.value.session ?: return
        if (!session.isVideoCall) return
        val next = !_callState.value.isCameraEnabled
        _callState.update { it.copy(isCameraEnabled = next) }
        rtcScope.launch { rtcEngine?.setCameraEnabled(next) }
    }

    fun switchCamera() {
        val session = _callState.value.session ?: return
        if (!session.isVideoCall) return
        rtcScope.launch { rtcEngine?.switchCamera() }
    }

    fun cycleVideoQualityPreset() {
        val current = _callState.value
        val session = current.session ?: return
        if (!session.isVideoCall) return
        val next = if (current.qualityPreset == CallQualityPreset.FHD_1080P) {
            CallQualityPreset.HD_720P
        } else {
            CallQualityPreset.FHD_1080P
        }
        _callState.update { it.copy(qualityPreset = next) }
        rtcScope.launch { rtcEngine?.updateQualityPreset(next) }
        val sessionId = session.id.orEmpty()
        if (sessionId.isNotBlank()) {
            viewModelScope.launch {
                repository.updateQualityPreset(sessionId, next)
            }
        }
    }

    fun setMinimized(minimized: Boolean) {
        _callState.update { it.copy(isMinimized = minimized) }
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        pendingLocalRenderer = renderer
        rtcScope.launch {
            if (pendingLocalRenderer === renderer) {
                rtcEngine?.attachLocalRenderer(renderer)
            }
        }
    }

    fun detachLocalRenderer(renderer: SurfaceViewRenderer) {
        if (pendingLocalRenderer === renderer) {
            pendingLocalRenderer = null
        }
        rtcScope.launch {
            rtcEngine?.detachLocalRenderer(renderer)
        }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        pendingRemoteRenderer = renderer
        rtcScope.launch {
            if (pendingRemoteRenderer === renderer) {
                rtcEngine?.attachRemoteRenderer(renderer)
            }
        }
    }

    fun detachRemoteRenderer(renderer: SurfaceViewRenderer) {
        if (pendingRemoteRenderer === renderer) {
            pendingRemoteRenderer = null
        }
        rtcScope.launch {
            rtcEngine?.detachRemoteRenderer(renderer)
        }
    }

    fun clearCallNotice() {
        _callNotice.value = null
    }

    private fun enqueueOrSendLocalIceCandidate(
        callId: String,
        participantIds: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ) {
        val trimmedCandidate = candidate.trim()
        if (trimmedCandidate.isEmpty()) return

        val pending = PendingLocalIceCandidate(
            callId = callId,
            participantIds = participantIds,
            sdpMid = sdpMid,
            sdpMLineIndex = sdpMLineIndex,
            candidate = trimmedCandidate
        )

        val shouldSendNow = synchronized(candidateBufferLock) {
            if (activeCallId != callId) return
            if (!isCallSessionPublished) {
                if (pendingLocalCandidates.size < MAX_BUFFERED_ICE_CANDIDATES) {
                    pendingLocalCandidates.addLast(pending)
                }
                false
            } else {
                true
            }
        }

        if (shouldSendNow) {
            dispatchLocalIceCandidate(pending)
        }
    }

    private fun markCallSessionPublishedAndFlushCandidates(callId: String) {
        val toFlush = synchronized(candidateBufferLock) {
            if (activeCallId != callId) return
            isCallSessionPublished = true
            val drained = pendingLocalCandidates.toList()
            pendingLocalCandidates.clear()
            drained
        }
        toFlush.forEach { dispatchLocalIceCandidate(it) }
    }

    private fun dispatchLocalIceCandidate(item: PendingLocalIceCandidate) {
        val parentJob = iceSendParentJob ?: return
        if (!parentJob.isActive || activeCallId != item.callId) return
        viewModelScope.launch(parentJob) {
            if (activeCallId != item.callId || !isCallSessionPublished) return@launch
            repository.sendIceCandidate(
                callId = item.callId,
                participantIds = item.participantIds,
                sdpMid = item.sdpMid,
                sdpMLineIndex = item.sdpMLineIndex,
                candidate = item.candidate
            )
        }
    }

    private fun createEngine(
        callId: String,
        participantIds: List<String>,
        isVideoCall: Boolean,
        preset: CallQualityPreset
    ): WebRtcCallEngine {
        return WebRtcCallEngine(
            context = getApplication(),
            isVideoCall = isVideoCall,
            initialQualityPreset = preset,
            onLocalIceCandidate = { sdpMid, sdpMLineIndex, candidate ->
                enqueueOrSendLocalIceCandidate(
                    callId = callId,
                    participantIds = participantIds,
                    sdpMid = sdpMid,
                    sdpMLineIndex = sdpMLineIndex,
                    candidate = candidate
                )
            },
            onConnectionStateChanged = { peerState ->
                viewModelScope.launch {
                    handlePeerConnectionState(peerState)
                }
            },
            onRemoteVideoTrackChanged = { hasVideo ->
                _callState.update { it.copy(hasRemoteVideo = hasVideo) }
            },
            onFacingChanged = { isFront ->
                _callState.update { it.copy(isFrontCamera = isFront) }
            }
        )
    }

    private suspend fun handlePeerConnectionState(peerState: PeerConnection.PeerConnectionState) {
        when (peerState) {
            PeerConnection.PeerConnectionState.CONNECTING -> {
                _callState.update {
                    if (it.phase != CallConnectionPhase.CONNECTED) {
                        it.copy(phase = CallConnectionPhase.CONNECTING)
                    } else it
                }
            }
            PeerConnection.PeerConnectionState.CONNECTED -> {
                outgoingTimeoutJob?.cancel()
                _callState.update { it.copy(phase = CallConnectionPhase.CONNECTED) }
                startDurationTimerIfNeeded()
                startAudioLevelSamplingIfNeeded()
            }
            PeerConnection.PeerConnectionState.DISCONNECTED -> {
                _callState.update { it.copy(phase = CallConnectionPhase.RECONNECTING, isPoorConnection = false) }
                audioLevelJob?.cancel()
                audioLevelJob = null
                _audioLevel.value = 0f
            }
            PeerConnection.PeerConnectionState.FAILED -> {
                _callNotice.value = "Connection lost. Ending call."
                hangUp()
            }
            PeerConnection.PeerConnectionState.CLOSED -> {
                cleanupCallResources()
            }
            else -> Unit
        }
    }

    private fun startSignalingObservers(callId: String) {
        sessionObserverJob?.cancel()
        sessionObserverJob = viewModelScope.launch {
            repository.observeCallSession(callId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Call session observer error", firestoreError ?: error)
                    _callNotice.value = "Call connection interrupted."
                    cleanupCallResources()
                }
                .collect { remoteSession ->
                    if (remoteSession == null) {
                        cleanupCallResources()
                        return@collect
                    }
                    _callState.update {
                        it.copy(
                            session = remoteSession,
                            qualityPreset = remoteSession.qualityEnum()
                        )
                    }

                    if (remoteSession.status == CallSession.STATUS_ACCEPTED &&
                        !appliedRemoteAnswer &&
                        !remoteSession.answerSdp.isNullOrBlank()
                    ) {
                        appliedRemoteAnswer = true
                        outgoingTimeoutJob?.cancel()
                        _callState.update { it.copy(phase = CallConnectionPhase.CONNECTING) }
                        val engine = rtcEngine
                        if (engine != null) {
                            runCatching {
                                withContext(rtcDispatcher) {
                                    engine.applyRemoteAnswer(remoteSession.answerSdp)
                                }
                            }.onFailure { err ->
                                Log.w(TAG, "Failed to apply remote answer", err)
                            }
                        }
                    }

                    if (remoteSession.isTerminal) {
                        val reason = when (remoteSession.status) {
                            CallSession.STATUS_DECLINED -> "${remoteSession.peerNameFor(currentUserId)} declined the call"
                            CallSession.STATUS_MISSED -> "No answer"
                            else -> "Call ended"
                        }
                        if (remoteSession.endedBy != currentUserId) {
                            _callNotice.value = reason
                        }
                        cleanupCallResources()
                    }
                }
        }

        candidatesObserverJob?.cancel()
        candidatesObserverJob = viewModelScope.launch {
            repository.observeRemoteCandidates(callId, currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Remote ICE candidates observer error", firestoreError ?: error)
                }
                .collect { candidates ->
                    val engine = rtcEngine ?: return@collect
                    val newCandidates = candidates.filter { candidate ->
                        val cid = candidate.id.orEmpty()
                        cid.isNotBlank() && appliedCandidateIds.add(cid)
                    }
                    if (newCandidates.isNotEmpty()) {
                        withContext(rtcDispatcher) {
                            newCandidates.forEach { engine.addRemoteIceCandidate(it) }
                        }
                    }
                }
        }
    }

    private fun startDurationTimerIfNeeded() {
        if (durationTimerJob?.isActive == true) return
        durationTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _callDurationSeconds.update { it + 1L }
            }
        }
    }

    private fun startAudioLevelSamplingIfNeeded() {
        if (audioLevelJob?.isActive == true) return
        audioLevelJob = viewModelScope.launch(rtcDispatcher) {
            while (isActive) {
                delay(AUDIO_LEVEL_INTERVAL_MS)
                val state = _callState.value
                val engine = rtcEngine
                if (state.phase == CallConnectionPhase.CONNECTED && engine != null) {
                    engine.sampleCallTelemetry(isMuted = state.isMuted) { level, isPoor ->
                        _audioLevel.value = level
                        if (_callState.value.isPoorConnection != isPoor) {
                            _callState.update { it.copy(isPoorConnection = isPoor) }
                        }
                    }
                } else {
                    _audioLevel.value = 0f
                }
            }
        }
    }

    private fun startOutgoingNoAnswerTimer(callId: String) {
        outgoingTimeoutJob?.cancel()
        outgoingTimeoutJob = viewModelScope.launch {
            delay(45_000L)
            val current = _callState.value
            if (current.session?.id == callId &&
                (current.phase == CallConnectionPhase.DIALING ||
                    current.phase == CallConnectionPhase.RINGING_OUTGOING)
            ) {
                _callNotice.value = "No answer"
                cleanupCallResources()
                repository.endCall(callId, asMissed = true)
            }
        }
    }

    private fun cleanupCallResources(): Job {
        synchronized(candidateBufferLock) {
            activeCallId = null
            isCallSessionPublished = false
            pendingLocalCandidates.clear()
        }
        callSetupJob?.cancel()
        callSetupJob = null
        iceSendParentJob?.cancel()
        iceSendParentJob = null
        outgoingTimeoutJob?.cancel()
        outgoingTimeoutJob = null
        durationTimerJob?.cancel()
        durationTimerJob = null
        audioLevelJob?.cancel()
        audioLevelJob = null
        sessionObserverJob?.cancel()
        sessionObserverJob = null
        candidatesObserverJob?.cancel()
        candidatesObserverJob = null

        val engineToDispose = rtcEngine
        rtcEngine = null
        pendingLocalRenderer = null
        pendingRemoteRenderer = null

        val cleanupJob = rtcScope.launch {
            if (engineToDispose != null) {
                runCatching { engineToDispose.dispose() }
                    .onFailure { Log.w(TAG, "Error disposing WebRTC engine", it) }
            }
            audioController.stopCallAudio()
        }

        appliedCandidateIds.clear()
        appliedRemoteAnswer = false
        _callDurationSeconds.value = 0L
        _audioLevel.value = 0f
        _callState.value = ActiveCallUiState()
        return cleanupJob
    }

    override fun onCleared() {
        super.onCleared()
        stopIncomingCallListener()
        val cleanupJob = cleanupCallResources()
        cleanupJob.invokeOnCompletion {
            rtcScope.cancel()
            runCatching { rtcExecutor.shutdown() }
        }
    }

    private companion object {
        const val TAG = "CallViewModel"
        const val MAX_BUFFERED_ICE_CANDIDATES = 64
        const val AUDIO_LEVEL_INTERVAL_MS = 100L // 10Hz throttled audio-level & connection telemetry
    }
}


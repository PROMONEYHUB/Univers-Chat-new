package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ln
import kotlin.math.max

@Immutable
data class RecordedVoiceFile(
    val file: File,
    val durationSec: Int
)

@Immutable
data class VoicePlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val progress: Float = 0f,
    val positionSec: Int = 0,
    val durationSec: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

class VoiceNoteRecorder(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun start(): Result<Unit> = runCatching {
        stopInternal(deleteFile = true)
        requestRecordingFocus()
        val file = File(appContext.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(12_000)
                setMaxDuration(MAX_DURATION_MS)
                setMaxFileSize(MAX_FILE_SIZE_BYTES)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
        } catch (err: Exception) {
            runCatching { mr.release() }
            runCatching { file.delete() }
            abandonRecordingFocus()
            throw err
        }
        recorder = mr
        outputFile = file
        startedAtMs = System.currentTimeMillis()
    }

    /**
     * Reads normalized live microphone amplitude in [0f, 1f] for waveform metering.
     */
    fun currentNormalizedAmplitude(): Float {
        val raw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        if (raw <= 0) return 0.08f
        val normalized = (ln(raw.toDouble() + 1.0) / ln(32768.0)).toFloat()
        return normalized.coerceIn(0.08f, 1f)
    }

    /**
     * Stops recording and returns the local AAC `.m4a` file ready for Firestore inline Base64 encoding.
     */
    fun stopRecording(): Result<RecordedVoiceFile> = runCatching {
        val file = outputFile ?: error("No active voice recording.")
        val elapsedMs = max(0L, System.currentTimeMillis() - startedAtMs)
        val elapsedSec = ((elapsedMs + 450L) / 1000L).toInt().coerceIn(1, MAX_DURATION_SEC)
        try {
            recorder?.stop()
        } catch (err: Exception) {
            file.delete()
            outputFile = null
            throw IllegalStateException("Recording was too short. Speak a little longer.", err)
        } finally {
            runCatching { recorder?.release() }
            recorder = null
            abandonRecordingFocus()
        }
        outputFile = null
        require(file.exists() && file.length() >= 256L) {
            file.delete()
            "Recording was too short. Hold or speak a little longer."
        }
        RecordedVoiceFile(file = file, durationSec = elapsedSec)
    }

    fun cancel() {
        stopInternal(deleteFile = true)
    }

    private fun stopInternal(deleteFile: Boolean) {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        abandonRecordingFocus()
        if (deleteFile) {
            outputFile?.delete()
        }
        outputFile = null
    }

    private fun requestRecordingFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setWillPauseWhenDucked(true)
                .build()
            focusRequest = req
            runCatching { manager.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                manager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
                )
            }
        }
    }

    private fun abandonRecordingFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { req -> runCatching { manager.abandonAudioFocusRequest(req) } }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { manager.abandonAudioFocus(null) }
        }
    }

    companion object {
        const val MAX_DURATION_SEC = 40
        const val MAX_DURATION_MS = MAX_DURATION_SEC * 1000
        private const val MAX_FILE_SIZE_BYTES = 68_000L
        const val MAX_AUDIO_BASE64_LENGTH = 95_000

        /**
         * Encodes a recorded `.m4a` voice file into a Firestore-safe Base64 string.
         */
        fun encodeFileToBase64(file: File): Result<String> = runCatching {
            require(file.exists() && file.length() >= 128L) {
                "Recorded audio file is missing or empty."
            }
            val bytes = file.readBytes()
            require(bytes.size <= 71_000) {
                "Voice message is too long. Please keep recordings under $MAX_DURATION_SEC seconds."
            }
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            require(encoded.length in 16..MAX_AUDIO_BASE64_LENGTH) {
                "Voice message exceeds Firestore size limit."
            }
            encoded
        }
    }
}

class VoiceNotePlayer(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var tempFile: File? = null
    private var progressJob: Job? = null
    private var prepareJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.setVolume(1f, 1f) }
            }
        }
    }

    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    var onNaturalCompletion: ((String) -> Unit)? = null
    private var currentSpeed: Float = 1.0f

    fun setSpeed(speed: Float) {
        val normalized = normalizeVoicePlaybackSpeed(speed)
        currentSpeed = normalized
        val player = mediaPlayer
        if (player != null && runCatching { player.isPlaying }.getOrDefault(false)) {
            applySpeedToPlayer(player, normalized)
        }
        _state.value = _state.value.copy(playbackSpeed = normalized)
    }

    fun cycleSpeed(): Float {
        val next = nextVoicePlaybackSpeed(currentSpeed)
        setSpeed(next)
        return next
    }

    fun pause() {
        val player = mediaPlayer ?: return
        val current = _state.value
        if (!current.isPlaying) return
        runCatching {
            if (player.isPlaying) {
                player.pause()
            }
        }
        progressJob?.cancel()
        abandonPlaybackFocus()
        _state.value = current.copy(isPlaying = false)
    }

    fun seekTo(messageId: String, fraction: Float) {
        val player = mediaPlayer ?: return
        if (_state.value.activeMessageId != messageId) return
        val duration = runCatching { player.duration }.getOrDefault(0)
        if (duration <= 0) return
        val clamped = fraction.coerceIn(0f, 1f)
        val targetMs = (duration * clamped).toInt()
        runCatching { player.seekTo(targetMs) }
        _state.value = _state.value.copy(
            progress = clamped,
            positionSec = targetMs / 1000
        )
    }

    private fun applySpeedToPlayer(player: MediaPlayer, speed: Float) {
        runCatching {
            val params = player.playbackParams
            params.speed = speed
            player.playbackParams = params
        }
    }

    /**
     * Toggles playback for a voice message backed by either a Firebase Storage HTTPS URL
     * (`audioUrl`) or a legacy inline Base64 payload (`audioBase64`).
     */
    fun togglePlayback(
        messageId: String,
        audioUrl: String? = null,
        audioBase64: String? = null
    ) {
        val current = _state.value
        val player = mediaPlayer
        if (current.activeMessageId == messageId && player != null) {
            if (current.isBuffering) {
                stop()
                return
            }
            if (runCatching { player.isPlaying }.getOrDefault(false)) {
                pause()
            } else {
                requestPlaybackFocus()
                runCatching { player.setVolume(1f, 1f) }
                runCatching { player.start() }
                applySpeedToPlayer(player, currentSpeed)
                _state.value = current.copy(isPlaying = true, playbackSpeed = currentSpeed)
                startProgressLoop(messageId, player)
            }
            return
        }

        stop()

        val cleanUrl = audioUrl?.trim()?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }
        if (cleanUrl != null) {
            playRemoteUrl(messageId, cleanUrl)
        } else if (!audioBase64.isNullOrBlank()) {
            playLegacyBase64(messageId, audioBase64)
        }
    }

    /**
     * Toggles playback of a local recorded audio file (used for pre-send voice note review).
     */
    fun toggleLocalFilePlayback(previewId: String, file: File) {
        val current = _state.value
        val player = mediaPlayer
        if (current.activeMessageId == previewId && player != null) {
            if (current.isBuffering) {
                stop()
                return
            }
            if (runCatching { player.isPlaying }.getOrDefault(false)) {
                pause()
            } else {
                requestPlaybackFocus()
                runCatching { player.setVolume(1f, 1f) }
                runCatching { player.start() }
                applySpeedToPlayer(player, currentSpeed)
                _state.value = current.copy(isPlaying = true, playbackSpeed = currentSpeed)
                startProgressLoop(previewId, player)
            }
            return
        }

        stop()
        if (!file.exists()) {
            stop(errorMessage = "Preview file unavailable")
            return
        }
        requestPlaybackFocus()
        _state.value = VoicePlaybackState(
            activeMessageId = previewId,
            isPlaying = false,
            isBuffering = true,
            progress = 0f,
            positionSec = 0,
            playbackSpeed = currentSpeed
        )
        prepareJob?.cancel()
        prepareJob = scope.launch {
            runCatching {
                val mp = withContext(Dispatchers.IO) {
                    MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        setDataSource(file.absolutePath)
                        prepare()
                    }
                }
                if (!isActive || _state.value.activeMessageId != previewId) {
                    runCatching { mp.release() }
                    return@launch
                }
                mp.setOnCompletionListener { stop() }
                mp.setOnErrorListener { _, _, _ ->
                    stop(errorMessage = "Unable to play preview")
                    true
                }
                mp.start()
                applySpeedToPlayer(mp, currentSpeed)
                mediaPlayer = mp
                val totalSec = (mp.duration / 1000).coerceAtLeast(1)
                _state.value = VoicePlaybackState(
                    activeMessageId = previewId,
                    isPlaying = true,
                    isBuffering = false,
                    progress = 0f,
                    positionSec = 0,
                    durationSec = totalSec,
                    playbackSpeed = currentSpeed
                )
                startProgressLoop(previewId, mp)
            }.onFailure {
                if (isActive) {
                    stop(errorMessage = "Unable to play preview")
                }
            }
        }
    }

    private fun playRemoteUrl(messageId: String, url: String) {
        requestPlaybackFocus()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener { prepared ->
                    if (mediaPlayer !== prepared) {
                        runCatching { prepared.release() }
                        return@setOnPreparedListener
                    }
                    val totalSec = (prepared.duration / 1000).coerceAtLeast(1)
                    prepared.start()
                    applySpeedToPlayer(prepared, currentSpeed)
                    _state.value = VoicePlaybackState(
                        activeMessageId = messageId,
                        isPlaying = true,
                        isBuffering = false,
                        progress = 0f,
                        positionSec = 0,
                        durationSec = totalSec,
                        playbackSpeed = currentSpeed
                    )
                    startProgressLoop(messageId, prepared)
                }
                setOnCompletionListener {
                    stop()
                    onNaturalCompletion?.invoke(messageId)
                }
                setOnErrorListener { _, _, _ ->
                    stop(errorMessage = "Unable to play audio message")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
            _state.value = VoicePlaybackState(
                activeMessageId = messageId,
                isPlaying = false,
                isBuffering = true,
                progress = 0f,
                positionSec = 0,
                playbackSpeed = currentSpeed
            )
        }.onFailure {
            stop(errorMessage = "Unable to play audio message")
        }
    }

    private fun playLegacyBase64(messageId: String, audioBase64: String) {
        requestPlaybackFocus()
        _state.value = VoicePlaybackState(
            activeMessageId = messageId,
            isPlaying = false,
            isBuffering = true,
            progress = 0f,
            positionSec = 0,
            playbackSpeed = currentSpeed
        )
        prepareJob?.cancel()
        prepareJob = scope.launch {
            runCatching {
                val safeId = messageId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(16).ifBlank { "voice" }
                val file = withContext(Dispatchers.IO) {
                    val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
                    val outFile = File(appContext.cacheDir, "play_${safeId}_${System.currentTimeMillis()}.m4a")
                    FileOutputStream(outFile).use { it.write(bytes) }
                    outFile
                }
                if (!isActive || _state.value.activeMessageId != messageId) {
                    withContext(Dispatchers.IO) { file.delete() }
                    return@launch
                }
                tempFile = file

                val mp = withContext(Dispatchers.IO) {
                    MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        setDataSource(file.absolutePath)
                        prepare()
                    }
                }
                if (!isActive || _state.value.activeMessageId != messageId) {
                    runCatching { mp.release() }
                    return@launch
                }
                mp.setOnCompletionListener {
                    stop()
                    onNaturalCompletion?.invoke(messageId)
                }
                mp.setOnErrorListener { _, _, _ ->
                    stop(errorMessage = "Unable to play audio message")
                    true
                }
                mp.start()
                applySpeedToPlayer(mp, currentSpeed)
                mediaPlayer = mp
                val totalSec = (mp.duration / 1000).coerceAtLeast(1)
                _state.value = VoicePlaybackState(
                    activeMessageId = messageId,
                    isPlaying = true,
                    isBuffering = false,
                    progress = 0f,
                    positionSec = 0,
                    durationSec = totalSec,
                    playbackSpeed = currentSpeed
                )
                startProgressLoop(messageId, mp)
            }.onFailure {
                if (isActive) {
                    stop(errorMessage = "Unable to play audio message")
                }
            }
        }
    }

    private fun startProgressLoop(messageId: String, player: MediaPlayer) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && mediaPlayer === player) {
                val duration = runCatching { player.duration }.getOrDefault(1).coerceAtLeast(1)
                val currentPos = runCatching { player.currentPosition }.getOrDefault(0).coerceIn(0, duration)
                val playing = runCatching { player.isPlaying }.getOrDefault(false)
                _state.value = VoicePlaybackState(
                    activeMessageId = messageId,
                    isPlaying = playing,
                    isBuffering = false,
                    progress = (currentPos.toFloat() / duration.toFloat()).coerceIn(0f, 1f),
                    positionSec = currentPos / 1000,
                    durationSec = (duration / 1000).coerceAtLeast(1),
                    playbackSpeed = currentSpeed
                )
                if (!playing) break
                delay(80L)
            }
        }
    }

    private fun requestPlaybackFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
                .also { focusRequest = it }
            runCatching { manager.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                manager.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        }
    }

    private fun abandonPlaybackFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { req -> runCatching { manager.abandonAudioFocusRequest(req) } }
        } else {
            @Suppress("DEPRECATION")
            runCatching { manager.abandonAudioFocus(focusChangeListener) }
        }
    }

    fun stop(errorMessage: String? = null) {
        prepareJob?.cancel()
        prepareJob = null
        progressJob?.cancel()
        progressJob = null
        val oldPlayer = mediaPlayer
        mediaPlayer = null
        val fileToDelete = tempFile
        tempFile = null
        abandonPlaybackFocus()
        _state.value = VoicePlaybackState(playbackSpeed = currentSpeed, errorMessage = errorMessage)
        scope.launch(Dispatchers.IO) {
            runCatching { oldPlayer?.stop() }
            runCatching { oldPlayer?.release() }
            runCatching { fileToDelete?.delete() }
        }
    }

    fun release() {
        stop()
        focusRequest = null
    }
}

fun formatDurationSec(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%d:%02d".format(mins, secs)
}

fun normalizeVoicePlaybackSpeed(speed: Float): Float = when {
    speed >= 1.9f -> 2.0f
    speed >= 1.4f -> 1.5f
    else -> 1.0f
}

fun nextVoicePlaybackSpeed(current: Float): Float = when {
    current < 1.25f -> 1.5f
    current < 1.75f -> 2.0f
    else -> 1.0f
}

fun formatPlaybackSpeedLabel(speed: Float): String = when {
    speed >= 1.9f -> "2×"
    speed >= 1.4f -> "1.5×"
    else -> "1×"
}

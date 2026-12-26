package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Animated real-time waveform visualizer for active voice note recording.
 * Displays center-mirrored bars driven by rolling microphone [samples],
 * gentle edge tapering, trailing fade, and subtle ambient motion during quiet moments.
 * All per-frame updates run inside `DrawScope` to avoid recompositions.
 */
@Composable
fun RecordingWaveformVisualizer(
    samples: List<Float>,
    currentAmplitude: Float,
    barColor: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 22
) {
    val reduceMotion = useReduceMotion()
    val smoothAmpState = animateFloatAsState(
        targetValue = currentAmplitude.coerceIn(0.08f, 1f),
        animationSpec = tween(durationMillis = 80, easing = UniversMotion.FluidOutEasing),
        label = "rec_wave_amp"
    )
    val phaseState = if (reduceMotion) {
        remember { mutableStateOf(0f) }
    } else {
        val transition = rememberInfiniteTransition(label = "rec_wave_phase")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rec_phase_rad"
        )
    }

    Canvas(
        modifier = modifier.semantics {
            contentDescription = "Recording audio waveform"
        }
    ) {
        if (barCount <= 0 || size.width <= 0f || size.height <= 0f) return@Canvas
        val step = size.width / barCount
        val barWidth = (step * 0.50f).coerceIn(2.dp.toPx(), 3.6.dp.toPx())
        val centerY = size.height / 2f
        val liveAmp = smoothAmpState.value
        val phase = phaseState.value

        for (idx in 0 until barCount) {
            val edgeProgress = idx.toFloat() / (barCount - 1).coerceAtLeast(1)
            // Soft bell taper at outer edges for an editorial silhouette
            val edgeTaper = (0.58f + 0.42f * sin(edgeProgress * PI.toFloat())).coerceIn(0.55f, 1f)

            val sampleIdx = samples.size - barCount + idx
            val baseLevel = if (samples.isNotEmpty() && sampleIdx >= 0) {
                samples[sampleIdx].coerceIn(0.10f, 1f)
            } else if (samples.isEmpty()) {
                (liveAmp * (0.45f + 0.45f * abs(sin(idx * 0.65f + phase)))).coerceIn(0.10f, 1f)
            } else {
                0.10f
            }

            // Gentle harmonic ripple along the newest bars so low volume still feels alive
            val recency = if (sampleIdx >= 0) {
                (0.45f + 0.55f * edgeProgress).coerceIn(0.45f, 1f)
            } else {
                0.28f + 0.25f * edgeProgress
            }
            val shimmer = if (reduceMotion) 0f else (sin(phase * 1.4f - idx * 0.55f) * 0.08f * liveAmp)
            val normalizedHeight = ((baseLevel + shimmer) * edgeTaper).coerceIn(0.12f, 1f)
            val halfH = (size.height * normalizedHeight * 0.47f).coerceAtLeast(barWidth * 0.55f)
            val x = idx * step + step * 0.5f

            val isPeak = baseLevel > 0.72f
            val alpha = (if (isPeak) 1f else 0.88f) * recency

            drawLine(
                color = barColor.copy(alpha = alpha.coerceIn(0.22f, 1f)),
                start = Offset(x, centerY - halfH),
                end = Offset(x, centerY + halfH),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Interactive animated waveform visualizer for audio message playback and pre-send review.
 * Supports tap-to-seek, horizontal drag scrubbing with an expanding playhead knob,
 * and subtle harmonic breathing around the active playhead while [isPlaying] is true.
 */
@Composable
fun PlaybackWaveformVisualizer(
    barHeights: FloatArray,
    progress: Float,
    isActive: Boolean,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    onSeek: ((Float) -> Unit)? = null,
    onScrubFractionChange: ((Float?) -> Unit)? = null
) {
    val reduceMotion = useReduceMotion()
    var localScrubFraction by remember { mutableStateOf<Float?>(null) }
    val displayFraction = (localScrubFraction ?: if (isActive) progress else 0f).coerceIn(0f, 1f)

    val animatedProgressState = animateFloatAsState(
        targetValue = displayFraction,
        animationSpec = tween(
            durationMillis = if (localScrubFraction != null || reduceMotion) 0 else 80,
            easing = UniversMotion.FluidOutEasing
        ),
        label = "play_wave_progress"
    )

    val pulsePhaseState = if (reduceMotion || !isPlaying) {
        remember { mutableStateOf(0f) }
    } else {
        val transition = rememberInfiniteTransition(label = "play_wave_pulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "play_phase_rad"
        )
    }

    val interactive = isActive && onSeek != null

    Canvas(
        modifier = modifier
            .pointerInput(interactive, onSeek) {
                if (interactive && onSeek != null) {
                    detectTapGestures { offset ->
                        val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        localScrubFraction = null
                        onScrubFractionChange?.invoke(null)
                        onSeek(fraction)
                    }
                }
            }
            .pointerInput(interactive, onSeek) {
                if (interactive && onSeek != null) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            val fraction = (startOffset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            localScrubFraction = fraction
                            onScrubFractionChange?.invoke(fraction)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            localScrubFraction = fraction
                            onScrubFractionChange?.invoke(fraction)
                        },
                        onDragEnd = {
                            val target = localScrubFraction
                            localScrubFraction = null
                            onScrubFractionChange?.invoke(null)
                            if (target != null) {
                                onSeek(target)
                            }
                        },
                        onDragCancel = {
                            localScrubFraction = null
                            onScrubFractionChange?.invoke(null)
                        }
                    )
                }
            }
            .semantics {
                contentDescription = "Audio message waveform"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = displayFraction,
                    range = 0f..1f
                )
            }
    ) {
        val count = barHeights.size
        if (count <= 0 || size.width <= 0f || size.height <= 0f) return@Canvas

        val step = size.width / count
        val barWidth = (step * 0.48f).coerceIn(2.dp.toPx(), 2.9.dp.toPx())
        val centerY = size.height / 2f
        val progressFraction = if (isActive) animatedProgressState.value.coerceIn(0f, 1f) else 0f
        val playheadIndex = progressFraction * count
        val activeCount = playheadIndex.toInt()
        val pulsePhase = pulsePhaseState.value
        val isScrubbing = localScrubFraction != null

        for (idx in 0 until count) {
            val baseHeight = barHeights[idx].coerceIn(0.16f, 1f)

            // Smooth animated boost around the active playhead while playing
            val dynamicBoost = if (isPlaying && !reduceMotion) {
                val distance = abs(idx - playheadIndex)
                val envelope = (1f - (distance / 4.5f)).coerceIn(0f, 1f)
                val ripple = (sin(pulsePhase * 1.8f - idx * 0.72f) * 0.5f + 0.5f)
                envelope * ripple * 0.24f
            } else {
                0f
            }

            val halfH = (size.height * (baseHeight + dynamicBoost).coerceAtMost(1f) * 0.43f)
                .coerceAtLeast(barWidth * 0.6f)
            val x = idx * step + step * 0.5f
            val filled = isActive && (idx < activeCount || (isPlaying && idx == activeCount))

            drawLine(
                color = if (filled) activeColor else inactiveColor,
                start = Offset(x, centerY - halfH),
                end = Offset(x, centerY + halfH),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }

        if (isActive) {
            val knobRadius = if (isScrubbing) 5.5.dp.toPx() else 4.dp.toPx()
            val knobX = (progressFraction * size.width).coerceIn(
                knobRadius,
                (size.width - knobRadius).coerceAtLeast(knobRadius)
            )
            if (isScrubbing || isPlaying) {
                drawCircle(
                    color = activeColor.copy(alpha = if (isScrubbing) 0.26f else 0.18f),
                    radius = knobRadius + 3.dp.toPx(),
                    center = Offset(knobX, centerY)
                )
            }
            drawCircle(
                color = activeColor,
                radius = knobRadius,
                center = Offset(knobX, centerY)
            )
        }
    }
}

/**
 * Compact 4-bar animated equalizer icon for the docked now-playing voice mini bar.
 */
@Composable
fun MiniEqualizerBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val reduceMotion = useReduceMotion()
    val phaseState = if (reduceMotion || !isPlaying) {
        remember { mutableStateOf(0f) }
    } else {
        val transition = rememberInfiniteTransition(label = "mini_eq_phase")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "mini_eq_rad"
        )
    }

    Canvas(modifier = modifier) {
        val count = 4
        val step = size.width / count
        val barWidth = (step * 0.56f).coerceIn(2.dp.toPx(), 3.dp.toPx())
        val phase = phaseState.value
        val idleHeights = floatArrayOf(0.45f, 0.85f, 0.60f, 0.35f)
        for (idx in 0 until count) {
            val hFraction = if (isPlaying && !reduceMotion) {
                val wave = sin(phase * (1.1f + idx * 0.25f) + idx * 1.4f) * 0.5f + 0.5f
                (0.24f + wave * 0.72f).coerceIn(0.22f, 1f)
            } else {
                idleHeights[idx]
            }
            val barH = (size.height * hFraction).coerceAtLeast(barWidth)
            val x = idx * step + step * 0.5f
            drawLine(
                color = color,
                start = Offset(x, size.height - barH),
                end = Offset(x, size.height),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Generates deterministic, natural-looking mirrored waveform amplitudes seeded by [seedKey]
 * for voice notes that don't yet carry stored sample metadata.
 */
fun rememberWaveformHeights(seedKey: String, barCount: Int = 34): FloatArray {
    val seed = seedKey.hashCode()
    return FloatArray(barCount) { idx ->
        val envelope = when {
            idx < 3 || idx > barCount - 4 -> 0.42f
            idx % 6 == 0 -> 0.96f
            idx % 3 == 0 -> 0.74f
            else -> 0.85f
        }
        val v = ((seed ushr (idx % 16)) xor (idx * 73 + 19)) and 0xFF
        ((0.20f + (v % 80) / 100f) * envelope).coerceIn(0.18f, 1f)
    }
}

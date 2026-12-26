package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.auth.BrandMark
import com.example.ui.theme.TelegramDarkBackground
import com.example.ui.theme.UniversPrimary
import com.example.ui.theme.UniversSuccess
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Phases for the Bubble Chat biometric scan -> processing ring -> checkmark -> liquid wave reveal.
 */
enum class BubbleUnlockPhase(val statusLabel: String) {
    IDLE(""),
    SCANNING("Scanning"),
    PROCESSING("Processing"),
    UNLOCKED("Unlocked"),
    WAVE_REVEAL("Unlocked");

    val isModalVisible: Boolean
        get() = this == SCANNING || this == PROCESSING || this == UNLOCKED

    val isOverlayBlocking: Boolean
        get() = this != IDLE
}

/**
 * Pure timing constants for deterministic unlock choreography and unit testing.
 */
object BubbleUnlockTimings {
    const val PROCESSING_MS = 460L
    const val UNLOCKED_MS = 480L
    const val WAVE_REVEAL_MS = 1050L
    const val REDUCED_WAVE_REVEAL_MS = 220L
    const val WAVE_MIDPOINT_FRACTION = 0.44f
}

/**
 * Palette used across the Bubble unlock scan mesh and layered liquid wave wipe.
 */
private object BubbleWavePalette {
    val DeepNavy = Color(0xFF000000)
    val ModalSurface = Color(0xFF0D0D0D)
    val ModalBorder = Color(0x3DFFFFFF)
    val Scrim = Color(0xCC000000)
    val ElectricBlue = Color(0xFFFFFFFF)
    val SkyCyan = Color(0xFFD9D9D9)
    val Periwinkle = Color(0xFFA6A6A6)
    val SoftLilac = Color(0xFFFFFFFF)
    val MintGlow = Color(0xFFE5E5E5)
    val MintBright = Color(0xFFFFFFFF)
}

/**
 * Pure helper computing a single sine-wave crest Y position across normalized X.
 * Kept internal for fast JVM unit testing.
 */
internal fun computeBubbleWaveY(
    baseFractionY: Float,
    heightPx: Float,
    xFraction: Float,
    phaseRad: Float,
    amplitudePx: Float,
    frequency: Float = 2f
): Float {
    val primary = sin((xFraction * frequency * PI.toFloat()) + phaseRad)
    val harmonic = 0.35f * cos((xFraction * (frequency * 1.65f) * PI.toFloat()) - phaseRad * 0.7f)
    return (baseFractionY * heightPx) + (primary + harmonic) * amplitudePx
}

/**
 * Ambient rising translucent bubbles rendered behind the Bubble Chat lock screen and wave wipe.
 */
@Composable
fun BubbleAmbientField(
    modifier: Modifier = Modifier,
    bubbleTint: Color = BubbleWavePalette.SkyCyan,
    accentTint: Color = BubbleWavePalette.ElectricBlue
) {
    val reduceMotion = useReduceMotion()
    val infinite = rememberInfiniteTransition(label = "bubble_ambient_field")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubble_ambient_drift"
    )
    val t = if (reduceMotion) 0.3f else drift

    val seeds = remember {
        listOf(
            BubbleSeed(0.14f, 0.18f, 34f, 0.09f, 0.0f),
            BubbleSeed(0.84f, 0.12f, 22f, 0.11f, 0.25f),
            BubbleSeed(0.72f, 0.36f, 46f, 0.07f, 0.52f),
            BubbleSeed(0.22f, 0.44f, 18f, 0.12f, 0.78f),
            BubbleSeed(0.90f, 0.52f, 14f, 0.10f, 0.38f),
            BubbleSeed(0.46f, 0.10f, 12f, 0.08f, 0.61f),
            BubbleSeed(0.08f, 0.64f, 28f, 0.06f, 0.14f)
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        seeds.forEachIndexed { idx, s ->
            val bob = sin(((t + s.phaseOffset) % 1f) * 2f * PI.toFloat())
            val sway = cos(((t + s.phaseOffset * 1.3f) % 1f) * 2f * PI.toFloat())
            val cx = w * s.xFraction + sway * 14f
            val cy = h * s.yFraction + bob * 18f
            val r = s.radiusDp * density
            val baseColor = if (idx % 2 == 0) bubbleTint else accentTint

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        baseColor.copy(alpha = s.alpha * 1.4f),
                        baseColor.copy(alpha = s.alpha * 0.25f),
                        Color.Transparent
                    ),
                    center = Offset(cx - r * 0.25f, cy - r * 0.25f),
                    radius = r * 1.25f
                ),
                radius = r * 1.25f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = baseColor.copy(alpha = s.alpha * 1.8f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx())
            )
            // Specular highlight dot
            drawCircle(
                color = Color.White.copy(alpha = s.alpha * 2.2f),
                radius = r * 0.16f,
                center = Offset(cx - r * 0.34f, cy - r * 0.34f)
            )
        }
    }
}

private data class BubbleSeed(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val alpha: Float,
    val phaseOffset: Float
)

/**
 * Floating dark modal showing the Bubble biometric wireframe scan -> circular progress ring -> checkmark.
 */
@Composable
fun BubbleUnlockModalOverlay(
    phase: BubbleUnlockPhase,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val reduceMotion = useReduceMotion()
    AnimatedVisibility(
        visible = phase.isModalVisible,
        enter = fadeIn(tween(180)) + scaleIn(
            initialScale = if (reduceMotion) 1f else 0.90f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ),
        exit = fadeOut(tween(220)) + scaleOut(
            targetScale = if (reduceMotion) 1f else 0.94f,
            animationSpec = tween(220, easing = FastOutSlowInEasing)
        ),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BubbleWavePalette.Scrim)
                .testTag("bubble_unlock_modal_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = BubbleWavePalette.ModalSurface,
                shadowElevation = 24.dp,
                modifier = Modifier
                    .width(244.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                BubbleWavePalette.ModalBorder,
                                Color(0x18FFFFFF)
                            )
                        ),
                        shape = RoundedCornerShape(30.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier.size(124.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = phase,
                            transitionSpec = {
                                (fadeIn(tween(220)) + scaleIn(
                                    initialScale = if (reduceMotion) 1f else 0.86f,
                                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                                )) togetherWith (fadeOut(tween(180)) + scaleOut(
                                    targetScale = if (reduceMotion) 1f else 0.90f,
                                    animationSpec = tween(180)
                                ))
                            },
                            label = "bubble_unlock_stage_glyph"
                        ) { stage ->
                            when (stage) {
                                BubbleUnlockPhase.SCANNING -> BubbleScanMeshCanvas(
                                    modifier = Modifier.fillMaxSize()
                                )
                                BubbleUnlockPhase.PROCESSING -> BubbleProgressRingCanvas(
                                    modifier = Modifier.fillMaxSize()
                                )
                                BubbleUnlockPhase.UNLOCKED,
                                BubbleUnlockPhase.WAVE_REVEAL,
                                BubbleUnlockPhase.IDLE -> BubbleCheckmarkBadgeCanvas(
                                    animateDraw = stage == BubbleUnlockPhase.UNLOCKED,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    AnimatedContent(
                        targetState = phase.statusLabel,
                        transitionSpec = {
                            fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                        },
                        label = "bubble_unlock_status_text"
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (phase == BubbleUnlockPhase.UNLOCKED) {
                                BubbleWavePalette.MintBright
                            } else {
                                Color.White
                            }
                        )
                    }

                    if (phase != BubbleUnlockPhase.UNLOCKED && onCancel != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("app_lock_cancel_button")
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF9A9A9A)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * Glowing mint/cyan wireframe bubble-face mesh with drifting scan line and orbital micro-bubbles.
 */
@Composable
private fun BubbleScanMeshCanvas(modifier: Modifier = Modifier) {
    val reduceMotion = useReduceMotion()
    val infinite = rememberInfiniteTransition(label = "bubble_scan_mesh")
    val sweepProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bubble_scan_sweep"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bubble_scan_pulse"
    )

    val sweep = if (reduceMotion) 0.5f else sweepProgress
    val glow = if (reduceMotion) 0.9f else pulse

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val minDim = size.minDimension

        // Radial ambient aura behind the mesh
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    BubbleWavePalette.MintGlow.copy(alpha = 0.20f * glow),
                    BubbleWavePalette.SkyCyan.copy(alpha = 0.10f * glow),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = minDim * 0.55f
            ),
            radius = minDim * 0.55f,
            center = Offset(cx, cy)
        )

        // Outer corner brackets reminiscent of Face ID scan framing
        val cornerLen = minDim * 0.18f
        val pad = minDim * 0.08f
        val cornerRadius = minDim * 0.12f
        val bracketStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
        val bracketColor = Color.White.copy(alpha = 0.88f)
        drawScanCornerBrackets(
            left = pad,
            top = pad,
            right = w - pad,
            bottom = h - pad,
            len = cornerLen,
            radius = cornerRadius,
            color = bracketColor,
            stroke = bracketStroke
        )

        // Bubble-node wireframe face mesh
        val meshColor = BubbleWavePalette.MintGlow.copy(alpha = 0.86f * glow)
        val meshSecondary = BubbleWavePalette.SkyCyan.copy(alpha = 0.62f * glow)
        val headRx = minDim * 0.24f
        val headRy = minDim * 0.30f

        // Outer geodesic oval contour
        drawOval(
            color = meshColor,
            topLeft = Offset(cx - headRx, cy - headRy),
            size = Size(headRx * 2f, headRy * 2f),
            style = Stroke(width = 1.6.dp.toPx())
        )
        // Inner vertical meridian curves
        drawOval(
            color = meshSecondary,
            topLeft = Offset(cx - headRx * 0.52f, cy - headRy * 0.96f),
            size = Size(headRx * 1.04f, headRy * 1.92f),
            style = Stroke(width = 1.1.dp.toPx())
        )

        // Horizontal biometric latitude bands
        val latitudes = listOf(-0.55f, -0.22f, 0.12f, 0.45f, 0.72f)
        latitudes.forEach { lat ->
            val y = cy + headRy * lat
            val halfSpan = headRx * kotlin.math.sqrt((1f - lat * lat).coerceAtLeast(0.05f))
            drawLine(
                color = meshSecondary.copy(alpha = 0.50f),
                start = Offset(cx - halfSpan, y),
                end = Offset(cx + halfSpan, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Stylized eyes & nose bridge + friendly Bubble smile arc
        val eyeY = cy - headRy * 0.18f
        val eyeDx = headRx * 0.38f
        drawCircle(color = BubbleWavePalette.MintBright, radius = 2.8.dp.toPx(), center = Offset(cx - eyeDx, eyeY))
        drawCircle(color = BubbleWavePalette.MintBright, radius = 2.8.dp.toPx(), center = Offset(cx + eyeDx, eyeY))

        val nosePath = Path().apply {
            moveTo(cx, cy - headRy * 0.22f)
            lineTo(cx, cy + headRy * 0.14f)
            lineTo(cx - headRx * 0.12f, cy + headRy * 0.18f)
        }
        drawPath(
            path = nosePath,
            color = BubbleWavePalette.MintGlow.copy(alpha = 0.92f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        drawArc(
            color = BubbleWavePalette.MintBright,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - headRx * 0.38f, cy + headRy * 0.18f),
            size = Size(headRx * 0.76f, headRy * 0.36f),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        )

        // Glowing mesh vertices
        val nodes = listOf(
            Offset(cx, cy - headRy),
            Offset(cx - headRx * 0.72f, cy - headRy * 0.55f),
            Offset(cx + headRx * 0.72f, cy - headRy * 0.55f),
            Offset(cx - headRx, cy),
            Offset(cx + headRx, cy),
            Offset(cx - headRx * 0.75f, cy + headRy * 0.58f),
            Offset(cx + headRx * 0.75f, cy + headRy * 0.58f),
            Offset(cx, cy + headRy)
        )
        nodes.forEachIndexed { idx, pt ->
            val activeDist = kotlin.math.abs((pt.y - (cy - headRy + sweep * headRy * 2f)) / (headRy * 0.8f))
            val boost = (1f - activeDist).coerceIn(0f, 1f)
            drawCircle(
                color = if (idx % 2 == 0) BubbleWavePalette.MintBright else BubbleWavePalette.SkyCyan,
                radius = (2.0f + boost * 1.8f).dp.toPx(),
                center = pt,
                alpha = 0.55f + 0.45f * boost
            )
        }

        // Sweeping luminous scan beam
        val beamY = (cy - headRy * 1.05f) + sweep * (headRy * 2.1f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    BubbleWavePalette.MintGlow.copy(alpha = 0.28f),
                    BubbleWavePalette.SkyCyan.copy(alpha = 0.0f)
                ),
                startY = beamY - 22.dp.toPx(),
                endY = beamY + 6.dp.toPx()
            ),
            topLeft = Offset(cx - headRx * 1.18f, beamY - 22.dp.toPx()),
            size = Size(headRx * 2.36f, 28.dp.toPx())
        )
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    BubbleWavePalette.MintBright,
                    BubbleWavePalette.SkyCyan,
                    BubbleWavePalette.MintBright,
                    Color.Transparent
                )
            ),
            start = Offset(cx - headRx * 1.2f, beamY),
            end = Offset(cx + headRx * 1.2f, beamY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Subtle drifting bubble accents around mesh
        val b1 = Offset(cx - headRx * 1.35f, cy + headRy * (0.4f - sweep * 0.7f))
        val b2 = Offset(cx + headRx * 1.32f, cy - headRy * (0.35f - sweep * 0.65f))
        drawCircle(
            color = BubbleWavePalette.SkyCyan.copy(alpha = 0.55f),
            radius = 3.2.dp.toPx(),
            center = b1,
            style = Stroke(width = 1.dp.toPx())
        )
        drawCircle(
            color = BubbleWavePalette.MintBright.copy(alpha = 0.55f),
            radius = 2.4.dp.toPx(),
            center = b2,
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

private fun DrawScope.drawScanCornerBrackets(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    len: Float,
    radius: Float,
    color: Color,
    stroke: Stroke
) {
    val tl = Path().apply {
        moveTo(left, top + len)
        lineTo(left, top + radius)
        quadraticTo(left, top, left + radius, top)
        lineTo(left + len, top)
    }
    val tr = Path().apply {
        moveTo(right - len, top)
        lineTo(right - radius, top)
        quadraticTo(right, top, right, top + radius)
        lineTo(right, top + len)
    }
    val bl = Path().apply {
        moveTo(left, bottom - len)
        lineTo(left, bottom - radius)
        quadraticTo(left, bottom, left + radius, bottom)
        lineTo(left + len, bottom)
    }
    val br = Path().apply {
        moveTo(right - len, bottom)
        lineTo(right - radius, bottom)
        quadraticTo(right, bottom, right, bottom - radius)
        lineTo(right, bottom - len)
    }
    drawPath(tl, color, style = stroke)
    drawPath(tr, color, style = stroke)
    drawPath(bl, color, style = stroke)
    drawPath(br, color, style = stroke)
}

/**
 * Glowing circular progress ring with radial mint-cyan aura for the Processing phase.
 */
@Composable
private fun BubbleProgressRingCanvas(modifier: Modifier = Modifier) {
    val reduceMotion = useReduceMotion()
    val sweepFill = remember { Animatable(if (reduceMotion) 0.85f else 0.12f) }
    val infinite = rememberInfiniteTransition(label = "bubble_processing_ring")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubble_ring_spin"
    )

    LaunchedEffect(reduceMotion) {
        if (!reduceMotion) {
            sweepFill.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = BubbleUnlockTimings.PROCESSING_MS.toInt(),
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val rotation = if (reduceMotion) -90f else -90f + spin

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.minDimension * 0.36f
        val strokePx = 4.6.dp.toPx()

        // Inner mint/cyan radial aura glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    BubbleWavePalette.MintGlow.copy(alpha = 0.24f),
                    BubbleWavePalette.ElectricBlue.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = radius * 1.45f
            ),
            radius = radius * 1.45f,
            center = Offset(cx, cy)
        )

        // Subtle track ring
        drawCircle(
            color = Color.White.copy(alpha = 0.16f),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = strokePx)
        )

        // Luminous sweeping arc
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(
                    BubbleWavePalette.ElectricBlue,
                    BubbleWavePalette.SkyCyan,
                    BubbleWavePalette.MintBright,
                    BubbleWavePalette.MintGlow
                ),
                center = Offset(cx, cy)
            ),
            startAngle = rotation,
            sweepAngle = 290f * sweepFill.value,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        // Orbiting bright bubble bead
        val headRad = Math.toRadians((rotation + 290f * sweepFill.value).toDouble())
        val beadX = cx + (radius * cos(headRad)).toFloat()
        val beadY = cy + (radius * sin(headRad)).toFloat()
        drawCircle(
            color = Color.White,
            radius = 3.2.dp.toPx(),
            center = Offset(beadX, beadY)
        )
    }
}

/**
 * Crisp emerald ring with PathMeasure-drawn checkmark for the Unlocked beat and wave center anchor.
 */
@Composable
fun BubbleCheckmarkBadgeCanvas(
    animateDraw: Boolean = true,
    drawProgressOverride: Float? = null,
    modifier: Modifier = Modifier
) {
    val reduceMotion = useReduceMotion()
    val checkProgress = remember {
        Animatable(if (!animateDraw || reduceMotion) 1f else 0f)
    }
    val popScale = remember {
        Animatable(if (!animateDraw || reduceMotion) 1f else 0.84f)
    }

    LaunchedEffect(animateDraw, reduceMotion) {
        if (animateDraw && !reduceMotion) {
            checkProgress.snapTo(0f)
            popScale.snapTo(0.84f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    LaunchedEffect(animateDraw, reduceMotion) {
        if (animateDraw && !reduceMotion) {
            checkProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
        }
    }

    val effectiveProgress = (drawProgressOverride ?: checkProgress.value).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier.graphicsLayer {
            val s = if (drawProgressOverride != null) 1f else popScale.value
            scaleX = s
            scaleY = s
        }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.minDimension * 0.36f
        val strokePx = 4.6.dp.toPx()

        // Glowing emerald halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    BubbleWavePalette.MintGlow.copy(alpha = 0.28f),
                    BubbleWavePalette.MintGlow.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = radius * 1.5f
            ),
            radius = radius * 1.5f,
            center = Offset(cx, cy)
        )

        drawCircle(
            color = BubbleWavePalette.ModalSurface.copy(alpha = 0.65f),
            radius = radius,
            center = Offset(cx, cy)
        )

        drawCircle(
            color = BubbleWavePalette.MintBright,
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = strokePx)
        )

        val checkPath = Path().apply {
            moveTo(cx - radius * 0.38f, cy + radius * 0.02f)
            lineTo(cx - radius * 0.08f, cy + radius * 0.32f)
            lineTo(cx + radius * 0.42f, cy - radius * 0.26f)
        }
        val pathMeasure = PathMeasure().apply { setPath(checkPath, false) }
        val drawPath = Path()
        pathMeasure.getSegment(0f, pathMeasure.length * effectiveProgress, drawPath, true)
        drawPath(
            path = drawPath,
            color = BubbleWavePalette.MintBright,
            style = Stroke(width = 5.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Full-screen layered liquid Bubble Chat wave wipe:
 * 1. Four stacked sine-wave layers (soft lilac -> periwinkle -> electric blue -> sky cyan -> deep navy)
 *    rise smoothly across the screen while rising glossy micro-bubbles ride the crest.
 * 2. An emerald checkmark floats centered during the rise, then morphs smoothly into Bubble Chat's
 *    circular BrandMark orb on the deep midnight-navy curtain.
 * 3. Fires [onMidpoint] once the screen is fully covered so the underlying route/lock state swaps with zero flash.
 * 4. Fades/sweeps away cleanly to reveal the live Chats screen and calls [onFinished].
 */
@Composable
fun BubbleWaveTransitionOverlay(
    visible: Boolean,
    showBrandOrb: Boolean = true,
    onMidpoint: () -> Unit = {},
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val reduceMotion = useReduceMotion()
    val progress = remember { Animatable(0f) }

    LaunchedEffect(visible, reduceMotion) {
        if (!visible) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        if (reduceMotion) {
            delay(60L)
            onMidpoint()
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = BubbleUnlockTimings.REDUCED_WAVE_REVEAL_MS.toInt(),
                    easing = FastOutSlowInEasing
                )
            )
            onFinished()
            return@LaunchedEffect
        }

        var midpointFired = false
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = BubbleUnlockTimings.WAVE_REVEAL_MS.toInt(),
                easing = FastOutSlowInEasing
            )
        ) {
            if (!midpointFired && value >= BubbleUnlockTimings.WAVE_MIDPOINT_FRACTION) {
                midpointFired = true
                onMidpoint()
            }
        }
        if (!midpointFired) onMidpoint()
        onFinished()
    }

    if (!visible) return

    val p = progress.value
    // Alpha of the entire curtain smoothly dissolves during final 26% of the transition
    val curtainAlpha = when {
        reduceMotion -> (1f - p).coerceIn(0f, 1f)
        p < 0.74f -> 1f
        else -> (1f - ((p - 0.74f) / 0.26f)).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = curtainAlpha }
            .testTag("bubble_wave_transition_overlay"),
        contentAlignment = Alignment.Center
    ) {
        if (!reduceMotion) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // Normalize wave rise from below viewport (1.18) to above viewport (-0.28)
                val riseFraction = (p / 0.56f).coerceIn(0f, 1f)
                val baseY = 1.18f - (riseFraction * 1.46f)
                val phase = p * 2.8f * PI.toFloat()

                // Layer 1: Soft lilac / periwinkle crest
                drawLiquidWaveLayer(
                    baseFractionY = (baseY - 0.14f).coerceAtLeast(-0.35f),
                    amplitudePx = 28.dp.toPx(),
                    phaseRad = phase + 0.9f,
                    frequency = 2.0f,
                    fillBrush = Brush.verticalGradient(
                        colors = listOf(BubbleWavePalette.SoftLilac, BubbleWavePalette.Periwinkle)
                    ),
                    widthPx = w,
                    heightPx = h
                )

                // Layer 2: Electric blue surge
                drawLiquidWaveLayer(
                    baseFractionY = (baseY - 0.08f).coerceAtLeast(-0.32f),
                    amplitudePx = 26.dp.toPx(),
                    phaseRad = phase + 2.1f,
                    frequency = 2.3f,
                    fillBrush = Brush.verticalGradient(
                        colors = listOf(BubbleWavePalette.SkyCyan, BubbleWavePalette.ElectricBlue)
                    ),
                    widthPx = w,
                    heightPx = h
                )

                // Layer 3: Thin sky-cyan translucent highlight crest
                drawLiquidWaveLayer(
                    baseFractionY = (baseY - 0.02f).coerceAtLeast(-0.28f),
                    amplitudePx = 22.dp.toPx(),
                    phaseRad = phase + 3.4f,
                    frequency = 1.9f,
                    fillBrush = Brush.verticalGradient(
                        colors = listOf(
                            BubbleWavePalette.SkyCyan.copy(alpha = 0.85f),
                            BubbleWavePalette.ElectricBlue
                        )
                    ),
                    widthPx = w,
                    heightPx = h
                )

                // Layer 4: Deep midnight-navy main curtain
                drawLiquidWaveLayer(
                    baseFractionY = baseY,
                    amplitudePx = 20.dp.toPx(),
                    phaseRad = phase,
                    frequency = 2.1f,
                    fillBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF141414), BubbleWavePalette.DeepNavy)
                    ),
                    widthPx = w,
                    heightPx = h
                )

                // Rising glossy micro-bubbles trailing the wave crests
                val bubbleCount = 9
                for (i in 0 until bubbleCount) {
                    val bx = w * (0.08f + (i * 0.105f))
                    val offsetY = ((i * 37) % 100) * 1.1f
                    val by = (baseY * h) + (offsetY - 40f).dp.toPx() * (1f - riseFraction * 0.35f)
                    if (by in -40f..(h + 40f)) {
                        val r = (4f + (i % 4) * 3.2f).dp.toPx()
                        drawCircle(
                            color = Color.White.copy(alpha = 0.30f * (1f - p * 0.6f)),
                            radius = r,
                            center = Offset(bx, by),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                        drawCircle(
                            color = BubbleWavePalette.SkyCyan.copy(alpha = 0.18f * (1f - p * 0.6f)),
                            radius = r * 0.85f,
                            center = Offset(bx, by)
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BubbleWavePalette.DeepNavy)
            )
        }

        // Centerpiece cross-morph: emerald checkmark -> Bubble Chat circular BrandMark orb
        if (!reduceMotion) {
            val checkAlpha = when {
                p < 0.36f -> 1f
                p < 0.50f -> 1f - ((p - 0.36f) / 0.14f)
                else -> 0f
            }.coerceIn(0f, 1f)

            val checkScale = (0.94f + p * 0.18f).coerceAtMost(1.12f)

            if (checkAlpha > 0.01f) {
                BubbleCheckmarkBadgeCanvas(
                    animateDraw = false,
                    drawProgressOverride = 1f,
                    modifier = Modifier
                        .size(96.dp)
                        .graphicsLayer {
                            alpha = checkAlpha
                            scaleX = checkScale
                            scaleY = checkScale
                        }
                )
            }

            if (showBrandOrb) {
                val orbProgress = when {
                    p < 0.40f -> 0f
                    p < 0.62f -> (p - 0.40f) / 0.22f
                    else -> 1f
                }.coerceIn(0f, 1f)
                val orbScale = 0.72f + (0.28f * FastOutSlowInEasing.transform(orbProgress)) +
                    if (p > 0.74f) (p - 0.74f) * 0.24f else 0f

                if (orbProgress > 0.01f) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.graphicsLayer {
                            alpha = orbProgress
                            scaleX = orbScale
                            scaleY = orbScale
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(134.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                BubbleWavePalette.SkyCyan.copy(alpha = 0.28f),
                                                BubbleWavePalette.ElectricBlue.copy(alpha = 0.14f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            BrandMark(
                                size = 92.dp,
                                drawProgressOverride = 1f,
                                contentDescription = "Bubble Chat"
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Bubble Chat",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawLiquidWaveLayer(
    baseFractionY: Float,
    amplitudePx: Float,
    phaseRad: Float,
    frequency: Float,
    fillBrush: Brush,
    widthPx: Float,
    heightPx: Float
) {
    val steps = 28
    val path = Path().apply {
        moveTo(0f, heightPx + 120f)
        for (i in 0..steps) {
            val xf = i.toFloat() / steps.toFloat()
            val y = computeBubbleWaveY(
                baseFractionY = baseFractionY,
                heightPx = heightPx,
                xFraction = xf,
                phaseRad = phaseRad,
                amplitudePx = amplitudePx,
                frequency = frequency
            )
            lineTo(xf * widthPx, y)
        }
        lineTo(widthPx, heightPx + 120f)
        close()
    }
    drawPath(path = path, brush = fillBrush)
}

package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassTokens

/**
 * Custom editorial animated illustration of floating message bubbles that gently drift.
 * Zero background box or card container — sits directly on the open canvas.
 *
 * When [flyToConversation] becomes true (signature moment: first message sent from empty state),
 * the floating bubbles gracefully arc up and fly off toward the conversation stream.
 */
@Composable
fun EmptyStateBubblesIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    flyToConversation: Boolean = false,
    onFlyFinished: () -> Unit = {}
) {
    val tokens = LocalGlassTokens.current
    val reduceMotion = useReduceMotion()
    val infinite = rememberInfiniteTransition(label = "empty_bubbles_drift")

    val driftA by if (reduceMotion) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bubble_drift_a"
        )
    }

    val driftB by if (reduceMotion) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        infinite.animateFloat(
            initialValue = 1f,
            targetValue = -1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bubble_drift_b"
        )
    }

    val flyProgress = remember { Animatable(0f) }
    LaunchedEffect(flyToConversation, reduceMotion) {
        if (flyToConversation) {
            if (reduceMotion) {
                flyProgress.snapTo(1f)
            } else {
                flyProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f)
                )
            }
            onFlyFinished()
        } else {
            flyProgress.snapTo(0f)
        }
    }

    val accent = tokens.accentBlue
    val surfaceColor = when {
        tokens.isOled -> Color(0xFF000000)
        tokens.isDark -> Color(0xFF171717)
        else -> Color(0xFFEEEEEE)
    }
    val surfaceStroke = if (tokens.isDark) Color(0x38FFFFFF) else Color(0x22000000)
    val lineColor = if (tokens.isDark) Color(0x66FFFFFF) else Color(0x40000000)
    val accentLine = Color.White.copy(alpha = 0.80f)
    val dotMuted = tokens.textSecondary.copy(alpha = 0.35f)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val f = flyProgress.value
        val fadeOut = (1f - f * 1.15f).coerceIn(0f, 1f)

        // Subtle ambient warm dots floating behind the bubbles
        val dots = listOf(
            Triple(0.18f, 0.24f, 3.dp.toPx()),
            Triple(0.84f, 0.22f, 2.5.dp.toPx()),
            Triple(0.78f, 0.78f, 3.dp.toPx()),
            Triple(0.16f, 0.74f, 2.dp.toPx())
        )
        dots.forEachIndexed { idx, (fx, fy, r) ->
            val dy = if (idx % 2 == 0) driftA * 5.dp.toPx() else driftB * 4.dp.toPx()
            drawCircle(
                color = (if (idx == 0) accent.copy(alpha = 0.45f) else dotMuted).copy(alpha = 0.4f * fadeOut),
                radius = r,
                center = Offset(w * fx, h * fy + dy - f * 48.dp.toPx())
            )
        }

        // Back received bubble (upper left, neutral warm surface)
        val b1W = w * 0.56f
        val b1H = h * 0.25f
        val b1X = w * 0.08f - f * w * 0.22f
        val b1Y = h * 0.20f + driftB * 6.dp.toPx() - f * h * 0.35f
        val b1Alpha = fadeOut
        val b1Path = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = b1X,
                    top = b1Y,
                    right = b1X + b1W,
                    bottom = b1Y + b1H,
                    topLeftCornerRadius = CornerRadius(18.dp.toPx()),
                    topRightCornerRadius = CornerRadius(18.dp.toPx()),
                    bottomRightCornerRadius = CornerRadius(18.dp.toPx()),
                    bottomLeftCornerRadius = CornerRadius(5.dp.toPx())
                )
            )
        }
        drawPath(b1Path, color = surfaceColor.copy(alpha = b1Alpha))
        drawPath(
            b1Path,
            color = surfaceStroke.copy(alpha = surfaceStroke.alpha * b1Alpha),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
        )
        // Minimal text lines inside received bubble
        drawRoundRect(
            color = lineColor.copy(alpha = lineColor.alpha * b1Alpha),
            topLeft = Offset(b1X + 14.dp.toPx(), b1Y + b1H * 0.32f),
            size = Size(b1W * 0.58f, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
        drawRoundRect(
            color = lineColor.copy(alpha = lineColor.alpha * 0.6f * b1Alpha),
            topLeft = Offset(b1X + 14.dp.toPx(), b1Y + b1H * 0.58f),
            size = Size(b1W * 0.38f, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx())
        )

        // Hero coral sent bubble (center-right, slightly larger, crisp tail on bottom-right)
        val b2W = w * 0.58f
        val b2H = h * 0.27f
        val b2X = w * 0.34f + f * w * 0.20f
        val b2Y = h * 0.42f + driftA * 7.dp.toPx() - f * h * 0.50f
        val b2Alpha = fadeOut
        val b2Path = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = b2X,
                    top = b2Y,
                    right = b2X + b2W,
                    bottom = b2Y + b2H,
                    topLeftCornerRadius = CornerRadius(19.dp.toPx()),
                    topRightCornerRadius = CornerRadius(19.dp.toPx()),
                    bottomLeftCornerRadius = CornerRadius(19.dp.toPx()),
                    bottomRightCornerRadius = CornerRadius(5.dp.toPx())
                )
            )
        }
        drawPath(b2Path, color = accent.copy(alpha = b2Alpha))
        drawRoundRect(
            color = accentLine.copy(alpha = accentLine.alpha * b2Alpha),
            topLeft = Offset(b2X + 15.dp.toPx(), b2Y + b2H * 0.33f),
            size = Size(b2W * 0.62f, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
        drawRoundRect(
            color = accentLine.copy(alpha = accentLine.alpha * 0.62f * b2Alpha),
            topLeft = Offset(b2X + 15.dp.toPx(), b2Y + b2H * 0.58f),
            size = Size(b2W * 0.36f, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx())
        )

        // Small floating typing pill (lower left)
        val b3W = w * 0.28f
        val b3H = h * 0.14f
        val b3X = w * 0.20f - f * w * 0.08f
        val b3Y = h * 0.67f + driftB * 4.5.dp.toPx() - f * h * 0.28f
        drawRoundRect(
            color = surfaceColor.copy(alpha = fadeOut),
            topLeft = Offset(b3X, b3Y),
            size = Size(b3W, b3H),
            cornerRadius = CornerRadius(b3H / 2f)
        )
        val dotCy = b3Y + b3H / 2f
        val dotSpacing = b3W * 0.24f
        val dotBaseX = b3X + b3W / 2f - dotSpacing
        for (i in 0..2) {
            val phaseOffset = (driftA * if (i == 1) -1f else 1f) * 1.5.dp.toPx()
            drawCircle(
                color = tokens.textSecondary.copy(alpha = (0.45f + i * 0.18f) * fadeOut),
                radius = 2.6.dp.toPx(),
                center = Offset(dotBaseX + i * dotSpacing, dotCy + phaseOffset)
            )
        }
    }
}

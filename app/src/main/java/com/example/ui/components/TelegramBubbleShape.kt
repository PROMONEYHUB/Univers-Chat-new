package com.example.ui.components

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Telegram-authentic message bubble shape with smooth organic corner radii
 * and a curved bottom tail on the last bubble in a cluster.
 *
 * The tail extends [tailWidth] beyond the main body on the trailing side (outgoing)
 * or leading side (incoming), so callers should apply matching start/end inner padding
 * via [telegramBubbleContentInset].
 */
class TelegramBubbleShape(
    private val isOwnMessage: Boolean,
    private val isFirstInCluster: Boolean,
    private val isLastInCluster: Boolean,
    private val outerCorner: Dp = 19.dp,
    private val innerCorner: Dp = 7.dp,
    private val tailWidth: Dp = 6.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val tailPx = if (isLastInCluster) with(density) { tailWidth.toPx() }.coerceAtMost(w * 0.2f) else 0f
        val outerPx = with(density) { outerCorner.toPx() }.coerceAtMost(minOf(w - tailPx, h) * 0.5f)
        val innerPx = with(density) { innerCorner.toPx() }.coerceAtMost(minOf(w - tailPx, h) * 0.5f)

        val topLeft = when {
            isOwnMessage -> outerPx
            isFirstInCluster -> outerPx
            else -> innerPx
        }
        val topRight = when {
            !isOwnMessage -> outerPx
            isFirstInCluster -> outerPx
            else -> innerPx
        }
        val bottomLeft = when {
            isOwnMessage -> outerPx
            isLastInCluster -> 0f
            else -> innerPx
        }
        val bottomRight = when {
            !isOwnMessage -> outerPx
            isLastInCluster -> 0f
            else -> innerPx
        }

        val path = Path()
        if (!isLastInCluster || tailPx <= 0.5f) {
            path.addRoundRect(
                RoundRect(
                    rect = Rect(0f, 0f, w, h),
                    topLeft = CornerRadius(topLeft, topLeft),
                    topRight = CornerRadius(topRight, topRight),
                    bottomRight = CornerRadius(bottomRight, bottomRight),
                    bottomLeft = CornerRadius(bottomLeft, bottomLeft)
                )
            )
            return Outline.Generic(path)
        }

        if (isOwnMessage) {
            val bodyRight = (w - tailPx).coerceAtLeast(outerPx)
            val tailH = (tailPx * 2.2f).coerceAtMost(h * 0.55f)
            path.moveTo(topLeft, 0f)
            path.lineTo(bodyRight - topRight, 0f)
            path.quadraticTo(bodyRight, 0f, bodyRight, topRight)
            path.lineTo(bodyRight, (h - tailH).coerceAtLeast(topRight))
            // Smooth Telegram-style outward bottom-right curved tail
            path.cubicTo(
                bodyRight, h - tailH * 0.35f,
                bodyRight + tailPx * 0.35f, h - tailH * 0.14f,
                w, h
            )
            path.cubicTo(
                bodyRight + tailPx * 0.12f, h + 0.5f,
                bodyRight - tailPx * 0.65f, h,
                (bodyRight - tailPx * 1.4f).coerceAtLeast(bottomLeft), h
            )
            path.lineTo(bottomLeft, h)
            path.quadraticTo(0f, h, 0f, h - bottomLeft)
            path.lineTo(0f, topLeft)
            path.quadraticTo(0f, 0f, topLeft, 0f)
            path.close()
        } else {
            val bodyLeft = tailPx.coerceAtMost(w - outerPx)
            val tailH = (tailPx * 2.2f).coerceAtMost(h * 0.55f)
            path.moveTo(bodyLeft + topLeft, 0f)
            path.lineTo(w - topRight, 0f)
            path.quadraticTo(w, 0f, w, topRight)
            path.lineTo(w, h - bottomRight)
            path.quadraticTo(w, h, w - bottomRight, h)
            path.lineTo((bodyLeft + tailPx * 1.4f).coerceAtMost(w - bottomRight), h)
            // Smooth Telegram-style outward bottom-left curved tail
            path.cubicTo(
                bodyLeft + tailPx * 0.65f, h,
                bodyLeft - tailPx * 0.12f, h + 0.5f,
                0f, h
            )
            path.cubicTo(
                bodyLeft - tailPx * 0.35f, h - tailH * 0.14f,
                bodyLeft, h - tailH * 0.35f,
                bodyLeft, (h - tailH).coerceAtLeast(topLeft)
            )
            path.lineTo(bodyLeft, topLeft)
            path.quadraticTo(bodyLeft, 0f, bodyLeft + topLeft, 0f)
            path.close()
        }

        return Outline.Generic(path)
    }
}

@Composable
fun rememberTelegramBubbleShape(
    isOwnMessage: Boolean,
    isFirstInCluster: Boolean,
    isLastInCluster: Boolean,
    outerCorner: Dp = 19.dp,
    innerCorner: Dp = 7.dp,
    tailWidth: Dp = 6.dp
): Shape = remember(isOwnMessage, isFirstInCluster, isLastInCluster, outerCorner, innerCorner, tailWidth) {
    TelegramBubbleShape(
        isOwnMessage = isOwnMessage,
        isFirstInCluster = isFirstInCluster,
        isLastInCluster = isLastInCluster,
        outerCorner = outerCorner,
        innerCorner = innerCorner,
        tailWidth = tailWidth
    )
}

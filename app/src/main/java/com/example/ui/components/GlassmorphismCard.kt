package com.example.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassTokens

/**
 * Liquid glass surface defaults shared across cards and legacy GlassmorphismCard callers.
 */
object GlassmorphismDefaults {
    val DefaultShape: Shape = RoundedCornerShape(26.dp)
    val DefaultBlurRadius: Dp = 18.dp
    val DefaultBorderWidth: Dp = 1.dp
    val HighlightedBorderWidth: Dp = 1.25.dp

    @Composable
    fun rememberBorderBrush(
        highlighted: Boolean = false,
        accentColor: Color = MaterialTheme.colorScheme.primary
    ): Brush {
        val tokens = LocalGlassTokens.current
        return remember(highlighted, accentColor, tokens) {
            if (highlighted) {
                Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.85f),
                        Color.White.copy(alpha = 0.45f),
                        accentColor.copy(alpha = 0.16f)
                    ),
                    start = Offset.Zero,
                    end = Offset(600f, 600f)
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        tokens.borderBrightTopLeft,
                        tokens.borderMid,
                        tokens.borderFadeBottomRight
                    ),
                    start = Offset.Zero,
                    end = Offset(600f, 600f)
                )
            }
        }
    }

    @Composable
    fun rememberBackdropBrush(
        highlighted: Boolean = false,
        containerColor: Color? = null,
        tintAlpha: Float? = null
    ): Brush {
        val tokens = LocalGlassTokens.current
        return remember(highlighted, containerColor, tintAlpha, tokens) {
            val base = containerColor ?: Color.White
            val topAlpha = tintAlpha ?: if (tokens.isDark) {
                if (highlighted) 0.14f else 0.11f
            } else {
                if (highlighted) 0.56f else 0.44f
            }
            Brush.verticalGradient(
                colors = listOf(
                    base.copy(alpha = topAlpha.coerceIn(0.05f, 0.85f)),
                    base.copy(alpha = (topAlpha * 0.72f).coerceIn(0.04f, 0.75f))
                )
            )
        }
    }
}

/**
 * Delegates to the new pure Liquid Glass GlassSurface while keeping full API compatibility.
 */
@Composable
fun GlassmorphismCard(
    modifier: Modifier = Modifier,
    shape: Shape = GlassmorphismDefaults.DefaultShape,
    blurRadius: Dp = GlassmorphismDefaults.DefaultBlurRadius,
    borderWidth: Dp? = null,
    @Suppress("UNUSED_PARAMETER") borderBrush: Brush? = null,
    borderColor: Color? = null,
    containerColor: Color? = null,
    highlighted: Boolean = false,
    tintAlpha: Float? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        shape = shape,
        blurRadius = blurRadius.coerceIn(12.dp, 24.dp),
        tintAlpha = tintAlpha,
        tintColor = containerColor,
        highlighted = highlighted,
        highlightColor = borderColor,
        borderWidth = borderWidth ?: if (highlighted) {
            GlassmorphismDefaults.HighlightedBorderWidth
        } else {
            GlassmorphismDefaults.DefaultBorderWidth
        },
        contentPadding = contentPadding,
        onClick = onClick,
        onLongClick = onLongClick,
        enabled = enabled,
        content = content
    )
}

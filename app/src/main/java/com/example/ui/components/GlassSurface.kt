package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalHazeState
import dev.chrisbanes.haze.HazeState

/**
 * Lightweight screen host providing theme tokens with zero runtime blur or multi-blob overdraw.
 */
@Composable
fun LiquidGlassScreenHost(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    CompositionLocalProvider(LocalHazeState provides null) {
        Box(modifier = modifier.fillMaxSize()) {
            LiquidGlassMeshBackground(
                modifier = Modifier.fillMaxSize(),
                blurSourceState = null
            )
            content()
        }
    }
}

/**
 * Clean flat canvas background with zero per-frame radial gradient overdraw.
 */
@Composable
fun LiquidGlassMeshBackground(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") blurSourceState: HazeState? = LocalHazeState.current
) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBase)
    )
}

/**
 * High-speed single-pass tonal surface with crisp hairline border.
 * Eliminates stacked multi-gradient fills, offscreen outline allocations, and noise shaders.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    @Suppress("UNUSED_PARAMETER") blurRadius: Dp = 16.dp,
    tintAlpha: Float? = null,
    tintColor: Color? = null,
    highlighted: Boolean = false,
    highlightColor: Color? = null,
    borderWidth: Dp = 0.75.dp,
    @Suppress("UNUSED_PARAMETER") shadowElevation: Dp = 0.dp,
    @Suppress("UNUSED_PARAMETER") enableBlur: Boolean = false,
    @Suppress("UNUSED_PARAMETER") enableGrain: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    contentAlignment: Alignment = Alignment.TopStart,
    pressScale: Float? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalGlassTokens.current
    val reduceMotion = LocalReduceMotion.current

    val isInteractive = onClick != null || onLongClick != null
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val effectivePressed = isInteractive && isPressed && enabled
    val effectiveHighlighted = highlighted || effectivePressed

    val targetScale = if (pressScale != null && effectivePressed && !reduceMotion) pressScale else 1f
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = Motion.SnappyFloat,
        label = "glass_press_scale"
    )

    val containerColor = remember(
        tintColor,
        tintAlpha,
        effectiveHighlighted,
        tokens.isDark,
        tokens.fallbackGlassTop
    ) {
        when {
            tintColor != null -> {
                val alpha = (tintAlpha ?: if (tokens.isDark) 0.24f else 0.85f).coerceIn(0.06f, 1f)
                tintColor.copy(alpha = alpha).compositeOver(tokens.fallbackGlassTop)
            }
            effectivePressed -> {
                if (tokens.isDark) Color(0xFF1D2330) else Color(0xFFF1F5F9)
            }
            effectiveHighlighted -> {
                if (tokens.isDark) Color(0xFF19202D) else Color(0xFFFFFFFF)
            }
            tintAlpha != null && tintAlpha > 0.3f && !tokens.isDark -> Color.White
            else -> tokens.fallbackGlassTop
        }
    }

    val borderColor = remember(
        highlightColor,
        effectiveHighlighted,
        tokens.isDark,
        tokens.borderMid,
        tokens.accentCyan
    ) {
        when {
            highlightColor != null && effectiveHighlighted -> highlightColor.copy(alpha = 0.72f)
            effectiveHighlighted -> tokens.accentCyan.copy(alpha = 0.55f)
            else -> tokens.borderMid
        }
    }

    val interactiveModifier = if (isInteractive) {
        Modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .combinedClickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = { onClick?.invoke() },
                onLongClick = onLongClick
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(
                if (pressScale != null) {
                    Modifier.graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                    }
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(containerColor)
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(width = borderWidth, color = borderColor, shape = shape)
                } else {
                    Modifier
                }
            )
            .then(interactiveModifier)
            .padding(contentPadding),
        contentAlignment = contentAlignment,
        content = content
    )
}

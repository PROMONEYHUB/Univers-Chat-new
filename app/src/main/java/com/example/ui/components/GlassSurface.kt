package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassBlurSupported
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalHazeState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates a tiny deterministic 64x64 monochrome grain bitmap once and caches it
 * for hardware-tiled subtle noise texture across liquid glass surfaces.
 */
private object GlassNoiseGrainCache {
    val brush: ShaderBrush by lazy {
        val size = 64
        val pixels = IntArray(size * size)
        var seed = 0x51A7BEEF
        for (i in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val luma = ((seed ushr 24) and 0xFF)
            // Subtle sparse grain around mid-alpha
            val alpha = if ((i % 2 == 0) || (luma > 140)) (luma / 14).coerceIn(4, 18) else 0
            pixels[i] = (alpha shl 24) or (luma shl 16) or (luma shl 8) or luma
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val imageBitmap: ImageBitmap = bitmap.asImageBitmap()
        ShaderBrush(
            ImageShader(
                image = imageBitmap,
                tileModeX = TileMode.Repeated,
                tileModeY = TileMode.Repeated
            )
        )
    }
}

/**
 * Provides a shared HazeState + live animated LiquidGlassMeshBackground underneath screen content
 * so all GlassSurface cards and floating bars share a single low-cost blur source at 60 fps.
 */
@Composable
fun LiquidGlassScreenHost(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val hazeState = rememberHazeState()
    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(modifier = modifier.fillMaxSize()) {
            LiquidGlassMeshBackground(
                modifier = Modifier.fillMaxSize(),
                blurSourceState = hazeState
            )
            content()
        }
    }
}

/**
 * Pure black backdrop with subtle slow-moving monochrome charcoal depth
 * behind frosted liquid glass surfaces (zero violet/neon colors).
 * Respects accessibility "Remove animations" setting by freezing drift.
 */
@Composable
fun LiquidGlassMeshBackground(
    modifier: Modifier = Modifier,
    blurSourceState: HazeState? = LocalHazeState.current
) {
    val tokens = LocalGlassTokens.current
    val blurSupported = LocalGlassBlurSupported.current
    val reduceMotion = LocalReduceMotion.current

    val phase = if (reduceMotion) {
        0.18f
    } else {
        val infinite = rememberInfiniteTransition(label = "liquid_mesh_drift")
        val animatedPhase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI.toFloat()),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 26000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "mesh_phase_radians"
        )
        animatedPhase
    }

    val blobAlphaMultiplier = if (tokens.isDark) 0.55f else 0.70f
    val sourceModifier = if (blurSupported && blurSourceState != null) {
        Modifier.hazeSource(state = blurSourceState)
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(sourceModifier)
            .background(tokens.canvasBase)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val maxDim = maxOf(w, h)

        // Subtle sheen 1 (top-left drift)
        val blueRadius = maxDim * 0.62f
        val blueX = w * (0.20f + 0.14f * cos(phase))
        val blueY = h * (0.18f + 0.10f * sin(phase * 0.85f))
        withTransform({ translate(left = blueX, top = blueY) }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.blobBlue.copy(alpha = 0.42f * blobAlphaMultiplier),
                        tokens.blobBlue.copy(alpha = 0.14f * blobAlphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset.Zero,
                    radius = blueRadius
                ),
                radius = blueRadius,
                center = Offset.Zero
            )
        }

        // Subtle sheen 2 (right-upper drift)
        val cyanRadius = maxDim * 0.54f
        val cyanX = w * (0.84f + 0.12f * sin(phase + 1.2f))
        val cyanY = h * (0.30f + 0.13f * cos(phase * 0.9f + 0.6f))
        withTransform({ translate(left = cyanX, top = cyanY) }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.blobCyan.copy(alpha = 0.34f * blobAlphaMultiplier),
                        tokens.blobCyan.copy(alpha = 0.12f * blobAlphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset.Zero,
                    radius = cyanRadius
                ),
                radius = cyanRadius,
                center = Offset.Zero
            )
        }

        // Subtle sheen 3 (bottom-center-left drift)
        val violetRadius = maxDim * 0.64f
        val violetX = w * (0.38f + 0.16f * sin(phase * 0.75f + 2.4f))
        val violetY = h * (0.76f + 0.10f * cos(phase + 1.9f))
        withTransform({ translate(left = violetX, top = violetY) }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.blobViolet.copy(alpha = 0.36f * blobAlphaMultiplier),
                        tokens.blobViolet.copy(alpha = 0.12f * blobAlphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset.Zero,
                    radius = violetRadius
                ),
                radius = violetRadius,
                center = Offset.Zero
            )
        }

        // Subtle sheen 4 (bottom-right drift)
        val pinkRadius = maxDim * 0.46f
        val pinkX = w * (0.80f + 0.11f * cos(phase * 1.1f + 3.6f))
        val pinkY = h * (0.82f + 0.11f * sin(phase * 0.8f + 2.8f))
        withTransform({ translate(left = pinkX, top = pinkY) }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.blobPink.copy(alpha = 0.28f * blobAlphaMultiplier),
                        tokens.blobPink.copy(alpha = 0.08f * blobAlphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset.Zero,
                    radius = pinkRadius
                ),
                radius = pinkRadius,
                center = Offset.Zero
            )
        }
    }
}

/**
 * Pure Liquid Glass surface (Apple iOS 26 aesthetic):
 * - Real backdrop blur via Haze (12-24 dp) on Android 12+ capable devices
 * - Automatic frosted multi-stop gradient fallback on Android < 12 or low-end devices
 * - 8-14% white tint (dark) / crisp frosted ice tint (light)
 * - Subtle cached noise grain texture
 * - 1 dp directional specular border (bright top-left fading to near-transparent bottom-right)
 * - Soft top-edge inner specular highlight
 * - Soft elevation shadow + optional spring press scale that brightens edge highlight
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    blurRadius: Dp = 18.dp,
    tintAlpha: Float? = null,
    tintColor: Color? = null,
    highlighted: Boolean = false,
    highlightColor: Color? = null,
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 12.dp,
    enableBlur: Boolean = true,
    enableGrain: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    contentAlignment: Alignment = Alignment.TopStart,
    pressScale: Float? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalGlassTokens.current
    val hazeState = LocalHazeState.current
    val blurSupported = LocalGlassBlurSupported.current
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

    val resolvedBlur = blurRadius.coerceIn(12.dp, 24.dp)
    val useRealBlur = enableBlur && blurSupported && hazeState != null

    val baseWhiteTint = when {
        tintAlpha != null -> tintAlpha.coerceIn(0.05f, 0.75f)
        tokens.isDark -> if (effectiveHighlighted) 0.14f else 0.10f
        else -> if (effectiveHighlighted) 0.56f else 0.44f
    }

    val topTintColor by animateColorAsState(
        targetValue = when {
            tintColor != null -> tintColor.copy(alpha = (baseWhiteTint + 0.04f).coerceAtMost(0.75f))
            else -> Color.White.copy(alpha = (baseWhiteTint + if (tokens.isDark) 0.03f else 0.08f).coerceAtMost(0.75f))
        },
        animationSpec = Motion.fastTween(),
        label = "glass_top_tint"
    )
    val bottomTintColor by animateColorAsState(
        targetValue = when {
            tintColor != null -> tintColor.copy(alpha = (baseWhiteTint * 0.72f).coerceAtLeast(0.05f))
            else -> Color.White.copy(alpha = (baseWhiteTint * 0.75f).coerceAtLeast(0.06f))
        },
        animationSpec = Motion.fastTween(),
        label = "glass_bottom_tint"
    )

    val rimStartColor by animateColorAsState(
        targetValue = when {
            highlightColor != null && effectiveHighlighted -> highlightColor.copy(alpha = 0.88f)
            effectiveHighlighted -> Color.White.copy(alpha = if (tokens.isDark) 0.76f else 0.98f)
            else -> tokens.borderBrightTopLeft
        },
        animationSpec = Motion.fastTween(),
        label = "glass_rim_start"
    )
    val rimMidColor by animateColorAsState(
        targetValue = when {
            highlightColor != null && effectiveHighlighted -> highlightColor.copy(alpha = 0.36f)
            effectiveHighlighted -> Color.White.copy(alpha = if (tokens.isDark) 0.34f else 0.62f)
            else -> tokens.borderMid
        },
        animationSpec = Motion.fastTween(),
        label = "glass_rim_mid"
    )
    val rimEndColor = tokens.borderFadeBottomRight

    val blurModifier = if (useRealBlur && hazeState != null) {
        val style = HazeStyle(
            backgroundColor = Color.Transparent,
            tint = HazeTint(color = topTintColor.copy(alpha = (baseWhiteTint * 0.6f).coerceIn(0.04f, 0.35f))),
            blurRadius = resolvedBlur,
            noiseFactor = if (enableGrain) 0.06f else 0f,
            fallbackTint = HazeTint(color = tokens.fallbackGlassTop)
        )
        Modifier.hazeEffect(state = hazeState, style = style)
    } else {
        Modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    tokens.fallbackGlassTop,
                    tokens.fallbackGlassBottom
                )
            )
        )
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

    val surfaceFillBrush = remember(topTintColor, bottomTintColor) {
        Brush.verticalGradient(listOf(topTintColor, bottomTintColor))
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
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = tokens.shadowColor,
                spotColor = tokens.shadowColor
            )
            .clip(shape)
            .then(blurModifier)
            .background(surfaceFillBrush)
            .drawWithCache {
                val borderBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to rimStartColor,
                        0.45f to rimMidColor,
                        1.0f to rimEndColor
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                val topInnerGlow = Brush.verticalGradient(
                    colors = listOf(
                        tokens.innerTopHighlight.copy(
                            alpha = if (effectiveHighlighted) {
                                (tokens.innerTopHighlight.alpha * 1.35f).coerceAtMost(0.85f)
                            } else {
                                tokens.innerTopHighlight.alpha
                            }
                        ),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = (size.height * 0.28f).coerceIn(12.dp.toPx(), 48.dp.toPx())
                )
                val borderStrokePx = borderWidth.toPx()
                val grainBrush = if (enableGrain) GlassNoiseGrainCache.brush else null
                val outline = shape.createOutline(size, layoutDirection, this)
                onDrawWithContent {
                    if (grainBrush != null) {
                        drawRect(brush = grainBrush, alpha = if (tokens.isDark) 0.35f else 0.16f)
                    }
                    // Soft top inner highlight
                    drawRect(brush = topInnerGlow)
                    drawContent()
                    // Crisp 1dp top-left directional specular border matching exact shape
                    drawOutline(
                        outline = outline,
                        brush = borderBrush,
                        style = Stroke(width = borderStrokePx)
                    )
                }
            }
            .then(interactiveModifier)
            .padding(contentPadding),
        contentAlignment = contentAlignment,
        content = content
    )
}

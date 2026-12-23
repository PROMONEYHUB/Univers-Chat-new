package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Editorial flat surface & single-accent tokens (zero glow, zero gradient border, zero haze).
 */
@Immutable
data class GlassTokens(
    val isDark: Boolean,
    val canvasBase: Color,
    val blobBlue: Color,
    val blobViolet: Color,
    val blobCyan: Color,
    val blobPink: Color,
    val whiteTintMin: Float,
    val whiteTintMax: Float,
    val fallbackGlassTop: Color,
    val fallbackGlassBottom: Color,
    val borderBrightTopLeft: Color,
    val borderMid: Color,
    val borderFadeBottomRight: Color,
    val innerTopHighlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentBlue: Color,
    val accentCyan: Color,
    val accentViolet: Color,
    val onAccent: Color = Color.White,
    val successGreen: Color,
    val errorRed: Color,
    val defaultCornerRadius: Dp,
    val cardCornerRadius: Dp,
    val pillCornerRadius: Dp,
    val defaultBlurRadius: Dp,
    val shadowColor: Color,
    val outgoingBubbleTop: Color = AccentCoral,
    val outgoingBubbleBottom: Color = AccentCoral
)

fun buildDarkTokens(accentTheme: UniversAccentTheme = UniversAccentTheme.CORAL): GlassTokens {
    val accent = accentTheme.primary(isDark = true)
    val onAccent = accentTheme.onPrimary(isDark = true)
    return GlassTokens(
        isDark = true,
        canvasBase = WarmCharcoalBg,
        blobBlue = WarmCharcoalElevated,
        blobViolet = WarmCharcoalSurface,
        blobCyan = WarmCharcoalElevated,
        blobPink = WarmCharcoalBg,
        whiteTintMin = 0.03f,
        whiteTintMax = 0.06f,
        fallbackGlassTop = WarmCharcoalSurface,
        fallbackGlassBottom = WarmCharcoalSurface,
        borderBrightTopLeft = WarmCharcoalHairline,
        borderMid = WarmCharcoalHairline,
        borderFadeBottomRight = Color(0x0CF4F1EC),
        innerTopHighlight = Color.Transparent,
        textPrimary = WarmCharcoalText,
        textSecondary = WarmCharcoalMuted,
        accentBlue = accent,
        accentCyan = accent,
        accentViolet = WarmCharcoalMuted,
        onAccent = onAccent,
        successGreen = SemanticSuccess,
        errorRed = SemanticError,
        defaultCornerRadius = 16.dp,
        cardCornerRadius = 16.dp,
        pillCornerRadius = 999.dp,
        defaultBlurRadius = 0.dp,
        shadowColor = Color.Black.copy(alpha = 0.35f),
        outgoingBubbleTop = accent,
        outgoingBubbleBottom = accent
    )
}

fun buildLightTokens(accentTheme: UniversAccentTheme = UniversAccentTheme.CORAL): GlassTokens {
    val accent = accentTheme.primary(isDark = false)
    val onAccent = accentTheme.onPrimary(isDark = false)
    return GlassTokens(
        isDark = false,
        canvasBase = WarmLightBg,
        blobBlue = WarmLightElevated,
        blobViolet = WarmLightSurface,
        blobCyan = WarmLightElevated,
        blobPink = WarmLightBg,
        whiteTintMin = 0.85f,
        whiteTintMax = 1f,
        fallbackGlassTop = WarmLightSurface,
        fallbackGlassBottom = WarmLightSurface,
        borderBrightTopLeft = WarmLightHairline,
        borderMid = WarmLightHairline,
        borderFadeBottomRight = Color(0x0D161616),
        innerTopHighlight = Color.Transparent,
        textPrimary = WarmLightText,
        textSecondary = WarmLightMuted,
        accentBlue = accent,
        accentCyan = accent,
        accentViolet = WarmLightMuted,
        onAccent = onAccent,
        successGreen = SemanticSuccess,
        errorRed = SemanticError,
        defaultCornerRadius = 16.dp,
        cardCornerRadius = 16.dp,
        pillCornerRadius = 999.dp,
        defaultBlurRadius = 0.dp,
        shadowColor = Color(0xFF161616).copy(alpha = 0.08f),
        outgoingBubbleTop = accent,
        outgoingBubbleBottom = accent
    )
}

val DarkGlassTokens = buildDarkTokens()
val LightGlassTokens = buildLightTokens()

val LocalGlassTokens = compositionLocalOf { DarkGlassTokens }
val LocalGlassBlurSupported = staticCompositionLocalOf { false }

@Composable
fun GlassTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: UniversAccentTheme = UniversAccentTheme.CORAL,
    content: @Composable () -> Unit
) {
    val tokens = if (darkTheme) buildDarkTokens(accentTheme) else buildLightTokens(accentTheme)

    CompositionLocalProvider(
        LocalGlassTokens provides tokens,
        LocalGlassBlurSupported provides false
    ) {
        content()
    }
}

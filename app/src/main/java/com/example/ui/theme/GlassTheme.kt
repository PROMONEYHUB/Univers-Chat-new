package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pure Black & White monochrome surface tokens with crisp 1.dp architectural hairlines
 * and tonal gradient outgoing message bubbles.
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
    val accentViolet: Color,
    val onAccent: Color = Color(0xFF000000),
    val errorRed: Color,
    val defaultCornerRadius: Dp,
    val cardCornerRadius: Dp,
    val pillCornerRadius: Dp,
    val defaultBlurRadius: Dp,
    val shadowColor: Color,
    val outgoingBubbleTop: Color = UniversOutgoingTopDark,
    val outgoingBubbleBottom: Color = UniversOutgoingBottomDark,
    val incomingBubble: Color = MonoIncomingDark,
    val accentGlow: Color = Color.White.copy(alpha = 0.16f),
    val borderArchitectural: Color = MonoDarkHairline,
    val surfaceElevated: Color = MonoDarkElevated,
    val isOled: Boolean = false,
    val onOutgoingBubble: Color = Color(0xFFFFFFFF)
)

fun buildDarkTokens(
    accentTheme: UniversAccentTheme = UniversAccentTheme.NOIR,
    oledBlack: Boolean = false
): GlassTokens {
    val accent = accentTheme.primary(isDark = true)
    val onAccent = accentTheme.onPrimary(isDark = true)
    val surfaceColor = if (oledBlack) OledBlack else MonoDarkSurface
    val elevatedColor = if (oledBlack) OledBlack else MonoDarkElevated
    val hairlineColor = if (oledBlack) OledHairline else MonoDarkHairline
    val mutedTextColor = if (oledBlack) OledMuted else MonoDarkMuted
    val outTop = if (oledBlack && accentTheme == UniversAccentTheme.NOIR) {
        Color(0xFF1F1F1F)
    } else {
        accentTheme.outgoingTop(isDark = true)
    }
    val outBottom = if (oledBlack && accentTheme == UniversAccentTheme.NOIR) {
        Color(0xFF171717)
    } else {
        accentTheme.outgoingBottom(isDark = true)
    }
    return GlassTokens(
        isDark = true,
        canvasBase = if (oledBlack) OledBlack else MonoBlack,
        blobBlue = if (oledBlack) OledBlack else MonoDarkElevated,
        blobViolet = if (oledBlack) OledBlack else MonoDarkSurface,
        blobCyan = if (oledBlack) OledBlack else Color(0xFF1E1E1E),
        blobPink = OledBlack,
        whiteTintMin = if (oledBlack) 0.0f else 0.03f,
        whiteTintMax = if (oledBlack) 0.02f else 0.06f,
        fallbackGlassTop = surfaceColor,
        fallbackGlassBottom = if (oledBlack) OledBlack else Color(0xFF111111),
        borderBrightTopLeft = Color.White.copy(alpha = if (oledBlack) 0.16f else 0.14f),
        borderMid = hairlineColor,
        borderFadeBottomRight = Color(0x12FFFFFF),
        innerTopHighlight = Color(0x14FFFFFF),
        textPrimary = if (oledBlack) OledWhite else MonoWhite,
        textSecondary = mutedTextColor,
        accentBlue = accent,
        accentViolet = mutedTextColor,
        onAccent = onAccent,
        errorRed = if (oledBlack) Color(0xFFD4D4D4) else Color(0xFFA1A1A1),
        defaultCornerRadius = 18.dp,
        cardCornerRadius = 20.dp,
        pillCornerRadius = 999.dp,
        defaultBlurRadius = 16.dp,
        shadowColor = if (oledBlack) Color.Transparent else Color.Black.copy(alpha = 0.40f),
        outgoingBubbleTop = outTop,
        outgoingBubbleBottom = outBottom,
        incomingBubble = if (oledBlack) OledBlack else accentTheme.incomingSurface(isDark = true),
        accentGlow = Color.White.copy(alpha = if (oledBlack) 0.04f else 0.08f),
        borderArchitectural = hairlineColor,
        surfaceElevated = elevatedColor,
        isOled = oledBlack,
        onOutgoingBubble = accentTheme.onOutgoingBubble(isDark = true)
    )
}

fun buildLightTokens(accentTheme: UniversAccentTheme = UniversAccentTheme.NOIR): GlassTokens {
    val accent = accentTheme.primary(isDark = false)
    val onAccent = accentTheme.onPrimary(isDark = false)
    return GlassTokens(
        isDark = false,
        canvasBase = MonoLightBg,
        blobBlue = MonoLightElevated,
        blobViolet = MonoLightSurface,
        blobCyan = Color(0xFFEFEFEF),
        blobPink = MonoLightBg,
        whiteTintMin = 0.92f,
        whiteTintMax = 1f,
        fallbackGlassTop = MonoLightSurface,
        fallbackGlassBottom = Color(0xFFFCFCFC),
        borderBrightTopLeft = Color.Black.copy(alpha = 0.08f),
        borderMid = MonoLightHairline,
        borderFadeBottomRight = Color(0x10000000),
        innerTopHighlight = Color.White,
        textPrimary = MonoLightText,
        textSecondary = MonoLightMuted,
        accentBlue = accent,
        accentViolet = MonoLightMuted,
        onAccent = onAccent,
        errorRed = Color(0xFF525252),
        defaultCornerRadius = 18.dp,
        cardCornerRadius = 20.dp,
        pillCornerRadius = 999.dp,
        defaultBlurRadius = 12.dp,
        shadowColor = Color.Black.copy(alpha = 0.08f),
        outgoingBubbleTop = accentTheme.outgoingTop(isDark = false),
        outgoingBubbleBottom = accentTheme.outgoingBottom(isDark = false),
        incomingBubble = accentTheme.incomingSurface(isDark = false),
        accentGlow = Color.Black.copy(alpha = 0.06f),
        borderArchitectural = MonoLightHairline,
        surfaceElevated = MonoLightElevated,
        isOled = false,
        onOutgoingBubble = accentTheme.onOutgoingBubble(isDark = false)
    )
}

val DarkGlassTokens = buildDarkTokens()
val OledGlassTokens = buildDarkTokens(oledBlack = true)
val LightGlassTokens = buildLightTokens()

val LocalGlassTokens = compositionLocalOf { DarkGlassTokens }

@Composable
fun GlassTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: UniversAccentTheme = UniversAccentTheme.NOIR,
    oledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = if (darkTheme) {
        buildDarkTokens(accentTheme, oledBlack = oledBlack)
    } else {
        buildLightTokens(accentTheme)
    }

    CompositionLocalProvider(
        LocalGlassTokens provides tokens
    ) {
        content()
    }
}

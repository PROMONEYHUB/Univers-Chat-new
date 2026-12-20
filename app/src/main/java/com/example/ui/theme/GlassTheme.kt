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
 * Refined flat tonal surface & accent tokens (zero runtime blur / haze).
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
    val successGreen: Color,
    val errorRed: Color,
    val defaultCornerRadius: Dp,
    val cardCornerRadius: Dp,
    val pillCornerRadius: Dp,
    val defaultBlurRadius: Dp,
    val shadowColor: Color,
    val outgoingBubbleTop: Color = UniversOutgoingTopDark,
    val outgoingBubbleBottom: Color = UniversOutgoingBottomDark
)

val DarkGlassTokens = GlassTokens(
    isDark = true,
    canvasBase = TelegramDarkBackground,
    blobBlue = TelegramDarkElevatedSurface,
    blobViolet = TelegramDarkCardSurface,
    blobCyan = TelegramDarkElevatedSurface,
    blobPink = TelegramDarkBackground,
    whiteTintMin = 0.04f,
    whiteTintMax = 0.08f,
    fallbackGlassTop = TelegramDarkCardSurface,
    fallbackGlassBottom = TelegramDarkCardSurface,
    borderBrightTopLeft = Color(0xFFB6D2F9).copy(alpha = 0.17f),
    borderMid = Color(0xFFA9C8F5).copy(alpha = 0.12f),
    borderFadeBottomRight = Color(0xFFA9C8F5).copy(alpha = 0.075f),
    innerTopHighlight = Color.White.copy(alpha = 0.08f),
    textPrimary = TelegramDarkLabel,
    textSecondary = TelegramDarkSecondaryLabel,
    accentBlue = UniversPrimary,
    accentCyan = Color(0xFF5CC6FF),
    accentViolet = Color(0xFF818CF8),
    successGreen = UniversSuccess,
    errorRed = UniversError,
    defaultCornerRadius = Dimens.CardRadius,
    cardCornerRadius = Dimens.CardRadius,
    pillCornerRadius = Dimens.PillRadius,
    defaultBlurRadius = 14.dp,
    shadowColor = Color(0xFF02060F).copy(alpha = 0.50f),
    outgoingBubbleTop = UniversOutgoingTopDark,
    outgoingBubbleBottom = UniversOutgoingBottomDark
)

val LightGlassTokens = GlassTokens(
    isDark = false,
    canvasBase = TelegramLightBackground,
    blobBlue = TelegramLightElevatedSurface,
    blobViolet = TelegramLightCardSurface,
    blobCyan = TelegramLightElevatedSurface,
    blobPink = TelegramLightBackground,
    whiteTintMin = 0.80f,
    whiteTintMax = 1f,
    fallbackGlassTop = TelegramLightCardSurface,
    fallbackGlassBottom = TelegramLightCardSurface,
    borderBrightTopLeft = Color(0xFF0F172A).copy(alpha = 0.08f),
    borderMid = Color(0xFF0F172A).copy(alpha = 0.06f),
    borderFadeBottomRight = Color(0xFF0F172A).copy(alpha = 0.04f),
    innerTopHighlight = Color.White.copy(alpha = 0.65f),
    textPrimary = TelegramLightLabel,
    textSecondary = TelegramLightSecondaryLabel,
    accentBlue = UniversPrimary,
    accentCyan = UniversPrimary,
    accentViolet = Color(0xFF4F46E5),
    successGreen = UniversSuccess,
    errorRed = UniversError,
    defaultCornerRadius = Dimens.CardRadius,
    cardCornerRadius = Dimens.CardRadius,
    pillCornerRadius = Dimens.PillRadius,
    defaultBlurRadius = 14.dp,
    shadowColor = Color(0xFF0F172A).copy(alpha = 0.08f),
    outgoingBubbleTop = UniversOutgoingTopLight,
    outgoingBubbleBottom = UniversOutgoingBottomLight
)

val LocalGlassTokens = compositionLocalOf { DarkGlassTokens }
val LocalGlassBlurSupported = staticCompositionLocalOf { false }

@Composable
fun GlassTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val tokens = if (darkTheme) DarkGlassTokens else LightGlassTokens

    CompositionLocalProvider(
        LocalGlassTokens provides tokens,
        LocalGlassBlurSupported provides false
    ) {
        content()
    }
}

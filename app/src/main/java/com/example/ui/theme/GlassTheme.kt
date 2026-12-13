package com.example.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/**
 * Pure Liquid Glass (iOS 26-inspired) visual token set.
 * Dark-first high-contrast palette with optional frosted light palette.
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
    val shadowColor: Color
)

val DarkGlassTokens = GlassTokens(
    isDark = true,
    canvasBase = Color(0xFF000000),
    blobBlue = Color(0xFF151518),
    blobViolet = Color(0xFF101013),
    blobCyan = Color(0xFF1B1B1F),
    blobPink = Color(0xFF0B0B0D),
    whiteTintMin = 0.07f,
    whiteTintMax = 0.13f,
    fallbackGlassTop = Color(0xEB121214),
    fallbackGlassBottom = Color(0xE008080A),
    borderBrightTopLeft = Color.White.copy(alpha = 0.36f),
    borderMid = Color.White.copy(alpha = 0.13f),
    borderFadeBottomRight = Color.White.copy(alpha = 0.04f),
    innerTopHighlight = Color.White.copy(alpha = 0.15f),
    textPrimary = Color.White,
    textSecondary = Color.White.copy(alpha = 0.65f),
    accentBlue = Color(0xFF2563EB),
    accentCyan = Color(0xFFE4E4E7),
    accentViolet = Color(0xFFD4D4D8),
    successGreen = Color(0xFF22C55E),
    errorRed = Color(0xFFFF453A),
    defaultCornerRadius = 28.dp,
    cardCornerRadius = 26.dp,
    pillCornerRadius = 28.dp,
    defaultBlurRadius = 18.dp,
    shadowColor = Color.Black.copy(alpha = 0.65f)
)

val LightGlassTokens = GlassTokens(
    isDark = false,
    canvasBase = Color(0xFFF4F6F9),
    blobBlue = Color(0xFFE2E6EE),
    blobViolet = Color(0xFFE9ECF2),
    blobCyan = Color(0xFFDCE1EA),
    blobPink = Color(0xFFEEF1F6),
    whiteTintMin = 0.42f,
    whiteTintMax = 0.58f,
    fallbackGlassTop = Color(0xEBFFFFFF),
    fallbackGlassBottom = Color(0xD9F4F6FA),
    borderBrightTopLeft = Color.White.copy(alpha = 0.92f),
    borderMid = Color.White.copy(alpha = 0.48f),
    borderFadeBottomRight = Color(0xFF64748B).copy(alpha = 0.16f),
    innerTopHighlight = Color.White.copy(alpha = 0.68f),
    textPrimary = Color(0xFF0B1220),
    textSecondary = Color(0xFF0B1220).copy(alpha = 0.65f),
    accentBlue = Color(0xFF2563EB),
    accentCyan = Color(0xFF1F2937),
    accentViolet = Color(0xFF4B5563),
    successGreen = Color(0xFF16A34A),
    errorRed = Color(0xFFDC2626),
    defaultCornerRadius = 28.dp,
    cardCornerRadius = 26.dp,
    pillCornerRadius = 28.dp,
    defaultBlurRadius = 18.dp,
    shadowColor = Color(0xFF1E293B).copy(alpha = 0.16f)
)

val LocalGlassTokens = compositionLocalOf { DarkGlassTokens }
val LocalHazeState = compositionLocalOf<HazeState?> { null }
val LocalGlassBlurSupported = staticCompositionLocalOf { true }

/**
 * Checks whether real-time backdrop blur should be enabled on this device:
 * - Requires Android 12 (API 31+) where RenderEffect backdrop blur is hardware-accelerated
 * - Disables live blur on low-RAM / constrained devices, falling back to frosted gradients
 */
fun isDeviceGlassBlurSupported(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    return runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am != null && am.isLowRamDevice) {
            false
        } else {
            val memClass = am?.memoryClass ?: 256
            val cores = Runtime.getRuntime().availableProcessors()
            !(cores <= 2 && memClass <= 128)
        }
    }.getOrDefault(true)
}

@Composable
fun rememberGlassBlurSupported(): Boolean {
    val context = LocalContext.current
    return remember(context) { isDeviceGlassBlurSupported(context) }
}

/**
 * Reusable Liquid Glass theme provider wrapping MaterialTheme and providing
 * GlassTokens, HazeState backdrop blur reference, and device blur capabilities.
 */
@Composable
fun GlassTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    hazeState: HazeState? = LocalHazeState.current,
    content: @Composable () -> Unit
) {
    val tokens = if (darkTheme) DarkGlassTokens else LightGlassTokens
    val blurSupported = rememberGlassBlurSupported()

    CompositionLocalProvider(
        LocalGlassTokens provides tokens,
        LocalHazeState provides hazeState,
        LocalGlassBlurSupported provides blurSupported
    ) {
        content()
    }
}

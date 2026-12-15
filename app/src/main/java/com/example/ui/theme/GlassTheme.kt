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
 * Refined tonal surface & accent tokens for Dark (Obsidian Slate) and Light (Porcelain) modes.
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
    canvasBase = Color(0xFF0A0C10),
    blobBlue = Color(0xFF141D2E),
    blobViolet = Color(0xFF101521),
    blobCyan = Color(0xFF162033),
    blobPink = Color(0xFF0D1017),
    whiteTintMin = 0.05f,
    whiteTintMax = 0.10f,
    fallbackGlassTop = Color(0xFF141822),
    fallbackGlassBottom = Color(0xFF11151E),
    borderBrightTopLeft = Color.White.copy(alpha = 0.10f),
    borderMid = Color.White.copy(alpha = 0.08f),
    borderFadeBottomRight = Color.White.copy(alpha = 0.05f),
    innerTopHighlight = Color.White.copy(alpha = 0.04f),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    accentBlue = Color(0xFF2563EB),
    accentCyan = Color(0xFF60A5FA),
    accentViolet = Color(0xFF818CF8),
    successGreen = Color(0xFF22C55E),
    errorRed = Color(0xFFF87171),
    defaultCornerRadius = 22.dp,
    cardCornerRadius = 20.dp,
    pillCornerRadius = 24.dp,
    defaultBlurRadius = 16.dp,
    shadowColor = Color.Black.copy(alpha = 0.40f)
)

val LightGlassTokens = GlassTokens(
    isDark = false,
    canvasBase = Color(0xFFF4F6FA),
    blobBlue = Color(0xFFE6ECF7),
    blobViolet = Color(0xFFEDF1F8),
    blobCyan = Color(0xFFE2E9F5),
    blobPink = Color(0xFFF1F4F9),
    whiteTintMin = 0.60f,
    whiteTintMax = 0.85f,
    fallbackGlassTop = Color(0xFFFFFFFF),
    fallbackGlassBottom = Color(0xFFFAFBFE),
    borderBrightTopLeft = Color(0xFF0F172A).copy(alpha = 0.08f),
    borderMid = Color(0xFF0F172A).copy(alpha = 0.07f),
    borderFadeBottomRight = Color(0xFF0F172A).copy(alpha = 0.05f),
    innerTopHighlight = Color.White.copy(alpha = 0.50f),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF64748B),
    accentBlue = Color(0xFF2563EB),
    accentCyan = Color(0xFF2563EB),
    accentViolet = Color(0xFF4F46E5),
    successGreen = Color(0xFF16A34A),
    errorRed = Color(0xFFDC2626),
    defaultCornerRadius = 22.dp,
    cardCornerRadius = 20.dp,
    pillCornerRadius = 24.dp,
    defaultBlurRadius = 16.dp,
    shadowColor = Color(0xFF0F172A).copy(alpha = 0.08f)
)

val LocalGlassTokens = compositionLocalOf { DarkGlassTokens }
val LocalHazeState = compositionLocalOf<HazeState?> { null }
val LocalGlassBlurSupported = staticCompositionLocalOf { false }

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

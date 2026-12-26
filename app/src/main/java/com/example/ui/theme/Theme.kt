package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class IosSurfaceColors(
    val groupedBackground: Color,
    val elevatedCard: Color,
    val secondaryCard: Color,
    val frostedGlass: Color,
    val separatorHairline: Color,
    val inputUnderline: Color
)

private val LightIosSurfaces = IosSurfaceColors(
    groupedBackground = MonoLightBg,
    elevatedCard = MonoLightSurface,
    secondaryCard = MonoLightElevated,
    frostedGlass = MonoLightSurface,
    separatorHairline = MonoLightHairline,
    inputUnderline = Color(0xFFCCCCCC)
)

private val DarkIosSurfaces = IosSurfaceColors(
    groupedBackground = MonoBlack,
    elevatedCard = MonoDarkSurface,
    secondaryCard = MonoDarkElevated,
    frostedGlass = MonoDarkSurface,
    separatorHairline = MonoDarkHairline,
    inputUnderline = Color(0xFF333333)
)

private val OledIosSurfaces = IosSurfaceColors(
    groupedBackground = OledBlack,
    elevatedCard = OledBlack,
    secondaryCard = OledBlack,
    frostedGlass = OledBlack,
    separatorHairline = OledHairline,
    inputUnderline = Color(0xFF383838)
)

val LocalIsTelegramDark = compositionLocalOf { true }
val LocalIsOledDark = compositionLocalOf { false }
val LocalUniversAccent = compositionLocalOf { UniversAccentTheme.NOIR }
val LocalIosSurfaces = compositionLocalOf { DarkIosSurfaces }

private fun buildDarkColorScheme(
    accent: UniversAccentTheme,
    oledBlack: Boolean = false
): ColorScheme {
    val bg = if (oledBlack) OledBlack else MonoBlack
    val surface = if (oledBlack) OledBlack else MonoDarkSurface
    val elevated = if (oledBlack) OledBlack else MonoDarkElevated
    val highest = if (oledBlack) OledBlack else MonoDarkHighest
    val muted = if (oledBlack) OledMuted else MonoDarkMuted
    val hairline = if (oledBlack) OledHairline else MonoDarkHairline
    val lowContainer = if (oledBlack) OledBlack else Color(0xFF0A0A0A)
    return darkColorScheme(
        primary = accent.primary(true),
        onPrimary = accent.onPrimary(true),
        primaryContainer = if (oledBlack) OledBlack else accent.containerDark,
        onPrimaryContainer = if (oledBlack) OledWhite else accent.onContainerDark,
        secondary = muted,
        onSecondary = OledBlack,
        secondaryContainer = elevated,
        onSecondaryContainer = OledWhite,
        tertiary = if (oledBlack) Color(0xFFE5E5E5) else Color(0xFFD4D4D4),
        onTertiary = OledBlack,
        tertiaryContainer = elevated,
        onTertiaryContainer = OledWhite,
        background = bg,
        onBackground = if (oledBlack) OledWhite else MonoWhite,
        surface = surface,
        onSurface = if (oledBlack) OledWhite else MonoWhite,
        surfaceVariant = elevated,
        onSurfaceVariant = muted,
        surfaceDim = OledBlack,
        surfaceBright = if (oledBlack) Color(0xFF0A0A0A) else MonoDarkHighest,
        surfaceContainerLowest = OledBlack,
        surfaceContainerLow = lowContainer,
        surfaceContainer = surface,
        surfaceContainerHigh = elevated,
        surfaceContainerHighest = highest,
        outline = if (oledBlack) Color(0xFF3A3A3A) else Color(0xFF383838),
        outlineVariant = hairline,
        error = if (oledBlack) Color(0xFFE5E5E5) else Color(0xFFD4D4D4),
        onError = OledBlack,
        errorContainer = if (oledBlack) Color(0xFF1A1A1A) else Color(0xFF262626),
        onErrorContainer = OledWhite
    )
}

private fun buildLightColorScheme(accent: UniversAccentTheme): ColorScheme = lightColorScheme(
    primary = accent.primary(false),
    onPrimary = accent.onPrimary(false),
    primaryContainer = accent.containerLight,
    onPrimaryContainer = accent.onContainerLight,
    secondary = MonoLightMuted,
    onSecondary = MonoWhite,
    secondaryContainer = MonoLightElevated,
    onSecondaryContainer = MonoBlack,
    tertiary = Color(0xFF404040),
    onTertiary = MonoWhite,
    tertiaryContainer = MonoLightElevated,
    onTertiaryContainer = MonoBlack,
    background = MonoLightBg,
    onBackground = MonoBlack,
    surface = MonoLightSurface,
    onSurface = MonoBlack,
    surfaceVariant = MonoLightElevated,
    onSurfaceVariant = MonoLightMuted,
    surfaceDim = MonoLightHighest,
    surfaceBright = MonoLightSurface,
    surfaceContainerLowest = MonoLightSurface,
    surfaceContainerLow = Color(0xFFF7F7F7),
    surfaceContainer = MonoLightBg,
    surfaceContainerHigh = MonoLightElevated,
    surfaceContainerHighest = MonoLightHighest,
    outline = Color(0xFFBDBDBD),
    outlineVariant = MonoLightHairline,
    error = Color(0xFF262626),
    onError = MonoWhite,
    errorContainer = Color(0xFFE8E8E8),
    onErrorContainer = MonoBlack
)

val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(999.dp)
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: UniversAccentTheme = UniversAccentTheme.CORAL,
    dynamicColor: Boolean = false,
    fontScaleMultiplier: Float = 1.0f,
    oledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val effectiveOled = darkTheme && oledBlack
    val context = LocalContext.current
    val baseScheme = if (darkTheme) {
        buildDarkColorScheme(accentTheme, oledBlack = effectiveOled)
    } else {
        buildLightColorScheme(accentTheme)
    }

    val colorScheme = baseScheme

    val iosSurfaces = when {
        effectiveOled -> OledIosSurfaces
        darkTheme -> DarkIosSurfaces
        else -> LightIosSurfaces
    }
    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * fontScaleMultiplier.coerceIn(0.85f, 1.25f)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.decorView.setBackgroundColor(
                    if (darkTheme) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                )
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalIsTelegramDark provides darkTheme,
        LocalIsOledDark provides effectiveOled,
        LocalUniversAccent provides accentTheme,
        LocalIosSurfaces provides iosSurfaces,
        LocalDensity provides scaledDensity
    ) {
        GlassTheme(
            darkTheme = darkTheme,
            accentTheme = accentTheme,
            oledBlack = effectiveOled
        ) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = Typography,
                shapes = PulseShapes,
                content = content
            )
        }
    }
}

@Composable
fun PulseChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: UniversAccentTheme = UniversAccentTheme.CORAL,
    dynamicColor: Boolean = false,
    fontScaleMultiplier: Float = 1.0f,
    oledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    AppTheme(
        darkTheme = darkTheme,
        accentTheme = accentTheme,
        dynamicColor = dynamicColor,
        fontScaleMultiplier = fontScaleMultiplier,
        oledBlack = oledBlack,
        content = content
    )
}

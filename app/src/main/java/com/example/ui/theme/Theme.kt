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
    groupedBackground = WarmLightBg,
    elevatedCard = WarmLightSurface,
    secondaryCard = WarmLightElevated,
    frostedGlass = WarmLightSurface,
    separatorHairline = WarmLightHairline,
    inputUnderline = Color(0xFFD6D0C6)
)

private val DarkIosSurfaces = IosSurfaceColors(
    groupedBackground = WarmCharcoalBg,
    elevatedCard = WarmCharcoalSurface,
    secondaryCard = WarmCharcoalElevated,
    frostedGlass = WarmCharcoalSurface,
    separatorHairline = WarmCharcoalHairline,
    inputUnderline = Color(0xFF2D2C29)
)

val LocalIsTelegramDark = compositionLocalOf { true }
val LocalUniversAccent = compositionLocalOf { UniversAccentTheme.CORAL }
val LocalIosSurfaces = compositionLocalOf { DarkIosSurfaces }

private fun buildDarkColorScheme(accent: UniversAccentTheme): ColorScheme = darkColorScheme(
    primary = accent.primary(true),
    onPrimary = accent.onPrimary(true),
    primaryContainer = accent.containerDark,
    onPrimaryContainer = accent.onContainerDark,
    secondary = WarmCharcoalMuted,
    onSecondary = WarmCharcoalBg,
    secondaryContainer = WarmCharcoalElevated,
    onSecondaryContainer = WarmCharcoalText,
    tertiary = SemanticSuccess,
    onTertiary = Color.White,
    tertiaryContainer = IosGreenContainerDark,
    onTertiaryContainer = IosOnGreenContainerDark,
    background = WarmCharcoalBg,
    onBackground = WarmCharcoalText,
    surface = WarmCharcoalSurface,
    onSurface = WarmCharcoalText,
    surfaceVariant = WarmCharcoalElevated,
    onSurfaceVariant = WarmCharcoalMuted,
    surfaceDim = WarmCharcoalBg,
    surfaceBright = Color(0xFF262629),
    surfaceContainerLowest = WarmCharcoalBg,
    surfaceContainerLow = Color(0xFF131314),
    surfaceContainer = WarmCharcoalSurface,
    surfaceContainerHigh = WarmCharcoalElevated,
    surfaceContainerHighest = Color(0xFF29292C),
    outline = Color(0xFF31302D),
    outlineVariant = WarmCharcoalHairline,
    error = SemanticError,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = IosOnRedContainerDark
)

private fun buildLightColorScheme(accent: UniversAccentTheme): ColorScheme = lightColorScheme(
    primary = accent.primary(false),
    onPrimary = accent.onPrimary(false),
    primaryContainer = accent.containerLight,
    onPrimaryContainer = accent.onContainerLight,
    secondary = WarmLightMuted,
    onSecondary = Color.White,
    secondaryContainer = WarmLightElevated,
    onSecondaryContainer = WarmLightText,
    tertiary = SemanticSuccess,
    onTertiary = Color.White,
    tertiaryContainer = TelegramGreenContainerLight,
    onTertiaryContainer = TelegramOnGreenContainerLight,
    background = WarmLightBg,
    onBackground = WarmLightText,
    surface = WarmLightSurface,
    onSurface = WarmLightText,
    surfaceVariant = WarmLightElevated,
    onSurfaceVariant = WarmLightMuted,
    surfaceDim = Color(0xFFEDE8DF),
    surfaceBright = WarmLightSurface,
    surfaceContainerLowest = WarmLightSurface,
    surfaceContainerLow = Color(0xFFF6F3EE),
    surfaceContainer = WarmLightBg,
    surfaceContainerHigh = WarmLightElevated,
    surfaceContainerHighest = Color(0xFFE7E2D9),
    outline = Color(0xFFD0C9BE),
    outlineVariant = WarmLightHairline,
    error = SemanticError,
    onError = Color.White,
    errorContainer = TelegramRedContainerLight,
    onErrorContainer = TelegramOnRedContainerLight
)

val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(999.dp)
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: UniversAccentTheme = UniversAccentTheme.CORAL,
    dynamicColor: Boolean = false,
    fontScaleMultiplier: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseScheme = if (darkTheme) buildDarkColorScheme(accentTheme) else buildLightColorScheme(accentTheme)

    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamic = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dynamic.copy(
            background = baseScheme.background,
            onBackground = baseScheme.onBackground,
            surface = baseScheme.surface,
            onSurface = baseScheme.onSurface,
            surfaceVariant = baseScheme.surfaceVariant,
            onSurfaceVariant = baseScheme.onSurfaceVariant,
            surfaceDim = baseScheme.surfaceDim,
            surfaceBright = baseScheme.surfaceBright,
            surfaceContainerLowest = baseScheme.surfaceContainerLowest,
            surfaceContainerLow = baseScheme.surfaceContainerLow,
            surfaceContainer = baseScheme.surfaceContainer,
            surfaceContainerHigh = baseScheme.surfaceContainerHigh,
            surfaceContainerHighest = baseScheme.surfaceContainerHighest,
            outlineVariant = baseScheme.outlineVariant
        )
    } else {
        baseScheme
    }

    val iosSurfaces = if (darkTheme) DarkIosSurfaces else LightIosSurfaces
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
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalIsTelegramDark provides darkTheme,
        LocalUniversAccent provides accentTheme,
        LocalIosSurfaces provides iosSurfaces,
        LocalDensity provides scaledDensity
    ) {
        GlassTheme(darkTheme = darkTheme, accentTheme = accentTheme) {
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
    content: @Composable () -> Unit
) {
    AppTheme(
        darkTheme = darkTheme,
        accentTheme = accentTheme,
        dynamicColor = dynamicColor,
        fontScaleMultiplier = fontScaleMultiplier,
        content = content
    )
}

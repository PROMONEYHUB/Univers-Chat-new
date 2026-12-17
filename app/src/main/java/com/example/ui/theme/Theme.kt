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
    groupedBackground = TelegramLightBackground,
    elevatedCard = TelegramLightCardSurface,
    secondaryCard = TelegramLightElevatedSurface,
    frostedGlass = TelegramLightCardSurface,
    separatorHairline = TelegramLightDivider,
    inputUnderline = Color(0xFFD1D5DE)
)

private val DarkIosSurfaces = IosSurfaceColors(
    groupedBackground = TelegramDarkBackground,
    elevatedCard = TelegramDarkCardSurface,
    secondaryCard = TelegramDarkElevatedSurface,
    frostedGlass = TelegramDarkCardSurface,
    separatorHairline = TelegramDarkDivider,
    inputUnderline = Color(0xFF283042)
)

val LocalIsTelegramDark = compositionLocalOf { true }
val LocalUniversAccent = compositionLocalOf { UniversAccentTheme.OCEAN }
val LocalIosSurfaces = compositionLocalOf { DarkIosSurfaces }

private val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = UniversPrimary,
    onPrimary = Color.White,
    primaryContainer = IosBlueContainerDark,
    onPrimaryContainer = IosOnBlueContainerDark,
    secondary = Color(0xFF94A3B8),
    onSecondary = Color.White,
    secondaryContainer = TelegramDarkElevatedSurface,
    onSecondaryContainer = Color(0xFFF1F5F9),
    tertiary = UniversSuccess,
    onTertiary = Color.White,
    tertiaryContainer = IosGreenContainerDark,
    onTertiaryContainer = IosOnGreenContainerDark,
    background = TelegramDarkBackground,
    onBackground = TelegramDarkLabel,
    surface = TelegramDarkCardSurface,
    onSurface = TelegramDarkLabel,
    surfaceVariant = TelegramDarkElevatedSurface,
    onSurfaceVariant = TelegramDarkSecondaryLabel,
    surfaceDim = TelegramDarkBackground,
    surfaceBright = Color(0xFF222B3F),
    surfaceContainerLowest = TelegramDarkBackground,
    surfaceContainerLow = Color(0xFF101520),
    surfaceContainer = TelegramDarkCardSurface,
    surfaceContainerHigh = TelegramDarkElevatedSurface,
    surfaceContainerHighest = Color(0xFF232D42),
    outline = Color(0xFF2A354B),
    outlineVariant = TelegramDarkDivider,
    error = UniversError,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = IosOnRedContainerDark
)

private val LightColorScheme: ColorScheme = lightColorScheme(
    primary = UniversPrimary,
    onPrimary = Color.White,
    primaryContainer = TelegramBlueContainerLight,
    onPrimaryContainer = TelegramOnBlueContainerLight,
    secondary = Color(0xFF64748B),
    onSecondary = Color.White,
    secondaryContainer = TelegramLightElevatedSurface,
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = UniversSuccess,
    onTertiary = Color.White,
    tertiaryContainer = TelegramGreenContainerLight,
    onTertiaryContainer = TelegramOnGreenContainerLight,
    background = TelegramLightBackground,
    onBackground = TelegramLightLabel,
    surface = TelegramLightCardSurface,
    onSurface = TelegramLightLabel,
    surfaceVariant = TelegramLightElevatedSurface,
    onSurfaceVariant = TelegramLightSecondaryLabel,
    surfaceDim = Color(0xFFEAEDF4),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FAFD),
    surfaceContainer = TelegramLightBackground,
    surfaceContainerHigh = TelegramLightElevatedSurface,
    surfaceContainerHighest = Color(0xFFE5E9F2),
    outline = Color(0xFFCBD5E1),
    outlineVariant = TelegramLightDivider,
    error = UniversError,
    onError = Color.White,
    errorContainer = TelegramRedContainerLight,
    onErrorContainer = TelegramOnRedContainerLight
)

val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(Dimens.CardRadius),
    large = RoundedCornerShape(Dimens.CardRadius),
    extraLarge = RoundedCornerShape(Dimens.PillRadius)
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: UniversAccentTheme = UniversAccentTheme.OCEAN,
    dynamicColor: Boolean = false,
    fontScaleMultiplier: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseScheme = if (darkTheme) DarkColorScheme else LightColorScheme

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
        fontScale = currentDensity.fontScale * fontScaleMultiplier.coerceIn(0.82f, 1.25f)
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
        GlassTheme(darkTheme = darkTheme) {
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
    accentTheme: UniversAccentTheme = UniversAccentTheme.OCEAN,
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

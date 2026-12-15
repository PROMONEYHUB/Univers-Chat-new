package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor

// =====================================================================
// Restrained Sapphire Brand Accent
// =====================================================================
@Immutable
enum class UniversAccentTheme(
    val label: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val secondaryAccent: Color,
    val containerLight: Color,
    val onContainerLight: Color,
    val containerDark: Color,
    val onContainerDark: Color
) {
    OCEAN(
        label = "Default",
        primaryLight = Color(0xFF2563EB),
        primaryDark = Color(0xFF4F8BFF),
        secondaryAccent = Color(0xFF64748B),
        containerLight = Color(0xFFE8EFFC),
        onContainerLight = Color(0xFF0F172A),
        containerDark = Color(0xFF1A2234),
        onContainerDark = Color(0xFFF1F5F9)
    );

    fun primary(isDark: Boolean): Color = if (isDark) primaryDark else primaryLight

    fun brandGradient(isDark: Boolean): Brush = SolidColor(primary(isDark))

    fun outgoingBubbleBrush(isDark: Boolean): Brush = SolidColor(
        if (isDark) TelegramOutgoingBubbleDark else primaryLight
    )
}

// =====================================================================
// Crisp Porcelain Light Palette
// =====================================================================
val TelegramBlue = Color(0xFF2563EB)
val TelegramBlueDeep = Color(0xFF1D4ED8)
val TelegramBlueBright = Color(0xFF4F8BFF)
val TelegramSteelBlue = Color(0xFF3A5A80)
val TelegramSteelBlueDark = Color(0xFF28415E)

val TelegramIndigo = Color(0xFF4F5D8C)
val TelegramTeal = Color(0xFF0D9488)
val TelegramGreen = Color(0xFF22C55E)
val TelegramTickGreen = Color(0xFF22C55E)
val TelegramRed = Color(0xFFEF4444)
val TelegramOrange = Color(0xFFF97316)
val TelegramPink = Color(0xFF71717A)
val TelegramViolet = Color(0xFF52525B)

val TelegramBlueContainerLight = Color(0xFFDBEAFE)
val TelegramOnBlueContainerLight = Color(0xFF1E3A8A)
val TelegramRedContainerLight = Color(0xFFFEE2E2)
val TelegramOnRedContainerLight = Color(0xFF991B1B)
val TelegramGreenContainerLight = Color(0xFFDCFCE7)
val TelegramOnGreenContainerLight = Color(0xFF166534)

val TelegramLightBackground = Color(0xFFF4F6FA)
val TelegramLightGroupedBackground = Color(0xFFF4F6FA)
val TelegramLightCardSurface = Color(0xFFFFFFFF)
val TelegramLightFill = Color(0xFFEBEEF5)
val TelegramLightLabel = Color(0xFF0F172A)
val TelegramLightSecondaryLabel = Color(0xFF64748B)
val TelegramLightDivider = Color(0x140F172A)

val TelegramOutgoingBubbleLight = Color(0xFF2563EB)
val TelegramOutgoingTextLight = Color(0xFFFFFFFF)
val TelegramOutgoingSubtleLight = Color(0xD9FFFFFF)
val TelegramIncomingBubbleLight = Color(0xFFFFFFFF)
val TelegramIncomingTextLight = Color(0xFF0F172A)
val TelegramIncomingSubtleLight = Color(0xFF64748B)

// =====================================================================
// Obsidian Slate Dark Palette — Deep Charcoal-Obsidian & Crisp Contrast
// =====================================================================
val TelegramDarkBlue = Color(0xFF3B82F6)
val TelegramDarkBlueDeep = Color(0xFF2563EB)
val TelegramDarkBar = Color(0xFF0E1117)
val TelegramDarkBackground = Color(0xFF0A0C10)
val TelegramDarkCardSurface = Color(0xFF131720)
val TelegramDarkChatCanvas = Color(0xFF0A0C10)
val TelegramDarkFill = Color(0xFF1A1F2B)
val TelegramDarkLabel = Color(0xFFF8FAFC)
val TelegramDarkSecondaryLabel = Color(0xFF94A3B8)
val TelegramDarkDivider = Color(0x14FFFFFF)

val TelegramOutgoingBubbleDark = Color(0xFF2563EB)
val TelegramOutgoingTextDark = Color(0xFFFFFFFF)
val TelegramOutgoingSubtleDark = Color(0xD9FFFFFF)
val TelegramIncomingBubbleDark = Color(0xFF181D27)
val TelegramIncomingTextDark = Color(0xFFF8FAFC)
val TelegramIncomingSubtleDark = Color(0xFF94A3B8)

// =====================================================================
// Token Aliases (Semantic & Compatibility)
// =====================================================================
val IosBlue = TelegramBlue
val IosBlueDeep = TelegramBlueDeep
val IosBlueBright = TelegramBlueBright
val IosIndigo = TelegramIndigo
val IosTeal = TelegramTeal
val IosGreen = TelegramGreen
val IosRed = Color(0xFFE5484D)
val IosOrange = TelegramOrange
val IosPink = TelegramPink

val IosBlueContainerLight = TelegramBlueContainerLight
val IosOnBlueContainerLight = TelegramOnBlueContainerLight
val IosRedContainerLight = TelegramRedContainerLight
val IosOnRedContainerLight = TelegramOnRedContainerLight
val IosGreenContainerLight = TelegramGreenContainerLight
val IosOnGreenContainerLight = TelegramOnGreenContainerLight

val IosLightGroupedBackground = TelegramLightGroupedBackground
val IosLightCardSurface = TelegramLightCardSurface
val IosLightBubbleIncoming = TelegramIncomingBubbleLight
val IosLightFill = TelegramLightFill
val IosLightLabel = TelegramLightLabel
val IosLightSecondaryLabel = TelegramLightSecondaryLabel
val IosLightSeparator = TelegramLightDivider
val IosLightHairline = TelegramLightDivider

val IosDarkBlue = TelegramDarkBlue
val IosDarkBlueDeep = TelegramDarkBlueDeep
val IosDarkIndigo = TelegramIndigo
val IosDarkTeal = TelegramTeal
val IosDarkGreen = TelegramGreen
val IosDarkRed = Color(0xFFF87171)
val IosDarkOrange = Color(0xFFF59E0B)
val IosDarkPink = Color(0xFF71717A)

val IosBlueContainerDark = Color(0xFF172238)
val IosOnBlueContainerDark = Color(0xFFEFF6FF)
val IosRedContainerDark = Color(0xFF2D1618)
val IosOnRedContainerDark = Color(0xFFFFC9C9)
val IosGreenContainerDark = Color(0xFF13261A)
val IosOnGreenContainerDark = Color(0xFFB7F0CA)

val IosDarkBackground = TelegramDarkBackground
val IosDarkCardSurface = TelegramDarkCardSurface
val IosDarkBubbleIncoming = TelegramIncomingBubbleDark
val IosDarkFill = TelegramDarkFill
val IosDarkLabel = TelegramDarkLabel
val IosDarkSecondaryLabel = TelegramDarkSecondaryLabel
val IosDarkSeparator = TelegramDarkDivider
val IosDarkHairline = TelegramDarkDivider

// Semantic Aliases
val OnlinePresenceGreen = TelegramGreen
val AwayPresenceAmber = TelegramOrange
val ErrorRed = IosRed
val ErrorContainerLight = TelegramRedContainerLight
val ErrorContainerDark = IosRedContainerDark

// Call Stage Neutral Surfaces
val DynamicIslandDarkSurface = Color(0xFF131720)
val DynamicIslandDarkBorder = Color(0x1FFFFFFF)
val AuroraCyan = Color(0xFF60A5FA)
val AuroraViolet = Color(0xFF334155)

// Muted Neutral Fallback Avatar Palette (Flat Solid Tones)
val AvatarToneSlate = Color(0xFF475569)
val AvatarToneSteelBlue = Color(0xFF3B5B84)
val AvatarToneSage = Color(0xFF3E6B5C)
val AvatarToneClay = Color(0xFF7A564C)
val AvatarToneIndigo = Color(0xFF4B5580)
val AvatarToneTeal = Color(0xFF366670)

// Neutralized Badge Aliases
val BadgeSapphire = TelegramBlue
val BadgeCoral = IosRed
val BadgeEmerald = TelegramGreen
val BadgeAmber = TelegramOrange
val BadgeCyan = TelegramSteelBlue
val BadgeSlateBlue = TelegramIndigo
val BadgeRose = IosRed

object PulseBrushes {
    val BrandGradient: Brush = SolidColor(TelegramBlue)
    val OutgoingBubbleLight: Brush = SolidColor(TelegramOutgoingBubbleLight)
    val OutgoingBubbleDark: Brush = SolidColor(TelegramOutgoingBubbleDark)
    val UnreadBadgeGradient: Brush = SolidColor(TelegramBlue)
    val SavedNotesGradientLight: Brush = SolidColor(TelegramLightCardSurface)
    val SavedNotesGradientDark: Brush = SolidColor(TelegramDarkCardSurface)
    val SpotlightCardLight: Brush = SolidColor(TelegramLightCardSurface)
    val SpotlightCardDark: Brush = SolidColor(TelegramDarkCardSurface)
}

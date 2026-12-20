package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor

// =====================================================================
// Unified Brand & Semantic Palette
// Dark:  Bg #0B0F17, Surface #141A26, Elevated #1B2333
// Light: Bg #F6F7FB, Surface #FFFFFF
// Brand: Primary #2F7BFF, Success #22C55E, Error #FF5C6C
// =====================================================================
val UniversPrimary = Color(0xFF2F7BFF)
val UniversPrimaryDeep = Color(0xFF1F63DC)
val UniversOutgoingTopDark = Color(0xFF3C8BFF)
val UniversOutgoingBottomDark = Color(0xFF2167EC)
val UniversOutgoingTopLight = Color(0xFF3D92FF)
val UniversOutgoingBottomLight = Color(0xFF1E6CF2)
val UniversSuccess = Color(0xFF22C55E)
val UniversError = Color(0xFFFF5C6C)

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
        primaryLight = UniversPrimary,
        primaryDark = UniversPrimary,
        secondaryAccent = Color(0xFF64748B),
        containerLight = Color(0xFFE7F0FF),
        onContainerLight = Color(0xFF0F172A),
        containerDark = Color(0xFF1B2740),
        onContainerDark = Color(0xFFF1F5F9)
    );

    fun primary(isDark: Boolean): Color = if (isDark) primaryDark else primaryLight

    fun brandGradient(isDark: Boolean): Brush = Brush.linearGradient(
        if (isDark) listOf(UniversOutgoingTopDark, UniversOutgoingBottomDark)
        else listOf(UniversOutgoingTopLight, UniversOutgoingBottomLight)
    )

    fun outgoingBubbleBrush(isDark: Boolean): Brush = Brush.verticalGradient(
        if (isDark) listOf(UniversOutgoingTopDark, UniversOutgoingBottomDark)
        else listOf(UniversOutgoingTopLight, UniversOutgoingBottomLight)
    )
}

// =====================================================================
// Light Palette (#F6F7FB Background, #FFFFFF Surface)
// =====================================================================
val TelegramBlue = UniversPrimary
val TelegramBlueDeep = UniversPrimaryDeep
val TelegramBlueBright = Color(0xFF5A98FF)
val TelegramSteelBlue = Color(0xFF3A5A80)
val TelegramSteelBlueDark = Color(0xFF28415E)

val TelegramIndigo = Color(0xFF4F5D8C)
val TelegramTeal = Color(0xFF0D9488)
val TelegramGreen = UniversSuccess
val TelegramTickGreen = UniversSuccess
val TelegramRed = UniversError
val TelegramOrange = Color(0xFFF97316)
val TelegramPink = Color(0xFF71717A)
val TelegramViolet = Color(0xFF52525B)

val TelegramBlueContainerLight = Color(0xFFE5EEFF)
val TelegramOnBlueContainerLight = Color(0xFF123678)
val TelegramRedContainerLight = Color(0xFFFFE5E8)
val TelegramOnRedContainerLight = Color(0xFF8C1D2A)
val TelegramGreenContainerLight = Color(0xFFDCFCE7)
val TelegramOnGreenContainerLight = Color(0xFF166534)

val TelegramLightBackground = Color(0xFFF4F6FA)
val TelegramLightGroupedBackground = Color(0xFFF2F4F8)
val TelegramLightCardSurface = Color(0xFFFFFFFF)
val TelegramLightElevatedSurface = Color(0xFFECEFF6)
val TelegramLightFill = Color(0xFFE8ECF4)
val TelegramLightLabel = Color(0xFF0F172A)
val TelegramLightSecondaryLabel = Color(0xFF64748B)
val TelegramLightDivider = Color(0x140F172A)

val TelegramOutgoingBubbleLight = UniversPrimary
val TelegramOutgoingTextLight = Color(0xFFFFFFFF)
val TelegramOutgoingSubtleLight = Color(0xD9FFFFFF)
val TelegramIncomingBubbleLight = Color(0xFFFFFFFF)
val TelegramIncomingTextLight = Color(0xFF0F172A)
val TelegramIncomingSubtleLight = Color(0xFF64748B)

// =====================================================================
// Dark Palette (High-Contrast Deep Navy: Bg #08101E, Card #152540, Elevated #1D3154)
// =====================================================================
val TelegramDarkBlue = UniversPrimary
val TelegramDarkBlueDeep = UniversPrimaryDeep
val TelegramDarkBar = Color(0xFF0A1424)
val TelegramDarkBackground = Color(0xFF08101E)
val TelegramDarkCardSurface = Color(0xFF152540)
val TelegramDarkElevatedSurface = Color(0xFF1D3154)
val TelegramDarkChatCanvas = Color(0xFF070F1D)
val TelegramDarkFill = Color(0xFF1D3154)
val TelegramDarkLabel = Color(0xFFF8FAFC)
val TelegramDarkSecondaryLabel = Color(0xFFA6BBD9)
val TelegramDarkDivider = Color(0x22A9C8F5)

val TelegramOutgoingBubbleDark = UniversPrimary
val TelegramOutgoingTextDark = Color(0xFFFFFFFF)
val TelegramOutgoingSubtleDark = Color(0xD9FFFFFF)
val TelegramIncomingBubbleDark = Color(0xFF182A49)
val TelegramIncomingTextDark = Color(0xFFF8FAFC)
val TelegramIncomingSubtleDark = Color(0xFFA6BBD9)

// =====================================================================
// Token Aliases (Semantic & Compatibility)
// =====================================================================
val IosBlue = TelegramBlue
val IosBlueDeep = TelegramBlueDeep
val IosBlueBright = TelegramBlueBright
val IosIndigo = TelegramIndigo
val IosTeal = TelegramTeal
val IosGreen = UniversSuccess
val IosRed = UniversError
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
val IosDarkGreen = UniversSuccess
val IosDarkRed = UniversError
val IosDarkOrange = Color(0xFFF59E0B)
val IosDarkPink = Color(0xFF71717A)

val IosBlueContainerDark = Color(0xFF182A4A)
val IosOnBlueContainerDark = Color(0xFFEFF6FF)
val IosRedContainerDark = Color(0xFF331823)
val IosOnRedContainerDark = Color(0xFFFFD2D7)
val IosGreenContainerDark = Color(0xFF112922)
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
val OnlinePresenceGreen = UniversSuccess
val AwayPresenceAmber = TelegramOrange
val ErrorRed = UniversError
val ErrorContainerLight = TelegramRedContainerLight
val ErrorContainerDark = IosRedContainerDark

// Call Stage Neutral Surfaces
val DynamicIslandDarkSurface = Color(0xFF152540)
val DynamicIslandDarkBorder = Color(0x2EA9C8F5)
val AuroraCyan = Color(0xFF60A5FA)
val AuroraViolet = Color(0xFF334155)

// Muted Neutral Fallback Avatar Palette (Flat Solid Tones)
val AvatarToneSlate = Color(0xFF475569)
val AvatarToneSteelBlue = Color(0xFF3B5B84)
val AvatarToneSage = Color(0xFF3E6B5C)
val AvatarToneClay = Color(0xFF7A564C)
val AvatarToneIndigo = Color(0xFF4B5580)
val AvatarToneTeal = Color(0xFF366670)

// Badge Aliases
val BadgeSapphire = UniversPrimary
val BadgeCoral = UniversError
val BadgeEmerald = UniversSuccess
val BadgeAmber = TelegramOrange
val BadgeCyan = TelegramSteelBlue
val BadgeSlateBlue = TelegramIndigo
val BadgeRose = UniversError

object PulseBrushes {
    val BrandGradient: Brush = SolidColor(UniversPrimary)
    val OutgoingBubbleLight: Brush = SolidColor(TelegramOutgoingBubbleLight)
    val OutgoingBubbleDark: Brush = SolidColor(TelegramOutgoingBubbleDark)
    val UnreadBadgeGradient: Brush = SolidColor(UniversPrimary)
    val SavedNotesGradientLight: Brush = SolidColor(TelegramLightCardSurface)
    val SavedNotesGradientDark: Brush = SolidColor(TelegramDarkCardSurface)
    val SpotlightCardLight: Brush = SolidColor(TelegramLightCardSurface)
    val SpotlightCardDark: Brush = SolidColor(TelegramDarkCardSurface)
}

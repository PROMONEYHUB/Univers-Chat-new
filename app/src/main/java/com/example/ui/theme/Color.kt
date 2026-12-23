package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor

// =====================================================================
// Editorial Warm Charcoal & Coral Design System
// Dark:  Bg #0E0E0F, Surface #171718, Elevated #202022, Text #F4F1EC, Muted #9A958C
// Light: Bg #FAF8F5, Surface #FFFFFF, Elevated #F1EDE7, Text #161616, Muted #66615A
// Accent: Single warm coral #FF5A36 (customizable in Settings)
// =====================================================================
val WarmCharcoalBg = Color(0xFF0E0E0F)
val WarmCharcoalSurface = Color(0xFF171718)
val WarmCharcoalElevated = Color(0xFF212123)
val WarmCharcoalText = Color(0xFFF4F1EC)
val WarmCharcoalMuted = Color(0xFF9A958C)
val WarmCharcoalHairline = Color(0x18F4F1EC)

val WarmLightBg = Color(0xFFFAF8F5)
val WarmLightSurface = Color(0xFFFFFFFF)
val WarmLightElevated = Color(0xFFF1EDE7)
val WarmLightText = Color(0xFF161616)
val WarmLightMuted = Color(0xFF66615A)
val WarmLightHairline = Color(0x17161616)

val AccentCoral = Color(0xFFFF5A36)
val AccentCoralDeep = Color(0xFFE04524)
val SemanticSuccess = Color(0xFF34A86C)
val SemanticError = Color(0xFFE5484D)
val SemanticAmber = Color(0xFFD99026)

// Legacy primary tokens remapped to warm coral (zero navy/blue glow anywhere)
val UniversPrimary = AccentCoral
val UniversPrimaryDeep = AccentCoralDeep
val UniversOutgoingTopDark = AccentCoral
val UniversOutgoingBottomDark = AccentCoral
val UniversOutgoingTopLight = AccentCoral
val UniversOutgoingBottomLight = AccentCoral
val UniversSuccess = SemanticSuccess
val UniversError = SemanticError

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
    CORAL(
        label = "Coral",
        primaryLight = Color(0xFFE64827),
        primaryDark = Color(0xFFFF5A36),
        secondaryAccent = WarmCharcoalMuted,
        containerLight = Color(0xFFFCE9E4),
        onContainerLight = Color(0xFF54180B),
        containerDark = Color(0xFF2D1B17),
        onContainerDark = Color(0xFFFFD8CE)
    ),
    AMBER(
        label = "Amber",
        primaryLight = Color(0xFFB86A11),
        primaryDark = Color(0xFFEB9A36),
        secondaryAccent = WarmCharcoalMuted,
        containerLight = Color(0xFFFBEFD9),
        onContainerLight = Color(0xFF472703),
        containerDark = Color(0xFF2C2214),
        onContainerDark = Color(0xFFFFE5BF)
    ),
    SAGE(
        label = "Sage",
        primaryLight = Color(0xFF2B7A57),
        primaryDark = Color(0xFF4CAE80),
        secondaryAccent = WarmCharcoalMuted,
        containerLight = Color(0xFFE1F2EA),
        onContainerLight = Color(0xFF0E3323),
        containerDark = Color(0xFF162820),
        onContainerDark = Color(0xFFC9EFE0)
    ),
    ROSE(
        label = "Rose",
        primaryLight = Color(0xFFC03B5A),
        primaryDark = Color(0xFFE86685),
        secondaryAccent = WarmCharcoalMuted,
        containerLight = Color(0xFFFCE5EB),
        onContainerLight = Color(0xFF4F1322),
        containerDark = Color(0xFF2E1A20),
        onContainerDark = Color(0xFFFFD6DF)
    ),
    INK(
        label = "Ink",
        primaryLight = Color(0xFF1F1F21),
        primaryDark = Color(0xFFEBE7DF),
        secondaryAccent = WarmCharcoalMuted,
        containerLight = Color(0xFFEAE6DE),
        onContainerLight = Color(0xFF161616),
        containerDark = Color(0xFF272624),
        onContainerDark = Color(0xFFF4F1EC)
    );

    fun primary(isDark: Boolean): Color = if (isDark) primaryDark else primaryLight

    fun onPrimary(isDark: Boolean): Color = when {
        this == INK && isDark -> Color(0xFF141414)
        this == AMBER && isDark -> Color(0xFF1A1208)
        else -> Color(0xFFFFFFFF)
    }

    fun brandGradient(isDark: Boolean): Brush = SolidColor(primary(isDark))

    fun outgoingBubbleBrush(isDark: Boolean): Brush = SolidColor(primary(isDark))

    companion object {
        val OCEAN: UniversAccentTheme get() = CORAL
        fun fromKey(key: String?): UniversAccentTheme =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) } ?: CORAL
    }
}

// =====================================================================
// Compatibility aliases remapped cleanly to Warm Charcoal & Coral
// =====================================================================
val TelegramBlue = AccentCoral
val TelegramBlueDeep = AccentCoralDeep
val TelegramBlueBright = Color(0xFFFF7354)
val TelegramSteelBlue = Color(0xFF6B655D)
val TelegramSteelBlueDark = Color(0xFF4C4742)

val TelegramIndigo = Color(0xFF5D5750)
val TelegramTeal = SemanticSuccess
val TelegramGreen = SemanticSuccess
val TelegramTickGreen = SemanticSuccess
val TelegramRed = SemanticError
val TelegramOrange = SemanticAmber
val TelegramPink = Color(0xFFD95370)
val TelegramViolet = Color(0xFF6B655D)

val TelegramBlueContainerLight = Color(0xFFFCE9E4)
val TelegramOnBlueContainerLight = Color(0xFF54180B)
val TelegramRedContainerLight = Color(0xFFFDE8E8)
val TelegramOnRedContainerLight = Color(0xFF7D191D)
val TelegramGreenContainerLight = Color(0xFFE3F4EA)
val TelegramOnGreenContainerLight = Color(0xFF114D2F)

val TelegramLightBackground = WarmLightBg
val TelegramLightGroupedBackground = WarmLightBg
val TelegramLightCardSurface = WarmLightSurface
val TelegramLightElevatedSurface = WarmLightElevated
val TelegramLightFill = WarmLightElevated
val TelegramLightLabel = WarmLightText
val TelegramLightSecondaryLabel = WarmLightMuted
val TelegramLightDivider = WarmLightHairline

val TelegramOutgoingBubbleLight = Color(0xFFE64827)
val TelegramOutgoingTextLight = Color(0xFFFFFFFF)
val TelegramOutgoingSubtleLight = Color(0xE0FFFFFF)
val TelegramIncomingBubbleLight = WarmLightSurface
val TelegramIncomingTextLight = WarmLightText
val TelegramIncomingSubtleLight = WarmLightMuted

val TelegramDarkBlue = AccentCoral
val TelegramDarkBlueDeep = AccentCoralDeep
val TelegramDarkBar = WarmCharcoalBg
val TelegramDarkBackground = WarmCharcoalBg
val TelegramDarkCardSurface = WarmCharcoalSurface
val TelegramDarkElevatedSurface = WarmCharcoalElevated
val TelegramDarkChatCanvas = WarmCharcoalBg
val TelegramDarkFill = WarmCharcoalElevated
val TelegramDarkLabel = WarmCharcoalText
val TelegramDarkSecondaryLabel = WarmCharcoalMuted
val TelegramDarkDivider = WarmCharcoalHairline

val TelegramOutgoingBubbleDark = AccentCoral
val TelegramOutgoingTextDark = Color(0xFFFFFFFF)
val TelegramOutgoingSubtleDark = Color(0xE0FFFFFF)
val TelegramIncomingBubbleDark = WarmCharcoalSurface
val TelegramIncomingTextDark = WarmCharcoalText
val TelegramIncomingSubtleDark = WarmCharcoalMuted

// Token Aliases (kept so existing screens compile cleanly without navy/blue leftovers)
val IosBlue = AccentCoral
val IosBlueDeep = AccentCoralDeep
val IosBlueBright = Color(0xFFFF7354)
val IosIndigo = TelegramIndigo
val IosTeal = SemanticSuccess
val IosGreen = SemanticSuccess
val IosRed = SemanticError
val IosOrange = SemanticAmber
val IosPink = TelegramPink

val IosBlueContainerLight = TelegramBlueContainerLight
val IosOnBlueContainerLight = TelegramOnBlueContainerLight
val IosRedContainerLight = TelegramRedContainerLight
val IosOnRedContainerLight = TelegramOnRedContainerLight
val IosGreenContainerLight = TelegramGreenContainerLight
val IosOnGreenContainerLight = TelegramOnGreenContainerLight

val IosLightGroupedBackground = WarmLightBg
val IosLightCardSurface = WarmLightSurface
val IosLightBubbleIncoming = WarmLightSurface
val IosLightFill = WarmLightElevated
val IosLightLabel = WarmLightText
val IosLightSecondaryLabel = WarmLightMuted
val IosLightSeparator = WarmLightHairline
val IosLightHairline = WarmLightHairline

val IosDarkBlue = AccentCoral
val IosDarkBlueDeep = AccentCoralDeep
val IosDarkIndigo = TelegramIndigo
val IosDarkTeal = SemanticSuccess
val IosDarkGreen = SemanticSuccess
val IosDarkRed = SemanticError
val IosDarkOrange = SemanticAmber
val IosDarkPink = TelegramPink

val IosBlueContainerDark = Color(0xFF2D1B17)
val IosOnBlueContainerDark = Color(0xFFFFD8CE)
val IosRedContainerDark = Color(0xFF33191B)
val IosOnRedContainerDark = Color(0xFFFFCDD0)
val IosGreenContainerDark = Color(0xFF152920)
val IosOnGreenContainerDark = Color(0xFFC2EED5)

val IosDarkBackground = WarmCharcoalBg
val IosDarkCardSurface = WarmCharcoalSurface
val IosDarkBubbleIncoming = WarmCharcoalSurface
val IosDarkFill = WarmCharcoalElevated
val IosDarkLabel = WarmCharcoalText
val IosDarkSecondaryLabel = WarmCharcoalMuted
val IosDarkSeparator = WarmCharcoalHairline
val IosDarkHairline = WarmCharcoalHairline

val OnlinePresenceGreen = SemanticSuccess
val AwayPresenceAmber = SemanticAmber
val ErrorRed = SemanticError
val ErrorContainerLight = TelegramRedContainerLight
val ErrorContainerDark = IosRedContainerDark

val DynamicIslandDarkSurface = WarmCharcoalSurface
val DynamicIslandDarkBorder = WarmCharcoalHairline
val AuroraCyan = AccentCoral
val AuroraViolet = Color(0xFF3D3833)

// Warm editorial muted fallback avatar palette (flat earthy tones)
val AvatarToneSlate = Color(0xFF4F4C48)
val AvatarToneSteelBlue = Color(0xFF5D534A)
val AvatarToneSage = Color(0xFF3F5B4F)
val AvatarToneClay = Color(0xFF8C4A39)
val AvatarToneIndigo = Color(0xFF5B4E57)
val AvatarToneTeal = Color(0xFF3B5A5B)

val BadgeSapphire = AccentCoral
val BadgeCoral = AccentCoral
val BadgeEmerald = SemanticSuccess
val BadgeAmber = SemanticAmber
val BadgeCyan = AccentCoral
val BadgeSlateBlue = TelegramIndigo
val BadgeRose = SemanticError

object PulseBrushes {
    val BrandGradient: Brush = SolidColor(AccentCoral)
    val OutgoingBubbleLight: Brush = SolidColor(TelegramOutgoingBubbleLight)
    val OutgoingBubbleDark: Brush = SolidColor(TelegramOutgoingBubbleDark)
    val UnreadBadgeGradient: Brush = SolidColor(AccentCoral)
    val SavedNotesGradientLight: Brush = SolidColor(WarmLightSurface)
    val SavedNotesGradientDark: Brush = SolidColor(WarmCharcoalSurface)
    val SpotlightCardLight: Brush = SolidColor(WarmLightSurface)
    val SpotlightCardDark: Brush = SolidColor(WarmCharcoalSurface)
}

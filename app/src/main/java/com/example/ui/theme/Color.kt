package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =====================================================================
// Sensible Editorial Black & White Monochrome Design System
// Dark:  Bg #0A0A0A, Surface #141414, Elevated #1E1E21, Text #F5F5F5, Muted #A1A1AA
// OLED:  Bg #000000, Surface #000000, Hairline #27272A, Text #FFFFFF, Muted #B8B8B8
// Light: Bg #F7F7F8, Surface #FFFFFF, Elevated #EFEFF1, Text #111111, Muted #66666B
// Bubbles: Calm graphite outgoing bubbles with crisp white ink (no blinding white blocks)
// Accents: Small high-contrast pills/buttons pop in white (dark) or near-black (light)
// =====================================================================
val MonoBlack = Color(0xFF0A0A0A)
val MonoDarkSurface = Color(0xFF141414)
val MonoDarkElevated = Color(0xFF1E1E1E)
val MonoDarkHighest = Color(0xFF2A2A2A)
val MonoWhite = Color(0xFFF5F5F5)
val MonoDarkMuted = Color(0xFFA1A1A1)
val MonoDarkHairline = Color(0xFF262626)
val MonoIncomingDark = Color(0xFF171717)

// Pitch-Black OLED tokens: absolute #000000 backgrounds & surfaces with crisp white contrast
val OledBlack = Color(0xFF000000)
val OledWhite = Color(0xFFFFFFFF)
val OledMuted = Color(0xFFB8B8B8)
val OledHairline = Color(0xFF262626)

val MonoLightBg = Color(0xFFF7F7F7)
val MonoLightSurface = Color(0xFFFFFFFF)
val MonoLightElevated = Color(0xFFEFEFEF)
val MonoLightHighest = Color(0xFFE5E5E5)
val MonoLightText = Color(0xFF111111)
val MonoLightMuted = Color(0xFF666666)
val MonoLightHairline = Color(0xFFE5E5E5)
val MonoIncomingLight = Color(0xFFFFFFFF)

// Compatibility surface names mapped cleanly to sensible Black & White
val ForestObsidianBg = MonoBlack
val ForestObsidianSurface = MonoDarkSurface
val ForestObsidianElevated = MonoDarkElevated
val ForestObsidianHighest = MonoDarkHighest
val ForestIvoryText = MonoWhite
val ForestMistMuted = MonoDarkMuted
val ForestHairlineDark = MonoDarkHairline
val ForestIncomingBubbleDark = MonoIncomingDark

val CoolMistBg = MonoLightBg
val CoolMistSurface = MonoLightSurface
val CoolMistElevated = MonoLightElevated
val CoolMistHighest = MonoLightHighest
val CoolMistText = MonoLightText
val CoolMistMuted = MonoLightMuted
val CoolMistHairline = MonoLightHairline
val CoolMistIncomingBubbleLight = MonoIncomingLight

val WarmCharcoalBg = MonoBlack
val WarmCharcoalSurface = MonoDarkSurface
val WarmCharcoalElevated = MonoDarkElevated
val WarmCharcoalText = MonoWhite
val WarmCharcoalMuted = MonoDarkMuted
val WarmCharcoalHairline = MonoDarkHairline

val WarmLightBg = MonoLightBg
val WarmLightSurface = MonoLightSurface
val WarmLightElevated = MonoLightElevated
val WarmLightText = MonoLightText
val WarmLightMuted = MonoLightMuted
val WarmLightHairline = MonoLightHairline

// Core Monochrome Accent & Semantic Tokens
val MintEmerald = Color(0xFFFFFFFF)
val MintEmeraldDeep = Color(0xFF000000)
val MintEmeraldSoft = Color(0xFFE5E5E5)
val DeepForestTeal = Color(0xFF262626)

val AccentCoral = Color(0xFFFFFFFF)
val AccentCoralDeep = Color(0xFF111111)
val SemanticSuccess = Color(0xFFD4D4D4)
val SemanticError = Color(0xFFA1A1A1)
val SemanticAmber = Color(0xFFE5E5E5)
val SemanticTeal = Color(0xFFC4C4C4)
val SemanticIris = Color(0xFFA1A1A1)

// Primary semantic aliases (outgoing bubbles use refined dark graphite, NOT blinding white)
val UniversPrimary = Color(0xFFFFFFFF)
val UniversPrimaryDeep = Color(0xFF111111)
val UniversOutgoingTopDark = Color(0xFF2E2E2E)
val UniversOutgoingBottomDark = Color(0xFF222222)
val UniversOutgoingTopLight = Color(0xFF242424)
val UniversOutgoingBottomLight = Color(0xFF141414)
val UniversSuccess = Color(0xFFE5E5E5)
val UniversError = Color(0xFFB8B8B8)

@Immutable
enum class UniversAccentTheme(
    val label: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val secondaryAccent: Color,
    val containerLight: Color,
    val onContainerLight: Color,
    val containerDark: Color,
    val onContainerDark: Color,
    val bubbleTopLight: Color,
    val bubbleBottomLight: Color,
    val bubbleTopDark: Color,
    val bubbleBottomDark: Color,
    val incomingLight: Color,
    val incomingDark: Color,
    val onBubbleDark: Color = Color(0xFFFFFFFF),
    val onBubbleLight: Color = Color(0xFFFFFFFF)
) {
    NOIR(
        label = "Noir",
        primaryLight = Color(0xFF111111),
        primaryDark = Color(0xFFFFFFFF),
        secondaryAccent = Color(0xFF737373),
        containerLight = Color(0xFFEFEFEF),
        onContainerLight = Color(0xFF111111),
        containerDark = Color(0xFF222222),
        onContainerDark = Color(0xFFF5F5F5),
        bubbleTopLight = Color(0xFF242424),
        bubbleBottomLight = Color(0xFF121212),
        bubbleTopDark = Color(0xFF2E2E2E),
        bubbleBottomDark = Color(0xFF222222),
        incomingLight = Color(0xFFFFFFFF),
        incomingDark = Color(0xFF171717)
    ),
    GRAPHITE(
        label = "Graphite",
        primaryLight = Color(0xFF262626),
        primaryDark = Color(0xFFE5E5E5),
        secondaryAccent = Color(0xFF737373),
        containerLight = Color(0xFFEAEAEA),
        onContainerLight = Color(0xFF171717),
        containerDark = Color(0xFF262626),
        onContainerDark = Color(0xFFF5F5F5),
        bubbleTopLight = Color(0xFF3A3A3A),
        bubbleBottomLight = Color(0xFF262626),
        bubbleTopDark = Color(0xFF3B3B3B),
        bubbleBottomDark = Color(0xFF2B2B2B),
        incomingLight = Color(0xFFFFFFFF),
        incomingDark = Color(0xFF171717)
    ),
    SLATE(
        label = "Slate",
        primaryLight = Color(0xFF404040),
        primaryDark = Color(0xFFD4D4D4),
        secondaryAccent = Color(0xFF8C8C8C),
        containerLight = Color(0xFFECECEC),
        onContainerLight = Color(0xFF1E1E1E),
        containerDark = Color(0xFF2A2A2A),
        onContainerDark = Color(0xFFF5F5F5),
        bubbleTopLight = Color(0xFF525252),
        bubbleBottomLight = Color(0xFF404040),
        bubbleTopDark = Color(0xFF4D4D4D),
        bubbleBottomDark = Color(0xFF3A3A3A),
        incomingLight = Color(0xFFFFFFFF),
        incomingDark = Color(0xFF171717)
    ),
    SILVER(
        label = "Ash",
        primaryLight = Color(0xFF525252),
        primaryDark = Color(0xFFC4C4C4),
        secondaryAccent = Color(0xFF9A9A9A),
        containerLight = Color(0xFFF2F2F2),
        onContainerLight = Color(0xFF262626),
        containerDark = Color(0xFF2E2E2E),
        onContainerDark = Color(0xFFF5F5F5),
        bubbleTopLight = Color(0xFF6B6B6B),
        bubbleBottomLight = Color(0xFF525252),
        bubbleTopDark = Color(0xFF636363),
        bubbleBottomDark = Color(0xFF4E4E4E),
        incomingLight = Color(0xFFFFFFFF),
        incomingDark = Color(0xFF171717)
    ),
    CHALK(
        label = "Chalk",
        primaryLight = Color(0xFF171717),
        primaryDark = Color(0xFFF5F5F5),
        secondaryAccent = Color(0xFF737373),
        containerLight = Color(0xFFECECEC),
        onContainerLight = Color(0xFF0A0A0A),
        containerDark = Color(0xFF242424),
        onContainerDark = Color(0xFFFFFFFF),
        bubbleTopLight = Color(0xFFEAEAEA),
        bubbleBottomLight = Color(0xFFDDDDDD),
        bubbleTopDark = Color(0xFFE8E8E8),
        bubbleBottomDark = Color(0xFFD6D6D6),
        incomingLight = Color(0xFFFFFFFF),
        incomingDark = Color(0xFF171717),
        onBubbleDark = Color(0xFF111111),
        onBubbleLight = Color(0xFF111111)
    );

    fun primary(isDark: Boolean): Color = if (isDark) primaryDark else primaryLight

    fun onPrimary(isDark: Boolean): Color = if (isDark) Color(0xFF0A0A0A) else Color(0xFFFFFFFF)

    fun outgoingTop(isDark: Boolean): Color = if (isDark) bubbleTopDark else bubbleTopLight

    fun outgoingBottom(isDark: Boolean): Color = if (isDark) bubbleBottomDark else bubbleBottomLight

    fun onOutgoingBubble(isDark: Boolean): Color = if (isDark) onBubbleDark else onBubbleLight

    fun incomingSurface(isDark: Boolean): Color = if (isDark) incomingDark else incomingLight

    fun brandGradient(isDark: Boolean): Brush = Brush.linearGradient(
        colors = listOf(outgoingTop(isDark), outgoingBottom(isDark))
    )

    fun outgoingBubbleBrush(isDark: Boolean): Brush = Brush.linearGradient(
        colors = listOf(outgoingTop(isDark), outgoingBottom(isDark))
    )

    companion object {
        // Legacy aliases kept so existing call sites & stored prefs keep working seamlessly
        val EMERALD: UniversAccentTheme get() = NOIR
        val JADE: UniversAccentTheme get() = GRAPHITE
        val AMBER: UniversAccentTheme get() = SLATE
        val IRIS: UniversAccentTheme get() = SILVER
        val IVORY: UniversAccentTheme get() = CHALK
        val CORAL: UniversAccentTheme get() = NOIR
        val SAGE: UniversAccentTheme get() = GRAPHITE
        val ROSE: UniversAccentTheme get() = SILVER
        val INK: UniversAccentTheme get() = CHALK
        val OCEAN: UniversAccentTheme get() = NOIR

        fun fromKey(key: String?): UniversAccentTheme = when (key?.trim()?.uppercase()) {
            "GRAPHITE", "JADE", "SAGE" -> GRAPHITE
            "SLATE", "AMBER" -> SLATE
            "SILVER", "IRIS", "ROSE" -> SILVER
            "CHALK", "IVORY", "INK" -> CHALK
            else -> NOIR
        }
    }
}

// =====================================================================
// Compatibility aliases remapped strictly to Pure Black & White
// =====================================================================
val TelegramBlue = MonoWhite
val TelegramBlueDeep = MonoBlack
val TelegramBlueBright = Color(0xFFE5E5E5)
val TelegramSteelBlue = Color(0xFF525252)
val TelegramSteelBlueDark = Color(0xFF2B2B2B)

val TelegramIndigo = Color(0xFF8C8C8C)
val TelegramTeal = Color(0xFF9E9E9E)
val TelegramGreen = Color(0xFFD4D4D4)
val TelegramTickGreen = MonoWhite
val TelegramRed = Color(0xFFB3B3B3)
val TelegramOrange = Color(0xFFC4C4C4)
val TelegramPink = Color(0xFF9E9E9E)
val TelegramViolet = Color(0xFF7D7D7D)

val TelegramBlueContainerLight = Color(0xFFEDEDED)
val TelegramOnBlueContainerLight = MonoBlack
val TelegramRedContainerLight = Color(0xFFE8E8E8)
val TelegramOnRedContainerLight = MonoBlack
val TelegramGreenContainerLight = Color(0xFFEDEDED)
val TelegramOnGreenContainerLight = MonoBlack

val TelegramLightBackground = MonoLightBg
val TelegramLightGroupedBackground = MonoLightBg
val TelegramLightCardSurface = MonoLightSurface
val TelegramLightElevatedSurface = MonoLightElevated
val TelegramLightFill = MonoLightElevated
val TelegramLightLabel = MonoBlack
val TelegramLightSecondaryLabel = MonoLightMuted
val TelegramLightDivider = MonoLightHairline

val TelegramOutgoingBubbleLight = UniversOutgoingTopLight
val TelegramOutgoingTextLight = MonoWhite
val TelegramOutgoingSubtleLight = Color(0xCCFFFFFF)
val TelegramIncomingBubbleLight = MonoIncomingLight
val TelegramIncomingTextLight = MonoBlack
val TelegramIncomingSubtleLight = MonoLightMuted

val TelegramDarkBlue = MonoWhite
val TelegramDarkBlueDeep = Color(0xFFCCCCCC)
val TelegramDarkBar = MonoBlack
val TelegramDarkBackground = MonoBlack
val TelegramDarkCardSurface = MonoDarkSurface
val TelegramDarkElevatedSurface = MonoDarkElevated
val TelegramDarkChatCanvas = MonoBlack
val TelegramDarkFill = MonoDarkElevated
val TelegramDarkLabel = MonoWhite
val TelegramDarkSecondaryLabel = MonoDarkMuted
val TelegramDarkDivider = MonoDarkHairline

val TelegramOutgoingBubbleDark = UniversOutgoingTopDark
val TelegramOutgoingTextDark = OledWhite
val TelegramOutgoingSubtleDark = Color(0xB8FFFFFF)
val TelegramIncomingBubbleDark = MonoIncomingDark
val TelegramIncomingTextDark = MonoWhite
val TelegramIncomingSubtleDark = MonoDarkMuted

// Token Aliases (pure black & white across all screens)
val IosBlue = MonoWhite
val IosBlueDeep = MonoBlack
val IosBlueBright = Color(0xFFE0E0E0)
val IosIndigo = Color(0xFF8C8C8C)
val IosTeal = Color(0xFF9E9E9E)
val IosGreen = Color(0xFFD4D4D4)
val IosRed = Color(0xFFB3B3B3)
val IosOrange = Color(0xFFC4C4C4)
val IosPink = Color(0xFF9E9E9E)

val IosBlueContainerLight = TelegramBlueContainerLight
val IosOnBlueContainerLight = TelegramOnBlueContainerLight
val IosRedContainerLight = TelegramRedContainerLight
val IosOnRedContainerLight = TelegramOnRedContainerLight
val IosGreenContainerLight = TelegramGreenContainerLight
val IosOnGreenContainerLight = TelegramOnGreenContainerLight

val IosLightGroupedBackground = MonoLightBg
val IosLightCardSurface = MonoLightSurface
val IosLightBubbleIncoming = MonoIncomingLight
val IosLightFill = MonoLightElevated
val IosLightLabel = MonoBlack
val IosLightSecondaryLabel = MonoLightMuted
val IosLightSeparator = MonoLightHairline
val IosLightHairline = MonoLightHairline

val IosDarkBlue = MonoWhite
val IosDarkBlueDeep = Color(0xFFCCCCCC)
val IosDarkIndigo = Color(0xFF8C8C8C)
val IosDarkTeal = Color(0xFF9E9E9E)
val IosDarkGreen = Color(0xFFD4D4D4)
val IosDarkRed = Color(0xFFB3B3B3)
val IosDarkOrange = Color(0xFFC4C4C4)
val IosDarkPink = Color(0xFF9E9E9E)

val IosBlueContainerDark = Color(0xFF1F1F1F)
val IosOnBlueContainerDark = MonoWhite
val IosRedContainerDark = Color(0xFF262626)
val IosOnRedContainerDark = Color(0xFFE5E5E5)
val IosGreenContainerDark = Color(0xFF1F1F1F)
val IosOnGreenContainerDark = MonoWhite

val IosDarkBackground = MonoBlack
val IosDarkCardSurface = MonoDarkSurface
val IosDarkBubbleIncoming = MonoIncomingDark
val IosDarkFill = MonoDarkElevated
val IosDarkLabel = MonoWhite
val IosDarkSecondaryLabel = MonoDarkMuted
val IosDarkSeparator = MonoDarkHairline
val IosDarkHairline = MonoDarkHairline

val AwayPresenceAmber = Color(0xFF9A9A9A)
val ErrorRed = Color(0xFFB3B3B3)
val ErrorContainerLight = TelegramRedContainerLight
val ErrorContainerDark = IosRedContainerDark

val DynamicIslandDarkSurface = MonoDarkSurface
val DynamicIslandDarkBorder = MonoDarkHairline
val AuroraCyan = MonoWhite
val AuroraViolet = Color(0xFF8C8C8C)

// Monochrome editorial fallback avatar palette
val AvatarToneSlate = Color(0xFF242424)
val AvatarToneSteelBlue = Color(0xFF333333)
val AvatarToneSage = Color(0xFF424242)
val AvatarToneClay = Color(0xFF525252)
val AvatarToneIndigo = Color(0xFF2B2B2B)
val AvatarToneTeal = Color(0xFF3A3A3A)

// Filter & priority badge tokens (monochrome hierarchy)
val BadgeSapphire = MonoWhite
val BadgeCoral = MonoWhite
val BadgeEmerald = MonoWhite
val BadgeAmber = Color(0xFFD9D9D9)
val BadgeCyan = MonoWhite
val BadgeSlateBlue = Color(0xFFA3A3A3)
val BadgeRose = Color(0xFFB3B3B3)

object PulseBrushes {
    val BrandGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFFFFF), Color(0xFFD4D4D4))
    )
    val OutgoingBubbleLight: Brush = Brush.linearGradient(
        colors = listOf(UniversOutgoingTopLight, UniversOutgoingBottomLight)
    )
    val OutgoingBubbleDark: Brush = Brush.linearGradient(
        colors = listOf(UniversOutgoingTopDark, UniversOutgoingBottomDark)
    )
    val UnreadBadgeGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFFFFF), Color(0xFFE0E0E0))
    )
    val SavedNotesGradientLight: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFFFFF), Color(0xFFF2F2F2))
    )
    val SavedNotesGradientDark: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF141414), Color(0xFF0A0A0A))
    )
    val SpotlightCardLight: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFFFFF), Color(0xFFF5F5F5))
    )
    val SpotlightCardDark: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF121212), Color(0xFF0A0A0A))
    )
}

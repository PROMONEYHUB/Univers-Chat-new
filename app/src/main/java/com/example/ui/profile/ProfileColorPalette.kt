package com.example.ui.profile

import androidx.compose.ui.graphics.Color

data class ProfileColorSpec(
    val id: String,
    val label: String,
    val headerLight: Color,
    val headerDark: Color,
    val accentOnLight: Color,
    val accentOnDark: Color
)

object ProfileColorPalette {
    const val DEFAULT_COLOR_ID = "ocean"

    val options: List<ProfileColorSpec> = listOf(
        ProfileColorSpec(
            id = "ocean",
            label = "Obsidian",
            headerLight = Color(0xFF1A1A1A),
            headerDark = Color(0xFF141414),
            accentOnLight = Color(0xFF111111),
            accentOnDark = Color(0xFFF5F5F5)
        ),
        ProfileColorSpec(
            id = "cobalt",
            label = "Carbon",
            headerLight = Color(0xFF242424),
            headerDark = Color(0xFF1C1C1C),
            accentOnLight = Color(0xFF1F1F1F),
            accentOnDark = Color(0xFFEBEBEB)
        ),
        ProfileColorSpec(
            id = "indigo",
            label = "Graphite",
            headerLight = Color(0xFF2E2E2E),
            headerDark = Color(0xFF242424),
            accentOnLight = Color(0xFF292929),
            accentOnDark = Color(0xFFE0E0E0)
        ),
        ProfileColorSpec(
            id = "violet",
            label = "Charcoal",
            headerLight = Color(0xFF383838),
            headerDark = Color(0xFF2B2B2B),
            accentOnLight = Color(0xFF333333),
            accentOnDark = Color(0xFFD6D6D6)
        ),
        ProfileColorSpec(
            id = "plum",
            label = "Iron",
            headerLight = Color(0xFF424242),
            headerDark = Color(0xFF333333),
            accentOnLight = Color(0xFF3D3D3D),
            accentOnDark = Color(0xFFCCCCCC)
        ),
        ProfileColorSpec(
            id = "rose",
            label = "Steel",
            headerLight = Color(0xFF4D4D4D),
            headerDark = Color(0xFF3A3A3A),
            accentOnLight = Color(0xFF454545),
            accentOnDark = Color(0xFFC2C2C2)
        ),
        ProfileColorSpec(
            id = "coral",
            label = "Pewter",
            headerLight = Color(0xFF575757),
            headerDark = Color(0xFF424242),
            accentOnLight = Color(0xFF4F4F4F),
            accentOnDark = Color(0xFFB8B8B8)
        ),
        ProfileColorSpec(
            id = "amber",
            label = "Zinc",
            headerLight = Color(0xFF616161),
            headerDark = Color(0xFF4A4A4A),
            accentOnLight = Color(0xFF575757),
            accentOnDark = Color(0xFFAEAEAE)
        ),
        ProfileColorSpec(
            id = "emerald",
            label = "Nickel",
            headerLight = Color(0xFF6B6B6B),
            headerDark = Color(0xFF525252),
            accentOnLight = Color(0xFF5E5E5E),
            accentOnDark = Color(0xFFA6A6A6)
        ),
        ProfileColorSpec(
            id = "teal",
            label = "Fog",
            headerLight = Color(0xFF757575),
            headerDark = Color(0xFF595959),
            accentOnLight = Color(0xFF666666),
            accentOnDark = Color(0xFF9E9E9E)
        ),
        ProfileColorSpec(
            id = "cyan",
            label = "Silver",
            headerLight = Color(0xFF808080),
            headerDark = Color(0xFF616161),
            accentOnLight = Color(0xFF6E6E6E),
            accentOnDark = Color(0xFFD9D9D9)
        ),
        ProfileColorSpec(
            id = "slate",
            label = "Ash",
            headerLight = Color(0xFF525252),
            headerDark = Color(0xFF2E2E2E),
            accentOnLight = Color(0xFF3F3F3F),
            accentOnDark = Color(0xFFE5E5E5)
        )
    )

    private val byId: Map<String, ProfileColorSpec> = options.associateBy { it.id }

    fun resolve(colorId: String?): ProfileColorSpec {
        return byId[colorId?.lowercase()] ?: options.first()
    }

    fun headerColor(colorId: String?, isDarkTheme: Boolean): Color {
        val spec = resolve(colorId)
        return if (isDarkTheme) spec.headerDark else spec.headerLight
    }

    fun senderNameColor(colorId: String?, isDarkTheme: Boolean): Color {
        val spec = resolve(colorId)
        return if (isDarkTheme) spec.accentOnDark else spec.accentOnLight
    }
}

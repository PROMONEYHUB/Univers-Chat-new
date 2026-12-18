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
            label = "Ocean",
            headerLight = Color(0xFF1F6FEB),
            headerDark = Color(0xFF194B9E),
            accentOnLight = Color(0xFF1355BD),
            accentOnDark = Color(0xFF79B8FF)
        ),
        ProfileColorSpec(
            id = "cobalt",
            label = "Cobalt",
            headerLight = Color(0xFF2855D6),
            headerDark = Color(0xFF1F3E99),
            accentOnLight = Color(0xFF1E44B3),
            accentOnDark = Color(0xFF8AA8FF)
        ),
        ProfileColorSpec(
            id = "indigo",
            label = "Indigo",
            headerLight = Color(0xFF4F46E5),
            headerDark = Color(0xFF3932A8),
            accentOnLight = Color(0xFF4338CA),
            accentOnDark = Color(0xFFA5B4FC)
        ),
        ProfileColorSpec(
            id = "violet",
            label = "Violet",
            headerLight = Color(0xFF7C3AED),
            headerDark = Color(0xFF5628AA),
            accentOnLight = Color(0xFF6D28D9),
            accentOnDark = Color(0xFFC4B5FD)
        ),
        ProfileColorSpec(
            id = "plum",
            label = "Plum",
            headerLight = Color(0xFFA21CAF),
            headerDark = Color(0xFF72147B),
            accentOnLight = Color(0xFF86198F),
            accentOnDark = Color(0xFFF0ABFC)
        ),
        ProfileColorSpec(
            id = "rose",
            label = "Rose",
            headerLight = Color(0xFFE11D48),
            headerDark = Color(0xFF9F1239),
            accentOnLight = Color(0xFFBE123C),
            accentOnDark = Color(0xFFFDA4AF)
        ),
        ProfileColorSpec(
            id = "coral",
            label = "Coral",
            headerLight = Color(0xFFEA580C),
            headerDark = Color(0xFF9A3412),
            accentOnLight = Color(0xFFC2410C),
            accentOnDark = Color(0xFFFDBA74)
        ),
        ProfileColorSpec(
            id = "amber",
            label = "Amber",
            headerLight = Color(0xFFD97706),
            headerDark = Color(0xFF92400E),
            accentOnLight = Color(0xFFB45309),
            accentOnDark = Color(0xFFFCD34D)
        ),
        ProfileColorSpec(
            id = "emerald",
            label = "Emerald",
            headerLight = Color(0xFF059669),
            headerDark = Color(0xFF065F46),
            accentOnLight = Color(0xFF047857),
            accentOnDark = Color(0xFF6EE7B7)
        ),
        ProfileColorSpec(
            id = "teal",
            label = "Teal",
            headerLight = Color(0xFF0D9488),
            headerDark = Color(0xFF115E59),
            accentOnLight = Color(0xFF0F766E),
            accentOnDark = Color(0xFF5EEAD4)
        ),
        ProfileColorSpec(
            id = "cyan",
            label = "Cyan",
            headerLight = Color(0xFF0284C7),
            headerDark = Color(0xFF075985),
            accentOnLight = Color(0xFF0369A1),
            accentOnDark = Color(0xFF7DD3FC)
        ),
        ProfileColorSpec(
            id = "slate",
            label = "Slate",
            headerLight = Color(0xFF475569),
            headerDark = Color(0xFF334155),
            accentOnLight = Color(0xFF334155),
            accentOnDark = Color(0xFFCBD5E1)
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

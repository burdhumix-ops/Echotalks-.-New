package co.znxdnd.echotalk.data.personalization

import androidx.compose.ui.graphics.Color

/**
 * Curated starter theme catalog expanding EchoTalk's custom theme personalization.
 * Every palette is sanitized through [CustomThemeContrastRules.autoFixForWcagAa] so
 * text, card surfaces, primary buttons, and DM bubbles satisfy WCAG AA (>= 4.5:1).
 */
object ThemePresetCatalog {

    val starterPresets: List<CustomTheme> by lazy {
        listOf(
            buildPreset(
                id = "preset_neon_horizon",
                name = "Neon Horizon",
                isDark = true,
                roles = SemanticColorRoles.defaultPalette()
            ),
            buildPreset(
                id = "preset_emerald_coast",
                name = "Emerald Coast",
                isDark = true,
                roles = SemanticColorRoles.defaultPalette().copy(
                    primary = Color(0xFF047857),
                    secondary = Color(0xFF10B981),
                    accent = Color(0xFFF59E0B),
                    mainBackground = Color(0xFF071412),
                    secondaryBackground = Color(0xFF0F2420),
                    cardSurface = Color(0xFF14302B),
                    bordersDividers = Color(0xFF1F4A42),
                    selectionHighlight = Color(0xFF34D399),
                    personalDmBubble = Color(0xFF047857),
                    publicRoomAccent = Color(0xFF34D399)
                )
            ),
            buildPreset(
                id = "preset_sunset_terracotta",
                name = "Sunset Terracotta",
                isDark = true,
                roles = SemanticColorRoles(
                    primary = Color(0xFFC2410C),
                    secondary = Color(0xFFF97316),
                    accent = Color(0xFFFBBF24),
                    mainBackground = Color(0xFF170F0C),
                    secondaryBackground = Color(0xFF241712),
                    cardSurface = Color(0xFF2E1E18),
                    primaryText = Color(0xFFFFF7ED),
                    secondaryText = Color(0xFFFED7AA),
                    bordersDividers = Color(0xFF4A3127),
                    selectionHighlight = Color(0xFFFB923C),
                    personalDmBubble = Color(0xFFC2410C),
                    publicRoomAccent = Color(0xFFFBBF24)
                )
            ),
            buildPreset(
                id = "preset_arctic_quartz",
                name = "Arctic Quartz",
                isDark = false,
                roles = SemanticColorRoles(
                    primary = Color(0xFF1D4ED8),
                    secondary = Color(0xFF0E7490),
                    accent = Color(0xFF0284C7),
                    mainBackground = Color(0xFFF4F8FC),
                    secondaryBackground = Color(0xFFE6EFF7),
                    cardSurface = Color(0xFFFFFFFF),
                    primaryText = Color(0xFF0F172A),
                    secondaryText = Color(0xFF334155),
                    bordersDividers = Color(0xFFCBD5E1),
                    selectionHighlight = Color(0xFF1D4ED8),
                    personalDmBubble = Color(0xFF1D4ED8),
                    publicRoomAccent = Color(0xFF0E7490)
                )
            ),
            buildPreset(
                id = "preset_midnight_matcha",
                name = "Midnight Matcha",
                isDark = true,
                roles = SemanticColorRoles(
                    primary = Color(0xFF4D7C0F),
                    secondary = Color(0xFF84CC16),
                    accent = Color(0xFFEAB308),
                    mainBackground = Color(0xFF0E140E),
                    secondaryBackground = Color(0xFF172117),
                    cardSurface = Color(0xFF1F2D1F),
                    primaryText = Color(0xFFF7FEE7),
                    secondaryText = Color(0xFFD9F99D),
                    bordersDividers = Color(0xFF334833),
                    selectionHighlight = Color(0xFFA3E635),
                    personalDmBubble = Color(0xFF4D7C0F),
                    publicRoomAccent = Color(0xFFA3E635)
                )
            ),
            buildPreset(
                id = "preset_lavender_dusk",
                name = "Lavender Dusk",
                isDark = false,
                roles = SemanticColorRoles(
                    primary = Color(0xFF6D28D9),
                    secondary = Color(0xFF9333EA),
                    accent = Color(0xFFBE185D),
                    mainBackground = Color(0xFFF8F5FC),
                    secondaryBackground = Color(0xFFEDE6F7),
                    cardSurface = Color(0xFFFFFFFF),
                    primaryText = Color(0xFF1E1030),
                    secondaryText = Color(0xFF4A3566),
                    bordersDividers = Color(0xFFD6C7EC),
                    selectionHighlight = Color(0xFF6D28D9),
                    personalDmBubble = Color(0xFF6D28D9),
                    publicRoomAccent = Color(0xFFBE185D)
                )
            )
        )
    }

    fun findById(id: String): CustomTheme? = starterPresets.firstOrNull { it.id == id }

    private fun buildPreset(
        id: String,
        name: String,
        isDark: Boolean,
        roles: SemanticColorRoles
    ): CustomTheme {
        val fixed = CustomThemeContrastRules.autoFixForWcagAa(roles)
        return CustomTheme(
            id = id,
            name = name,
            colors = fixed,
            isBuiltIn = false,
            isDark = isDark
        )
    }
}

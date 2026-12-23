package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.personalization.CustomTheme
import co.znxdnd.echotalk.data.personalization.CustomThemeStore
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.personalization.SemanticColorRoles
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.SPECIAL_ARTWORK_CREDIT
import co.znxdnd.echotalk.data.repository.isVisibleInPicker
import co.znxdnd.echotalk.data.repository.themeCredit
import co.znxdnd.echotalk.ui.theme.ThemeManager
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeGalleryTest {

    @Test
    fun visibleBuiltInThemesHavePreviewColorsAndPreserveArtworkCredits() {
        val visible = AppTheme.entries.filter { it.isVisibleInPicker() }
        assertTrue(visible.size >= 10)
        for (theme in visible) {
            val colors = ThemeManager.getCustomColors(theme)
            val scheme = ThemeManager.getColorScheme(theme)
            assertNotNull(scheme.primary)
            assertNotNull(colors.cardBackground)
        }
        assertEquals(SPECIAL_ARTWORK_CREDIT, AppTheme.SPECIAL_AIKO.themeCredit())
        assertEquals(SPECIAL_ARTWORK_CREDIT, AppTheme.SPECIAL_WEB.themeCredit())
        assertNotNull(ThemeManager.getCustomColors(AppTheme.SPECIAL_AIKO).artworkResId)
        assertNotNull(ThemeManager.getCustomColors(AppTheme.SPECIAL_WEB).artworkResId)
    }

    @Test
    fun extraJsonMergePreservesExistingKeysAndRestoresCustomThemes() {
        val themes = (1..12).map { index ->
            CustomTheme(
                id = "custom_$index",
                name = "Palette $index",
                colors = SemanticColorRoles.defaultPalette(),
                isBuiltIn = false,
                isDark = true
            )
        }
        val existingExtra = JsonObject(
            mapOf("chat_appearance" to JsonPrimitive("keep_me"))
        )
        val merged = CustomThemeStore.mergeIntoExtraJson(
            existing = existingExtra,
            themes = themes,
            activeCustomThemeId = "custom_3"
        )
        assertEquals(JsonPrimitive("keep_me"), merged["chat_appearance"])
        val parsed = CustomThemeStore.fromExtraJson(merged)
        assertNotNull(parsed)
        assertEquals(PersonalizationManager.MAX_CUSTOM_THEMES, parsed!!.themes.size)
        assertEquals("custom_3", parsed.activeCustomThemeId)

        val clearedActive = CustomThemeStore.mergeIntoExtraJson(
            existing = merged,
            themes = themes.take(2),
            activeCustomThemeId = null
        )
        val parsedCleared = CustomThemeStore.fromExtraJson(clearedActive)
        assertNotNull(parsedCleared)
        assertEquals(2, parsedCleared!!.themes.size)
        assertNull(parsedCleared.activeCustomThemeId)
    }
}

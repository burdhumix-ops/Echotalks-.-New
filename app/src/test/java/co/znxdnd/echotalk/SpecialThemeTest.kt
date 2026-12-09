package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.SPECIAL_ARTWORK_CREDIT
import co.znxdnd.echotalk.data.repository.ThemeGroup
import co.znxdnd.echotalk.data.repository.isVisibleInPicker
import co.znxdnd.echotalk.data.repository.pickerReplacement
import co.znxdnd.echotalk.data.repository.themeCredit
import co.znxdnd.echotalk.data.repository.themeGroup
import co.znxdnd.echotalk.ui.theme.MAX_TILT_RAD
import co.znxdnd.echotalk.ui.theme.normalizeTilt
import co.znxdnd.echotalk.ui.theme.smoothTilt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SpecialThemeTest {

    @Test
    fun `aurora pulse is in the live group`() {
        assertEquals(ThemeGroup.LIVE, AppTheme.AURORA_PULSE.themeGroup())
    }

    @Test
    fun `artwork themes are in the special group`() {
        assertEquals(ThemeGroup.SPECIAL, AppTheme.SPECIAL_AIKO.themeGroup())
        assertEquals(ThemeGroup.SPECIAL, AppTheme.SPECIAL_WEB.themeGroup())
    }

    @Test
    fun `other themes are in the themes group`() {
        assertEquals(ThemeGroup.THEME, AppTheme.IOS_GLASS.themeGroup())
        assertEquals(ThemeGroup.THEME, AppTheme.AURORA_BLOOM.themeGroup())
    }

    @Test
    fun `artwork themes are named Aiko and Ichiro`() {
        assertEquals("Aiko", AppTheme.SPECIAL_AIKO.displayName)
        assertEquals("Ichiro", AppTheme.SPECIAL_WEB.displayName)
    }

    @Test
    fun `artwork themes carry the credit and other themes do not`() {
        assertEquals("Artwork by Suseth Macías", SPECIAL_ARTWORK_CREDIT)
        assertEquals(SPECIAL_ARTWORK_CREDIT, AppTheme.SPECIAL_AIKO.themeCredit())
        assertEquals(SPECIAL_ARTWORK_CREDIT, AppTheme.SPECIAL_WEB.themeCredit())
        assertNull(AppTheme.AURORA_BLOOM.themeCredit())
    }

    @Test
    fun `every saved theme id still resolves`() {
        listOf(
            "classic", "ios_glass", "warm_sand", "midnight_emerald", "obsidian",
            "velvet_rose_gold", "midnight_slate", "pink_blush", "aurora_bloom",
            "aurora_pulse", "special_aiko", "special_web"
        ).forEach { id ->
            assertNotNull("theme id $id must resolve", AppTheme.entries.find { it.id == id })
        }
    }

    @Test
    fun `classic and midnight slate are hidden and everything else is visible`() {
        assertEquals(false, AppTheme.CLASSIC.isVisibleInPicker())
        assertEquals(false, AppTheme.MIDNIGHT_SLATE.isVisibleInPicker())
        AppTheme.entries
            .filter { it != AppTheme.CLASSIC && it != AppTheme.MIDNIGHT_SLATE }
            .forEach { assertEquals(true, it.isVisibleInPicker()) }
        assertEquals(10, AppTheme.entries.count { it.isVisibleInPicker() })
    }

    @Test
    fun `hidden themes fall back to a visible theme and visible themes stay put`() {
        assertEquals(AppTheme.IOS_GLASS, AppTheme.MIDNIGHT_SLATE.pickerReplacement())
        assertEquals(AppTheme.AURORA_BLOOM, AppTheme.CLASSIC.pickerReplacement())
        AppTheme.entries
            .filter { it.isVisibleInPicker() }
            .forEach { assertEquals(it, it.pickerReplacement()) }
    }

    @Test
    fun `there are exactly three groups and every theme has one`() {
        assertEquals(3, ThemeGroup.entries.size)
        AppTheme.entries.forEach { assertNotNull(it.themeGroup()) }
    }

    @Test
    fun `tilt normalises to the range minus one to one`() {
        assertEquals(0.0, normalizeTilt(0f).toDouble(), 0.0001)
        assertEquals(1.0, normalizeTilt(MAX_TILT_RAD).toDouble(), 0.0001)
        assertEquals(-1.0, normalizeTilt(-10f).toDouble(), 0.0001)
    }

    @Test
    fun `tilt smoothing moves toward the target without jumping`() {
        assertEquals(0.12, smoothTilt(0f, 1f).toDouble(), 0.0001)
        assertEquals(0.0, smoothTilt(0f, 0f).toDouble(), 0.0001)
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.SharedMediaToolRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JumpToDateTest {
    @Test
    fun toIsoBeforeFormatsEpochMillisAsIsoInstant() {
        val iso = SharedMediaToolRules.toIsoBefore(1_735_689_600_000L)
        assertEquals("2025-01-01T00:00:00Z", iso)
    }

    @Test
    fun sharedMediaToolbarExposesDatePickerButton() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileSharedMediaTools.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileSharedMediaTools.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("shared_media_date_btn"))
        assertTrue(src.contains("DatePickerDialog"))
    }
}

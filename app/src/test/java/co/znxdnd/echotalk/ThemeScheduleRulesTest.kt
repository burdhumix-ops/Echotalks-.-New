package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.theme.ThemeScheduleRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeScheduleRulesTest {

    @Test
    fun midnightCrossingWindowSelectsDarkInsideAndLightOutside() {
        val darkStart = ThemeScheduleRules.toMinutes(21, 0) // 21:00
        val lightStart = ThemeScheduleRules.toMinutes(7, 0) // 07:00

        // Inside night window before midnight (22:30) and after midnight (03:15) -> dark
        assertTrue(ThemeScheduleRules.isDarkAt(ThemeScheduleRules.toMinutes(22, 30), darkStart, lightStart))
        assertTrue(ThemeScheduleRules.isDarkAt(ThemeScheduleRules.toMinutes(3, 15), darkStart, lightStart))

        // Outside window (12:00) -> light
        assertFalse(ThemeScheduleRules.isDarkAt(ThemeScheduleRules.toMinutes(12, 0), darkStart, lightStart))
        assertFalse(ThemeScheduleRules.isDarkAt(lightStart, darkStart, lightStart))
    }
}

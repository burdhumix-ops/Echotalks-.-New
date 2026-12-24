package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.NightThemeSchedule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NightThemeTest {
    @Test
    fun switchesDarkModeByScheduleOrSunsetOption() {
        val schedule = NightThemeSchedule(enabled = true, followSunset = false, startHour = 20, endHour = 6)
        assertTrue(schedule.isDarkAt(22))
        assertTrue(schedule.isDarkAt(3))
        assertFalse(schedule.isDarkAt(12))

        val sunset = NightThemeSchedule(enabled = true, followSunset = true)
        assertTrue(sunset.isDarkAt(18, isAfterSunset = true))
        assertFalse(sunset.isDarkAt(10, isAfterSunset = false))
    }
}

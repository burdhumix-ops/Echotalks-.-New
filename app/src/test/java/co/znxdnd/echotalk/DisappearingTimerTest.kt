package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.DisappearingTimerOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisappearingTimerTest {
    @Test
    fun exposesExactServerTimerDurations() {
        assertNull(DisappearingTimerOption.OFF.seconds)
        assertEquals(3600, DisappearingTimerOption.ONE_HOUR.seconds)
        assertEquals(86400, DisappearingTimerOption.ONE_DAY.seconds)
        assertEquals(604800, DisappearingTimerOption.ONE_WEEK.seconds)
        assertEquals(2592000, DisappearingTimerOption.ONE_MONTH.seconds)
    }
}

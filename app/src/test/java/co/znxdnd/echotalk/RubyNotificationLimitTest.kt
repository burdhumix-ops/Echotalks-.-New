package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubyPointsEngine
import co.znxdnd.echotalk.companion.ruby.RubySettings
import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.RubyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RubyNotificationLimitTest {
    @Test
    fun `daily hello respects opt in morning window quiet hours and 1 per day cap`() {
        val defaultOff = RubyState()
        assertFalse(RubyPointsEngine.canSendDailyHello(defaultOff, "2026-12-29", hourOfDay = 9))

        val optedIn = RubyState(settings = RubySettings(dailyHelloNotification = true, quietHoursEnabled = true))
        assertFalse(RubyPointsEngine.canSendDailyHello(optedIn, "2026-12-29", hourOfDay = 23))
        assertFalse(RubyPointsEngine.canSendDailyHello(optedIn, "2026-12-29", hourOfDay = 6))
        assertFalse(RubyPointsEngine.canSendDailyHello(optedIn, "2026-12-29", hourOfDay = 15))
        assertTrue(RubyPointsEngine.canSendDailyHello(optedIn, "2026-12-29", hourOfDay = 9))

        val sent = RubyPointsEngine.markDailyHelloSent(optedIn, "2026-12-29")
        assertFalse(RubyPointsEngine.canSendDailyHello(sent, "2026-12-29", hourOfDay = 10))
        assertTrue(RubyPointsEngine.canSendDailyHello(sent, "2026-12-30", hourOfDay = 9))
    }

    @Test
    fun `daily hello text matches exact privacy safe copy`() {
        assertEquals("Ruby says hello. Tap to say hi.", RubyPointsEngine.buildDailyHelloPayload())
        assertEquals(RubySpec.DAILY_HELLO_TEXT, RubyPointsEngine.buildDailyHelloPayload())
    }
}

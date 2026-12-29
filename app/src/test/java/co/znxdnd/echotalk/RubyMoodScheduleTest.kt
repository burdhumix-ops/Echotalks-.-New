package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubyLogic
import co.znxdnd.echotalk.companion.ruby.RubyMood
import org.junit.Assert.assertEquals
import org.junit.Test

class RubyMoodScheduleTest {
    @Test
    fun `local clock mood schedule covers all 24 hours`() {
        assertEquals(RubyMood.HAPPY, RubyLogic.scheduledMoodForHour(6))
        assertEquals(RubyMood.HAPPY, RubyLogic.scheduledMoodForHour(11))
        assertEquals(RubyMood.CURIOUS, RubyLogic.scheduledMoodForHour(12))
        assertEquals(RubyMood.CURIOUS, RubyLogic.scheduledMoodForHour(17))
        assertEquals(RubyMood.CALM, RubyLogic.scheduledMoodForHour(18))
        assertEquals(RubyMood.CALM, RubyLogic.scheduledMoodForHour(22))
        assertEquals(RubyMood.SLEEPY, RubyLogic.scheduledMoodForHour(23))
        assertEquals(RubyMood.SLEEPY, RubyLogic.scheduledMoodForHour(5))
    }

    @Test
    fun `low energy below 20 forces sleepy mood and recovers by 10 per 30 min`() {
        assertEquals(RubyMood.SLEEPY, RubyLogic.effectiveMood(hourOfDay = 9, energy = 19))
        assertEquals(RubyMood.HAPPY, RubyLogic.effectiveMood(hourOfDay = 9, energy = 20))
        assertEquals(50, RubyLogic.consumeActionEnergy(55))
        assertEquals(70, RubyLogic.recoverEnergyWhileClosed(50, 60L * 60_000L))
        assertEquals(100, RubyLogic.recoverEnergyWhileClosed(95, 120L * 60_000L))
    }
}

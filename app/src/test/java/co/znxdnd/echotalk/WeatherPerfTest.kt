package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.DeviceTier
import co.znxdnd.echotalk.weather.EffectIntensity
import co.znxdnd.echotalk.weather.FrameGovernor
import co.znxdnd.echotalk.weather.ParticleBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherPerfTest {

    @Test
    fun reducedMotionAndBatterySaverThrottleParticleCounts() {
        val normal = ParticleBudget.count(EffectIntensity.NORMAL, batterySaver = false, reduceMotion = false, tier = DeviceTier.MID)
        val saver = ParticleBudget.count(EffectIntensity.NORMAL, batterySaver = true, reduceMotion = false, tier = DeviceTier.MID)
        val reduced = ParticleBudget.count(EffectIntensity.NORMAL, batterySaver = false, reduceMotion = true, tier = DeviceTier.MID)
        assertTrue(saver < normal)
        assertEquals(0, reduced)
        assertEquals(ParticleBudget.REDUCE_MOTION_STATIC_COUNT, ParticleBudget.displayCount(EffectIntensity.NORMAL, false, true, DeviceTier.MID))
    }

    @Test
    fun frameGovernorLowersBudgetWhenFramesAreSlowAndRecoversWhenFast() {
        var latest = 1f
        val governor = FrameGovernor { latest = it }
        repeat(60) { governor.onFrame(30f) }
        assertTrue("Budget should drop under slow frames, got $latest", latest < 1f)
        val dropped = latest
        repeat(60) { governor.onFrame(12f) }
        assertTrue("Budget should recover under fast frames, got $latest", latest > dropped)
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.DeviceTier
import co.znxdnd.echotalk.weather.EffectIntensity
import co.znxdnd.echotalk.weather.ParticleBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceBudgetTest {
    @Test
    fun scalesBudgetByIntensityTierBatterySaverAndReduceMotion() {
        assertEquals(0, ParticleBudget.count(EffectIntensity.HIGH, batterySaver = false, reduceMotion = true, tier = DeviceTier.HIGH))
        val normal = ParticleBudget.count(EffectIntensity.NORMAL, batterySaver = false, reduceMotion = false, tier = DeviceTier.MID)
        val saver = ParticleBudget.count(EffectIntensity.NORMAL, batterySaver = true, reduceMotion = false, tier = DeviceTier.MID)
        assertEquals(90, normal)
        assertEquals(45, saver)
        assertTrue(ParticleBudget.count(EffectIntensity.HIGH, false, false, DeviceTier.HIGH) <= 200)
    }
}

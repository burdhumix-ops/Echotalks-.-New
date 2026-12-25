package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.DeviceTier
import co.znxdnd.echotalk.weather.EffectIntensity
import co.znxdnd.echotalk.weather.ParticleBudget
import co.znxdnd.echotalk.weather.ParticleField
import co.znxdnd.echotalk.weather.WeatherKind
import org.junit.Assert.assertEquals
import org.junit.Test

class ReduceMotionWeatherTest {
    @Test
    fun reduceMotionUsesStaticFrameBudgetAndDeterministicPositions() {
        val count = ParticleBudget.displayCount(EffectIntensity.NORMAL, false, reduceMotion = true, DeviceTier.MID)
        assertEquals(12, ParticleBudget.REDUCE_MOTION_STATIC_COUNT)
        assertEquals(ParticleBudget.REDUCE_MOTION_STATIC_COUNT, count)
        val fieldA = ParticleField(WeatherKind.SNOW, count, seed = 42L)
        val fieldB = ParticleField(WeatherKind.SNOW, count, seed = 42L)
        assertEquals(fieldA.particles.first().x, fieldB.particles.first().x, 0.0001f)
    }
}

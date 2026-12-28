package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.ParticleField
import co.znxdnd.echotalk.weather.WeatherKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherSpawnTest {

    @Test
    fun horizontalSpawnIsEvenlyDistributedAcrossBucketsWithoutBursts() {
        val count = 100
        val field = ParticleField(WeatherKind.SNOW, count = count, seed = 99L)
        val buckets = IntArray(10)
        for (p in field.particles) {
            val b = (p.x * 10f).toInt().coerceIn(0, 9)
            buckets[b]++
        }
        for (bucketCount in buckets) {
            assertTrue("Expected even bucket distribution, got $bucketCount", bucketCount in 7..13)
        }
    }

    @Test
    fun particlesSpanAllThreeDepthLayersAndRespawnAfterExiting() {
        val field = ParticleField(WeatherKind.AUTUMN, count = 60, seed = 7L)
        val layers = field.particles.map { it.layer }.toSet()
        assertEquals(setOf(0, 1, 2), layers)
        assertTrue(field.particles.any { it.circularDrift })

        repeat(400) { idx ->
            field.step(dtSec = 0.05f, timeSec = idx * 0.05f)
        }
        assertTrue(field.particles.all { it.x in -0.15f..1.15f && it.y in -0.2f..1.2f })
    }

    @Test
    fun summerMotesDriftUpward() {
        val field = ParticleField(WeatherKind.SUMMER, count = 10, seed = 11L)
        val initialY = field.particles.map { it.y }
        field.step(dtSec = 0.05f, timeSec = 0.05f)
        val movedUp = field.particles.indices.count { field.particles[it].y < initialY[it] }
        assertTrue(movedUp >= 8)
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.WeatherEffectController
import co.znxdnd.echotalk.weather.WeatherKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherQueueTest {
    @Test
    fun enforcesSingleActiveNewerReplacesQueuedCooldownsAndIgnoresHistory() = runTest {
        var now = 10_000L
        val played = mutableListOf<WeatherKind>()
        var stops = 0
        val controller = WeatherEffectController(
            scope = this,
            clock = { now },
            onPlay = { played.add(it) },
            onStop = { stops++ }
        )
        val all = WeatherKind.entries.toSet()

        // History never plays.
        controller.onNewMessage("h1", "\u2744\uFE0F", all, arrivedNow = false)
        runCurrent()
        assertEquals(emptyList<WeatherKind>(), played)

        // First live message plays immediately.
        controller.onNewMessage("m1", "\u2744\uFE0F", all, arrivedNow = true)
        runCurrent()
        assertEquals(listOf(WeatherKind.SNOW), played)

        // Newer queued replaces older queued.
        controller.onNewMessage("m2", "\uD83C\uDF41", all, arrivedNow = true)
        controller.onNewMessage("m3", "\uD83C\uDF27", all, arrivedNow = true)
        assertEquals(WeatherKind.RAIN, controller.pendingKind)

        // Duplicate same kind within type cooldown is ignored.
        controller.onNewMessage("m4", "\u2744\uFE0F", all, arrivedNow = true)
        assertEquals(WeatherKind.RAIN, controller.pendingKind)

        // Advance past effect + fade -> queued RAIN plays next.
        now += 7_500L
        advanceTimeBy(7_500L)
        runCurrent()
        assertEquals(listOf(WeatherKind.SNOW, WeatherKind.RAIN), played)

        // Cancel stops and clears everything.
        controller.cancel()
        assertFalse(controller.isActive)
        assertNull(controller.pendingKind)
        assertEquals(true, stops >= 1)
    }
}

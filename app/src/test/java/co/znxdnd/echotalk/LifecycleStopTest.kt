package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.WeatherEffectController
import co.znxdnd.echotalk.weather.WeatherKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LifecycleStopTest {
    @Test
    fun cancelStopsActiveEffectAndReleasesRunner() = runTest {
        var stopped = false
        val controller = WeatherEffectController(
            scope = this,
            clock = { 10_000L },
            onPlay = {},
            onStop = { stopped = true }
        )
        controller.onNewMessage("1", "\u2744\uFE0F", WeatherKind.entries.toSet(), arrivedNow = true)
        runCurrent()
        assertTrue(controller.isActive)
        controller.cancel()
        assertFalse(controller.isActive)
        assertTrue(stopped)
    }
}

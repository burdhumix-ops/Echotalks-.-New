package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.theme.LiveThemeSpecs
import co.znxdnd.echotalk.ui.theme.liveThemeFrameDelayMs
import co.znxdnd.echotalk.ui.theme.shouldAnimateLiveTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveThemeLifecycleTest {

    @Test
    fun pausesInBackgroundAndOnReducedMotion() {
        assertTrue(shouldAnimateLiveTheme(isStarted = true, reducedMotion = false, isVisible = true))
        assertFalse(shouldAnimateLiveTheme(isStarted = false, reducedMotion = false, isVisible = true))
        assertFalse(shouldAnimateLiveTheme(isStarted = true, reducedMotion = true, isVisible = true))
        assertFalse(shouldAnimateLiveTheme(isStarted = true, reducedMotion = false, isVisible = false))
    }

    @Test
    fun respects30FpsNormalAnd15FpsBatterySaver() {
        assertEquals(30, LiveThemeSpecs.NORMAL_FPS)
        assertEquals(15, LiveThemeSpecs.BATTERY_SAVER_FPS)
        assertEquals(33L, liveThemeFrameDelayMs(batterySaver = false))
        assertEquals(66L, liveThemeFrameDelayMs(batterySaver = true))
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.utils.LogRateLimiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LogRateLimitTest {

    @Before
    fun setUp() {
        LogRateLimiter.resetForTesting()
    }

    @Test
    fun emitsFirstLogSuppressesWithinFiveSecondsAndAllowsAfterWindow() {
        assertEquals(5_000L, LogRateLimiter.DEFAULT_MIN_INTERVAL_MS)

        assertTrue(LogRateLimiter.shouldLog("companion_step_frame_error", nowMs = 1_000L))
        assertFalse(LogRateLimiter.shouldLog("companion_step_frame_error", nowMs = 1_500L))
        assertFalse(LogRateLimiter.shouldLog("companion_step_frame_error", nowMs = 5_999L))
        assertTrue(LogRateLimiter.shouldLog("companion_step_frame_error", nowMs = 6_000L))
        assertFalse(LogRateLimiter.shouldLog("companion_step_frame_error", nowMs = 8_000L))
    }

    @Test
    fun isolatesDistinctLogKeysAndSupportsReset() {
        assertTrue(LogRateLimiter.shouldLog("key_a", nowMs = 1_000L))
        assertTrue(LogRateLimiter.shouldLog("key_b", nowMs = 1_000L))
        assertFalse(LogRateLimiter.shouldLog("key_a", nowMs = 2_000L))

        LogRateLimiter.resetForTesting()
        assertTrue(LogRateLimiter.shouldLog("key_a", nowMs = 2_000L))
    }
}

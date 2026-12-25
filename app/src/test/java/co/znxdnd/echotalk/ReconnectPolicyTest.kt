package co.znxdnd.echotalk

import co.znxdnd.echotalk.core.network.ReconnectPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReconnectPolicyTest {

    @Test
    fun exponentialBackoffScalesWithJitterAndCapsAt30Seconds() {
        val policy = ReconnectPolicy(baseDelayMs = 1_000L, maxDelayMs = 30_000L, jitterRatio = 0.2)

        assertEquals(1_000L, policy.nextDelayMs(attempt = 0, randomUnit = 0.5))
        assertEquals(2_000L, policy.nextDelayMs(attempt = 1, randomUnit = 0.5))
        assertEquals(4_000L, policy.nextDelayMs(attempt = 2, randomUnit = 0.5))
        assertEquals(8_000L, policy.nextDelayMs(attempt = 3, randomUnit = 0.5))
        assertEquals(16_000L, policy.nextDelayMs(attempt = 4, randomUnit = 0.5))
        assertEquals(30_000L, policy.nextDelayMs(attempt = 5, randomUnit = 0.5))
        assertEquals(30_000L, policy.nextDelayMs(attempt = 9, randomUnit = 1.0))
    }

    @Test
    fun failureIncrementsAttemptAndResetRestoresInitialDelay() {
        val policy = ReconnectPolicy()
        assertEquals(0, policy.currentAttempt())
        policy.recordFailureAndComputeDelay(0.5)
        policy.recordFailureAndComputeDelay(0.5)
        assertEquals(2, policy.currentAttempt())

        policy.reset()
        assertEquals(0, policy.currentAttempt())
        assertTrue(policy.shouldPauseReconnect(isOnline = false))
        assertFalse(policy.shouldPauseReconnect(isOnline = true))
    }
}

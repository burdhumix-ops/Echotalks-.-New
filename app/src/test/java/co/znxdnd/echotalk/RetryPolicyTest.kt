package co.znxdnd.echotalk

import co.znxdnd.echotalk.reliability.withRetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RetryPolicyTest {

    @Test
    fun withRetrySucceedsAfterTransientFailuresAndRethrowsCancellation() = runTest {
        var attempts = 0
        val result = withRetry(times = 3, initialDelayMs = 1L) {
            attempts++
            if (attempts < 3) throw IllegalStateException("transient")
            "ok"
        }
        assertEquals("ok", result)
        assertEquals(3, attempts)

        var cancelled = false
        var cancelAttempts = 0
        try {
            withRetry(times = 3, initialDelayMs = 1L) {
                cancelAttempts++
                throw CancellationException("stop")
            }
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertEquals(true, cancelled)
        assertEquals(1, cancelAttempts)
    }
}

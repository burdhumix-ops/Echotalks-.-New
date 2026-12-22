package co.znxdnd.echotalk

import co.znxdnd.echotalk.utils.ErrorRecoveryManager
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryBackoffTest {

    @Test
    fun retriesTransientNetworkFailureUpToThreeTimesAndSucceeds() = runTest {
        var attempts = 0
        val result = ErrorRecoveryManager.executeWithRetry(
            maxAttempts = 4,
            initialDelayMs = 1L,
            maxDelayMs = 8L,
            factor = 2.0,
            operationName = "retry_test"
        ) { attempt ->
            attempts = attempt
            if (attempt < 4) throw IOException("Temporary network blip")
            "ok"
        }

        assertTrue(result.isSuccess)
        assertEquals("ok", result.getOrNull())
        assertEquals(4, attempts)
    }

    @Test(expected = CancellationException::class)
    fun rethrowsCancellationExceptionImmediately() = runTest {
        ErrorRecoveryManager.executeWithRetry(
            maxAttempts = 4,
            initialDelayMs = 1L,
            operationName = "cancel_test"
        ) {
            throw CancellationException("cancelled")
        }
    }
}

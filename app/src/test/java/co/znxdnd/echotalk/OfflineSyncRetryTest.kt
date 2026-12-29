package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.retryWithBackoff
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineSyncRetryTest {
    @Test
    fun retryWithBackoffRecoversFromTransientFailure() = runBlocking {
        var calls = 0
        val result = retryWithBackoff(attempts = 3, initialDelayMs = 1L) {
            calls++
            if (calls < 2) Result.failure(IllegalStateException("temporary")) else Result.success("ok")
        }
        assertTrue(result.isSuccess)
        assertEquals("ok", result.getOrNull())
        assertEquals(2, calls)
    }

    @Test
    fun retryWithBackoffReturnsLastFailureWhenExhausted() = runBlocking {
        var calls = 0
        val result = retryWithBackoff<String>(attempts = 3, initialDelayMs = 1L) {
            calls++
            Result.failure(IllegalStateException("fail-$calls"))
        }
        assertTrue(result.isFailure)
        assertEquals(3, calls)
        assertEquals("fail-3", result.exceptionOrNull()?.message)
    }
}

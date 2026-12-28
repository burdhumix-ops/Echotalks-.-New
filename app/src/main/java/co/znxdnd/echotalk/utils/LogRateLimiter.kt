package co.znxdnd.echotalk.utils

import java.util.concurrent.ConcurrentHashMap

/**
 * Rate-limits repeated log emission per key so frame loops never flood Logcat.
 */
object LogRateLimiter {
    const val DEFAULT_MIN_INTERVAL_MS = 5_000L

    private val lastLoggedByKey = ConcurrentHashMap<String, Long>()

    fun shouldLog(
        key: String,
        nowMs: Long = System.currentTimeMillis(),
        minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS
    ): Boolean {
        val interval = minIntervalMs.coerceAtLeast(0L)
        var allowed = false
        lastLoggedByKey.compute(key) { _, prev ->
            if (prev == null || nowMs - prev >= interval) {
                allowed = true
                nowMs
            } else {
                allowed = false
                prev
            }
        }
        return allowed
    }

    fun resetForTesting() {
        lastLoggedByKey.clear()
    }
}

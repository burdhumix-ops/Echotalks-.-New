package co.znxdnd.echotalk.data.local

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.random.Random

/**
 * Organized retry, backoff, reconnect-debounce, and thread-safe formatting helpers
 * for [OfflineQueueManager] without removing or altering any existing queue APIs.
 */
object OfflineQueuePolicy {
    const val BASE_BACKOFF_MS = 1_000L
    const val MAX_BACKOFF_MS = 32_000L
    const val RECONNECT_FLUSH_DEBOUNCE_MS = 1_500L

    private val threadLocalTimeFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("h:mm a", Locale.getDefault())
    }

    /**
     * Formats an epoch timestamp safely across concurrent IO worker threads.
     */
    fun formatTimestamp(epochMs: Long): String {
        val fmt = threadLocalTimeFormat.get() ?: SimpleDateFormat("h:mm a", Locale.getDefault())
        return fmt.format(Date(epochMs))
    }

    /**
     * Computes exponential backoff with bounded jitter so multiple queued items or
     * devices reconnecting simultaneously do not cause a thundering-herd burst.
     */
    fun computeJitteredBackoffDelayMs(
        retryCount: Int,
        jitterFraction: Float = 0.2f,
        randomUnit: Double = Random.nextDouble()
    ): Long {
        val exponent = retryCount.coerceIn(0, 5)
        val base = min(BASE_BACKOFF_MS * (1L shl exponent), MAX_BACKOFF_MS)
        val clampedJitter = jitterFraction.coerceIn(0f, 0.5f)
        val spread = (base * clampedJitter).toLong()
        val offset = ((randomUnit.coerceIn(0.0, 1.0) * 2.0 - 1.0) * spread).toLong()
        return (base + offset).coerceIn(BASE_BACKOFF_MS, MAX_BACKOFF_MS)
    }

    /**
     * Debounces rapid `onAvailable` network-flap callbacks so reconnect flushes do not storm.
     */
    fun shouldTriggerReconnectFlush(
        nowMs: Long,
        lastFlushTriggerMs: Long,
        debounceMs: Long = RECONNECT_FLUSH_DEBOUNCE_MS
    ): Boolean {
        if (lastFlushTriggerMs <= 0L) return true
        if (nowMs < lastFlushTriggerMs) return true
        return (nowMs - lastFlushTriggerMs) >= debounceMs
    }
}

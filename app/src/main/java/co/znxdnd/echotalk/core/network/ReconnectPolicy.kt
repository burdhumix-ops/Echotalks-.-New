package co.znxdnd.echotalk.core.network

import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Exponential backoff + jitter helper for realtime/socket reconnect loops.
 * Caps retry intervals at [maxDelayMs] and pauses completely while offline.
 */
class ReconnectPolicy(
    val baseDelayMs: Long = 1_000L,
    val maxDelayMs: Long = 30_000L,
    val jitterRatio: Double = 0.2
) {
    @Volatile
    private var attemptCount: Int = 0

    fun currentAttempt(): Int = attemptCount

    fun nextDelayMs(attempt: Int, randomUnit: Double = Random.nextDouble()): Long {
        val safeAttempt = attempt.coerceAtLeast(0).coerceAtMost(10)
        val raw = (baseDelayMs.toDouble() * 2.0.pow(safeAttempt)).roundToLong()
        val capped = min(raw, maxDelayMs)
        val signedJitter = ((randomUnit.coerceIn(0.0, 1.0) * 2.0) - 1.0) * jitterRatio
        val adjusted = (capped * (1.0 + signedJitter)).roundToLong()
        return adjusted.coerceIn(baseDelayMs / 2L, maxDelayMs)
    }

    fun recordFailureAndComputeDelay(randomUnit: Double = Random.nextDouble()): Long {
        val delay = nextDelayMs(attemptCount, randomUnit)
        attemptCount += 1
        return delay
    }

    fun reset() {
        attemptCount = 0
    }

    fun shouldPauseReconnect(isOnline: Boolean): Boolean = !isOnline
}

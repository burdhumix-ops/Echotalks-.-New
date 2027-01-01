package co.znxdnd.echotalk.data.remote

/**
 * Pure JVM-testable guard that prevents duplicate Supabase realtime channel subscriptions
 * for global singleton streams (presence, profiles, friendships) and scoped streams
 * (active room, active direct conversation).
 */
object RealtimeSubscriptionGuard {

    const val MAX_PROFILE_PRESENCE_CACHE_SIZE = 500
    const val MAX_RETRY_ATTEMPTS = 6
    const val BASE_RETRY_DELAY_MS = 1_500L
    const val MAX_RETRY_DELAY_MS = 30_000L

    /**
     * Returns true if a new subscription should be started for a singleton stream.
     * Skips subscribing when a job is already active.
     */
    fun shouldStartSingleton(isJobActive: Boolean): Boolean = !isJobActive

    /**
     * Returns true if a channel needs to be started or restarted because the channel
     * reference is missing, its coroutine died, or its subscription never succeeded.
     */
    fun shouldReconnectChannel(
        hasChannel: Boolean,
        isJobActive: Boolean,
        isSubscribed: Boolean
    ): Boolean = !hasChannel || !isJobActive || !isSubscribed

    /**
     * Returns true if a new scoped subscription should be started for [targetKey].
     * Skips resubscribing when the same [targetKey] is already observed by an active job.
     */
    fun shouldStartScoped(
        currentKey: String?,
        targetKey: String,
        isJobActive: Boolean
    ): Boolean {
        if (targetKey.isBlank()) return false
        if (isJobActive && currentKey == targetKey) return false
        return true
    }

    /**
     * Exponential reconnect delay capped at [MAX_RETRY_DELAY_MS], with optional bounded
     * jitter (`0.0..0.25`) to prevent thundering-herd spikes across many concurrent clients.
     */
    fun computeReconnectDelayMs(attempt: Int, jitterRatio: Double = 0.0): Long {
        val safeAttempt = attempt.coerceIn(0, 5)
        val base = (BASE_RETRY_DELAY_MS * (1L shl safeAttempt)).coerceAtMost(MAX_RETRY_DELAY_MS)
        val clampedJitter = jitterRatio.coerceIn(0.0, 0.25)
        return (base + (base * clampedJitter).toLong()).coerceAtMost(MAX_RETRY_DELAY_MS)
    }

    /**
     * Updates an immutable presence map with LRU-style capping so long-running sessions
     * with thousands of active users cannot grow memory without bound.
     */
    fun <V> putBoundedSnapshot(
        current: Map<String, V>,
        key: String,
        value: V,
        maxSize: Int = MAX_PROFILE_PRESENCE_CACHE_SIZE
    ): Map<String, V> {
        if (maxSize <= 0) return emptyMap()
        val updated = LinkedHashMap<String, V>(minOf(current.size + 1, maxSize + 1))
        updated.putAll(current)
        // Re-insert so updated key moves to the most-recently-used tail.
        updated.remove(key)
        updated[key] = value
        while (updated.size > maxSize) {
            val iterator = updated.entries.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            } else {
                break
            }
        }
        return updated
    }

    /**
     * Normalizes a list of items by preserving unique non-blank keys so Compose lazy lists
     * never encounter duplicate keys or unstable item identities.
     */
    fun <T> hasUniqueKeys(items: List<T>, keySelector: (T) -> String): Boolean {
        val seen = HashSet<String>(items.size)
        for (item in items) {
            val key = keySelector(item)
            if (key.isBlank() || !seen.add(key)) return false
        }
        return true
    }
}

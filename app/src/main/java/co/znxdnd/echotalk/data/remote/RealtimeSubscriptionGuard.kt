package co.znxdnd.echotalk.data.remote

/**
 * Pure JVM-testable guard that prevents duplicate Supabase realtime channel subscriptions
 * for global singleton streams (presence, profiles, friendships) and scoped streams
 * (active room, active direct conversation).
 */
object RealtimeSubscriptionGuard {

    /**
     * Returns true if a new subscription should be started for a singleton stream.
     * Skips subscribing when a job is already active.
     */
    fun shouldStartSingleton(isJobActive: Boolean): Boolean = !isJobActive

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

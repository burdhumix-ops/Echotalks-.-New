package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.User
import kotlinx.coroutines.delay

/** Bounded image decode targets for Profile V2 (Sections 9.2 & 13.3). */
object ProfileImageSizes {
    val AVATAR_DP: Dp = 96.dp
    val TAB_THUMBNAIL_DP: Dp = 120.dp
    const val BANNER_WIDTH_RATIO: Float = 0.5f
    const val BACKDROP_DIVISOR: Int = 8
}

/** Cached profile snapshot for two-phase load: cache renders first frame (<100 ms), then network refreshes (13.1). */
data class ProfileCachedSnapshot(
    val user: User,
    val tracks: List<ProfileTrack> = emptyList(),
    val tabSettings: ProfileTabSettings = ProfileTabSettings(),
    val cachedAtMs: Long = System.currentTimeMillis()
)

/** Five-minute in-memory profile cache cleared after edits (Sections 13.1 & 13.9). */
class ProfileSnapshotCache(
    private val ttlMs: Long = ProfileTabSpecs.CACHE_TTL_MS,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val snapshots = mutableMapOf<String, ProfileCachedSnapshot>()

    fun put(userId: String, snapshot: ProfileCachedSnapshot) {
        if (userId.isBlank()) return
        snapshots[userId] = snapshot.copy(cachedAtMs = clockMs())
    }

    fun getValid(userId: String): ProfileCachedSnapshot? {
        if (userId.isBlank()) return null
        val entry = snapshots[userId] ?: return null
        return if ((clockMs() - entry.cachedAtMs) <= ttlMs) entry else null
    }

    /** Returns stale entry if offline so cached profile stays visible with "Offline" badge (13.11). */
    fun getStaleIfOffline(userId: String): ProfileCachedSnapshot? =
        if (userId.isBlank()) null else snapshots[userId]

    fun invalidate(userId: String) {
        snapshots.remove(userId)
    }

    fun clear() {
        snapshots.clear()
    }

    companion object {
        val shared = ProfileSnapshotCache()
    }
}

/** Retries transient network failures with exponential back-off (Section 13.9). */
suspend fun <T> retryWithBackoff(
    attempts: Int = 3,
    initialDelayMs: Long = 250L,
    factor: Long = 2L,
    block: suspend () -> Result<T>
): Result<T> {
    var currentDelay = initialDelayMs
    var lastResult: Result<T> = Result.failure(IllegalStateException("No attempt executed."))
    repeat(attempts.coerceAtLeast(1)) { idx ->
        lastResult = block()
        if (lastResult.isSuccess || idx == attempts - 1) return lastResult
        delay(currentDelay)
        currentDelay *= factor
    }
    return lastResult
}

/** Warms the signed-in user's own profile cache in the background on app start (Section 13.10). */
suspend fun prefetchOwnProfile(
    user: User,
    cache: ProfileSnapshotCache = ProfileSnapshotCache.shared
) {
    if (user.id.isBlank()) return
    val tracks = fetchProfileTracks(user.id).getOrDefault(emptyList())
    cache.put(
        userId = user.id,
        snapshot = ProfileCachedSnapshot(
            user = user,
            tracks = tracks,
            tabSettings = user.profileTabSettings ?: ProfileTabSettings()
        )
    )
}

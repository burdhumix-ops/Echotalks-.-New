package co.znxdnd.echotalk.premium

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion
import co.znxdnd.echotalk.utils.AppDispatchers
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Composable
fun PremiumBadge(modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (!reduce) {
            scale.animateTo(1.3f, spring(dampingRatio = 0.5f, stiffness = 500f))
            scale.animateTo(1f, spring())
        }
    }
    Icon(
        imageVector = Icons.Default.Star,
        contentDescription = "Premium",
        tint = MaterialTheme.colorScheme.tertiary,
        modifier = modifier
            .size(14.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .testTag("premium_badge_icon")
    )
}

class BadgeCache(private val ttlMs: Long = 10 * 60_000L) {
    private data class Entry(val value: Boolean, val savedAt: Long)
    private val map = mutableMapOf<String, Entry>()

    @Synchronized
    fun get(userId: String, now: Long = System.currentTimeMillis()): Boolean? =
        map[userId]?.takeIf { now - it.savedAt < ttlMs }?.value

    @Synchronized
    fun put(userId: String, value: Boolean, now: Long = System.currentTimeMillis()) {
        map[userId] = Entry(value, now)
    }

    @Synchronized
    fun clear() {
        map.clear()
    }
}

object PremiumBadgeRepository {
    val cache = BadgeCache()

    suspend fun shouldShowBadge(
        userId: String,
        nowMs: Long = System.currentTimeMillis(),
        fetcher: suspend (String) -> Boolean = ::fetchRemote
    ): Boolean {
        if (userId.isBlank()) return false
        cache.get(userId, nowMs)?.let { return it }
        val fetched = runCatching { fetcher(userId) }
        fetched.onFailure { err ->
            Log.w("PremiumBadgeRepository", "Failed to fetch premium badge visibility for $userId", err)
        }
        val result = fetched.getOrNull() ?: return false
        cache.put(userId, result, nowMs)
        return result
    }

    private suspend fun fetchRemote(userId: String): Boolean = withContext(AppDispatchers.io) {
        SupabaseClientProvider.requireClient().postgrest.rpc(
            function = "premium_badge_for",
            parameters = buildJsonObject { put("user_id", userId) }
        ).decodeAs<Boolean>()
    }

    suspend fun updateOwnBadgeVisibility(userId: String, visible: Boolean): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest
                    .from("profiles")
                    .update(buildJsonObject { put("premium_badge_visible", visible) }) {
                        filter { eq("id", userId) }
                    }
                cache.put(userId, visible)
            }
        }
}

/**
 * Lazily checks whether the visible user row should display a Premium badge.
 * Never requests badges for off-screen users.
 */
@Composable
fun LazyPremiumBadge(
    userId: String,
    modifier: Modifier = Modifier
) {
    var show by remember(userId) { mutableStateOf(PremiumBadgeRepository.cache.get(userId) == true) }
    LaunchedEffect(userId) {
        show = PremiumBadgeRepository.shouldShowBadge(userId)
    }
    if (show) {
        PremiumBadge(modifier = modifier)
    }
}

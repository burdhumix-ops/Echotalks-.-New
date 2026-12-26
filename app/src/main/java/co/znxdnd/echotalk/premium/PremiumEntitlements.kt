package co.znxdnd.echotalk.premium

import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.AppDispatchers
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PremiumStatusDto(
    val active: Boolean = false,
    val plan: String? = null,
    @SerialName("ends_at") val endsAt: String? = null
)

@Serializable
data class PremiumLimitsDto(
    val premium: Boolean = false,
    @SerialName("pinned_chats") val pinnedChats: Int = 5,
    val folders: Int = 5,
    @SerialName("custom_themes") val customThemes: Int = 3,
    @SerialName("quick_replies") val quickReplies: Int = 10,
    @SerialName("scheduled_messages") val scheduledMessages: Int = 20,
    val reactions: Int = 6,
    @SerialName("sticker_sets") val stickerSets: Int = 10,
    @SerialName("ai_translations_per_day") val aiTranslationsPerDay: Int = 5
)

@Serializable
data class AiQuotaDto(val cap: Int = 5, val used: Int = 0)

@Serializable
data class Entitlements(
    val status: PremiumStatusDto,
    val limits: PremiumLimitsDto,
    val quota: AiQuotaDto,
    val savedAtMs: Long = 0L
) {
    val isPremium: Boolean get() = status.active
    val aiLeftToday: Int get() = (quota.cap - quota.used).coerceAtLeast(0)

    /**
     * Keeps a cached Premium copy valid while offline until its [PremiumStatusDto.endsAt] timestamp.
     * If [status.endsAt] is blank or unparseable, active status stays valid only if server marked active.
     */
    fun effective(nowMs: Long = System.currentTimeMillis()): Entitlements {
        if (!status.active) return this
        val endStr = status.endsAt ?: return this
        val endMs = runCatching { Instant.parse(endStr).toEpochMilli() }.getOrNull() ?: return this
        return if (nowMs <= endMs) this else FREE
    }

    companion object {
        val FREE = Entitlements(
            status = PremiumStatusDto(),
            limits = PremiumLimitsDto(),
            quota = AiQuotaDto()
        )
        val PREMIUM_DEFAULT_LIMITS = PremiumLimitsDto(
            premium = true,
            pinnedChats = 10,
            folders = 10,
            customThemes = 10,
            quickReplies = 25,
            scheduledMessages = 50,
            reactions = 20,
            stickerSets = 30,
            aiTranslationsPerDay = 100
        )
    }
}

interface PremiumCache {
    fun last(): Entitlements?
    fun save(entitlements: Entitlements)
    fun lastRefreshMs(): Long = 0L
    fun saveLastRefreshMs(timestampMs: Long) {}
}

class InMemoryPremiumCache(initial: Entitlements? = null) : PremiumCache {
    @Volatile private var cached: Entitlements? = initial
    @Volatile private var refreshAt: Long = 0L

    override fun last(): Entitlements? = cached

    override fun save(entitlements: Entitlements) {
        cached = entitlements
    }

    override fun lastRefreshMs(): Long = refreshAt

    override fun saveLastRefreshMs(timestampMs: Long) {
        refreshAt = timestampMs
    }
}

interface PremiumRemoteSource {
    suspend fun fetch(): Entitlements
}

object SupabasePremiumRemoteSource : PremiumRemoteSource {
    override suspend fun fetch(): Entitlements {
        val client = SupabaseClientProvider.requireClient()
        val status = client.postgrest.rpc("premium_status").decodeAs<PremiumStatusDto>()
        val limits = client.postgrest.rpc("premium_limits").decodeAs<PremiumLimitsDto>()
        val quota = client.postgrest.rpc("ai_translation_status").decodeAs<AiQuotaDto>()
        return Entitlements(status = status, limits = limits, quota = quota, savedAtMs = System.currentTimeMillis())
    }
}

class PremiumRepository(
    private val cache: PremiumCache,
    private val remote: PremiumRemoteSource = SupabasePremiumRemoteSource,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val current = MutableStateFlow(resolveCachedOrFree())
    val state: StateFlow<Entitlements> = current

    private fun resolveCachedOrFree(): Entitlements =
        cache.last()?.effective(clock()) ?: Entitlements.FREE

    fun shouldRefresh(nowMs: Long = clock(), force: Boolean = false): Boolean {
        if (force) return true
        val last = cache.lastRefreshMs()
        return last <= 0L || (nowMs - last) >= REFRESH_THROTTLE_MS
    }

    suspend fun refresh(force: Boolean = false): Result<Entitlements> = withContext(AppDispatchers.io) {
        val now = clock()
        if (!shouldRefresh(now, force)) {
            val effective = resolveCachedOrFree()
            current.value = effective
            return@withContext Result.success(effective)
        }
        runCatching {
            val fresh = remote.fetch().copy(savedAtMs = now)
            cache.save(fresh)
            cache.saveLastRefreshMs(now)
            current.value = fresh.effective(now)
            current.value
        }.onFailure {
            current.value = resolveCachedOrFree()
        }
    }

    companion object {
        const val REFRESH_THROTTLE_MS = 6L * 60L * 60L * 1000L

        @Volatile private var instance: PremiumRepository? = null

        fun peek(): PremiumRepository? = instance

        fun getOrInit(cache: PremiumCache): PremiumRepository =
            instance ?: synchronized(this) {
                instance ?: PremiumRepository(cache).also { instance = it }
            }

        internal fun resetForTesting() {
            synchronized(this) {
                instance = null
            }
        }
    }
}

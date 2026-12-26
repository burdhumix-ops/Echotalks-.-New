package co.znxdnd.echotalk.data.media

import android.content.Context
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import co.znxdnd.echotalk.data.experience.DraftRecoveryManager
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PrecacheMetrics(
    val precachedCount: Int = 0,
    val lastSyncTimeMs: Long = 0L,
    val activeDraftsCount: Int = 0
)

/**
 * Coordinates proactive media pre-caching and background draft synchronization
 * to ensure offline resilience and instant image rendering across DMs and Stories.
 */
class MediaPrecacheCoordinator private constructor(
    private val context: Context
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val personalizationManager = PersonalizationManager.getInstance(context)
    private val draftRecoveryManager = DraftRecoveryManager(personalizationManager)

    private val _metrics = MutableStateFlow(PrecacheMetrics())
    val metrics: StateFlow<PrecacheMetrics> = _metrics.asStateFlow()

    private val seenUrls = mutableSetOf<String>()

    /**
     * Pre-warms Coil memory and disk caches for image URLs (avatars, attachments, story thumbnails).
     */
    fun precacheUrls(urls: List<String>) {
        val novelUrls = urls.filter { it.isNotBlank() && !seenUrls.contains(it) }
        if (novelUrls.isEmpty()) return

        scope.launch {
            for (url in novelUrls) {
                seenUrls.add(url)
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
                context.imageLoader.enqueue(request)
            }
            _metrics.value = _metrics.value.copy(
                precachedCount = seenUrls.size
            )
        }
    }

    /**
     * Persists DM draft to local state asynchronously.
     */
    fun syncDmDraft(partnerId: String, text: String) {
        if (partnerId.isBlank()) return
        scope.launch {
            draftRecoveryManager.saveDmDraft(partnerId, text)
            updateDraftMetrics()
        }
    }

    /**
     * Persists Room draft to local state asynchronously.
     */
    fun syncRoomDraft(roomId: String, text: String) {
        if (roomId.isBlank()) return
        scope.launch {
            draftRecoveryManager.saveRoomDraft(roomId, text)
            updateDraftMetrics()
        }
    }

    /**
     * Prunes whitespace-only drafts periodically.
     */
    fun pruneDrafts() {
        scope.launch {
            draftRecoveryManager.pruneStaleDrafts()
            updateDraftMetrics()
        }
    }

    private fun updateDraftMetrics() {
        val config = personalizationManager.config.value
        val totalActive = config.dmDrafts.count { it.value.isNotBlank() } +
            config.roomDrafts.count { it.value.isNotBlank() }
        _metrics.value = _metrics.value.copy(
            lastSyncTimeMs = System.currentTimeMillis(),
            activeDraftsCount = totalActive
        )
    }

    companion object {
        @Volatile
        private var instance: MediaPrecacheCoordinator? = null

        fun getInstance(context: Context): MediaPrecacheCoordinator {
            return instance ?: synchronized(this) {
                instance ?: MediaPrecacheCoordinator(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}

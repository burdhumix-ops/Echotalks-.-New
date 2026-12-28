package co.znxdnd.echotalk.data.discovery

import co.znxdnd.echotalk.data.experience.ExperienceState
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Debounced synchronization of discovery preference fields to public.profiles.
 * Only pushes interests, languages, conversation_styles, discoverable, and
 * share_interests_for_discovery — never email, country, or age.
 * Turning sharing off pushes immediately without waiting for debounce.
 */
object DiscoveryPreferencesSync {
    const val DEBOUNCE_MS = 800L

    private val scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)

    @Volatile
    private var syncJob: Job? = null

    fun scheduleSync(
        state: ExperienceState,
        immediate: Boolean = false
    ) {
        val forceImmediate = immediate || !state.shareInterestsForDiscovery
        syncJob?.cancel()
        syncJob = scope.launch {
            if (!forceImmediate) {
                delay(DEBOUNCE_MS)
            }
            pushNow(state)
        }
    }

    suspend fun pushNow(state: ExperienceState): Result<Unit> {
        val repo = SupabaseSocialRepository.getInstance()
        val interests = if (state.shareInterestsForDiscovery) state.interests.toList().sorted() else emptyList()
        val languages = if (state.shareInterestsForDiscovery) state.languages.toList().sorted() else emptyList()
        val styles = if (state.shareInterestsForDiscovery) state.conversationStyles.toList().sorted() else emptyList()
        return repo.syncDiscoveryPreferences(
            interests = interests,
            languages = languages,
            conversationStyles = styles,
            discoverable = state.discoverable,
            shareInterestsForDiscovery = state.shareInterestsForDiscovery
        )
    }
}

package co.znxdnd.echotalk.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.work.WorkManager
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.data.chat.ChatAppearanceStore
import co.znxdnd.echotalk.data.discover.DiscoverRepository
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceStore
import co.znxdnd.echotalk.data.experience.SavedExperiencesRepository
import co.znxdnd.echotalk.data.languages.LanguageRepository
import co.znxdnd.echotalk.data.local.SettingsDataStore
import co.znxdnd.echotalk.data.local.SyncManager
import co.znxdnd.echotalk.data.notifications.NotificationLocalSettings
import co.znxdnd.echotalk.data.notifications.NotificationRealtime
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.quickreplies.QuickRepliesStore
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.StoriesRepository
import co.znxdnd.echotalk.data.scheduling.ScheduledMessageStore
import co.znxdnd.echotalk.data.search.SearchRepository
import co.znxdnd.echotalk.data.storage.DriveManager
import co.znxdnd.echotalk.data.stories.StoryUploader
import co.znxdnd.echotalk.data.theme.ThemeScheduleStore
import co.znxdnd.echotalk.fcm.NotificationPreferenceRepository
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.security.AppLockManager
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.worker.BackgroundExperienceWorker
import co.znxdnd.echotalk.worker.SyncWorker
import kotlinx.coroutines.withContext

/**
 * Persists the UID of the account that owns cached local stores so cross-account
 * switches (including cold restarts after a token swap) wipe stale previous-user state.
 */
class SessionOwnerStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getActiveOwnerUid(): String? =
        prefs.getString(KEY_ACTIVE_OWNER_UID, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun setActiveOwnerUid(uid: String?) {
        val clean = uid?.trim()?.takeIf { it.isNotEmpty() }
        if (clean == null) {
            prefs.edit().remove(KEY_ACTIVE_OWNER_UID).commit()
        } else {
            prefs.edit().putString(KEY_ACTIVE_OWNER_UID, clean).commit()
        }
    }

    fun clear() {
        prefs.edit().clear().commit()
    }

    companion object {
        private const val PREFS_NAME = "echotalk_session_owner"
        private const val KEY_ACTIVE_OWNER_UID = "active_owner_uid"
    }
}

/**
 * Central coordinator ensuring one account per session and zero cross-account leakage
 * across Room caches, DataStores, SharedPreferences, realtime channels, music playback,
 * notifications, drafts, and companion memory.
 */
object SessionIsolationCoordinator {

    fun isNewAccountSwitch(previousOwnerUid: String?, nextUid: String?): Boolean {
        val prev = previousOwnerUid?.trim().orEmpty()
        val next = nextUid?.trim().orEmpty()
        return prev.isNotEmpty() && next.isNotEmpty() && prev != next
    }

    suspend fun prepareForAccountSession(context: Context, nextUid: String) {
        val cleanNext = nextUid.trim()
        if (cleanNext.isEmpty()) return
        val appContext = context.applicationContext
        val ownerStore = SessionOwnerStore(appContext)
        val previousOwner = ownerStore.getActiveOwnerUid()
        val repoOwner = EchoTalkRepository.getInstance().resolveCanonicalAccountId()?.trim()
        val candidatePrev = listOfNotNull(
            previousOwner?.takeIf { it.isNotBlank() && it != cleanNext },
            repoOwner?.takeIf { it.isNotBlank() && it != cleanNext }
        ).distinct()

        if (candidatePrev.isNotEmpty() || isNewAccountSwitch(previousOwner, cleanNext)) {
            wipePreviousAccountStateSuspend(
                context = appContext,
                previousUids = candidatePrev,
                retainActiveOwnerUid = cleanNext,
                clearRoomData = true
            )
        }
        ownerStore.setActiveOwnerUid(cleanNext)
    }

    suspend fun wipePreviousAccountStateSuspend(
        context: Context,
        previousUids: List<String> = emptyList(),
        retainActiveOwnerUid: String? = null,
        clearRoomData: Boolean = true
    ) = withContext(AppDispatchers.io + kotlinx.coroutines.NonCancellable) {
        val appContext = context.applicationContext

        runCatching {
            val wm = WorkManager.getInstance(appContext)
            wm.cancelUniqueWork(SyncWorker.WORK_NAME)
            wm.cancelUniqueWork(SyncWorker.IMMEDIATE_WORK_NAME)
            wm.cancelUniqueWork(BackgroundExperienceWorker.PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(BackgroundExperienceWorker.IMMEDIATE_WORK_NAME)
        }
        runCatching { ScheduledMessageStore.getInstance(appContext).clearForSessionEnd() }

        clearSyncUserStores(appContext)

        runCatching { SettingsDataStore.getInstance(appContext).clearUserSessionPreferences() }
        runCatching { ChatAppearanceStore.getInstance(appContext).clearForSessionEnd() }
        runCatching { SearchRepository.getInstance().clearRecentSearches(appContext) }
        runCatching { QuickRepliesStore.getInstance(appContext).clearForSessionEnd() }
        runCatching { LanguageRepository.getInstance().clearForSessionEnd(appContext) }
        runCatching { ThemeScheduleStore.getInstance(appContext).clearForSessionEnd() }

        if (clearRoomData) {
            val repo = EchoTalkRepository.getInstance()
            previousUids.distinct().forEach { uid ->
                runCatching { repo.clearSignedInUserLocalDataSuspend(uid) }
            }
            val cleanRetain = retainActiveOwnerUid?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanRetain != null) {
                runCatching { repo.clearOtherOwnersLocalDataSuspend(cleanRetain) }
            }
            runCatching {
                coil.Coil.imageLoader(appContext).diskCache?.clear()
            }
            runCatching {
                appContext.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
            }
        }

        SessionOwnerStore(appContext).setActiveOwnerUid(retainActiveOwnerUid)
    }

    fun clearSyncUserStores(context: Context) {
        val appContext = context.applicationContext
        runCatching { NotificationRealtime.getInstance(appContext).stop() }
        runCatching { NotificationRepository.getInstance().clearSessionState() }
        runCatching { NotificationPreferenceRepository.getInstance(appContext).clearForSessionEnd() }
        runCatching { NotificationLocalSettings.getInstance(appContext).clearForSessionEnd() }
        runCatching { DiscoverRepository.getInstance().clearSessionDeck() }
        runCatching { PresenceRepository.getInstance().clearSessionState() }
        runCatching { MusicPlaybackManager.getInstance().resetForSessionEnd() }
        runCatching { LivingCompanionController.getInstance(appContext).resetSessionMemoryAndContext() }
        runCatching { PersonalizationManager.getInstance(appContext).clearUserSessionDataOnLogoutOrSwitch() }
        runCatching { ExperienceStore.clearForSessionEnd() }
        runCatching { ExperienceSettingsRepository.getInstance(appContext).clearForSessionEnd() }
        runCatching { SavedExperiencesRepository.getInstance(appContext).clearAllMoments() }
        runCatching { StoriesRepository.getInstance(appContext).clearSessionState() }
        runCatching { StoryUploader.clearForSessionEnd(appContext) }
        runCatching { AppLockManager.getInstance(appContext).clearForSessionEnd() }
        runCatching { SyncManager.getInstance(appContext).clearForSessionEnd() }
        runCatching { DriveManager.getInstance(appContext).clearSessionToken() }
        runCatching { coil.Coil.imageLoader(appContext).memoryCache?.clear() }
    }
}

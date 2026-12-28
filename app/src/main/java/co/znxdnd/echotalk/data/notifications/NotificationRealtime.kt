package co.znxdnd.echotalk.data.notifications

import android.content.Context
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Observes realtime INSERT and UPDATE events on `notifications` for the signed-in user.
 * Debounces updates by 500 ms, refreshes unread count and inbox list, and offers eligible
 * incoming items to the in-app banner host. Never creates system notifications.
 */
class NotificationRealtime private constructor(
    private val appContext: Context
) {

    companion object {
        private const val DEBOUNCE_MS = 500L
        private const val FALLBACK_POLL_MS = 60_000L

        @Volatile
        private var instance: NotificationRealtime? = null

        fun getInstance(context: Context): NotificationRealtime =
            instance ?: synchronized(this) {
                instance ?: NotificationRealtime(context.applicationContext).also { instance = it }
            }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repository = NotificationRepository.getInstance()
    private val localSettings = NotificationLocalSettings.getInstance(appContext)

    private val _bannerCandidates = MutableSharedFlow<NotificationRow>(extraBufferCapacity = 16)
    val bannerCandidates: SharedFlow<NotificationRow> = _bannerCandidates.asSharedFlow()

    @Volatile
    private var activeUid: String? = null

    @Volatile
    private var isInForeground: Boolean = true

    private var realtimeJob: Job? = null
    private var realtimeChannel: RealtimeChannel? = null
    private var debounceJob: Job? = null
    private var fallbackPollJob: Job? = null

    @Synchronized
    fun startForSignedInUser(uid: String? = null) {
        val client = SupabaseClientProvider.getClientOrNull() ?: return
        val resolvedUid = uid?.takeIf { it.isNotBlank() }
            ?: runCatching { client.auth.currentUserOrNull()?.id }.getOrNull()
            ?: return

        if (activeUid == resolvedUid && realtimeJob?.isActive == true) {
            return
        }
        stop()
        activeUid = resolvedUid

        scope.launch {
            repository.unreadTotal()
            repository.list(limit = 50)
            repository.getPreferences()
        }

        realtimeJob = scope.launch {
            try {
                val channel = client.realtime.channel("notifications-$resolvedUid")
                realtimeChannel = channel
                val flow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = "notifications"
                    filter("recipient_id", FilterOperator.EQ, resolvedUid)
                }
                launch {
                    flow.collect { action ->
                        when (action) {
                            is PostgresAction.Insert -> {
                                val row = runCatching {
                                    SupabaseClientProvider.json.decodeFromString(
                                        NotificationRow.serializer(),
                                        action.record.toString()
                                    )
                                }.getOrNull()
                                scheduleDebouncedRefresh()
                                if (row != null) {
                                    offerBannerIfEnabled(row)
                                }
                            }
                            is PostgresAction.Update -> {
                                scheduleDebouncedRefresh()
                            }
                            else -> Unit
                        }
                    }
                }
                withTimeoutOrNull(12_000L) {
                    channel.subscribe()
                }
            } catch (_: Exception) {
            }
        }

        startForegroundPollIfNeeded()
    }

    @Synchronized
    fun stop() {
        activeUid = null
        debounceJob?.cancel()
        debounceJob = null
        fallbackPollJob?.cancel()
        fallbackPollJob = null
        realtimeJob?.cancel()
        realtimeJob = null
        val ch = realtimeChannel
        realtimeChannel = null
        if (ch != null) {
            scope.launch {
                withTimeoutOrNull(4_000L) {
                    runCatching { ch.unsubscribe() }
                    runCatching { SupabaseClientProvider.getClientOrNull()?.realtime?.removeChannel(ch) }
                }
            }
        }
    }

    fun onAppForegrounded() {
        isInForeground = true
        if (activeUid != null) {
            scope.launch {
                repository.unreadTotal()
            }
            startForegroundPollIfNeeded()
        }
    }

    fun onAppBackgrounded() {
        isInForeground = false
        fallbackPollJob?.cancel()
        fallbackPollJob = null
    }

    private fun startForegroundPollIfNeeded() {
        fallbackPollJob?.cancel()
        if (activeUid == null || !isInForeground) return
        fallbackPollJob = scope.launch {
            while (isActive && activeUid != null && isInForeground) {
                delay(FALLBACK_POLL_MS)
                if (activeUid != null && isInForeground) {
                    repository.unreadTotal()
                }
            }
        }
    }

    private fun scheduleDebouncedRefresh() {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(DEBOUNCE_MS)
            repository.unreadTotal()
            repository.list(limit = 50)
        }
    }

    private fun offerBannerIfEnabled(row: NotificationRow) {
        if (!row.archivedAt.isNullOrBlank() || !row.isUnread) return
        val category = row.categoryEnum
        if (!NotificationRules.allowsBannerForCategory(category)) return
        val prefs = repository.preferences.value
        val categoryEnabled = prefs.categories[category.key] ?: true
        if (!categoryEnabled) return
        val localBannerOn = localSettings.getCategorySettings(category).banner
        if (!localBannerOn) return
        _bannerCandidates.tryEmit(row)
    }
}

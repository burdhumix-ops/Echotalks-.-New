package co.znxdnd.echotalk.data.notifications

import android.content.Context
import android.util.Log
import co.znxdnd.echotalk.data.remote.RealtimeSubscriptionGuard
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

/**
 * Observes realtime INSERT and UPDATE events on `notifications` for the signed-in user.
 * Debounces updates by 500 ms, refreshes unread count and inbox list, and offers eligible
 * incoming items to the in-app banner host. Never creates system notifications.
 */
class NotificationRealtime private constructor(
    private val appContext: Context
) {

    companion object {
        private const val TAG = "NotificationRealtime"
        private const val DEBOUNCE_MS = 500L
        private const val FALLBACK_POLL_MS = 60_000L

        @Volatile
        private var instance: NotificationRealtime? = null

        fun getInstance(context: Context): NotificationRealtime =
            instance ?: synchronized(this) {
                instance ?: NotificationRealtime(context.applicationContext).also { instance = it }
            }
    }

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + ResilienceGuardian.safeScopeExceptionHandler(TAG)
    )
    private val repository = NotificationRepository.getInstance()
    private val localSettings = NotificationLocalSettings.getInstance(appContext)

    private val _bannerCandidates = MutableSharedFlow<NotificationRow>(extraBufferCapacity = 16)
    val bannerCandidates: SharedFlow<NotificationRow> = _bannerCandidates.asSharedFlow()

    @Volatile
    private var activeUid: String? = null

    @Volatile
    private var isInForeground: Boolean = true

    @Volatile
    private var isSubscribed: Boolean = false

    private var realtimeJob: Job? = null
    @Volatile
    private var realtimeChannel: RealtimeChannel? = null
    private var debounceJob: Job? = null
    private var fallbackPollJob: Job? = null

    @Synchronized
    fun startForSignedInUser(uid: String? = null) {
        val client = SupabaseClientProvider.getClientOrNull() ?: return
        val resolvedUid = uid?.takeIf { it.isNotBlank() }
            ?: runCatching { client.auth.currentUserOrNull()?.id }.getOrNull()
            ?: return

        if (activeUid == resolvedUid && realtimeJob?.isActive == true && isSubscribed) {
            return
        }
        stop()
        activeUid = resolvedUid

        scope.launch {
            repository.unreadTotal()
            repository.list(limit = 50)
            repository.getPreferences()
        }

        val previousChannel = realtimeChannel
        realtimeChannel = null
        realtimeJob = scope.launch {
            cleanupChannelSuspend(previousChannel)
            var attempt = 0
            var hasSubscribedOnce = false
            while (isActive && activeUid == resolvedUid && attempt < RealtimeSubscriptionGuard.MAX_RETRY_ATTEMPTS) {
                var channel: RealtimeChannel? = null
                try {
                    val created = client.realtime.channel("notifications-$resolvedUid")
                    channel = created
                    realtimeChannel = created
                    isSubscribed = false
                    coroutineScope {
                        val flow = created.postgresChangeFlow<PostgresAction>(schema = "public") {
                            table = "notifications"
                            filter("recipient_id", FilterOperator.EQ, resolvedUid)
                        }
                        val collector = launch {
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
                        val subscribed = withTimeoutOrNull(12_000L) {
                            created.subscribe()
                            true
                        } == true
                        if (!subscribed) {
                            collector.cancel()
                            throw IllegalStateException("Notification realtime subscribe timed out")
                        }
                        if (realtimeChannel === created) {
                            isSubscribed = true
                        }
                        if (hasSubscribedOnce) {
                            scheduleDebouncedRefresh()
                        }
                        hasSubscribedOnce = true
                        attempt = 0
                        collector.join()
                    }
                    if (!isActive || activeUid != resolvedUid) break
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.w(TAG, "Notification realtime attempt ${attempt + 1} warning: ${e.message}")
                } finally {
                    val toClean = channel
                    if (realtimeChannel === toClean) {
                        realtimeChannel = null
                        isSubscribed = false
                    }
                    cleanupChannelSuspend(toClean)
                }
                attempt++
                if (isActive && activeUid == resolvedUid && attempt < RealtimeSubscriptionGuard.MAX_RETRY_ATTEMPTS) {
                    val delayMs = RealtimeSubscriptionGuard.computeReconnectDelayMs(
                        attempt = attempt - 1,
                        jitterRatio = Random.nextDouble(0.0, 0.25)
                    )
                    delay(delayMs)
                }
            }
        }

        startForegroundPollIfNeeded()
    }

    @Synchronized
    fun stop() {
        activeUid = null
        isSubscribed = false
        debounceJob?.cancel()
        debounceJob = null
        fallbackPollJob?.cancel()
        fallbackPollJob = null
        realtimeJob?.cancel()
        realtimeJob = null
        val ch = realtimeChannel
        realtimeChannel = null
        cleanupChannelAsync(ch)
    }

    private suspend fun cleanupChannelSuspend(ch: RealtimeChannel?) {
        if (ch == null) return
        withTimeoutOrNull(4_000L) {
            runCatching { ch.unsubscribe() }
            runCatching { SupabaseClientProvider.getClientOrNull()?.realtime?.removeChannel(ch) }
        }
    }

    private fun cleanupChannelAsync(ch: RealtimeChannel?) {
        if (ch == null) return
        scope.launch {
            cleanupChannelSuspend(ch)
        }
    }

    fun onAppForegrounded() {
        isInForeground = true
        val uid = activeUid
        if (uid != null) {
            if (RealtimeSubscriptionGuard.shouldReconnectChannel(
                    hasChannel = realtimeChannel != null,
                    isJobActive = realtimeJob?.isActive == true,
                    isSubscribed = isSubscribed
                )
            ) {
                startForSignedInUser(uid)
            } else {
                scope.launch {
                    repository.unreadTotal()
                }
                startForegroundPollIfNeeded()
            }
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

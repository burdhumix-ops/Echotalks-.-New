package co.znxdnd.echotalk.data.notifications

import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap

class NotificationRepository private constructor() {

    companion object {
        @Volatile
        private var instance: NotificationRepository? = null

        fun getInstance(): NotificationRepository =
            instance ?: synchronized(this) {
                instance ?: NotificationRepository().also { instance = it }
            }

        private fun sanitizeError(err: Throwable?, fallback: String): String {
            val raw = err?.message.orEmpty().trim()
            if (raw.isBlank()) return fallback
            if (raw.contains("http://", ignoreCase = true) ||
                raw.contains("https://", ignoreCase = true) ||
                raw.contains("Bearer", ignoreCase = true) ||
                raw.contains("Authorization", ignoreCase = true) ||
                raw.contains("Headers:", ignoreCase = true)
            ) {
                return fallback
            }
            return raw.lineSequence().firstOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: fallback
        }
    }

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingArchiveJobs = ConcurrentHashMap<String, Job>()

    private val _notifications = MutableStateFlow<List<NotificationRow>>(emptyList())
    val notifications: StateFlow<List<NotificationRow>> = _notifications.asStateFlow()

    private val _unreadTotal = MutableStateFlow(0)
    val unreadTotal: StateFlow<Int> = _unreadTotal.asStateFlow()

    private val _preferences = MutableStateFlow(NotificationPreferencesRow())
    val preferences: StateFlow<NotificationPreferencesRow> = _preferences.asStateFlow()

    private val _muteUntilMillis = MutableStateFlow<Long?>(null)
    val muteUntilMillis: StateFlow<Long?> = _muteUntilMillis.asStateFlow()

    private fun currentUid(): String? {
        val client = SupabaseClientProvider.getClientOrNull() ?: return null
        return runCatching { client.auth.currentUserOrNull()?.id }.getOrNull()
    }

    fun clearSessionState() {
        pendingArchiveJobs.values.forEach { it.cancel() }
        pendingArchiveJobs.clear()
        _notifications.value = emptyList()
        _unreadTotal.value = 0
        _preferences.value = NotificationPreferencesRow()
        _muteUntilMillis.value = null
    }

    suspend fun list(limit: Int = 50, before: String? = null): Result<List<NotificationRow>> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Notifications are offline."))
            currentUid()
                ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

            ResilienceGuardian.executeSupabaseCall("notificationsList", maxTransientRetries = 1) {
                val rows = client.postgrest.rpc(
                    function = "notifications_list",
                    parameters = buildJsonObject {
                        put("p_limit", limit.coerceIn(1, 200))
                        if (before.isNullOrBlank()) {
                            put("p_before", JsonNull)
                        } else {
                            put("p_before", before)
                        }
                    }
                ).decodeList<NotificationRow>()
                val activeRows = rows.filter { it.archivedAt.isNullOrBlank() && it.id !in pendingArchiveJobs.keys }
                if (before.isNullOrBlank()) {
                    _notifications.value = activeRows
                } else {
                    _notifications.update { existing ->
                        (existing + activeRows).distinctBy { it.id }
                    }
                }
                activeRows
            }.recoverCatching { err ->
                throw IllegalStateException(sanitizeError(err, "Could not load notifications."))
            }
        }

    suspend fun unreadTotal(): Result<Int> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Notifications are offline."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("notificationsUnreadTotal", maxTransientRetries = 1) {
            val raw = client.postgrest.rpc(function = "notifications_unread_total")
                .data
                .trim()
                .trim('"')
            val count = raw.toIntOrNull()?.coerceAtLeast(0) ?: 0
            _unreadTotal.value = count
            count
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeError(err, "Could not check unread notifications."))
        }
    }

    suspend fun markRead(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (id.isBlank()) return@withContext Result.success(Unit)
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Notifications are offline."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        val wasUnreadCount = _notifications.value.firstOrNull { it.id == id }
            ?.takeIf { it.isUnread }
            ?.unreadCount
            ?.coerceAtLeast(1)
            ?: 0

        ResilienceGuardian.executeSupabaseCall("notificationsMarkRead", maxTransientRetries = 1) {
            client.postgrest.rpc(
                function = "notifications_mark_read",
                parameters = buildJsonObject {
                    put("p_id", id)
                }
            )
            Unit
        }.onSuccess {
            val nowIso = SupabaseMappers.formatIsoTimestamp(System.currentTimeMillis())
            _notifications.update { list ->
                list.map { item ->
                    if (item.id == id && item.isUnread) {
                        item.copy(readAt = nowIso, unreadCount = 0)
                    } else item
                }
            }
            if (wasUnreadCount > 0) {
                _unreadTotal.update { (it - wasUnreadCount).coerceAtLeast(0) }
            }
            unreadTotal()
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeError(err, "Could not mark notification as read."))
        }
    }

    fun markRequestHandledLocally(id: String, accepted: Boolean) {
        if (id.isBlank()) return
        val nowIso = SupabaseMappers.formatIsoTimestamp(System.currentTimeMillis())
        val resolvedStatus = if (accepted) "friend_accepted" else "friend_declined"
        var wasUnread = 0
        _notifications.update { list ->
            list.map { item ->
                if (item.id == id) {
                    if (item.isUnread) {
                        wasUnread = item.unreadCount.coerceAtLeast(1)
                    }
                    item.copy(
                        readAt = item.readAt ?: nowIso,
                        unreadCount = 0,
                        targetType = resolvedStatus,
                        groupKey = resolvedStatus
                    )
                } else item
            }
        }
        if (wasUnread > 0) {
            _unreadTotal.update { (it - wasUnread).coerceAtLeast(0) }
        }
    }

    suspend fun markAllRead(category: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Notifications are offline."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        val nowIso = SupabaseMappers.formatIsoTimestamp(System.currentTimeMillis())
        _notifications.update { list ->
            list.map { item ->
                if (category == null || item.category == category) {
                    item.copy(readAt = item.readAt ?: nowIso, unreadCount = 0)
                } else item
            }
        }
        if (category == null) {
            _unreadTotal.value = 0
        }

        ResilienceGuardian.executeSupabaseCall("notificationsMarkAllRead", maxTransientRetries = 1) {
            client.postgrest.rpc(
                function = "notifications_mark_all_read",
                parameters = buildJsonObject {
                    if (category.isNullOrBlank()) {
                        put("p_category", JsonNull)
                    } else {
                        put("p_category", category)
                    }
                }
            )
            Unit
        }.onSuccess {
            unreadTotal()
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeError(err, "Could not mark notifications as read."))
        }
    }

    suspend fun archive(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (id.isBlank()) return@withContext Result.success(Unit)
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Notifications are offline."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        val archivedUnread = _notifications.value.firstOrNull { it.id == id }
            ?.takeIf { it.isUnread }
            ?.unreadCount
            ?.coerceAtLeast(1)
            ?: 0

        ResilienceGuardian.executeSupabaseCall("notificationsArchive", maxTransientRetries = 1) {
            client.postgrest.rpc(
                function = "notifications_archive",
                parameters = buildJsonObject {
                    put("p_id", id)
                }
            )
            Unit
        }.onSuccess {
            _notifications.update { list -> list.filterNot { it.id == id } }
            if (archivedUnread > 0) {
                _unreadTotal.update { (it - archivedUnread).coerceAtLeast(0) }
            }
            unreadTotal()
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeError(err, "Could not archive notification."))
        }
    }

    /**
     * Optimistically hides the item while the undo snackbar window is active,
     * committing notifications_archive after delayMs unless cancelPendingArchive is called.
     */
    fun scheduleArchiveWithUndoWindow(
        row: NotificationRow,
        delayMs: Long = 5_200L,
        onError: (String) -> Unit = {}
    ) {
        pendingArchiveJobs.remove(row.id)?.cancel()
        val previousList = _notifications.value
        _notifications.update { list -> list.filterNot { it.id == row.id } }
        if (row.isUnread) {
            _unreadTotal.update { (it - row.unreadCount.coerceAtLeast(1)).coerceAtLeast(0) }
        }
        val job = repoScope.launch {
            delay(delayMs)
            val result = archive(row.id)
            pendingArchiveJobs.remove(row.id)
            if (result.isFailure) {
                _notifications.value = previousList
                unreadTotal()
                onError(result.exceptionOrNull()?.message ?: "Could not archive notification.")
            }
        }
        pendingArchiveJobs[row.id] = job
    }

    fun cancelPendingArchive(row: NotificationRow) {
        pendingArchiveJobs.remove(row.id)?.cancel()
        _notifications.update { current ->
            if (current.any { it.id == row.id }) current else (listOf(row) + current)
                .sortedByDescending { SupabaseMappers.parseIsoMillis(it.updatedAt ?: it.createdAt) ?: 0L }
        }
        if (row.isUnread) {
            _unreadTotal.update { it + row.unreadCount.coerceAtLeast(1) }
        }
    }

    suspend fun getPreferences(): Result<NotificationPreferencesRow> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Notifications are offline."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("notificationPreferencesGet", maxTransientRetries = 1) {
            val row = client.postgrest.rpc(function = "notification_preferences_get")
                .decodeAs<NotificationPreferencesRow>()
            _preferences.value = row
            _muteUntilMillis.value = SupabaseMappers.parseIsoMillis(row.muteUntil)
            row
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeError(err, "Could not load notification preferences."))
        }
    }

    suspend fun savePreferences(
        categories: Map<String, Boolean>,
        quietEnabled: Boolean,
        quietStart: Int,
        quietEnd: Int,
        previewsEnabled: Boolean,
        soundProfile: String,
        vibrationProfile: String,
        digestEnabled: Boolean,
        digestTime: Int
    ): Result<NotificationPreferencesRow> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Notifications are offline."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        val safeStart = quietStart.coerceIn(0, 1439)
        val safeEnd = quietEnd.coerceIn(0, 1439)
        val safeDigestTime = digestTime.coerceIn(0, 1439)
        val safeSound = soundProfile.lowercase().takeIf { it in setOf("soft", "classic", "silent") } ?: "soft"
        val safeVibration = vibrationProfile.lowercase().takeIf { it in setOf("off", "short", "long") } ?: "short"

        ResilienceGuardian.executeSupabaseCall("notificationPreferencesSave", maxTransientRetries = 1) {
            val row = client.postgrest.rpc(
                function = "notification_preferences_save",
                parameters = buildJsonObject {
                    put("p_categories", buildJsonObject {
                        NotificationCategory.entries.forEach { cat ->
                            put(cat.key, categories[cat.key] ?: true)
                        }
                    })
                    put("p_quiet_enabled", quietEnabled)
                    put("p_quiet_start", safeStart)
                    put("p_quiet_end", safeEnd)
                    put("p_previews", previewsEnabled)
                    put("p_sound", safeSound)
                    put("p_vibration", safeVibration)
                    put("p_digest", digestEnabled)
                    put("p_digest_time", safeDigestTime)
                }
            ).decodeAs<NotificationPreferencesRow>()
            _preferences.value = row
            _muteUntilMillis.value = SupabaseMappers.parseIsoMillis(row.muteUntil)
            row
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeError(err, "Could not save notification preferences."))
        }
    }

    suspend fun muteFor(minutes: Int): Result<String?> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Notifications are offline."))
        currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        val safeMinutes = minutes.coerceIn(0, 10080)
        ResilienceGuardian.executeSupabaseCall("notificationMuteFor", maxTransientRetries = 1) {
            val raw = client.postgrest.rpc(
                function = "notification_mute_for",
                parameters = buildJsonObject {
                    put("p_minutes", safeMinutes)
                }
            ).data.trim().trim('"')
            val muteIso = raw.takeIf { it.isNotBlank() && it != "null" }
            val parsedMillis = if (safeMinutes == 0) null else SupabaseMappers.parseIsoMillis(muteIso)
            _muteUntilMillis.value = parsedMillis
            _preferences.update { it.copy(muteUntil = if (safeMinutes == 0) null else muteIso) }
            muteIso
        }.recoverCatching { err ->
            throw IllegalStateException(sanitizeError(err, "Could not update focus mode."))
        }
    }

    /**
     * Writes only the user_preferences columns listed by NotificationRules.preferenceKeysFor(category),
     * skipping categories with empty push keys.
     */
    suspend fun syncPushPreferences(categories: Map<String, Boolean>): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Notifications are offline."))
            val uid = currentUid()
                ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

            val keysToWrite = mutableMapOf<String, Boolean>()
            NotificationCategory.entries.forEach { cat ->
                val prefKeys = NotificationRules.preferenceKeysFor(cat)
                if (prefKeys.isNotEmpty()) {
                    val enabled = categories[cat.key] ?: true
                    prefKeys.forEach { columnKey ->
                        keysToWrite[columnKey] = enabled
                    }
                }
            }
            if (keysToWrite.isEmpty()) return@withContext Result.success(Unit)

            // Keep local EchoSettings aligned for the existing push keys without forcing non-push flags.
            val appRepo = EchoTalkRepository.getInstance()
            val mappedOptions = listOf(
                "dm" to keysToWrite["notify_direct_messages"],
                "msg_req" to keysToWrite["notify_message_requests"],
                "conn_req" to keysToWrite["notify_connection_requests"],
                "incoming_call" to keysToWrite["notify_incoming_calls"],
                "missed_call" to keysToWrite["notify_missed_calls"]
            )
            mappedOptions.forEach { (option, value) ->
                if (value != null) {
                    appRepo.updateNotificationOption(option, value)
                }
            }

            ResilienceGuardian.executeSupabaseCall("syncPushPreferences", maxTransientRetries = 1) {
                client.postgrest.from("user_preferences").update(
                    buildJsonObject {
                        keysToWrite.forEach { (key, value) ->
                            put(key, value)
                        }
                    }
                ) {
                    filter { eq("user_id", uid) }
                }
                Unit
            }.recoverCatching { err ->
                throw IllegalStateException(sanitizeError(err, "Could not update push preferences."))
            }
        }
}

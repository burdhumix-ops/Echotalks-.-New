package co.znxdnd.echotalk.data.scheduling

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumRepository
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.util.UUID
import java.util.concurrent.TimeUnit

private val Context.scheduledMessagesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "echotalk_scheduled_messages",
    scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
)

@Serializable
data class ScheduledMessageEntry(
    val id: String = UUID.randomUUID().toString(),
    val conversationId: String = "",
    val senderName: String = "",
    val text: String = "",
    val sendAtMillis: Long = 0L,
    val failed: Boolean = false,
    val retryCount: Int = 0,
    val errorLabel: String? = null
)

object ScheduledMessageRules {
    const val MAX_SCHEDULED_MESSAGES = 20
    const val MIN_LEAD_TIME_MS = 60_000L

    fun validate(
        text: String,
        sendAtMillis: Long,
        currentCount: Int,
        nowMillis: Long = System.currentTimeMillis(),
        maxAllowed: Int = MAX_SCHEDULED_MESSAGES
    ): String? {
        if (text.trim().isEmpty()) {
            return "Enter a message to schedule."
        }
        if (currentCount >= maxAllowed) {
            return "You can have up to $maxAllowed scheduled messages."
        }
        if (sendAtMillis < nowMillis + MIN_LEAD_TIME_MS) {
            return "Choose a time at least 1 minute from now."
        }
        return null
    }
}

class ScheduledMessageStore private constructor(private val context: Context) {

    private val appContext = context.applicationContext

    companion object {
        private val KEY_ENTRIES = stringPreferencesKey("scheduled_messages_json")

        @Volatile
        private var instance: ScheduledMessageStore? = null

        fun getInstance(context: Context): ScheduledMessageStore =
            instance ?: synchronized(this) {
                instance ?: ScheduledMessageStore(context).also { instance = it }
            }

        internal fun workName(entryId: String): String = "scheduled_dm_$entryId"
    }

    val entriesFlow: Flow<List<ScheduledMessageEntry>> =
        appContext.scheduledMessagesDataStore.data.map { prefs ->
            decodeList(prefs[KEY_ENTRIES])
        }

    fun entriesForConversationFlow(conversationId: String): Flow<List<ScheduledMessageEntry>> =
        entriesFlow.map { list ->
            list.filter { it.conversationId == conversationId }
                .sortedBy { it.sendAtMillis }
        }

    suspend fun getAll(): List<ScheduledMessageEntry> = withContext(AppDispatchers.io) {
        val prefs = runCatching { appContext.scheduledMessagesDataStore.data.first() }.getOrNull()
        decodeList(prefs?.get(KEY_ENTRIES))
    }

    suspend fun getById(id: String): ScheduledMessageEntry? =
        getAll().firstOrNull { it.id == id }

    fun currentLimit(): Int =
        PremiumRepository.peek()?.state?.value?.limits?.scheduledMessages
            ?: Entitlements.FREE.limits.scheduledMessages

    fun premiumLimit(): Int = Entitlements.PREMIUM_DEFAULT_LIMITS.scheduledMessages

    suspend fun schedule(
        conversationId: String,
        senderName: String,
        text: String,
        sendAtMillis: Long,
        maxAllowed: Int = currentLimit()
    ): Result<ScheduledMessageEntry> = withContext(AppDispatchers.io) {
        val now = System.currentTimeMillis()
        val current = getAll()
        val cleanText = text.trim()
        val err = ScheduledMessageRules.validate(cleanText, sendAtMillis, current.size, now, maxAllowed)
        if (err != null) {
            return@withContext Result.failure(IllegalArgumentException(err))
        }
        val entry = ScheduledMessageEntry(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            senderName = senderName.ifBlank { "Member" },
            text = cleanText,
            sendAtMillis = sendAtMillis,
            failed = false,
            retryCount = 0
        )
        saveList(current + entry)
        enqueueWork(entry.id, (sendAtMillis - now).coerceAtLeast(0L))
        Result.success(entry)
    }

    suspend fun markFailedAndMaybeRetry(entryId: String, scheduleRetry: Boolean) = withContext(AppDispatchers.io) {
        val current = getAll()
        val target = current.firstOrNull { it.id == entryId } ?: return@withContext
        val updated = target.copy(
            failed = true,
            retryCount = target.retryCount + 1,
            errorLabel = "Couldn't send"
        )
        saveList(current.map { if (it.id == entryId) updated else it })
        if (scheduleRetry) {
            enqueueWork(entryId, 10L * 60L * 1000L)
        }
    }

    suspend fun remove(entryId: String) = withContext(AppDispatchers.io) {
        val current = getAll()
        saveList(current.filterNot { it.id == entryId })
        runCatching {
            WorkManager.getInstance(appContext).cancelUniqueWork(workName(entryId))
        }
    }

    suspend fun clearForSessionEnd() = withContext(AppDispatchers.io) {
        val current = getAll()
        val wm = runCatching { WorkManager.getInstance(appContext) }.getOrNull()
        current.forEach { entry ->
            runCatching { wm?.cancelUniqueWork(workName(entry.id)) }
        }
        runCatching {
            appContext.scheduledMessagesDataStore.edit { it.clear() }
        }
    }

    private fun enqueueWork(entryId: String, delayMs: Long) {
        val req = OneTimeWorkRequestBuilder<ScheduledMessageWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ScheduledMessageWorker.KEY_ENTRY_ID to entryId))
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            workName(entryId),
            ExistingWorkPolicy.REPLACE,
            req
        )
    }

    private suspend fun saveList(list: List<ScheduledMessageEntry>) {
        appContext.scheduledMessagesDataStore.edit { prefs ->
            prefs[KEY_ENTRIES] = SupabaseClientProvider.json.encodeToString(list)
        }
    }

    private fun decodeList(raw: String?): List<ScheduledMessageEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            SupabaseClientProvider.json.decodeFromString<List<ScheduledMessageEntry>>(raw)
        }.getOrDefault(emptyList())
    }
}

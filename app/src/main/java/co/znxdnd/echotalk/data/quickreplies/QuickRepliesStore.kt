package co.znxdnd.echotalk.data.quickreplies

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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

private val Context.quickRepliesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "echotalk_quick_replies",
    scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
)

@Serializable
data class QuickReplyItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = ""
)

class QuickRepliesStore private constructor(private val context: Context) {

    private val appContext = context.applicationContext

    companion object {
        const val MAX_QUICK_REPLIES = 10
        const val MAX_TEXT_LENGTH = 200
        private val KEY_REPLIES = stringPreferencesKey("quick_replies_json")

        @Volatile
        private var instance: QuickRepliesStore? = null

        fun getInstance(context: Context): QuickRepliesStore =
            instance ?: synchronized(this) {
                instance ?: QuickRepliesStore(context).also { instance = it }
            }
    }

    val repliesFlow: Flow<List<QuickReplyItem>> =
        appContext.quickRepliesDataStore.data.map { prefs ->
            decodeList(prefs[KEY_REPLIES])
        }

    fun currentLimit(): Int =
        PremiumRepository.peek()?.state?.value?.limits?.quickReplies
            ?: Entitlements.FREE.limits.quickReplies

    fun premiumLimit(): Int = Entitlements.PREMIUM_DEFAULT_LIMITS.quickReplies

    suspend fun getAll(): List<QuickReplyItem> = withContext(AppDispatchers.io) {
        val prefs = runCatching { appContext.quickRepliesDataStore.data.first() }.getOrNull()
        decodeList(prefs?.get(KEY_REPLIES))
    }

    suspend fun addReply(
        text: String,
        maxAllowed: Int = currentLimit()
    ): Result<QuickReplyItem> = withContext(AppDispatchers.io) {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > MAX_TEXT_LENGTH) {
            return@withContext Result.failure(IllegalArgumentException("Quick reply must be 1 to $MAX_TEXT_LENGTH characters."))
        }
        val current = getAll()
        if (current.size >= maxAllowed) {
            return@withContext Result.failure(IllegalStateException("LIMIT_REACHED:$maxAllowed"))
        }
        val item = QuickReplyItem(id = UUID.randomUUID().toString(), text = clean)
        saveList(current + item)
        Result.success(item)
    }

    suspend fun updateReply(id: String, text: String): Result<Unit> = withContext(AppDispatchers.io) {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > MAX_TEXT_LENGTH) {
            return@withContext Result.failure(IllegalArgumentException("Quick reply must be 1 to $MAX_TEXT_LENGTH characters."))
        }
        val current = getAll()
        saveList(current.map { if (it.id == id) it.copy(text = clean) else it })
        Result.success(Unit)
    }

    suspend fun deleteReply(id: String) = withContext(AppDispatchers.io) {
        val current = getAll()
        saveList(current.filterNot { it.id == id })
    }

    suspend fun clearForSessionEnd() = withContext(AppDispatchers.io) {
        appContext.quickRepliesDataStore.edit { it.clear() }
    }

    private suspend fun saveList(list: List<QuickReplyItem>) {
        appContext.quickRepliesDataStore.edit { prefs ->
            prefs[KEY_REPLIES] = SupabaseClientProvider.json.encodeToString(list)
        }
    }

    private fun decodeList(raw: String?): List<QuickReplyItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            SupabaseClientProvider.json.decodeFromString<List<QuickReplyItem>>(raw)
        }.getOrDefault(emptyList())
    }
}

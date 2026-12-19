package co.znxdnd.echotalk.data.milestones

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import co.znxdnd.echotalk.data.local.settingsDataStore
import co.znxdnd.echotalk.data.remote.FriendshipDto
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

data class MilestonePreferences(
    val showMilestoneCards: Boolean = true,
    val notifyFriendshipMilestones: Boolean = true
)

@Serializable
data class FriendMemoryNoteDto(
    val id: String = "",
    @SerialName("friend_id") val friendId: String = "",
    @SerialName("note_text") val noteText: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

data class FriendMilestoneSummary(
    val friendId: String,
    val progress: FriendMilestoneProgress,
    val memories: List<FriendMemoryNoteDto>
)

class MilestonesRepository private constructor(private val appContext: Context) {

    private val showCardsKey = booleanPreferencesKey("friendship_milestones_show_cards")
    private val notifyKey = booleanPreferencesKey("friendship_milestones_notify")

    val preferencesFlow: Flow<MilestonePreferences> =
        appContext.settingsDataStore.data.map { prefs ->
            MilestonePreferences(
                showMilestoneCards = prefs[showCardsKey] ?: true,
                notifyFriendshipMilestones = prefs[notifyKey] ?: true
            )
        }

    suspend fun setShowMilestoneCards(enabled: Boolean) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[showCardsKey] = enabled
        }
    }

    suspend fun setNotifyFriendshipMilestones(enabled: Boolean) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[notifyKey] = enabled
        }
    }

    private fun currentUid(): String? =
        SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id

    private fun isUuid(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        return runCatching { UUID.fromString(value.trim()) }.isSuccess
    }

    suspend fun loadFriendMilestone(friendId: String): Result<FriendMilestoneSummary?> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.success(null)
        val uid = currentUid() ?: return@withContext Result.success(null)
        if (!isUuid(friendId)) return@withContext Result.success(null)

        val (userA, userB) = if (uid < friendId) uid to friendId else friendId to uid
        ResilienceGuardian.executeSupabaseCall("loadFriendMilestone", maxTransientRetries = 1) {
            val friendship = client.postgrest.from("friendships")
                .select {
                    filter {
                        eq("user_a", userA)
                        eq("user_b", userB)
                        eq("status", "accepted")
                    }
                    limit(1)
                }
                .decodeSingleOrNull<FriendshipDto>()
                ?: return@executeSupabaseCall null

            val sinceMillis = SupabaseMappers.parseIsoMillis(friendship.updatedAt)
                ?: SupabaseMappers.parseIsoMillis(friendship.createdAt)
                ?: System.currentTimeMillis()

            val memories = runCatching {
                client.postgrest.from("friendship_memories")
                    .select {
                        filter {
                            eq("user_id", uid)
                            eq("friend_id", friendId)
                        }
                        order("created_at", Order.DESCENDING)
                        limit(10)
                    }
                    .decodeList<FriendMemoryNoteDto>()
            }.getOrDefault(emptyList())

            FriendMilestoneSummary(
                friendId = friendId,
                progress = MilestoneMath.computeProgress(sinceMillis),
                memories = memories
            )
        }
    }

    suspend fun addMemoryNote(friendId: String, note: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        val clean = note.trim().take(240)
        if (!isUuid(friendId) || clean.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a short memory note."))
        }

        ResilienceGuardian.executeSupabaseCall("addFriendMemoryNote", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "milestone_add_memory",
                parameters = buildJsonObject {
                    put("p_friend_id", friendId)
                    put("p_note_text", clean)
                }
            )
            Unit
        }
    }

    companion object {
        @Volatile
        private var instance: MilestonesRepository? = null

        fun getInstance(context: Context): MilestonesRepository {
            return instance ?: synchronized(this) {
                instance ?: MilestonesRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}

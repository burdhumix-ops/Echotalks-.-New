package co.znxdnd.echotalk.data.presence

import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class PresenceVisibility(val storedValue: String, val label: String) {
    EVERYONE("everyone", "Everyone"),
    FRIENDS("friends", "Friends"),
    NOBODY("nobody", "Nobody");

    companion object {
        fun fromStored(value: String?): PresenceVisibility =
            entries.firstOrNull { it.storedValue == value } ?: EVERYONE
    }
}

@Serializable
data class PresenceState(
    val status: String = "available",
    val text: String = "",
    val online: Boolean = false,
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    val visibility: String = PresenceVisibility.EVERYONE.storedValue
)

object PresenceRules {
    const val MAX_TEXT_LENGTH = 60
    const val MAX_DURATION_MINUTES = 10080

    val storedStatusValues: List<String> = listOf(
        "available",
        "away",
        "busy",
        "do_not_disturb"
    )

    fun sanitizeCustomText(raw: String): String = raw.trim().take(MAX_TEXT_LENGTH)

    fun isValidStatus(status: String): Boolean = status in storedStatusValues

    fun isValidDuration(minutes: Int?): Boolean = minutes == null || minutes in 1..MAX_DURATION_MINUTES

    fun shouldShowChip(state: PresenceState?): Boolean {
        if (state == null) return false
        return state.visibility != PresenceVisibility.NOBODY.storedValue
    }

    fun statusLabel(status: String, online: Boolean = false): String = when (status) {
        "available" -> if (online) "Online" else "Available"
        "away" -> "Away"
        "busy" -> "Busy"
        "do_not_disturb" -> "Do not disturb"
        else -> "Available"
    }
}

class PresenceRepository private constructor() {

    companion object {
        @Volatile
        private var instance: PresenceRepository? = null

        fun getInstance(): PresenceRepository =
            instance ?: synchronized(this) {
                instance ?: PresenceRepository().also { instance = it }
            }
    }

    private val _myPresence = MutableStateFlow(PresenceState(online = true))
    val myPresence: StateFlow<PresenceState> = _myPresence.asStateFlow()

    fun clearSessionState() {
        _myPresence.value = PresenceState(online = false)
    }

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun presenceSet(
        status: String,
        text: String,
        minutes: Int?,
        visibility: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        if (!PresenceRules.isValidStatus(status)) {
            return@withContext Result.failure(IllegalArgumentException("Choose a valid status."))
        }
        if (!PresenceRules.isValidDuration(minutes)) {
            return@withContext Result.failure(IllegalArgumentException("Choose a valid duration."))
        }
        val cleanText = PresenceRules.sanitizeCustomText(text)
        val cleanVisibility = PresenceVisibility.fromStored(visibility).storedValue

        ResilienceGuardian.executeSupabaseCall("presenceSet", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "presence_set",
                parameters = buildJsonObject {
                    put("p_status", status)
                    put("p_text", cleanText)
                    if (minutes != null) {
                        put("p_minutes", minutes)
                    } else {
                        put("p_minutes", JsonNull)
                    }
                    put("p_visibility", cleanVisibility)
                }
            )
            _myPresence.value = PresenceState(
                status = status,
                text = cleanText,
                online = true,
                visibility = cleanVisibility
            )
            Unit
        }
    }

    suspend fun presenceFor(userId: String): Result<PresenceState?> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        val uid = currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        if (userId.isBlank()) return@withContext Result.success(null)

        ResilienceGuardian.executeSupabaseCall("presenceFor", maxTransientRetries = 1) {
            val result = client.postgrest.rpc(
                function = "presence_for",
                parameters = buildJsonObject {
                    put("p_user", userId)
                }
            )
            val raw = result.data.trim()
            val parsed = if (raw.isBlank() || raw == "null") {
                null
            } else {
                SupabaseClientProvider.json.decodeFromString<PresenceState>(raw)
            }
            if (userId == uid && parsed != null) {
                _myPresence.value = parsed.copy(visibility = _myPresence.value.visibility)
            }
            parsed
        }
    }
}

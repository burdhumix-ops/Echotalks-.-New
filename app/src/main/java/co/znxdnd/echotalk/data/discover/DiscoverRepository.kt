package co.znxdnd.echotalk.data.discover

import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class DiscoverRepository private constructor() {

    @Volatile
    private var cachedDeck: DiscoverDeckResponse? = null

    fun getCachedDeck(): DiscoverDeckResponse? = cachedDeck

    fun clearSessionDeck() {
        cachedDeck = null
    }

    suspend fun getDeck(): Result<DiscoverDeckResponse> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))

        ResilienceGuardian.executeSupabaseCall("discover_get_deck", maxTransientRetries = 1) {
            val response = client.postgrest.rpc(function = "discover_get_deck")
            val raw = response.data.trim()
            val deck = if (raw.isBlank() || raw == "null") {
                DiscoverDeckResponse(enabled = true, reason = "caught_up", cards = emptyList())
            } else {
                try {
                    response.decodeAs<DiscoverDeckResponse>()
                } catch (_: Exception) {
                    SupabaseClientProvider.json.decodeFromString<DiscoverDeckResponse>(raw)
                }
            }
            cachedDeck = deck
            deck
        }.recoverCatching { err ->
            cachedDeck ?: throw err
        }
    }

    suspend fun hide(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))

        ResilienceGuardian.executeSupabaseCall("discover_hide", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "discover_hide",
                parameters = buildJsonObject {
                    put("p_user", userId.trim())
                }
            )
            // Remove from session cached deck if present
            cachedDeck?.let { current ->
                cachedDeck = current.copy(cards = current.cards.filterNot { it.userId == userId.trim() })
            }
            Unit
        }
    }

    suspend fun unhide(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))

        ResilienceGuardian.executeSupabaseCall("discover_unhide", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "discover_unhide",
                parameters = buildJsonObject {
                    put("p_user", userId.trim())
                }
            )
            Unit
        }
    }

    suspend fun hiddenList(): Result<List<DiscoverHiddenPerson>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))

        ResilienceGuardian.executeSupabaseCall("discover_hidden_list", maxTransientRetries = 1) {
            val response = client.postgrest.rpc(function = "discover_hidden_list")
            val raw = response.data.trim()
            if (raw.isBlank() || raw == "null") {
                emptyList()
            } else {
                try {
                    response.decodeList<DiscoverHiddenPerson>()
                } catch (_: Exception) {
                    SupabaseClientProvider.json.decodeFromString<List<DiscoverHiddenPerson>>(raw)
                }
            }
        }
    }

    suspend fun appSettings(): Result<AppSettingsResponse> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))

        ResilienceGuardian.executeSupabaseCall("app_settings_get", maxTransientRetries = 1) {
            val response = client.postgrest.rpc(function = "app_settings_get")
            val raw = response.data.trim()
            if (raw.isBlank() || raw == "null") {
                AppSettingsResponse(discoverEnabled = true)
            } else {
                try {
                    response.decodeAs<AppSettingsResponse>()
                } catch (_: Exception) {
                    SupabaseClientProvider.json.decodeFromString<AppSettingsResponse>(raw)
                }
            }
        }
    }

    suspend fun setDiscoverEnabled(value: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))

        ResilienceGuardian.executeSupabaseCall("admin_set_app_setting", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "admin_set_app_setting",
                parameters = buildJsonObject {
                    put("p_key", "discover_enabled")
                    put("p_value", value)
                }
            )
            Unit
        }
    }

    companion object {
        @Volatile
        private var instance: DiscoverRepository? = null

        fun getInstance(): DiscoverRepository =
            instance ?: synchronized(this) {
                instance ?: DiscoverRepository().also { instance = it }
            }
    }
}

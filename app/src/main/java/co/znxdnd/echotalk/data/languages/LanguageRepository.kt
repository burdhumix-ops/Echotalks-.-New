package co.znxdnd.echotalk.data.languages

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private val Context.languagesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "echotalk_languages",
    scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
)

data class LanguagePartner(
    val userId: String,
    val name: String,
    val avatarUrl: String,
    val theyTeachMe: List<String>,
    val iTeachThem: List<String>,
    val isFriend: Boolean
)

@Serializable
private data class RawLanguagePartnerDto(
    @SerialName("user_id") val userId: String = "",
    val name: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("they_teach_me") val theyTeachMe: JsonElement? = null,
    @SerialName("i_teach_them") val iTeachThem: JsonElement? = null,
    @SerialName("is_friend") val isFriend: Boolean = false
)

class LanguageRepository private constructor() {

    companion object {
        private val KEY_MY_LANGUAGES = stringPreferencesKey("my_languages_json")

        @Volatile
        private var instance: LanguageRepository? = null

        fun getInstance(): LanguageRepository =
            instance ?: synchronized(this) {
                instance ?: LanguageRepository().also { instance = it }
            }
    }

    private val _myLanguages = MutableStateFlow<List<LanguagePreference>>(emptyList())
    val myLanguages: StateFlow<List<LanguagePreference>> = _myLanguages.asStateFlow()

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun loadCachedLanguages(context: Context): List<LanguagePreference> = withContext(AppDispatchers.io) {
        val prefs = runCatching { context.applicationContext.languagesDataStore.data.first() }.getOrNull()
        val raw = prefs?.get(KEY_MY_LANGUAGES)
        val cached = if (!raw.isNullOrBlank()) {
            runCatching { SupabaseClientProvider.json.decodeFromString<List<LanguagePreference>>(raw) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val uid = currentUid()
        if (uid != null && cached.isEmpty()) {
            // Best-effort hydrate from profile_languages table if permitted
            val remote = runCatching {
                SupabaseClientProvider.getClientOrNull()
                    ?.postgrest
                    ?.from("profile_languages")
                    ?.select { filter { eq("user_id", uid) } }
                    ?.decodeList<LanguagePreference>()
            }.getOrNull().orEmpty()
            if (remote.isNotEmpty()) {
                persistCached(context, remote)
                _myLanguages.value = remote
                return@withContext remote
            }
        }
        _myLanguages.value = cached
        cached
    }

    suspend fun setLanguages(context: Context, list: List<LanguagePreference>): Result<Unit> =
        withContext(AppDispatchers.io) {
            val validationError = LanguageRules.validateList(list)
            if (validationError != null) {
                return@withContext Result.failure(IllegalArgumentException(validationError))
            }
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

            val payload = JsonArray(
                list.map { item ->
                    buildJsonObject {
                        put("code", item.code.trim())
                        put("role", item.role)
                        put("level", item.level)
                    }
                }
            )
            ResilienceGuardian.executeSupabaseCall("languageSet", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "language_set",
                    parameters = buildJsonObject {
                        put("p_items", payload)
                    }
                )
                persistCached(context, list)
                _myLanguages.value = list
                Unit
            }
        }

    suspend fun partners(limit: Int = 40): Result<List<LanguagePartner>> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("languagePartners", maxTransientRetries = 1) {
            val rawList = client.postgrest.rpc(
                function = "language_partners",
                parameters = buildJsonObject {
                    put("p_limit", limit)
                }
            ).decodeList<RawLanguagePartnerDto>()
            rawList.map { dto ->
                LanguagePartner(
                    userId = dto.userId,
                    name = dto.name.ifBlank { "Member" },
                    avatarUrl = dto.avatarUrl.orEmpty(),
                    theyTeachMe = parseLanguageCodes(dto.theyTeachMe),
                    iTeachThem = parseLanguageCodes(dto.iTeachThem),
                    isFriend = dto.isFriend
                )
            }
        }
    }

    private suspend fun persistCached(context: Context, list: List<LanguagePreference>) {
        runCatching {
            context.applicationContext.languagesDataStore.edit { prefs ->
                prefs[KEY_MY_LANGUAGES] = SupabaseClientProvider.json.encodeToString(list)
            }
        }
    }

    suspend fun clearForSessionEnd(context: Context) {
        runCatching {
            context.applicationContext.languagesDataStore.edit { it.clear() }
        }
        _myLanguages.value = emptyList()
    }

    private fun parseLanguageCodes(el: JsonElement?): List<String> = when (el) {
        null -> emptyList()
        is JsonArray -> el.mapNotNull { item ->
            when (item) {
                is JsonPrimitive -> item.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                is JsonObject -> item["code"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                else -> null
            }
        }
        is JsonPrimitive -> el.contentOrNull.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        else -> emptyList()
    }
}

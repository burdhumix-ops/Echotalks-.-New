package co.znxdnd.echotalk.ui.components.part6

import android.content.Context
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.weather.WeatherPrefs
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

object CustomizationKeys {
    const val NAV_LAYOUT = "nav_layout"
    const val WEATHER_EFFECTS = "weather_effects"
}

fun mergeExtra(existing: JsonObject, updates: Map<String, JsonElement>): JsonObject =
    JsonObject(existing + updates)

interface LocalKeyValue {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

interface PreferenceSync {
    suspend fun merge(updates: Map<String, JsonElement>): Result<Unit>
    suspend fun pull(): Result<JsonObject?> = Result.success(null)
}

class InMemoryLocalKeyValue : LocalKeyValue {
    private val map = mutableMapOf<String, String>()
    @Synchronized override fun get(key: String): String? = map[key]
    @Synchronized override fun put(key: String, value: String) {
        map[key] = value
    }
}

class SharedPrefsLocalKeyValue(context: Context) : LocalKeyValue {
    private val prefs = context.applicationContext.getSharedPreferences(
        "echotalk_customization_prefs",
        Context.MODE_PRIVATE
    )

    override fun get(key: String): String? = prefs.getString(key, null)

    override fun put(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}

class SupabasePreferenceSync(
    private val userIdProvider: () -> String?
) : PreferenceSync {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun merge(updates: Map<String, JsonElement>): Result<Unit> {
        val userId = userIdProvider()?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("No signed-in user"))
        return runCatching {
            val existing = pull().getOrNull() ?: JsonObject(emptyMap())
            val merged = mergeExtra(existing, updates)
            SupabaseClientProvider.requireClient().postgrest
                .from("user_preferences")
                .upsert(
                    buildJsonObject {
                        put("user_id", userId)
                        put("extra_json", merged)
                    }
                )
        }
    }

    override suspend fun pull(): Result<JsonObject?> {
        val userId = userIdProvider()?.takeIf { it.isNotBlank() }
            ?: return Result.success(null)
        return runCatching {
            val row = SupabaseClientProvider.requireClient().postgrest
                .from("user_preferences")
                .select {
                    filter { eq("user_id", userId) }
                }
                .decodeSingleOrNull<JsonObject>()
            row?.get("extra_json")?.jsonObject
        }
    }
}

@OptIn(FlowPreview::class)
class CustomizationStore(
    private val scope: CoroutineScope,
    private val local: LocalKeyValue,
    private val remote: PreferenceSync
) {
    private val pending = MutableStateFlow<Map<String, JsonElement>>(emptyMap())
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    init {
        scope.launch(AppDispatchers.io) {
            pending.debounce(600L).collect { batch ->
                if (batch.isNotEmpty()) {
                    val result = remote.merge(batch)
                    if (result.isSuccess) {
                        pending.update { current -> current - batch.keys }
                    }
                }
            }
        }
    }

    fun save(key: String, value: JsonElement) {
        local.put(key, value.toString())
        pending.update { it + (key to value) }
    }

    fun load(key: String): String? = local.get(key)

    fun saveNavLayout(layout: NavLayoutPref) {
        save(CustomizationKeys.NAV_LAYOUT, json.encodeToJsonElement(NavLayoutPref.serializer(), layout))
    }

    fun loadNavLayout(): NavLayoutPref? =
        load(CustomizationKeys.NAV_LAYOUT)?.let { raw ->
            runCatching { json.decodeFromString(NavLayoutPref.serializer(), raw) }.getOrNull()
        }

    fun saveWeatherPrefs(prefs: WeatherPrefs) {
        save(CustomizationKeys.WEATHER_EFFECTS, json.encodeToJsonElement(WeatherPrefs.serializer(), prefs))
    }

    fun loadWeatherPrefs(): WeatherPrefs? =
        load(CustomizationKeys.WEATHER_EFFECTS)?.let { raw ->
            runCatching { json.decodeFromString(WeatherPrefs.serializer(), raw) }.getOrNull()
        }

    suspend fun syncFromRemote() {
        val extra = remote.pull().getOrNull() ?: return
        extra[CustomizationKeys.NAV_LAYOUT]?.let { local.put(CustomizationKeys.NAV_LAYOUT, it.toString()) }
        extra[CustomizationKeys.WEATHER_EFFECTS]?.let { local.put(CustomizationKeys.WEATHER_EFFECTS, it.toString()) }
    }

    companion object {
        @Volatile private var instance: CustomizationStore? = null

        fun getInstance(context: Context, userIdProvider: () -> String? = { null }): CustomizationStore =
            instance ?: synchronized(this) {
                instance ?: CustomizationStore(
                    scope = CoroutineScope(SupervisorJob() + AppDispatchers.io),
                    local = SharedPrefsLocalKeyValue(context),
                    remote = SupabasePreferenceSync(userIdProvider)
                ).also { instance = it }
            }

        internal fun resetForTesting() {
            synchronized(this) {
                instance?.scope?.cancel()
                instance = null
            }
        }
    }
}

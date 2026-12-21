package co.znxdnd.echotalk.data.experience

import android.content.Context
import android.content.SharedPreferences
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Loads and saves personal experience feature switches ("Little things").
 * Keeps a local copy so screens open immediately and only sends changed keys.
 * Never logs user ids, names, notes, or private items.
 */
class ExperienceSettingsRepository private constructor(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _toggles = MutableStateFlow(readLocal())
    val toggles: StateFlow<Map<String, Boolean>> = _toggles.asStateFlow()

    fun isEnabled(key: String): Boolean = ExperienceFeatureRules.isEnabled(_toggles.value, key)

    private fun readLocal(): Map<String, Boolean> {
        return ExperienceFeatureRules.allowedKeys.associateWith { key ->
            prefs.getBoolean(key, ExperienceFeatureRules.defaults[key] ?: false)
        }
    }

    private fun writeLocal(values: Map<String, Boolean>) {
        val sanitized = ExperienceFeatureRules.sanitize(values)
        val editor = prefs.edit()
        for ((k, v) in sanitized) editor.putBoolean(k, v)
        editor.apply()
        _toggles.value = sanitized
    }

    fun clearForSessionEnd() {
        prefs.edit().clear().apply()
        _toggles.value = readLocal()
    }

    suspend fun load(): Result<Map<String, Boolean>> = withContext(AppDispatchers.io) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.success(_toggles.value)

        ResilienceGuardian.executeSupabaseCall("experience_settings_get", maxTransientRetries = 1) {
            val raw = client.postgrest.rpc(function = "experience_settings_get").data.trim()
            val parsed = parseTogglesObject(raw)
            writeLocal(parsed)
            _toggles.value
        }
    }

    suspend fun save(changes: Map<String, Boolean>): Result<Map<String, Boolean>> =
        withContext(AppDispatchers.io) {
            val delta = ExperienceFeatureRules.changedKeys(_toggles.value, changes)
            if (delta.isEmpty()) return@withContext Result.success(_toggles.value)

            val previous = _toggles.value
            val optimistic = ExperienceFeatureRules.sanitize(previous + delta)
            writeLocal(optimistic)

            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.success(_toggles.value)

            val params = buildJsonObject {
                put("p_toggles", buildJsonObject {
                    for ((k, v) in delta) put(k, v)
                })
            }

            ResilienceGuardian.executeSupabaseCall("experience_settings_save", maxTransientRetries = 0) {
                val raw = client.postgrest.rpc(
                    function = "experience_settings_save",
                    parameters = params
                ).data.trim()
                val parsed = parseTogglesObject(raw)
                writeLocal(parsed)
                _toggles.value
            }.onFailure {
                // Roll back local cache when the server rejects the change.
                writeLocal(previous)
            }
        }

    private fun parseTogglesObject(raw: String): Map<String, Boolean> {
        if (raw.isBlank() || raw == "null") return _toggles.value
        return try {
            val json = SupabaseClientProvider.json.parseToJsonElement(raw).jsonObject
            extractBooleans(json)
        } catch (_: Exception) {
            _toggles.value
        }
    }

    private fun extractBooleans(obj: JsonObject): Map<String, Boolean> {
        val merged = _toggles.value.toMutableMap()
        for (key in ExperienceFeatureRules.allowedKeys) {
            val boolVal = obj[key]?.jsonPrimitive?.booleanOrNull
            if (boolVal != null) merged[key] = boolVal
        }
        return ExperienceFeatureRules.sanitize(merged)
    }

    companion object {
        private const val PREFS_NAME = "echotalk_little_things_prefs"

        @Volatile
        private var instance: ExperienceSettingsRepository? = null

        fun getInstance(context: Context): ExperienceSettingsRepository =
            instance ?: synchronized(this) {
                instance ?: ExperienceSettingsRepository(context.applicationContext).also { instance = it }
            }
    }
}

package co.znxdnd.echotalk.data.chat

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject

private val Context.chatAppearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "echotalk_chat_appearance",
    scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
)

enum class BubbleStyle(val wire: String, val label: String, val cornerDp: Int) {
    ROUNDED("rounded", "Rounded", 22),
    SOFT("soft", "Soft", 14),
    SHARP("sharp", "Sharp", 6);

    companion object {
        fun fromWire(value: String?): BubbleStyle =
            entries.firstOrNull { it.wire == value } ?: ROUNDED
    }
}

enum class ChatDensity(val wire: String, val label: String, val verticalSpacingDp: Int, val innerPadV: Int) {
    COMFORTABLE("comfortable", "Comfortable", 6, 10),
    COMPACT("compact", "Compact", 2, 6);

    companion object {
        fun fromWire(value: String?): ChatDensity =
            entries.firstOrNull { it.wire == value } ?: COMFORTABLE
    }
}

enum class ChatTextSizeOption(val wire: String, val label: String, val sp: Float) {
    SMALL("small", "Small", 14f),
    DEFAULT("default", "Default", 16f),
    LARGE("large", "Large", 18f),
    EXTRA_LARGE("extra_large", "Extra large", 20f);

    companion object {
        fun fromWire(value: String?): ChatTextSizeOption = when (value?.lowercase()) {
            "small" -> SMALL
            "large" -> LARGE
            "extra_large" -> EXTRA_LARGE
            else -> DEFAULT
        }
    }
}

@Serializable
data class ChatAppearanceConfig(
    val bubbleStyle: String = BubbleStyle.ROUNDED.wire,
    val density: String = ChatDensity.COMFORTABLE.wire,
    val textSize: String = ChatTextSizeOption.DEFAULT.wire
) {
    val resolvedBubbleStyle: BubbleStyle get() = BubbleStyle.fromWire(bubbleStyle)
    val resolvedDensity: ChatDensity get() = ChatDensity.fromWire(density)
    val resolvedTextSize: ChatTextSizeOption get() = ChatTextSizeOption.fromWire(textSize)
}

class ChatAppearanceStore private constructor(private val context: Context) {

    private val appContext = context.applicationContext

    companion object {
        const val EXTRA_JSON_KEY = "chat_appearance"
        private val KEY_CONFIG = stringPreferencesKey("chat_appearance_json")

        @Volatile
        private var instance: ChatAppearanceStore? = null

        fun getInstance(context: Context): ChatAppearanceStore =
            instance ?: synchronized(this) {
                instance ?: ChatAppearanceStore(context).also { instance = it }
            }

        fun fromExtraJson(extraJson: JsonObject?): ChatAppearanceConfig? {
            val raw: JsonElement = extraJson?.get(EXTRA_JSON_KEY) ?: return null
            return runCatching {
                SupabaseClientProvider.json.decodeFromString<ChatAppearanceConfig>(raw.toString())
            }.getOrNull()
        }

        fun mergeIntoExtraJson(existing: JsonObject?, config: ChatAppearanceConfig): JsonObject {
            val serialized = SupabaseClientProvider.json.parseToJsonElement(
                SupabaseClientProvider.json.encodeToString(config)
            )
            val entries = existing?.toMutableMap() ?: mutableMapOf()
            entries[EXTRA_JSON_KEY] = serialized
            return JsonObject(entries)
        }
    }

    val configFlow: Flow<ChatAppearanceConfig> =
        appContext.chatAppearanceDataStore.data.map { prefs ->
            val raw = prefs[KEY_CONFIG]
            if (raw.isNullOrBlank()) {
                ChatAppearanceConfig()
            } else {
                runCatching { SupabaseClientProvider.json.decodeFromString<ChatAppearanceConfig>(raw) }
                    .getOrDefault(ChatAppearanceConfig())
            }
        }

    suspend fun getConfig(): ChatAppearanceConfig = configFlow.first()

    suspend fun saveLocal(config: ChatAppearanceConfig) {
        appContext.chatAppearanceDataStore.edit { prefs ->
            prefs[KEY_CONFIG] = SupabaseClientProvider.json.encodeToString(config)
        }
    }

    suspend fun clearForSessionEnd() {
        appContext.chatAppearanceDataStore.edit { it.clear() }
    }
}

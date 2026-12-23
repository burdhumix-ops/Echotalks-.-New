package co.znxdnd.echotalk.data.personalization

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Locale

private val Context.customThemesDataStore: DataStore<Preferences> by preferencesDataStore(name = "echotalk_custom_themes")

data class ContrastPairFailure(
    val pairName: String,
    val ratio: Float,
    val minRequired: Float = 4.5f
) {
    fun formatSummary(): String =
        String.format(Locale.US, "%s (%.1f:1 < %.1f:1)", pairName, ratio, minRequired)
}

data class ContrastValidationResult(
    val isPassing: Boolean,
    val minRatio: Float,
    val failures: List<ContrastPairFailure>
)

@Serializable
data class CustomThemeRecord(
    val id: String,
    val name: String,
    val isDark: Boolean = true,
    val colors: Map<String, String> = emptyMap()
) {
    fun toCustomTheme(): CustomTheme = CustomTheme(
        id = id,
        name = name,
        colors = ContrastProtector.protectPalette(SemanticColorRoles.fromHexMap(colors)),
        isBuiltIn = false,
        isDark = isDark
    )

    companion object {
        fun fromCustomTheme(theme: CustomTheme): CustomThemeRecord = CustomThemeRecord(
            id = theme.id,
            name = theme.name,
            isDark = theme.isDark,
            colors = theme.colors.toHexMap()
        )
    }
}

@Serializable
data class CustomThemesPayload(
    val themes: List<CustomThemeRecord> = emptyList(),
    val activeCustomThemeId: String? = null
)

object CustomThemeContrastRules {
    const val WCAG_AA_NORMAL_TEXT = 4.5f

    fun bestOnColor(background: Color): Color {
        val whiteRatio = ContrastProtector.getContrastRatio(Color.White, background)
        val darkRatio = ContrastProtector.getContrastRatio(Color(0xFF0F172A), background)
        return if (whiteRatio >= darkRatio) Color.White else Color(0xFF0F172A)
    }

    fun validateWcagAa(roles: SemanticColorRoles): ContrastValidationResult {
        val checks = listOf(
            "Primary Text on Background" to ContrastProtector.getContrastRatio(roles.primaryText, roles.mainBackground),
            "Primary Text on Card Surface" to ContrastProtector.getContrastRatio(roles.primaryText, roles.cardSurface),
            "Secondary Text on Background" to ContrastProtector.getContrastRatio(roles.secondaryText, roles.mainBackground),
            "Secondary Text on Card Surface" to ContrastProtector.getContrastRatio(roles.secondaryText, roles.cardSurface),
            "Button Label on Primary" to ContrastProtector.getContrastRatio(bestOnColor(roles.primary), roles.primary),
            "Bubble Text on DM Bubble" to ContrastProtector.getContrastRatio(bestOnColor(roles.personalDmBubble), roles.personalDmBubble)
        )
        val failures = checks.mapNotNull { (label, ratio) ->
            if (ratio < WCAG_AA_NORMAL_TEXT) {
                ContrastPairFailure(label, ratio, WCAG_AA_NORMAL_TEXT)
            } else {
                null
            }
        }
        val lowest = checks.minOf { it.second }
        return ContrastValidationResult(
            isPassing = failures.isEmpty(),
            minRatio = lowest,
            failures = failures
        )
    }

    fun autoFixForWcagAa(roles: SemanticColorRoles): SemanticColorRoles {
        val safePrimaryText = ContrastProtector.ensureContrast(roles.primaryText, roles.mainBackground, WCAG_AA_NORMAL_TEXT)
        val safeCardSurface = if (ContrastProtector.getContrastRatio(safePrimaryText, roles.cardSurface) >= WCAG_AA_NORMAL_TEXT) {
            roles.cardSurface
        } else {
            val factor = 0.08f
            val bgDark = ContrastProtector.getContrastRatio(Color.White, roles.mainBackground) >=
                ContrastProtector.getContrastRatio(Color(0xFF0F172A), roles.mainBackground)
            Color(
                red = (roles.mainBackground.red + if (bgDark) factor else -factor).coerceIn(0f, 1f),
                green = (roles.mainBackground.green + if (bgDark) factor else -factor).coerceIn(0f, 1f),
                blue = (roles.mainBackground.blue + if (bgDark) factor else -factor).coerceIn(0f, 1f),
                alpha = 1f
            )
        }
        var safeSecondaryText = ContrastProtector.ensureContrast(roles.secondaryText, roles.mainBackground, WCAG_AA_NORMAL_TEXT)
        if (ContrastProtector.getContrastRatio(safeSecondaryText, safeCardSurface) < WCAG_AA_NORMAL_TEXT) {
            safeSecondaryText = ContrastProtector.ensureContrast(safeSecondaryText, safeCardSurface, WCAG_AA_NORMAL_TEXT)
        }
        val safePrimary = ensureButtonReadableColor(roles.primary)
        val safeBubble = ensureButtonReadableColor(roles.personalDmBubble)
        return roles.copy(
            primary = safePrimary,
            cardSurface = safeCardSurface,
            primaryText = safePrimaryText,
            secondaryText = safeSecondaryText,
            personalDmBubble = safeBubble
        )
    }

    private fun ensureButtonReadableColor(accent: Color): Color {
        var candidate = Color(accent.red, accent.green, accent.blue, 1f)
        if (ContrastProtector.getContrastRatio(bestOnColor(candidate), candidate) >= WCAG_AA_NORMAL_TEXT) {
            return candidate
        }
        val preferWhiteText = ContrastProtector.getContrastRatio(Color.White, candidate) >=
            ContrastProtector.getContrastRatio(Color(0xFF0F172A), candidate)
        repeat(6) {
            candidate = if (preferWhiteText) {
                Color(
                    red = candidate.red * 0.72f,
                    green = candidate.green * 0.72f,
                    blue = candidate.blue * 0.72f,
                    alpha = 1f
                )
            } else {
                Color(
                    red = candidate.red + (1f - candidate.red) * 0.35f,
                    green = candidate.green + (1f - candidate.green) * 0.35f,
                    blue = candidate.blue + (1f - candidate.blue) * 0.35f,
                    alpha = 1f
                )
            }
            if (ContrastProtector.getContrastRatio(bestOnColor(candidate), candidate) >= WCAG_AA_NORMAL_TEXT) {
                return candidate
            }
        }
        return candidate
    }
}

class CustomThemeStore private constructor(context: Context) {

    private val appContext = context.applicationContext

    companion object {
        const val EXTRA_JSON_KEY_THEMES = "custom_themes"
        const val EXTRA_JSON_KEY_ACTIVE_ID = "active_custom_theme_id"
        private val KEY_PAYLOAD = stringPreferencesKey("custom_themes_payload_json")

        val jsonCodec: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        @Volatile
        private var instance: CustomThemeStore? = null

        fun getInstance(context: Context): CustomThemeStore =
            instance ?: synchronized(this) {
                instance ?: CustomThemeStore(context).also { instance = it }
            }

        fun fromExtraJson(extraJson: JsonObject?): CustomThemesPayload? {
            val themesElement: JsonElement = extraJson?.get(EXTRA_JSON_KEY_THEMES) ?: return null
            if (themesElement is JsonNull) return null
            val records = runCatching {
                jsonCodec.decodeFromString<List<CustomThemeRecord>>(themesElement.toString())
            }.getOrNull() ?: return null
            val activeId = (extraJson[EXTRA_JSON_KEY_ACTIVE_ID] as? JsonPrimitive)
                ?.takeIf { it.isString && it.content.isNotBlank() }
                ?.content
            return CustomThemesPayload(
                themes = records.take(PersonalizationManager.MAX_CUSTOM_THEMES),
                activeCustomThemeId = activeId
            )
        }

        fun mergeIntoExtraJson(
            existing: JsonObject?,
            themes: List<CustomTheme>,
            activeCustomThemeId: String?
        ): JsonObject {
            val records = themes
                .take(PersonalizationManager.MAX_CUSTOM_THEMES)
                .map { CustomThemeRecord.fromCustomTheme(it) }
            val serializedThemes = jsonCodec.parseToJsonElement(jsonCodec.encodeToString(records))
            val entries = existing?.toMutableMap() ?: mutableMapOf()
            entries[EXTRA_JSON_KEY_THEMES] = serializedThemes
            if (!activeCustomThemeId.isNullOrBlank()) {
                entries[EXTRA_JSON_KEY_ACTIVE_ID] = JsonPrimitive(activeCustomThemeId)
            } else {
                entries.remove(EXTRA_JSON_KEY_ACTIVE_ID)
            }
            return JsonObject(entries)
        }
    }

    val payloadFlow: Flow<CustomThemesPayload?> =
        appContext.customThemesDataStore.data.map { prefs ->
            val raw = prefs[KEY_PAYLOAD]
            if (raw.isNullOrBlank()) null
            else runCatching { jsonCodec.decodeFromString<CustomThemesPayload>(raw) }.getOrNull()
        }

    suspend fun getPayload(): CustomThemesPayload? = payloadFlow.first()

    suspend fun saveLocal(themes: List<CustomTheme>, activeCustomThemeId: String?) {
        val payload = CustomThemesPayload(
            themes = themes.take(PersonalizationManager.MAX_CUSTOM_THEMES)
                .map { CustomThemeRecord.fromCustomTheme(it) },
            activeCustomThemeId = activeCustomThemeId
        )
        appContext.customThemesDataStore.edit { prefs ->
            prefs[KEY_PAYLOAD] = jsonCodec.encodeToString(payload)
        }
    }

    suspend fun clearForSessionEnd() {
        appContext.customThemesDataStore.edit { it.clear() }
    }
}

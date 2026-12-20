package co.znxdnd.echotalk.data.editor

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val TAG = "EditorAiSuggester"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf("unavailable", "overloaded", "high demand", "resource exhausted", "try again later")

@Serializable
data class AiFilterSuggestion(
    val filterId: String,
    val label: String,
    val intensity: Int = 80,
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val warmth: Int = 0,
    val reason: String = ""
)

@Serializable
data class AiEditorSuggestions(
    val captions: List<String> = emptyList(),
    val filters: List<AiFilterSuggestion> = emptyList()
)

sealed interface AiSuggestResult {
    data class Success(val suggestions: AiEditorSuggestions) : AiSuggestResult
    data class Error(val message: String) : AiSuggestResult
}

/**
 * Generates real AI caption and filter suggestions for the EchoTalk editor
 * via Firebase AI Logic (App Check attested, no API key required).
 * Primary: gemini-4-hydrogen (ThinkingLevel.LOW, 25s).
 * Automatic transient failover: gemini-3.5-flash-lite (ThinkingLevel.MINIMAL, 35s).
 */
class EditorAiSuggester {

    private val json = Json { ignoreUnknownKeys = true }

    private val allowedFilterIds = FilterPresets.ALL.map { it.id }

    private val suggestionSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "captions" to Schema.array(Schema.string("Short social media caption idea")),
                "filters" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "filterId" to Schema.string("One of: ${allowedFilterIds.joinToString(", ")}"),
                            "label" to Schema.string("Friendly filter name"),
                            "intensity" to Schema.integer("Intensity 0 to 100"),
                            "brightness" to Schema.integer("Adjustment -40 to 40"),
                            "contrast" to Schema.integer("Adjustment -40 to 40"),
                            "saturation" to Schema.integer("Adjustment -40 to 40"),
                            "warmth" to Schema.integer("Adjustment -40 to 40"),
                            "reason" to Schema.string("Short 1-sentence reason")
                        )
                    )
                )
            )
        )
    }

    private val systemPrompt by lazy {
        content {
            text(
                "You are a concise creative editor assistant inside a photo, video, and audio editor. " +
                    "Suggest 3 short natural captions (under 12 words each) and 2 filter presets chosen ONLY from: " +
                    allowedFilterIds.joinToString(", ") + ". Keep tone warm, simple, and free of hashtags spam."
            )
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = suggestionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = suggestionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    suspend fun suggest(
        mediaKind: EditorMediaKind,
        purpose: String,
        userHint: String,
        previewBitmap: Bitmap? = null
    ): AiSuggestResult {
        val promptText = buildString {
            append("Media type: ${mediaKind.name.lowercase()}. ")
            append("Destination: ${purpose.ifBlank { "post" }}. ")
            if (userHint.isNotBlank()) {
                append("User note: ${userHint.trim().take(240)}. ")
            }
            append("Return 3 short caption ideas and 2 matching filter suggestions in JSON.")
        }

        val inputContent = content {
            if (previewBitmap != null && mediaKind != EditorMediaKind.AUDIO) {
                image(previewBitmap)
            }
            text(promptText)
        }

        return try {
            val raw = streamModel(primaryModel, inputContent, PRIMARY_TIMEOUT_MS)
            parseSuggestions(raw)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI suggestion timed out; trying fallback")
            runFallback(inputContent)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            if (isTransientFailure(t)) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary AI suggestion transient failure; trying fallback")
                runFallback(inputContent)
            } else {
                Log.e(TAG, "AI suggestion failed", t)
                AiSuggestResult.Error(userFriendlyError(t))
            }
        }
    }

    private suspend fun runFallback(inputContent: com.google.firebase.ai.type.Content): AiSuggestResult {
        return try {
            val raw = streamModel(fallbackModel, inputContent, FALLBACK_TIMEOUT_MS)
            parseSuggestions(raw)
        } catch (_: TimeoutCancellationException) {
            AiSuggestResult.Error("Suggestions took too long. Check your connection and try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Fallback AI suggestion failed", t)
            AiSuggestResult.Error(userFriendlyError(t))
        }
    }

    private suspend fun streamModel(
        model: GenerativeModel,
        inputContent: com.google.firebase.ai.type.Content,
        timeoutMs: Long
    ): String = withTimeout(timeoutMs) {
        val out = StringBuilder()
        model.generateContentStream(inputContent).collect { chunk ->
            val part = chunk.text
            if (!part.isNullOrEmpty()) {
                out.append(part)
            }
        }
        out.toString().trim()
    }

    private fun parseSuggestions(rawJson: String): AiSuggestResult {
        if (rawJson.isBlank()) {
            return AiSuggestResult.Error("No suggestions came back. Try again in a moment.")
        }
        return try {
            val decoded = json.decodeFromString<AiEditorSuggestions>(rawJson)
            val safeFilters = decoded.filters.mapNotNull { item ->
                val matched = FilterPresets.ALL.firstOrNull { it.id == item.filterId } ?: return@mapNotNull null
                item.copy(
                    label = item.label.ifBlank { matched.name },
                    intensity = EditRules.clampFilterIntensity(item.intensity),
                    brightness = EditRules.clampAdjustment(item.brightness),
                    contrast = EditRules.clampAdjustment(item.contrast),
                    saturation = EditRules.clampAdjustment(item.saturation),
                    warmth = EditRules.clampAdjustment(item.warmth)
                )
            }
            val safeCaptions = decoded.captions.map { it.trim() }.filter { it.isNotEmpty() }.take(3)
            if (safeCaptions.isEmpty() && safeFilters.isEmpty()) {
                AiSuggestResult.Error("No usable suggestions came back. Try again.")
            } else {
                AiSuggestResult.Success(AiEditorSuggestions(captions = safeCaptions, filters = safeFilters.take(2)))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not parse AI suggestions JSON", e)
            AiSuggestResult.Error("Couldn't read the suggestions. Please try again.")
        }
    }

    private fun isTransientFailure(t: Throwable): Boolean {
        if (t is QuotaExceededException || t is RequestTimeoutException) return true
        val msg = t.message.orEmpty().lowercase()
        if (NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
        if (t is ServerException) {
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { msg.contains(it) }
        }
        return TRANSIENT_HTTP_REGEX.containsMatchIn(msg)
    }

    private fun userFriendlyError(t: Throwable): String {
        val msg = t.message.orEmpty()
        return when {
            msg.contains("403") || msg.contains("App Check", ignoreCase = true) ->
                "AI suggestions need Firebase AI Logic and App Check enabled for this build."
            msg.contains("429") || t is QuotaExceededException ->
                "Too many requests right now. Wait a moment and try again."
            else -> "Couldn't load AI suggestions right now. Please try again."
        }
    }
}

package co.znxdnd.echotalk.translation

import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.AppDispatchers
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

enum class TranslationRoute { CACHED, ON_DEVICE, AI, UNAVAILABLE }

fun chooseRoute(
    cached: Boolean,
    sourceLanguageDownloaded: Boolean,
    online: Boolean
): TranslationRoute = when {
    cached -> TranslationRoute.CACHED
    sourceLanguageDownloaded -> TranslationRoute.ON_DEVICE
    online -> TranslationRoute.AI
    else -> TranslationRoute.UNAVAILABLE
}

@Serializable
data class AiConsumeDto(
    val allowed: Boolean = false,
    val cap: Int = 0,
    val remaining: Int = 0
)

const val AI_QUOTA_EXHAUSTED_MESSAGE =
    "You've used today's free AI translations. Premium gives you 100 a day."

suspend fun consumeAiTranslation(): AiConsumeDto = withContext(AppDispatchers.io) {
    SupabaseClientProvider.requireClient()
        .postgrest
        .rpc("ai_translation_consume")
        .decodeAs<AiConsumeDto>()
}

class TranslationCache(private val maxEntries: Int = 2000) {
    private val map = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > maxEntries
    }

    @Synchronized
    fun get(key: String): String? = map[key]

    @Synchronized
    fun put(key: String, value: String) {
        map[key] = value
    }

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun clear() {
        map.clear()
    }
}

fun translationKey(targetLanguage: String, text: String): String = "$targetLanguage|$text"

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
fun liveTranslationPreview(
    composerText: Flow<String>,
    liveOn: Flow<Boolean>,
    translate: suspend (String) -> String?
): Flow<String?> = combine(composerText, liveOn) { text, on -> text to on }
    .debounce(700L)
    .distinctUntilChanged()
    .mapLatest { (text, on) ->
        if (!on || text.isBlank()) null else translate(text)
    }

object SharedLiveTranslationCache {
    val instance = TranslationCache(maxEntries = 2000)
}

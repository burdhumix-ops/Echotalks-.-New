package co.znxdnd.echotalk.data.experience

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

object ExperienceRules {
    /** Returns the new selection, or null when adding would go over the limit. */
    fun nextSelection(current: Set<String>, id: String, limit: Int): Set<String>? = when {
        id in current -> current - id
        current.size >= limit -> null
        else -> current + id
    }

    /** True when the minute of the day (0 to 1439) falls inside the range. The range may cross midnight. */
    fun isWithinQuietHours(minuteOfDay: Int, start: Int, end: Int): Boolean = when {
        start == end -> false
        start < end -> minuteOfDay in start until end
        else -> minuteOfDay >= start || minuteOfDay < end
    }
}

data class ExperienceState(
    val languages: Set<String> = emptySet(),
    val interests: Set<String> = emptySet(),
    val conversationStyles: Set<String> = emptySet(),
    val answers: Map<String, String> = emptyMap(),
    val recents: List<String> = emptyList(),
    val quietEnabled: Boolean = false,
    val quietStartMinute: Int = 22 * 60,
    val quietEndMinute: Int = 7 * 60,
    val discoverable: Boolean = true,
    val shareInterestsForDiscovery: Boolean = false
)

/** Local preferences on this device; only explicit discovery preferences sync when opted in. */
object ExperienceStore {
    const val MAX_LANGUAGES = 5
    const val MAX_INTERESTS = 10
    const val MAX_ANSWER_LENGTH = 300
    const val MAX_RECENTS = 8

    private const val PREFS_NAME = "echotalk_experience_prefs"
    private const val KEY_LANGUAGES = "languages"
    private const val KEY_INTERESTS = "interests"
    private const val KEY_STYLES = "conversation_styles"
    private const val KEY_ANSWER_PREFIX = "answer_"
    private const val KEY_RECENTS = "recents"
    private const val KEY_QUIET_ENABLED = "quiet_enabled"
    private const val KEY_QUIET_START = "quiet_start"
    private const val KEY_QUIET_END = "quiet_end"
    private const val KEY_DISCOVERABLE = "discoverable"
    private const val KEY_SHARE_INTERESTS = "share_interests_for_discovery"

    private val _state = MutableStateFlow(ExperienceState())
    val state: StateFlow<ExperienceState> = _state.asStateFlow()

    @Volatile
    private var prefs: SharedPreferences? = null

    /** Call once at app start. Safe to call again. */
    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        _state.value = read(p)
    }

    private fun read(p: SharedPreferences): ExperienceState = ExperienceState(
        languages = p.getStringSet(KEY_LANGUAGES, emptySet()).orEmpty().toSet(),
        interests = p.getStringSet(KEY_INTERESTS, emptySet()).orEmpty().toSet(),
        conversationStyles = p.getStringSet(KEY_STYLES, emptySet()).orEmpty().toSet(),
        answers = ExperienceCatalog.profileQuestions.mapNotNull { q ->
            p.getString(KEY_ANSWER_PREFIX + q.id, null)?.let { q.id to it }
        }.toMap(),
        recents = p.getString(KEY_RECENTS, "").orEmpty().split(",").filter { it.isNotBlank() },
        quietEnabled = p.getBoolean(KEY_QUIET_ENABLED, false),
        quietStartMinute = p.getInt(KEY_QUIET_START, 22 * 60),
        quietEndMinute = p.getInt(KEY_QUIET_END, 7 * 60),
        discoverable = p.getBoolean(KEY_DISCOVERABLE, true),
        shareInterestsForDiscovery = p.getBoolean(KEY_SHARE_INTERESTS, false)
    )

    fun toggleLanguage(code: String): Boolean =
        toggleSet(KEY_LANGUAGES, code, MAX_LANGUAGES, _state.value.languages) { next ->
            val updated = _state.value.copy(languages = next)
            _state.value = updated
            if (updated.shareInterestsForDiscovery) {
                co.znxdnd.echotalk.data.discovery.DiscoveryPreferencesSync.scheduleSync(updated)
            }
        }

    fun toggleInterest(id: String): Boolean =
        toggleSet(KEY_INTERESTS, id, MAX_INTERESTS, _state.value.interests) { next ->
            val updated = _state.value.copy(interests = next)
            _state.value = updated
            if (updated.shareInterestsForDiscovery) {
                co.znxdnd.echotalk.data.discovery.DiscoveryPreferencesSync.scheduleSync(updated)
            }
        }

    fun toggleConversationStyle(id: String): Boolean =
        toggleSet(KEY_STYLES, id, Int.MAX_VALUE, _state.value.conversationStyles) { next ->
            val updated = _state.value.copy(conversationStyles = next)
            _state.value = updated
            if (updated.shareInterestsForDiscovery) {
                co.znxdnd.echotalk.data.discovery.DiscoveryPreferencesSync.scheduleSync(updated)
            }
        }

    fun setDiscoverable(enabled: Boolean) {
        val p = prefs ?: return
        p.edit().putBoolean(KEY_DISCOVERABLE, enabled).apply()
        val updated = _state.value.copy(discoverable = enabled)
        _state.value = updated
        co.znxdnd.echotalk.data.discovery.DiscoveryPreferencesSync.scheduleSync(updated)
    }

    fun setShareInterestsForDiscovery(enabled: Boolean) {
        val p = prefs ?: return
        p.edit().putBoolean(KEY_SHARE_INTERESTS, enabled).apply()
        val updated = _state.value.copy(shareInterestsForDiscovery = enabled)
        _state.value = updated
        co.znxdnd.echotalk.data.discovery.DiscoveryPreferencesSync.scheduleSync(
            state = updated,
            immediate = !enabled
        )
    }

    private fun toggleSet(
        key: String,
        id: String,
        limit: Int,
        current: Set<String>,
        onChanged: (Set<String>) -> Unit
    ): Boolean {
        val p = prefs ?: return false
        val next = ExperienceRules.nextSelection(current, id, limit) ?: return false
        p.edit().putStringSet(key, next).apply()
        onChanged(next)
        return true
    }

    /** Saves an answer. Empty text removes it. Returns false for an unknown question id. */
    fun saveAnswer(questionId: String, text: String): Boolean {
        val p = prefs ?: return false
        if (ExperienceCatalog.profileQuestions.none { it.id == questionId }) return false
        val clean = text.trim().take(MAX_ANSWER_LENGTH)
        val key = KEY_ANSWER_PREFIX + questionId
        val editor = p.edit()
        if (clean.isEmpty()) editor.remove(key) else editor.putString(key, clean)
        editor.apply()
        val current = _state.value.answers
        _state.value = _state.value.copy(
            answers = if (clean.isEmpty()) current - questionId else current + (questionId to clean)
        )
        return true
    }

    /** Puts the id at the top of the recent list. Ids must not contain commas. */
    fun recordRecent(id: String) {
        val p = prefs ?: return
        if (id.isBlank() || id.contains(',')) return
        val next = (listOf(id) + _state.value.recents.filter { it != id }).take(MAX_RECENTS)
        p.edit().putString(KEY_RECENTS, next.joinToString(",")).apply()
        _state.value = _state.value.copy(recents = next)
    }

    fun setQuietEnabled(enabled: Boolean) {
        val p = prefs ?: return
        p.edit().putBoolean(KEY_QUIET_ENABLED, enabled).apply()
        _state.value = _state.value.copy(quietEnabled = enabled)
    }

    fun setQuietStart(minute: Int) {
        val p = prefs ?: return
        val v = minute.coerceIn(0, 1439)
        p.edit().putInt(KEY_QUIET_START, v).apply()
        _state.value = _state.value.copy(quietStartMinute = v)
    }

    fun setQuietEnd(minute: Int) {
        val p = prefs ?: return
        val v = minute.coerceIn(0, 1439)
        p.edit().putInt(KEY_QUIET_END, v).apply()
        _state.value = _state.value.copy(quietEndMinute = v)
    }

    /** True when quiet hours are on and the current time is inside them. */
    fun isQuietNow(): Boolean {
        val s = _state.value
        if (!s.quietEnabled) return false
        val cal = Calendar.getInstance()
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return ExperienceRules.isWithinQuietHours(minute, s.quietStartMinute, s.quietEndMinute)
    }

    fun clearAll() {
        prefs?.edit()?.clear()?.apply()
        val reset = ExperienceState()
        _state.value = reset
        co.znxdnd.echotalk.data.discovery.DiscoveryPreferencesSync.scheduleSync(
            state = reset,
            immediate = true
        )
    }

    /** Clears local experience preferences on logout/account switch without dispatching background sync. */
    fun clearForSessionEnd() {
        prefs?.edit()?.clear()?.apply()
        _state.value = ExperienceState()
    }
}

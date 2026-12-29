package co.znxdnd.echotalk.companion.ruby

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

enum class RubyPointEvent {
    DAILY_OPEN,
    REPLY,
    WEATHER_EMOJI,
    SONG,
    SCENE_COMPLETE
}

data class RubyChatEntry(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val timestampMs: Long,
    val showSafetyHelp: Boolean = false
)

data class RubySettings(
    val rubyVisitsChats: Boolean = false,
    val dailyHelloNotification: Boolean = false,
    val weatherNotes: Boolean = true,
    val musicDances: Boolean = true,
    val reduceMotionFollowsSystem: Boolean = true,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 7
)

data class RubyState(
    val points: Int = 0,
    val energy: Int = 100,
    val dayKey: String = "",
    val dailyOpenAwarded: Boolean = false,
    val dailyReplyCount: Int = 0,
    val dailyWeatherCount: Int = 0,
    val rewardedSongs: Set<String> = emptySet(),
    val completedScenes: Set<String> = emptySet(),
    val unpromptedActionsToday: Int = 0,
    val lastNotificationDay: String = "",
    val lastClosedEpochMs: Long = 0L,
    val settings: RubySettings = RubySettings(),
    val chatHistory: List<RubyChatEntry> = emptyList()
)

/**
 * Pure points engine and local SharedPreferences store for Ruby.
 * Persists strictly under key "companion_ruby", preserving unrelated keys.
 * Hard cap 100 points. Points are never removed except on explicit user Reset Ruby.
 */
object RubyPointsEngine {
    const val MAX_POINTS = 100
    const val PTS_DAILY_OPEN = 5
    const val PTS_REPLY = 2
    const val MAX_REPLIES_PER_DAY = 10
    const val PTS_WEATHER_EMOJI = 1
    const val MAX_WEATHER_PER_DAY = 5
    const val PTS_SONG = 3
    const val PTS_SCENE = 5

    fun rolloverDay(state: RubyState, todayKey: String): RubyState {
        if (state.dayKey == todayKey) return state
        return state.copy(
            dayKey = todayKey,
            energy = 100,
            dailyOpenAwarded = false,
            dailyReplyCount = 0,
            dailyWeatherCount = 0,
            unpromptedActionsToday = 0
        )
    }

    fun applyEvent(
        state: RubyState,
        event: RubyPointEvent,
        todayKey: String,
        itemId: String = ""
    ): RubyState {
        val current = rolloverDay(state, todayKey)
        if (current.points >= MAX_POINTS) {
            return when (event) {
                RubyPointEvent.SCENE_COMPLETE ->
                    if (itemId.isNotBlank()) current.copy(completedScenes = current.completedScenes + itemId) else current
                RubyPointEvent.SONG ->
                    if (itemId.isNotBlank()) current.copy(rewardedSongs = current.rewardedSongs + itemId) else current
                else -> current
            }
        }
        return when (event) {
            RubyPointEvent.DAILY_OPEN -> {
                if (current.dailyOpenAwarded) current
                else current.copy(
                    points = (current.points + PTS_DAILY_OPEN).coerceAtMost(MAX_POINTS),
                    dailyOpenAwarded = true
                )
            }
            RubyPointEvent.REPLY -> {
                if (current.dailyReplyCount >= MAX_REPLIES_PER_DAY) current
                else current.copy(
                    points = (current.points + PTS_REPLY).coerceAtMost(MAX_POINTS),
                    dailyReplyCount = current.dailyReplyCount + 1
                )
            }
            RubyPointEvent.WEATHER_EMOJI -> {
                if (current.dailyWeatherCount >= MAX_WEATHER_PER_DAY) current
                else current.copy(
                    points = (current.points + PTS_WEATHER_EMOJI).coerceAtMost(MAX_POINTS),
                    dailyWeatherCount = current.dailyWeatherCount + 1
                )
            }
            RubyPointEvent.SONG -> {
                if (itemId.isBlank() || itemId in current.rewardedSongs) current
                else current.copy(
                    points = (current.points + PTS_SONG).coerceAtMost(MAX_POINTS),
                    rewardedSongs = current.rewardedSongs + itemId
                )
            }
            RubyPointEvent.SCENE_COMPLETE -> {
                if (itemId.isBlank() || itemId in current.completedScenes) current
                else current.copy(
                    points = (current.points + PTS_SCENE).coerceAtMost(MAX_POINTS),
                    completedScenes = current.completedScenes + itemId
                )
            }
        }
    }

    /** Returns true if a morning daily hello notification is permitted right now. */
    fun canSendDailyHello(state: RubyState, todayKey: String, hourOfDay: Int): Boolean {
        if (!state.settings.dailyHelloNotification) return false
        if (state.lastNotificationDay == todayKey) return false
        if (state.settings.quietHoursEnabled && isQuietHour(hourOfDay, state.settings)) return false
        return hourOfDay in 7..11
    }

    fun isQuietHour(hourOfDay: Int, settings: RubySettings): Boolean {
        if (!settings.quietHoursEnabled) return false
        val start = settings.quietStartHour
        val end = settings.quietEndHour
        return if (start > end) hourOfDay >= start || hourOfDay < end else hourOfDay in start until end
    }

    /** Records that the daily hello notification fired; never includes chat text. */
    fun markDailyHelloSent(state: RubyState, todayKey: String): RubyState =
        state.copy(lastNotificationDay = todayKey)

    fun buildDailyHelloPayload(): String = RubySpec.DAILY_HELLO_TEXT
}

/**
 * Local-only SharedPreferences store under key "companion_ruby".
 * Merges into existing JSON keys on write and never touches server endpoints.
 */
object RubyPrefsStore {
    private const val PREFS_FILE = "echotalk_companion_prefs"
    private const val MAX_CHAT_HISTORY = 120

    fun load(context: Context): RubyState {
        val prefs = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
        return decode(prefs.getString(RubySpec.PREFS_KEY, null))
    }

    fun save(context: Context, state: RubyState) {
        val prefs = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
        saveToPrefs(prefs, state)
    }

    fun saveToPrefs(prefs: SharedPreferences, state: RubyState) {
        val merged = runCatching {
            val existing = prefs.getString(RubySpec.PREFS_KEY, null)
            if (existing.isNullOrBlank()) JSONObject() else JSONObject(existing)
        }.getOrElse { JSONObject() }
        encodeInto(merged, state)
        prefs.edit().putString(RubySpec.PREFS_KEY, merged.toString()).apply()
    }

    fun resetRubyOnly(context: Context): RubyState {
        val fresh = RubyState(dayKey = LocalDate.now().toString())
        save(context, fresh)
        return fresh
    }

    fun decode(rawJson: String?): RubyState {
        if (rawJson.isNullOrBlank()) return RubyState()
        return runCatching {
            val o = JSONObject(rawJson)
            val s = o.optJSONObject("settings") ?: JSONObject()
            val historyArr = o.optJSONArray("chatHistory") ?: JSONArray()
            val history = buildList {
                for (i in 0 until historyArr.length()) {
                    val m = historyArr.optJSONObject(i) ?: continue
                    add(
                        RubyChatEntry(
                            id = m.optString("id"),
                            fromUser = m.optBoolean("fromUser"),
                            text = m.optString("text"),
                            timestampMs = m.optLong("ts"),
                            showSafetyHelp = m.optBoolean("help", false)
                        )
                    )
                }
            }
            RubyState(
                points = o.optInt("points", 0).coerceIn(0, RubyPointsEngine.MAX_POINTS),
                energy = o.optInt("energy", 100).coerceIn(0, 100),
                dayKey = o.optString("dayKey", ""),
                dailyOpenAwarded = o.optBoolean("dailyOpenAwarded", false),
                dailyReplyCount = o.optInt("dailyReplyCount", 0),
                dailyWeatherCount = o.optInt("dailyWeatherCount", 0),
                rewardedSongs = jsonArrayToSet(o.optJSONArray("rewardedSongs")),
                completedScenes = jsonArrayToSet(o.optJSONArray("completedScenes")),
                unpromptedActionsToday = o.optInt("unpromptedActionsToday", 0),
                lastNotificationDay = o.optString("lastNotificationDay", ""),
                lastClosedEpochMs = o.optLong("lastClosedEpochMs", 0L),
                settings = RubySettings(
                    rubyVisitsChats = s.optBoolean("rubyVisitsChats", false),
                    dailyHelloNotification = s.optBoolean("dailyHelloNotification", false),
                    weatherNotes = s.optBoolean("weatherNotes", true),
                    musicDances = s.optBoolean("musicDances", true),
                    reduceMotionFollowsSystem = s.optBoolean("reduceMotionFollowsSystem", true),
                    quietHoursEnabled = s.optBoolean("quietHoursEnabled", true),
                    quietStartHour = s.optInt("quietStartHour", 23),
                    quietEndHour = s.optInt("quietEndHour", 7)
                ),
                chatHistory = history
            )
        }.getOrElse { RubyState() }
    }

    fun encodeInto(target: JSONObject, state: RubyState): JSONObject {
        target.put("points", state.points.coerceIn(0, RubyPointsEngine.MAX_POINTS))
        target.put("energy", state.energy.coerceIn(0, 100))
        target.put("dayKey", state.dayKey)
        target.put("dailyOpenAwarded", state.dailyOpenAwarded)
        target.put("dailyReplyCount", state.dailyReplyCount)
        target.put("dailyWeatherCount", state.dailyWeatherCount)
        target.put("rewardedSongs", JSONArray(state.rewardedSongs.toList()))
        target.put("completedScenes", JSONArray(state.completedScenes.toList()))
        target.put("unpromptedActionsToday", state.unpromptedActionsToday)
        target.put("lastNotificationDay", state.lastNotificationDay)
        target.put("lastClosedEpochMs", state.lastClosedEpochMs)
        target.put(
            "settings",
            JSONObject()
                .put("rubyVisitsChats", state.settings.rubyVisitsChats)
                .put("dailyHelloNotification", state.settings.dailyHelloNotification)
                .put("weatherNotes", state.settings.weatherNotes)
                .put("musicDances", state.settings.musicDances)
                .put("reduceMotionFollowsSystem", state.settings.reduceMotionFollowsSystem)
                .put("quietHoursEnabled", state.settings.quietHoursEnabled)
                .put("quietStartHour", state.settings.quietStartHour)
                .put("quietEndHour", state.settings.quietEndHour)
        )
        val trimmed = state.chatHistory.takeLast(MAX_CHAT_HISTORY)
        val arr = JSONArray()
        trimmed.forEach { entry ->
            arr.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("fromUser", entry.fromUser)
                    .put("text", entry.text)
                    .put("ts", entry.timestampMs)
                    .put("help", entry.showSafetyHelp)
            )
        }
        target.put("chatHistory", arr)
        return target
    }

    private fun jsonArrayToSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        return buildSet {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotBlank()) add(s)
            }
        }
    }
}

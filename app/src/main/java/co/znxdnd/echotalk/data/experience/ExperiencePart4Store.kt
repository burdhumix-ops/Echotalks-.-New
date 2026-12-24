package co.znxdnd.echotalk.data.experience

import android.content.Context
import android.content.SharedPreferences
import co.znxdnd.echotalk.data.model.ChatMessage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class MessageMoodTag(val id: String, val label: String, val emoji: String) {
    CALM("calm", "Calm", "🫧"),
    EXCITED("excited", "Excited", "✨"),
    GRATEFUL("grateful", "Grateful", "🌿"),
    SAD("sad", "Sad", "🌧️");

    companion object {
        fun fromId(id: String?): MessageMoodTag? = entries.firstOrNull { it.id == id }
    }
}

data class Part4ToggleMeta(
    val key: String,
    val label: String,
    val explanation: String
)

data class ReplyLaterEntry(
    val partnerId: String,
    val partnerName: String,
    val messageId: String,
    val previewText: String,
    val savedAtMs: Long
)

data class DateRewindAnchor(
    val dayKey: String,
    val label: String,
    val firstMessageId: String,
    val messageIndex: Int
)

object Part4ToggleKeys {
    const val WEEKLY_FRIENDSHIP_PULSE = "weekly_friendship_pulse"
    const val WHILE_YOU_WERE_AWAY = "while_you_were_away"
    const val ANNIVERSARY_CARDS = "anniversary_cards"
    const val MESSAGE_MOOD_TAGS = "message_mood_tags"
    const val COMPANION_QUIET_HOURS = "companion_quiet_hours"
    const val MOOD_BOARD_IMAGE_EXPORT = "mood_board_image_export"
    const val REPLY_LATER_REMINDERS = "reply_later_reminders"
    const val CHAT_REWIND = "chat_rewind"
    const val HIGH_CONTRAST_ACCESSIBILITY = "high_contrast_accessibility"
    const val LARGE_TEXT_ACCESSIBILITY = "large_text_accessibility"

    val allMeta: List<Part4ToggleMeta> = listOf(
        Part4ToggleMeta(WEEKLY_FRIENDSHIP_PULSE, "Weekly friendship pulse", "Show a gentle word-only weekly reflection card in your inbox."),
        Part4ToggleMeta(WHILE_YOU_WERE_AWAY, "While you were away summary", "Show a calm catch-up note of who texted when you return."),
        Part4ToggleMeta(ANNIVERSARY_CARDS, "Private friendship anniversary cards", "Celebrate milestones privately inside the chat between you two."),
        Part4ToggleMeta(MESSAGE_MOOD_TAGS, "Mood tags on messages", "Optionally tag messages as Calm, Excited, Grateful, or Sad."),
        Part4ToggleMeta(COMPANION_QUIET_HOURS, "Companion quiet hours", "Keep your companion sleepy and silent late at night."),
        Part4ToggleMeta(MOOD_BOARD_IMAGE_EXPORT, "Export mood board as image", "Share a clean local picture of your shared mood board."),
        Part4ToggleMeta(REPLY_LATER_REMINDERS, "Quiet reply-later reminders", "Pin messages to an in-app reply-later list without push alerts."),
        Part4ToggleMeta(CHAT_REWIND, "Chat rewind date jumper", "Jump smoothly to any day in your chat history."),
        Part4ToggleMeta(HIGH_CONTRAST_ACCESSIBILITY, "High contrast accessibility theme", "Boost text and surface contrast across the app."),
        Part4ToggleMeta(LARGE_TEXT_ACCESSIBILITY, "Larger accessible text scale", "Increase reading comfort across messages and menus.")
    )
}

class ExperiencePart4Store private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _toggleStates = MutableStateFlow(loadToggleMap())
    val toggleStates: StateFlow<Map<String, Boolean>> = _toggleStates.asStateFlow()

    private val _moodTags = MutableStateFlow(loadMoodTags())
    val moodTags: StateFlow<Map<String, MessageMoodTag>> = _moodTags.asStateFlow()

    private val _replyLaterItems = MutableStateFlow(loadReplyLater())
    val replyLaterItems: StateFlow<List<ReplyLaterEntry>> = _replyLaterItems.asStateFlow()

    private fun loadToggleMap(): Map<String, Boolean> {
        return Part4ToggleKeys.allMeta.associate { meta ->
            meta.key to prefs.getBoolean(KEY_TOGGLE_PREFIX + meta.key, false)
        }
    }

    fun isEnabled(key: String): Boolean {
        return _toggleStates.value[key] ?: false
    }

    fun setEnabled(key: String, enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TOGGLE_PREFIX + key, enabled).apply()
        _toggleStates.value = _toggleStates.value + (key to enabled)
    }

    fun setMoodTag(messageId: String, tag: MessageMoodTag?) {
        val current = _moodTags.value.toMutableMap()
        if (tag == null) current.remove(messageId) else current[messageId] = tag
        val obj = JSONObject()
        current.forEach { (k, v) -> obj.put(k, v.id) }
        prefs.edit().putString(KEY_MOOD_TAGS, obj.toString()).apply()
        _moodTags.value = current.toMap()
    }

    fun addReplyLater(entry: ReplyLaterEntry) {
        val updated = (listOf(entry) + _replyLaterItems.value.filterNot { it.messageId == entry.messageId })
            .take(MAX_REPLY_LATER)
        saveReplyLater(updated)
    }

    fun removeReplyLater(messageId: String) {
        val updated = _replyLaterItems.value.filterNot { it.messageId == messageId }
        saveReplyLater(updated)
    }

    private fun saveReplyLater(list: List<ReplyLaterEntry>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("partnerId", item.partnerId)
                    put("partnerName", item.partnerName)
                    put("messageId", item.messageId)
                    put("previewText", item.previewText.take(120))
                    put("savedAtMs", item.savedAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_REPLY_LATER, arr.toString()).apply()
        _replyLaterItems.value = list
    }

    private fun loadMoodTags(): Map<String, MessageMoodTag> {
        val raw = prefs.getString(KEY_MOOD_TAGS, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, MessageMoodTag>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val msgId = keys.next()
                val tag = MessageMoodTag.fromId(obj.optString(msgId))
                if (tag != null) result[msgId] = tag
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun loadReplyLater(): List<ReplyLaterEntry> {
        val raw = prefs.getString(KEY_REPLY_LATER, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ReplyLaterEntry(
                            partnerId = obj.getString("partnerId"),
                            partnerName = obj.getString("partnerName"),
                            messageId = obj.getString("messageId"),
                            previewText = obj.optString("previewText", "Message"),
                            savedAtMs = obj.optLong("savedAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun resetAllForTesting() {
        prefs.edit().clear().apply()
        _toggleStates.value = loadToggleMap()
        _moodTags.value = emptyMap()
        _replyLaterItems.value = emptyList()
    }

    companion object {
        private const val PREFS_NAME = "echotalk_part4_experience"
        private const val KEY_TOGGLE_PREFIX = "toggle_"
        private const val KEY_MOOD_TAGS = "mood_tags"
        private const val KEY_REPLY_LATER = "reply_later_items"
        private const val MAX_REPLY_LATER = 20

        @Volatile
        private var instance: ExperiencePart4Store? = null

        fun getInstance(context: Context): ExperiencePart4Store {
            return instance ?: synchronized(this) {
                instance ?: ExperiencePart4Store(context.applicationContext).also { instance = it }
            }
        }

        fun resetForTests() {
            instance?.resetAllForTesting()
            instance = null
        }

        fun isWithinQuietHours(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Boolean {
            return hourOfDay >= 22 || hourOfDay < 7
        }

        /**
         * Word-only weekly friendship pulse summary (strictly free of digits).
         */
        fun buildWeeklyFriendshipPulse(activeFriends: List<String>, messageCount: Int): String {
            if (activeFriends.isEmpty() || messageCount <= 0) {
                return "A quiet week so far. Reach out whenever you feel like sharing a thought."
            }
            val names = activeFriends.distinct().take(2)
            val tone = when {
                messageCount >= 15 -> "lively and warm"
                messageCount >= 5 -> "steady and warm"
                else -> "gentle and calm"
            }
            return when (names.size) {
                1 -> "Your conversations with ${names[0]} felt $tone this week."
                else -> "Your chats with ${names[0]} and ${names[1]} felt $tone this week."
            }
        }

        fun buildWhileYouWereAway(unreadSenders: List<String>): String? {
            val clean = unreadSenders.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (clean.isEmpty()) return null
            return when (clean.size) {
                1 -> "While you were away, ${clean[0]} left you a message."
                2 -> "While you were away, ${clean[0]} and ${clean[1]} sent notes."
                else -> "While you were away, ${clean[0]}, ${clean[1]}, and friends sent notes."
            }
        }

        fun buildPrivateAnniversaryText(friendName: String): String {
            val target = friendName.ifBlank { "your friend" }
            return "A quiet milestone with $target — only visible between the two of you."
        }

        fun computeDateAnchors(messages: List<ChatMessage>): List<DateRewindAnchor> {
            val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val labelFmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
            val seenDays = LinkedHashSet<String>()
            val anchors = mutableListOf<DateRewindAnchor>()
            messages.forEachIndexed { index, msg ->
                if (msg.timestampMillis > 0L) {
                    val date = Date(msg.timestampMillis)
                    val key = keyFmt.format(date)
                    if (seenDays.add(key)) {
                        anchors.add(
                            DateRewindAnchor(
                                dayKey = key,
                                label = labelFmt.format(date),
                                firstMessageId = msg.id,
                                messageIndex = index
                            )
                        )
                    }
                }
            }
            return anchors
        }
    }
}

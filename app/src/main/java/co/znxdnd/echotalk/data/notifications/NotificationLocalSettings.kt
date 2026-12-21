package co.znxdnd.echotalk.data.notifications

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SnoozedConversation(
    val conversationId: String,
    val label: String,
    val snoozeUntilMillis: Long
)

class NotificationLocalSettings private constructor(context: Context) {

    companion object {
        private const val PREFS_NAME = "echotalk_notification_local_settings"
        private const val KEY_CAT_PREFIX = "cat_"
        private const val KEY_SNOOZE_IDS = "snoozed_conversation_ids"
        private const val KEY_SNOOZE_UNTIL_PREFIX = "snooze_until_"
        private const val KEY_SNOOZE_LABEL_PREFIX = "snooze_label_"
        private const val KEY_PERM_ASK_COUNT = "notif_perm_ask_count"
        private const val KEY_PERM_LAST_ASK_DATE = "notif_perm_last_ask_date"
        private const val KEY_DAILY_SUMMARY_LAST_DAY = "daily_summary_last_sent_day"
        private const val KEY_FIRST_MESSAGE_SENT = "first_message_sent_recorded"
        private const val KEY_FIRST_CENTER_OPENED = "first_center_opened_recorded"

        @Volatile
        private var instance: NotificationLocalSettings? = null

        fun getInstance(context: Context): NotificationLocalSettings =
            instance ?: synchronized(this) {
                instance ?: NotificationLocalSettings(context.applicationContext).also { instance = it }
            }

        fun defaultFor(category: NotificationCategory): LocalCategorySettings {
            val bannerDefault = when (category) {
                NotificationCategory.MESSAGE,
                NotificationCategory.MESSAGE_REQUEST,
                NotificationCategory.CALL,
                NotificationCategory.FRIEND,
                NotificationCategory.VERIFICATION -> true
                NotificationCategory.FORUM,
                NotificationCategory.LETTER,
                NotificationCategory.COMMUNITY,
                NotificationCategory.SYSTEM -> false
            }
            val soundDefault = when (category) {
                NotificationCategory.MESSAGE,
                NotificationCategory.MESSAGE_REQUEST,
                NotificationCategory.CALL,
                NotificationCategory.VERIFICATION -> true
                NotificationCategory.FRIEND,
                NotificationCategory.FORUM,
                NotificationCategory.LETTER,
                NotificationCategory.COMMUNITY,
                NotificationCategory.SYSTEM -> false
            }
            return LocalCategorySettings(
                banner = bannerDefault,
                sound = soundDefault,
                showOnLockScreen = false
            )
        }
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _categorySettings = MutableStateFlow(loadAllCategories())
    val categorySettings: StateFlow<Map<NotificationCategory, LocalCategorySettings>> =
        _categorySettings.asStateFlow()

    private val _snoozedConversations = MutableStateFlow(loadSnoozedConversations())
    val snoozedConversations: StateFlow<List<SnoozedConversation>> =
        _snoozedConversations.asStateFlow()

    private fun loadAllCategories(): Map<NotificationCategory, LocalCategorySettings> {
        return NotificationCategory.entries.associateWith { category ->
            val defaults = defaultFor(category)
            LocalCategorySettings(
                banner = prefs.getBoolean("${KEY_CAT_PREFIX}${category.key}_banner", defaults.banner),
                sound = prefs.getBoolean("${KEY_CAT_PREFIX}${category.key}_sound", defaults.sound),
                showOnLockScreen = prefs.getBoolean(
                    "${KEY_CAT_PREFIX}${category.key}_lock",
                    defaults.showOnLockScreen
                )
            )
        }
    }

    private fun loadSnoozedConversations(nowMillis: Long = System.currentTimeMillis()): List<SnoozedConversation> {
        val rawIds = prefs.getStringSet(KEY_SNOOZE_IDS, emptySet()).orEmpty()
        val active = mutableListOf<SnoozedConversation>()
        val expired = mutableListOf<String>()
        rawIds.forEach { id ->
            val until = prefs.getLong("$KEY_SNOOZE_UNTIL_PREFIX$id", 0L)
            if (NotificationRules.snoozed(id, until, nowMillis)) {
                val label = prefs.getString("$KEY_SNOOZE_LABEL_PREFIX$id", null)
                    ?.takeIf { it.isNotBlank() } ?: "Conversation"
                active += SnoozedConversation(
                    conversationId = id,
                    label = label,
                    snoozeUntilMillis = until
                )
            } else {
                expired += id
            }
        }
        if (expired.isNotEmpty()) {
            val remaining = rawIds - expired.toSet()
            prefs.edit {
                putStringSet(KEY_SNOOZE_IDS, remaining)
                expired.forEach { id ->
                    remove("$KEY_SNOOZE_UNTIL_PREFIX$id")
                    remove("$KEY_SNOOZE_LABEL_PREFIX$id")
                }
            }
        }
        return active.sortedBy { it.snoozeUntilMillis }
    }

    fun getCategorySettings(category: NotificationCategory): LocalCategorySettings =
        _categorySettings.value[category] ?: defaultFor(category)

    fun updateCategorySettings(
        category: NotificationCategory,
        settings: LocalCategorySettings
    ) {
        prefs.edit {
            putBoolean("${KEY_CAT_PREFIX}${category.key}_banner", settings.banner)
            putBoolean("${KEY_CAT_PREFIX}${category.key}_sound", settings.sound)
            putBoolean("${KEY_CAT_PREFIX}${category.key}_lock", settings.showOnLockScreen)
        }
        _categorySettings.value = _categorySettings.value + (category to settings)
    }

    fun snoozeConversation(
        conversationId: String,
        label: String,
        snoozeUntilMillis: Long
    ) {
        if (conversationId.isBlank()) return
        val currentIds = prefs.getStringSet(KEY_SNOOZE_IDS, emptySet()).orEmpty() + conversationId
        prefs.edit {
            putStringSet(KEY_SNOOZE_IDS, currentIds)
            putLong("$KEY_SNOOZE_UNTIL_PREFIX$conversationId", snoozeUntilMillis)
            putString("$KEY_SNOOZE_LABEL_PREFIX$conversationId", label.ifBlank { "Conversation" })
        }
        _snoozedConversations.value = loadSnoozedConversations()
    }

    fun removeSnooze(conversationId: String) {
        val currentIds = prefs.getStringSet(KEY_SNOOZE_IDS, emptySet()).orEmpty() - conversationId
        prefs.edit {
            putStringSet(KEY_SNOOZE_IDS, currentIds)
            remove("$KEY_SNOOZE_UNTIL_PREFIX$conversationId")
            remove("$KEY_SNOOZE_LABEL_PREFIX$conversationId")
        }
        _snoozedConversations.value = loadSnoozedConversations()
    }

    fun isConversationSnoozed(
        conversationId: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (conversationId.isNullOrBlank()) return false
        val until = prefs.getLong("$KEY_SNOOZE_UNTIL_PREFIX$conversationId", 0L)
        return NotificationRules.snoozed(conversationId, until, nowMillis)
    }

    fun getPermissionAskCount(): Int = prefs.getInt(KEY_PERM_ASK_COUNT, 0)

    fun getLastPermissionAskDate(): String? = prefs.getString(KEY_PERM_LAST_ASK_DATE, null)

    fun recordPermissionAsk(todayDateKey: String) {
        val nextCount = getPermissionAskCount() + 1
        prefs.edit {
            putInt(KEY_PERM_ASK_COUNT, nextCount)
            putString(KEY_PERM_LAST_ASK_DATE, todayDateKey)
        }
    }

    fun hasSentFirstMessage(): Boolean = prefs.getBoolean(KEY_FIRST_MESSAGE_SENT, false)

    fun markFirstMessageSent() {
        if (!hasSentFirstMessage()) {
            prefs.edit { putBoolean(KEY_FIRST_MESSAGE_SENT, true) }
        }
    }

    fun hasOpenedCenter(): Boolean = prefs.getBoolean(KEY_FIRST_CENTER_OPENED, false)

    fun markCenterOpened() {
        if (!hasOpenedCenter()) {
            prefs.edit { putBoolean(KEY_FIRST_CENTER_OPENED, true) }
        }
    }

    fun getLastDailySummaryDay(): String? = prefs.getString(KEY_DAILY_SUMMARY_LAST_DAY, null)

    fun setLastDailySummaryDay(dayKey: String) {
        prefs.edit { putString(KEY_DAILY_SUMMARY_LAST_DAY, dayKey) }
    }

    fun clearForSessionEnd() {
        prefs.edit { clear() }
        _categorySettings.value = loadAllCategories()
        _snoozedConversations.value = emptyList()
    }
}

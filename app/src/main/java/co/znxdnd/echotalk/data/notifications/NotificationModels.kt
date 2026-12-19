package co.znxdnd.echotalk.data.notifications

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class NotificationCategory(val key: String, val label: String) {
    MESSAGE("message", "Messages"),
    MESSAGE_REQUEST("message_request", "Message requests"),
    CALL("call", "Calls"),
    FRIEND("friend", "Friends"),
    VERIFICATION("verification", "Verification"),
    FORUM("forum", "Forums"),
    LETTER("letter", "Letters"),
    COMMUNITY("community", "Communities"),
    SYSTEM("system", "Announcements");

    companion object {
        fun fromKey(key: String?): NotificationCategory =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: SYSTEM

        fun defaultCategoriesMap(): Map<String, Boolean> = entries.associate { it.key to true }
    }
}

@Serializable
data class NotificationRow(
    val id: String,
    @SerialName("recipient_id") val recipientId: String = "",
    val category: String = NotificationCategory.SYSTEM.key,
    @SerialName("actor_id") val actorId: String? = null,
    @SerialName("actor_name") val actorName: String? = null,
    @SerialName("target_type") val targetType: String = "system",
    @SerialName("target_id") val targetId: String? = null,
    @SerialName("group_key") val groupKey: String? = null,
    @SerialName("unread_count") val unreadCount: Int = 1,
    val priority: String = "normal",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("archived_at") val archivedAt: String? = null
) {
    val categoryEnum: NotificationCategory
        get() = NotificationCategory.fromKey(category)

    val isUnread: Boolean
        get() = readAt.isNullOrBlank()

    val isHighPriority: Boolean
        get() = priority.equals("high", ignoreCase = true) ||
            priority.equals("urgent", ignoreCase = true) ||
            priority == "1" ||
            priority == "2"
}

@Serializable
data class NotificationPreferencesRow(
    val categories: Map<String, Boolean> = NotificationCategory.defaultCategoriesMap(),
    @SerialName("quiet_enabled") val quietEnabled: Boolean = false,
    @SerialName("quiet_start") val quietStart: Int = 23 * 60,
    @SerialName("quiet_end") val quietEnd: Int = 7 * 60,
    @SerialName("previews_enabled") val previewsEnabled: Boolean = true,
    @SerialName("sound_profile") val soundProfile: String = "soft",
    @SerialName("vibration_profile") val vibrationProfile: String = "short",
    @SerialName("mute_until") val muteUntil: String? = null,
    @SerialName("digest_enabled") val digestEnabled: Boolean = false,
    @SerialName("digest_time") val digestTime: Int = 9 * 60,
    @SerialName("updated_at") val updatedAt: String? = null
)

data class LocalCategorySettings(
    val banner: Boolean,
    val sound: Boolean,
    val showOnLockScreen: Boolean
)

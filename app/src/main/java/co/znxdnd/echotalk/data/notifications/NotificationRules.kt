package co.znxdnd.echotalk.data.notifications

import java.util.Calendar
import java.util.Locale

enum class SoundKind {
    NONE,
    SOFT,
    CLASSIC,
    CALL
}

data class VibrationPatternSpec(
    val pulsesMs: List<Long>,
    val gapMs: Long = 0L
) {
    val pulseCount: Int get() = pulsesMs.size

    fun toWaveformTimings(): LongArray {
        if (pulsesMs.isEmpty()) return LongArray(0)
        if (pulsesMs.size == 1) return longArrayOf(0L, pulsesMs[0])
        val result = mutableListOf(0L)
        pulsesMs.forEachIndexed { index, duration ->
            result += duration
            if (index < pulsesMs.lastIndex) {
                result += gapMs
            }
        }
        return result.toLongArray()
    }
}

object NotificationRules {

    const val CHANNEL_MESSAGES = "echotalk_messages_channel"
    const val CHANNEL_CALLS = "echotalk_calls_channel"
    const val CHANNEL_ROOMS = "echotalk_rooms_channel"
    const val CHANNEL_VERIFICATION = "echotalk_verification_channel"
    const val CHANNEL_SOCIAL = "echotalk_social_channel"
    const val CHANNEL_SYSTEM = "echotalk_system_channel"

    fun groupTitle(
        category: NotificationCategory,
        actorName: String?,
        count: Int,
        friendAccepted: Boolean = false,
        verificationApproved: Boolean? = null,
        announcementTitle: String? = null
    ): String {
        val safeName = actorName?.trim()?.takeIf { it.isNotBlank() } ?: "Someone"
        val safeCount = count.coerceAtLeast(1)
        return when (category) {
            NotificationCategory.MESSAGE -> if (safeCount == 1) {
                "New message from $safeName"
            } else {
                "$safeCount messages from $safeName"
            }
            NotificationCategory.MESSAGE_REQUEST -> "$safeName wants to message you"
            NotificationCategory.CALL -> "Missed voice call"
            NotificationCategory.FRIEND -> if (friendAccepted) {
                "You're now friends with $safeName"
            } else {
                "$safeName sent you a friend request"
            }
            NotificationCategory.VERIFICATION -> if (verificationApproved == false) {
                "Verification not approved"
            } else {
                "Verification approved"
            }
            NotificationCategory.FORUM -> "New reply in a discussion you follow"
            NotificationCategory.LETTER -> "New letter from $safeName"
            NotificationCategory.COMMUNITY -> "New event in a community you joined"
            NotificationCategory.SYSTEM -> announcementTitle?.trim()?.takeIf { it.isNotBlank() } ?: "Announcement"
        }
    }

    fun relativeTime(nowMillis: Long, thenMillis: Long): String {
        val diffMs = (nowMillis - thenMillis).coerceAtLeast(0L)
        val minuteMs = 60_000L
        val hourMs = 60L * minuteMs
        val dayMs = 24L * hourMs
        return when {
            diffMs < minuteMs -> "Just now"
            diffMs < hourMs -> "${diffMs / minuteMs} min ago"
            diffMs < dayMs -> "${diffMs / hourMs} h ago"
            diffMs < 2L * dayMs -> "Yesterday"
            else -> {
                val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
                val thenCal = Calendar.getInstance().apply { timeInMillis = thenMillis }
                val month = thenCal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US)
                    ?: ""
                val day = thenCal.get(Calendar.DAY_OF_MONTH)
                if (nowCal.get(Calendar.YEAR) == thenCal.get(Calendar.YEAR)) {
                    "$month $day".trim()
                } else {
                    "$month $day, ${thenCal.get(Calendar.YEAR)}".trim()
                }
            }
        }
    }

    fun lockScreenText(
        category: NotificationCategory,
        previewsEnabled: Boolean,
        title: String
    ): String {
        if (previewsEnabled) return title
        return when (category) {
            NotificationCategory.MESSAGE -> "New message"
            NotificationCategory.MESSAGE_REQUEST -> "Message request"
            NotificationCategory.CALL -> "Incoming call"
            NotificationCategory.FRIEND -> "Friend request"
            NotificationCategory.VERIFICATION -> "Verification update"
            NotificationCategory.FORUM,
            NotificationCategory.LETTER,
            NotificationCategory.COMMUNITY,
            NotificationCategory.SYSTEM -> "New activity"
        }
    }

    fun channelFor(category: NotificationCategory): String = when (category) {
        NotificationCategory.MESSAGE,
        NotificationCategory.MESSAGE_REQUEST -> CHANNEL_MESSAGES
        NotificationCategory.CALL -> CHANNEL_CALLS
        NotificationCategory.VERIFICATION -> CHANNEL_VERIFICATION
        NotificationCategory.FRIEND,
        NotificationCategory.FORUM,
        NotificationCategory.LETTER,
        NotificationCategory.COMMUNITY -> CHANNEL_SOCIAL
        NotificationCategory.SYSTEM -> CHANNEL_SYSTEM
    }

    fun pushTypeFor(category: NotificationCategory): String? = when (category) {
        NotificationCategory.MESSAGE -> "dm"
        NotificationCategory.MESSAGE_REQUEST -> "msg_req"
        NotificationCategory.FRIEND -> "conn_req"
        NotificationCategory.CALL -> "incoming_call"
        NotificationCategory.VERIFICATION,
        NotificationCategory.FORUM,
        NotificationCategory.LETTER,
        NotificationCategory.COMMUNITY,
        NotificationCategory.SYSTEM -> null
    }

    fun preferenceKeysFor(category: NotificationCategory): List<String> = when (category) {
        NotificationCategory.MESSAGE -> listOf("notify_direct_messages")
        NotificationCategory.MESSAGE_REQUEST -> listOf("notify_message_requests")
        NotificationCategory.FRIEND -> listOf("notify_connection_requests")
        NotificationCategory.CALL -> listOf("notify_incoming_calls", "notify_missed_calls")
        NotificationCategory.VERIFICATION,
        NotificationCategory.FORUM,
        NotificationCategory.LETTER,
        NotificationCategory.COMMUNITY,
        NotificationCategory.SYSTEM -> emptyList()
    }

    fun soundFor(
        category: NotificationCategory,
        profile: String,
        quietNow: Boolean,
        focusActive: Boolean,
        localSoundOn: Boolean
    ): SoundKind {
        if (category == NotificationCategory.CALL) {
            return SoundKind.CALL
        }
        return when (category) {
            NotificationCategory.MESSAGE,
            NotificationCategory.MESSAGE_REQUEST,
            NotificationCategory.VERIFICATION -> {
                if (quietNow || focusActive || !localSoundOn) {
                    SoundKind.NONE
                } else {
                    when (profile.trim().lowercase(Locale.US)) {
                        "silent" -> SoundKind.NONE
                        "classic" -> SoundKind.CLASSIC
                        else -> SoundKind.SOFT
                    }
                }
            }
            NotificationCategory.FRIEND,
            NotificationCategory.FORUM,
            NotificationCategory.LETTER,
            NotificationCategory.COMMUNITY,
            NotificationCategory.SYSTEM -> SoundKind.NONE
            NotificationCategory.CALL -> SoundKind.CALL
        }
    }

    fun vibrationFor(
        profile: String,
        quietNow: Boolean,
        focusActive: Boolean,
        isCall: Boolean = false
    ): VibrationPatternSpec {
        if (!isCall && (quietNow || focusActive)) {
            return VibrationPatternSpec(emptyList(), 0L)
        }
        return when (profile.trim().lowercase(Locale.US)) {
            "off" -> VibrationPatternSpec(emptyList(), 0L)
            "long" -> VibrationPatternSpec(listOf(40L, 40L), 120L)
            else -> VibrationPatternSpec(listOf(40L), 0L)
        }
    }

    fun snoozed(conversationId: String?, snoozeUntilMillis: Long?, nowMillis: Long): Boolean {
        if (conversationId.isNullOrBlank() || snoozeUntilMillis == null) return false
        return snoozeUntilMillis > nowMillis
    }

    fun isWithinQuietMinutes(minuteOfDay: Int, startMinute: Int, endMinute: Int): Boolean {
        if (startMinute == endMinute) return false
        val m = minuteOfDay.coerceIn(0, 1439)
        val s = startMinute.coerceIn(0, 1439)
        val e = endMinute.coerceIn(0, 1439)
        return if (s < e) {
            m in s until e
        } else {
            m >= s || m < e
        }
    }

    fun formatMinutesOfDay(minutes: Int): String {
        val safe = ((minutes % 1440) + 1440) % 1440
        val h = safe / 60
        val m = safe % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun allowsBannerForCategory(category: NotificationCategory): Boolean = when (category) {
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
}

class BannerThrottle(
    private val globalGapMs: Long = 30_000L,
    private val perGroupGapMs: Long = 120_000L,
    private val maxPerHour: Int = 6
) {
    private var lastGlobalShownMs: Long? = null
    private val lastGroupShownMs = mutableMapOf<String, Long>()
    private val shownWithinHour = mutableListOf<Long>()

    @Synchronized
    fun allow(category: NotificationCategory, groupKey: String?, nowMillis: Long): Boolean {
        if (category == NotificationCategory.CALL) return true
        if (!NotificationRules.allowsBannerForCategory(category)) return false

        prune(nowMillis)
        val lastGlobal = lastGlobalShownMs
        if (lastGlobal != null && (nowMillis - lastGlobal) < globalGapMs) {
            return false
        }
        val cleanGroup = groupKey?.trim()?.takeIf { it.isNotBlank() }
        if (cleanGroup != null) {
            val lastGroup = lastGroupShownMs[cleanGroup]
            if (lastGroup != null && (nowMillis - lastGroup) < perGroupGapMs) {
                return false
            }
        }
        if (shownWithinHour.size >= maxPerHour) {
            return false
        }
        return true
    }

    @Synchronized
    fun record(category: NotificationCategory, groupKey: String?, nowMillis: Long) {
        if (category == NotificationCategory.CALL) return
        prune(nowMillis)
        lastGlobalShownMs = nowMillis
        val cleanGroup = groupKey?.trim()?.takeIf { it.isNotBlank() }
        if (cleanGroup != null) {
            lastGroupShownMs[cleanGroup] = nowMillis
        }
        shownWithinHour += nowMillis
    }

    private fun prune(nowMillis: Long) {
        val cutoff = nowMillis - 3_600_000L
        shownWithinHour.removeAll { it <= cutoff }
    }
}

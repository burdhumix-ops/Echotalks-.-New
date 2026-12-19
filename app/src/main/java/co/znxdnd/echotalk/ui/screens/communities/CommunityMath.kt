package co.znxdnd.echotalk.ui.screens.communities

import co.znxdnd.echotalk.data.experience.ExperienceCatalog
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone

data class EventFormattedTimes(
    val eventZoneLabel: String,
    val deviceZoneLabel: String,
    val isSameZone: Boolean
)

object CommunityMath {
    const val MIN_POLL_OPTIONS = 2
    const val MAX_POLL_OPTIONS = 6
    const val STORAGE_BUCKET_COMMUNITY_MEDIA = "community-media"

    val CATEGORIES = ExperienceCatalog.interests

    fun categoryLabel(categoryId: String): String =
        CATEGORIES.firstOrNull { it.id == categoryId }?.label
            ?: categoryId.replace('_', ' ').replaceFirstChar { it.titlecase(Locale.getDefault()) }

    fun pollOptionPercent(votes: Int, totalVotes: Int): Int {
        if (totalVotes <= 0 || votes <= 0) return 0
        return ((votes * 100.0) / totalVotes).toInt().coerceIn(0, 100)
    }

    fun isValidPollDraft(question: String, options: List<String>): Boolean {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty() || cleanQuestion.length > 240) return false
        val cleaned = options.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.size !in MIN_POLL_OPTIONS..MAX_POLL_OPTIONS) return false
        if (cleaned.any { it.length > 100 }) return false
        return cleaned.map { it.lowercase(Locale.US) }.distinct().size == cleaned.size
    }

    fun formatEventTimes(
        startsAtIso: String,
        eventTimezoneId: String,
        deviceTimeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): EventFormattedTimes? {
        val instant = runCatching { Instant.parse(startsAtIso) }.getOrNull() ?: return null
        val eventZone = runCatching { ZoneId.of(eventTimezoneId.ifBlank { "UTC" }) }
            .getOrElse { ZoneId.of("UTC") }
        val deviceZone = deviceTimeZone.toZoneId()
        val formatter = DateTimeFormatter.ofPattern("EEE, MMM d • h:mm a z", locale)

        val inEventZone = ZonedDateTime.ofInstant(instant, eventZone).format(formatter)
        val inDeviceZone = ZonedDateTime.ofInstant(instant, deviceZone).format(formatter)
        val sameOffset = eventZone.rules.getOffset(instant) == deviceZone.rules.getOffset(instant)
        return EventFormattedTimes(
            eventZoneLabel = inEventZone,
            deviceZoneLabel = inDeviceZone,
            isSameZone = sameOffset
        )
    }

    fun mapCommunityError(rawMessage: String?): String {
        val msg = rawMessage.orEmpty()
        return when {
            msg.contains("OWNER_MUST_TRANSFER_BEFORE_LEAVING") ->
                "Transfer ownership before leaving."
            msg.contains("RATE_LIMIT_EXCEEDED") ->
                "You are doing that too quickly. Please wait a bit and try again."
            msg.contains("Community name must be", ignoreCase = true) ->
                "Community name must be between 3 and 80 characters."
            msg.contains("Polls require", ignoreCase = true) ->
                "Polls require between 2 and 6 options."
            msg.contains("Join this community", ignoreCase = true) ->
                "Join this community first to participate."
            else -> "Something went wrong. Please try again."
        }
    }
}

package co.znxdnd.echotalk.data.milestones

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class MilestoneStep(
    val daysRequired: Int,
    val label: String
)

data class FriendMilestoneProgress(
    val daysTogether: Int,
    val friendsSinceFormatted: String,
    val currentMilestoneLabel: String?,
    val nextMilestoneLabel: String?,
    val daysUntilNextMilestone: Int?
)

object MilestoneMath {
    private const val MILLIS_PER_DAY = 86_400_000L

    val MILESTONE_STEPS: List<MilestoneStep> = listOf(
        MilestoneStep(7, "1 Week"),
        MilestoneStep(30, "1 Month"),
        MilestoneStep(100, "100 Days"),
        MilestoneStep(180, "6 Months"),
        MilestoneStep(365, "1 Year"),
        MilestoneStep(730, "2 Years"),
        MilestoneStep(1095, "3 Years")
    )

    fun daysBetween(startMillis: Long, endMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        if (endMillis <= startMillis) return 0
        val startCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = startMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = endMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diff = endCal.timeInMillis - startCal.timeInMillis
        if (diff <= 0L) return 0
        return ((diff + MILLIS_PER_DAY / 2L) / MILLIS_PER_DAY).toInt().coerceAtLeast(0)
    }

    fun formatFriendsSince(
        startMillis: Long,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val formatter = SimpleDateFormat("MMM d, yyyy", locale).apply {
            this.timeZone = timeZone
        }
        return formatter.format(Date(startMillis))
    }

    fun computeProgress(
        friendsSinceMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): FriendMilestoneProgress {
        val days = daysBetween(friendsSinceMillis, nowMillis, timeZone)
        val current = MILESTONE_STEPS.lastOrNull { days >= it.daysRequired }?.label
        val next = MILESTONE_STEPS.firstOrNull { days < it.daysRequired }
        return FriendMilestoneProgress(
            daysTogether = days,
            friendsSinceFormatted = formatFriendsSince(friendsSinceMillis, locale, timeZone),
            currentMilestoneLabel = current,
            nextMilestoneLabel = next?.label,
            daysUntilNextMilestone = next?.let { (it.daysRequired - days).coerceAtLeast(1) }
        )
    }

    fun formatDurationLabel(daysTogether: Int): String = when {
        daysTogether <= 0 -> "Friends today"
        daysTogether == 1 -> "1 day as friends"
        else -> "$daysTogether days as friends"
    }
}

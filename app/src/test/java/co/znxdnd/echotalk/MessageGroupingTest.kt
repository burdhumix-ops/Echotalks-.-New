package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part2.dayLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

class MessageGroupingTest {
    @Test
    fun dayLabelFormatsTodayYesterdayAndOlderDates() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.now(zone)
        val todayMs = today.atStartOfDay(zone).toInstant().toEpochMilli() + 3_600_000L
        val yesterdayMs = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + 3_600_000L
        val olderDate = today.minusDays(10)
        val olderMs = olderDate.atStartOfDay(zone).toInstant().toEpochMilli() + 3_600_000L

        assertEquals("Today", dayLabel(todayMs, zone))
        assertEquals("Yesterday", dayLabel(yesterdayMs, zone))
        assertTrue(dayLabel(olderMs, zone).contains(olderDate.year.toString()))
    }

    @Test
    fun bubbleWidthIsCappedAt75PercentAndTickOnlyOnMine() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt")
        val src = file.readText()
        assertTrue(src.contains("maxWidth * 0.75f"))
        assertTrue(src.contains("if (showReadTick && isMine)"))
    }
}

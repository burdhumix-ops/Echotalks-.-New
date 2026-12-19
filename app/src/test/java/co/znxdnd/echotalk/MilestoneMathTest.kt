package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.milestones.MilestoneMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class MilestoneMathTest {

    @Test
    fun `daysBetween calculates calendar days accurately`() {
        val tz = TimeZone.getTimeZone("UTC")
        val start = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JANUARY, 1, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JANUARY, 31, 18, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals(30, MilestoneMath.daysBetween(start, end, tz))
        assertEquals(0, MilestoneMath.daysBetween(end, start, tz))
    }

    @Test
    fun `computeProgress identifies current and next milestone`() {
        val tz = TimeZone.getTimeZone("UTC")
        val start = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JANUARY, 1, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val day15 = start + 15L * 86_400_000L

        val progress = MilestoneMath.computeProgress(start, day15, Locale.US, tz)
        assertEquals(15, progress.daysTogether)
        assertEquals("Jan 1, 2026", progress.friendsSinceFormatted)
        assertEquals("1 Week", progress.currentMilestoneLabel)
        assertEquals("1 Month", progress.nextMilestoneLabel)
        assertEquals(15, progress.daysUntilNextMilestone)
    }

    @Test
    fun `computeProgress returns null next milestone after 3 years`() {
        val tz = TimeZone.getTimeZone("UTC")
        val start = Calendar.getInstance(tz).apply {
            set(2022, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val later = start + 1200L * 86_400_000L

        val progress = MilestoneMath.computeProgress(start, later, Locale.US, tz)
        assertEquals("3 Years", progress.currentMilestoneLabel)
        assertNull(progress.nextMilestoneLabel)
        assertNull(progress.daysUntilNextMilestone)
    }
}

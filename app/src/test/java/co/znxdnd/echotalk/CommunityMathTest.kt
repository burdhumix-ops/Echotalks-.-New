package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.communities.CommunityMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class CommunityMathTest {

    @Test
    fun `categories contain exactly 16 unique items`() {
        assertEquals(16, CommunityMath.CATEGORIES.size)
        assertEquals(16, CommunityMath.CATEGORIES.map { it.id }.toSet().size)
    }

    @Test
    fun `poll percentage handles zero and normal counts cleanly`() {
        assertEquals(0, CommunityMath.pollOptionPercent(0, 0))
        assertEquals(0, CommunityMath.pollOptionPercent(2, 0))
        assertEquals(25, CommunityMath.pollOptionPercent(1, 4))
        assertEquals(75, CommunityMath.pollOptionPercent(3, 4))
    }

    @Test
    fun `poll draft enforces 2 to 6 unique non-blank options`() {
        assertFalse(CommunityMath.isValidPollDraft("Best time?", listOf("Morning")))
        assertFalse(CommunityMath.isValidPollDraft("Best time?", listOf("Morning", "morning")))
        assertFalse(CommunityMath.isValidPollDraft("", listOf("A", "B")))
        assertTrue(CommunityMath.isValidPollDraft("Best time?", listOf("Morning", "Evening")))
        assertFalse(
            CommunityMath.isValidPollDraft(
                "Too many",
                listOf("1", "2", "3", "4", "5", "6", "7")
            )
        )
    }

    @Test
    fun `formats event in both event timezone and device timezone`() {
        val formatted = CommunityMath.formatEventTimes(
            startsAtIso = "2026-06-15T18:00:00Z",
            eventTimezoneId = "America/New_York",
            deviceTimeZone = TimeZone.getTimeZone("Asia/Karachi"),
            locale = Locale.US
        )
        assertNotNull(formatted)
        assertFalse(formatted!!.isSameZone)
        assertTrue(formatted.eventZoneLabel.contains("2:00 PM"))
        assertTrue(formatted.deviceZoneLabel.contains("11:00 PM"))
    }

    @Test
    fun `owner leaving error maps to expected user message`() {
        assertEquals(
            "Transfer ownership before leaving.",
            CommunityMath.mapCommunityError("ERROR: OWNER_MUST_TRANSFER_BEFORE_LEAVING")
        )
    }
}

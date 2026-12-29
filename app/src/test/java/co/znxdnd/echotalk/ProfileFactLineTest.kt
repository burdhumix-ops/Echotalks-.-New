package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.formatProfileFactLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileFactLineTest {

    @Test
    fun formatsCompactUsernameAndJoinedMonthYearSingleLine() {
        val line = formatProfileFactLine(" @Maya_Lin ", 1_700_000_000_000L)
        assertTrue(line.startsWith("@maya_lin · Joined "))
        assertFalse(line.contains("Followers"))
        assertFalse(line.contains("Friends:"))
        assertEquals("@maya_lin", formatProfileFactLine("maya_lin", null))
        assertEquals("", formatProfileFactLine("", null))
    }
}

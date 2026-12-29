package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileDetailRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class BadgesRowTest {
    @Test
    fun memberSinceChipAppearsOnlyForAccountsOlderThanOneYear() {
        val now = 1_767_000_000_000L
        val sixMonthsAgo = now - (180L * 24L * 60L * 60L * 1000L)
        val twoYearsAgo = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.YEAR, -2)
        }.timeInMillis
        val expectedYear = Calendar.getInstance().apply { timeInMillis = twoYearsAgo }.get(Calendar.YEAR)

        assertNull(ProfileDetailRules.memberSinceYearChip(sixMonthsAgo, nowMillis = now))
        assertEquals("Member since $expectedYear", ProfileDetailRules.memberSinceYearChip(twoYearsAgo, nowMillis = now))
    }
}

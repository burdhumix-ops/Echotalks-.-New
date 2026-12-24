package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.parseLastSeenVisibility
import co.znxdnd.echotalk.data.presence.PresenceVisibility
import org.junit.Assert.assertEquals
import org.junit.Test

class LastSeenRuleTest {
    @Test
    fun mapsEveryoneFriendsAndNobodyPresenceVisibility() {
        assertEquals(PresenceVisibility.EVERYONE, parseLastSeenVisibility("everyone"))
        assertEquals(PresenceVisibility.FRIENDS, parseLastSeenVisibility("friends"))
        assertEquals(PresenceVisibility.NOBODY, parseLastSeenVisibility("nobody"))
        assertEquals(PresenceVisibility.EVERYONE, parseLastSeenVisibility(null))
    }
}

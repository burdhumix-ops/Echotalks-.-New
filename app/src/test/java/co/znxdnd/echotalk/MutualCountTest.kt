package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.FriendFactsRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MutualCountTest {

    @Test
    fun showsNumericCountOnlyWhenFriendsAndCountPositive() {
        assertEquals("Mutual friends: 4", FriendFactsRules.formatMutualFriendsCount(isFriend = true, count = 4))
        assertNull(FriendFactsRules.formatMutualFriendsCount(isFriend = true, count = 0))
        assertNull(FriendFactsRules.formatMutualFriendsCount(isFriend = false, count = 4))
    }
}

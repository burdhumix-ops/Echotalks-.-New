package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import co.znxdnd.echotalk.ui.screens.profile.FriendFactsBar
import co.znxdnd.echotalk.ui.screens.profile.FriendFactsRules
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FriendSinceTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun formatsFriendsSinceOnlyWhenAccepted() {
        val text = FriendFactsRules.formatFriendsSince("2025-11-12T10:15:30Z")
        assertTrue(text?.startsWith("Friends since ") == true)
        assertNull(FriendFactsRules.formatFriendsSince(null))
        assertNull(FriendFactsRules.formatFriendsSince("invalid"))
    }

    @Test
    fun hidesFriendsSinceForNonFriendsAndShowsForFriends() {
        composeTestRule.setContent {
            EchoTalkTheme {
                FriendFactsBar(
                    isFriend = false,
                    acceptedAtIso = "2025-11-12T10:15:30Z",
                    mutualCount = 3
                )
            }
        }
        composeTestRule.onNodeWithTag("friend_facts_bar").assertDoesNotExist()
    }

    @Test
    fun displaysFriendsSinceForFriends() {
        composeTestRule.setContent {
            EchoTalkTheme {
                FriendFactsBar(
                    isFriend = true,
                    acceptedAtIso = "2025-11-12T10:15:30Z",
                    mutualCount = 0
                )
            }
        }
        composeTestRule.onNodeWithTag("friend_facts_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Friends since", substring = true).assertIsDisplayed()
    }
}

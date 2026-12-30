package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.discover.DiscoverProfileCard
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiscoverFriendLabelTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun acceptedFriendPillInitialsAndReasonLineRenderOnDiscoverCard() {
        val sampleUser = User(
            id = "u_label_check",
            name = "Maya Patel",
            handle = "@maya",
            isFriend = true,
            friendStatus = "accepted",
            countryCode = "US"
        )
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(200.dp)) {
                    DiscoverProfileCard(
                        user = sampleUser,
                        subtleHint = "Also in Music",
                        onCardClick = {},
                        onLikeClick = {},
                        onAddFriendClick = {},
                        onChallengeClick = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500L)

        composeRule.onNodeWithTag("discover_friend_button_u_label_check").assertIsDisplayed()
        composeRule.onNodeWithText("✓ Friends").assertIsDisplayed()
        composeRule.onNodeWithText("Also in Music").assertIsDisplayed()
    }
}

package co.znxdnd.echotalk

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import co.znxdnd.echotalk.ui.screens.profile.FriendFactsBar
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MutualNameLeakTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun mutualFriendsNeverExposeNamesInRpcOrUi() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendFacts.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendFacts.kt")
        val src = file.readText()
        assertTrue(src.contains("mutual_friend_count"))
        assertFalse(src.contains("mutual_friend_names"))

        composeTestRule.setContent {
            EchoTalkTheme {
                FriendFactsBar(
                    isFriend = true,
                    acceptedAtIso = null,
                    mutualCount = 5
                )
            }
        }
        composeTestRule.onNodeWithText("Mutual friends: 5").assertExists()
    }
}

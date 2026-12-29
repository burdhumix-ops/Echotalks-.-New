package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.screens.profile.AvatarFullScreenViewer
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AvatarViewTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun avatarViewerDisplaysAndClosesCleanlyOnDismissButton() {
        var dismissed = false
        composeTestRule.setContent {
            EchoTalkTheme {
                AvatarFullScreenViewer(
                    avatarUrl = "",
                    displayName = "Maya Lin",
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("avatar_fullscreen_viewer").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Close avatar viewer").performClick()
        assertTrue(dismissed)
    }
}

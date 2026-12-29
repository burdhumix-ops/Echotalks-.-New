package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.screens.profile.SavedMessagesShortcutButton
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SavedShortcutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun clickingSavedMessagesShortcutOpensCollections() {
        var opened = false
        composeTestRule.setContent {
            EchoTalkTheme {
                SavedMessagesShortcutButton(onClick = { opened = true })
            }
        }
        composeTestRule.onNodeWithTag("saved_messages_shortcut_btn").assertIsDisplayed().performClick()
        assertTrue(opened)
    }
}

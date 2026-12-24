package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.components.chat.PinnedMessageBar
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PinnedBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pinnedBarOpensAndUnpinsMessage() {
        var opened = false
        var unpinned = false
        composeRule.setContent {
            MaterialTheme {
                PinnedMessageBar(
                    previewText = "Meet at 7pm",
                    onOpen = { opened = true },
                    onUnpin = { unpinned = true }
                )
            }
        }
        composeRule.onNodeWithText("Meet at 7pm").assertIsDisplayed()
        composeRule.onNodeWithTag("pinned_message_bar").performClick()
        assertTrue(opened)
        composeRule.onNodeWithTag("pinned_message_unpin_button").performClick()
        assertTrue(unpinned)
    }
}

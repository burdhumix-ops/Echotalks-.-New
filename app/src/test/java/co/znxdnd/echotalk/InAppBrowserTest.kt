package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.components.chat.InAppBrowser
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InAppBrowserTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun displaysUrlAndClosesInAppBrowser() {
        var closed = false
        composeRule.setContent {
            MaterialTheme {
                InAppBrowser(url = "https://example.org", onClose = { closed = true })
            }
        }
        composeRule.onNodeWithText("https://example.org").assertIsDisplayed()
        composeRule.onNodeWithTag("in_app_browser_close").performClick()
        assertTrue(closed)
    }
}

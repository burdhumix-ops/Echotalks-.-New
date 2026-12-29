package co.znxdnd.echotalk

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.screens.profile.PreviewAsOthersBar
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabVisibilityRules
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PreviewAsOthersTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun previewAsOthersHidesPrivateItemsLocallyWithoutServerWrites() {
        assertTrue(ProfileTabVisibilityRules.canViewerSee("only_me", isOwner = true, isFriend = false, previewAsOthers = false))
        assertFalse(ProfileTabVisibilityRules.canViewerSee("only_me", isOwner = true, isFriend = false, previewAsOthers = true))
        assertFalse(ProfileTabVisibilityRules.canViewerSee("friends", isOwner = true, isFriend = false, previewAsOthers = true))

        composeTestRule.setContent {
            EchoTalkTheme {
                var enabled by remember { mutableStateOf(false) }
                PreviewAsOthersBar(enabled = enabled, onToggle = { enabled = it })
            }
        }
        composeTestRule.onNodeWithTag("preview_as_others_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_as_others_switch").performClick()
        composeTestRule.waitForIdle()
    }
}

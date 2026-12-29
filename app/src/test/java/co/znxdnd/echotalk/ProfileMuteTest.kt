package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.screens.profile.ProfileMuteOption
import co.znxdnd.echotalk.ui.screens.profile.ProfileMuteSheet
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileMuteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsAllFiveMuteOptionsAndDispatchesSelection() {
        var selected: ProfileMuteOption? = null
        composeTestRule.setContent {
            EchoTalkTheme {
                ProfileMuteSheet(
                    onSelectOption = { selected = it },
                    onDismiss = {}
                )
            }
        }
        listOf("On", "1 hour", "8 hours", "Until tomorrow", "Forever").forEach { label ->
            composeTestRule.onNodeWithText(label).assertIsDisplayed()
        }
        composeTestRule.onNodeWithText("8 hours").performClick()
        assertEquals(ProfileMuteOption.EIGHT_HOURS, selected)
        assertEquals(480, selected?.durationMinutes)
    }
}

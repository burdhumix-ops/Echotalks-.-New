package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import co.znxdnd.echotalk.ui.screens.profile.FriendFactsRules
import co.znxdnd.echotalk.ui.screens.profile.PrivateNoteSheet
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrivateNoteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun clampsNoteAtTwoHundredCharsAndSavesPrivateNote() {
        val longText = "a".repeat(250)
        assertEquals(200, FriendFactsRules.clampPrivateNote(longText).length)

        var savedNote: String? = null
        composeTestRule.setContent {
            EchoTalkTheme {
                PrivateNoteSheet(
                    initialNote = "",
                    onSave = { savedNote = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Only you can see this note.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("private_note_input").performTextReplacement(longText)
        composeTestRule.onNodeWithTag("private_note_save_btn").performClick()
        assertEquals(200, savedNote?.length)
    }
}

package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.components.PhotoEditorDialog
import co.znxdnd.echotalk.ui.components.ViewOnceViewerDialog
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import co.znxdnd.echotalk.ui.theme.ThemeManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class PhotoEditorAndViewOnceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun resetTheme() {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        co.znxdnd.echotalk.data.repository.EchoTalkRepository.getInstance().resetForTesting()
        ThemeManager.setTheme(AppTheme.IOS_GLASS)
        co.znxdnd.echotalk.ui.components.EchoAnimations.reduceMotionGlobal = true
    }

    @org.junit.After
    fun tearDown() {
        co.znxdnd.echotalk.data.repository.EchoTalkRepository.getInstance().resetForTesting()
        co.znxdnd.echotalk.ui.components.EchoAnimations.reduceMotionGlobal = false
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    @Test
    fun `photo editor shows discard confirmation when closing with unsaved edits`() {
        var dismissed = false
        composeRule.setContent {
            EchoTalkTheme {
                PhotoEditorDialog(
                    onSend = {},
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        // Apply an edit (Rotate 90 in Crop tab)
        composeRule.onNodeWithTag("photo_editor_tab_crop").performClick()
        composeRule.onNodeWithTag("photo_editor_rotate_90").performClick()

        // Closing prompts Discard changes?
        composeRule.onNodeWithTag("photo_editor_close").performClick()
        composeRule.onNodeWithText("Discard changes?").assertIsDisplayed()

        // Keep editing cancels discard
        composeRule.onNodeWithTag("photo_editor_keep_editing").performClick()
        assertFalse(dismissed)

        // Closing again and confirming Discard dismisses
        composeRule.onNodeWithTag("photo_editor_close").performClick()
        composeRule.onNodeWithTag("photo_editor_discard_confirm").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `photo editor adjust tab exposes brightness fade and auto enhance`() {
        composeRule.setContent {
            EchoTalkTheme {
                PhotoEditorDialog(
                    onSend = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("photo_editor_tab_adjust").performClick()
        composeRule.onNodeWithTag("photo_editor_adjust_chips").performScrollToNode(hasText("Brightness"))
        composeRule.onNodeWithText("Brightness").performClick()
        composeRule.onNodeWithTag("photo_editor_adjust_chips").performScrollToNode(hasText("Fade"))
        composeRule.onNodeWithText("Fade").performClick()
        composeRule.onNodeWithTag("photo_editor_auto_enhance").performClick()
        composeRule.onNodeWithText("100%").assertIsDisplayed()
    }

    @Test
    fun `view once viewer displays calm copy and done button burns once`() {
        var burnCount = 0
        var dismissCount = 0

        composeRule.setContent {
            EchoTalkTheme {
                ViewOnceViewerDialog(
                    senderName = "Lucas",
                    mediaUrl = null,
                    onBurned = { burnCount++ },
                    onDismiss = { dismissCount++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Photo from Lucas").assertIsDisplayed()
        composeRule.onNodeWithText("Disappears when you close or when the timer ends.").assertIsDisplayed()
        composeRule.onNodeWithText("Screenshots are blocked").assertIsDisplayed()

        composeRule.onNodeWithTag("view_once_done_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, burnCount)
        assertEquals(1, dismissCount)
    }
}

package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.dms.SwipeRevealRow
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class DmSwipeRevealTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun leftSwipeRevealsActionsWithoutAutoCommitUntilExplicitTap() {
        var isOpen = false
        var pinned = false
        var muted = false
        var archived = false
        var deleted = false

        composeRule.setContent {
            EchoTalkTheme {
                var openState by remember { mutableStateOf(false) }
                Box(modifier = Modifier.width(360.dp)) {
                    SwipeRevealRow(
                        itemId = "u_swipe",
                        isOpen = openState,
                        isPinned = false,
                        isMuted = false,
                        isArchived = false,
                        onOpenChange = {
                            openState = it
                            isOpen = it
                        },
                        onPin = { pinned = true },
                        onMute = { muted = true },
                        onArchive = { archived = true },
                        onDelete = { deleted = true }
                    ) {
                        Text("Conversation Row", modifier = Modifier.width(360.dp))
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("swipe_reveal_row_u_swipe").performTouchInput {
            swipeLeft(startX = width * 0.9f, endX = width * 0.2f, durationMillis = 120)
        }
        composeRule.waitForIdle()

        assertTrue("Expected left swipe to open reveal tray", isOpen)
        assertFalse("Swiping must never auto-commit Pin", pinned)
        assertFalse("Swiping must never auto-commit Mute", muted)
        assertFalse("Swiping must never auto-commit Archive", archived)
        assertFalse("Swiping must never auto-commit Delete", deleted)

        composeRule.onNodeWithTag("swipe_action_pin_u_swipe").assertIsDisplayed()
        composeRule.onNodeWithTag("swipe_action_mute_u_swipe").assertIsDisplayed()
        composeRule.onNodeWithTag("swipe_action_archive_u_swipe").assertIsDisplayed()
        composeRule.onNodeWithTag("swipe_action_delete_u_swipe").assertIsDisplayed()

        composeRule.onNodeWithTag("swipe_action_archive_u_swipe").performClick()
        composeRule.waitForIdle()
        assertTrue("Tapping Archive button should trigger archive callback", archived)
        assertFalse("Tapping Archive should not trigger Delete", deleted)
    }
}

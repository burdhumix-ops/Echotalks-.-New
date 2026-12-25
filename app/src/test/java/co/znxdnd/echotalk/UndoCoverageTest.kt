package co.znxdnd.echotalk

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.components.UNDO_SNACKBAR_DURATION_MS
import co.znxdnd.echotalk.ui.components.showUndo
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class UndoCoverageTest {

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
    fun uniformUndoWindowIs5SecondsAndExecutesRestoreOnActionClick() {
        assertEquals(5_000L, UNDO_SNACKBAR_DURATION_MS)
        var restored = false
        lateinit var hostState: SnackbarHostState
        lateinit var scope: CoroutineScope

        composeRule.setContent {
            EchoTalkTheme {
                hostState = remember { SnackbarHostState() }
                scope = rememberCoroutineScope()
                SnackbarHost(hostState = hostState)
            }
        }
        composeRule.waitForIdle()

        scope.launch {
            showUndo(
                hostState = hostState,
                message = "Chat archived",
                durationMs = UNDO_SNACKBAR_DURATION_MS,
                onUndo = { restored = true }
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Chat archived").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitForIdle()
        assertTrue("Expected tapping Undo snackbar action to restore item", restored)
    }
}

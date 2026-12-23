package co.znxdnd.echotalk

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.ui.FloatingLivingCompanionOverlay
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClimbVisibilityTest {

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
    fun `stepFrame pauses cleanly when companion is invisible or backgrounded`() {
        val controller = LivingCompanionController.createForTesting()
        controller.setCompanionEnabled(true)
        controller.setCharacterVisible(false)
        val hiddenPoseBefore = controller.poseState.value
        repeat(10) { controller.stepFrame(0.016f, isMotionReduced = false, isLiteQuality = false) }
        assertEquals(hiddenPoseBefore, controller.poseState.value)

        controller.setCharacterVisible(true)
        controller.onAppBackgrounded()
        val bgPoseBefore = controller.poseState.value
        repeat(10) { controller.stepFrame(0.016f, isMotionReduced = false, isLiteQuality = false) }
        assertEquals(bgPoseBefore, controller.poseState.value)
    }

    @Test
    fun `floating overlay renders companion stage when enabled and unmounts when disabled`() {
        val controller = LivingCompanionController.createForTesting()
        controller.setCompanionEnabled(true)
        controller.setCharacterVisible(true)
        controller.onAppForegrounded()

        composeRule.setContent {
            EchoTalkTheme {
                FloatingLivingCompanionOverlay(
                    controller = controller,
                    isImmersiveScreen = false,
                    isPaused = false,
                    onOpenStudio = {}
                )
            }
        }

        composeRule.onNodeWithTag("living_companion_overlay_container").assertExists()
        composeRule.onNodeWithTag("living_companion_stage").assertExists()

        controller.setCompanionEnabled(false)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("living_companion_overlay_container").assertDoesNotExist()
    }
}

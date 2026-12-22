package co.znxdnd.echotalk

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.components.TelegramInputBar
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class SingleInputBarTest {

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
    fun composerRendersSingleInputFieldAndSingleAttachmentButton() {
        composeRule.setContent {
            EchoTalkTheme {
                TelegramInputBar(
                    messageText = "",
                    onMessageChange = {},
                    onSendMessage = {},
                    onSendLike = {},
                    onOpenStickerDrawer = {},
                    isSendViewOnce = false,
                    onToggleViewOnce = {},
                    onOpenPhotoEditor = {},
                    onOpenDoodle = {},
                    onToggleVoiceRecording = {},
                    isRecording = false,
                    onOpenGameChallenge = {},
                    onOpenMusicPicker = {},
                    onOpenGallery = {},
                    isInputBlocked = false,
                    surfaceIdPrefix = "dm"
                )
            }
        }

        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onAllNodesWithTag("dm_composer_input").assertCountEquals(1)
        composeRule.onAllNodesWithTag("dm_attachment_button").assertCountEquals(1)
        composeRule.onNodeWithTag("dm_composer_input").assertIsDisplayed()
        composeRule.onNodeWithTag("dm_attachment_button").assertIsDisplayed()

        // Tapping "+" opens the expandable attachment tools without spawning a second composer bar
        composeRule.onNodeWithTag("dm_attachment_button").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onAllNodesWithTag("dm_composer_input").assertCountEquals(1)
    }
}

package co.znxdnd.echotalk

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.components.OfflineStatusBanner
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
@Config(sdk = [36], application = EchoTalkApplication::class)
class OfflineBannerTest {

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
    fun offlineBannerDisplaysMessageRetriesCleanlyAndHidesWhenOnline() {
        var visible by mutableStateOf(true)
        var reconnecting by mutableStateOf(false)
        var retries = 0

        composeRule.setContent {
            EchoTalkTheme {
                OfflineStatusBanner(
                    visible = visible,
                    isReconnecting = reconnecting,
                    onRetry = {
                        retries++
                        reconnecting = true
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_cached_banner").assertIsDisplayed()
        composeRule.onNodeWithText("You're offline. Messages will send when you reconnect.").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_retry_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, retries)
        composeRule.onNodeWithTag("offline_retry_progress").assertIsDisplayed()

        visible = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_cached_banner").assertDoesNotExist()
    }
}

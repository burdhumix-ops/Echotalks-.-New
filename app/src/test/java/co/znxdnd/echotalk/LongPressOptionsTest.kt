package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.DMsScreen
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class LongPressOptionsTest {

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
    fun longPressOnDmRowOpensActionSheetWithPinMuteArchiveDelete() {
        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-long-press")
        val partner = repo.users.value.first { it.id != repo.currentUser.value.id && it.isFriend }

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(390.dp).height(844.dp)) {
                    DMsScreen(
                        repository = repo,
                        onLaunchGameChallenge = { _, _ -> },
                        onViewProfile = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dm_row_${partner.id}").performTouchInput {
            longClick()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dm_partner_actions_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Pin chat").assertIsDisplayed()
        composeRule.onNodeWithText("Mute notifications").assertIsDisplayed()
        composeRule.onNodeWithText("Archive chat").assertIsDisplayed()
        composeRule.onNodeWithText("Delete chat").assertIsDisplayed()
    }
}

package co.znxdnd.echotalk

import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.DMsScreen
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class BackStackTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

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
    fun systemBackInsideOpenDmThreadReturnsCleanlyToInboxWithoutExitingActivity() {
        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-backstack")
        val partner = repo.users.value.first { it.id != repo.currentUser.value.id && it.isFriend }
        repo.setActivePartner(partner.id)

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
        composeRule.onNodeWithTag("dm_header_back_button").assertIsDisplayed()

        composeRule.runOnUiThread {
            val dispatcher: OnBackPressedDispatcher = composeRule.activity.onBackPressedDispatcher
            dispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        assertNull("Back press from active DM conversation should clear activePartnerId", repo.activePartnerId.value)
        composeRule.onNodeWithTag("dm_row_${partner.id}").assertIsDisplayed()
    }
}

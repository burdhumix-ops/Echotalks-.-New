package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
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
class SearchEmptyTest {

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
    fun unmatchedSearchShowsEmptyStateAndClearButtonRestoresConversationList() {
        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-search-empty")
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

        composeRule.onNodeWithTag("dm_inbox_search_input")
            .performTextReplacement("zzz_unmatched_query_999")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No results found").assertIsDisplayed()
        composeRule.onNodeWithTag("dm_inbox_search_clear_button").assertIsDisplayed()
        composeRule.onNodeWithTag("dm_inbox_search_clear_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dm_row_${partner.id}").assertIsDisplayed()
    }
}

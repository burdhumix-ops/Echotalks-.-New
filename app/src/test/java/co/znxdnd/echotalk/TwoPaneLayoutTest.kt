package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.layout.WindowWidthClass
import co.znxdnd.echotalk.ui.layout.computeAdaptiveLayoutState
import co.znxdnd.echotalk.ui.screens.DMsScreen
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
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
@Config(sdk = [36], qualifiers = "w840dp-h900dp", application = EchoTalkApplication::class)
class TwoPaneLayoutTest {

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
    fun windowSizeClassesActivateTwoPaneOnMediumAndExpandedWidths() {
        val phone = computeAdaptiveLayoutState(widthDp = 390.dp, heightDp = 844.dp)
        assertEquals(WindowWidthClass.COMPACT, phone.widthClass)
        assertFalse(phone.isTwoPaneSplit)

        val foldable = computeAdaptiveLayoutState(widthDp = 640.dp, heightDp = 800.dp)
        assertEquals(WindowWidthClass.MEDIUM, foldable.widthClass)
        assertTrue(foldable.isTwoPaneSplit)

        val tablet = computeAdaptiveLayoutState(widthDp = 840.dp, heightDp = 900.dp)
        assertEquals(WindowWidthClass.EXPANDED, tablet.widthClass)
        assertTrue(tablet.isTwoPaneSplit)
    }

    @Test
    fun expandedTabletScreenShowsInboxListAndOpenConversationTogether() {
        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-tablet-split")
        val partner = repo.users.value.first { it.id != repo.currentUser.value.id && it.isFriend }
        repo.setActivePartner(partner.id)

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(840.dp).height(900.dp)) {
                    DMsScreen(
                        repository = repo,
                        onLaunchGameChallenge = { _, _ -> },
                        onViewProfile = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Inbox list row AND conversation composer/status are displayed side-by-side
        composeRule.onNodeWithTag("dm_row_${partner.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_header_online_status", useUnmergedTree = true).assertIsDisplayed()
        repo.setActivePartner(null)
    }
}

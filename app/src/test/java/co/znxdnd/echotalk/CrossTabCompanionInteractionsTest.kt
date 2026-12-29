package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabCompanionCard
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabRules
import co.znxdnd.echotalk.companion.ruby.RubyPrefsStore
import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.RubyState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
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
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class CrossTabCompanionInteractionsTest {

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
    fun rubyAndAidenNeverShowSimultaneously() {
        assertFalse(RubyCrossTabRules.shouldShowCard(rubyVisitsEnabled = true, aidenOverlayVisible = true))
        assertFalse(RubyCrossTabRules.shouldShowCard(rubyVisitsEnabled = false, aidenOverlayVisible = false))
        assertTrue(RubyCrossTabRules.shouldShowCard(rubyVisitsEnabled = true, aidenOverlayVisible = false))
    }

    @Test
    fun rubySafetyInvariantsAndCompanionBadgeHoldAcrossTabs() {
        assertEquals("Companion", RubySpec.LABEL)
        assertEquals(24, RubySpec.AGE_YEARS)
        assertTrue(RubyCrossTabRules.isStrictlyCompanionLabel(RubySpec.LABEL))
        assertFalse(RubyCrossTabRules.isStrictlyCompanionLabel("Friend"))
        assertFalse(RubyCrossTabRules.isStrictlyCompanionLabel("User"))

        listOf("discover", "rooms", "moments", "arcade", "profile").forEach { tab ->
            val cue = RubyCrossTabRules.tabCue(tab, chapterNumber = 2, chapterTitle = "Lantern Walk")
            assertTrue("Expected non-blank cue for $tab", cue.isNotBlank())
        }
    }

    @Test
    fun rubyCrossTabCardHidesWhenAidenVisibleAndRendersTalkWith48dpTargetOtherwise() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        RubyPrefsStore.save(context, RubyState(points = 18))
        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-crosstab")
        val initialUserCount = repo.users.value.size
        val initialDmKeys = repo.dms.value.keys.toSet()

        var openedTab: String? = null

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(390.dp).height(844.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        RubyCrossTabCompanionCard(
                            tabId = "discover",
                            rubyVisitsEnabled = true,
                            aidenOverlayVisible = true,
                            onOpenRubyChat = { openedTab = "discover_hidden" }
                        )
                        RubyCrossTabCompanionCard(
                            tabId = "rooms",
                            rubyVisitsEnabled = true,
                            aidenOverlayVisible = false,
                            onOpenRubyChat = { openedTab = "rooms" }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ruby_crosstab_card_discover").assertDoesNotExist()
        composeRule.onNodeWithTag("ruby_crosstab_card_rooms").assertIsDisplayed()
        composeRule.onNodeWithTag("ruby_crosstab_badge_rooms", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Companion", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("ruby_crosstab_talk_btn_rooms", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertEquals("rooms", openedTab)
        assertEquals(initialUserCount, repo.users.value.size)
        assertEquals(initialDmKeys, repo.dms.value.keys)
        assertFalse(repo.users.value.any { it.name.equals("Ruby", ignoreCase = true) })
    }
}

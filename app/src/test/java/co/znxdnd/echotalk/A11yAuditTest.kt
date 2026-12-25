package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.DMsScreen
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class A11yAuditTest {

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
    fun primaryHeaderAndChatActionsMeet48dpTouchTargetsAndExposeContentDescriptions() {
        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-a11y-audit")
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

        val targets = listOf(
            "dm_header_back_button",
            "dm_audio_call_button",
            "dm_video_call_button",
            "dm_header_overflow_button"
        )
        targets.forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            val w = bounds.right - bounds.left
            val h = bounds.bottom - bounds.top
            assertTrue("Expected $tag width >= 48dp, was $w", w >= 48.dp)
            assertTrue("Expected $tag height >= 48dp, was $h", h >= 48.dp)
        }

        composeRule.onNodeWithContentDescription("Back to inbox").assertExists()
        composeRule.onNodeWithContentDescription("Audio call").assertExists()
        composeRule.onNodeWithContentDescription("Video call").assertExists()
        composeRule.onNodeWithContentDescription("Conversation options").assertExists()

        repo.setActivePartner(null)
    }
}

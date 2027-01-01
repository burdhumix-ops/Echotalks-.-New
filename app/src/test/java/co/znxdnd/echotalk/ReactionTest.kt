package co.znxdnd.echotalk

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.MessengerFloatingTray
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ReactionTest {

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
    fun longPressTrayShowsExactSixReactionsAndUpdatesMessageWithoutPush() {
        val repo = EchoTalkRepository.getInstance()
        repo.activateAuthenticatedSession("acct-react", User(id = "acct-react", name = "Me"))
        val msg = ChatMessage(
            id = "dm-react-1",
            sender = "Maya",
            text = "Check this out",
            timestamp = "12:00 PM",
            timestampMillis = 2_000L
        )
        repo.setDMsDirect(mapOf("partner-maya" to listOf(msg)))

        val expectedEmojis = co.znxdnd.echotalk.data.chat.MessageReactionRules.orderedQuickBarEmojis(
            usageCounts = emptyMap(),
            maxCount = 6
        )
        var selectedReaction: String? = null

        composeRule.setContent {
            EchoTalkTheme {
                MessengerFloatingTray(
                    message = msg,
                    isMe = false,
                    onReactionSelect = { emoji ->
                        selectedReaction = emoji
                        repo.addReactionToDM("partner-maya", msg.id, emoji)
                    },
                    onReply = {},
                    onCopy = {},
                    onTranslate = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(400L)
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        expectedEmojis.forEachIndexed { idx, emoji ->
            composeRule.onNodeWithTag("tray_reaction_$idx").assertExists()
            composeRule.onAllNodesWithText(emoji).assertCountEquals(1)
        }
        composeRule.onNodeWithTag("tray_reaction_6").assertDoesNotExist()
        composeRule.onNodeWithTag("tray_reaction_more").assertExists()
        composeRule.onAllNodesWithText("+").assertCountEquals(0)

        composeRule.onNodeWithTag("tray_reaction_0").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        assertEquals("❤️", selectedReaction)
        assertEquals(1, repo.dms.value["partner-maya"]?.first()?.reactions?.get("❤️"))
    }
}

package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.screens.dms.DmConversationRow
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
class RowAccessibilityTest {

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
    fun dmConversationRowProvidesTalkBackCustomActionsAndAdequateTouchHeight() {
        val partner = User(
            id = "u_a11y",
            name = "Avery",
            handle = "@avery",
            age = 24,
            gender = "Non-Binary",
            country = "Canada",
            countryCode = "CA"
        )
        val msg = ChatMessage(id = "m1", sender = "Avery", text = "Hello!", timestamp = "10:00")

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(390.dp).height(140.dp)) {
                    DmConversationRow(
                        partner = partner,
                        thread = listOf(msg),
                        currentUserName = "Me",
                        isPartnerRowTyping = false,
                        isArchived = false,
                        isPinned = false,
                        isArchivedTab = false,
                        isSelectedInSplit = false,
                        isAuroraPulseList = false,
                        isDissolvingConv = false,
                        onDissolved = {},
                        onSwipeDelete = {},
                        onSwipeArchiveToggle = {},
                        onOpenPartner = {},
                        onOpenActions = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val rowNode = composeRule.onNodeWithTag("dm_row_u_a11y")
        val bounds = rowNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected row height >= 48dp, was ${bounds.bottom - bounds.top}",
            (bounds.bottom - bounds.top) >= 48.dp
        )

        val semanticsNode = rowNode.fetchSemanticsNode()
        val customActions = semanticsNode.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        val labels = customActions.map { it.label }
        assertTrue("Expected Pin custom action in $labels", labels.contains("Pin"))
        assertTrue("Expected Mute custom action in $labels", labels.contains("Mute"))
        assertTrue("Expected Archive custom action in $labels", labels.contains("Archive"))
        assertTrue("Expected Delete custom action in $labels", labels.contains("Delete"))
    }
}

package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.screens.dms.DmConversationRow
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
class EmptyTextTest {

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
    fun conversationWithNoMessagesDisplaysHelpfulStarterCopyInsteadOfBlank() {
        val partner = User(
            id = "u_empty",
            name = "Mina",
            handle = "@mina",
            age = 22,
            gender = "Female",
            country = "Japan",
            countryCode = "JP"
        )

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(390.dp).height(120.dp)) {
                    DmConversationRow(
                        partner = partner,
                        thread = emptyList(),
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

        composeRule.onNodeWithText("Tap to start a conversation").assertIsDisplayed()
    }
}

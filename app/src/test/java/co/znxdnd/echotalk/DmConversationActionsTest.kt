package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.chat.ChatAppearanceStore
import co.znxdnd.echotalk.data.chat.ChatDensity
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.DMsScreen
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.runBlocking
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
class DmConversationActionsTest {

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

    private fun seedActivePartner(): Pair<EchoTalkRepository, String> {
        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-dm-actions")
        val partnerId = "u-lucas"
        val updatedUsers = repo.users.value.map { user ->
            if (user.id == partnerId) {
                user.copy(bio = "Always listening to lo-fi rain on EchoTalk.")
            } else {
                user
            }
        }
        repo.setUsersForTesting(updatedUsers)
        repo.unpinConversation(partnerId)
        repo.unarchiveConversation(partnerId)
        repo.setActivePartner(partnerId)
        return repo to partnerId
    }

    @Test
    fun overflowMenuPinsChatShowsBadgeAndOpensLimitDialogWhenFull() {
        val (repo, partnerId) = seedActivePartner()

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

        composeRule.onNodeWithTag("dm_header_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_header_pin_chat_item").performClick()
        composeRule.waitForIdle()

        assertTrue(repo.isConversationPinned(partnerId))
        composeRule.onNodeWithTag("dm_header_pinned_badge", useUnmergedTree = true).assertExists()

        // Unpin via overflow menu
        composeRule.onNodeWithTag("dm_header_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_header_pin_chat_item").performClick()
        composeRule.waitForIdle()
        assertFalse(repo.isConversationPinned(partnerId))

        // Fill pinned slots with other partners, then attempt to pin active partner -> LimitReachedDialog
        val limit = repo.currentPinnedChatsLimit()
        val otherFriends = repo.users.value.filter { it.id != repo.currentUser.value.id && it.id != partnerId && it.isFriend }
        otherFriends.take(limit).forEach { repo.pinConversation(it.id) }
        if (otherFriends.size < limit) {
            for (idx in otherFriends.size until limit) {
                repo.pinConversation("extra-pin-$idx")
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dm_header_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_header_pin_chat_item").performClick()
        composeRule.waitForIdle()

        assertFalse(repo.isConversationPinned(partnerId))
        composeRule.onNodeWithTag("limit_see_premium_button").assertIsDisplayed()
    }

    @Test
    fun overflowMenuOpensBioTranslateAndChatThemeThenArchivesWithUndo() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (repo, partnerId) = seedActivePartner()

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

        // 1. Partner Bio Translate dialog
        composeRule.onNodeWithTag("dm_header_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_header_translate_bio_item").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_partner_bio_translate_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Always listening to lo-fi rain on EchoTalk.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close bio dialog").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_partner_bio_translate_dialog").assertDoesNotExist()

        // 2. Chat Theme & Bubbles dialog
        composeRule.onNodeWithTag("dm_header_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_header_chat_theme_item").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_chat_theme_dialog").assertIsDisplayed()

        composeRule.onNodeWithTag("dm_theme_accent_cyan").performClick()
        composeRule.onNodeWithTag("dm_theme_density_compact").performClick()
        composeRule.waitForIdle()

        assertTrue(PersonalizationManager.getInstance(context).config.value.hasCustomDmBubbleColor)
        val savedDensity = runBlocking { ChatAppearanceStore.getInstance(context).getConfig().density }
        assertEquals(ChatDensity.COMPACT.wire, savedDensity)

        composeRule.onNodeWithTag("dm_chat_theme_close_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_chat_theme_dialog").assertDoesNotExist()

        // 3. Archive chat & Undo snackbar
        composeRule.onNodeWithTag("dm_header_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dm_header_archive_chat_item").performClick()
        composeRule.waitForIdle()

        assertTrue(repo.isConversationArchived(partnerId))
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitForIdle()
        assertFalse(repo.isConversationArchived(partnerId))
    }
}

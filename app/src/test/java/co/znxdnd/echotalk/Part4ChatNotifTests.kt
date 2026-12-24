package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.local.entity.LocalChatMessageEntity
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.stickers.TelegramStickerManager
import co.znxdnd.echotalk.translation.OfflineTranslationManager
import co.znxdnd.echotalk.translation.TranslationPackStatus
import co.znxdnd.echotalk.ui.components.notifications.NotificationCard
import co.znxdnd.echotalk.ui.components.notifications.categoryCornerIcon
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import java.io.File
import kotlinx.coroutines.test.runTest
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Part4ChatNotifTests {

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
    fun notificationAcceptInvokesCallbackAndVerificationUsesVerifiedUserIcon() {
        assertEquals(Icons.Default.VerifiedUser, categoryCornerIcon(NotificationCategory.VERIFICATION))

        var acceptedRowId: String? = null
        val row = NotificationRow(
            id = "req_1",
            category = NotificationCategory.MESSAGE_REQUEST.key,
            actorId = "u_maya",
            actorName = "Maya"
        )
        composeRule.setContent {
            EchoTalkTheme {
                NotificationCard(
                    row = row,
                    onOpenTarget = {},
                    onAcceptRequest = { acceptedRowId = it.id }
                )
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithTag("notification_accept_request_button_req_1").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        assertEquals("req_1", acceptedRowId)
    }

    @Test
    fun dmReactionToggleAddsThenRemovesCleanlyWithNoZeroCounts() {
        val repo = EchoTalkRepository.getInstance()
        repo.activateAuthenticatedSession("acct-p4", User(id = "acct-p4", name = "Taylor"))
        repo.setDMsDirect(
            mapOf(
                "friend_1" to listOf(
                    ChatMessage(id = "m_1", sender = "Alex", text = "Hey there", timestamp = "10:00 AM", timestampMillis = 1000L)
                )
            )
        )
        assertTrue(repo.toggleReactionOnDM("friend_1", "m_1", "❤️"))
        assertEquals(1, repo.dms.value["friend_1"]?.first()?.reactions?.get("❤️"))

        assertFalse(repo.toggleReactionOnDM("friend_1", "m_1", "❤️"))
        assertTrue(repo.dms.value["friend_1"]?.first()?.reactions?.isEmpty() == true)
    }

    @Test
    fun defaultTranslationQueueAndOfflineFallbackWorkWithoutWordHighlights() = runTest {
        val defaults = EchoSettings()
        val translator = OfflineTranslationManager(
            offlineTranslator = { text, _, _ -> if (text == "Bonjour") "Hello" else null },
            onlineFallbackTranslator = { _, _ -> "Online result" },
            isOnlineProvider = { true }
        )
        translator.queueDefaultPacksOnSignIn(allowMobileData = defaults.allowMobileDataTranslationPacks)
        assertEquals(listOf("es", "fr", "de", "hi", "ja"), translator.queuedLanguages.value)
        assertTrue(translator.lastQueuedRequiresWifi())
        assertTrue(translator.packs.value.all { it.status == TranslationPackStatus.QUEUED })

        val offlineRes = translator.translate("Bonjour", targetLanguageCode = "en", sourceLanguageCode = "fr").getOrThrow()
        assertTrue(offlineRes.usedOfflineEngine)
        assertEquals("Hello", offlineRes.translatedText)

        val fallbackRes = translator.translate("Unmapped", targetLanguageCode = "en", sourceLanguageCode = "es").getOrThrow()
        assertFalse(fallbackRes.usedOfflineEngine)
        assertEquals("Online result", fallbackRes.translatedText)
    }

    @Test
    fun batchWriteTransactionAndDatabaseIndicesExistOnChatMessages() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = AppRoomDatabase.createInMemory(context)
        try {
            val batch = listOf(
                LocalChatMessageEntity(
                    id = "b1",
                    ownerAccountId = "u1",
                    conversationId = "c1",
                    sender = "Alice",
                    text = "One",
                    timestamp = "10:00",
                    timestampMillis = 100L
                ),
                LocalChatMessageEntity(
                    id = "b2",
                    ownerAccountId = "u1",
                    conversationId = "c1",
                    sender = "Alice",
                    text = "Two",
                    timestamp = "10:01",
                    timestampMillis = 200L
                )
            )
            db.chatMessageDao().upsertMessagesInTransaction(batch)
            assertEquals(2, db.chatMessageDao().getMessageCountForOwner("u1", "c1"))

            val indexNames = mutableListOf<String>()
            db.openHelper.writableDatabase.query("PRAGMA index_list(chat_messages)").use { cursor ->
                val nameCol = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameCol >= 0) indexNames.add(cursor.getString(nameCol))
                }
            }
            assertTrue(indexNames.any { it.contains("conversationId") })
            assertTrue(indexNames.any { it.contains("ownerAccountId") })
        } finally {
            db.close()
        }
    }

    @Test
    fun curatedGifSearchFiltersByQueryAndCategoryAndZeroResultsWork() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val stickerMgr = TelegramStickerManager.getInstance(context)
        val matches = stickerMgr.searchCuratedGifs("dance", "Reactions")
        assertTrue(matches.any { it.id == "gif_dance_vibe" })
        val empty = stickerMgr.searchCuratedGifs("unlikely_missing_gif_query_404", null)
        assertTrue(empty.isEmpty())

        val drawerFile = File("src/main/java/co/znxdnd/echotalk/ui/components/TelegramStickerDrawer.kt")
            .takeIf { it.exists() }
            ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/TelegramStickerDrawer.kt")
        val drawerSrc = drawerFile.readText()
        assertTrue("Expected debounced GIF search input tag", drawerSrc.contains("gif_search_input"))
        assertTrue("Expected delay(280L) debounce for GIF search", drawerSrc.contains("delay(280L)"))
    }
}

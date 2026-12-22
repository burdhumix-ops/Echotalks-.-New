package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.FirebaseAuthManager
import co.znxdnd.echotalk.auth.SessionIsolationCoordinator
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.entity.LocalChatMessageEntity
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalHistoryPerAccountTest {

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context
    private lateinit var db: AppRoomDatabase

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = AppRoomDatabase.createInMemory(context)
    }

    @After
    fun tearDown() {
        db.close()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun localRoomHistoryIsolatesByAccountDoesNotPromptDriveAndWipesOnSessionEnd() = runBlocking {
        val repo = EchoTalkRepository.getInstance()
        val auth = FirebaseAuthManager.getInstance(context)
        repo.setRoomDatabaseSuspend(db)
        repo.activateAuthenticatedSessionSuspend("acct-1", User(id = "acct-1", name = "User One"))

        // Never prompts Google Drive chat restore
        assertFalse(auth.promptRestoreDialog.value)

        // Store account 1 message in Room
        val dao = db.chatMessageDao()
        val msg = ChatMessage(id = "m-acct1", sender = "Partner", text = "Private A1", timestamp = "09:00 AM", timestampMillis = 5000L)
        dao.insertMessage(LocalChatMessageEntity.fromChatMessage("partner-a", msg, 5000L, ownerAccountId = "acct-1", expiresAtMillis = Long.MAX_VALUE / 2))
        assertEquals(1, dao.getMessagesForConversation("acct-1", "partner-a").size)
        assertEquals(0, dao.getMessagesForConversation("acct-2", "partner-a").size)

        // Save a draft + cache file for acct-1
        val pm = PersonalizationManager.getInstance(context)
        pm.saveDmDraft("partner-a", "Unsent draft")
        val dummyCache = java.io.File(context.cacheDir, "temp_cache_check.txt").apply { writeText("cached") }
        assertTrue(dummyCache.exists())

        // Wipe on logout / account delete clears Room messages, drafts, and cache
        SessionIsolationCoordinator.wipePreviousAccountStateSuspend(
            context = context,
            previousUids = listOf("acct-1"),
            retainActiveOwnerUid = null,
            clearRoomData = true
        )
        assertEquals(0, dao.countAllForOwnerRaw("acct-1"))
        assertEquals("", pm.getDmDraft("partner-a"))
        assertFalse(dummyCache.exists())
        assertFalse(auth.promptRestoreDialog.value)
    }
}

package co.znxdnd.echotalk

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.chat.GifProvider
import co.znxdnd.echotalk.data.chat.GifSearchService
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.ChatSettingsSnapshot
import co.znxdnd.echotalk.data.local.ChatSettingsStore
import co.znxdnd.echotalk.data.local.EmojiDrawerPreferences
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.local.SavedGifEntry
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class ReliabilityHardeningTest {

    private lateinit var context: Context
    private lateinit var db: AppRoomDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        EchoTalkRepository.getInstance().resetForTesting()
        ChatSettingsStore.resetForTesting()
        EmojiDrawerPreferences.resetForTesting()
        EmojiDrawerPreferences.getInstance(context).clearAll()
        db = Room.inMemoryDatabaseBuilder(context, AppRoomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        EchoTalkRepository.getInstance().resetForTesting()
        ChatSettingsStore.resetForTesting()
        EmojiDrawerPreferences.resetForTesting()
    }

    @Test
    fun `chat settings store persists across reload and isolates accounts`() {
        val prefsName = "test_chat_settings_isolation_${System.nanoTime()}"
        val now = 1_000_000L
        val store1 = ChatSettingsStore.createForTesting(context, nowProvider = { now }, prefsName = prefsName)

        store1.save(
            ownerId = "user-a",
            snapshot = ChatSettingsSnapshot(
                restrictedPartnerIds = setOf("p-1"),
                mutedPartnerIds = setOf("p-2", "p-forever"),
                mutedUntilMillis = mapOf("p-2" to now + 60_000L, "p-forever" to Long.MAX_VALUE),
                dmNicknames = mapOf("p-1" to ("MeNick" to "Bestie")),
                dmChatThemes = mapOf("p-1" to "ocean"),
                dmChatWallpapers = mapOf("p-1" to "aurora"),
                dmDisappearingSeconds = mapOf("p-1" to 86_400),
                unseenReactionPartners = setOf("p-3")
            ),
            nowMillis = now
        )
        store1.save(
            ownerId = "user-b",
            snapshot = ChatSettingsSnapshot(
                restrictedPartnerIds = setOf("p-99"),
                dmChatThemes = mapOf("p-99" to "ember")
            ),
            nowMillis = now
        )

        // Simulate app restart with a fresh store instance reading the same SharedPreferences
        val storeReloaded = ChatSettingsStore.createForTesting(context, nowProvider = { now }, prefsName = prefsName)
        val loadedA = storeReloaded.load("user-a", now)
        val loadedB = storeReloaded.load("user-b", now)

        assertEquals(setOf("p-1"), loadedA.restrictedPartnerIds)
        assertEquals(setOf("p-2", "p-forever"), loadedA.mutedPartnerIds)
        assertEquals("MeNick" to "Bestie", loadedA.dmNicknames["p-1"])
        assertEquals("ocean", loadedA.dmChatThemes["p-1"])
        assertEquals("aurora", loadedA.dmChatWallpapers["p-1"])
        assertEquals(86_400, loadedA.dmDisappearingSeconds["p-1"])
        assertEquals(setOf("p-3"), loadedA.unseenReactionPartners)

        assertEquals(setOf("p-99"), loadedB.restrictedPartnerIds)
        assertEquals("ember", loadedB.dmChatThemes["p-99"])
        assertTrue(loadedB.mutedPartnerIds.isEmpty())

        // Clearing owner A must leave owner B untouched
        storeReloaded.clearOwner("user-a")
        assertTrue(storeReloaded.load("user-a", now).restrictedPartnerIds.isEmpty())
        assertEquals(setOf("p-99"), storeReloaded.load("user-b", now).restrictedPartnerIds)
    }

    @Test
    fun `chat settings store prunes expired timed mutes while keeping forever mute`() {
        val prefsName = "test_chat_settings_expiry_${System.nanoTime()}"
        var clock = 5_000L
        val store = ChatSettingsStore.createForTesting(context, nowProvider = { clock }, prefsName = prefsName)

        store.save(
            ownerId = "user-expiry",
            snapshot = ChatSettingsSnapshot(
                mutedPartnerIds = setOf("temp-chat", "forever-chat"),
                mutedUntilMillis = mapOf(
                    "temp-chat" to 10_000L,
                    "forever-chat" to Long.MAX_VALUE
                )
            ),
            nowMillis = clock
        )

        // Advance past expiry of temp-chat
        clock = 15_000L
        val reloaded = store.load("user-expiry", nowMillis = clock)
        assertFalse(reloaded.mutedPartnerIds.contains("temp-chat"))
        assertNull(reloaded.mutedUntilMillis["temp-chat"])
        assertTrue(reloaded.mutedPartnerIds.contains("forever-chat"))
        assertEquals(Long.MAX_VALUE, reloaded.mutedUntilMillis["forever-chat"])
    }

    @Test
    fun `chat settings store recovers cleanly from corrupted json`() {
        val prefsName = "test_chat_settings_corrupt_${System.nanoTime()}"
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            .edit()
            .putString("owner_chat_settings_user-bad", "{not-valid-json!!!")
            .commit()

        val store = ChatSettingsStore.createForTesting(context, prefsName = prefsName)
        val snap = store.load("user-bad")
        assertTrue(snap.restrictedPartnerIds.isEmpty())
        assertTrue(snap.mutedPartnerIds.isEmpty())
        assertTrue(snap.dmNicknames.isEmpty())
    }

    @Test
    fun `repository persists and isolates per chat settings across account switches`() {
        val repo = EchoTalkRepository.getInstance()
        repo.initSettings(context)

        repo.setServerVerifiedUserForTesting(User(id = "acct-one", name = "One", handle = "one"))
        repo.restrictUser("partner-x")
        repo.setChatNickname("partner-x", forMe = false, nickname = "NickOne")
        repo.setChatTheme("partner-x", "midnight")
        repo.setDisappearingSeconds("partner-x", 3600)
        repo.muteConversation("partner-x")
        assertTrue(repo.isConversationMuted("partner-x"))

        // Switch to a second account — settings from acct-one must NOT leak
        repo.activateAuthenticatedSession("acct-two", User(id = "acct-two", name = "Two", handle = "two"))
        assertFalse(repo.isUserRestricted("partner-x"))
        assertNull(repo.dmNicknames.value["partner-x"])
        assertNull(repo.dmChatThemes.value["partner-x"])
        assertFalse(repo.isConversationMuted("partner-x"))

        // Switch back to acct-one — persisted settings must hydrate cleanly
        repo.activateAuthenticatedSession("acct-one", User(id = "acct-one", name = "One", handle = "one"))
        assertTrue(repo.isUserRestricted("partner-x"))
        assertEquals("NickOne", repo.dmNicknames.value["partner-x"]?.second)
        assertEquals("midnight", repo.dmChatThemes.value["partner-x"])
        assertEquals(3600, repo.dmDisappearingSeconds.value["partner-x"])
        assertTrue(repo.isConversationMuted("partner-x"))
    }

    @Test
    fun `offline dm reaction queue scopes task ids by owner and preserves reaction snapshot`() = runTest {
        var activeOwner: String? = "owner-a"
        val dispatchedOwners = mutableListOf<String>()
        val dispatchedSnapshots = mutableListOf<Map<String, Int>?>()
        val mgr = OfflineQueueManager.createForTesting(
            context = context,
            dao = db.pendingQueueDao(),
            activeOwnerProvider = { activeOwner },
            dispatcher = { task ->
                dispatchedOwners.add(task.ownerAccountId)
                dispatchedSnapshots.add(OfflineQueueManager.decodeDmReactionPayload(task.payloadJson)?.reactions)
                Result.success(null)
            }
        )

        val taskA = mgr.enqueueDmReaction(
            partnerId = "partner-1",
            messageId = "msg-42",
            emoji = "🔥",
            added = true,
            ownerAccountId = "owner-a",
            reactionsSnapshot = mapOf("🔥" to 2, "❤️" to 1)
        )
        val taskB = mgr.enqueueDmReaction(
            partnerId = "partner-1",
            messageId = "msg-42",
            emoji = "🔥",
            added = true,
            ownerAccountId = "owner-b",
            reactionsSnapshot = mapOf("🔥" to 1)
        )

        assertNotEquals(taskA.id, taskB.id)
        assertEquals(1, db.pendingQueueDao().getPendingForOwnerList("owner-a").size)
        assertEquals(1, db.pendingQueueDao().getPendingForOwnerList("owner-b").size)

        // Flushing as owner-a must ONLY dispatch owner-a's task with intact snapshot
        val countA = mgr.flushQueue()
        assertEquals(1, countA)
        assertEquals(listOf("owner-a"), dispatchedOwners)
        assertEquals(mapOf("🔥" to 2, "❤️" to 1), dispatchedSnapshots.single())
        assertEquals(1, db.pendingQueueDao().getPendingForOwnerList("owner-b").size)

        // Switching to owner-b dispatches owner-b's task cleanly
        activeOwner = "owner-b"
        val countB = mgr.flushQueue()
        assertEquals(1, countB)
        assertEquals(listOf("owner-a", "owner-b"), dispatchedOwners)
        assertEquals(mapOf("🔥" to 1), dispatchedSnapshots.last())
    }

    @Test
    fun `legacy dm reaction payloads decode cleanly`() {
        val addPayload = OfflineQueueManager.decodeDmReactionPayload("add")
        assertNotNull(addPayload)
        assertEquals(true, addPayload?.added)
        assertNull(addPayload?.reactions)

        val removePayload = OfflineQueueManager.decodeDmReactionPayload("remove")
        assertNotNull(removePayload)
        assertEquals(false, removePayload?.added)
        assertNull(removePayload?.reactions)

        val encoded = OfflineQueueManager.encodeDmReactionPayload(true, mapOf("😂" to 3))
        val decoded = OfflineQueueManager.decodeDmReactionPayload(encoded)
        assertEquals(true, decoded?.added)
        assertEquals(mapOf("😂" to 3), decoded?.reactions)
    }

    @Test
    fun `addReactionToDM and toggleReactionOnDM share the same canonical reactor key`() {
        val repo = EchoTalkRepository.getInstance()
        repo.setServerVerifiedUserForTesting(User(id = "uid-123", name = "Jordan", handle = "jordan"))
        repo.setDMsDirect(
            mapOf(
                "partner-1" to listOf(
                    ChatMessage(id = "m-key-1", sender = "Sam", text = "Hi", timestamp = "10:00 AM")
                )
            )
        )

        repo.addReactionToDM("partner-1", "m-key-1", "❤️")
        val afterAdd = repo.dms.value["partner-1"]?.firstOrNull()
        assertEquals(1, afterAdd?.reactions?.get("❤️"))
        assertEquals(listOf("uid-123"), afterAdd?.userReactions?.get("❤️"))

        // Toggling off the same emoji must remove it instead of duplicating under display name
        val addedAfterToggle = repo.toggleReactionOnDM("partner-1", "m-key-1", "❤️")
        assertFalse(addedAfterToggle)
        val afterToggle = repo.dms.value["partner-1"]?.firstOrNull()
        assertTrue(afterToggle?.reactions?.get("❤️") == null)
        assertTrue(afterToggle?.userReactions?.get("❤️").isNullOrEmpty())
    }

    @Test
    fun `toggleReactionOnDM removes legacy display-name keyed reaction without duplicating`() {
        val repo = EchoTalkRepository.getInstance()
        repo.setServerVerifiedUserForTesting(User(id = "uid-456", name = "LegacyName", handle = "legacy"))
        repo.setDMsDirect(
            mapOf(
                "partner-1" to listOf(
                    ChatMessage(
                        id = "m-legacy",
                        sender = "Sam",
                        text = "Old message",
                        timestamp = "9:00 AM",
                        reactions = mapOf("👍" to 1),
                        userReactions = mapOf("👍" to listOf("LegacyName"))
                    )
                )
            )
        )

        val added = repo.toggleReactionOnDM("partner-1", "m-legacy", "👍")
        assertFalse(added)
        val after = repo.dms.value["partner-1"]?.firstOrNull()
        assertTrue(after?.reactions?.get("👍") == null)
        assertTrue(after?.userReactions?.get("👍").isNullOrEmpty())
    }

    @Test
    fun `gif search http error classification gives actionable user friendly messages`() {
        val rateLimited = GifSearchService.classifyHttpError(429, GifProvider.KLIPY)
        assertTrue(rateLimited.contains("KLIPY"))
        assertTrue(rateLimited.contains("rate limit", ignoreCase = true))
        assertTrue(rateLimited.contains("Retry"))

        val rejected = GifSearchService.classifyHttpError(403, GifProvider.GIPHY)
        assertTrue(rejected.contains("GIPHY"))
        assertTrue(rejected.contains("Secrets"))

        val serverErr = GifSearchService.classifyHttpError(503, GifProvider.KLIPY)
        assertTrue(serverErr.contains("503"))
        assertTrue(serverErr.contains("Retry"))
    }

    @Test
    fun `emoji drawer saved gif flow updates reactively on toggle`() {
        val prefs = EmojiDrawerPreferences.getInstance(context)
        val gif = SavedGifEntry(
            id = "klipy_101",
            url = "https://cdn.klipy.com/gifs/101.gif",
            previewUrl = "https://cdn.klipy.com/gifs/101_sm.gif",
            title = "Celebrate",
            provider = "klipy",
            width = 200,
            height = 200
        )

        assertTrue(prefs.state.value.savedGifs.isEmpty())
        prefs.toggleSavedGif(gif)
        assertEquals(1, prefs.state.value.savedGifs.size)
        assertTrue(prefs.state.value.savedGifs.any { it.url == gif.url || it.id == gif.id })

        prefs.toggleSavedGif(gif)
        assertTrue(prefs.state.value.savedGifs.isEmpty())
    }
}

package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.chat.EmojiCatalog
import co.znxdnd.echotalk.data.chat.GifProvider
import co.znxdnd.echotalk.data.chat.GifSearchService
import co.znxdnd.echotalk.data.chat.MessageReactionRules
import co.znxdnd.echotalk.data.chat.SharedMediaFilter
import co.znxdnd.echotalk.data.chat.SharedTab
import co.znxdnd.echotalk.data.local.EmojiDrawerPreferences
import co.znxdnd.echotalk.data.local.SavedGifEntry
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.ChatRoom
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.InlineEmojiDrawer
import co.znxdnd.echotalk.ui.components.WhoReactedSheet
import co.znxdnd.echotalk.ui.screens.dms.ChatInfoPage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class ReactionsEmojiDrawerChatInfoTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        EmojiDrawerPreferences.resetForTesting()
        EmojiDrawerPreferences.getInstance(context).clearAll()
    }

    @After
    fun tearDown() {
        EmojiDrawerPreferences.getInstance(context).clearAll()
        EmojiDrawerPreferences.resetForTesting()
    }

    private fun baseMsg(
        id: String = "m1",
        sender: String = "Alex",
        text: String = "hello",
        timestampMillis: Long = 1_735_689_600_000L, // 2025-01-01
        mediaUrl: String? = null,
        isViewOnce: Boolean = false,
        isDeleted: Boolean = false,
        isAudio: Boolean = false,
        isMusic: Boolean = false,
        isGif: Boolean = false,
        isSticker: Boolean = false,
        safetyRemoved: Boolean = false,
        expiresAtMillis: Long = 0L,
        fileName: String? = null,
        mimeType: String? = null,
        userReactions: Map<String, List<String>> = emptyMap(),
        reactionTimestamps: Map<String, Map<String, Long>> = emptyMap()
    ) = ChatMessage(
        id = id,
        sender = sender,
        text = text,
        timestampMillis = timestampMillis,
        mediaUrl = mediaUrl,
        isViewOnce = isViewOnce,
        isDeleted = isDeleted,
        isAudio = isAudio,
        isMusic = isMusic,
        isGif = isGif,
        isSticker = isSticker,
        safetyRemoved = safetyRemoved,
        expiresAtMillis = expiresAtMillis,
        fileName = fileName,
        mimeType = mimeType,
        userReactions = userReactions,
        reactionTimestamps = reactionTimestamps
    )

    // --- MessageReactionRules ---

    @Test
    fun reactions_allowThreePerUserAndEvictOldestOnFourth() {
        val m0 = baseMsg()
        val r1 = MessageReactionRules.toggleReaction(m0, "u1", "❤️", nowMillis = 100L)
        val r2 = MessageReactionRules.toggleReaction(r1.updatedMessage, "u1", "👍", nowMillis = 200L)
        val r3 = MessageReactionRules.toggleReaction(r2.updatedMessage, "u1", "😂", nowMillis = 300L)
        assertTrue(r3.added)
        assertNull(r3.evictedEmoji)
        assertEquals(3, r3.updatedMessage.userReactions.size)

        val r4 = MessageReactionRules.toggleReaction(r3.updatedMessage, "u1", "🔥", nowMillis = 400L)
        assertTrue(r4.added)
        assertEquals("❤️", r4.evictedEmoji)
        assertFalse(r4.updatedMessage.userReactions.containsKey("❤️"))
        assertEquals(setOf("👍", "😂", "🔥"), r4.updatedMessage.userReactions.keys)
    }

    @Test
    fun reactions_toggleRemovesExistingEmojiWithoutEvictingOthers() {
        val m0 = baseMsg()
        val r1 = MessageReactionRules.toggleReaction(m0, "u1", "❤️", nowMillis = 100L)
        val r2 = MessageReactionRules.toggleReaction(r1.updatedMessage, "u1", "👍", nowMillis = 200L)
        val removed = MessageReactionRules.toggleReaction(r2.updatedMessage, "u1", "❤️", nowMillis = 300L)
        assertFalse(removed.added)
        assertFalse(removed.updatedMessage.userReactions.containsKey("❤️"))
        assertEquals(listOf("u1"), removed.updatedMessage.userReactions["👍"])
    }

    @Test
    fun reactions_respectRoomDisabledAndAllowlistPolicies() {
        val m0 = baseMsg()
        val disabled = MessageReactionRules.toggleReaction(
            m0, "u1", "❤️", reactionsEnabled = false
        )
        assertFalse(disabled.added)
        assertNotNull(disabled.rejectedReason)

        val disallowed = MessageReactionRules.toggleReaction(
            m0, "u1", "🔥", reactionsEnabled = true, allowedEmojis = listOf("❤️", "👍")
        )
        assertFalse(disallowed.added)
        assertNotNull(disallowed.rejectedReason)

        val allowed = MessageReactionRules.toggleReaction(
            m0, "u1", "👍", reactionsEnabled = true, allowedEmojis = listOf("❤️", "👍")
        )
        assertTrue(allowed.added)
    }

    @Test
    fun reactions_quickBarOrdersMostUsedFirstAndIsMineMatchesIdOrName() {
        val ordered = MessageReactionRules.orderedQuickBarEmojis(
            usageCounts = mapOf("🔥" to 12, "🎉" to 7, "😂" to 2),
            maxCount = 4,
            quickReactionEmoji = "❤️"
        )
        assertEquals(listOf("🔥", "🎉", "😂"), ordered.take(3))
        assertTrue(MessageReactionRules.isMine(listOf("u1"), "u1", "Sam"))
        assertTrue(MessageReactionRules.isMine(listOf("Sam"), "u1", "Sam"))
        assertFalse(MessageReactionRules.isMine(listOf("other"), "u1", "Sam"))
    }

    // --- SharedMediaFilter ---

    @Test
    fun sharedMediaFilter_categorizesBucketsHidesEmptyTabsAndExcludesHiddenMessages() {
        val now = 2_000_000_000_000L
        val messages = listOf(
            baseMsg("photo1", mediaUrl = "https://cdn.example.com/a.jpg", timestampMillis = 1_735_689_600_000L),
            baseMsg("video1", mediaUrl = "https://cdn.example.com/b.mp4", mimeType = "video/mp4", timestampMillis = 1_733_011_200_000L),
            baseMsg("file1", mediaUrl = "https://cdn.example.com/doc.pdf", fileName = "spec.pdf"),
            baseMsg("link1", text = "Check https://example.com/article now."),
            baseMsg("voice1", isAudio = true, mediaUrl = "https://cdn.example.com/note.m4a"),
            baseMsg("gif1", isGif = true, mediaUrl = "https://media.giphy.com/media/1/giphy.gif"),
            baseMsg("viewOnce", mediaUrl = "https://cdn.example.com/secret.jpg", isViewOnce = true),
            baseMsg("deleted", mediaUrl = "https://cdn.example.com/gone.jpg", isDeleted = true),
            baseMsg("expired", mediaUrl = "https://cdn.example.com/old.jpg", expiresAtMillis = now - 1000L),
            baseMsg("removed", mediaUrl = "https://cdn.example.com/bad.jpg", safetyRemoved = true)
        )
        val buckets = SharedMediaFilter.categorize(
            messages = messages,
            allRooms = emptyList(),
            currentUserName = "Sam",
            partnerName = "Alex",
            partnerId = "u2",
            nowMillis = now
        )
        assertEquals(2, buckets.media.size)
        assertEquals(1, buckets.files.size)
        assertEquals(1, buckets.links.size)
        assertEquals(1, buckets.voice.size)
        assertEquals(0, buckets.music.size)
        assertEquals(1, buckets.gifs.size)
        assertEquals(0, buckets.groupsInCommon.size)
        // Music and Groups tabs must be hidden when empty
        assertFalse(buckets.visibleTabs().contains(SharedTab.MUSIC))
        assertFalse(buckets.visibleTabs().contains(SharedTab.GROUPS))
        assertTrue(buckets.visibleTabs().contains(SharedTab.MEDIA))
        assertTrue(buckets.mediaGroupedByMonth(Locale.US).size >= 2)
    }

    @Test
    fun sharedMediaFilter_detectsGroupsInCommonAndExtractsLinks() {
        val rooms = listOf(
            ChatRoom(id = "r1", name = "Weekend", subtitle = "Plans", description = "", type = "text", badge = "Chat", participants = listOf("Sam", "Alex")),
            ChatRoom(id = "r2", name = "Solo", subtitle = "Notes", description = "", type = "text", badge = "Chat", participants = listOf("Sam", "Other"))
        )
        val buckets = SharedMediaFilter.categorize(
            messages = listOf(baseMsg("l1", text = "Visit https://echotalks.app/help, please!")),
            allRooms = rooms,
            currentUserName = "Sam",
            partnerName = "Alex",
            partnerId = "u2"
        )
        assertEquals(listOf("r1"), buckets.groupsInCommon.map { it.id })
        assertEquals(listOf("https://echotalks.app/help"), SharedMediaFilter.extractLinks("Visit https://echotalks.app/help, please!"))
    }

    // --- EmojiCatalog & EmojiDrawerPreferences ---

    @Test
    fun emojiCatalog_searchSuggestionsAndSkinToneRoundTrip() {
        assertTrue(EmojiCatalog.search("smile").isNotEmpty())
        assertTrue(EmojiCatalog.search("heart").any { it.emoji == "❤️" })
        assertTrue(EmojiCatalog.suggestForTyping("I feel happy").isNotEmpty())
        assertTrue(EmojiCatalog.suggestForTyping("a").isEmpty())
        assertTrue(EmojiCatalog.supportsSkinTone("👍"))
        assertFalse(EmojiCatalog.supportsSkinTone("❤️"))
        val toned = EmojiCatalog.applySkinTone("👍", "\uD83C\uDFFC")
        assertTrue(toned != "👍")
        assertEquals("👍", EmojiCatalog.stripSkinTone(toned))
    }

    @Test
    fun emojiDrawerPreferences_persistsStateAndRejectsTenorGifs() {
        val prefs = EmojiDrawerPreferences.getInstance(context)
        prefs.setLastTab(EmojiDrawerPreferences.TAB_STICKERS)
        prefs.recordRecentEmoji("🔥")
        prefs.recordRecentEmoji("❤️")
        prefs.setSkinTone("👍", "\uD83C\uDFFD")
        prefs.toggleFavouriteSticker("duck_cool")
        prefs.recordRecentSticker("duck_wave")
        prefs.markPartnerHasUnseenReaction("u2")

        val tenorRejected = prefs.toggleSavedGif(
            SavedGifEntry("t1", "https://media.tenor.com/abc.gif", "https://media.tenor.com/abc.gif", "Bad", "tenor")
        )
        assertFalse(tenorRejected)

        val klipySaved = prefs.toggleSavedGif(
            SavedGifEntry("k1", "https://static.klipy.com/ok.gif", "https://static.klipy.com/ok.gif", "Good", "klipy")
        )
        assertTrue(klipySaved)

        val snap = prefs.state.value
        assertEquals(EmojiDrawerPreferences.TAB_STICKERS, snap.lastTab)
        assertEquals(listOf("❤️", "🔥"), snap.recentEmojis)
        assertEquals("👍\uD83C\uDFFD", prefs.getEffectiveEmoji("👍"))
        assertTrue(snap.favouriteStickerIds.contains("duck_cool"))
        assertTrue(snap.recentStickerIds.contains("duck_wave"))
        assertEquals(1, snap.savedGifs.size)
        assertTrue(prefs.hasUnseenReaction("u2"))
        prefs.clearPartnerUnseenReaction("u2")
        assertFalse(prefs.hasUnseenReaction("u2"))
    }

    // --- GifSearchService ---

    @Test
    fun gifSearchService_buildsKlipyAndGiphyUrlsAndRejectsTenor() {
        assertEquals(GifProvider.KLIPY, GifSearchService.activeProvider("k_key", "g_key"))
        assertEquals(GifProvider.GIPHY, GifSearchService.activeProvider("", "g_key"))
        assertEquals(GifProvider.NONE, GifSearchService.activeProvider("", ""))

        val klipySearch = GifSearchService.buildKlipyUrl("abc", "happy cat", page = 1, perPage = 10, customerId = "cust1")
        assertTrue(klipySearch.startsWith("https://api.klipy.com/api/v1/abc/gifs/search?"))
        assertTrue(klipySearch.contains("q=happy+cat"))

        val giphySearch = GifSearchService.buildGiphyUrl("xyz", "hi", offset = 0, limit = 12)
        assertTrue(giphySearch.startsWith("https://api.giphy.com/v1/gifs/search?"))
        assertTrue(giphySearch.contains("rating=pg-13"))

        assertTrue(GifSearchService.isSafeGifUrl("https://static.klipy.com/a.gif"))
        assertFalse(GifSearchService.isSafeGifUrl("http://static.klipy.com/a.gif"))
        assertFalse(GifSearchService.isSafeGifUrl("https://media.tenor.com/a.gif"))
        assertFalse(GifSearchService.isSafeGifUrl("https://tenor.googleapis.com/v2/search"))
        assertFalse(GifSearchService.isSafeGifUrl("javascript:alert(1)"))
    }

    @Test
    fun gifSearchService_parsersKeepSingleProviderAndDropUnsafeUrls() {
        val klipyJson = """
            {"data":{"data":[
                {"id":"1","title":"Wave","file":{"hd":{"gif":{"url":"https://static.klipy.com/1.gif","width":200,"height":200}}}},
                {"id":"2","title":"Blocked","file":{"hd":{"gif":{"url":"https://media.tenor.com/2.gif","width":200,"height":200}}}}
            ]}}
        """.trimIndent()
        val klipyItems = GifSearchService.parseKlipyResponse(klipyJson)
        assertEquals(1, klipyItems.size)
        assertEquals(GifProvider.KLIPY, klipyItems.first().provider)

        val giphyJson = """
            {"data":[
                {"id":"g1","title":"Party","images":{"original":{"url":"https://media.giphy.com/media/g1/giphy.gif","width":"300","height":"200"}}},
                {"id":"g2","title":"Insecure","images":{"original":{"url":"http://media.giphy.com/media/g2/giphy.gif","width":"300","height":"200"}}}
            ]}
        """.trimIndent()
        val giphyItems = GifSearchService.parseGiphyResponse(giphyJson)
        assertEquals(1, giphyItems.size)
        assertEquals(GifProvider.GIPHY, giphyItems.first().provider)
    }

    // --- Compose UI smoke tests ---

    @Test
    fun whoReactedSheet_displaysReactorEntries() {
        val me = User(id = "u1", name = "Sam", handle = "@sam", age = 24, gender = "Other", bio = "", online = true)
        val partner = User(id = "u2", name = "Alex", handle = "@alex", age = 25, gender = "Other", bio = "", online = true)
        val msg = baseMsg(userReactions = mapOf("❤️" to listOf("u1", "u2")))
        composeRule.setContent {
            MaterialTheme {
                WhoReactedSheet(
                    message = msg,
                    selectedEmoji = "❤️",
                    usersByKey = mapOf("u1" to me, "u2" to partner),
                    currentUser = me,
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("who_reacted_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Alex").assertIsDisplayed()
    }

    @Test
    fun chatInfoPage_rendersNicknameAndHidesEmptyTabs() {
        val me = User(id = "u1", name = "Sam", handle = "@sam", age = 24, gender = "Other", bio = "", online = true)
        val partner = User(id = "u2", name = "Alex", handle = "@alex", age = 25, gender = "Other", bio = "Hi", online = true)
        val msgs = listOf(baseMsg("l1", text = "Read https://example.com"))
        composeRule.setContent {
            MaterialTheme {
                ChatInfoPage(
                    partner = partner,
                    currentUser = me,
                    messages = msgs,
                    allRooms = emptyList(),
                    isMuted = false,
                    isRestricted = false,
                    isBlocked = false,
                    partnerNickname = "Bestie",
                    myNickname = null,
                    disappearingSeconds = null,
                    respectPrivacyOnlineText = "Online",
                    onBack = {},
                    onOpenProfile = {},
                    onAudioCall = {},
                    onVideoCall = {},
                    onSearchInChat = {},
                    onMuteForDuration = {},
                    onOpenThemeWallpaper = {},
                    onSaveNicknames = { _, _ -> },
                    onSetDisappearingSeconds = {},
                    onShareProfile = {},
                    onCreateGroupWithPartner = {},
                    onToggleRestrict = {},
                    onToggleBlock = {},
                    onReport = {},
                    onClearHistory = {},
                    onDeleteChat = {},
                    onShowMessageInChat = {},
                    onForwardMessage = {},
                    onSaveMediaMessage = {},
                    onDeleteMessage = {},
                    onOpenMediaItem = {}
                )
            }
        }
        composeRule.onNodeWithTag("chat_info_page").assertIsDisplayed()
        composeRule.onAllNodesWithText("Bestie")[0].assertIsDisplayed()
        composeRule.onNodeWithTag("chat_info_list").performScrollToNode(hasTestTag("chat_info_shared_tabs"))
        composeRule.onNodeWithTag("chat_info_tab_links").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_info_tab_music").assertDoesNotExist()
    }

    @Test
    fun inlineEmojiDrawer_displaysTabsHandleAndBackspace() {
        composeRule.setContent {
            MaterialTheme {
                InlineEmojiDrawer(
                    drawerHeight = 300.dp,
                    onInsertEmoji = {},
                    onBackspace = {},
                    onSendSticker = {},
                    onSendGif = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("inline_emoji_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("inline_emoji_drawer_handle").assertIsDisplayed()
        composeRule.onNodeWithTag("emoji_drawer_tab_emoji").assertIsDisplayed()
        composeRule.onNodeWithTag("emoji_drawer_tab_gifs").assertIsDisplayed()
        composeRule.onNodeWithTag("emoji_drawer_tab_stickers").assertIsDisplayed()
        composeRule.onNodeWithTag("emoji_drawer_backspace").assertIsDisplayed()
    }
}

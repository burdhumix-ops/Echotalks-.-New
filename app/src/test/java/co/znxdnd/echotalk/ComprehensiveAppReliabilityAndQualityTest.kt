package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.companion.ruby.RubyChatEngine
import co.znxdnd.echotalk.companion.ruby.RubyChatScreen
import co.znxdnd.echotalk.companion.ruby.RubyIntent
import co.znxdnd.echotalk.companion.ruby.RubyMood
import co.znxdnd.echotalk.companion.ruby.RubyState
import co.znxdnd.echotalk.companion.ruby.RubyWeatherPlay
import co.znxdnd.echotalk.companion.weather.rainPuddleAftermathPlan
import co.znxdnd.echotalk.companion.weather.reactionPlan
import co.znxdnd.echotalk.companion.weather.snowPlan
import co.znxdnd.echotalk.data.chat.EmojiCatalog
import co.znxdnd.echotalk.data.chat.GifProvider
import co.znxdnd.echotalk.data.chat.GifSearchService
import co.znxdnd.echotalk.data.chat.MessageReactionRules
import co.znxdnd.echotalk.data.local.EmojiDrawerPreferences
import co.znxdnd.echotalk.data.local.OfflineQueuePolicy
import co.znxdnd.echotalk.data.local.SavedGifEntry
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.StartupHydrationPolicy
import co.znxdnd.echotalk.data.storage.ConflictResolutionEngine
import co.znxdnd.echotalk.data.storage.DriveBackupPayload
import co.znxdnd.echotalk.data.storage.LocalDataSnapshot
import co.znxdnd.echotalk.data.storage.UserPreferencesBackup
import co.znxdnd.echotalk.reliability.RealtimeHub
import co.znxdnd.echotalk.reliability.withRetry
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import co.znxdnd.echotalk.utils.ErrorCategory
import co.znxdnd.echotalk.utils.ErrorRecoveryManager
import co.znxdnd.echotalk.weather.ParticleField
import co.znxdnd.echotalk.weather.RainPhysicsSimulation
import co.znxdnd.echotalk.weather.RainVariant
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.WeatherTriggers
import co.znxdnd.echotalk.weather.weatherPalette
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class ComprehensiveAppReliabilityAndQualityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        EmojiDrawerPreferences.resetForTesting()
    }

    @After
    fun tearDown() = runBlocking {
        RealtimeHub.resetForTests()
        EmojiDrawerPreferences.resetForTesting()
    }

    @Test
    fun conflictResolutionParsesTimezonesAndFractionalPrecisionWithoutLexicographicalBugs() {
        // 11:30+02:00 is 09:30Z, which is OLDER than 10:00Z even though "11" > "10" string-wise
        val localNewer = UserPreferencesBackup(
            themeId = "ios_glass",
            lastUpdatedIso = "2027-01-01T10:00:00Z"
        )
        val driveOlderWithOffset = UserPreferencesBackup(
            themeId = "velvet_rose_gold",
            lastUpdatedIso = "2027-01-01T11:30:00+02:00"
        )
        val keptLocal = ConflictResolutionEngine.resolvePreferencesConflict(localNewer, driveOlderWithOffset)
        assertEquals("ios_glass", keptLocal.themeId)

        // .5Z (500ms) is newer than .450Z (450ms) even though "5Z" < "450Z" if zero-padded wrong
        val localFractional = UserPreferencesBackup(
            themeId = "ios_glass",
            lastUpdatedIso = "2027-01-01T10:00:00.450Z"
        )
        val driveNewerFractional = UserPreferencesBackup(
            themeId = "velvet_rose_gold",
            lastUpdatedIso = "2027-01-01T10:00:00.5Z"
        )
        val pickedDrive = ConflictResolutionEngine.resolvePreferencesConflict(localFractional, driveNewerFractional)
        assertEquals("velvet_rose_gold", pickedDrive.themeId)

        // Expired DMs must never resurrect across backup merge and offline items stay protected
        val now = 2_000_000_000_000L
        val validMsg = ChatMessage(id = "m-ok", sender = "Sam", text = "Keep me", status = "delivered", expiresAtMillis = now + 60_000L)
        val expiredMsg = ChatMessage(id = "m-exp", sender = "Sam", text = "Expired", status = "seen", expiresAtMillis = now - 5_000L)
        val queuedMsg = ChatMessage(id = "m-q", sender = "Me", text = "Pending", status = "sending")

        val merge = ConflictResolutionEngine.resolveDataConflict(
            localData = LocalDataSnapshot(
                messages = listOf(validMsg),
                chatHistory = mapOf("p1" to listOf(validMsg)),
                preferences = localFractional,
                offlineQueue = listOf(queuedMsg)
            ),
            driveData = DriveBackupPayload(
                backupVersion = 1,
                timestamp = now,
                lastUpdatedIso = "2027-01-01T10:00:00.5Z",
                userPreferences = driveNewerFractional,
                chatHistory = mapOf("p1" to listOf(validMsg.copy(status = "seen"), expiredMsg)),
                driveFileId = "b1"
            ),
            nowMillis = now
        )
        assertEquals(listOf("m-ok"), merge.mergedChatHistory["p1"]?.map { it.id })
        assertEquals("seen", merge.mergedChatHistory["p1"]?.first()?.status)
        assertEquals(1, merge.preservedOfflineQueue.size)
    }

    @Test
    fun blockingEnforcesMessageLockAndReactionsHonourPolicyAndLimit() {
        val repo = EchoTalkRepository.getInstance()
        val me = User(id = "rel-me", name = "Taylor", handle = "@taylor", age = 24, gender = "Other", bio = "", online = true)
        val friend = User(id = "rel-partner", name = "Jordan", handle = "@jordan", age = 25, gender = "Other", bio = "", online = true, isFriend = true)
        repo.activateAuthenticatedSession(me.id, me)
        repo.setUsersForTesting(listOf(me, friend))
        repo.setDMsDirect(
            mapOf(
                friend.id to listOf(
                    ChatMessage(id = "rel-dm-1", sender = "Jordan", text = "Hey!", status = "seen", timestampMillis = 10_000L)
                )
            )
        )

        // Blocked user cannot send DM
        repo.blockUser(friend.id)
        val (blockedOk, blockedReason) = repo.sendDM(friend.id, "Should not deliver")
        assertFalse(blockedOk)
        assertNotNull(blockedReason)

        // Unblocking restores messaging and reactions cleanly
        repo.unblockUser(friend.id)
        val (unblockedOk, _) = repo.sendDM(friend.id, "Back online 🌧️")
        assertTrue(unblockedOk)

        // Reaction cap at 3 evicts oldest without losing remaining reactions
        repo.toggleReactionOnDM(friend.id, "rel-dm-1", "❤️")
        repo.toggleReactionOnDM(friend.id, "rel-dm-1", "👍")
        repo.toggleReactionOnDM(friend.id, "rel-dm-1", "😂")
        repo.toggleReactionOnDM(friend.id, "rel-dm-1", "🔥")
        val updatedMsg = repo.dms.value[friend.id]?.find { it.id == "rel-dm-1" }
        assertNotNull(updatedMsg)
        assertEquals(3, updatedMsg!!.userReactions.keys.size)
    }

    @Test
    fun retryFailedUploadAlwaysClearsProgressOnFailureOrCancellation() = runBlocking {
        val repo = EchoTalkRepository.getInstance()
        val me = User(id = "rel-u1", name = "Morgan", handle = "@morgan", age = 24, gender = "Other", bio = "", online = true)
        val partner = User(id = "partner-x", name = "Alex", handle = "@alex", age = 24, gender = "Other", bio = "", online = true, isFriend = true)
        repo.activateAuthenticatedSession(me.id, me)
        repo.setUsersForTesting(listOf(me, partner))

        val failedDm = repo.recordFailedDM(
            recipientId = partner.id,
            text = "Photo",
            mediaUrl = "/nonexistent/path/missing_photo.jpg"
        )
        // Simulate failure when partner is blocked during retry
        repo.blockUser(partner.id)
        val (blockedOk, blockedErr) = repo.retryFailedDMWithUpload(context, partner.id, failedDm.id)
        assertFalse(blockedOk)
        assertNotNull(blockedErr)
        assertFalse(
            "Upload progress must be cleared on failure so spinner never hangs",
            repo.chatUploadProgress.value.containsKey(failedDm.id)
        )

        // Unblock and retry cleanly: progress remains empty afterward
        repo.unblockUser(partner.id)
        val (retryOk, _) = repo.retryFailedDMWithUpload(context, partner.id, failedDm.id)
        assertTrue(retryOk)
        assertTrue(
            "Upload progress map should be completely clean after retry completes",
            repo.chatUploadProgress.value.isEmpty()
        )
    }

    @Test
    fun realtimeHubWithRetryAndOfflineQueuePolicyAreConcurrencySafe() = runBlocking {
        // 1. withRetry succeeds after transient errors
        val attempts = AtomicInteger(0)
        val recovered = withRetry(times = 3, initialDelayMs = 1L) {
            if (attempts.incrementAndGet() < 3) throw IOException("transient")
            "ok"
        }
        assertEquals("ok", recovered)
        assertEquals(3, attempts.get())

        // 2. withRetry never swallows CancellationException
        var caughtCancel = false
        try {
            withRetry(times = 3, initialDelayMs = 1L) {
                throw CancellationException("caller cancelled")
            }
        } catch (_: CancellationException) {
            caughtCancel = true
        }
        assertTrue("CancellationException must propagate immediately", caughtCancel)

        // 3. RealtimeHub ref-counting across concurrent subscribers
        RealtimeHub.resetForTests()
        val starts = AtomicInteger(0)
        var createdJob: Job? = null
        coroutineScope {
            val a1 = async {
                RealtimeHub.acquire("room:alpha") {
                    starts.incrementAndGet()
                    Job().also { createdJob = it }
                }
            }
            val a2 = async {
                RealtimeHub.acquire("room:alpha") {
                    starts.incrementAndGet()
                    Job()
                }
            }
            awaitAll(a1, a2)
        }
        assertEquals(1, starts.get())
        assertEquals(1, RealtimeHub.activeTopicsCount())
        RealtimeHub.release("room:alpha")
        assertEquals(1, RealtimeHub.activeTopicsCount())
        assertTrue(createdJob?.isActive == true)
        RealtimeHub.release("room:alpha")
        assertEquals(0, RealtimeHub.activeTopicsCount())
        assertTrue(createdJob?.isCancelled == true)

        // 4. Thread-safe OfflineQueuePolicy timestamp formatting under 8-thread contention
        val pool = Executors.newFixedThreadPool(8)
        try {
            val tasks = (0 until 40).map { i ->
                Callable { OfflineQueuePolicy.formatTimestamp(1_735_689_600_000L + i * 60_000L) }
            }
            val results = pool.invokeAll(tasks).map { it.get() }
            assertTrue(results.all { it.isNotBlank() })
        } finally {
            pool.shutdownNow()
        }

        // 5. Backoff bounds & reconnect debounce invariants
        val minBackoff = OfflineQueuePolicy.computeJitteredBackoffDelayMs(0, randomUnit = 0.0)
        val maxBackoff = OfflineQueuePolicy.computeJitteredBackoffDelayMs(10, randomUnit = 1.0)
        assertTrue(minBackoff >= OfflineQueuePolicy.BASE_BACKOFF_MS)
        assertTrue(maxBackoff <= OfflineQueuePolicy.MAX_BACKOFF_MS)
        assertFalse(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 2_000L, lastFlushTriggerMs = 1_500L))
        assertTrue(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 3_100L, lastFlushTriggerMs = 1_500L))
    }

    @Test
    fun startupHydrationErrorRecoveryAndGifSecurityPoliciesHoldAppWide() {
        assertTrue(StartupHydrationPolicy.shouldRenderCachedContentImmediately(0, 1, false))
        assertFalse(StartupHydrationPolicy.resolveOfflineAfterHydration(previouslyOffline = true, anyRemoteSuccess = true, networkAvailable = true))
        assertTrue(StartupHydrationPolicy.resolveOfflineAfterHydration(previouslyOffline = false, anyRemoteSuccess = false, networkAvailable = false))

        assertEquals(ErrorCategory.RATE_LIMITED, ErrorRecoveryManager.classifyError(IllegalStateException("429 too many requests")))
        assertEquals(ErrorCategory.NETWORK, ErrorRecoveryManager.classifyError(java.net.SocketTimeoutException("timed out")))
        assertEquals(ErrorCategory.PERMISSION, ErrorRecoveryManager.classifyError(IllegalStateException("blocked by recipient")))
        assertFalse(ErrorRecoveryManager.isRecoverable(ErrorCategory.PERMISSION))
        assertTrue(ErrorRecoveryManager.isRecoverable(ErrorCategory.NETWORK))

        assertTrue(GifSearchService.classifyHttpError(401, GifProvider.KLIPY).contains("Secrets", ignoreCase = true))
        assertTrue(GifSearchService.classifyHttpError(429, GifProvider.GIPHY).contains("Retry", ignoreCase = true))
        assertFalse(GifSearchService.isSafeGifUrl("https://tenor.com/view/hello-123"))
        assertFalse(GifSearchService.isSafeGifUrl("http://media.giphy.com/a.gif"))
        assertTrue(GifSearchService.isSafeGifUrl("https://static.klipy.com/media/1/giphy.gif"))

        val prefs = EmojiDrawerPreferences.getInstance(context)
        assertFalse(prefs.toggleSavedGif(SavedGifEntry("t", "https://media.tenor.com/x.gif", "https://media.tenor.com/x.gif", "No", "tenor")))
        assertTrue(EmojiCatalog.allEntries.size >= 40)
        assertTrue(MessageReactionRules.orderedQuickBarEmojis(emptyMap(), 6).size == 6)
    }

    @Test
    fun weatherSystemsLightAndDarkPalettesAndCompanionsMaintainQualityInvariants() {
        val lightPal = weatherPalette(lightColorScheme())
        val darkPal = weatherPalette(darkColorScheme())
        WeatherKind.entries.forEach { kind ->
            assertTrue("Light $kind must be translucent (<0.95)", lightPal.getValue(kind).all { it.alpha < 0.95f })
            assertTrue("Dark $kind must be translucent (<0.95)", darkPal.getValue(kind).all { it.alpha < 0.95f })
            val pf = ParticleField(kind, count = 24)
            pf.step(0.016f, 0.5f)
            assertEquals(24, pf.particles.size)
        }

        // Every RainVariant completes a non-looping lifecycle cleanly
        RainVariant.entries.forEach { variant ->
            val sim = RainPhysicsSimulation(variant, count = 32, seed = 9L)
            val bar = Rect(0.04f, 0.90f, 0.96f, 0.98f)
            repeat(60) {
                sim.step(0.05f, obstacles = listOf(Rect(0.2f, 0.4f, 0.7f, 0.5f)), bottomBarRect = bar, puddleOnlyAftermath = false)
            }
            assertTrue("${variant.name} should collect puddle water", sim.puddleLevel > 0.02f)
            sim.step(0.03f, obstacles = emptyList(), bottomBarRect = bar, puddleOnlyAftermath = true, incomingSplashes = listOf(42L to 0.5f), puddleSplashYOverride = 0.28f)
            assertTrue("${variant.name} splash override should emit ripple near 0.28", sim.surfaceRipples.any { kotlin.math.abs(it.y - 0.28f) < 0.02f })
        }

        assertEquals(WeatherKind.SNOW, WeatherTriggers.primaryKind("❄️"))
        assertEquals(WeatherKind.RAIN, WeatherTriggers.primaryKind("🌧️"))
        assertTrue(RubyChatEngine.reply("🌧️", RubyState(), RubyMood.CALM).intent == RubyIntent.WEATHER)
        assertTrue(reactionPlan(WeatherKind.RAIN, Offset(100f, 100f)).isNotEmpty())
        assertTrue(snowPlan(Offset(100f, 100f)).isNotEmpty())
        assertTrue(rainPuddleAftermathPlan().isNotEmpty())
    }

    @Test
    fun rubyChatScreenRendersAndHandlesComposeLifecycleCleanly() {
        composeRule.setContent {
            EchoTalkTheme {
                RubyChatScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ruby_chat_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("ruby_chat_back_button").assertIsDisplayed()
        composeRule.onNodeWithTag("ruby_notebook_button").assertIsDisplayed()
        composeRule.onNodeWithTag("ruby_chat_input").assertIsDisplayed()
        composeRule.onNodeWithTag("ruby_chat_send_button").assertIsDisplayed()
    }
}

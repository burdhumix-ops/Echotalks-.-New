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
        EchoTalkRepository.getInstance().resetForTesting()
        EmojiDrawerPreferences.resetForTesting()
    }

    @After
    fun tearDown() = runBlocking {
        RealtimeHub.resetForTests()
        EmojiDrawerPreferences.resetForTesting()
        EchoTalkRepository.getInstance().resetForTesting()
        RobolectricTestCleanup.repairComposeSnapshotPipeline()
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

        val olderFailedDm = ChatMessage(
            id = "failed-older-1",
            sender = me.name,
            text = "Missing photo",
            status = "failed",
            mediaUrl = "/nonexistent/path/missing_photo.jpg",
            timestampMillis = 10_000L
        )
        val newerSentDm = ChatMessage(
            id = "sent-newer-2",
            sender = partner.name,
            text = "Later reply",
            status = "seen",
            timestampMillis = 20_000L
        )
        repo.setDMsDirect(mapOf(partner.id to listOf(olderFailedDm, newerSentDm)))

        // 1. Blocked recipient fails fast and NEVER enters upload progress map
        repo.blockUser(partner.id)
        val (blockedOk, blockedErr) = repo.retryFailedDMWithUpload(context, partner.id, olderFailedDm.id)
        assertFalse(blockedOk)
        assertTrue("Expected blocked error message, got: $blockedErr", blockedErr?.contains("blocked", ignoreCase = true) == true)
        assertFalse(
            "Upload progress must never start or linger for blocked recipients",
            repo.chatUploadProgress.value.containsKey(olderFailedDm.id)
        )
        assertTrue(
            "Failed DM must remain in thread after blocked fast-fail",
            repo.dms.value[partner.id]?.any { it.id == olderFailedDm.id && it.status == "failed" } == true
        )

        // 2. Unknown message ID returns clean failure without corrupting thread or progress
        val (missingOk, missingErr) = repo.retryFailedDMWithUpload(context, partner.id, "does-not-exist")
        assertFalse(missingOk)
        assertNotNull(missingErr)
        assertTrue(repo.chatUploadProgress.value.isEmpty())

        // 3. Unblocked non-friend at 3-message limit fails on retry, clears progress, preserves chronological order
        repo.unblockUser(partner.id)
        val stranger = User(id = "stranger-rel", name = "Riley", handle = "@riley", age = 24, gender = "Other", bio = "", online = true, isFriend = false)
        repo.setUsersForTesting(listOf(me, partner, stranger))
        val olderFailedStranger = ChatMessage(
            id = "failed-stranger-1",
            sender = me.name,
            text = "First pending photo",
            status = "failed",
            mediaUrl = "/nonexistent/path/missing_photo.jpg",
            timestampMillis = 10_000L
        )
        val sent2 = ChatMessage(id = "s-2", sender = me.name, text = "msg 2", status = "sent", timestampMillis = 20_000L)
        val sent3 = ChatMessage(id = "s-3", sender = me.name, text = "msg 3", status = "sent", timestampMillis = 30_000L)
        val sent4 = ChatMessage(id = "s-4", sender = me.name, text = "msg 4", status = "sent", timestampMillis = 40_000L)
        repo.setDMsDirect(mapOf(stranger.id to listOf(olderFailedStranger, sent2, sent3, sent4)))
        val (limitOk, limitErr) = repo.retryFailedDMWithUpload(context, stranger.id, olderFailedStranger.id)
        assertFalse("Retry exceeding 3-message non-friend cap must fail cleanly", limitOk)
        assertFalse("Failure message must be non-blank", limitErr.isNullOrBlank())
        assertTrue("Upload progress must be cleared on failure", repo.chatUploadProgress.value.isEmpty())
        val orderedAfterFail = repo.dms.value[stranger.id].orEmpty()
        assertEquals(
            "Failed older DM must remain chronologically ordered before newer messages",
            listOf(olderFailedStranger.id, sent2.id, sent3.id, sent4.id),
            orderedAfterFail.map { it.id }
        )

        // 4. Unblocked remote HTTPS / text retry path succeeds cleanly and clears progress
        val failedRemoteDm = ChatMessage(
            id = "failed-remote-3",
            sender = me.name,
            text = "Retry remote photo",
            status = "failed",
            mediaUrl = "https://example.com/already_uploaded.jpg",
            timestampMillis = 25_000L
        )
        repo.setDMsDirect(mapOf(partner.id to listOf(newerSentDm, failedRemoteDm)))
        val (remoteRetryOk, remoteRetryErr) = repo.retryFailedDMWithUpload(context, partner.id, failedRemoteDm.id)
        assertTrue("HTTPS media retry should succeed cleanly, err=$remoteRetryErr", remoteRetryOk)
        assertTrue("Upload progress map must be empty after retry completes", repo.chatUploadProgress.value.isEmpty())
        val afterRemoteRetry = repo.dms.value[partner.id].orEmpty()
        assertFalse("Retried failed DM ID should be replaced by sent DM", afterRemoteRetry.any { it.id == failedRemoteDm.id })
        assertTrue("Sent DM text must appear in thread", afterRemoteRetry.any { it.text == "Retry remote photo" && it.status != "failed" })

        // 5. Blocked recipient on direct retryFailedDM also fails fast without dropping failed DM
        val textFailedDm = ChatMessage(
            id = "failed-text-4",
            sender = me.name,
            text = "Blocked retry text",
            status = "failed",
            timestampMillis = 30_000L
        )
        repo.setDMsDirect(mapOf(partner.id to listOf(newerSentDm, textFailedDm)))
        repo.blockUser(partner.id)
        val (blockedDirectOk, blockedDirectErr) = repo.retryFailedDM(partner.id, textFailedDm.id)
        assertFalse(blockedDirectOk)
        assertTrue(blockedDirectErr?.contains("blocked", ignoreCase = true) == true)
        assertTrue(repo.dms.value[partner.id]?.any { it.id == textFailedDm.id && it.status == "failed" } == true)

        // 6. Local offline-fixture retry of local media path succeeds cleanly and clears progress
        repo.unblockUser(partner.id)
        val localFixtureFailed = repo.recordFailedDM(
            recipientId = partner.id,
            text = "Local retry photo",
            mediaUrl = "/local/fixture/photo.jpg"
        )
        repo.isLocalFixtureTestSession = true
        val (localRetryOk, localRetryErr) = repo.retryFailedDMWithUpload(context, partner.id, localFixtureFailed.id)
        assertTrue("Local fixture retry should succeed cleanly, err=$localRetryErr", localRetryOk)
        assertTrue(repo.chatUploadProgress.value.isEmpty())
        assertFalse(repo.dms.value[partner.id].orEmpty().any { it.id == localFixtureFailed.id })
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

        // 5. Backoff bounds & reconnect debounce invariants across extreme retry counts
        listOf(-5, -1, 0, 1, 2, 5, 10, 50, Int.MAX_VALUE).forEach { retryCount ->
            listOf(0.0, 0.25, 0.5, 0.75, 1.0).forEach { unit ->
                val delayMs = OfflineQueuePolicy.computeJitteredBackoffDelayMs(
                    retryCount = retryCount,
                    jitterFraction = 0.2f,
                    randomUnit = unit
                )
                assertTrue(
                    "Backoff out of bounds for retryCount=$retryCount unit=$unit: $delayMs",
                    delayMs in OfflineQueuePolicy.BASE_BACKOFF_MS..OfflineQueuePolicy.MAX_BACKOFF_MS
                )
            }
        }
        assertTrue(
            "Clock rollback should allow reconnect flush",
            OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 1_000L, lastFlushTriggerMs = 5_000L)
        )
        assertTrue(
            "First flush with last=0 should always trigger",
            OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 500L, lastFlushTriggerMs = 0L)
        )
        assertFalse(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 2_000L, lastFlushTriggerMs = 1_500L))
        assertTrue(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 3_100L, lastFlushTriggerMs = 1_500L))

        // 6. Heavy multi-threaded RealtimeHub acquire/release race across multiple topics
        RealtimeHub.resetForTests()
        val topicStarts = java.util.concurrent.ConcurrentHashMap<String, AtomicInteger>()
        val topicJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
        val topics = listOf("room:a", "room:b", "room:c", "dm:1")
        val racePool = Executors.newFixedThreadPool(8)
        try {
            val acquires = (0 until 80).map { i ->
                val topic = topics[i % topics.size]
                Callable {
                    runBlocking {
                        RealtimeHub.acquire(topic) {
                            topicStarts.computeIfAbsent(topic) { AtomicInteger(0) }.incrementAndGet()
                            Job().also { topicJobs[topic] = it }
                        }
                    }
                }
            }
            racePool.invokeAll(acquires).forEach { it.get() }
            assertEquals("All 4 topics must be active", topics.size, RealtimeHub.activeTopicsCount())
            topics.forEach { topic ->
                assertEquals("Topic $topic must start exactly once under contention", 1, topicStarts[topic]?.get())
                assertTrue("Topic $topic job must remain active", topicJobs[topic]?.isActive == true)
            }

            // Release 19 of 20 subscribers per topic -> all jobs must stay active
            val partialReleases = (0 until 76).map { i ->
                val topic = topics[i % topics.size]
                Callable { runBlocking { RealtimeHub.release(topic) } }
            }
            racePool.invokeAll(partialReleases).forEach { it.get() }
            assertEquals("Topics must stay alive while 1 ref remains", topics.size, RealtimeHub.activeTopicsCount())
            topics.forEach { topic ->
                assertTrue("Topic $topic job must still be active", topicJobs[topic]?.isActive == true)
            }

            // Release final subscriber per topic -> all jobs cancelled and count drops to 0
            val finalReleases = topics.map { topic ->
                Callable { runBlocking { RealtimeHub.release(topic) } }
            }
            racePool.invokeAll(finalReleases).forEach { it.get() }
            assertEquals(0, RealtimeHub.activeTopicsCount())
            topics.forEach { topic ->
                assertTrue("Topic $topic job must be cancelled after final release", topicJobs[topic]?.isCancelled == true)
            }
        } finally {
            racePool.shutdownNow()
        }
    }

    @Test
    fun conflictResolutionHandlesMalformedIsoNegativeOffsetsAndClockSkew() {
        val localValid = UserPreferencesBackup(
            themeId = "ember_smoke",
            lastUpdatedIso = "2027-01-01T10:00:00-05:00" // 15:00Z
        )
        val driveMalformed = UserPreferencesBackup(
            themeId = "black",
            lastUpdatedIso = "not-a-valid-iso-timestamp"
        )
        assertEquals(
            "Valid local ISO must beat malformed Drive ISO",
            "ember_smoke",
            ConflictResolutionEngine.resolvePreferencesConflict(localValid, driveMalformed).themeId
        )

        val driveBlank = UserPreferencesBackup(
            themeId = "ocean_haze",
            lastUpdatedIso = ""
        )
        assertEquals(
            "Valid local ISO must beat blank Drive ISO",
            "ember_smoke",
            ConflictResolutionEngine.resolvePreferencesConflict(localValid, driveBlank).themeId
        )

        val driveEarlierUtc = UserPreferencesBackup(
            themeId = "violet_dusk",
            lastUpdatedIso = "2027-01-01T14:59:59.999Z" // 1ms older than 10:00:00-05:00 (15:00:00.000Z)
        )
        assertEquals(
            "Negative offset equivalent to 15:00Z must beat 14:59:59.999Z",
            "ember_smoke",
            ConflictResolutionEngine.resolvePreferencesConflict(localValid, driveEarlierUtc).themeId
        )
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

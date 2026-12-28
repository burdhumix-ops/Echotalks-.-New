package co.znxdnd.echotalk

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.audio.VoiceNoteRecorder
import co.znxdnd.echotalk.companion.controller.CompanionFrameOptimizer
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.local.entity.PendingQueueEntity
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicPlaybackActionReceiver
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.MusicPlaybackNotificationController
import co.znxdnd.echotalk.media.MusicPlaybackState
import co.znxdnd.echotalk.media.NativeAudioBackend
import co.znxdnd.echotalk.data.remote.ResolvedAudioStream
import co.znxdnd.echotalk.media.PlaybackEngine
import co.znxdnd.echotalk.ui.components.MusicAction
import co.znxdnd.echotalk.ui.components.MusicMessageCard
import co.znxdnd.echotalk.ui.components.MusicMessageUi
import co.znxdnd.echotalk.ui.components.PlaybackUi
import co.znxdnd.echotalk.ui.components.swipeTabCenteredStartIndex
import co.znxdnd.echotalk.ui.components.swipeTabTargetStartIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HardcoreStabilityStressTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        MusicPlaybackManager.getInstance().resetForTests()
        MusicPlaybackNotificationController.resetForTests()
    }

    @After
    fun tearDown() {
        MusicPlaybackManager.getInstance().resetForTests()
        MusicPlaybackNotificationController.resetForTests()
        Dispatchers.resetMain()
    }

    @Test
    fun fuzzSwipeTabCenteredAndTargetStartIndexNeverOutOfBounds() {
        for (visibleSlots in 1..5) {
            for (itemCount in 0..20) {
                val maxStart = (itemCount - visibleSlots).coerceAtLeast(0)
                for (selectedIndex in -5..25) {
                    val centered = swipeTabCenteredStartIndex(selectedIndex, itemCount, visibleSlots)
                    val target = swipeTabTargetStartIndex(selectedIndex, itemCount, visibleSlots)
                    assertTrue(
                        "centered=$centered out of [0, $maxStart] for itemCount=$itemCount selected=$selectedIndex visible=$visibleSlots",
                        centered in 0..maxStart
                    )
                    assertTrue(
                        "target=$target out of [0, $maxStart] for itemCount=$itemCount selected=$selectedIndex visible=$visibleSlots",
                        target in 0..maxStart
                    )
                    if (selectedIndex in 0 until itemCount) {
                        assertTrue(
                            "selected=$selectedIndex must stay visible in [$centered, ${centered + visibleSlots - 1}]",
                            selectedIndex in centered until (centered + visibleSlots)
                        )
                        assertTrue(
                            "selected=$selectedIndex must stay visible in [$target, ${target + visibleSlots - 1}]",
                            selectedIndex in target until (target + visibleSlots)
                        )
                    }
                }
            }
        }
    }

    @Test
    fun musicMessageCardBackgroundToggleIsIconOnlyAndEmitsAction() {
        val actions = mutableListOf<MusicAction>()
        val music = MusicMessageUi(
            trackRef = "track_bg_1",
            title = "Neon Rain",
            artist = "Echo Artist",
            artworkUrl = "",
            sourceLabel = "Licensed",
            durationSeconds = 180,
            isOnlineOnly = false,
            isOfflineAvailable = true
        )

        composeRule.setContent {
            MaterialTheme {
                MusicMessageCard(
                    music = music,
                    playback = PlaybackUi(
                        isActive = true,
                        isPlaying = true,
                        isBuffering = false,
                        positionSeconds = 20,
                        durationSeconds = 180,
                        keepPlayingInBackground = true
                    ),
                    onAction = { actions += it }
                )
            }
        }
        composeRule.waitForIdle()

        val toggleNode = composeRule.onNodeWithTag("music_bg_toggle_track_bg_1")
        toggleNode.assertIsDisplayed()
        toggleNode.assert(
            hasContentDescription("Disable background playback") and
                SemanticsMatcher("has no visible text") { node ->
                    !node.config.contains(SemanticsProperties.Text)
                }
        )
        toggleNode.performClick()
        assertEquals(listOf(MusicAction.ToggleBackgroundPlayback), actions)
    }

    @Test
    fun musicMessageCardHidesBackgroundToggleForOnlineOnlyTracks() {
        val music = MusicMessageUi(
            trackRef = "track_online_1",
            title = "Stream Only",
            artist = "Live",
            artworkUrl = "",
            sourceLabel = "Online",
            durationSeconds = 120,
            isOnlineOnly = true,
            isOfflineAvailable = false
        )

        composeRule.setContent {
            MaterialTheme {
                MusicMessageCard(
                    music = music,
                    playback = PlaybackUi(
                        isActive = false,
                        isPlaying = false,
                        isBuffering = false,
                        positionSeconds = 0,
                        durationSeconds = 120,
                        keepPlayingInBackground = true
                    ),
                    onAction = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("music_bg_toggle_track_online_1").assertDoesNotExist()
    }

    @Test
    fun musicNotificationHasIconOnlyBackgroundToggleAndReceiverFlipsState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val track = MusicTrack(
            videoId = "bg_notif_1",
            title = "Night Drive",
            artist = "Synth Lab",
            thumbnailUrl = "",
            sourcePlatform = "licensed"
        )
        val state = MusicPlaybackState(
            activeTrack = track,
            isPlaying = true,
            activeEngine = PlaybackEngine.NATIVE_STREAM
        )

        val onNotif = MusicPlaybackNotificationController.buildNotification(context, state, keepInBackground = true)
        assertNotNull(onNotif)
        val onBgAction = onNotif!!.actions.firstOrNull { it.title.toString().isEmpty() }
        assertNotNull("Expected icon-only background toggle action with empty title", onBgAction)

        val offNotif = MusicPlaybackNotificationController.buildNotification(context, state, keepInBackground = false)
        assertNotNull(offNotif)
        val offBgAction = offNotif!!.actions.firstOrNull { it.title.toString().isEmpty() }
        assertNotNull("Expected icon-only background toggle action when OFF", offBgAction)

        val onlineState = state.copy(activeTrack = track.copy(sourcePlatform = "youtube"))
        val onlineNotif = MusicPlaybackNotificationController.buildNotification(context, onlineState, keepInBackground = true)
        assertNotNull(onlineNotif)
        assertNull(
            "Online-only tracks must not show background playback toggle in notification",
            onlineNotif!!.actions.firstOrNull { it.title.toString().isEmpty() }
        )

        val manager = MusicPlaybackManager.getInstance()
        manager.setKeepPlayingInBackground(true)
        val receiver = MusicPlaybackActionReceiver()
        receiver.onReceive(context, Intent(MusicPlaybackNotificationController.ACTION_TOGGLE_BACKGROUND))
        assertFalse(manager.keepPlayingInBackground.value)
        receiver.onReceive(context, Intent(MusicPlaybackNotificationController.ACTION_TOGGLE_BACKGROUND))
        assertTrue(manager.keepPlayingInBackground.value)
    }

    @Test
    fun companionFrameOptimizerSuppressesTenThousandMicroJittersAndHandlesEdgeValues() {
        var emissions = 0
        var lastX = 0.5f
        var lastY = 0.5f
        for (i in 1..10_000) {
            val nx = 0.5f + ((i % 4) * 0.001f)
            val ny = 0.5f + ((i % 3) * 0.001f)
            if (CompanionFrameOptimizer.isMeaningfulAnchorChange(lastX, lastY, nx, ny)) {
                emissions++
                lastX = nx
                lastY = ny
            }
        }
        assertEquals(0, emissions)
        assertFalse(CompanionFrameOptimizer.isMeaningfulAnchorChange(0.5f, 0.5f, Float.NaN, 0.5f))
        assertTrue(CompanionFrameOptimizer.isMeaningfulAnchorChange(0.5f, 0.5f, 0.51f, 0.5f))
        assertTrue(CompanionFrameOptimizer.shouldRefreshQuietHours(nowMs = 1_000L, lastCheckMs = 0L))
        assertFalse(CompanionFrameOptimizer.shouldRefreshQuietHours(nowMs = 500L, lastCheckMs = 400L))
    }

    @Test
    fun offlineQueueBackoffIsMonotonicAndSchemaAuthErrorsStopRetryingAtLimit() = runBlocking {
        var prevDelay = 0L
        for (retry in 0..10_000) {
            val delay = OfflineQueueManager.computeBackoffDelayMs(retry)
            assertTrue("Delay must be positive: $delay", delay >= 1_000L)
            assertTrue("Delay must be capped at 32s: $delay", delay <= 32_000L)
            assertTrue("Delay must be monotonic: $delay < $prevDelay", delay >= prevDelay)
            prevDelay = delay
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppRoomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            var now = 1_000_000L
            var attempts = 0
            val manager = OfflineQueueManager.createForTesting(
                context = context,
                dao = db.pendingQueueDao(),
                activeOwnerProvider = { "owner-stress-1" },
                nowProvider = { now },
                dispatcher = {
                    attempts++
                    Result.failure(IllegalStateException("401 Unauthorized: invalid JWT"))
                }
            )
            manager.enqueueMessage(
                recipientId = "partner-1",
                senderName = "Tester",
                text = "Should stop retrying",
                ownerAccountId = "owner-stress-1"
            )

            repeat(OfflineQueueManager.MAX_RETRY_ATTEMPTS + 5) {
                manager.flushQueue()
                now += 60_000L
            }

            assertEquals(
                "Auth/schema failures must stop at MAX_RETRY_ATTEMPTS instead of infinite looping",
                OfflineQueueManager.MAX_RETRY_ATTEMPTS,
                attempts
            )
            assertEquals(0, db.pendingQueueDao().getPendingForOwnerList("owner-stress-1").size)
            val stored = db.pendingQueueDao().getAllForOwnerList("owner-stress-1")
            assertEquals(1, stored.size)
            assertEquals(PendingQueueEntity.STATUS_PERMANENTLY_REJECTED, stored.first().status)
        } finally {
            db.close()
        }
    }

    @Test
    fun offlineQueueIsolatesOwnersAndPreservesUnacceptedTasksAcrossAccountSwitch() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppRoomDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            var activeOwner = "owner-a"
            val sentFor = mutableListOf<String>()
            val manager = OfflineQueueManager.createForTesting(
                context = context,
                dao = db.pendingQueueDao(),
                activeOwnerProvider = { activeOwner },
                nowProvider = { 5_000L },
                dispatcher = { task ->
                    sentFor += "${task.ownerAccountId}:${task.text}"
                    Result.success(null)
                }
            )
            manager.enqueueMessage("p1", "A", "msg-a-1", ownerAccountId = "owner-a")
            manager.enqueueMessage("p2", "B", "msg-b-1", ownerAccountId = "owner-b")

            activeOwner = "owner-a"
            manager.setActiveOwner("owner-a")
            assertEquals(1, manager.flushQueue())
            assertEquals(listOf("owner-a:msg-a-1"), sentFor)
            assertEquals(0, manager.getPendingCount("owner-a"))
            assertEquals(1, manager.getPendingCount("owner-b"))

            activeOwner = "owner-b"
            manager.setActiveOwner("owner-b")
            assertEquals(1, manager.flushQueue())
            assertEquals(listOf("owner-a:msg-a-1", "owner-b:msg-b-1"), sentFor)
        } finally {
            db.close()
        }
    }

    @Test
    fun voiceNoteRecorderSurvivesRapidStartCancelStopCyclesWithoutHanging() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val recorder = VoiceNoteRecorder(context)
        repeat(25) {
            recorder.startRecording()
            recorder.cancelRecording()
            val saved = recorder.stopAndSave()
            assertNull(saved)
            assertEquals(0f, recorder.liveLevel.value, 0.001f)
        }
    }

    @Test
    fun musicPlaybackRapidAudioFocusThrashResumesTransientAndStopsOnPermanent() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val fakeBackend = object : NativeAudioBackend {
            var playCalls = 0
            override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float) {
                playCalls++
                manager.onHostStateChangedForNativeTestReady(180, true)
            }
            override fun play() { playCalls++ }
            override fun pause() {}
            override fun seekTo(seconds: Float) {}
            override fun stop() {}
            override fun currentPositionSeconds(): Float = 55.25f
            override fun durationSeconds(): Int? = 180
            override fun release() {}
        }
        val track = MusicTrack(videoId = "thrash_1", title = "Focus Stress", artist = "Lab", thumbnailUrl = "")
        try {
            manager.configureForTests(
                resolver = { id, _ ->
                    ResolvedAudioStream(
                        videoId = id,
                        url = "https://example.com/audio.m4a",
                        mimeType = "audio/mp4",
                        userAgent = "EchoTalk/1.0",
                        expiresAtEpochSeconds = 2_000_000_000L
                    )
                },
                backend = fakeBackend
            )
            manager.playTrack(track)
            runCurrent()
            manager.seekTo(55.25f)
            manager.setAudioFocusHeldForTests(true)

            repeat(5) {
                manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
                runCurrent()
                assertFalse(manager.playbackState.value.isPlaying)
                manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_GAIN)
                runCurrent()
                assertTrue(manager.playbackState.value.isPlaying)
                assertEquals(55.25f, manager.playbackState.value.currentPositionSeconds, 0.05f)
            }

            manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_LOSS)
            runCurrent()
            assertFalse(manager.playbackState.value.isPlaying)
            manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_GAIN)
            runCurrent()
            assertFalse("Permanent audio focus loss must never auto-resume", manager.playbackState.value.isPlaying)
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.MusicSyncEvent
import co.znxdnd.echotalk.media.NativeAudioBackend
import co.znxdnd.echotalk.data.remote.ResolvedAudioStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Acceptance test for P4.7: Real-time shared queue syncs add, remove, and advance events.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SharedQueueRealtimeTest {

    private val testDispatcher = StandardTestDispatcher()
    private val trackA = MusicTrack("trkA", "First Track", "Artist A", "https://example.invalid/a.jpg")
    private val trackB = MusicTrack("trkB", "Second Track", "Artist B", "https://example.invalid/b.jpg")

    private class FakeBackend(private val manager: MusicPlaybackManager) : NativeAudioBackend {
        override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float) {
            manager.onHostStateChangedForNativeTestReady(180, true)
        }
        override fun play() = Unit
        override fun pause() = Unit
        override fun seekTo(seconds: Float) = Unit
        override fun stop() = Unit
        override fun currentPositionSeconds(): Float = 0f
        override fun durationSeconds(): Int = 180
        override fun release() = Unit
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        MusicPlaybackManager.getInstance().resetForTests()
    }

    @After
    fun tearDown() {
        MusicPlaybackManager.getInstance().resetForTests()
        Dispatchers.resetMain()
    }

    @Test
    fun enqueueRemoveAndAdvanceSyncSharedQueue() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        manager.configureForTests(
            resolver = { id, _ -> ResolvedAudioStream(id, "https://example.invalid/$id.mp4", "audio/mp4", "EchoTalk/1.0") },
            backend = FakeBackend(manager)
        )

        try {
            manager.startOrJoinListenTogether("conv_q", "p1", "Partner", trackA, "m1")
            runCurrent()

            val addedA = manager.enqueueSharedTrack(trackA, "m1", "conv_q")
            val addedB = manager.enqueueSharedTrack(trackB, "m2", "conv_q")
            assertEquals(2, manager.listenTogetherState.value.sharedQueue.size)

            // Incoming remote removal sync
            manager.onIncomingSyncEvent(
                MusicSyncEvent(
                    senderId = "p1",
                    senderName = "Partner",
                    conversationId = "conv_q",
                    action = "queue_remove",
                    queueItemId = addedA.id
                ),
                currentUserId = "me"
            )
            assertEquals(listOf(addedB.id), manager.listenTogetherState.value.sharedQueue.map { it.id })

            // Advancing plays next track and pops queue
            val next = manager.advanceSharedQueue()
            runCurrent()
            assertEquals(trackB.videoId, next?.track?.videoId)
            assertEquals(trackB.videoId, manager.playbackState.value.activeTrack?.videoId)
            assertTrue(manager.listenTogetherState.value.sharedQueue.isEmpty())
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }
}

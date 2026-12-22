package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.remote.ResolvedAudioStream
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.MusicSyncEvent
import co.znxdnd.echotalk.media.NativeAudioBackend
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SharedQueueReorderTest {

    private val testDispatcher = StandardTestDispatcher()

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
    fun reorderSharedQueueMovesTrackAndBroadcastsQueueSync() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val broadcasted = mutableListOf<MusicSyncEvent>()
        manager.configureForTests(
            resolver = { id, _ -> ResolvedAudioStream(id, "https://example.invalid/$id.mp4", "audio/mp4", "EchoTalk/1.0") },
            backend = FakeBackend(manager),
            syncBroadcaster = { broadcasted.add(it) }
        )

        try {
            val t1 = MusicTrack("v1", "One", "A", "https://example.invalid/1.jpg")
            val t2 = MusicTrack("v2", "Two", "B", "https://example.invalid/2.jpg")
            val t3 = MusicTrack("v3", "Three", "C", "https://example.invalid/3.jpg")

            manager.startOrJoinListenTogether("conv-q", "u2", "Sam", t1, "m1")
            runCurrent()
            val q1 = manager.enqueueSharedTrack(t1, "m1", "conv-q")
            val q2 = manager.enqueueSharedTrack(t2, "m2", "conv-q")
            val q3 = manager.enqueueSharedTrack(t3, "m3", "conv-q")
            broadcasted.clear()

            manager.reorderSharedQueue(fromIndex = 2, toIndex = 0)

            val idsAfter = manager.listenTogetherState.value.sharedQueue.map { it.id }
            assertEquals(listOf(q3.id, q1.id, q2.id), idsAfter)
            assertTrue(broadcasted.any { it.action == "queue_sync" && it.sharedQueue?.map { item -> item.id } == idsAfter })
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }
}

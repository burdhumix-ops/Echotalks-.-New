package co.znxdnd.echotalk

import android.media.AudioManager
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.remote.ResolvedAudioStream
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.MusicSyncEvent
import co.znxdnd.echotalk.media.NativeAudioBackend
import co.znxdnd.echotalk.media.PlaybackEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MusicPlaybackRecoveryTest {

    private val testDispatcher = StandardTestDispatcher()
    private val sampleTrack = MusicTrack(
        videoId = "recTrack01",
        title = "Signal Path",
        artist = "Test Artist",
        thumbnailUrl = "https://example.invalid/thumb.jpg",
        durationSeconds = 208
    )

    private class FakeNativeBackend(
        private val manager: MusicPlaybackManager,
        var autoReady: Boolean = true
    ) : NativeAudioBackend {
        val loadedPositions = mutableListOf<Float>()
        var playCalls = 0
        var pauseCalls = 0
        var stopCalls = 0
        var positionSec = 0f
        var durationSec: Int? = 208

        override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float) {
            loadedPositions.add(startPositionSeconds)
            positionSec = startPositionSeconds
            if (autoReady) {
                manager.onHostStateChangedForNativeTestReady(durationSec, true)
            }
        }

        override fun play() {
            playCalls += 1
        }

        override fun pause() {
            pauseCalls += 1
        }

        override fun seekTo(seconds: Float) {
            positionSec = seconds
        }

        override fun stop() {
            stopCalls += 1
        }

        override fun currentPositionSeconds(): Float = positionSec

        override fun durationSeconds(): Int? = durationSec

        override fun release() = Unit
    }

    private fun fakeStream(videoId: String, suffix: String = "1") = ResolvedAudioStream(
        videoId = videoId,
        url = "https://example.invalid/stream_$suffix.mp4",
        mimeType = "audio/mp4",
        userAgent = "EchoTalkTest/1.0",
        durationSeconds = 208,
        expiresAtEpochSeconds = 2_000_000_000L
    )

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
    fun `transient focus loss pauses and gain resumes from same position`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeNativeBackend(manager)
        try {
            manager.configureForTests(resolver = { id, _ -> fakeStream(id) }, backend = backend)

            manager.playTrack(sampleTrack)
            runCurrent()
            manager.seekTo(42.5f)
            manager.setAudioFocusHeldForTests(true)

            manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            runCurrent()

            assertFalse(manager.playbackState.value.isPlaying)
            assertFalse(manager.isFocusHeldForTests())
            assertTrue(manager.isPausedByFocusForTests())
            assertEquals(42.5f, manager.playbackState.value.currentPositionSeconds, 0.01f)
            assertTrue(manager.getPauseReasonsForTests().contains("FOCUS_LOSS_TRANSIENT"))

            manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_GAIN)
            runCurrent()

            assertTrue(manager.playbackState.value.isPlaying)
            assertTrue(manager.isFocusHeldForTests())
            assertFalse(manager.isPausedByFocusForTests())
            assertEquals(42.5f, manager.playbackState.value.currentPositionSeconds, 0.01f)
            assertEquals(1, backend.playCalls)
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }

    @Test
    fun `permanent focus loss pauses and does not resume on its own`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeNativeBackend(manager)
        manager.configureForTests(resolver = { id, _ -> fakeStream(id) }, backend = backend)

        manager.playTrack(sampleTrack)
        runCurrent()
        manager.seekTo(18f)
        manager.setAudioFocusHeldForTests(true)

        manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_LOSS)
        runCurrent()

        assertFalse(manager.playbackState.value.isPlaying)
        assertFalse(manager.isFocusHeldForTests())
        assertFalse(manager.isPausedByFocusForTests())
        assertTrue(manager.getPauseReasonsForTests().contains("FOCUS_LOSS_PERMANENT"))

        manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_GAIN)
        runCurrent()

        assertFalse(manager.playbackState.value.isPlaying)
        assertEquals(0, backend.playCalls)
    }

    @Test
    fun `focus changes while nothing is playing do nothing`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeNativeBackend(manager)
        manager.configureForTests(resolver = { id, _ -> fakeStream(id) }, backend = backend)

        manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_LOSS)
        manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_GAIN)
        runCurrent()

        assertFalse(manager.playbackState.value.isPlaying)
        assertFalse(manager.isFocusHeldForTests())
        assertFalse(manager.isPausedByFocusForTests())
        assertEquals(0, backend.pauseCalls)
        assertEquals(0, backend.playCalls)
        assertTrue(manager.getPauseReasonsForTests().isEmpty())
    }

    @Test
    fun `duckable transient focus loss keeps playback running`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeNativeBackend(manager)
        try {
            manager.configureForTests(resolver = { id, _ -> fakeStream(id) }, backend = backend)

            manager.playTrack(sampleTrack)
            runCurrent()
            manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
            runCurrent()

            assertTrue(manager.playbackState.value.isPlaying)
            assertEquals(0, backend.pauseCalls)
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }

    @Test
    fun `one stream error refreshes stream and resumes at saved position`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeNativeBackend(manager)
        var refreshCount = 0
        try {
            manager.configureForTests(
                resolver = { id, forceRefresh ->
                    if (forceRefresh) refreshCount += 1
                    fakeStream(id, suffix = if (forceRefresh) "refreshed" else "initial")
                },
                backend = backend
            )

            manager.playTrack(sampleTrack)
            runCurrent()
            backend.positionSec = 55f

            manager.onNativeErrorForTests("connection_reset")
            runCurrent()

            assertEquals(1, refreshCount)
            assertEquals(PlaybackEngine.NATIVE_STREAM, manager.playbackState.value.activeEngine)
            assertTrue(manager.playbackState.value.isPlaying)
            assertNull(manager.playbackState.value.errorMessage)
            assertEquals(55f, backend.loadedPositions.last(), 0.01f)
            assertTrue(manager.getPauseReasonsForTests().contains("STREAM_ERROR"))
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }

    @Test
    fun `three stream errors within sixty seconds stop with recovery message and keep position`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeNativeBackend(manager)
        var fakeNow = 100_000L
        manager.configureForTests(
            resolver = { id, forceRefresh -> fakeStream(id, if (forceRefresh) "r" else "i") },
            backend = backend,
            clockMs = { fakeNow }
        )

        manager.playTrack(sampleTrack)
        runCurrent()

        backend.positionSec = 60f
        manager.onNativeErrorForTests("err1")
        runCurrent()

        fakeNow += 15_000L
        backend.positionSec = 64f
        manager.onNativeErrorForTests("err2")
        runCurrent()

        fakeNow += 15_000L
        backend.positionSec = 67.5f
        manager.onNativeErrorForTests("err3")
        runCurrent()

        val state = manager.playbackState.value
        assertFalse(state.isPlaying)
        assertFalse(state.isBuffering)
        assertEquals(MusicPlaybackManager.STREAM_RECOVERY_FAILED_MESSAGE, state.errorMessage)
        assertEquals(67.5f, state.currentPositionSeconds, 0.01f)
        assertTrue(manager.getPauseReasonsForTests().contains("STREAM_RECOVERY_FAILED"))
    }

    @Test
    fun `premature stream end thirty seconds early recovers instead of logging track ended`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeNativeBackend(manager)
        var refreshCount = 0
        try {
            manager.configureForTests(
                resolver = { id, forceRefresh ->
                    if (forceRefresh) refreshCount += 1
                    fakeStream(id, if (forceRefresh) "recovered" else "initial")
                },
                backend = backend
            )

            manager.playTrack(sampleTrack)
            runCurrent()
            backend.positionSec = 178f // 30s before 208s duration

            manager.onNativeEndedForTests()
            runCurrent()

            assertEquals(1, refreshCount)
            assertTrue(manager.playbackState.value.isPlaying)
            assertEquals(178f, backend.loadedPositions.last(), 0.01f)
            assertTrue(manager.getPauseReasonsForTests().contains("STREAM_ERROR"))
            assertFalse(manager.getPauseReasonsForTests().contains("TRACK_ENDED"))
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }

    @Test
    fun `tap on play after stream recovery stop resumes from saved position`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeNativeBackend(manager)
        var fakeNow = 50_000L
        try {
            manager.configureForTests(
                resolver = { id, _ -> fakeStream(id) },
                backend = backend,
                clockMs = { fakeNow }
            )

            manager.playTrack(sampleTrack)
            runCurrent()
            repeat(3) { step ->
                fakeNow += 10_000L
                backend.positionSec = 70f + step
                manager.onNativeErrorForTests("drop_$step")
                runCurrent()
            }

            val savedPos = manager.playbackState.value.currentPositionSeconds
            assertEquals(72f, savedPos, 0.01f)
            assertEquals(MusicPlaybackManager.STREAM_RECOVERY_FAILED_MESSAGE, manager.playbackState.value.errorMessage)

            manager.toggleTrackPlayback(sampleTrack)
            runCurrent()

            assertTrue(manager.playbackState.value.isPlaying)
            assertNull(manager.playbackState.value.errorMessage)
            assertEquals(savedPos, backend.loadedPositions.last(), 0.01f)
        } finally {
            manager.stop(clearTrack = true)
            runCurrent()
        }
    }

    @Test
    fun `voice call and sync pause log exact reasons and do not auto resume`() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeNativeBackend(manager)
        manager.configureForTests(resolver = { id, _ -> fakeStream(id) }, backend = backend)

        manager.startOrJoinListenTogether("conv_sync", "p1", "Partner", sampleTrack, "m1")
        runCurrent()
        manager.onIncomingSyncEvent(
            MusicSyncEvent("p1", "Partner", "conv_sync", "pause", sampleTrack, "m1", 25f),
            currentUserId = "me"
        )
        runCurrent()
        assertFalse(manager.playbackState.value.isPlaying)
        assertTrue(manager.getPauseReasonsForTests().contains("SYNC_PAUSE"))

        manager.resume()
        runCurrent()
        manager.onVoiceRecordingOrCallStarted()
        runCurrent()
        assertFalse(manager.playbackState.value.isPlaying)
        assertTrue(manager.getPauseReasonsForTests().contains("VOICE_OR_CALL"))

        manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_GAIN)
        runCurrent()
        assertFalse(manager.playbackState.value.isPlaying)
    }
}

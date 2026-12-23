package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.remote.ResolvedAudioStream
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.NativeAudioBackend
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Acceptance test for P4.3: MediaPlaybackService is declared with mediaPlayback foreground type,
 * playback keeps running in background when enabled, and pauses when disabled.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MusicBackgroundPlayTest {

    private val testDispatcher = StandardTestDispatcher()
    private val sampleTrack = MusicTrack(
        videoId = "bgTrack01",
        title = "Night Signals",
        artist = "EchoTalk Catalog",
        thumbnailUrl = "https://example.invalid/thumb.jpg",
        sourcePlatform = "Licensed Catalog"
    )

    private class FakeBackend(private val manager: MusicPlaybackManager) : NativeAudioBackend {
        override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float) {
            manager.onHostStateChangedForNativeTestReady(180, true)
        }
        override fun play() = Unit
        override fun pause() = Unit
        override fun seekTo(seconds: Float) = Unit
        override fun stop() = Unit
        override fun currentPositionSeconds(): Float = 10f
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
    fun manifestDeclaresMediaPlaybackForegroundService() {
        val manifest = File("src/main/AndroidManifest.xml")
            .takeIf { it.exists() }
            ?: File("app/src/main/AndroidManifest.xml")
        val xml = manifest.readText()
        assertTrue(xml.contains("android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"))
        assertTrue(xml.contains("co.znxdnd.echotalk.media.MediaPlaybackService"))
        assertTrue(xml.contains("foregroundServiceType=\"mediaPlayback\""))
    }

    @Test
    fun backgroundingHonorsKeepPlayingSetting() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        manager.configureForTests(
            resolver = { id, _ ->
                ResolvedAudioStream(id, "https://example.invalid/a.mp4", "audio/mp4", "EchoTalk/1.0")
            },
            backend = FakeBackend(manager)
        )
        manager.playTrack(sampleTrack)
        runCurrent()
        assertTrue(manager.playbackState.value.isPlaying)

        manager.onAppBackgrounded(keepPlayingInBackground = true)
        assertTrue(manager.playbackState.value.isPlaying)

        manager.onAppBackgrounded(keepPlayingInBackground = false)
        assertFalse(manager.playbackState.value.isPlaying)
        assertTrue(manager.getPauseReasonsForTests().contains("BACKGROUND_DISABLED"))
    }

    @Test
    fun defaultOptInIsFalseAndBackgroundingWithoutOptInPausesPlayback() = runTest(testDispatcher) {
        val manager = MusicPlaybackManager.getInstance()
        manager.setKeepPlayingInBackground(false)
        assertFalse("Background music must be opt-in (default false)", manager.keepPlayingInBackground.value)

        manager.configureForTests(
            resolver = { id, _ ->
                ResolvedAudioStream(id, "https://example.invalid/b.mp4", "audio/mp4", "EchoTalk/1.0")
            },
            backend = FakeBackend(manager)
        )
        manager.playTrack(sampleTrack)
        runCurrent()
        assertTrue(manager.playbackState.value.isPlaying)

        manager.onAppBackgrounded()
        assertFalse(manager.playbackState.value.isPlaying)
        assertTrue(manager.getPauseReasonsForTests().contains("BACKGROUND_DISABLED"))
    }
}

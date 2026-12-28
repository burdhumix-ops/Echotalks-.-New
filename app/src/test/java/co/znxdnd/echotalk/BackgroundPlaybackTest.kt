package co.znxdnd.echotalk

import android.media.AudioManager
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.NativeAudioBackend
import co.znxdnd.echotalk.media.PlaybackEngine
import co.znxdnd.echotalk.data.remote.ResolvedAudioStream
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackgroundPlaybackTest {

    private class FakeBackend : NativeAudioBackend {
        var playing = false
        override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float) {
            playing = true
        }
        override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float, track: MusicTrack?) {
            playing = true
        }
        override fun play() { playing = true }
        override fun pause() { playing = false }
        override fun seekTo(seconds: Float) = Unit
        override fun stop() { playing = false }
        override fun currentPositionSeconds(): Float = 12f
        override fun durationSeconds(): Int = 180
        override fun release() { playing = false }
    }

    @Test
    fun backgroundMusicSettingDefaultsToOn() {
        assertTrue(EchoSettings().keepMusicPlayingInBackground)
        assertTrue(MusicPlaybackManager.getInstance().keepPlayingInBackground.value)
    }

    @Test
    fun transientAudioFocusLossPausesAndGainDoesNotAutoResume() {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeBackend()
        val testResolver: suspend (String, Boolean) -> ResolvedAudioStream? = { vId, _ ->
            ResolvedAudioStream(
                videoId = vId,
                url = "https://cdn.example.invalid/audio.mp4",
                mimeType = "audio/mp4",
                userAgent = "Test/1.0",
                expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 3600L
            )
        }
        manager.configureForTests(resolver = testResolver, backend = backend)

        val track = MusicTrack(
            videoId = "bg-focus-1",
            title = "Evening Drift",
            artist = "Harbor Band",
            thumbnailUrl = "",
            durationSeconds = 180,
            previewAudioUrl = "https://cdn.example.invalid/audio.mp4",
            sourcePlatform = "EchoTalk Licensed"
        )
        manager.playTrack(track = track, isPreviewMode = false)
        manager.onHostStateChangedForNativeTestReady(durationSeconds = 180, isPlaying = true)
        assertTrue(manager.playbackState.value.isPlaying)

        manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertFalse(manager.playbackState.value.isPlaying)

        manager.onAudioFocusChangeForTests(AudioManager.AUDIOFOCUS_GAIN)
        // Must remain paused until the user explicitly presses Play
        assertFalse(manager.playbackState.value.isPlaying)
        manager.stop(clearTrack = true)
    }

    @Test
    fun onlineOnlyTrackPausesWhenAppBackgrounded() {
        val manager = MusicPlaybackManager.getInstance()
        val backend = FakeBackend()
        val testResolver: suspend (String, Boolean) -> ResolvedAudioStream? = { vId, _ ->
            ResolvedAudioStream(
                videoId = vId,
                url = "https://cdn.example.invalid/audio.mp4",
                mimeType = "audio/mp4",
                userAgent = "Test/1.0",
                expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 3600L
            )
        }
        manager.configureForTests(resolver = testResolver, backend = backend)
        val track = MusicTrack(
            videoId = "bg-online-1",
            title = "Online Only Track",
            artist = "Remote",
            thumbnailUrl = "",
            durationSeconds = 180,
            previewAudioUrl = "https://cdn.example.invalid/audio.mp4",
            sourcePlatform = "Online Stream"
        )
        manager.playTrack(track = track, isPreviewMode = false)
        manager.onHostStateChangedForNativeTestReady(durationSeconds = 180, isPlaying = true)
        manager.onAppBackgrounded(keepPlayingInBackground = true)
        assertFalse(manager.playbackState.value.isPlaying)
        assertTrue(manager.getPauseReasonsForTests().contains("ONLINE_ONLY_BACKGROUND"))
        manager.stop(clearTrack = true)
    }
}

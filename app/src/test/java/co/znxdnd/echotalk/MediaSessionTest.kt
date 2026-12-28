package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.EchoMediaService
import co.znxdnd.echotalk.media.MusicPlaybackState
import co.znxdnd.echotalk.media.PlaybackEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSessionTest {

    @Test
    fun licensedPlayingTrackRunsInBackgroundSession() {
        val state = MusicPlaybackState(
            activeTrack = MusicTrack(
                videoId = "lic-1",
                title = "Harbor Morning",
                artist = "Studio Echo",
                thumbnailUrl = "",
                durationSeconds = 180,
                sourcePlatform = "EchoTalk Licensed"
            ),
            isPlaying = true,
            activeEngine = PlaybackEngine.NATIVE_STREAM,
            isPreviewMode = false
        )
        assertTrue(EchoMediaService.shouldRunBackgroundService(state, keepPlayingInBackground = true))
        assertFalse(EchoMediaService.shouldRunBackgroundService(state, keepPlayingInBackground = false))
    }

    @Test
    fun onlineOnlyOrEmbeddedTracksNeverRunBackgroundSession() {
        val onlineState = MusicPlaybackState(
            activeTrack = MusicTrack(
                videoId = "onl-1",
                title = "Stream Song",
                artist = "Online Artist",
                thumbnailUrl = "",
                durationSeconds = 200,
                sourcePlatform = "Online Stream"
            ),
            isPlaying = true,
            activeEngine = PlaybackEngine.NATIVE_STREAM,
            isPreviewMode = false
        )
        assertFalse(EchoMediaService.shouldRunBackgroundService(onlineState, keepPlayingInBackground = true))

        val embeddedState = onlineState.copy(
            activeTrack = onlineState.activeTrack!!.copy(sourcePlatform = "EchoTalk Licensed"),
            activeEngine = PlaybackEngine.YOUTUBE_IFRAME
        )
        assertFalse(EchoMediaService.shouldRunBackgroundService(embeddedState, keepPlayingInBackground = true))
    }

    @Test
    fun previewPlaybackNeverStartsBackgroundSession() {
        val state = MusicPlaybackState(
            activeTrack = MusicTrack(
                videoId = "prv-1",
                title = "Preview Song",
                artist = "Artist",
                thumbnailUrl = "",
                durationSeconds = 120,
                sourcePlatform = "Shared Upload"
            ),
            isPlaying = true,
            activeEngine = PlaybackEngine.NATIVE_STREAM,
            isPreviewMode = true
        )
        assertFalse(EchoMediaService.shouldRunBackgroundService(state, keepPlayingInBackground = true))
    }
}

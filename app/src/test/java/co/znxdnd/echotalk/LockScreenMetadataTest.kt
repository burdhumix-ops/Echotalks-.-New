package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicPlaybackManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LockScreenMetadataTest {

    @Test
    fun buildsCompleteLockScreenMediaMetadata() {
        val track = MusicTrack(
            videoId = "meta-1",
            title = "Blue Lantern",
            artist = "Coastline Quartet",
            thumbnailUrl = "https://cdn.example.invalid/lantern.png",
            durationSeconds = 210,
            sourcePlatform = "EchoTalk Licensed",
            album = "Harbor Sessions"
        )
        val metadata = MusicPlaybackManager.buildMediaMetadata(track)
        assertEquals("Blue Lantern", metadata.title?.toString())
        assertEquals("Coastline Quartet", metadata.artist?.toString())
        assertEquals("Harbor Sessions", metadata.albumTitle?.toString())
        assertNotNull(metadata.artworkUri)
        assertEquals("https://cdn.example.invalid/lantern.png", metadata.artworkUri.toString())
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicCacheManager
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test for P4.4: Licensed and uploaded tracks cache into bounded LRU storage;
 * YouTube tracks are strictly online-only and never downloaded or cached.
 */
class MusicAutoDownloadPolicyTest {

    @Test
    fun youtubeTracksAreNeverCachedWhileLicensedAndUploadedTracksAreCached() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "echotalk_music_cache_test_${System.nanoTime()}")
        try {
            val manager = MusicCacheManager(tempDir, maxCacheBytes = 100L)
            val ytTrack = MusicTrack(
                videoId = "yt0001",
                title = "Stream Song",
                artist = "YT Artist",
                thumbnailUrl = "https://example.invalid/1.jpg",
                sourcePlatform = "YouTube Music"
            )
            val licensedTrack = MusicTrack(
                videoId = "lic0001",
                title = "Catalog Song",
                artist = "Catalog Artist",
                thumbnailUrl = "https://example.invalid/2.jpg",
                sourcePlatform = "Licensed Catalog"
            )
            val uploadedTrack = MusicTrack(
                videoId = "upl0001",
                title = "User Upload",
                artist = "EchoTalk Member",
                thumbnailUrl = "https://example.invalid/3.jpg",
                sourcePlatform = "Uploaded Audio"
            )

            assertFalse(manager.canAutoDownload(ytTrack))
            assertTrue(ytTrack.isOnlineOnly)
            assertEquals("Online only", ytTrack.sourceBadgeLabel)
            assertNull(manager.putBytes(ytTrack, ByteArray(40) { 1 }))
            assertNull(manager.getCachedFile(ytTrack))

            assertTrue(manager.canAutoDownload(licensedTrack))
            assertNotNull(manager.putBytes(licensedTrack, ByteArray(60) { 2 }))
            assertTrue(manager.isTrackCached(licensedTrack))

            // Adding 60 bytes exceeds 100-byte cap, evicting oldest (licensedTrack)
            Thread.sleep(10L)
            assertTrue(manager.canAutoDownload(uploadedTrack))
            assertNotNull(manager.putBytes(uploadedTrack, ByteArray(60) { 3 }))
            assertTrue(manager.isTrackCached(uploadedTrack))
            assertFalse(manager.isTrackCached(licensedTrack))
            assertEquals(60L, manager.stats.value.usedBytes)
            assertEquals(1, manager.stats.value.trackCount)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}

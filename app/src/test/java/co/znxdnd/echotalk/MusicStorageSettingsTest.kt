package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicCacheManager
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test for P4.4 / P4.5: Storage settings exposes cached music size and Clear Cached Music.
 */
class MusicStorageSettingsTest {

    @Test
    fun clearAllRemovesCachedAudioAndResetsStats() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "echotalk_music_clear_test_${System.nanoTime()}")
        try {
            val manager = MusicCacheManager(tempDir)
            val track = MusicTrack(
                videoId = "lic_clear_1",
                title = "Offline Song",
                artist = "Studio",
                thumbnailUrl = "https://example.invalid/thumb.jpg",
                sourcePlatform = "Licensed Catalog"
            )
            manager.putBytes(track, ByteArray(1024) { 7 })
            assertEquals(1024L, manager.stats.value.usedBytes)
            assertEquals(1, manager.stats.value.trackCount)

            val freed = manager.clearAll()
            assertEquals(1024L, freed)
            assertEquals(0L, manager.stats.value.usedBytes)
            assertEquals(0, manager.stats.value.trackCount)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun settingsStoragePageIncludesCachedMusicCardAndClearButton() {
        val settingsFile = File("src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt")
            .takeIf { it.exists() }
            ?: File("app/src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt")
        val settingsDir = File(settingsFile.parentFile, "settings")
        val content = buildString {
            append(settingsFile.readText())
            settingsDir.listFiles { f -> f.extension == "kt" }?.sortedBy { it.name }?.forEach {
                append('\n').append(it.readText())
            }
        }
        assertTrue(content.contains("settings_music_cache_card"))
        assertTrue(content.contains("settings_clear_music_cache_button"))
        assertTrue(content.contains("Clear Cached Music"))
    }
}

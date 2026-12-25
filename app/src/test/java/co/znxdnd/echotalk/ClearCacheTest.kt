package co.znxdnd.echotalk

import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.core.storage.StorageCleanupHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class ClearCacheTest {

    @Test
    fun clearTemporaryCacheRemovesTempFilesWhilePreservingRoomDbAndUserFiles() {
        val context = ApplicationProvider.getApplicationContext<EchoTalkApplication>()
        val cacheImg = File(context.cacheDir, "temp_preview.jpg").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(4096) { 1 })
        }
        val codeCacheEntry = File(context.codeCacheDir, "shader.bin").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(1024) { 2 })
        }
        val roomDbFile = context.getDatabasePath("echotalk_room_db").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(2048) { 3 })
        }
        val userMediaFile = File(context.filesDir, "saved_sticker.webp").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(512) { 4 })
        }

        val before = StorageCleanupHelper.measure(context)
        assertTrue(before.cacheBytes >= 5120L)
        assertTrue(before.databaseBytes >= 2048L)

        val result = StorageCleanupHelper.clearTemporaryCache(context)
        assertTrue(result.freedBytes >= 5120L)
        assertEquals(0L, result.remainingCacheBytes)
        assertFalse(cacheImg.exists())
        assertFalse(codeCacheEntry.exists())

        // Critical durability check: Room database & user files are completely untouched
        assertTrue(roomDbFile.exists())
        assertEquals(2048L, roomDbFile.length())
        assertTrue(userMediaFile.exists())
        assertEquals(512L, userMediaFile.length())

        roomDbFile.delete()
        userMediaFile.delete()
    }
}

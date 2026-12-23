package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.media.ChatMediaPreparer
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatImageSendTest {

    @Test
    fun chatMediaBucket_isDedicatedAndDistinctFromProfileImages() {
        assertEquals("chat-media", SupabaseConfig.STORAGE_BUCKET_CHAT_MEDIA)
        assertNotEquals(
            SupabaseConfig.STORAGE_BUCKET_PROFILE_IMAGES,
            SupabaseConfig.STORAGE_BUCKET_CHAT_MEDIA
        )
    }

    @Test
    fun objectPath_usesUserIdPrefixUuidAndCleanExtension() {
        val uid = "8f1d45b2-0e4e-4d58-9c61-0123456789ab"
        val pathA = ChatMediaPreparer.generateObjectPath(uid, "jpg")
        val pathB = ChatMediaPreparer.generateObjectPath(uid, ".PNG")

        assertTrue(pathA.startsWith("$uid/"))
        assertTrue(pathA.endsWith(".jpg"))
        assertTrue(pathB.startsWith("$uid/"))
        assertTrue(pathB.endsWith(".png"))
        assertNotEquals(pathA, pathB)
        assertFalse(pathA.contains("chat_"))
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.LINK_PREVIEW_MAX_BYTES
import co.znxdnd.echotalk.data.chat.LINK_PREVIEW_TIMEOUT_MS
import co.znxdnd.echotalk.data.chat.isAllowedPreviewUrl
import co.znxdnd.echotalk.data.chat.isPublicHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkPreviewSafetyTest {
    @Test
    fun blocksLocalPrivateAndNonHttpsTargets() {
        assertEquals(4_000L, LINK_PREVIEW_TIMEOUT_MS)
        assertEquals(1024 * 1024, LINK_PREVIEW_MAX_BYTES)
        assertFalse(isPublicHost("localhost"))
        assertFalse(isPublicHost("printer.local"))
        assertFalse(isPublicHost("127.0.0.1"))
        assertFalse(isPublicHost("192.168.1.1"))
        assertFalse(isAllowedPreviewUrl("http://93.184.216.34"))
        assertTrue(isPublicHost("93.184.216.34"))
        assertTrue(isAllowedPreviewUrl("https://93.184.216.34/article"))
    }
}

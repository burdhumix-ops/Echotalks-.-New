package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.KeepMediaDuration
import co.znxdnd.echotalk.data.chat.MediaDownloadPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoDownloadTest {
    @Test
    fun appliesNetworkPolicyAndKeepMediaDurations() {
        val policy = MediaDownloadPolicy(wifiAutoDownload = true, mobileAutoDownload = false, roamingAutoDownload = false)
        assertTrue(policy.shouldAutoDownload(isWifi = true, isRoaming = false))
        assertFalse(policy.shouldAutoDownload(isWifi = false, isRoaming = false))
        assertFalse(policy.shouldAutoDownload(isWifi = false, isRoaming = true))

        assertEquals(30, KeepMediaDuration.DAYS_30.days)
        assertEquals(90, KeepMediaDuration.DAYS_90.days)
        assertNull(KeepMediaDuration.FOREVER.days)
    }
}

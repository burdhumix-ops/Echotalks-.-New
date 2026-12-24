package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.MediaDownloadPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataSaverTest {
    @Test
    fun dataSaverSuppressesMobileAndRoamingAutoDownload() {
        val policy = MediaDownloadPolicy(
            wifiAutoDownload = true,
            mobileAutoDownload = true,
            roamingAutoDownload = true,
            dataSaverForCalls = true
        )
        assertTrue(policy.shouldAutoDownload(isWifi = true, isRoaming = false))
        assertFalse(policy.shouldAutoDownload(isWifi = false, isRoaming = false))
        assertFalse(policy.shouldAutoDownload(isWifi = false, isRoaming = true))
    }
}

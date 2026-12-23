package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper
import co.znxdnd.echotalk.data.stories.DriveError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DriveErrorMappingTest {

    @Test
    fun `http status codes and quota reasons map to explicit user-friendly errors`() {
        assertEquals(DriveError.NO_CONSENT, DriveAccountAndErrorHelper.classifyHttpToDriveError(401, ""))
        assertEquals(
            DriveError.STORAGE_FULL,
            DriveAccountAndErrorHelper.classifyHttpToDriveError(
                403,
                """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}"""
            )
        )
        assertEquals(
            DriveError.NOT_AUTHORIZED_TO_FILE,
            DriveAccountAndErrorHelper.classifyHttpToDriveError(403, """{"error":{"message":"Forbidden"}}""")
        )
        assertEquals(DriveError.NOT_FOUND, DriveAccountAndErrorHelper.classifyHttpToDriveError(404, ""))
        assertEquals(DriveError.RATE_LIMITED, DriveAccountAndErrorHelper.classifyHttpToDriveError(429, ""))
        assertEquals(DriveError.SERVER_ERROR, DriveAccountAndErrorHelper.classifyHttpToDriveError(503, ""))

        assertTrue(DriveAccountAndErrorHelper.friendlyDriveErrorMessage(401).contains("expired", ignoreCase = true))
        assertTrue(
            DriveAccountAndErrorHelper.friendlyDriveErrorMessage(
                403,
                """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}"""
            ).contains("full", ignoreCase = true)
        )
        assertTrue(DriveAccountAndErrorHelper.friendlyDriveErrorMessage(429).contains("busy", ignoreCase = true))
        assertTrue(DriveAccountAndErrorHelper.friendlyDriveErrorMessage(500).contains("unavailable", ignoreCase = true))
        assertTrue(DriveAccountAndErrorHelper.friendlyDriveErrorMessage(null, isNetwork = true).contains("network", ignoreCase = true))
    }

    @Test
    fun `exponential backoff increases across 3 attempts and flags transient statuses`() {
        assertEquals(3, DriveAccountAndErrorHelper.MAX_TRANSIENT_RETRIES)
        val d1 = DriveAccountAndErrorHelper.computeBackoffDelayMs(1)
        val d2 = DriveAccountAndErrorHelper.computeBackoffDelayMs(2)
        val d3 = DriveAccountAndErrorHelper.computeBackoffDelayMs(3)
        assertTrue(d2 > d1 && d3 > d2)

        assertTrue(DriveAccountAndErrorHelper.isTransientStatusCode(429))
        assertTrue(DriveAccountAndErrorHelper.isTransientStatusCode(500))
        assertTrue(DriveAccountAndErrorHelper.isTransientStatusCode(503))
        assertFalse(DriveAccountAndErrorHelper.isTransientStatusCode(401))
        assertFalse(DriveAccountAndErrorHelper.isTransientStatusCode(404))
    }
}

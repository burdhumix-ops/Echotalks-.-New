package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.storage.DRIVE_FILE_SCOPE
import co.znxdnd.echotalk.data.storage.DRIVE_MULTIPART_MAX_BYTES
import co.znxdnd.echotalk.data.storage.DRIVE_RESUMABLE_CHUNK_GRANULARITY
import co.znxdnd.echotalk.data.storage.DriveException
import co.znxdnd.echotalk.data.storage.DriveHttp
import co.znxdnd.echotalk.data.storage.alignDriveResumableChunkSize
import co.znxdnd.echotalk.data.storage.shouldUseDriveMultipartUpload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveUploadTest {

    @Test
    fun usesDriveFileScopeAndSharedClient() {
        assertEquals("https://www.googleapis.com/auth/drive.file", DRIVE_FILE_SCOPE)
        assertSame(DriveHttp.client, DriveHttp.client)
    }

    @Test
    fun selectsMultipartUpTo5MbAndAlignsResumableChunksTo256KiB() {
        assertTrue(shouldUseDriveMultipartUpload(DRIVE_MULTIPART_MAX_BYTES))
        assertFalse(shouldUseDriveMultipartUpload(DRIVE_MULTIPART_MAX_BYTES + 1))

        assertEquals(DRIVE_RESUMABLE_CHUNK_GRANULARITY, alignDriveResumableChunkSize(1024))
        val aligned = alignDriveResumableChunkSize(600 * 1024)
        assertEquals(0, aligned % DRIVE_RESUMABLE_CHUNK_GRANULARITY)
        assertEquals(512 * 1024, aligned)
    }

    @Test
    fun driveExceptionMapsExactUserMessages() {
        val full = DriveException.from(403, """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}""")
        assertEquals("Your Google Drive is full. Free some space and try again.", full.message)

        val dl = DriveException.from(403, """{"error":{"errors":[{"reason":"downloadQuotaExceeded"}]}}""")
        assertEquals("Google Drive limit reached for today. Try again tomorrow.", dl.message)

        val appAuth = DriveException.from(403, """{"error":{"errors":[{"reason":"appNotAuthorizedToFile"}]}}""")
        assertEquals("Connect Google Drive again to continue.", appAuth.message)

        val auth = DriveException.from(401, "{}")
        assertTrue(auth.shouldReauthOnce)

        val busy = DriveException.from(429, "{}")
        assertTrue(busy.isTransient)
        assertEquals("Google Drive is busy. Try again later.", busy.message)
    }
}

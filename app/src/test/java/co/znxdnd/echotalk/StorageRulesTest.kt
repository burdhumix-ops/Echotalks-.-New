package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.stories.DriveFile
import co.znxdnd.echotalk.data.stories.StorageRules
import co.znxdnd.echotalk.data.stories.StorageStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageRulesTest {

    @Test
    fun `categorize separates saved live and unused with saved precedence`() {
        val files = listOf(
            DriveFile(id = "f1", name = "a.jpg", sizeBytes = 100L, createdTime = "2026-12-13T00:00:00Z"),
            DriveFile(id = "f2", name = "b.mp4", sizeBytes = 250L, createdTime = "2026-12-13T00:00:00Z"),
            DriveFile(id = "f3", name = "c.jpg", sizeBytes = 400L, createdTime = "2026-12-13T00:00:00Z"),
            DriveFile(id = "f4", name = "d.mp4", sizeBytes = 150L, createdTime = "2026-12-13T00:00:00Z")
        )
        val report = StorageRules.categorize(
            driveFiles = files,
            liveFileIds = setOf("f1", "f2"),
            savedFileIds = setOf("f1", "f4")
        )

        assertEquals(900L, report.totalBytes)
        assertEquals(250L, report.savedBytes)
        assertEquals(250L, report.liveBytes)
        assertEquals(400L, report.unusedBytes)
        assertEquals(2, report.savedCount)
        assertEquals(1, report.liveCount)
        assertEquals(1, report.unusedCount)
        assertEquals(StorageStatus.SAVED, report.items.first { it.driveFileId == "f1" }.status)
        assertEquals(StorageStatus.LIVE, report.items.first { it.driveFileId == "f2" }.status)
        assertEquals(StorageStatus.UNUSED, report.items.first { it.driveFileId == "f3" }.status)
        assertEquals(StorageStatus.SAVED, report.items.first { it.driveFileId == "f4" }.status)
    }

    @Test
    fun `formatBytes renders human readable units`() {
        assertEquals("0 B", StorageRules.formatBytes(0L))
        assertEquals("512 B", StorageRules.formatBytes(512L))
        assertEquals("1.5 KB", StorageRules.formatBytes(1536L))
        assertEquals("2.0 MB", StorageRules.formatBytes(2L * 1024 * 1024))
        assertEquals("1.0 GB", StorageRules.formatBytes(1024L * 1024 * 1024))
    }
}

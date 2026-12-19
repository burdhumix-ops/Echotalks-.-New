package co.znxdnd.echotalk.data.stories

enum class StorageStatus(val label: String) {
    SAVED("Saved to profile"),
    LIVE("Live story"),
    UNUSED("Unused")
}

data class StorageItem(
    val driveFileId: String,
    val name: String,
    val sizeBytes: Long,
    val createdTime: String,
    val status: StorageStatus,
    val sourceStoryId: String? = null,
    val caption: String? = null
)

data class StorageReport(
    val totalBytes: Long,
    val savedBytes: Long,
    val liveBytes: Long,
    val unusedBytes: Long,
    val savedCount: Int,
    val liveCount: Int,
    val unusedCount: Int,
    val items: List<StorageItem>
)

object StorageRules {
    fun categorize(
        driveFiles: List<DriveFile>,
        liveFileIds: Set<String>,
        savedFileIds: Set<String>
    ): StorageReport {
        var savedBytes = 0L
        var liveBytes = 0L
        var unusedBytes = 0L
        var savedCount = 0
        var liveCount = 0
        var unusedCount = 0

        val items = driveFiles.map { file ->
            val status = when {
                savedFileIds.contains(file.id) -> {
                    savedBytes += file.sizeBytes
                    savedCount++
                    StorageStatus.SAVED
                }
                liveFileIds.contains(file.id) -> {
                    liveBytes += file.sizeBytes
                    liveCount++
                    StorageStatus.LIVE
                }
                else -> {
                    unusedBytes += file.sizeBytes
                    unusedCount++
                    StorageStatus.UNUSED
                }
            }
            StorageItem(
                driveFileId = file.id,
                name = file.name,
                sizeBytes = file.sizeBytes,
                createdTime = file.createdTime,
                status = status
            )
        }

        val totalBytes = savedBytes + liveBytes + unusedBytes
        return StorageReport(
            totalBytes = totalBytes,
            savedBytes = savedBytes,
            liveBytes = liveBytes,
            unusedBytes = unusedBytes,
            savedCount = savedCount,
            liveCount = liveCount,
            unusedCount = unusedCount,
            items = items
        )
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> "%.1f GB".format(bytes / gb)
            bytes >= mb -> "%.1f MB".format(bytes / mb)
            bytes >= kb -> "%.1f KB".format(bytes / kb)
            else -> "$bytes B"
        }
    }
}

package co.znxdnd.echotalk.core.storage

import android.content.Context
import coil.Coil
import java.io.File

data class StorageBreakdown(
    val cacheBytes: Long,
    val databaseBytes: Long,
    val filesBytes: Long
) {
    val totalManagedBytes: Long
        get() = cacheBytes + databaseBytes + filesBytes
}

data class ClearCacheResult(
    val freedBytes: Long,
    val remainingCacheBytes: Long,
    val preservedDatabaseBytes: Long
)

/**
 * Computes storage breakdown cleanly and clears ONLY temporary cache directories and Coil
 * memory cache, preserving messages (Room SQLite), DataStore preferences, auth files,
 * and offline media/stickers stored in filesDir.
 */
object StorageCleanupHelper {

    fun measure(context: Context): StorageBreakdown {
        val cacheBytes = dirSize(context.cacheDir) + dirSize(context.codeCacheDir)
        val databaseBytes = context.databaseList()?.sumOf { dbName ->
            context.getDatabasePath(dbName).takeIf { it.exists() }?.length() ?: 0L
        } ?: 0L
        val filesBytes = dirSize(context.filesDir)
        return StorageBreakdown(
            cacheBytes = cacheBytes,
            databaseBytes = databaseBytes,
            filesBytes = filesBytes
        )
    }

    fun clearTemporaryCache(context: Context): ClearCacheResult {
        val before = measure(context)
        clearDirectoryContents(context.cacheDir)
        clearDirectoryContents(context.codeCacheDir)
        runCatching { Coil.imageLoader(context).memoryCache?.clear() }
        val after = measure(context)
        return ClearCacheResult(
            freedBytes = (before.cacheBytes - after.cacheBytes).coerceAtLeast(0L),
            remainingCacheBytes = after.cacheBytes,
            preservedDatabaseBytes = after.databaseBytes
        )
    }

    private fun clearDirectoryContents(dir: File?) {
        if (dir == null || !dir.exists()) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }
}

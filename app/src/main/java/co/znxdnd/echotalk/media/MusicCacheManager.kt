package co.znxdnd.echotalk.media

import android.content.Context
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.utils.AppDispatchers
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class MusicCacheStats(
    val usedBytes: Long = 0L,
    val trackCount: Int = 0,
    val maxBytes: Long = MusicCacheManager.MAX_CACHE_BYTES
)

/**
 * Bounded 500 MB LRU disk cache for Licensed and Uploaded music tracks.
 * YouTube tracks are strictly online-only and are never downloaded or cached here.
 */
class MusicCacheManager(
    private val cacheDirectory: File,
    private val maxCacheBytes: Long = MAX_CACHE_BYTES
) {
    private val _stats = MutableStateFlow(MusicCacheStats(maxBytes = maxCacheBytes))
    val stats: StateFlow<MusicCacheStats> = _stats.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var protectedFileKeys: Set<String> = emptySet()

    fun setProtectedTracks(tracks: List<MusicTrack>) {
        protectedFileKeys = tracks.filter { canAutoDownload(it) }.map { fileKey(it) }.toSet()
    }

    init {
        refreshStats()
    }

    fun canAutoDownload(track: MusicTrack): Boolean {
        return track.supportsOfflineCache && !track.isOnlineOnly
    }

    fun fileKey(track: MusicTrack): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${track.sourcePlatform}|${track.videoId}".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "$digest.audio"
    }

    fun getCachedFile(track: MusicTrack): File? {
        if (!canAutoDownload(track)) return null
        val file = File(cacheDirectory, fileKey(track))
        if (!file.exists() || file.length() <= 0L) return null
        // Touch mtime to maintain LRU ordering
        runCatching { file.setLastModified(System.currentTimeMillis()) }
        return file
    }

    fun isTrackCached(track: MusicTrack): Boolean = getCachedFile(track) != null

    /**
     * Stores raw bytes for a licensed or uploaded track and enforces the 500 MB LRU cap.
     * Returns null without writing if the track is YouTube / online-only.
     */
    fun putBytes(track: MusicTrack, bytes: ByteArray): File? {
        if (!canAutoDownload(track) || bytes.isEmpty()) return null
        if (!cacheDirectory.exists()) cacheDirectory.mkdirs()
        val target = File(cacheDirectory, fileKey(track))
        val tmp = File(cacheDirectory, "${fileKey(track)}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
        runCatching { target.setLastModified(System.currentTimeMillis()) }
        evictIfNeeded()
        refreshStats()
        return target
    }

    suspend fun downloadIfAllowed(track: MusicTrack, urlOverride: String? = null): File? =
        withContext(AppDispatchers.io) {
            if (!canAutoDownload(track)) return@withContext null
            getCachedFile(track)?.let { return@withContext it }
            val url = (urlOverride ?: track.previewAudioUrl)?.trim()
                ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                ?: return@withContext null
            runCatching {
                val request = Request.Builder().url(url).build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val bodyBytes = response.body?.bytes() ?: return@withContext null
                    if (bodyBytes.isEmpty() || bodyBytes.size.toLong() > maxCacheBytes) {
                        return@withContext null
                    }
                    putBytes(track, bodyBytes)
                }
            }.getOrNull()
        }

    fun evictIfNeeded() {
        val files = cacheDirectory.listFiles()?.filter { it.isFile && it.name.endsWith(".audio") }
            ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxCacheBytes) return
        val protectedSnapshot = protectedFileKeys
        val oldestFirst = files
            .filterNot { it.name in protectedSnapshot }
            .sortedBy { it.lastModified() }
        for (file in oldestFirst) {
            if (total <= maxCacheBytes) break
            val size = file.length()
            if (file.delete()) {
                total -= size
            }
        }
        refreshStats()
    }

    fun clearAll(): Long {
        val files = cacheDirectory.listFiles().orEmpty()
        var freed = 0L
        files.forEach { file ->
            if (file.isFile) {
                val size = file.length()
                if (file.delete()) freed += size
            } else if (file.isDirectory) {
                freed += file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                file.deleteRecursively()
            }
        }
        refreshStats()
        return freed
    }

    fun refreshStats(): MusicCacheStats {
        val files = cacheDirectory.listFiles()?.filter { it.isFile && it.name.endsWith(".audio") }.orEmpty()
        val updated = MusicCacheStats(
            usedBytes = files.sumOf { it.length() },
            trackCount = files.size,
            maxBytes = maxCacheBytes
        )
        _stats.value = updated
        return updated
    }

    companion object {
        const val MAX_CACHE_BYTES: Long = 500L * 1024L * 1024L
        const val CACHE_DIR_NAME = "music_cache"

        @Volatile
        private var instance: MusicCacheManager? = null

        fun getInstance(context: Context): MusicCacheManager {
            return instance ?: synchronized(this) {
                instance ?: MusicCacheManager(
                    cacheDirectory = File(context.applicationContext.filesDir, CACHE_DIR_NAME)
                ).also { instance = it }
            }
        }

        fun resetForTests() {
            instance = null
        }
    }
}

package co.znxdnd.echotalk.core.debug

import android.util.Log
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.core.cache.CacheRegistry
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Debug-only lightweight runtime telemetry logger.
 * Emits at most one numeric line per minute containing zero PII, IDs, names, paths, or user text.
 * Completely no-ops in release builds.
 */
object HeapSampler {
    private const val TAG = "EchoHeapSampler"
    const val SAMPLE_INTERVAL_MS = 60_000L

    private val lastSampleAtMs = AtomicLong(0L)
    private val droppedFrames = AtomicInteger(0)

    fun recordDroppedFrame() {
        if (!BuildConfig.DEBUG) return
        droppedFrames.incrementAndGet()
    }

    fun sampleIfDue(
        nowMs: Long = System.currentTimeMillis(),
        force: Boolean = false,
        sink: ((String) -> Unit)? = null
    ): String? {
        if (!BuildConfig.DEBUG) return null
        val prev = lastSampleAtMs.get()
        if (!force && (nowMs - prev) < SAMPLE_INTERVAL_MS) return null
        if (!lastSampleAtMs.compareAndSet(prev, nowMs) && !force) return null

        val rt = Runtime.getRuntime()
        val usedMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).coerceAtLeast(0L)
        val maxMb = (rt.maxMemory() / (1024L * 1024L)).coerceAtLeast(1L)
        val cacheCount = CacheRegistry.totalEntries()
        val dropped = droppedFrames.getAndSet(0)

        val line = "heap_mb=$usedMb max_mb=$maxMb caches=$cacheCount dropped_frames=$dropped"
        if (sink != null) {
            sink(line)
        } else {
            runCatching { Log.d(TAG, line) }
        }
        return line
    }
}

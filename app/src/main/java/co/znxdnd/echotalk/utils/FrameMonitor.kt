package co.znxdnd.echotalk.utils

import android.util.Log
import co.znxdnd.echotalk.BuildConfig

data class FrameMonitorSnapshot(
    val sampleCount: Int,
    val avgFrameMs: Float,
    val droppedFrames: Int
)

/**
 * Debug-only frame-time monitor. Every 60 seconds in debug builds, logs average
 * frame time and dropped frame count. Completely no-op in release builds.
 */
object FrameMonitor {
    private const val TAG = "FrameMonitor"
    const val REPORT_INTERVAL_MS = 60_000L
    const val SIXTY_FPS_BUDGET_MS = 16.67f
    const val THIRTY_FPS_BUDGET_MS = 33.33f

    private val lock = Any()
    private var windowStartMs: Long = 0L
    private var totalFrameMs: Double = 0.0
    private var sampleCount: Int = 0
    private var droppedFrames: Int = 0

    fun recordFrame(
        frameDurationMs: Float,
        targetFps: Int = 60,
        nowMs: Long = System.currentTimeMillis(),
        isDebug: Boolean = BuildConfig.DEBUG,
        onReport: ((FrameMonitorSnapshot) -> Unit)? = null
    ) {
        if (!isDebug) return
        if (!frameDurationMs.isFinite() || frameDurationMs < 0f) return

        val budgetMs = if (targetFps <= 30) THIRTY_FPS_BUDGET_MS else SIXTY_FPS_BUDGET_MS
        var report: FrameMonitorSnapshot? = null
        synchronized(lock) {
            if (windowStartMs == 0L) {
                windowStartMs = nowMs
            }
            totalFrameMs += frameDurationMs.toDouble()
            sampleCount += 1
            if (frameDurationMs > budgetMs) {
                droppedFrames += 1
            }
            if (nowMs - windowStartMs >= REPORT_INTERVAL_MS && sampleCount > 0) {
                report = FrameMonitorSnapshot(
                    sampleCount = sampleCount,
                    avgFrameMs = (totalFrameMs / sampleCount).toFloat(),
                    droppedFrames = droppedFrames
                )
                windowStartMs = nowMs
                totalFrameMs = 0.0
                sampleCount = 0
                droppedFrames = 0
            }
        }
        report?.let { snapshot ->
            if (onReport != null) {
                onReport(snapshot)
            } else {
                Log.d(
                    TAG,
                    "avgFrameMs=${"%.2f".format(snapshot.avgFrameMs)} dropped=${snapshot.droppedFrames} samples=${snapshot.sampleCount}"
                )
            }
        }
    }

    fun currentWindowSnapshot(): FrameMonitorSnapshot = synchronized(lock) {
        val avg = if (sampleCount > 0) (totalFrameMs / sampleCount).toFloat() else 0f
        FrameMonitorSnapshot(sampleCount, avg, droppedFrames)
    }

    fun resetForTesting() = synchronized(lock) {
        windowStartMs = 0L
        totalFrameMs = 0.0
        sampleCount = 0
        droppedFrames = 0
    }
}

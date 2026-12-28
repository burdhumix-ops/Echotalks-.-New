package co.znxdnd.echotalk

import co.znxdnd.echotalk.utils.FrameMonitor
import co.znxdnd.echotalk.utils.FrameMonitorSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class FrameMonitorTest {

    @Before
    fun setUp() {
        FrameMonitor.resetForTesting()
    }

    @Test
    fun releaseModeIsCompleteNoOp() {
        var emitted: FrameMonitorSnapshot? = null
        FrameMonitor.recordFrame(
            frameDurationMs = 40f,
            targetFps = 60,
            nowMs = 1_000L,
            isDebug = false,
            onReport = { emitted = it }
        )
        FrameMonitor.recordFrame(
            frameDurationMs = 50f,
            targetFps = 60,
            nowMs = 70_000L,
            isDebug = false,
            onReport = { emitted = it }
        )

        assertNull(emitted)
        val snap = FrameMonitor.currentWindowSnapshot()
        assertEquals(0, snap.sampleCount)
        assertEquals(0, snap.droppedFrames)
    }

    @Test
    fun debugModeTracksAverageAndDroppedFramesAndEmitsEveryMinute() {
        var emitted: FrameMonitorSnapshot? = null
        val start = 10_000L

        // Within 60fps budget
        FrameMonitor.recordFrame(10f, targetFps = 60, nowMs = start, isDebug = true) { emitted = it }
        // Exceeds 60fps budget (16.67ms)
        FrameMonitor.recordFrame(20f, targetFps = 60, nowMs = start + 1_000L, isDebug = true) { emitted = it }
        // Ignored invalid input
        FrameMonitor.recordFrame(Float.NaN, targetFps = 60, nowMs = start + 2_000L, isDebug = true) { emitted = it }
        FrameMonitor.recordFrame(-5f, targetFps = 60, nowMs = start + 3_000L, isDebug = true) { emitted = it }
        assertNull(emitted)

        // 30fps budget is 33.33ms so 30ms is not dropped; crossing 60s emits snapshot
        FrameMonitor.recordFrame(
            frameDurationMs = 30f,
            targetFps = 30,
            nowMs = start + FrameMonitor.REPORT_INTERVAL_MS,
            isDebug = true
        ) { emitted = it }

        val snapshot = emitted
        assertNotNull(snapshot)
        assertEquals(3, snapshot!!.sampleCount)
        assertEquals(20f, snapshot.avgFrameMs, 0.01f)
        assertEquals(1, snapshot.droppedFrames)

        // Window resets after report emission
        assertEquals(0, FrameMonitor.currentWindowSnapshot().sampleCount)
    }
}

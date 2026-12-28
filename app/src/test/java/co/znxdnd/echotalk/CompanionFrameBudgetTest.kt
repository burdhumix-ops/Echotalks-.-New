package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.controller.CompanionFrameOptimizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionFrameBudgetTest {

    @Test
    fun anchorChangeBelowHalfPercentIsIgnoredAndAboveIsEmitted() {
        assertEquals(0.005f, CompanionFrameOptimizer.ANCHOR_CHANGE_THRESHOLD, 0.0001f)
        assertFalse(
            CompanionFrameOptimizer.isMeaningfulAnchorChange(
                oldNormX = 0.500f,
                oldNormY = 0.700f,
                newNormX = 0.504f,
                newNormY = 0.703f
            )
        )
        assertTrue(
            CompanionFrameOptimizer.isMeaningfulAnchorChange(
                oldNormX = 0.500f,
                oldNormY = 0.700f,
                newNormX = 0.506f,
                newNormY = 0.700f
            )
        )
        assertTrue(
            CompanionFrameOptimizer.isMeaningfulAnchorChange(
                oldNormX = 0.500f,
                oldNormY = 0.700f,
                newNormX = 0.500f,
                newNormY = 0.706f
            )
        )
    }

    @Test
    fun quietHoursRefreshIsCachedForOneSecond() {
        assertEquals(1_000L, CompanionFrameOptimizer.QUIET_HOURS_REFRESH_INTERVAL_MS)
        assertTrue(CompanionFrameOptimizer.shouldRefreshQuietHours(nowMs = 1_000L, lastCheckMs = 0L))
        assertFalse(CompanionFrameOptimizer.shouldRefreshQuietHours(nowMs = 1_500L, lastCheckMs = 1_000L))
        assertFalse(CompanionFrameOptimizer.shouldRefreshQuietHours(nowMs = 1_999L, lastCheckMs = 1_000L))
        assertTrue(CompanionFrameOptimizer.shouldRefreshQuietHours(nowMs = 2_000L, lastCheckMs = 1_000L))
    }

    @Test
    fun virtualFloorRebuildsOnlyWhenDimensionsOrFloorYChange() {
        assertTrue(
            CompanionFrameOptimizer.shouldRebuildVirtualFloor(
                cachedW = 0f,
                cachedH = 0f,
                cachedFloorY = 0f,
                activeW = 1080f,
                activeH = 2400f,
                activeFloorY = 2200f
            )
        )
        assertFalse(
            CompanionFrameOptimizer.shouldRebuildVirtualFloor(
                cachedW = 1080f,
                cachedH = 2400f,
                cachedFloorY = 2200f,
                activeW = 1080.2f,
                activeH = 2400.1f,
                activeFloorY = 2200.4f
            )
        )
        assertTrue(
            CompanionFrameOptimizer.shouldRebuildVirtualFloor(
                cachedW = 1080f,
                cachedH = 2400f,
                cachedFloorY = 2200f,
                activeW = 1080f,
                activeH = 2400f,
                activeFloorY = 2198f
            )
        )
    }

    @Test
    fun frameIntervalDropsToThirtyFpsForBatterySaverOrLowEndDevice() {
        assertFalse(CompanionFrameOptimizer.shouldThrottleTo30Fps(isBatterySaverOn = false, isLowEndDevice = false))
        assertTrue(CompanionFrameOptimizer.shouldThrottleTo30Fps(isBatterySaverOn = true, isLowEndDevice = false))
        assertTrue(CompanionFrameOptimizer.shouldThrottleTo30Fps(isBatterySaverOn = false, isLowEndDevice = true))

        assertEquals(
            CompanionFrameOptimizer.FRAME_INTERVAL_60_FPS_NANOS,
            CompanionFrameOptimizer.targetFrameIntervalNanos(isBatterySaverOn = false, isLowEndDevice = false)
        )
        assertEquals(
            CompanionFrameOptimizer.FRAME_INTERVAL_30_FPS_NANOS,
            CompanionFrameOptimizer.targetFrameIntervalNanos(isBatterySaverOn = true, isLowEndDevice = false)
        )
        assertEquals(
            CompanionFrameOptimizer.FRAME_INTERVAL_30_FPS_NANOS,
            CompanionFrameOptimizer.targetFrameIntervalNanos(isBatterySaverOn = false, isLowEndDevice = true)
        )
    }
}

package co.znxdnd.echotalk.companion.controller

import kotlin.math.abs

/**
 * Pure frame-budget helpers used by LivingCompanionController and LivingCharacterCanvas
 * to eliminate unnecessary per-frame allocations, recompositions, and preference reads.
 */
object CompanionFrameOptimizer {
    const val ANCHOR_CHANGE_THRESHOLD = 0.005f // 0.5% of screen size (~5px)
    const val QUIET_HOURS_REFRESH_INTERVAL_MS = 1_000L
    const val FRAME_INTERVAL_60_FPS_NANOS = 16_666_667L
    const val FRAME_INTERVAL_30_FPS_NANOS = 33_333_333L

    fun isMeaningfulAnchorChange(
        oldNormX: Float,
        oldNormY: Float,
        newNormX: Float,
        newNormY: Float,
        threshold: Float = ANCHOR_CHANGE_THRESHOLD
    ): Boolean {
        return abs(newNormX - oldNormX) > threshold || abs(newNormY - oldNormY) > threshold
    }

    fun shouldRefreshQuietHours(
        nowMs: Long,
        lastCheckMs: Long,
        intervalMs: Long = QUIET_HOURS_REFRESH_INTERVAL_MS
    ): Boolean {
        return lastCheckMs <= 0L || (nowMs - lastCheckMs) >= intervalMs
    }

    fun shouldRebuildVirtualFloor(
        cachedW: Float,
        cachedH: Float,
        cachedFloorY: Float,
        activeW: Float,
        activeH: Float,
        activeFloorY: Float
    ): Boolean {
        if (cachedW <= 0f || cachedH <= 0f) return true
        return abs(cachedW - activeW) > 0.5f ||
            abs(cachedH - activeH) > 0.5f ||
            abs(cachedFloorY - activeFloorY) > 0.5f
    }

    fun shouldThrottleTo30Fps(isBatterySaverOn: Boolean, isLowEndDevice: Boolean): Boolean {
        return isBatterySaverOn || isLowEndDevice
    }

    fun targetFrameIntervalNanos(isBatterySaverOn: Boolean, isLowEndDevice: Boolean): Long {
        return if (shouldThrottleTo30Fps(isBatterySaverOn, isLowEndDevice)) {
            FRAME_INTERVAL_30_FPS_NANOS
        } else {
            FRAME_INTERVAL_60_FPS_NANOS
        }
    }
}

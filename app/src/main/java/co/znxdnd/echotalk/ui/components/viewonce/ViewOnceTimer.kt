package co.znxdnd.echotalk.ui.components.viewonce

import android.os.Bundle
import androidx.compose.runtime.saveable.Saver
import kotlin.math.ceil

/**
 * Pure countdown and single-burn state controller for View-Once media.
 * Uses wall-clock epoch deadlines so recompositions or configuration changes
 * never reset the countdown or permit a second burn.
 */
class ViewOnceTimer(
    val messageKey: String,
    durationMs: Long = DEFAULT_DURATION_MS,
    deadlineEpochMs: Long = 0L,
    hasStarted: Boolean = false,
    hasBurned: Boolean = false
) {
    val durationMs: Long = durationMs.coerceAtLeast(1_000L)

    var deadlineEpochMs: Long = deadlineEpochMs
        private set

    var hasStarted: Boolean = hasStarted
        private set

    var hasBurned: Boolean = hasBurned
        private set

    fun startIfNeeded(nowMs: Long = System.currentTimeMillis()): Long {
        if (!hasStarted) {
            deadlineEpochMs = nowMs + durationMs
            hasStarted = true
        }
        return deadlineEpochMs
    }

    fun remainingMs(nowMs: Long = System.currentTimeMillis()): Long {
        if (!hasStarted) return durationMs
        return (deadlineEpochMs - nowMs).coerceIn(0L, durationMs)
    }

    fun secondsLeft(nowMs: Long = System.currentTimeMillis()): Int {
        val rem = remainingMs(nowMs)
        val maxSeconds = ceil(durationMs / 1000.0).toInt().coerceAtLeast(1)
        return ceil(rem / 1000.0).toInt().coerceIn(0, maxSeconds)
    }

    fun fractionRemaining(nowMs: Long = System.currentTimeMillis()): Float {
        return (remainingMs(nowMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        return hasStarted && remainingMs(nowMs) <= 0L
    }

    /**
     * Marks this timer's media as burned at most once.
     * Returns true only on the first burn transition.
     */
    fun consumeBurn(): Boolean {
        if (hasBurned) return false
        hasBurned = true
        return true
    }

    data class SavedState(
        val messageKey: String,
        val durationMs: Long,
        val deadlineEpochMs: Long,
        val hasStarted: Boolean,
        val hasBurned: Boolean
    )

    fun saveState(): SavedState = SavedState(
        messageKey = messageKey,
        durationMs = durationMs,
        deadlineEpochMs = deadlineEpochMs,
        hasStarted = hasStarted,
        hasBurned = hasBurned
    )

    companion object {
        const val DEFAULT_DURATION_MS = 10_000L

        fun restore(saved: SavedState): ViewOnceTimer = ViewOnceTimer(
            messageKey = saved.messageKey,
            durationMs = saved.durationMs,
            deadlineEpochMs = saved.deadlineEpochMs,
            hasStarted = saved.hasStarted,
            hasBurned = saved.hasBurned
        )
    }
}

val ViewOnceTimerSaver: Saver<ViewOnceTimer, Bundle> = Saver(
    save = { timer ->
        val s = timer.saveState()
        Bundle().apply {
            putString("key", s.messageKey)
            putLong("dur", s.durationMs)
            putLong("dl", s.deadlineEpochMs)
            putBoolean("st", s.hasStarted)
            putBoolean("bn", s.hasBurned)
        }
    },
    restore = { bundle ->
        ViewOnceTimer.restore(
            ViewOnceTimer.SavedState(
                messageKey = bundle.getString("key") ?: "",
                durationMs = bundle.getLong("dur", ViewOnceTimer.DEFAULT_DURATION_MS),
                deadlineEpochMs = bundle.getLong("dl", 0L),
                hasStarted = bundle.getBoolean("st", false),
                hasBurned = bundle.getBoolean("bn", false)
            )
        )
    }
)

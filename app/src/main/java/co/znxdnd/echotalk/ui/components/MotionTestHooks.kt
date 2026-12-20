package co.znxdnd.echotalk.ui.components

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Test hook to pause infinite animations and frame loops deterministically during UI tests.
 */
object MotionTestHooks {
    var isMotionPaused: Boolean by mutableStateOf(false)
        private set

    @VisibleForTesting
    fun pause() {
        isMotionPaused = true
    }

    @VisibleForTesting
    fun reset() {
        isMotionPaused = false
    }
}

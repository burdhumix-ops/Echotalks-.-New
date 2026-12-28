package co.znxdnd.echotalk

import androidx.compose.runtime.snapshots.Snapshot
import co.znxdnd.echotalk.ui.components.EchoAnimations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReduceMotionSettingTest {

    @After
    fun tearDown() {
        EchoAnimations.testHookSetReduceMotion(false)
        Snapshot.sendApplyNotifications()
    }

    @Test
    fun reduceMotionZeroesTransitionDurations() {
        EchoAnimations.testHookSetReduceMotion(true)
        assertTrue(EchoAnimations.isMotionReduced())
        assertEquals(0f, EchoAnimations.durationScale(), 0.0f)
        assertEquals(0, EchoAnimations.scaledDuration(260))
        assertEquals(0, EchoAnimations.scaledDuration(200))
    }
}

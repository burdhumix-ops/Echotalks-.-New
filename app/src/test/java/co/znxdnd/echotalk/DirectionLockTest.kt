package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.dms.SwipeRevealPhysics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectionLockTest {

    @Test
    fun belowTouchSlopRemainsUndecided() {
        assertNull(SwipeRevealPhysics.classifyHorizontalLock(totalX = 6f, totalY = 2f, touchSlop = 16f))
    }

    @Test
    fun strictlyHorizontalPastTwiceVerticalLocksHorizontal() {
        assertEquals(
            true,
            SwipeRevealPhysics.classifyHorizontalLock(totalX = -48f, totalY = 12f, touchSlop = 16f)
        )
    }

    @Test
    fun verticalOrDiagonalMotionDefersToVerticalListScrolling() {
        assertEquals(
            false,
            SwipeRevealPhysics.classifyHorizontalLock(totalX = -20f, totalY = 40f, touchSlop = 16f)
        )
        assertEquals(
            false,
            SwipeRevealPhysics.classifyHorizontalLock(totalX = -30f, totalY = 20f, touchSlop = 16f)
        )
    }

    @Test
    fun settleOpenThresholdRequiresHalfRevealOrFastLeftFlick() {
        val maxReveal = 216f
        assertFalse(SwipeRevealPhysics.shouldSettleOpen(offsetPx = -60f, maxRevealPx = maxReveal, lastDeltaX = -2f))
        assertTrue(SwipeRevealPhysics.shouldSettleOpen(offsetPx = -120f, maxRevealPx = maxReveal, lastDeltaX = 0f))
        assertTrue(SwipeRevealPhysics.shouldSettleOpen(offsetPx = -30f, maxRevealPx = maxReveal, lastDeltaX = -35f))
    }
}

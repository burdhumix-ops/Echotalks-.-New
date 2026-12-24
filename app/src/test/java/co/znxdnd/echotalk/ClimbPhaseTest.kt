package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part2.ClimbPhase
import co.znxdnd.echotalk.ui.components.part2.nextClimbPhase
import org.junit.Assert.assertEquals
import org.junit.Test

class ClimbPhaseTest {
    @Test
    fun climbPhasesCycleInFixedOrderReachPullStepRest() {
        assertEquals(ClimbPhase.PULL, nextClimbPhase(ClimbPhase.REACH))
        assertEquals(ClimbPhase.STEP, nextClimbPhase(ClimbPhase.PULL))
        assertEquals(ClimbPhase.REST, nextClimbPhase(ClimbPhase.STEP))
        assertEquals(ClimbPhase.REACH, nextClimbPhase(ClimbPhase.REST))
    }
}

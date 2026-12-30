package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarStateSpecs
import org.junit.Assert.assertEquals
import org.junit.Test

class BarSpringOpenCloseTest {
    @Test
    fun openAndCloseSpringsUseExactDampingAndStiffness() {
        val openSpring = BottomBarStateSpecs.openWidthSpring()
        val closeSpring = BottomBarStateSpecs.closeWidthSpring()
        assertEquals(0.78f, openSpring.dampingRatio, 0.001f)
        assertEquals(380f, openSpring.stiffness, 0.001f)
        assertEquals(0.85f, closeSpring.dampingRatio, 0.001f)
        assertEquals(420f, closeSpring.stiffness, 0.001f)
    }
}

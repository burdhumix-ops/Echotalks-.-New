package co.znxdnd.echotalk

import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.design.Radius
import co.znxdnd.echotalk.ui.design.Spacing
import co.znxdnd.echotalk.ui.design.TouchTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignTokenTest {
    @Test
    fun spacingTokensFollowFourDpScale() {
        assertEquals(4.dp, Spacing.xs)
        assertEquals(8.dp, Spacing.s)
        assertEquals(12.dp, Spacing.m)
        assertEquals(16.dp, Spacing.l)
        assertEquals(24.dp, Spacing.xl)
        assertEquals(32.dp, Spacing.xxl)
        assertTrue(Spacing.xs < Spacing.s && Spacing.s < Spacing.m && Spacing.m < Spacing.l)
    }

    @Test
    fun radiusAndTouchTargetTokensMatchSpec() {
        assertEquals(8.dp, Radius.s)
        assertEquals(12.dp, Radius.m)
        assertEquals(16.dp, Radius.l)
        assertEquals(20.dp, Radius.xl)
        assertEquals(28.dp, Radius.xxl)
        assertEquals(48.dp, TouchTarget.min)
    }
}

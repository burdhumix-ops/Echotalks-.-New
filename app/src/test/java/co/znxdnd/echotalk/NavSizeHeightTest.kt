package co.znxdnd.echotalk

import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavSizeHeightTest {
    @Test
    fun navSizesDefineExactHeightsIconsAndLabelRules() {
        assertEquals(56.dp, NavSize.SMALL.barHeight)
        assertEquals(20.dp, NavSize.SMALL.iconSize)
        assertFalse(NavSize.SMALL.showLabel)

        assertEquals(64.dp, NavSize.MEDIUM.barHeight)
        assertEquals(24.dp, NavSize.MEDIUM.iconSize)
        assertTrue(NavSize.MEDIUM.showLabel)

        assertEquals(80.dp, NavSize.LARGE.barHeight)
        assertEquals(28.dp, NavSize.LARGE.iconSize)
        assertTrue(NavSize.LARGE.showLabel)
    }

    @Test
    fun invalidSavedSizeFallsBackToMedium() {
        assertEquals(NavSize.MEDIUM, NavLayoutPref(size = "UNKNOWN").navSize())
    }
}

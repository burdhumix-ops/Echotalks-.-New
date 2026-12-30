package co.znxdnd.echotalk

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.BottomBarStateSpecs
import co.znxdnd.echotalk.ui.components.NavBarVisibilitySpecs
import co.znxdnd.echotalk.ui.components.animatedNavBarBottomPadding
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BarNeverCoversLastItemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun clearanceEqualsBarHeightPlusInsetPlus12dp() {
        var visiblePad: Dp = 0.dp
        var hiddenPad: Dp = 0.dp
        composeRule.setContent {
            visiblePad = animatedNavBarBottomPadding(
                isBarVisible = true,
                barHeight = BottomBarStateSpecs.FIXED_HEIGHT_DP.dp,
                navBarInset = 24.dp
            )
            hiddenPad = animatedNavBarBottomPadding(
                isBarVisible = false,
                barHeight = BottomBarStateSpecs.FIXED_HEIGHT_DP.dp,
                navBarInset = 24.dp
            )
        }
        composeRule.waitForIdle()

        assertEquals(12.dp, NavBarVisibilitySpecs.BOTTOM_EXTRA_GAP)
        assertEquals(56.dp + 24.dp + 12.dp, visiblePad)
        assertEquals(24.dp + 12.dp, hiddenPad)
    }
}

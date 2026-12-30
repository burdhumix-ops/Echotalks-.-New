package co.znxdnd.echotalk

import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.NavBarVisibility
import co.znxdnd.echotalk.ui.components.NavBarVisibilitySpecs
import co.znxdnd.echotalk.ui.components.animatedNavBarBottomPadding
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LastItemReachableTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun lastItemGetsFullBarHeightInsetPlus16dpWhenVisible() {
        var measured: Dp = 0.dp
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            measured = animatedNavBarBottomPadding(
                isBarVisible = true,
                barHeight = 84.dp,
                navBarInset = 24.dp
            )
        }
        composeTestRule.mainClock.advanceTimeBy(500L)
        assertEquals(84.dp + 24.dp + NavBarVisibilitySpecs.BOTTOM_EXTRA_GAP, measured)
    }

    @Test
    fun reachingEndOfListRevealsBarSoLastItemIsReachable() {
        val visibility = NavBarVisibility(initialVisible = false)
        visibility.onScrollBounds(atTop = false, atEnd = true)
        assertEquals(true, visibility.isVisible)
    }
}

package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.companion.interaction.ElasticInteractionController
import co.znxdnd.echotalk.companion.interaction.InteractionForce
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.SwipeTabBar
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp")
class BarNoAutoScrollTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun companionPullProgressNeverScrollsBottomTabBar() {
        val elastic = ElasticInteractionController.instance
        elastic.clear()
        lateinit var listState: LazyListState

        composeRule.setContent {
            EchoTalkTheme {
                listState = rememberLazyListState()
                Box(modifier = Modifier.width(360.dp)) {
                    SwipeTabBar(
                        tabs = NavTab.allTabs,
                        selected = NavTab.PROFILE,
                        listState = listState,
                        onSelect = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0, listState.firstVisibleItemScrollOffset)

        // Simulate companion pulling on the bottom bar surface via real force API
        repeat(5) {
            elastic.applyForce(
                elementId = ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID,
                force = InteractionForce(forceX = 9600f, forceY = 0f),
                dtSec = 0.016f
            )
        }
        composeRule.waitForIdle()
        elastic.release(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
        elastic.clear()
        composeRule.waitForIdle()

        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0, listState.firstVisibleItemScrollOffset)
    }
}

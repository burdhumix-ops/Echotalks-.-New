package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.companion.interaction.ElasticInteractionController
import co.znxdnd.echotalk.companion.interaction.InteractionForce
import co.znxdnd.echotalk.ui.components.NavSlot
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.SwipeTabBar
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp")
class BarRecompositionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun companionPullMotionDoesNotRecomposeTabSlotsOrChangeSelection() {
        val elastic = ElasticInteractionController.instance
        elastic.clear()
        var slotRecompositions = 0
        var selected = NavTab.PROFILE

        composeRule.setContent {
            EchoTalkTheme {
                val barPullState = elastic.barPullProgress.collectAsState()
                val barDisplacementState = elastic.barDisplacementPx.collectAsState()
                val listState = rememberLazyListState()

                Box(
                    modifier = Modifier
                        .width(360.dp)
                        .graphicsLayer {
                            val pull = barPullState.value.coerceIn(0f, 1f)
                            val disp = barDisplacementState.value
                            scaleX = 1f + (pull * 0.03f)
                            translationX = (disp * 0.14f).coerceIn(-16f, 16f)
                        }
                ) {
                    SwipeTabBar(
                        tabs = NavTab.allTabs,
                        selected = selected,
                        listState = listState,
                        onSelect = { selected = it },
                        slotContent = { tab, width, isSelected, onClick ->
                            SideEffect {
                                slotRecompositions += 1
                            }
                            NavSlot(
                                tab = tab,
                                width = width,
                                selected = isSelected,
                                onClick = onClick
                            )
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val baselineRecompositions = slotRecompositions

        repeat(6) {
            elastic.applyForce(
                elementId = ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID,
                force = InteractionForce(forceX = 9600f, forceY = 0f),
                dtSec = 0.016f
            )
            composeRule.waitForIdle()
        }
        elastic.release(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
        elastic.clear()
        composeRule.waitForIdle()

        assertEquals(baselineRecompositions, slotRecompositions)
        assertEquals(NavTab.PROFILE, selected)
    }

    @Test
    fun bottomNavBarReadsCompanionMotionStrictlyInsideGraphicsLayer() {
        val file = locateBottomNavBarSource()
        val source = file.readText()

        assertTrue(source.contains("val barPullState = elasticController.barPullProgress.collectAsState()"))
        assertTrue(source.contains("val barDisplacementState = elasticController.barDisplacementPx.collectAsState()"))
        assertFalse(source.contains("by elasticController.barPullProgress.collectAsState"))
        assertFalse(source.contains("by elasticController.barDisplacementPx.collectAsState"))

        val bottomNavBarIdx = source.indexOf("fun BottomNavBar(")
        assertTrue("Expected fun BottomNavBar( in BottomNavBar.kt", bottomNavBarIdx >= 0)
        val graphicsLayerIdx = source.indexOf(".graphicsLayer {", startIndex = bottomNavBarIdx)
        assertTrue("Expected graphicsLayer block in BottomNavBar", graphicsLayerIdx >= 0)
        val graphicsLayerWindow = source.substring(graphicsLayerIdx, minOf(source.length, graphicsLayerIdx + 320))
        assertTrue(graphicsLayerWindow.contains("barPullState.value"))
        assertTrue(graphicsLayerWindow.contains("barDisplacementState.value"))
    }

    private fun locateBottomNavBarSource(): File {
        val candidates = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt"),
            File("../app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("BottomNavBar.kt not found from cwd=${File(".").absolutePath}")
    }
}

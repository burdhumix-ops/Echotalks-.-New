package co.znxdnd.echotalk

import co.znxdnd.echotalk.navigation.custom.NavRules
import co.znxdnd.echotalk.ui.components.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DestinationReachabilityTest {
    @Test
    fun everyDestinationRemainsReachableInBarOrMoreAfterAnyHideSequence() {
        val available = NavTab.allTabs.map { it.id }
        val hiddenDefaults = NavTab.scrollableTabs.map { it.id }.toSet()
        var layout = NavRules.restoreDefault(
            availableIds = available,
            defaults = available,
            hiddenByDefault = hiddenDefaults
        )

        // Try hiding every tab sequentially.
        available.forEach { id ->
            layout = NavRules.setVisible(layout, id, false)
            val visible = layout.items.filter { it.visible }.map { it.id }
            val inMore = layout.items.filter { !it.visible }.map { it.id }

            assertTrue("Expected Settings always visible", NavRules.SETTINGS_ID in visible)
            assertTrue("Expected >= 3 visible items", visible.size >= NavRules.MIN_VISIBLE)
            assertTrue("Bar and More must not overlap", visible.intersect(inMore.toSet()).isEmpty())
            assertEquals(
                "Every NavTab must remain reachable",
                available.toSet(),
                (visible + inMore).toSet()
            )
        }
    }
}

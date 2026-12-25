package co.znxdnd.echotalk

import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavRulesTest {
    private val available = listOf("profile", "dms", "discover", "settings", "rooms", "arcade", "ai")
    private val defaults = listOf("profile", "dms", "discover", "settings")

    @Test
    fun normalizeKeepsKnownDropsRemovedAppendsNewAndForcesSettingsVisible() {
        val saved = NavLayoutPref(
            size = "LARGE",
            items = listOf(
                NavItemPref("removed_tab", visible = true),
                NavItemPref("dms", visible = true, iconKey = "chat"),
                NavItemPref("settings", visible = false)
            )
        )
        val normalized = NavRules.normalize(saved, available, defaults)
        val ids = normalized.items.map { it.id }

        assertEquals("LARGE", normalized.size)
        assertTrue("removed_tab" !in ids)
        assertEquals(available.toSet(), ids.toSet())
        assertEquals("chat", normalized.items.first { it.id == "dms" }.iconKey)
        assertTrue(normalized.items.first { it.id == NavRules.SETTINGS_ID }.visible)
        assertTrue(normalized.items.count { it.visible } >= NavRules.MIN_VISIBLE)
    }

    @Test
    fun enforcesMinimumThreeVisibleAndMovesWithinBounds() {
        val initial = NavLayoutPref(
            items = listOf(
                NavItemPref("profile", visible = true),
                NavItemPref("dms", visible = true),
                NavItemPref("settings", visible = true),
                NavItemPref("discover", visible = false)
            )
        )
        // Cannot hide below MIN_VISIBLE.
        val blocked = NavRules.setVisible(initial, "profile", false)
        assertEquals(3, blocked.items.count { it.visible })
        assertTrue(blocked.items.first { it.id == "profile" }.visible)

        // Settings cannot be hidden even with four visible items.
        val withFour = NavRules.setVisible(initial, "discover", true)
        val settingsAttempt = NavRules.setVisible(withFour, NavRules.SETTINGS_ID, false)
        assertTrue(settingsAttempt.items.first { it.id == NavRules.SETTINGS_ID }.visible)

        // Move handles valid and out-of-bounds indices safely.
        val moved = NavRules.move(initial, 0, 2)
        assertEquals(listOf("dms", "settings", "profile", "discover"), moved.items.map { it.id })
        assertEquals(moved, NavRules.move(moved, -1, 1))
        assertEquals(moved, NavRules.move(moved, 1, 99))
    }

    @Test
    fun restoreDefaultProducesMediumLayoutWithHiddenDefaults() {
        val restored = NavRules.restoreDefault(
            availableIds = available,
            defaults = available,
            hiddenByDefault = setOf("rooms", "arcade", "ai", NavRules.SETTINGS_ID)
        )
        assertEquals("MEDIUM", restored.size)
        assertTrue(restored.items.first { it.id == NavRules.SETTINGS_ID }.visible)
        assertTrue(!restored.items.first { it.id == "rooms" }.visible)
        assertTrue(!restored.items.first { it.id == "arcade" }.visible)
        assertTrue(!restored.items.first { it.id == "ai" }.visible)
    }
}

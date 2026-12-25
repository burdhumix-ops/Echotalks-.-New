package co.znxdnd.echotalk

import co.znxdnd.echotalk.navigation.custom.NavIconCatalog
import co.znxdnd.echotalk.ui.components.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavIconCatalogTest {
    @Test
    fun everyRealNavTabHasAtLeastThreeVariantsAndChatsAliasMatchesDms() {
        val specs = NavIconCatalog.specs(NavTab.allTabs)
        assertEquals(NavTab.allTabs.map { it.id }.toSet(), specs.keys)
        NavTab.allTabs.forEach { tab ->
            val variants = NavIconCatalog.variantsFor(tab.id)
            assertTrue("Expected >= 3 variants for ${tab.id}", variants.size >= 3)
            assertEquals(variants.size, variants.map { it.key }.toSet().size)
        }
        assertEquals(
            NavIconCatalog.variantsFor("dms").map { it.key },
            NavIconCatalog.variantsFor("chats").map { it.key }
        )
    }

    @Test
    fun unknownIconKeyFallsBackToFirstVariant() {
        val spec = NavIconCatalog.specs(NavTab.allTabs).getValue("settings")
        assertEquals(spec.variants.first().selected, spec.iconFor("nonexistent_key", selected = true))
        assertEquals(spec.variants.first().unselected, spec.iconFor("nonexistent_key", selected = false))
    }
}

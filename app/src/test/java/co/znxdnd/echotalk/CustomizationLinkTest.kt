package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part6.AppFeatures
import co.znxdnd.echotalk.ui.components.part6.CustomizationDestination
import co.znxdnd.echotalk.ui.components.part6.availableCategories
import org.junit.Assert.assertEquals
import org.junit.Test

class CustomizationLinkTest {
    @Test
    fun linksExistingSettingsCategoriesToExactAnchors() {
        val categories = availableCategories(
            AppFeatures(
                character = true,
                notifications = true,
                themes = true,
                animations = true
            )
        ).associateBy { it.id }

        assertEquals(CustomizationDestination.NavigationBar, categories.getValue("nav").destination)
        assertEquals(CustomizationDestination.WeatherEffects, categories.getValue("weather").destination)
        assertEquals(
            CustomizationDestination.ExistingSettings("character"),
            categories.getValue("aiden").destination
        )
        assertEquals(
            CustomizationDestination.ExistingSettings("notifications"),
            categories.getValue("notifications").destination
        )
        assertEquals(
            CustomizationDestination.ExistingSettings("themes"),
            categories.getValue("themes").destination
        )
        assertEquals(
            CustomizationDestination.ExistingSettings("animations"),
            categories.getValue("animations").destination
        )
    }
}

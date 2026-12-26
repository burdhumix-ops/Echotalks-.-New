package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part6.AppFeatures
import co.znxdnd.echotalk.ui.components.part6.availableCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomizationCategoriesTest {
    @Test
    fun alwaysIncludesNavAndWeatherAndFiltersOptionalExistingCategories() {
        val none = availableCategories(
            AppFeatures(
                character = false,
                notifications = false,
                themes = false,
                animations = false
            )
        )
        assertEquals(listOf("nav", "weather"), none.map { it.id })

        val partial = availableCategories(
            AppFeatures(
                character = true,
                notifications = false,
                themes = true,
                animations = false
            )
        )
        assertEquals(listOf("nav", "weather", "aiden", "themes"), partial.map { it.id })

        val all = availableCategories(
            AppFeatures(
                character = true,
                notifications = true,
                themes = true,
                animations = true
            )
        )
        assertEquals(6, all.size)
        assertTrue(all.first { it.id == "aiden" }.title == "Aiden")

        val withAppIconAndPersonalization = availableCategories(
            AppFeatures(
                character = true,
                notifications = true,
                themes = true,
                animations = true,
                appIcon = true,
                personalization = true
            )
        )
        assertTrue(withAppIconAndPersonalization.any { it.id == "app_icon" })
        assertTrue(withAppIconAndPersonalization.any { it.id == "personalization" })
    }
}

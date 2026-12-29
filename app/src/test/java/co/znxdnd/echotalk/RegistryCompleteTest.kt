package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.settings.RegistryVisibility
import co.znxdnd.echotalk.ui.screens.settings.SettingsRegistry
import co.znxdnd.echotalk.ui.screens.settings.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegistryCompleteTest {

    @Test
    fun sectionsFollowExactRequiredOrder() {
        val expected = listOf(
            "Account and profile",
            "Privacy and safety",
            "Notifications",
            "Chats",
            "Music and audio",
            "Discover",
            "Aiden",
            "Rooms and calls",
            "Customization",
            "Appearance and themes",
            "Languages and translation",
            "Premium",
            "Storage and data",
            "Help and about",
            "Administration"
        )
        assertEquals(expected, SettingsSection.entries.map { it.title })
    }

    @Test
    fun adminEntriesAreHiddenFromRegularUsersAndShownToAdmins() {
        val userEntries = SettingsRegistry.visibleEntries(isAdmin = false)
        assertTrue(userEntries.none { it.visibility == RegistryVisibility.ADMIN })
        assertFalse(SettingsRegistry.entriesBySection(isAdmin = false).any { it.first == SettingsSection.ADMINISTRATION })

        val adminEntries = SettingsRegistry.visibleEntries(isAdmin = true)
        assertTrue(adminEntries.any { it.visibility == RegistryVisibility.ADMIN })
        assertTrue(SettingsRegistry.entriesBySection(isAdmin = true).any { it.first == SettingsSection.ADMINISTRATION })
    }

    @Test
    fun everyEntryHasUniqueIdTitleDescriptionAndRoute() {
        val ids = SettingsRegistry.entries.map { it.id }
        assertEquals("Entry ids must be unique", ids.size, ids.toSet().size)
        SettingsRegistry.entries.forEach { entry ->
            assertTrue("Title required for ${entry.id}", entry.title.isNotBlank())
            assertTrue("Description required for ${entry.id}", entry.description.isNotBlank())
            assertTrue("Route required for ${entry.id}", entry.route.isNotBlank())
        }
    }

    @Test
    fun customizationAndBottomDestinationsStayReachable() {
        val ids = SettingsRegistry.entries.map { it.id }.toSet()
        listOf(
            "account_access",
            "privacy",
            "notifications",
            "chats",
            "music_background",
            "discover_prefs",
            "aiden_character",
            "rooms",
            "customization",
            "nav_editor",
            "weather_effects",
            "app_icon",
            "appearance",
            "languages",
            "premium",
            "storage",
            "help"
        ).forEach { required ->
            assertTrue("Registry must contain $required", required in ids)
        }
    }
}

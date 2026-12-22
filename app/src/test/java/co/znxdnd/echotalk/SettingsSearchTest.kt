package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.settings.SettingsSearchIndex
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {

    @Test
    fun everySearchIndexEntryHasARealRouteInSettingsScreen() {
        val screenSource = File("src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt").readText()
        SettingsSearchIndex.entries.forEach { entry ->
            assertTrue(
                "SettingsSearchIndex entry '${entry.id}' must be handled in SettingsScreen",
                screenSource.contains("\"${entry.id}\"")
            )
        }
    }

    @Test
    fun searchMatchesMusicBackgroundOfflineTranslationAndLaunchSetting() {
        assertTrue(SettingsSearchIndex.search("music").any { it.id == "music_background" })
        assertTrue(SettingsSearchIndex.search("offline translation").any { it.id == "languages" })
        assertTrue(SettingsSearchIndex.search("launch").any { it.id == "open_settings_on_launch" })
        assertTrue(SettingsSearchIndex.search("storage").any { it.id == "storage_local" })
    }
}

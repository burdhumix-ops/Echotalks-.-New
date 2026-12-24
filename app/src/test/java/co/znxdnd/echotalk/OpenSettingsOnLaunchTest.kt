package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.local.EchoSettings
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenSettingsOnLaunchTest {

    @Test
    fun openSettingsOnLaunchDefaultsToFalseAndIsWired() {
        val defaults = EchoSettings()
        assertFalse(defaults.openSettingsOnLaunch)

        val settingsFile = File("src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt")
        val settingsDir = File(settingsFile.parentFile, "settings")
        val settingsScreen = buildString {
            append(settingsFile.readText())
            settingsDir.listFiles { f -> f.extension == "kt" }?.sortedBy { it.name }?.forEach {
                append('\n').append(it.readText())
            }
        }
        val mainActivity = File("src/main/java/co/znxdnd/echotalk/MainActivity.kt").readText()

        assertTrue(settingsScreen.contains("Open Settings when I open the app"))
        assertTrue(settingsScreen.contains("settings_open_on_launch_switch"))
        assertTrue(mainActivity.contains("openSettingsOnLaunch"))
        assertTrue(mainActivity.contains("NavTab.SETTINGS"))
    }
}

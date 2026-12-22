package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.translation.OfflineTranslationManager
import co.znxdnd.echotalk.translation.TranslationPackStatus
import co.znxdnd.echotalk.ui.screens.settings.SettingsSearchIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationPackSettingsTest {

    @Test
    fun mobileDataTranslationPackDownloadDefaultsOffAndQueuesCommonPacksOnWifi() {
        val defaults = EchoSettings()
        assertFalse(defaults.allowMobileDataTranslationPacks)

        val manager = OfflineTranslationManager(
            offlineTranslator = { _, _, _ -> null },
            isOnlineProvider = { true }
        )

        manager.queueDefaultPacksOnSignIn(allowMobileData = defaults.allowMobileDataTranslationPacks)

        assertTrue(manager.lastQueuedRequiresWifi())
        assertEquals(listOf("es", "fr", "de", "hi", "ja"), manager.queuedLanguages.value)
        assertTrue(manager.packs.value.all { it.status == TranslationPackStatus.QUEUED })
    }

    @Test
    fun settingsSearchFindsOfflineTranslationPacks() {
        val results = SettingsSearchIndex.search("offline translation")
        assertTrue(results.any { it.id == "languages" })
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileDetailRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslateBioTest {
    @Test
    fun translateButtonShowsOnlyWhenBioLanguageDiffersFromViewer() {
        assertTrue(ProfileDetailRules.shouldOfferBioTranslation("Hola amigos", "es", "en"))
        assertFalse(ProfileDetailRules.shouldOfferBioTranslation("Hello friends", "en-US", "en"))
        assertFalse(ProfileDetailRules.shouldOfferBioTranslation("", "es", "en"))
    }
}

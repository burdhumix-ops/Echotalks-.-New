package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.languages.LanguagePreference
import co.znxdnd.echotalk.data.languages.LanguageRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageRulesTest {

    @Test
    fun languageCodesValidateProperly() {
        assertTrue(LanguageRules.isValidCode("en"))
        assertTrue(LanguageRules.isValidCode("pt-br"))
        assertTrue(LanguageRules.isValidCode("zh"))

        assertFalse(LanguageRules.isValidCode("English"))
        assertFalse(LanguageRules.isValidCode("e"))
    }

    @Test
    fun nineSpeaksEntriesAreRefused() {
        val codes = listOf("en", "es", "fr", "de", "it", "pt", "ja", "ko", "zh")
        val eight = codes.take(8).map { LanguagePreference(code = it, role = "speaks", level = "native") }
        val nine = codes.map { LanguagePreference(code = it, role = "speaks", level = "native") }

        assertNull(LanguageRules.validateList(eight))
        assertNotNull(LanguageRules.validateList(nine))
    }
}

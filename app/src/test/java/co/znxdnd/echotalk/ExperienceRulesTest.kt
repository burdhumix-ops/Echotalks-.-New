package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.experience.ExperienceCatalog
import co.znxdnd.echotalk.data.experience.ExperienceRules
import co.znxdnd.echotalk.ui.screens.guide.HelpCatalog
import co.znxdnd.echotalk.ui.screens.guide.HelpCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExperienceRulesTest {

    @Test
    fun `selection stops at the limit`() {
        var selection = emptySet<String>()
        for (i in 1..10) selection = ExperienceRules.nextSelection(selection, "i$i", 10)!!
        assertNull(ExperienceRules.nextSelection(selection, "extra", 10))
    }

    @Test
    fun `tapping a selected item removes it`() {
        val selection = ExperienceRules.nextSelection(emptySet(), "music", 10)!!
        assertEquals(emptySet<String>(), ExperienceRules.nextSelection(selection, "music", 10))
    }

    @Test
    fun `quiet hours cross midnight`() {
        assertTrue(ExperienceRules.isWithinQuietHours(23 * 60, 22 * 60, 7 * 60))
        assertTrue(ExperienceRules.isWithinQuietHours(60, 22 * 60, 7 * 60))
        assertFalse(ExperienceRules.isWithinQuietHours(12 * 60, 22 * 60, 7 * 60))
    }

    @Test
    fun `equal start and end means quiet hours are off`() {
        assertFalse(ExperienceRules.isWithinQuietHours(600, 600, 600))
    }

    @Test
    fun `country list includes Pakistan and has unique codes`() {
        val countries = ExperienceCatalog.countries()
        assertTrue(countries.any { it.id == "PK" })
        assertEquals(countries.size, countries.map { it.id }.toSet().size)
    }

    @Test
    fun `interest ids are unique and there are eight profile questions`() {
        assertEquals(
            ExperienceCatalog.interests.size,
            ExperienceCatalog.interests.map { it.id }.toSet().size
        )
        assertEquals(8, ExperienceCatalog.profileQuestions.size)
    }

    @Test
    fun `help search matches text and respects the category`() {
        assertTrue(HelpCatalog.search("code", null).isNotEmpty())
        assertTrue(HelpCatalog.search("", HelpCategory.CALLS).all { it.category == HelpCategory.CALLS })
        assertTrue(HelpCatalog.search("zzzz-no-match", null).isEmpty())
    }
}

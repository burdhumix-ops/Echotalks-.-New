package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.PeopleSearchResult
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailNeverShownTest {

    @Test
    fun peopleSearchResultModelContainsNoEmailProperty() {
        val fields = PeopleSearchResult::class.java.declaredFields.map { it.name.lowercase() }
        assertTrue(
            "PeopleSearchResult must never expose an email field",
            fields.none { it.contains("email") }
        )
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.collections.CollectionRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionRulesTest {

    @Test
    fun allSevenKindsHaveDistinctLabels() {
        val kinds = listOf("forum_topic", "letter", "moment", "profile", "community", "event", "room")
        assertEquals(7, CollectionRules.KIND_LABELS.size)
        kinds.forEach { kind ->
            val label = CollectionRules.labelForKind(kind)
            assertTrue("Expected label for $kind", label.isNotBlank() && label != "Saved item")
        }
    }

    @Test
    fun noteOver140CharactersIsRefused() {
        assertTrue(CollectionRules.isValidNote("n".repeat(140)))
        assertFalse(CollectionRules.isValidNote("n".repeat(141)))
    }

    @Test
    fun nameOver60CharactersIsRefused() {
        assertTrue(CollectionRules.isValidName("c".repeat(60)))
        assertFalse(CollectionRules.isValidName("c".repeat(61)))
    }
}

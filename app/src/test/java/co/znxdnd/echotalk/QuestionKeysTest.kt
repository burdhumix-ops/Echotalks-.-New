package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.answers.QuestionKeys
import co.znxdnd.echotalk.data.experience.ExperienceCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionKeysTest {

    @Test
    fun eightAnswerKeysMatchProfileQuestionsExactly() {
        val expected = ExperienceCatalog.profileQuestions.map { it.id }
        assertEquals(8, expected.size)
        assertEquals(expected, QuestionKeys.VALID_KEYS)
        expected.forEach { key ->
            assertTrue(QuestionKeys.isValidKey(key))
        }
    }
}

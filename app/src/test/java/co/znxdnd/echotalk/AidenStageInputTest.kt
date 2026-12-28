package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.story.AidenStage
import co.znxdnd.echotalk.companion.story.AidenStory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AidenStageInputTest {

    @Test
    fun stageForTakesOnlyClockAndPreferenceFlags() {
        val method = AidenStory::class.java.methods.firstOrNull { it.name == "stageFor" }
        assertEquals(4, method?.parameterTypes?.size)
        assertEquals(
            listOf(
                java.lang.Long.TYPE,
                java.lang.Long.TYPE,
                java.lang.Boolean.TYPE,
                java.lang.Boolean.TYPE
            ),
            method?.parameterTypes?.toList()
        )
        assertEquals(AidenStage::class.java, method?.returnType)
    }

    @Test
    fun storyObjectHasNoChatFriendGiftOrActionMethods() {
        val forbidden = listOf("chat", "message", "friend", "like", "gift", "romance", "bond", "xp")
        val methodNames = AidenStory::class.java.declaredMethods.map { it.name.lowercase() }
        forbidden.forEach { term ->
            assertFalse(
                "AidenStory must not expose '$term' trigger",
                methodNames.any { it.contains(term) }
            )
        }
    }
}

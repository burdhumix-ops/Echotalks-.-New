package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.identity.CompanionIdentity
import co.znxdnd.echotalk.companion.story.AidenStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AgeSafetyTest {

    private fun resolve(path: String): File? {
        val fromApp = File("../$path")
        return if (fromApp.exists()) fromApp else File(path).takeIf { it.exists() }
    }

    @Test
    fun onlyKidAndAdultStagesExist() {
        assertEquals(listOf(AidenStage.KID, AidenStage.ADULT), AidenStage.entries)
        assertEquals("Aiden", CompanionIdentity.DISPLAY_NAME)
        assertEquals("Nurmi Aiden", CompanionIdentity.FULL_NAME)
    }

    @Test
    fun aiden3DFilesContainNoTeenageOrRomanticOrGenderTerms() {
        val paths = listOf(
            "build_aiden.py",
            "app/src/main/java/co/znxdnd/echotalk/companion/story/AidenStory.kt",
            "app/src/main/java/co/znxdnd/echotalk/companion/story/AidenStoryStore.kt",
            "app/src/main/java/co/znxdnd/echotalk/companion/ui/AidenFaceController.kt",
            "app/src/main/java/co/znxdnd/echotalk/companion/ui/Aiden3DView.kt",
            "app/src/main/java/co/znxdnd/echotalk/ui/components/part6/Aiden3DSettingsCard.kt"
        )
        val blockedStageWords = listOf(
            "teen", "teenager", "teenage", "puberty", "adolescent", "youth_mid",
            "romance", "romantic", "flirt", "flirtatious", "seductive", "crush", "sexy", "nsfw"
        )
        val genderWordRegex = Regex("\\b(he|him|his|boy|man|male|guy|girl|woman|female)\\b", RegexOption.IGNORE_CASE)

        val checked = paths.mapNotNull { resolve(it) }
        assertTrue("Expected Aiden 3D source files to be readable", checked.isNotEmpty())

        checked.forEach { file ->
            val nameLower = file.name.lowercase()
            val text = file.readText()
            val lower = text.lowercase()
            blockedStageWords.forEach { term ->
                assertFalse("Blocked term '$term' found in filename ${file.name}", nameLower.contains(term))
                val allowNegatedDoc = term == "teenage" && lower.contains("no teenage stage")
                if (!allowNegatedDoc) {
                    assertFalse("Blocked term '$term' found in ${file.name}", Regex("\\b$term\\b").containsMatchIn(lower))
                }
            }
            assertFalse(
                "Gender word found in ${file.name}",
                genderWordRegex.containsMatchIn(text)
            )
        }
    }
}

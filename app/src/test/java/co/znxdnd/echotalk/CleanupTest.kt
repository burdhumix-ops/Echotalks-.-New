package co.znxdnd.echotalk

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CleanupTest {

    @Test
    fun profileFilesKeepAllRealActionsWithoutVanityLikesOrSensitiveLogging() {
        val profileDir = File("src/main/java/co/znxdnd/echotalk/ui/screens/profile")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile")
        val files = profileDir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue(files.isNotEmpty())
        files.forEach { file ->
            val text = file.readText()
            assertFalse("Unexpected Log.* call in ${file.name}", Regex("""\bLog\.[dveiw]\(""").containsMatchIn(text))
            assertFalse("Unexpected println call in ${file.name}", text.contains("println("))
        }

        val dialogFile = File("src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
        val dialogSrc = dialogFile.readText()
        assertFalse(dialogSrc.contains("testTag(\"profile_like_button\")"))
        assertTrue(dialogSrc.contains("testTag(\"profile_gift_button\")"))
    }
}

package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProfileScrollTest {
    @Test
    fun profileEditorUsesScrollableColumnAndStickyImeAwareSaveBar() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ProfileComponents.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ProfileComponents.kt")
        val src = file.readText()
        assertTrue(src.contains("fun ProfileEditorScreen"))
        assertTrue(src.contains("verticalScroll(rememberScrollState())"))
        assertTrue(src.contains("imePadding()"))
        assertTrue(src.contains("navigationBarsPadding()"))
        assertTrue(src.contains("text = \"Save\""))
    }
}

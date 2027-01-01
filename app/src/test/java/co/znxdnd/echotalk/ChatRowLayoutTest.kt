package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChatRowLayoutTest {
    @Test
    fun chatRowUses48dpAvatar72dpHeightRequestLabelAndEllipsis() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt")
        val src = file.readText()
        assertTrue(src.contains("heightIn(min = 72.dp)"))
        assertTrue(src.contains(".size(48.dp)") || src.contains("size = 48.dp"))
        assertTrue(src.contains("if (isRequest) \"Request\" else preview"))
        assertTrue(src.contains("TextOverflow.Ellipsis"))
        assertTrue(src.contains("Badge"))
    }
}

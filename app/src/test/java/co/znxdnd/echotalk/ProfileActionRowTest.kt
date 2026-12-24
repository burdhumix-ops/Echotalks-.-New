package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProfileActionRowTest {
    @Test
    fun profileActionRowUsesFlowRowAndKeepsSecondaryActions() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
        val src = file.readText()
        assertTrue(src.contains("FlowRow("))
        assertTrue(src.contains("text = \"Message\""))
        assertTrue(src.contains("text = \"Gift\""))

        val part2 = File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ProfileComponents.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ProfileComponents.kt")
        val p2 = part2.readText()
        assertTrue(p2.contains("FlowRow("))
        listOf("Message", "Like", "Gift", "Request", "More").forEach { label ->
            assertTrue("Missing $label", p2.contains("\"$label\""))
        }
    }
}

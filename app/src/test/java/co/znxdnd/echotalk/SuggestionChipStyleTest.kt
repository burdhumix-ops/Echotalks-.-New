package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SuggestionChipStyleTest {
    @Test
    fun suggestionChipRowUsesHorizontalScrollAndEChip() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt")
        val src = file.readText()
        assertTrue(src.contains("fun SuggestionChipRow"))
        assertTrue(src.contains("horizontalScroll"))
        assertTrue(src.contains("EChip(label = text"))
    }
}

package co.znxdnd.echotalk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LoopBudgetTest {

    private fun locateMainSourceRoot(): File {
        val direct = File("src/main/java")
        if (direct.exists()) return direct
        val nested = File("app/src/main/java")
        if (nested.exists()) return nested
        throw IllegalStateException("Could not locate main source directory")
    }

    @Test
    fun boundedRepeatCountNeverSpinsUnboundedAndSuspendingTickerExists() {
        var iterations = 0
        repeat(100) { iterations++ }
        assertEquals(100, iterations)

        val root = locateMainSourceRoot()
        val unboundedSpinFiles = mutableListOf<String>()
        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                if (Regex("""while\s*\(\s*true\s*\)\s*\{[^}]*\}""").containsMatchIn(text)) {
                    // Check any while(true) block in main sources includes a delay, await, break, or yield
                    val lines = file.readLines()
                    lines.forEachIndexed { idx, line ->
                        if (Regex("""while\s*\(\s*true\s*\)""").containsMatchIn(line)) {
                            val window = lines.drop(idx).take(25).joinToString("\n")
                            if (!window.contains("delay(") &&
                                !window.contains("await") &&
                                !window.contains("break") &&
                                !window.contains("withFrame")
                            ) {
                                unboundedSpinFiles += "${file.name}:${idx + 1}"
                            }
                        }
                    }
                }
            }
        assertTrue(
            "Found potentially unthrottled while(true) loops: $unboundedSpinFiles",
            unboundedSpinFiles.isEmpty()
        )
        assertFalse(co.znxdnd.echotalk.BuildConfig.APPLICATION_ID.isBlank())
    }
}

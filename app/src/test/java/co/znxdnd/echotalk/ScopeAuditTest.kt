package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScopeAuditTest {

    private fun locateMainSourceRoot(): File {
        val direct = File("src/main/java")
        if (direct.exists()) return direct
        val nested = File("app/src/main/java")
        if (nested.exists()) return nested
        throw IllegalStateException("Could not locate main source directory from ${File(".").absolutePath}")
    }

    @Test
    fun zeroGlobalScopeOrUnscopedTimerRemainInMainSource() {
        val root = locateMainSourceRoot()
        val violations = mutableListOf<String>()
        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                file.readLines().forEachIndexed { idx, line ->
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("//") && !trimmed.startsWith("*")) {
                        if (Regex("""\bGlobalScope\b""").containsMatchIn(line)) {
                            violations += "${file.name}:${idx + 1}: GlobalScope"
                        }
                        if (Regex("""\bjava\.util\.Timer\s*\(""").containsMatchIn(line)) {
                            violations += "${file.name}:${idx + 1}: java.util.Timer"
                        }
                    }
                }
            }

        assertTrue(
            "Found prohibited unscoped GlobalScope or Timer usages: $violations",
            violations.isEmpty()
        )
    }
}

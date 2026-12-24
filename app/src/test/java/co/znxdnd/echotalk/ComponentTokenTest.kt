package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.design.TouchTarget
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ComponentTokenTest {
    private fun sourceFile(rel: String): File {
        val f = File(rel)
        return if (f.exists()) f else File("app/$rel")
    }

    @Test
    fun sharedDesignComponentsExistAndUseTokens() {
        val src = sourceFile("src/main/java/co/znxdnd/echotalk/ui/design/EchoComponents.kt").readText()
        listOf(
            "fun ECardSurface",
            "fun EPrimaryButton",
            "fun ESecondaryButton",
            "fun EDestructiveButton",
            "fun EChip",
            "fun ESectionHeader",
            "fun EEmptyState",
            "fun EErrorState",
            "fun EToggleRow"
        ).forEach { sig ->
            assertTrue("Missing $sig in EchoComponents.kt", src.contains(sig))
        }
        assertTrue(src.contains("specialCardTint()"))
        assertTrue(src.contains("TouchTarget.min"))
        assertTrue(TouchTarget.min.value >= 48f)
    }

    @Test
    fun loadingStateExistsInSharedDesignStateComponents() {
        val src = sourceFile("src/main/java/co/znxdnd/echotalk/ui/components/design/EchoStateComponents.kt").readText()
        assertTrue(src.contains("fun ELoadingState"))
    }
}

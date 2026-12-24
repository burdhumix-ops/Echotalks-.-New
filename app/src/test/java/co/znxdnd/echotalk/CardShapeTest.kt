package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.design.Radius
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CardShapeTest {
    @Test
    fun cardsUseRoundedCornerTokensAndWrapContent() {
        assertEquals(20f, Radius.xl.value, 0.01f)
        val components = (File("src/main/java/co/znxdnd/echotalk/ui/design/EchoComponents.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/design/EchoComponents.kt"))
            .readText()
        assertTrue(components.contains("RoundedCornerShape(Radius.xl)"))
        assertTrue(components.contains("fillMaxWidth()"))
        assertTrue(!components.contains(".height("))
    }
}

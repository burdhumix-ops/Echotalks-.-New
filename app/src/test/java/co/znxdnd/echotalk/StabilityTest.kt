package co.znxdnd.echotalk

import co.znxdnd.echotalk.startup.ChatMessageUi
import co.znxdnd.echotalk.startup.ChatUserUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

class StabilityTest {

    @Test
    fun startupUiModelsAreMarkedImmutableAndHoldOnlyFinalFields() {
        val sourceFile = listOf(
            File("src/main/java/co/znxdnd/echotalk/startup/Part3StartupAndCache.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/startup/Part3StartupAndCache.kt")
        ).first { it.exists() }.readText()

        assertTrue(sourceFile.contains("@Immutable\ndata class ChatMessageUi("))
        assertTrue(sourceFile.contains("@Immutable\ndata class ChatUserUi("))

        listOf(ChatMessageUi::class.java, ChatUserUi::class.java).forEach { clazz ->
            val instanceFields = clazz.declaredFields.filter { !Modifier.isStatic(it.modifiers) }
            assertTrue("${clazz.simpleName} must have fields", instanceFields.isNotEmpty())
            assertTrue(
                "${clazz.simpleName} must only contain final fields",
                instanceFields.all { Modifier.isFinal(it.modifiers) }
            )
        }

        val msg = ChatMessageUi(
            id = "m1",
            text = "Hello",
            timeLabel = "10:00",
            isMine = true,
            status = "sent",
            isEdited = false
        )
        val user = ChatUserUi(
            id = "u1",
            name = "Aiko",
            handle = "@aiko",
            avatarUrl = null,
            isOnline = true
        )

        assertEquals("m1", msg.id)
        assertEquals("u1", user.id)
        assertTrue(user.isOnline)
    }
}

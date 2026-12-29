package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PrivateGiftsTest {
    @Test
    fun privateGiftsCardIsStrictlyOwnerOnlyAndHidesWhenEmpty() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileOwnerExtras.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileOwnerExtras.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("if (!isOwner || giftMessages.isEmpty()) return"))
        assertTrue(src.contains("private_gifts_card"))
        assertTrue(src.contains("Gifts received (private)"))
    }
}

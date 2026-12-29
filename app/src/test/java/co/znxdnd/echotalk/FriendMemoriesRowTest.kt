package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FriendMemoriesRowTest {
    @Test
    fun friendMemoriesRowShowsMemoriesWithNameCopy() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendMomentsAndDetails.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendMomentsAndDetails.kt")
        ).first { it.exists() }.readText()
        assertTrue(src.contains("Memories with \$friendName"))
        assertTrue(src.contains("friend_memories_row"))
    }
}

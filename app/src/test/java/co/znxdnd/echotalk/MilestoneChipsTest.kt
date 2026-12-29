package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileDetailRules
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class MilestoneChipsTest {
    @Test
    fun milestoneChipsCapAtThreeAndGateOnFriendship() {
        val src = listOf(
            File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendMomentsAndDetails.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendMomentsAndDetails.kt")
        ).first { it.exists() }.readText()
        assertEquals(3, ProfileDetailRules.MAX_MILESTONES)
        assertEquals(true, src.contains("if (!isFriend || milestones.isEmpty()) return"))
    }
}

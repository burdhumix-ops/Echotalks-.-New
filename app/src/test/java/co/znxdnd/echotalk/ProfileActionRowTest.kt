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
        assertTrue(src.contains("\"Gift\""))

        val part2 = File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ProfileComponents.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ProfileComponents.kt")
        val p2 = part2.readText()
        assertTrue(p2.contains("FlowRow("))
        listOf("Message", "Like", "Gift", "Request", "More").forEach { label ->
            assertTrue("Missing $label", p2.contains("\"$label\""))
        }
    }

    @Test
    fun profileV2DialogRemovesVanityLikeAndKeepsExistingActionsInsideMore() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
        val src = file.readText()
        listOf(
            "\"Voice Call\"",
            "\"Video Call\"",
            "\"Gift\"",
            "\"Share\"",
            "\"Copy link\"",
            "\"Mute\"",
            "\"Report\"",
            "\"Block\""
        ).forEach { label ->
            assertTrue("Missing $label in More menu", src.contains(label))
        }
        assertTrue(!src.contains("testTag(\"profile_like_button\")"))
        val factsFile = File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendFacts.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileFriendFacts.kt")
        val factsSrc = factsFile.readText()
        assertTrue(factsSrc.contains("profile_v2_action_row"))
        assertTrue(factsSrc.contains("profile_v2_message_btn"))
        assertTrue(factsSrc.contains("profile_v2_friend_btn"))
        assertTrue(factsSrc.contains("profile_v2_more_btn"))
    }
}

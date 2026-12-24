package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.remote.RealtimeSubscriptionGuard
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test for G1:
 * Verifies list key uniqueness rules and confirms primary scrollable screens
 * (DMsScreen, RoomsScreen, DiscoverScreen) declare stable keys and contentTypes
 * on lazy list items to keep scrolling smooth and prevent recomposition jank.
 */
class ListStabilityTest {

    @Test
    fun uniqueKeyValidatorDetectsDuplicatesAndBlanks() {
        assertTrue(RealtimeSubscriptionGuard.hasUniqueKeys(listOf("a", "b", "c")) { it })
        assertFalse(RealtimeSubscriptionGuard.hasUniqueKeys(listOf("a", "b", "a")) { it })
        assertFalse(RealtimeSubscriptionGuard.hasUniqueKeys(listOf("a", "")) { it })
    }

    @Test
    fun dmsScreenMemoizesListsAndUsesStateSetsInRows() {
        val dmsFile = locateRepoFile("app/src/main/java/co/znxdnd/echotalk/ui/screens/DMsScreen.kt")
        val dmsDir = locateRepoFile("app/src/main/java/co/znxdnd/echotalk/ui/screens/dms")
        val content = buildString {
            append(dmsFile.readText())
            dmsDir.listFiles { f -> f.extension == "kt" }?.sortedBy { it.name }?.forEach {
                append('\n').append(it.readText())
            }
        }
        assertTrue(content.contains("val unreadPartners = remember("))
        assertTrue(content.contains("val archivedPartners = remember("))
        assertTrue(content.contains("val displayedPartners = remember("))
        assertTrue(content.contains("contentType = { \"dm_folder_tab\" }"))
        assertTrue(content.contains("contentType = { _, _ -> \"dm_partner_row\" }"))
        assertTrue(content.contains("archivedPartnerIds.contains(partner.id)"))
        assertTrue(content.contains("pinnedPartnerIds.contains(partner.id)"))
    }

    @Test
    fun roomsAndDiscoverScreensDeclareKeysAndContentTypes() {
        val rooms = locateRepoFile("app/src/main/java/co/znxdnd/echotalk/ui/screens/RoomsScreen.kt").readText()
        assertTrue(rooms.contains("key = \"rooms_header\", contentType = \"rooms_header\""))
        assertTrue(rooms.contains("key = \"rooms_continue_pill\", contentType = \"rooms_continue_pill\""))
        assertTrue(rooms.contains("contentType = { \"room_category_pill\" }"))

        val discover = locateRepoFile("app/src/main/java/co/znxdnd/echotalk/ui/screens/DiscoverScreen.kt").readText()
        assertTrue(discover.contains("contentType = { \"discover_topic_chip\" }"))
        assertTrue(discover.contains("contentType = { \"discover_country_chip\" }"))
        assertTrue(discover.contains("contentType = { _, _ -> \"discover_profile_card\" }"))
    }

    private fun locateRepoFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        return candidates.firstOrNull { it.exists() } ?: File(relativePath)
    }
}

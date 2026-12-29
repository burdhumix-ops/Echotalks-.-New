package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileTabKind
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabRules
import org.junit.Assert.assertEquals
import org.junit.Test

class MainTabTest {

    @Test
    fun picksPreferredMainTabWhenPopulatedElseFirstNonEmptyTab() {
        val counts = mapOf(
            ProfileTabKind.PHOTOS to 4,
            ProfileTabKind.MOMENTS to 0,
            ProfileTabKind.MUSIC to 2
        )
        val available = ProfileTabRules.visibleTabs(isOwnProfile = false, countsByTab = counts)

        assertEquals(
            ProfileTabKind.MUSIC,
            ProfileTabRules.initialTab(ProfileTabKind.MUSIC, available, counts)
        )
        assertEquals(
            ProfileTabKind.PHOTOS,
            ProfileTabRules.initialTab(ProfileTabKind.MOMENTS, available, counts)
        )
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.ProfileTabSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProfilePerformanceTest {

    @Test
    fun usesLazyScrollStateBoundedPageSizeAndNonLoopingSkeletons() {
        assertEquals(30, ProfileTabSpecs.PAGE_SIZE)
        assertEquals(300_000L, ProfileTabSpecs.CACHE_TTL_MS)

        val dialogFile = File("src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
        val dialogSrc = dialogFile.readText()
        assertTrue(dialogSrc.contains("rememberLazyListState()"))
        assertTrue(dialogSrc.contains("TabPageCache<SharedMediaItem>()"))

        val tabsFile = File("src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileTabs.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileTabs.kt")
        val tabsSrc = tabsFile.readText()
        assertTrue(tabsSrc.contains("HorizontalPager("))
        assertTrue(tabsSrc.contains("ProfileSkeletonCard()"))
    }
}

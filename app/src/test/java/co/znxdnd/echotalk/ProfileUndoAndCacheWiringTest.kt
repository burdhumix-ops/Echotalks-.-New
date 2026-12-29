package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.screens.profile.ProfileCachedSnapshot
import co.znxdnd.echotalk.ui.screens.profile.ProfileSnapshotCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProfileUndoAndCacheWiringTest {
    private fun readSource(relativePath: String): String = listOf(
        File("src/main/java/$relativePath"),
        File("app/src/main/java/$relativePath")
    ).first { it.exists() }.readText()

    @Test
    fun snapshotCacheSupportsValidLookupStaleOfflineFallbackAndInvalidation() {
        var nowMs = 1_000L
        val cache = ProfileSnapshotCache(ttlMs = 5_000L, clockMs = { nowMs })
        val sampleUser = User(id = "u1", name = "Echo", handle = "@echo")
        cache.put("u1", ProfileCachedSnapshot(user = sampleUser))

        assertEquals("u1", cache.getValid("u1")?.user?.id)
        nowMs = 10_000L
        assertNull(cache.getValid("u1"))
        assertNotNull(cache.getStaleIfOffline("u1"))

        cache.invalidate("u1")
        assertNull(cache.getStaleIfOffline("u1"))
    }

    @Test
    fun profileScreenAndMainActivityWireUndoSnackbarCachePrefetchAndLogoutClear() {
        val profileSrc = readSource("co/znxdnd/echotalk/ui/screens/ProfileScreen.kt")
        val mainSrc = readSource("co/znxdnd/echotalk/MainActivity.kt")

        assertTrue(profileSrc.contains("UndoRemovalController"))
        assertTrue(profileSrc.contains("profile_snackbar_host"))
        assertTrue(profileSrc.contains("actionLabel = \"Undo\""))
        assertTrue(profileSrc.contains("ProfileSnapshotCache.shared"))
        assertTrue(profileSrc.contains("onSetAsMainPhoto"))
        assertTrue(profileSrc.contains("onDeleteItem"))

        assertTrue(mainSrc.contains("prefetchOwnProfile(currentUser)"))
        assertTrue(mainSrc.contains("ProfileSnapshotCache.shared.clear()"))
    }
}

package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.repository.StartupHydrationPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test for G2:
 * Verifies cached-first cold-start policy and offline indicator transitions so cached
 * chats/rooms render immediately and offline state displays cleanly with retry.
 */
class StartupCacheTest {

    @Test
    fun rendersCachedContentImmediatelyWhenCacheExists() {
        assertTrue(
            StartupHydrationPolicy.shouldRenderCachedContentImmediately(
                cachedRoomsCount = 2,
                cachedConversationsCount = 0,
                isHydratingRemote = false
            )
        )
        assertTrue(
            StartupHydrationPolicy.shouldRenderCachedContentImmediately(
                cachedRoomsCount = 0,
                cachedConversationsCount = 5,
                isHydratingRemote = true
            )
        )
    }

    @Test
    fun offlineBannerTracksRepositoryOfflineFlag() {
        assertTrue(StartupHydrationPolicy.shouldShowOfflineBanner(isOffline = true))
        assertFalse(StartupHydrationPolicy.shouldShowOfflineBanner(isOffline = false))
    }

    @Test
    fun offlineFlagClearsOnAnyRemoteSuccessAndTurnsOnWhenNetworkUnavailable() {
        assertFalse(
            StartupHydrationPolicy.resolveOfflineAfterHydration(
                previouslyOffline = true,
                anyRemoteSuccess = true,
                networkAvailable = true
            )
        )
        assertTrue(
            StartupHydrationPolicy.resolveOfflineAfterHydration(
                previouslyOffline = false,
                anyRemoteSuccess = false,
                networkAvailable = false
            )
        )
        assertFalse(
            StartupHydrationPolicy.resolveOfflineAfterHydration(
                previouslyOffline = false,
                anyRemoteSuccess = false,
                networkAvailable = true
            )
        )
    }
}

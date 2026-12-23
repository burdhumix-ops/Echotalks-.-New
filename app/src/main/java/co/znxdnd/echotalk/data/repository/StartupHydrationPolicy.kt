package co.znxdnd.echotalk.data.repository

/**
 * Pure JVM-testable policy governing cached-first startup rendering and offline banner state.
 */
object StartupHydrationPolicy {

    /**
     * Cold-start shows cached chats/rooms immediately whenever any local cache exists,
     * never blocking the first frame on remote hydration.
     */
    fun shouldRenderCachedContentImmediately(
        cachedRoomsCount: Int,
        cachedConversationsCount: Int,
        isHydratingRemote: Boolean
    ): Boolean = cachedRoomsCount > 0 || cachedConversationsCount > 0 || isHydratingRemote

    /**
     * Shows the non-blocking offline indicator banner whenever the repository reports offline mode.
     */
    fun shouldShowOfflineBanner(isOffline: Boolean): Boolean = isOffline

    /**
     * Determines whether a background hydration failure should flip offline state.
     * Leaves online state unchanged if at least one remote fetch succeeded.
     */
    fun resolveOfflineAfterHydration(
        previouslyOffline: Boolean,
        anyRemoteSuccess: Boolean,
        networkAvailable: Boolean
    ): Boolean {
        if (anyRemoteSuccess) return false
        if (!networkAvailable) return true
        return previouslyOffline
    }
}

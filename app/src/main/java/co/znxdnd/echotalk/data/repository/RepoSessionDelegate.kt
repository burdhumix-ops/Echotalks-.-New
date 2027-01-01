package co.znxdnd.echotalk.data.repository

import android.util.Log
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.auth.OnboardingManager
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.companion.controller.CompanionAudioBridge
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.ChatSettingsStore
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.OwnerAuditLogEntry
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.stories.StoryUploader
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.PerformanceManager
import co.znxdnd.echotalk.utils.PoliteSoundSynthesizer
import co.znxdnd.echotalk.utils.RateLimiter
import co.znxdnd.echotalk.utils.ResilienceGuardian
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class RepoSessionDelegate(
    private val core: RepoCore,
    private val social: RepoSocialDelegate
) {

    suspend fun hydrateRoomCacheForOwnerSuspend(ownerId: String, db: AppRoomDatabase? = core.roomDatabase) {
        if (db == null || ownerId.isBlank() || core._sessionMode.value != SessionMode.AUTHENTICATED) return
        try {
            val nowMs = System.currentTimeMillis()
            val dao = db.chatMessageDao()
            dao.pruneExpiredMessages(nowMs)
            val existing = dao.getAllMessagesForOwner(ownerId, nowMs)
            val grouped = existing.groupBy { it.conversationId }
                .mapValues { entry -> core.filterActiveUnexpiredMessages(entry.value.map { it.toChatMessage() }, nowMs) }
                .filterValues { it.isNotEmpty() }
            if (core.resolveCanonicalAccountId() == ownerId) {
                core._dms.update { inMemory ->
                    val conversationIds = grouped.keys + inMemory.keys
                    conversationIds.associateWith { conversationId ->
                        val mergedById = linkedMapOf<String, ChatMessage>()
                        grouped[conversationId].orEmpty().forEach { message ->
                            if (message.expiresAtMillis <= 0L || message.expiresAtMillis > nowMs) {
                                mergedById[message.id] = message
                            }
                        }
                        inMemory[conversationId].orEmpty().forEach { message ->
                            if (message.expiresAtMillis <= 0L || message.expiresAtMillis > nowMs) {
                                mergedById[message.id] = message
                            }
                        }
                        RepoCore.sortMessagesChronologically(mergedById.values.toList())
                    }.filterValues { it.isNotEmpty() }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w("EchoTalkRepository", "Error hydrating Room message cache for $ownerId: ${e.message}")
        }
    }

    suspend fun setRoomDatabaseSuspend(db: AppRoomDatabase?) {
        core.roomDatabase = db
        if (db != null) {
            try {
                val nowMs = System.currentTimeMillis()
                db.chatMessageDao().pruneExpiredMessages(nowMs)
                val ownerId = core.resolveCanonicalAccountId()
                if (!ownerId.isNullOrBlank() && core._sessionMode.value == SessionMode.AUTHENTICATED) {
                    hydrateRoomCacheForOwnerSuspend(ownerId, db)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w("EchoTalkRepository", "Error initializing Room message cache: ${e.message}")
            }
        }
    }

    fun hydrateFromSupabase(onSyncFinished: ((Boolean) -> Unit)? = null) {
        if (!core.isCloudSyncActive()) {
            onSyncFinished?.invoke(false)
            return
        }
        val expectedOwner = core.resolveCanonicalAccountId()
        if (expectedOwner.isNullOrBlank()) {
            onSyncFinished?.invoke(false)
            return
        }
        core.sessionIoScope.launch {
            core._isHydratingRemote.value = true
            var anySuccess = false
            try {
                core.supabaseRepo.maybePruneExpiredDirectMessages()
                if (core.resolveCanonicalAccountId() != expectedOwner) return@launch

                val fetchedReviewerRole = core.supabaseRepo.fetchSafetyReviewerRole().getOrNull()
                if (core.resolveCanonicalAccountId() != expectedOwner) return@launch
                core._safetyReviewerRole.value = fetchedReviewerRole

                core.supabaseRepo.fetchCurrentProfile().onSuccess { remoteSelf ->
                    if (core.resolveCanonicalAccountId() != expectedOwner) return@launch
                    if (remoteSelf != null) {
                        core._currentUser.value = remoteSelf
                        if (remoteSelf.role != "owner" && remoteSelf.role != "admin" && fetchedReviewerRole.isNullOrBlank()) {
                            core._isRoleGatewayUnlocked.value = false
                        }
                        anySuccess = true
                    }
                }
                core.offlineQueueManager?.let { qm ->
                    try {
                        qm.flushQueue()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Log.w("EchoTalkRepository", "Queue flush prior to crew fetch warning: ${e.message}")
                    }
                }
                core._crewLoadState.value = CrewLoadState.LOADING
                core._crewLoadError.value = null
                core.supabaseRepo.fetchDiscoverCrew()
                    .onSuccess { remoteCrew ->
                        if (core.resolveCanonicalAccountId() != expectedOwner) return@launch
                        core._users.value = core.syncCrewOnlineFirst(remoteCrew)
                        core._friendRequesterIds.value = core.supabaseRepo.getLatestFriendshipRequesterIds()
                        core._friendRequestTimestamps.value = core.supabaseRepo.getLatestFriendshipTimestamps()
                        core._declinedRequestPartnerIds.value = remoteCrew.filter { it.friendStatus == "declined" }.map { it.id }.toSet()
                        core._crewLoadState.value = CrewLoadState.LOADED
                        core._crewLoadError.value = null
                        anySuccess = true
                    }
                    .onFailure { err ->
                        if (core.resolveCanonicalAccountId() != expectedOwner) return@launch
                        core._crewLoadState.value = CrewLoadState.ERROR
                        core._crewLoadError.value = err.message?.takeIf { it.isNotBlank() }
                            ?: "Could not load conversations and requests."
                    }
                core.supabaseRepo.startFriendshipsRealtime { partnerId, requesterId, status ->
                    if (core.resolveCanonicalAccountId() != expectedOwner) return@startFriendshipsRealtime
                    social.applyRealtimeFriendshipEvent(partnerId, requesterId, status, expectedOwner)
                }
                val (roomsRes, prefsRes, privacyRes, blockedRes, flagsRes) = coroutineScope {
                    val roomsDeferred = async { core.supabaseRepo.fetchRoomsAndActiveMessages() }
                    val prefsDeferred = async { core.supabaseRepo.fetchUserPreferences() }
                    val privacyDeferred = async { core.supabaseRepo.fetchCurrentProfilePrivacy() }
                    val blockedDeferred = async { core.supabaseRepo.fetchBlockedUserIds() }
                    val flagsDeferred = async { core.supabaseRepo.fetchConversationFlags() }
                    HydrationBundle(
                        rooms = roomsDeferred.await(),
                        prefs = prefsDeferred.await(),
                        privacy = privacyDeferred.await(),
                        blocked = blockedDeferred.await(),
                        flags = flagsDeferred.await()
                    )
                }
                if (core.resolveCanonicalAccountId() != expectedOwner) return@launch

                roomsRes.onSuccess { core._rooms.value = it; anySuccess = true }
                prefsRes.onSuccess { prefs ->
                    if (prefs != null) {
                        val resolvedTheme = AppTheme.entries.find { it.id == prefs.themeId }?.pickerReplacement() ?: core._settings.value.theme
                        val resolvedWallpaper = prefs.chatWallpaper.ifBlank { core._settings.value.chatWallpaper }
                        val resolvedTextSize = prefs.chatTextSize.ifBlank { core._settings.value.chatTextSize }
                        val updatedSettings = core._settings.value.copy(
                            theme = resolvedTheme,
                            chatWallpaper = resolvedWallpaper,
                            chatTextSize = resolvedTextSize,
                            notifyDirectMessages = prefs.notifyDirectMessages,
                            notifyMessageRequests = prefs.notifyMessageRequests,
                            notifyConnectionRequests = prefs.notifyConnectionRequests,
                            notifyRoomInvitations = prefs.notifyRoomInvitations,
                            notifyRoomMentions = prefs.notifyRoomMentions,
                            notifyIncomingCalls = prefs.notifyIncomingCalls,
                            notifyMissedCalls = prefs.notifyMissedCalls,
                            notifySystem = prefs.notifySystem,
                            notificationSound = prefs.notificationSound,
                            notificationVibration = prefs.notificationVibration,
                            readReceipts = prefs.readReceipts,
                            typingIndicators = prefs.typingIndicators,
                            allowIncomingCalls = prefs.allowIncomingCalls
                        )
                        core._settings.value = updatedSettings
                        core._theme.value = resolvedTheme
                        core._chatBackground.value = ChatBackgroundPreset.entries.find { it.id == resolvedWallpaper } ?: ChatBackgroundPreset.DEFAULT
                        core.settingsDataStore?.let { ds ->
                            ds.updateTheme(resolvedTheme)
                            ds.updateChatWallpaper(resolvedWallpaper)
                            ds.updateChatTextSize(resolvedTextSize)
                            ds.updateReadReceipts(prefs.readReceipts)
                            ds.updateTypingIndicators(prefs.typingIndicators)
                            ds.updateAllowIncomingCalls(prefs.allowIncomingCalls)
                        }
                        anySuccess = true
                    }
                }
                privacyRes.onSuccess { privacy ->
                    if (privacy != null) {
                        val uiDmPerm = SupabaseMappers.dmPermissionsToUi(privacy.dmPermissions)
                        core._settings.value = core._settings.value.copy(
                            ghostMode = privacy.ghostMode,
                            profileVisibility = privacy.visibilityPublic,
                            onlineStatus = privacy.showOnlineStatus,
                            dmPermissions = uiDmPerm
                        )
                        core.settingsDataStore?.let { ds ->
                            ds.updateGhostMode(privacy.ghostMode)
                            ds.updateProfileVisibility(privacy.visibilityPublic)
                            ds.updateOnlineStatus(privacy.showOnlineStatus)
                            ds.updateDmPermissions(uiDmPerm)
                        }
                        anySuccess = true
                    }
                }
                blockedRes.onSuccess { blocked -> core._settings.value = core._settings.value.copy(blockedUsers = blocked) }
                flagsRes.onSuccess { (pinned, archived) ->
                    core._pinnedPartnerIds.value = pinned
                    core._archivedPartnerIds.value = archived
                }
                core.roomDatabase?.let { db ->
                    runCatching { db.chatMessageDao().pruneExpiredMessages(System.currentTimeMillis()) }
                }
                core.pruneExpiredLocalDmsInMemory()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w("EchoTalkRepository", "Supabase hydration warning: ${e.message}")
            } finally {
                core._isHydratingRemote.value = false
                onSyncFinished?.invoke(anySuccess)
            }
        }
    }

    fun clearLocalChatCache(): Long {
        if (!core.guardWritable("Clearing chat cache")) return 0L
        val count = core._dms.value.values.sumOf { it.size }
        core._dms.value = emptyMap()
        val ownerId = core.resolveCanonicalAccountId()
        if (!ownerId.isNullOrBlank()) {
            core.roomDatabase?.let { db ->
                core.ioScope.launch {
                    try {
                        db.chatMessageDao().clearAllMessagesForOwner(ownerId)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Log.w("EchoTalkRepository", "Error clearing local chat cache: ${e.message}")
                    }
                }
            }
        }
        return count * 256L.coerceAtLeast(1024L)
    }

    suspend fun activateAuthenticatedSessionSuspend(canonicalUid: String, initialUser: User? = null, firebaseUid: String? = null) {
        val cleanUid = canonicalUid.trim()
        if (cleanUid.isBlank()) return
        core.resetSessionScope()
        core.supabaseRepo.stopAllRealtimeAndReset()
        clearInMemorySessionCollectionsOnly()
        core._sessionMode.value = SessionMode.AUTHENTICATED
        core._isPreSignInPreviewSession.value = false
        core.isLocalFixtureTestSession = false
        EchoTalkRepository.getInstanceOrNull()?.isLocalFixtureTestSession = false
        core._canonicalAccountId.value = cleanUid
        core._firebaseAccountUid.value = firebaseUid?.takeIf { it.isNotBlank() }
        core._isRoleGatewayUnlocked.value = false
        val normalizedRole = initialUser?.role?.lowercase()?.takeIf { it in setOf("member", "admin", "owner") } ?: "member"
        core._currentUser.value = (initialUser ?: User(id = cleanUid, name = "", handle = "", role = "member")).copy(id = cleanUid, role = normalizedRole)
        core.offlineQueueManager?.setActiveOwner(cleanUid)
        core.hydrateChatSettingsForOwner(cleanUid)
        hydrateRoomCacheForOwnerSuspend(cleanUid)
    }

    fun activateAuthenticatedSession(canonicalUid: String, initialUser: User? = null, firebaseUid: String? = null) {
        val cleanUid = canonicalUid.trim()
        if (cleanUid.isBlank()) return
        core.resetSessionScope()
        core.supabaseRepo.stopAllRealtimeAndReset()
        clearInMemorySessionCollectionsOnly()
        core._sessionMode.value = SessionMode.AUTHENTICATED
        core._isPreSignInPreviewSession.value = false
        core.isLocalFixtureTestSession = false
        EchoTalkRepository.getInstanceOrNull()?.isLocalFixtureTestSession = false
        core._canonicalAccountId.value = cleanUid
        core._firebaseAccountUid.value = firebaseUid?.takeIf { it.isNotBlank() }
        core._isRoleGatewayUnlocked.value = false
        val normalizedRole = initialUser?.role?.lowercase()?.takeIf { it in setOf("member", "admin", "owner") } ?: "member"
        core._currentUser.value = (initialUser ?: User(id = cleanUid, name = "", handle = "", role = "member")).copy(id = cleanUid, role = normalizedRole)
        core.offlineQueueManager?.setActiveOwner(cleanUid)
        core.hydrateChatSettingsForOwner(cleanUid)
        core.sessionIoScope.launch { hydrateRoomCacheForOwnerSuspend(cleanUid) }
    }

    fun setCurrentUser(user: User) {
        val sanitized = user.copy(role = "member", isOfficialOwner = false)
        if (sanitized.id.isNotBlank() &&
            (core._sessionMode.value != SessionMode.AUTHENTICATED || core._canonicalAccountId.value != sanitized.id)
        ) {
            activateAuthenticatedSession(sanitized.id, sanitized)
        } else {
            core._isPreSignInPreviewSession.value = false
            core._isRoleGatewayUnlocked.value = false
            core._currentUser.value = sanitized
        }
    }

    fun setAuthoritativeCurrentUser(user: User) {
        if (user.id.isNotBlank() &&
            (core._sessionMode.value != SessionMode.AUTHENTICATED || core._canonicalAccountId.value != user.id)
        ) {
            activateAuthenticatedSession(user.id, user)
            return
        }
        core._sessionMode.value = SessionMode.AUTHENTICATED
        core._isPreSignInPreviewSession.value = false
        core._canonicalAccountId.value = user.id.ifBlank { core._canonicalAccountId.value }
        core._currentUser.value = user
        if (user.role != "owner" && user.role != "admin") core._isRoleGatewayUnlocked.value = false
    }

    fun setServerVerifiedUserForTesting(user: User) {
        core._sessionMode.value = SessionMode.AUTHENTICATED
        core._isPreSignInPreviewSession.value = false
        if (user.id.isNotBlank()) {
            core._canonicalAccountId.value = user.id
            core.offlineQueueManager?.setActiveOwner(user.id)
        }
        core._currentUser.value = user
        if (user.role != "owner" && user.role != "admin") core._isRoleGatewayUnlocked.value = false
    }

    fun enterDebugDemoPreview(isDebugBuild: Boolean = BuildConfig.DEBUG): Result<User> {
        if (!isDebugBuild) return Result.failure(SecurityException("Demo preview mode is disabled in release builds."))
        core.resetSessionScope()
        core.supabaseRepo.stopAllRealtimeAndReset()
        clearInMemorySessionCollectionsOnly()
        core.offlineQueueManager?.setActiveOwner(null)

        val previewUser = DemoFixtures.initialUsers.first().copy(
            id = "u-debug-preview", role = "member", profileCompleted = true, onboardingCompleted = true
        )
        core._sessionMode.value = SessionMode.DEBUG_DEMO_PREVIEW
        core._isPreSignInPreviewSession.value = true
        core._isRoleGatewayUnlocked.value = false
        core._safetyReviewerRole.value = null
        core._canonicalAccountId.value = null
        core._firebaseAccountUid.value = null
        core._currentUser.value = previewUser
        core._users.value = listOf(previewUser) + DemoFixtures.initialUsers.drop(1)
        core._rooms.value = DemoFixtures.buildInitialRooms()
        core._dms.value = DemoFixtures.initialDms
        core._pinnedPartnerIds.value = setOf("u-lucas")
        core._adminVault.value = emptyList()
        return Result.success(previewUser)
    }

    fun loadDemoFixturesForTesting(asOwnerUid: String? = null) {
        if (!BuildConfig.DEBUG && !"robolectric".equals(android.os.Build.FINGERPRINT, ignoreCase = true)) return
        core._ownerPreviewSession.value = null
        core._previewReadOnlyNotice.value = null
        core._isOffline.value = false
        val base = DemoFixtures.initialUsers.first()
        if (!asOwnerUid.isNullOrBlank()) activateAuthenticatedSession(asOwnerUid, base.copy(id = asOwnerUid))
        core.isLocalFixtureTestSession = true
        EchoTalkRepository.getInstanceOrNull()?.isLocalFixtureTestSession = true
        core._users.value = DemoFixtures.initialUsers
        core._rooms.value = DemoFixtures.buildInitialRooms()
        core._dms.value = DemoFixtures.initialDms
        core._pinnedPartnerIds.value = setOf("u-lucas")
    }

    fun clearPreSignInPreviewSession() {
        core._isPreSignInPreviewSession.value = false
        core._isRoleGatewayUnlocked.value = false
        if (core._sessionMode.value == SessionMode.DEBUG_DEMO_PREVIEW) clearSessionOnLogout()
    }

    fun clearInMemorySessionCollectionsOnly() {
        core._activeRoomId.value = null
        core._activePartnerId.value = null
        core._pinnedPartnerIds.value = emptySet()
        core._mutedPartnerIds.value = emptySet()
        core._mutedUntilMillis.value = emptyMap()
        core._restrictedPartnerIds.value = emptySet()
        core._dmNicknames.value = emptyMap()
        core._dmChatThemes.value = emptyMap()
        core._dmChatWallpapers.value = emptyMap()
        core._dmDisappearingSeconds.value = emptyMap()
        core._unseenReactionPartners.value = emptySet()
        core._lastReactionNotice.value = null
        core._pinnedMessageIds.value = emptyMap()
        core._bookmarkedMessageIds.value = emptyMap()
        core._archivedPartnerIds.value = emptySet()
        core._typingParticipants.value = emptyMap()
        core._userTypingStates.value = emptyMap()
        synchronized(core.friendMutationLock) {
            core.activeFriendMutations.clear()
            core._inFlightFriendRequestIds.value = emptySet()
        }
        core._declinedRequestPartnerIds.value = emptySet()
        core._canceledRequestPartnerIds.value = emptySet()
        core._friendRequesterIds.value = emptyMap()
        core._friendRequestTimestamps.value = emptyMap()
        core._requestHistorySnapshots.value = emptyMap()
        core._privacySyncError.value = null
        core._dmHasMore.value = emptyMap()
        core.dmOldestCursor.clear()
        core.scrollPositions.clear()
        core.lastReadMessageIds.clear()
        core.recentSubmissionTimestamps.clear()
        core.seenRealtimePresenceUsers.clear()
        core._dms.value = emptyMap()
        core._rooms.value = emptyList()
        core._users.value = emptyList()
        core._crewLoadState.value = CrewLoadState.IDLE
        core._crewLoadError.value = null
        core._adminVault.value = emptyList()
        core._sysSecVaultQueue.value = emptyList()
        core._pendingSyncQueue.value = emptyList()
        core._isHydratingRemote.value = false
        core._fcmToken.value = null
    }

    fun clearSessionOnLogout() {
        core.resetSessionScope()
        runCatching {
            val callCtrl = CallController.getInstance()
            callCtrl.stopIncomingCallListener()
            val callState = callCtrl.uiState.value
            if (callState.callId != null && !callState.state.isTerminal) callCtrl.endCall("logout")
        }
        core.supabaseRepo.stopGlobalPresence()
        core.supabaseRepo.stopAllRealtimeAndReset()
        core.offlineQueueManager?.setActiveOwner(null)
        clearInMemorySessionCollectionsOnly()
        core._isOffline.value = false
        core._isRoleGatewayUnlocked.value = false
        core._safetyReviewerRole.value = null
        core._isPreSignInPreviewSession.value = false
        core.isLocalFixtureTestSession = false
        EchoTalkRepository.getInstanceOrNull()?.isLocalFixtureTestSession = false
        core._canonicalAccountId.value = null
        core._firebaseAccountUid.value = null
        core._ownerPreviewSession.value = null
        core._previewReadOnlyNotice.value = null
        core._sessionMode.value = SessionMode.SIGNED_OUT
        core._currentUser.value = User(id = "", name = "", handle = "", role = "member")
    }

    fun resetForTesting() {
        core.settingsObserverJob?.cancel()
        core.settingsObserverJob = null
        core.settingsDataStore = null
        core.chatSettingsStore = null
        core.resetSessionScope()
        core.ioScope.coroutineContext[Job]?.cancelChildren()
        clearSessionOnLogout()
        core.roomDatabase = null
        core.offlineQueueManager = null
        core._settings.value = co.znxdnd.echotalk.data.local.EchoSettings()
        core._theme.value = AppTheme.IOS_GLASS
        core._chatBackground.value = ChatBackgroundPreset.DEFAULT
        core._lastDriveBackupStatus.value = "Not backed up to Google Drive yet"
        core._preferencesLastUpdatedIso = "2026-01-01T00:00:00.000Z"
        SupabaseSocialRepository.getInstance().resetForTesting()
        OnboardingManager.resetForTesting()
        OfflineQueueManager.resetForTesting()
        ChatSettingsStore.resetForTesting()
        PerformanceManager.resetForTesting()
        ResilienceGuardian.resetForTesting()
        CompanionAudioBridge.resetForTesting()
        StoryUploader.resetForTesting()
        PoliteSoundSynthesizer.resetForTesting()
        RateLimiter.resetForTesting()
    }

    suspend fun loadOwnerPreviewUsers(): Result<List<User>> {
        val current = core._currentUser.value
        if (!current.isOfficialOwner && current.role != "owner") {
            return Result.failure(SecurityException("Only the official owner can list preview users."))
        }
        if (SupabaseConfig.isConfigured && core.isCloudSyncActive()) {
            val result = core.supabaseRepo.ownerListPreviewUsers()
            result.onSuccess { fetched ->
                if (fetched.isNotEmpty()) {
                    val existingById = core._users.value.associateBy { it.id }.toMutableMap()
                    fetched.forEach { u ->
                        val prev = existingById[u.id]
                        existingById[u.id] = if (prev != null) u.copy(isFriend = prev.isFriend, friendStatus = prev.friendStatus, isLiked = prev.isLiked) else u
                    }
                    core._users.value = existingById.values.toList()
                }
            }
            return result
        }
        return Result.success(core._users.value.filter { it.id != current.id })
    }

    suspend fun fetchOwnerAuditLogs(limit: Int = 50): Result<List<OwnerAuditLogEntry>> {
        val current = core._currentUser.value
        if (!current.isOfficialOwner && current.role != "owner") {
            return Result.failure(SecurityException("Only the official owner can view owner audit logs."))
        }
        return if (SupabaseConfig.isConfigured && core.isCloudSyncActive()) core.supabaseRepo.ownerFetchAuditLog(limit)
        else Result.success(emptyList())
    }

    suspend fun ownerTransferOwnership(targetUserId: String): Result<Unit> {
        if (!core.guardWritable("Ownership transfer")) return Result.failure(SecurityException("Ownership transfer is disabled in preview mode."))
        val current = core._currentUser.value
        if (!current.isOfficialOwner && current.role != "owner") {
            return Result.failure(SecurityException("Only the current official owner can transfer ownership."))
        }
        return core.supabaseRepo.ownerTransferOwnership(targetUserId)
    }

    fun startOwnerPreviewAsUser(target: User, targetTheme: AppTheme? = null, targetBackground: ChatBackgroundPreset? = null): Result<Unit> {
        val current = core._currentUser.value
        if (!current.isOfficialOwner && current.role != "owner") {
            return Result.failure(SecurityException("Only the official owner can initiate user preview."))
        }
        core._ownerPreviewSession.value = OwnerPreviewSession(current, target, core._theme.value, core._chatBackground.value)
        core._currentUser.value = target.copy(role = "member", isOfficialOwner = false)
        if (targetTheme != null) core._theme.value = targetTheme
        if (targetBackground != null) core._chatBackground.value = targetBackground
        core._dms.value = emptyMap()
        core._activePartnerId.value = null
        core._previewReadOnlyNotice.value = null
        if (SupabaseConfig.isConfigured && core._sessionMode.value == SessionMode.AUTHENTICATED) {
            core.ioScope.launch { runCatching { core.supabaseRepo.ownerLogPreviewAction(target.id, "PREVIEW_STARTED") } }
        }
        return Result.success(Unit)
    }

    fun exitOwnerPreview() {
        val session = core._ownerPreviewSession.value ?: return
        core._currentUser.value = session.realOwner
        core._theme.value = session.snapshotTheme
        core._chatBackground.value = session.snapshotBackground
        core._ownerPreviewSession.value = null
        core._previewReadOnlyNotice.value = null
        if (SupabaseConfig.isConfigured && core._sessionMode.value == SessionMode.AUTHENTICATED) {
            core.ioScope.launch { runCatching { core.supabaseRepo.ownerLogPreviewAction(session.previewedUser.id, "PREVIEW_ENDED") } }
        }
    }

    suspend fun clearSignedInUserLocalDataSuspend(ownerAccountId: String) {
        val cleanOwner = ownerAccountId.trim()
        if (cleanOwner.isBlank()) return
        withContext(AppDispatchers.io) {
            runCatching { core.roomDatabase?.chatMessageDao()?.clearAllMessagesForOwner(cleanOwner) }
            runCatching { core.roomDatabase?.pendingQueueDao()?.clearAllForOwner(cleanOwner) }
            runCatching { core.chatSettingsStore?.clearOwner(cleanOwner) }
        }
    }

    suspend fun clearOtherOwnersLocalDataSuspend(activeOwnerAccountId: String) {
        val cleanOwner = activeOwnerAccountId.trim()
        if (cleanOwner.isBlank()) return
        withContext(AppDispatchers.io) {
            runCatching { core.roomDatabase?.chatMessageDao()?.clearAllExceptOwner(cleanOwner) }
            runCatching { core.roomDatabase?.pendingQueueDao()?.clearAllExceptOwner(cleanOwner) }
        }
    }

    suspend fun wipeAllDatabaseTablesForAccountDeletionSuspend() {
        withContext(AppDispatchers.io) {
            runCatching { core.roomDatabase?.clearAllTables() }
                .onFailure { runCatching { core.roomDatabase?.pendingQueueDao()?.clearAll() } }
            runCatching { core.chatSettingsStore?.clearAll() }
        }
    }

    suspend fun verifyAndUnlockRoleGateway(): Result<String> {
        val lockoutSec = RateLimiter.remainingPinLockoutSeconds("inapp_gateway")
        if (lockoutSec > 0) return Result.failure(IllegalStateException("Too many attempts. Try again in ${lockoutSec}s."))
        if (core._sessionMode.value != SessionMode.AUTHENTICATED || core._isPreSignInPreviewSession.value) {
            core._isRoleGatewayUnlocked.value = false
            return Result.failure(SecurityException("Authentication required: preview or signed-out sessions cannot access admin controls."))
        }
        if (core.isCloudSyncActive()) {
            val remoteProfile = core.supabaseRepo.fetchCurrentProfile().getOrNull()
            if (remoteProfile == null) {
                core._isRoleGatewayUnlocked.value = false
                core._safetyReviewerRole.value = null
                return Result.failure(SecurityException("Unable to verify server role right now. Please sign in and retry."))
            }
            core._currentUser.value = remoteProfile
            core._safetyReviewerRole.value = core.supabaseRepo.fetchSafetyReviewerRole().getOrNull()
        }
        val authoritativeRole = core._currentUser.value.role.lowercase()
        val hasReviewerAccess = !core._safetyReviewerRole.value.isNullOrBlank()
        if (authoritativeRole != "owner" && authoritativeRole != "admin" && !hasReviewerAccess) {
            core._isRoleGatewayUnlocked.value = false
            RateLimiter.recordFailedPinAttempt("inapp_gateway")
            return Result.failure(SecurityException("Access denied: server-verified admin, owner, or safety reviewer role required."))
        }
        RateLimiter.recordSuccessfulPin("inapp_gateway")
        core._isRoleGatewayUnlocked.value = true
        return Result.success(authoritativeRole)
    }
}

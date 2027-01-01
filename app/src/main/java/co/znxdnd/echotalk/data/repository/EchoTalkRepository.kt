package co.znxdnd.echotalk.data.repository

import android.content.Context
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.model.AdminVaultEntry
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.ChatRoom
import co.znxdnd.echotalk.data.model.FriendRequestCardItem
import co.znxdnd.echotalk.data.model.GameChallengeData
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.OwnerAuditLogEntry
import co.znxdnd.echotalk.data.remote.ProfilePresenceSnapshot
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.storage.DriveBackupPayload
import co.znxdnd.echotalk.data.storage.DriveFileMetadata
import co.znxdnd.echotalk.data.storage.MergeResult
import co.znxdnd.echotalk.media.MusicSyncEvent
import co.znxdnd.echotalk.ui.screens.vault.ImageIntakeResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class EchoTalkRepository private constructor() {

    companion object {
        const val DM_EXPIRATION_MILLIS = RepoCore.DM_EXPIRATION_MILLIS

        @Volatile
        private var instance: EchoTalkRepository? = null

        fun getInstance(): EchoTalkRepository =
            instance ?: synchronized(this) {
                instance ?: EchoTalkRepository().also { instance = it }
            }

        fun getInstanceOrNull(): EchoTalkRepository? = instance

        internal fun matchesMessageIdentity(existing: ChatMessage, incoming: ChatMessage): Boolean =
            RepoCore.matchesMessageIdentity(existing, incoming)

        internal fun sortMessagesChronologically(messages: List<ChatMessage>): List<ChatMessage> =
            RepoCore.sortMessagesChronologically(messages)

        internal fun upsertMessageInThread(thread: List<ChatMessage>, incoming: ChatMessage): List<ChatMessage> =
            RepoCore.upsertMessageInThread(thread, incoming)

        internal fun mergeRemoteAndLocalMessages(remoteMsgs: List<ChatMessage>, existingMsgs: List<ChatMessage>): List<ChatMessage> =
            RepoCore.mergeRemoteAndLocalMessages(remoteMsgs, existingMsgs)
    }

    private val core = RepoCore()
    @JvmField internal var isLocalFixtureTestSession: Boolean = false
    @JvmField internal val activeFriendMutations: MutableSet<String> = core.activeFriendMutations
    @JvmField internal val _crewLoadState: MutableStateFlow<CrewLoadState> = core._crewLoadState
    private val settingsDelegate = RepoSettingsPrefsDelegate(core)
    private val safetyDelegate = RepoBackupAndSafetyDelegate(core)
    private val socialDelegate = RepoSocialDelegate(core)
    private val dmActionsDelegate = RepoDmActionsDelegate(core)
    private val dmMessagingDelegate = RepoDmMessagingDelegate(core, safetyDelegate, dmActionsDelegate)
    private val roomMessagingDelegate = RepoRoomMessagingDelegate(core, safetyDelegate)
    private val sessionDelegate = RepoSessionDelegate(core, socialDelegate)

    val sessionMode: StateFlow<SessionMode> = core._sessionMode.asStateFlow()
    val canonicalAccountId: StateFlow<String?> = core._canonicalAccountId.asStateFlow()
    val firebaseAccountUid: StateFlow<String?> = core._firebaseAccountUid.asStateFlow()
    val users: StateFlow<List<User>> = core._users.asStateFlow()
    val crewLoadState: StateFlow<CrewLoadState> = core._crewLoadState.asStateFlow()
    val crewLoadError: StateFlow<String?> = core._crewLoadError.asStateFlow()
    val currentUser: StateFlow<User> = core._currentUser.asStateFlow()
    val isRoleGatewayUnlocked: StateFlow<Boolean> = core._isRoleGatewayUnlocked.asStateFlow()
    val safetyReviewerRole: StateFlow<String?> = core._safetyReviewerRole.asStateFlow()
    val isPreSignInPreviewSession: StateFlow<Boolean> = core._isPreSignInPreviewSession.asStateFlow()
    val rooms: StateFlow<List<ChatRoom>> = core._rooms.asStateFlow()
    val activeRoomId: StateFlow<String?> = core._activeRoomId.asStateFlow()
    val dms: StateFlow<Map<String, List<ChatMessage>>> = core._dms.asStateFlow()
    val activePartnerId: StateFlow<String?> = core._activePartnerId.asStateFlow()
    val archivedPartnerIds: StateFlow<Set<String>> = core._archivedPartnerIds.asStateFlow()
    val pinnedPartnerIds: StateFlow<Set<String>> = core._pinnedPartnerIds.asStateFlow()
    val mutedPartnerIds: StateFlow<Set<String>> = core._mutedPartnerIds.asStateFlow()
    val pinnedMessageIds: StateFlow<Map<String, Set<String>>> = core._pinnedMessageIds.asStateFlow()
    val bookmarkedMessageIds: StateFlow<Map<String, Set<String>>> = core._bookmarkedMessageIds.asStateFlow()
    val typingParticipants: StateFlow<Map<String, Boolean>> = core._typingParticipants.asStateFlow()
    val userTypingStates: StateFlow<Map<String, Boolean>> = core._userTypingStates.asStateFlow()
    val inFlightFriendRequestIds: StateFlow<Set<String>> = core._inFlightFriendRequestIds.asStateFlow()
    val declinedRequestPartnerIds: StateFlow<Set<String>> = core._declinedRequestPartnerIds.asStateFlow()
    val canceledRequestPartnerIds: StateFlow<Set<String>> = core._canceledRequestPartnerIds.asStateFlow()
    val friendRequesterIds: StateFlow<Map<String, String>> = core._friendRequesterIds.asStateFlow()
    val friendRequestTimestamps: StateFlow<Map<String, Long>> = core._friendRequestTimestamps.asStateFlow()
    val requestHistorySnapshots: StateFlow<Map<String, FriendRequestCardItem>> = core._requestHistorySnapshots.asStateFlow()
    val privacySyncError: StateFlow<String?> = core._privacySyncError.asStateFlow()
    val adminVault: StateFlow<List<AdminVaultEntry>> = core._adminVault.asStateFlow()
    val theme: StateFlow<AppTheme> = core._theme.asStateFlow()
    val chatUploadProgress: StateFlow<Map<String, Float>> = core._chatUploadProgress.asStateFlow()
    val isOffline: StateFlow<Boolean> = core._isOffline.asStateFlow()
    val pendingSyncQueue: StateFlow<List<PendingSyncItem>> = core._pendingSyncQueue.asStateFlow()
    val sysSecVaultQueue: StateFlow<List<AdminVaultEntry>> = core._sysSecVaultQueue.asStateFlow()
    val chatBackground: StateFlow<ChatBackgroundPreset> = core._chatBackground.asStateFlow()
    val fcmToken: StateFlow<String?> = core._fcmToken.asStateFlow()
    val lastDriveBackupStatus: StateFlow<String> = core._lastDriveBackupStatus.asStateFlow()
    val ownerPreviewSession: StateFlow<OwnerPreviewSession?> = core._ownerPreviewSession.asStateFlow()
    val firstMessageSentSignal: StateFlow<Int> = core._firstMessageSentSignal.asStateFlow()
    val previewReadOnlyNotice: StateFlow<String?> = core._previewReadOnlyNotice.asStateFlow()
    val scrollToTopEvents: SharedFlow<String> = core._scrollToTopEvents.asSharedFlow()
    val dmHasMore: StateFlow<Map<String, Boolean>> = core._dmHasMore.asStateFlow()
    val isHydratingRemote: StateFlow<Boolean> = core._isHydratingRemote.asStateFlow()
    val settings: StateFlow<EchoSettings> = core._settings.asStateFlow()
    val lastReactionNotice: StateFlow<String?> = core._lastReactionNotice.asStateFlow()
    val restrictedPartnerIds: StateFlow<Set<String>> = core._restrictedPartnerIds.asStateFlow()
    val mutedUntilMillis: StateFlow<Map<String, Long>> = core._mutedUntilMillis.asStateFlow()
    val dmNicknames: StateFlow<Map<String, Pair<String?, String?>>> = core._dmNicknames.asStateFlow()
    val dmChatThemes: StateFlow<Map<String, String>> = core._dmChatThemes.asStateFlow()
    val dmChatWallpapers: StateFlow<Map<String, String>> = core._dmChatWallpapers.asStateFlow()
    val dmDisappearingSeconds: StateFlow<Map<String, Int>> = core._dmDisappearingSeconds.asStateFlow()
    val unseenReactionPartners: StateFlow<Set<String>> = core._unseenReactionPartners.asStateFlow()

    init {
        core.repositoryScope.launch {
            combine(core.supabaseRepo.onlineUserIds, core.supabaseRepo.profilePresenceSnapshots) { ids, snaps ->
                ids to snaps
            }.collect { (onlineIds, snapshots) ->
                if (SupabaseConfig.isConfigured && (onlineIds.isNotEmpty() || snapshots.isNotEmpty())) {
                    applyRealtimePresenceUpdate(onlineIds, snapshots)
                }
            }
        }
    }

    fun clearPrivacySyncError() { core._privacySyncError.value = null }
    fun triggerScrollToTop(tabId: String) { core._scrollToTopEvents.tryEmit(tabId) }
    fun isOwnerPreviewActive(): Boolean = core._ownerPreviewSession.value != null
    fun clearPreviewReadOnlyNotice() { core._previewReadOnlyNotice.value = null }
    fun clearReactionNotice() { core._lastReactionNotice.value = null }
    fun guardWritable(actionLabel: String = "Action"): Boolean = core.guardWritable(actionLabel)

    fun applyRealtimePresenceUpdate(
        realtimeOnlineIds: Set<String>,
        profileSnapshots: Map<String, ProfilePresenceSnapshot> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ) = socialDelegate.applyRealtimePresenceUpdate(realtimeOnlineIds, profileSnapshots, nowMillis)

    fun syncCrewOnlineFirst(usersList: List<User>): List<User> = core.syncCrewOnlineFirst(usersList)
    fun sanitizeCurrentUserInvariants(): Boolean = socialDelegate.sanitizeCurrentUserInvariants()
    fun resolveCanonicalAccountId(): String? = core.resolveCanonicalAccountId()
    fun linkFirebaseAccountUid(firebaseUid: String?) { core._firebaseAccountUid.value = firebaseUid?.takeIf { it.isNotBlank() } }

    fun hydrateFromSupabase(onSyncFinished: ((Boolean) -> Unit)? = null) = sessionDelegate.hydrateFromSupabase(onSyncFinished)
    fun loadDirectMessagesForPartner(partnerId: String) = dmMessagingDelegate.loadDirectMessagesForPartner(partnerId)
    fun loadOlderDMs(partnerId: String, onLoaded: ((Int) -> Unit)? = null) = dmMessagingDelegate.loadOlderDMs(partnerId, onLoaded)
    fun observeActiveRoomRealtime(roomId: String?) = roomMessagingDelegate.observeActiveRoomRealtime(roomId)
    fun resolveMusicSyncConversationId(partnerId: String): String = core.partnerConversationIds[partnerId] ?: partnerId
    fun broadcastMusicSync(event: MusicSyncEvent) {
        if (core.isCloudSyncActive()) core.sessionIoScope.launch { core.supabaseRepo.broadcastMusicSync(event) }
    }
    fun stopPartnerRealtime() { core.supabaseRepo.stopDirectConversationRealtime() }

    fun initSettings(context: Context) = settingsDelegate.initSettings(context)
    fun saveScrollPosition(key: String, index: Int, offset: Int) {
        core.scrollPositions[key] = index.coerceAtLeast(0) to offset.coerceAtLeast(0)
    }
    fun getScrollPosition(key: String): Pair<Int, Int> = core.scrollPositions[key] ?: (0 to 0)
    fun getLastReadMessageId(conversationKey: String): String? = core.lastReadMessageIds[conversationKey]
    fun markConversationRead(conversationKey: String, lastMessageId: String?) = dmActionsDelegate.markConversationRead(conversationKey, lastMessageId)
    fun markDmConversationRead(partnerId: String, lastMessageId: String? = null) = dmActionsDelegate.markDmConversationRead(partnerId, lastMessageId)
    fun isDuplicateSubmission(targetKey: String, text: String, windowMs: Long = 600L): Boolean =
        dmActionsDelegate.isDuplicateSubmission(targetKey, text, windowMs)

    fun setOfflineQueueManager(manager: OfflineQueueManager?) {
        core.offlineQueueManager = manager
        manager?.setActiveOwner(resolveCanonicalAccountId())
    }
    suspend fun hydrateRoomCacheForOwnerSuspend(ownerId: String, db: AppRoomDatabase? = core.roomDatabase) =
        sessionDelegate.hydrateRoomCacheForOwnerSuspend(ownerId, db)
    suspend fun setRoomDatabaseSuspend(db: AppRoomDatabase?) = sessionDelegate.setRoomDatabaseSuspend(db)
    fun setRoomDatabase(db: AppRoomDatabase?) {
        core.roomDatabase = db
        if (db != null) core.ioScope.launch { setRoomDatabaseSuspend(db) }
    }
    suspend fun cacheIncomingMessageSuspend(conversationId: String, message: ChatMessage) =
        dmMessagingDelegate.cacheIncomingMessageSuspend(conversationId, message)
    fun cacheIncomingMessage(conversationId: String, message: ChatMessage) {
        core.sessionIoScope.launch { cacheIncomingMessageSuspend(conversationId, message) }
    }

    fun setFcmToken(token: String) { core._fcmToken.value = token }
    fun addToVaultDirect(entry: AdminVaultEntry) { core._adminVault.value = listOf(entry) + core._adminVault.value }
    fun setDMsDirect(newDms: Map<String, List<ChatMessage>>) {
        core._dms.value = newDms.mapValues { (_, list) -> sortMessagesChronologically(list) }
    }
    fun setChatBackground(preset: ChatBackgroundPreset) = updateChatWallpaper(preset.id)
    fun toggleOfflineMode(): Boolean {
        val newState = !core._isOffline.value
        core._isOffline.value = newState
        if (!newState) flushPendingQueue()
        return newState
    }
    fun flushPendingQueue(): Int = dmActionsDelegate.flushPendingQueue()
    fun scanContentSafety(content: String): Boolean = core.scanContentSafety(content)

    fun updateTheme(theme: AppTheme) = settingsDelegate.updateTheme(theme)
    fun setTheme(theme: AppTheme) = settingsDelegate.setTheme(theme)
    suspend fun updateGhostModeSuspend(enabled: Boolean): Result<Unit> = settingsDelegate.updateGhostModeSuspend(enabled)
    fun updateGhostMode(enabled: Boolean) = settingsDelegate.updateGhostMode(enabled)
    fun setGhostMode(hidden: Boolean) = settingsDelegate.updateGhostMode(hidden)
    suspend fun updateProfileVisibilitySuspend(visible: Boolean): Result<Unit> = settingsDelegate.updateProfileVisibilitySuspend(visible)
    fun updateProfileVisibility(visible: Boolean) = settingsDelegate.updateProfileVisibility(visible)
    suspend fun updateOnlineStatusSuspend(online: Boolean): Result<Unit> = settingsDelegate.updateOnlineStatusSuspend(online)
    fun updateOnlineStatus(online: Boolean) = settingsDelegate.updateOnlineStatus(online)
    fun updateReadReceipts(enabled: Boolean) = settingsDelegate.updateReadReceipts(enabled)
    fun updateTypingIndicators(enabled: Boolean) = settingsDelegate.updateTypingIndicators(enabled)
    suspend fun updateDmPermissionsSuspend(perm: String): Result<Unit> = settingsDelegate.updateDmPermissionsSuspend(perm)
    fun updateDmPermissions(perm: String) = settingsDelegate.updateDmPermissions(perm)
    fun updateAskBeforeFriendRequest(enabled: Boolean) = settingsDelegate.updateAskBeforeFriendRequest(enabled)
    fun blockUser(userId: String) = settingsDelegate.blockUser(userId)
    fun unblockUser(userId: String) = settingsDelegate.unblockUser(userId)
    fun updateNotificationOption(option: String, enabled: Boolean) = settingsDelegate.updateNotificationOption(option, enabled)
    fun updateChatWallpaper(wallpaperId: String) = settingsDelegate.updateChatWallpaper(wallpaperId)
    fun updateChatTextSize(size: String) = settingsDelegate.updateChatTextSize(size)
    fun updateReduceAnimations(reduce: Boolean) = settingsDelegate.updateReduceAnimations(reduce)
    fun updateEnterKeySends(enabled: Boolean) = settingsDelegate.updateEnterKeySends(enabled)
    fun updateShowTimestamps(show: Boolean) = settingsDelegate.updateShowTimestamps(show)
    fun updateAutoDownloadImages(enabled: Boolean) = settingsDelegate.updateAutoDownloadImages(enabled)
    fun updateAutoDownloadAudio(enabled: Boolean) = settingsDelegate.updateAutoDownloadAudio(enabled)
    fun updateKeepMusicPlayingInBackground(enabled: Boolean) = settingsDelegate.updateKeepMusicPlayingInBackground(enabled)
    fun updateAllowMobileDataTranslationPacks(enabled: Boolean) = settingsDelegate.updateAllowMobileDataTranslationPacks(enabled)
    fun updateOpenSettingsOnLaunch(enabled: Boolean) = settingsDelegate.updateOpenSettingsOnLaunch(enabled)
    fun updateAllowRoomInvitations(allow: Boolean) = settingsDelegate.updateAllowRoomInvitations(allow)
    fun updateAllowIncomingCalls(allow: Boolean) = settingsDelegate.updateAllowIncomingCalls(allow)
    fun updateMuteRoomNotifications(mute: Boolean) = settingsDelegate.updateMuteRoomNotifications(mute)
    fun updateChessBoardMaterial(material: String) = settingsDelegate.updateChessBoardMaterial(material)
    fun updateChessPieceSet(pieceSet: String) = settingsDelegate.updateChessPieceSet(pieceSet)
    fun updateChessAnimationSpeed(speed: String) = settingsDelegate.updateChessAnimationSpeed(speed)
    fun updateChessSoundsEnabled(enabled: Boolean) = settingsDelegate.updateChessSoundsEnabled(enabled)
    fun updateChessHapticsEnabled(enabled: Boolean) = settingsDelegate.updateChessHapticsEnabled(enabled)
    fun updateChessHapticsIntensity(intensity: Float) = settingsDelegate.updateChessHapticsIntensity(intensity)
    fun updateChessPremoveEnabled(enabled: Boolean) = settingsDelegate.updateChessPremoveEnabled(enabled)
    fun updateChessBreakRemindersEnabled(enabled: Boolean) = settingsDelegate.updateChessBreakRemindersEnabled(enabled)
    fun updateChess960Enabled(enabled: Boolean) = settingsDelegate.updateChess960Enabled(enabled)
    fun updateChessAiLevel(level: String) = settingsDelegate.updateChessAiLevel(level)
    fun updateChessAiPersonality(personality: String) = settingsDelegate.updateChessAiPersonality(personality)
    fun updateChessClockPreset(presetId: String) = settingsDelegate.updateChessClockPreset(presetId)
    fun recordLocalChessResult(newRating: Int, won: Boolean?) = settingsDelegate.recordLocalChessResult(newRating, won)
    fun clearLocalChatCache(): Long = sessionDelegate.clearLocalChatCache()

    suspend fun activateAuthenticatedSessionSuspend(canonicalUid: String, initialUser: User? = null, firebaseUid: String? = null) =
        sessionDelegate.activateAuthenticatedSessionSuspend(canonicalUid, initialUser, firebaseUid)
    fun activateAuthenticatedSession(canonicalUid: String, initialUser: User? = null, firebaseUid: String? = null) =
        sessionDelegate.activateAuthenticatedSession(canonicalUid, initialUser, firebaseUid)
    fun setCurrentUser(user: User) = sessionDelegate.setCurrentUser(user)
    fun setAuthoritativeCurrentUser(user: User) = sessionDelegate.setAuthoritativeCurrentUser(user)
    fun setServerVerifiedUserForTesting(user: User) = sessionDelegate.setServerVerifiedUserForTesting(user)
    fun enterDebugDemoPreview(isDebugBuild: Boolean = BuildConfig.DEBUG): Result<User> = sessionDelegate.enterDebugDemoPreview(isDebugBuild)
    internal fun loadDemoFixturesForTesting(asOwnerUid: String? = null) = sessionDelegate.loadDemoFixturesForTesting(asOwnerUid)
    fun clearPreSignInPreviewSession() = sessionDelegate.clearPreSignInPreviewSession()
    fun clearSessionOnLogout() = sessionDelegate.clearSessionOnLogout()
    internal fun resetForTesting() = sessionDelegate.resetForTesting()

    suspend fun loadOwnerPreviewUsers(): Result<List<User>> = sessionDelegate.loadOwnerPreviewUsers()
    suspend fun fetchOwnerAuditLogs(limit: Int = 50): Result<List<OwnerAuditLogEntry>> = sessionDelegate.fetchOwnerAuditLogs(limit)
    suspend fun ownerTransferOwnership(targetUserId: String): Result<Unit> = sessionDelegate.ownerTransferOwnership(targetUserId)
    fun startOwnerPreviewAsUser(target: User, targetTheme: AppTheme? = null, targetBackground: ChatBackgroundPreset? = null): Result<Unit> =
        sessionDelegate.startOwnerPreviewAsUser(target, targetTheme, targetBackground)
    fun exitOwnerPreview() = sessionDelegate.exitOwnerPreview()
    fun setUsersForTesting(users: List<User>) { core._users.value = users }
    fun unlockRoleGatewayForTesting(reviewerRole: String? = null) {
        core._isRoleGatewayUnlocked.value = true
        core._safetyReviewerRole.value = reviewerRole
    }

    suspend fun clearSignedInUserLocalDataSuspend(ownerAccountId: String) = sessionDelegate.clearSignedInUserLocalDataSuspend(ownerAccountId)
    suspend fun clearOtherOwnersLocalDataSuspend(activeOwnerAccountId: String) = sessionDelegate.clearOtherOwnersLocalDataSuspend(activeOwnerAccountId)
    suspend fun wipeAllDatabaseTablesForAccountDeletionSuspend() = sessionDelegate.wipeAllDatabaseTablesForAccountDeletionSuspend()

    fun isAdminOrOwnerUnlocked(): Boolean = core.isAdminOrOwnerUnlocked()
    fun isOwnerUnlocked(): Boolean = core.isOwnerUnlocked()
    fun lockRoleGateway() { core._isRoleGatewayUnlocked.value = false; core._safetyReviewerRole.value = null }
    suspend fun verifyAndUnlockRoleGateway(@Suppress("UNUSED_PARAMETER") unusedInput: String = ""): Result<String> =
        sessionDelegate.verifyAndUnlockRoleGateway()
    fun updateUserRole(role: String) { if (role == "member") core._isRoleGatewayUnlocked.value = false }
    fun toggleOnlineStatus(userId: String) {
        core._users.value = core._users.value.map { if (it.id == userId) it.copy(online = !it.online) else it }
        if (core._currentUser.value.id == userId) core._currentUser.value = core._currentUser.value.copy(online = !core._currentUser.value.online)
    }
    fun setActiveRoom(roomId: String?) { core._activeRoomId.value = roomId; observeActiveRoomRealtime(roomId) }
    fun setActivePartner(userId: String?) {
        core._activePartnerId.value = userId
        if (userId != null) loadDirectMessagesForPartner(userId) else stopPartnerRealtime()
    }

    fun sendRoomMessage(
        roomId: String, text: String, isAudio: Boolean = false, duration: String? = null,
        isDoodle: Boolean = false, mediaUrl: String? = null, isViewOnce: Boolean = false,
        safetyCaseId: String? = null, safetyBlurred: Boolean = false, replyToId: String? = null,
        replyToSender: String? = null, replyToText: String? = null, isMusic: Boolean = false,
        musicTrack: MusicTrack? = null
    ): Boolean = roomMessagingDelegate.sendRoomMessage(
        roomId, text, isAudio, duration, isDoodle, mediaUrl, isViewOnce,
        safetyCaseId, safetyBlurred, replyToId, replyToSender, replyToText, isMusic, musicTrack
    )
    fun toggleRoomMessageReaction(roomId: String, messageId: String, emoji: String, userName: String): Boolean =
        roomMessagingDelegate.toggleRoomMessageReaction(roomId, messageId, emoji, userName, currentReactionLimit())
    fun updateRoomReactionPolicy(roomId: String, reactionsEnabled: Boolean, allowedEmojis: List<String>?): Boolean =
        roomMessagingDelegate.updateRoomReactionPolicy(roomId, reactionsEnabled, allowedEmojis)
    fun deleteRoomMessage(roomId: String, messageId: String): Boolean = roomMessagingDelegate.deleteRoomMessage(roomId, messageId)
    fun lockRoom(roomId: String): Boolean = roomMessagingDelegate.lockRoom(roomId)
    fun unlockRoom(roomId: String): Boolean = roomMessagingDelegate.unlockRoom(roomId)
    fun openRoom(roomId: String) = roomMessagingDelegate.openRoom(roomId)
    fun closeRoom(roomId: String) = roomMessagingDelegate.closeRoom(roomId)
    fun cleanupRoomMessages(roomId: String) = roomMessagingDelegate.cleanupRoomMessages(roomId)
    fun kickUserFromRoom(roomId: String, userName: String) = roomMessagingDelegate.kickUserFromRoom(roomId, userName)

    fun sendDM(
        recipientId: String, text: String, isViewOnce: Boolean = false, isDoodle: Boolean = false,
        mediaUrl: String? = null, isAudio: Boolean = false, audioDuration: String? = null,
        audioWaveform: List<Float> = emptyList(), challengeData: GameChallengeData? = null,
        isSticker: Boolean = false, isGif: Boolean = false, stickerPackId: String? = null,
        isForwarded: Boolean = false, forwardedFrom: String? = null, replyToId: String? = null,
        replyToSender: String? = null, replyToText: String? = null, safetyCaseId: String? = null,
        safetyBlurred: Boolean = false, isMusic: Boolean = false, musicTrack: MusicTrack? = null
    ): Pair<Boolean, String?> = dmMessagingDelegate.sendDM(
        recipientId, text, isViewOnce, isDoodle, mediaUrl, isAudio, audioDuration, audioWaveform,
        challengeData, isSticker, isGif, stickerPackId, isForwarded, forwardedFrom,
        replyToId, replyToSender, replyToText, safetyCaseId, safetyBlurred, isMusic, musicTrack
    )
    fun recordFailedDM(
        recipientId: String, text: String, isViewOnce: Boolean = false, isDoodle: Boolean = false,
        mediaUrl: String? = null, isAudio: Boolean = false, audioDuration: String? = null,
        audioWaveform: List<Float> = emptyList(), challengeData: GameChallengeData? = null,
        isSticker: Boolean = false, isGif: Boolean = false, stickerPackId: String? = null,
        isForwarded: Boolean = false, forwardedFrom: String? = null, replyToId: String? = null,
        replyToSender: String? = null, replyToText: String? = null, safetyCaseId: String? = null,
        safetyBlurred: Boolean = false, isMusic: Boolean = false, musicTrack: MusicTrack? = null
    ): ChatMessage = dmMessagingDelegate.recordFailedDM(
        recipientId, text, isViewOnce, isDoodle, mediaUrl, isAudio, audioDuration, audioWaveform,
        challengeData, isSticker, isGif, stickerPackId, isForwarded, forwardedFrom,
        replyToId, replyToSender, replyToText, safetyCaseId, safetyBlurred, isMusic, musicTrack
    )
    fun retryFailedDM(recipientId: String, failedMsgId: String): Pair<Boolean, String?> =
        dmMessagingDelegate.retryFailedDM(recipientId, failedMsgId)
    fun updateDMStatus(recipientId: String, msgId: String, status: String) =
        dmMessagingDelegate.updateDMStatus(recipientId, msgId, status)
    fun restoreDMMessage(recipientId: String, msg: ChatMessage, index: Int = Int.MAX_VALUE) =
        dmMessagingDelegate.restoreDMMessage(recipientId, msg, index)
    fun recordFailedRoomMessage(
        roomId: String, text: String, isDoodle: Boolean = false, mediaUrl: String? = null,
        isAudio: Boolean = false, audioDuration: String? = null, audioWaveform: List<Float> = emptyList(),
        isViewOnce: Boolean = false, replyToId: String? = null, replyToSender: String? = null, replyToText: String? = null
    ): ChatMessage? = roomMessagingDelegate.recordFailedRoomMessage(
        roomId, text, isDoodle, mediaUrl, isAudio, audioDuration, audioWaveform, isViewOnce, replyToId, replyToSender, replyToText
    )
    fun retryFailedRoomMessage(roomId: String, failedMsgId: String): Boolean =
        roomMessagingDelegate.retryFailedRoomMessage(roomId, failedMsgId)
    suspend fun retryFailedDMWithUpload(context: Context, recipientId: String, failedMsgId: String): Pair<Boolean, String?> =
        dmMessagingDelegate.retryFailedDMWithUpload(context, recipientId, failedMsgId)
    suspend fun retryFailedRoomMessageWithUpload(context: Context, roomId: String, failedMsgId: String): Pair<Boolean, String?> =
        roomMessagingDelegate.retryFailedRoomMessageWithUpload(context, roomId, failedMsgId)
    fun restoreRoomMessage(roomId: String, msg: ChatMessage, index: Int = Int.MAX_VALUE) =
        roomMessagingDelegate.restoreRoomMessage(roomId, msg, index)
    fun forwardMessage(targetRecipientId: String, originalMessage: ChatMessage): Pair<Boolean, String?> =
        dmMessagingDelegate.forwardMessage(targetRecipientId, originalMessage)
    fun openViewOnce(recipientId: String, msgId: String) = dmMessagingDelegate.openViewOnce(recipientId, msgId)

    suspend fun refreshCrewSuspend(): Result<List<User>> = socialDelegate.refreshCrewSuspend()
    fun refreshCrew() { core.sessionIoScope.launch { refreshCrewSuspend() } }
    suspend fun acceptRequestSuspend(userId: String): Result<Unit> = socialDelegate.acceptRequestSuspend(userId)
    fun acceptRequest(userId: String) { core.sessionIoScope.launch { acceptRequestSuspend(userId) } }
    suspend fun declineRequestSuspend(userId: String): Result<Unit> = socialDelegate.declineRequestSuspend(userId)
    fun declineRequest(userId: String) { core.sessionIoScope.launch { declineRequestSuspend(userId) } }
    suspend fun cancelFriendRequestSuspend(userId: String): Result<Unit> = socialDelegate.cancelFriendRequestSuspend(userId)
    internal fun applyRealtimeFriendshipEvent(
        partnerId: String, requesterId: String, status: String, expectedOwner: String? = resolveCanonicalAccountId()
    ) = socialDelegate.applyRealtimeFriendshipEvent(partnerId, requesterId, status, expectedOwner)

    fun deleteVaultEntry(vaultId: String) = safetyDelegate.deleteVaultEntry(vaultId)
    fun clearVault() = safetyDelegate.clearVault()
    fun addReactionToDM(recipientId: String, msgId: String, emoji: String) = dmActionsDelegate.addReactionToDM(recipientId, msgId, emoji)
    fun currentReactionLimit(): Int = dmActionsDelegate.currentReactionLimit()
    fun premiumReactionLimit(): Int = dmActionsDelegate.premiumReactionLimit()
    fun canAddReactionEmoji(msg: ChatMessage, emoji: String): Boolean = true
    fun toggleReactionOnDM(recipientId: String, msgId: String, emoji: String): Boolean = dmActionsDelegate.toggleReactionOnDM(recipientId, msgId, emoji)
    fun restrictUser(partnerId: String) = dmActionsDelegate.restrictUser(partnerId)
    fun unrestrictUser(partnerId: String) = dmActionsDelegate.unrestrictUser(partnerId)
    fun isUserRestricted(partnerId: String): Boolean = core._restrictedPartnerIds.value.contains(partnerId)
    fun muteConversationForDuration(partnerId: String, durationMillis: Long?) = dmActionsDelegate.muteConversationForDuration(partnerId, durationMillis)
    fun setChatNickname(partnerId: String, forMe: Boolean, nickname: String?) = dmActionsDelegate.setChatNickname(partnerId, forMe, nickname)
    fun setChatTheme(partnerId: String, themeId: String) = dmActionsDelegate.setChatTheme(partnerId, themeId)
    fun setChatWallpaper(partnerId: String, wallpaperId: String) = dmActionsDelegate.setChatWallpaper(partnerId, wallpaperId)
    fun setDisappearingSeconds(partnerId: String, seconds: Int?) = dmActionsDelegate.setDisappearingSeconds(partnerId, seconds)
    fun markPartnerReactionSeen(partnerId: String) = dmActionsDelegate.markPartnerReactionSeen(partnerId)
    fun markPartnerHasUnseenReaction(partnerId: String) = dmActionsDelegate.markPartnerHasUnseenReaction(partnerId)
    fun deleteDM(recipientId: String, msgId: String) = dmActionsDelegate.deleteDM(recipientId, msgId)
    fun updateDMText(recipientId: String, msgId: String, newText: String) = dmActionsDelegate.updateDMText(recipientId, msgId, newText)
    fun clearDMs(recipientId: String) = dmActionsDelegate.clearDMs(recipientId)
    fun archiveConversation(partnerId: String) = dmActionsDelegate.archiveConversation(partnerId)
    fun unarchiveConversation(partnerId: String) = dmActionsDelegate.unarchiveConversation(partnerId)
    fun isConversationArchived(partnerId: String): Boolean = core._archivedPartnerIds.value.contains(partnerId)
    fun deleteConversation(partnerId: String): List<ChatMessage> = dmActionsDelegate.deleteConversation(partnerId)
    fun currentPinnedChatsLimit(): Int = dmActionsDelegate.currentPinnedChatsLimit()
    fun premiumPinnedChatsLimit(): Int = dmActionsDelegate.premiumPinnedChatsLimit()
    fun canPinMoreConversations(partnerId: String): Boolean =
        core._pinnedPartnerIds.value.contains(partnerId) || core._pinnedPartnerIds.value.size < currentPinnedChatsLimit()
    fun togglePinConversation(partnerId: String): Boolean = dmActionsDelegate.togglePinConversation(partnerId)
    fun pinConversation(partnerId: String) = dmActionsDelegate.pinConversation(partnerId)
    fun unpinConversation(partnerId: String) = dmActionsDelegate.unpinConversation(partnerId)
    fun isConversationPinned(partnerId: String): Boolean = core._pinnedPartnerIds.value.contains(partnerId)
    fun toggleMuteConversation(partnerId: String): Boolean = dmActionsDelegate.toggleMuteConversation(partnerId)
    fun muteConversation(partnerId: String) = dmActionsDelegate.muteConversation(partnerId)
    fun unmuteConversation(partnerId: String) = dmActionsDelegate.unmuteConversation(partnerId)
    fun isConversationMuted(partnerId: String): Boolean = dmActionsDelegate.isConversationMuted(partnerId)
    fun togglePinMessage(conversationId: String, messageId: String): Boolean = dmActionsDelegate.togglePinMessage(conversationId, messageId)
    fun isMessagePinned(conversationId: String, messageId: String): Boolean = core._pinnedMessageIds.value[conversationId]?.contains(messageId) == true
    fun toggleBookmarkMessage(conversationId: String, messageId: String): Boolean = dmActionsDelegate.toggleBookmarkMessage(conversationId, messageId)
    fun isMessageBookmarked(conversationId: String, messageId: String): Boolean = core._bookmarkedMessageIds.value[conversationId]?.contains(messageId) == true
    fun setParticipantTyping(partnerId: String, isTyping: Boolean) = dmActionsDelegate.setParticipantTyping(partnerId, isTyping)
    fun isParticipantTyping(partnerId: String): Boolean = core._typingParticipants.value[partnerId] == true
    fun setUserTyping(recipientId: String, isTyping: Boolean) = dmActionsDelegate.setUserTyping(recipientId, isTyping)
    fun isUserTypingTo(recipientId: String): Boolean = core._userTypingStates.value[recipientId] == true
    fun triggerSimulatedTyping(partnerId: String, durationMs: Long = 2500L, responseText: String? = null) =
        dmActionsDelegate.triggerSimulatedTyping(partnerId, durationMs, responseText) { convId, msg -> cacheIncomingMessageSuspend(convId, msg) }
    fun restoreConversation(partnerId: String, messages: List<ChatMessage>) = dmActionsDelegate.restoreConversation(partnerId, messages)

    fun toggleLikeUser(userId: String): Boolean = socialDelegate.toggleLikeUser(userId)
    suspend fun sendFriendRequestSuspend(userId: String, confirmedByUser: Boolean = true): Result<String> =
        socialDelegate.sendFriendRequestSuspend(userId, confirmedByUser)
    fun sendFriendRequest(userId: String, confirmedByUser: Boolean = true) =
        socialDelegate.sendFriendRequest(userId, confirmedByUser)
    fun setIncomingPendingRequesterForTesting(partnerId: String, requesterId: String) {
        core._friendRequesterIds.update { it + (partnerId to requesterId) }
    }
    fun updateCurrentUserProfile(
        name: String, handle: String, bio: String, gender: String, age: Int,
        country: String, countryCode: String, photos: List<String>, bannerUrl: String, audioPreviewTitle: String
    ) = socialDelegate.updateCurrentUserProfile(name, handle, bio, gender, age, country, countryCode, photos, bannerUrl, audioPreviewTitle)
    fun sendVirtualGift(recipientId: String, giftName: String, giftEmoji: String): Boolean =
        socialDelegate.sendVirtualGift(recipientId, giftName, giftEmoji)

    fun submitVerificationRequest(userId: String, photoUrl: String, autoConfirm: Boolean = false): Boolean =
        safetyDelegate.submitVerificationRequest(userId, photoUrl, autoConfirm)
    fun syncCurrentUserVerificationFromStatus(isVerified: Boolean, verificationStatus: String) =
        safetyDelegate.syncCurrentUserVerificationFromStatus(isVerified, verificationStatus)
    fun adminSetVerification(adminUserId: String, targetUserId: String, approve: Boolean): Boolean =
        safetyDelegate.adminSetVerification(adminUserId, targetUserId, approve)

    fun resolveDataConflict(driveBackup: DriveBackupPayload): MergeResult = safetyDelegate.resolveDataConflict(driveBackup)
    fun restoreFromDriveBackup(driveBackup: DriveBackupPayload): MergeResult = safetyDelegate.restoreFromDriveBackup(driveBackup)
    fun createBackupPayload(): DriveBackupPayload = safetyDelegate.createBackupPayload()
    suspend fun backupToDriveResult(context: Context): Result<DriveFileMetadata> = safetyDelegate.backupToDriveResult(context)
    suspend fun backupToDriveSilent(context: Context): DriveBackupPayload = safetyDelegate.backupToDriveSilent(context)
    suspend fun restoreChatHistoryFromDriveResult(context: Context): Result<MergeResult?> = safetyDelegate.restoreChatHistoryFromDriveResult(context)
    suspend fun restoreChatHistoryFromDrive(context: Context): MergeResult? = safetyDelegate.restoreChatHistoryFromDrive(context)
    fun submitSafetyReport(targetUser: String, reason: String): Boolean = safetyDelegate.submitSafetyReport(targetUser, reason)
    suspend fun uploadChatImageWithSafetyIntake(
        context: Context, localPathOrUri: String, sourceKind: String,
        partnerId: String? = null, roomId: String? = null, isDoodle: Boolean = false
    ): Result<ImageIntakeResult> = safetyDelegate.uploadChatImageWithSafetyIntake(context, localPathOrUri, sourceKind, partnerId, roomId, isDoodle)
    suspend fun uploadChatVideoFile(localFilePath: String): Result<String> = safetyDelegate.uploadChatVideoFile(localFilePath)
    suspend fun uploadChatAudioFile(localFilePath: String): Result<String> = safetyDelegate.uploadChatAudioFile(localFilePath)
    suspend fun submitSafetyVaultReport(
        subjectUserId: String?, subjectIdentifier: String = "", reasonCode: String,
        itemKind: String = "text", itemRef: String = "", itemText: String = "",
        contextKind: String = "profile", messageId: String? = null, partnerId: String? = null, roomId: String? = null
    ): Result<String> = safetyDelegate.submitSafetyVaultReport(
        subjectUserId, subjectIdentifier, reasonCode, itemKind, itemRef, itemText, contextKind, messageId, partnerId, roomId
    )
    fun shouldUseServerDiscovery(): Boolean =
        core._sessionMode.value == SessionMode.AUTHENTICATED && SupabaseConfig.isConfigured && !core._isPreSignInPreviewSession.value && !core.isLocalFixtureActive
    fun submitDiagnosticReport(description: String): String? = safetyDelegate.submitDiagnosticReport(description)
    fun updateQuickReactionEmoji(emoji: String) = settingsDelegate.updateQuickReactionEmoji(emoji)
    fun updateReactionNotificationScope(scope: String) = settingsDelegate.updateReactionNotificationScope(scope)
    fun updateHideReactionPreview(hide: Boolean) = settingsDelegate.updateHideReactionPreview(hide)
}

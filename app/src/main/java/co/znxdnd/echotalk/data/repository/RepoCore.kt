package co.znxdnd.echotalk.data.repository

import co.znxdnd.echotalk.core.cache.MessageWindow
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.ChatSettingsSnapshot
import co.znxdnd.echotalk.data.local.ChatSettingsStore
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.local.SettingsDataStore
import co.znxdnd.echotalk.data.model.AdminVaultEntry
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.ChatRoom
import co.znxdnd.echotalk.data.model.FriendRequestCardItem
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal class RepoCore {

    val _sessionMode = MutableStateFlow(SessionMode.SIGNED_OUT)
    val _canonicalAccountId = MutableStateFlow<String?>(null)
    val _firebaseAccountUid = MutableStateFlow<String?>(null)
    val _users = MutableStateFlow<List<User>>(emptyList())
    val _crewLoadState = MutableStateFlow(CrewLoadState.IDLE)
    val _crewLoadError = MutableStateFlow<String?>(null)
    val _currentUser = MutableStateFlow(User(id = "", name = "", handle = "", role = "member"))
    val _isRoleGatewayUnlocked = MutableStateFlow(false)
    val _safetyReviewerRole = MutableStateFlow<String?>(null)
    val _isPreSignInPreviewSession = MutableStateFlow(false)
    val _rooms = MutableStateFlow<List<ChatRoom>>(emptyList())
    val _activeRoomId = MutableStateFlow<String?>(null)
    val _dms = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    val _activePartnerId = MutableStateFlow<String?>(null)
    val _archivedPartnerIds = MutableStateFlow<Set<String>>(emptySet())
    val _pinnedPartnerIds = MutableStateFlow<Set<String>>(emptySet())
    val _mutedPartnerIds = MutableStateFlow<Set<String>>(emptySet())
    val _pinnedMessageIds = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val _bookmarkedMessageIds = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val _typingParticipants = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val _userTypingStates = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val _inFlightFriendRequestIds = MutableStateFlow<Set<String>>(emptySet())
    val _declinedRequestPartnerIds = MutableStateFlow<Set<String>>(emptySet())
    val _canceledRequestPartnerIds = MutableStateFlow<Set<String>>(emptySet())
    val _friendRequesterIds = MutableStateFlow<Map<String, String>>(emptyMap())
    val _friendRequestTimestamps = MutableStateFlow<Map<String, Long>>(emptyMap())
    val _requestHistorySnapshots = MutableStateFlow<Map<String, FriendRequestCardItem>>(emptyMap())
    val _privacySyncError = MutableStateFlow<String?>(null)
    val _adminVault = MutableStateFlow<List<AdminVaultEntry>>(emptyList())
    val _theme = MutableStateFlow(AppTheme.BLACK)
    val _chatUploadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val _isOffline = MutableStateFlow(false)
    val _pendingSyncQueue = MutableStateFlow<List<PendingSyncItem>>(emptyList())
    val _sysSecVaultQueue = MutableStateFlow<List<AdminVaultEntry>>(emptyList())
    val _chatBackground = MutableStateFlow(ChatBackgroundPreset.DEFAULT)
    val _fcmToken = MutableStateFlow<String?>(null)
    val _lastDriveBackupStatus = MutableStateFlow("Not backed up to Google Drive yet")
    val _ownerPreviewSession = MutableStateFlow<OwnerPreviewSession?>(null)
    val _firstMessageSentSignal = MutableStateFlow(0)
    val _previewReadOnlyNotice = MutableStateFlow<String?>(null)
    val _scrollToTopEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val _dmHasMore = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val _isHydratingRemote = MutableStateFlow(false)
    val _settings = MutableStateFlow(EchoSettings())
    val _lastReactionNotice = MutableStateFlow<String?>(null)
    val _restrictedPartnerIds = MutableStateFlow<Set<String>>(emptySet())
    val _mutedUntilMillis = MutableStateFlow<Map<String, Long>>(emptyMap())
    val _dmNicknames = MutableStateFlow<Map<String, Pair<String?, String?>>>(emptyMap())
    val _dmChatThemes = MutableStateFlow<Map<String, String>>(emptyMap())
    val _dmChatWallpapers = MutableStateFlow<Map<String, String>>(emptyMap())
    val _dmDisappearingSeconds = MutableStateFlow<Map<String, Int>>(emptyMap())
    val _unseenReactionPartners = MutableStateFlow<Set<String>>(emptySet())

    val friendMutationLock = Any()
    val activeFriendMutations = mutableSetOf<String>()
    val dmOldestCursor = ConcurrentHashMap<String, String>()
    val seenRealtimePresenceUsers: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())
    val partnerConversationIds = ConcurrentHashMap<String, String>()
    val scrollPositions = ConcurrentHashMap<String, Pair<Int, Int>>()
    val lastReadMessageIds = ConcurrentHashMap<String, String>()
    val recentSubmissionTimestamps = ConcurrentHashMap<String, Long>()

    @Volatile var _preferencesLastUpdatedIso: String = "2026-01-01T00:00:00.000Z"
    @Volatile var sessionJob: CompletableJob = SupervisorJob()
    @Volatile var sessionIoScope: CoroutineScope = CoroutineScope(
        sessionJob + AppDispatchers.io + ResilienceGuardian.safeScopeExceptionHandler("EchoTalkRepoSessionIO")
    )
    @Volatile var settingsDataStore: SettingsDataStore? = null
    @Volatile var chatSettingsStore: ChatSettingsStore? = null
    @Volatile var settingsObserverJob: Job? = null
    @Volatile var isLocalFixtureTestSession: Boolean = false
    val isLocalFixtureActive: Boolean
        get() = isLocalFixtureTestSession || (EchoTalkRepository.getInstanceOrNull()?.isLocalFixtureTestSession == true)
    @Volatile var offlineQueueManager: OfflineQueueManager? = null
    @Volatile var roomDatabase: AppRoomDatabase? = null

    val repositoryScope = CoroutineScope(
        SupervisorJob() + AppDispatchers.main + ResilienceGuardian.safeScopeExceptionHandler("EchoTalkRepoMain")
    )
    val ioScope = CoroutineScope(
        SupervisorJob() + AppDispatchers.io + ResilienceGuardian.safeScopeExceptionHandler("EchoTalkRepoIO")
    )

    val supabaseRepo: SupabaseSocialRepository
        get() = SupabaseSocialRepository.getInstance()

    private val sensitiveKeywords = listOf(
        "leak", "exploit", "unreleased", "malware", "bypass",
        "hack", "token", "secret", "backdoor", "quarantine"
    )

    private val timeFormatLocal: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("h:mm a", Locale.getDefault())
    }

    fun now(): String = (timeFormatLocal.get() ?: SimpleDateFormat("h:mm a", Locale.getDefault())).format(Date())

    fun resetSessionScope() {
        sessionJob.cancel()
        val next = SupervisorJob()
        sessionJob = next
        sessionIoScope = CoroutineScope(
            next + AppDispatchers.io + ResilienceGuardian.safeScopeExceptionHandler("EchoTalkRepoSessionIO")
        )
    }

    fun resolveCanonicalAccountId(): String? {
        if (_sessionMode.value != SessionMode.AUTHENTICATED) return null
        val supaUid = supabaseRepo.currentUid()?.takeIf { it.isNotBlank() }
        val stored = _canonicalAccountId.value?.takeIf { it.isNotBlank() }
        val userUid = _currentUser.value.id.takeIf { it.isNotBlank() }
        return supaUid ?: stored ?: userUid
    }

    fun isCloudSyncActive(): Boolean =
        _sessionMode.value == SessionMode.AUTHENTICATED &&
            SupabaseConfig.isConfigured &&
            !_isPreSignInPreviewSession.value &&
            _ownerPreviewSession.value == null &&
            !isLocalFixtureActive

    fun guardWritable(actionLabel: String = "Action"): Boolean {
        if (_ownerPreviewSession.value != null) {
            _previewReadOnlyNotice.value = "$actionLabel is disabled in preview mode"
            return false
        }
        return true
    }

    fun isAdminOrOwnerUnlocked(): Boolean {
        if (_sessionMode.value != SessionMode.AUTHENTICATED || _isPreSignInPreviewSession.value) {
            return false
        }
        val role = _currentUser.value.role
        return _isRoleGatewayUnlocked.value && (role == "owner" || role == "admin")
    }

    fun isOwnerUnlocked(): Boolean {
        if (_sessionMode.value != SessionMode.AUTHENTICATED || _isPreSignInPreviewSession.value) {
            return false
        }
        return _isRoleGatewayUnlocked.value && _currentUser.value.role == "owner"
    }

    fun scanContentSafety(content: String): Boolean {
        val lower = content.lowercase()
        return sensitiveKeywords.any { lower.contains(it) }
    }

    fun tryAcquireFriendMutation(userId: String): Boolean {
        if (userId.isBlank()) return false
        return synchronized(friendMutationLock) {
            if (activeFriendMutations.contains(userId)) {
                false
            } else {
                activeFriendMutations.add(userId)
                _inFlightFriendRequestIds.value = activeFriendMutations.toSet()
                true
            }
        }
    }

    fun releaseFriendMutation(userId: String) {
        synchronized(friendMutationLock) {
            activeFriendMutations.remove(userId)
            _inFlightFriendRequestIds.value = activeFriendMutations.toSet()
        }
    }

    fun upsertProfileWithAutoQueue(user: User, settings: EchoSettings) {
        if (!isCloudSyncActive()) return
        val ownerId = resolveCanonicalAccountId() ?: return
        sessionIoScope.launch {
            val res = supabaseRepo.upsertProfile(user, settings)
            if (res.isFailure && resolveCanonicalAccountId() == ownerId && supabaseRepo.currentUid() == ownerId) {
                offlineQueueManager?.enqueueProfileSync(user.id, user.name, ownerAccountId = ownerId)
            }
        }
    }

    fun syncPreferencesToSupabase() {
        if (!isCloudSyncActive()) return
        val ownerId = resolveCanonicalAccountId() ?: return
        val snapshot = _settings.value
        val uid = _currentUser.value.id
        sessionIoScope.launch {
            val res = supabaseRepo.syncPreferences(snapshot)
            if (res.isFailure && resolveCanonicalAccountId() == ownerId && supabaseRepo.currentUid() == ownerId) {
                offlineQueueManager?.enqueuePreferencesSync(uid, ownerAccountId = ownerId)
            }
        }
    }

    fun filterActiveUnexpiredMessages(
        messages: List<ChatMessage>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ChatMessage> = messages.filter { it.expiresAtMillis <= 0L || it.expiresAtMillis > nowMillis }

    fun pruneExpiredLocalDmsInMemory(nowMillis: Long = System.currentTimeMillis()) {
        val current = _dms.value
        var changed = false
        val pruned = current.mapValues { (_, list) ->
            val filtered = filterActiveUnexpiredMessages(list, nowMillis)
            if (filtered.size != list.size) changed = true
            filtered
        }.filterValues { it.isNotEmpty() }
        if (changed || pruned.size != current.size) {
            _dms.value = pruned
        }
    }

    fun syncCrewOnlineFirst(usersList: List<User>): List<User> = usersList.sortedByDescending { it.online }

    fun currentChatSettingsSnapshot(): ChatSettingsSnapshot = ChatSettingsSnapshot(
        restrictedPartnerIds = _restrictedPartnerIds.value,
        mutedPartnerIds = _mutedPartnerIds.value,
        mutedUntilMillis = _mutedUntilMillis.value,
        dmNicknames = _dmNicknames.value,
        dmChatThemes = _dmChatThemes.value,
        dmChatWallpapers = _dmChatWallpapers.value,
        dmDisappearingSeconds = _dmDisappearingSeconds.value,
        unseenReactionPartners = _unseenReactionPartners.value
    )

    fun pruneExpiredMutesInMemory(nowMillis: Long = System.currentTimeMillis()) {
        val currentTimed = _mutedUntilMillis.value
        if (currentTimed.isEmpty()) return
        val activeTimed = currentTimed.filterValues { until -> until == Long.MAX_VALUE || until > nowMillis }
        val expiredPartners = currentTimed.keys - activeTimed.keys
        if (expiredPartners.isEmpty()) return
        _mutedUntilMillis.value = activeTimed
        _mutedPartnerIds.value = _mutedPartnerIds.value - expiredPartners
        persistChatSettingsForActiveOwner(nowMillis)
    }

    fun persistChatSettingsForActiveOwner(nowMillis: Long = System.currentTimeMillis()) {
        val ownerId = resolveCanonicalAccountId() ?: return
        val store = chatSettingsStore ?: return
        val snapshot = currentChatSettingsSnapshot().pruneExpiredMutes(nowMillis)
        _mutedUntilMillis.value = snapshot.mutedUntilMillis
        _mutedPartnerIds.value = snapshot.mutedPartnerIds
        store.save(ownerId, snapshot, nowMillis)
    }

    fun hydrateChatSettingsForOwner(ownerId: String, nowMillis: Long = System.currentTimeMillis()) {
        if (ownerId.isBlank()) return
        val store = chatSettingsStore ?: return
        if (resolveCanonicalAccountId() != ownerId) return
        val snapshot = store.load(ownerId, nowMillis)
        _restrictedPartnerIds.value = snapshot.restrictedPartnerIds
        _mutedPartnerIds.value = snapshot.mutedPartnerIds
        _mutedUntilMillis.value = snapshot.mutedUntilMillis
        _dmNicknames.value = snapshot.dmNicknames
        _dmChatThemes.value = snapshot.dmChatThemes
        _dmChatWallpapers.value = snapshot.dmChatWallpapers
        _dmDisappearingSeconds.value = snapshot.dmDisappearingSeconds
        _unseenReactionPartners.value = snapshot.unseenReactionPartners
    }

    companion object {
        const val DM_EXPIRATION_MILLIS = 24L * 60L * 60L * 1000L

        fun matchesMessageIdentity(existing: ChatMessage, incoming: ChatMessage): Boolean {
            if (existing.id == incoming.id) return true
            val incomingClientId = incoming.clientMsgId?.takeIf { it.isNotBlank() }
            val existingClientId = existing.clientMsgId?.takeIf { it.isNotBlank() }
            if (incomingClientId != null && (existing.id == incomingClientId || existingClientId == incomingClientId)) {
                return true
            }
            if (existingClientId != null && existingClientId == incoming.id) {
                return true
            }
            return false
        }

        fun sortMessagesChronologically(messages: List<ChatMessage>): List<ChatMessage> {
            if (messages.size <= 1) return messages
            return messages.withIndex()
                .sortedWith(
                    compareBy<IndexedValue<ChatMessage>>(
                        { it.value.timestampMillis.coerceAtLeast(0L) },
                        { it.index }
                    )
                )
                .map { it.value }
        }

        fun upsertMessageInThread(thread: List<ChatMessage>, incoming: ChatMessage): List<ChatMessage> {
            var replaced = false
            val updated = thread.map { existing ->
                if (matchesMessageIdentity(existing, incoming)) {
                    replaced = true
                    incoming
                } else {
                    existing
                }
            }
            val result = if (replaced) updated else (updated + incoming)
            return MessageWindow.capLatest(sortMessagesChronologically(result.distinctBy { it.id })).visibleMessages
        }

        fun mergeRemoteAndLocalMessages(
            remoteMsgs: List<ChatMessage>,
            existingMsgs: List<ChatMessage>
        ): List<ChatMessage> {
            val merged = mutableListOf<ChatMessage>()
            remoteMsgs.forEach { remote ->
                if (merged.none { matchesMessageIdentity(it, remote) }) {
                    merged.add(remote)
                }
            }
            existingMsgs.forEach { local ->
                if (merged.none { matchesMessageIdentity(it, local) }) {
                    merged.add(local)
                }
            }
            return sortMessagesChronologically(merged.distinctBy { it.id })
        }
    }
}

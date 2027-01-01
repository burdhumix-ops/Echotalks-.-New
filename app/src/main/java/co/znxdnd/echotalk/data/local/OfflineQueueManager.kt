package co.znxdnd.echotalk.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.data.local.dao.PendingQueueDao
import co.znxdnd.echotalk.data.local.entity.PendingQueueEntity
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.GameChallengeData
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ErrorCategory
import co.znxdnd.echotalk.utils.ErrorRecoveryManager
import co.znxdnd.echotalk.utils.ResilienceGuardian
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

@Serializable
data class QueuedMessageMetadata(
    val audioWaveform: List<Float> = emptyList(),
    val isChallenge: Boolean = false,
    val challengeGameId: String? = null,
    val challengeGameTitle: String? = null,
    val challengeChallenger: String? = null,
    val challengeOpponent: String? = null,
    val challengeStatus: String? = null,
    val challengeId: String? = null,
    val challengeCode: String? = null,
    val challengeTimeControl: String? = null,
    val challengePreferredColor: String? = null,
    val challengeExpiresAtMs: Long = 0L,
    val challengeKind: String? = null,
    val isSticker: Boolean = false,
    val isGif: Boolean = false,
    val stickerPackId: String? = null,
    val isForwarded: Boolean = false,
    val forwardedFrom: String? = null,
    val replyToId: String? = null,
    val replyToSender: String? = null,
    val replyToText: String? = null,
    val safetyCaseId: String? = null,
    val safetyBlurred: Boolean = false
)

@Serializable
data class QueuedDmReactionPayload(
    val added: Boolean = true,
    val reactions: Map<String, Int>? = null
)

/**
 * OfflineQueueManager: Persists outgoing DMs, room messages, profile updates, and preference syncs
 * in Room partitioned by owning account UID, claiming batches atomically and deleting tasks only
 * after confirmed server acceptance.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineQueueManager private constructor(
    private val context: Context,
    private val dao: PendingQueueDao,
    private val isTestHarness: Boolean = false,
    private val activeOwnerProvider: () -> String? = {
        EchoTalkRepository.getInstance().resolveCanonicalAccountId()
    },
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val testDispatcher: (suspend (PendingQueueEntity) -> Result<ChatMessage?>)? = null
) {
    companion object {
        private const val TAG = "OfflineQueueManager"
        const val MAX_RETRY_ATTEMPTS = 8
        const val STALE_CLAIM_TIMEOUT_MS = 60_000L
        const val DEFAULT_CLAIM_BATCH_SIZE = 20
        const val TASK_MESSAGE = "MESSAGE"
        const val TASK_ROOM_MESSAGE = "ROOM_MESSAGE"
        const val TASK_PROFILE_UPSERT = "PROFILE_UPSERT"
        const val TASK_PREFERENCES_SYNC = "PREFERENCES_SYNC"
        const val TASK_FRIENDSHIP_RESPONSE = "FRIENDSHIP_RESPONSE"
        const val TASK_DM_REACTION = "DM_REACTION"

        @Volatile
        private var instance: OfflineQueueManager? = null

        fun getInstance(context: Context): OfflineQueueManager {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val db = AppRoomDatabase.getInstance(context)
                    OfflineQueueManager(context.applicationContext, db.pendingQueueDao(), isTestHarness = false).also {
                        instance = it
                    }
                }
            }
        }

        fun resetForTesting() {
            synchronized(this) {
                instance?.unregisterNetworkCallback()
                instance?.cancelScheduledRetry()
                instance?.scope?.coroutineContext?.get(Job)?.cancelChildren()
                instance = null
            }
        }

        fun createForTesting(
            context: Context,
            dao: PendingQueueDao,
            activeOwnerProvider: () -> String? = {
                EchoTalkRepository.getInstance().resolveCanonicalAccountId() ?: "test-owner-default"
            },
            nowProvider: () -> Long = { System.currentTimeMillis() },
            dispatcher: (suspend (PendingQueueEntity) -> Result<ChatMessage?>)? = null
        ): OfflineQueueManager {
            return OfflineQueueManager(
                context = context,
                dao = dao,
                isTestHarness = true,
                activeOwnerProvider = activeOwnerProvider,
                nowProvider = nowProvider,
                testDispatcher = dispatcher
            )
        }

        internal fun encodeMessageMetadata(message: ChatMessage): String {
            val payload = QueuedMessageMetadata(
                audioWaveform = message.audioWaveform,
                isChallenge = message.isChallenge || message.challengeData != null,
                challengeGameId = message.challengeData?.gameId,
                challengeGameTitle = message.challengeData?.gameTitle,
                challengeChallenger = message.challengeData?.challenger,
                challengeOpponent = message.challengeData?.opponent,
                challengeStatus = message.challengeData?.status,
                challengeId = message.challengeData?.challengeId,
                challengeCode = message.challengeData?.challengeCode,
                challengeTimeControl = message.challengeData?.timeControlLabel,
                challengePreferredColor = message.challengeData?.preferredColor,
                challengeExpiresAtMs = message.challengeData?.expiresAtMs ?: 0L,
                challengeKind = message.challengeData?.kind,
                isSticker = message.isSticker,
                isGif = message.isGif,
                stickerPackId = message.stickerPackId,
                isForwarded = message.isForwarded,
                forwardedFrom = message.forwardedFrom,
                replyToId = message.replyToId,
                replyToSender = message.replyToSender,
                replyToText = message.replyToText,
                safetyCaseId = message.safetyCaseId,
                safetyBlurred = message.safetyBlurred
            )
            return runCatching {
                SupabaseClientProvider.json.encodeToString(QueuedMessageMetadata.serializer(), payload)
            }.getOrDefault("")
        }

        internal fun decodeMessageMetadata(payloadJson: String): QueuedMessageMetadata? {
            if (payloadJson.isBlank()) return null
            return runCatching {
                SupabaseClientProvider.json.decodeFromString(QueuedMessageMetadata.serializer(), payloadJson)
            }.getOrNull()
        }

        internal fun encodeDmReactionPayload(added: Boolean, reactions: Map<String, Int>?): String {
            val payload = QueuedDmReactionPayload(added = added, reactions = reactions)
            return runCatching {
                SupabaseClientProvider.json.encodeToString(QueuedDmReactionPayload.serializer(), payload)
            }.getOrDefault(if (added) "add" else "remove")
        }

        internal fun decodeDmReactionPayload(payloadJson: String): QueuedDmReactionPayload? {
            if (payloadJson.isBlank()) return null
            if (payloadJson == "add") return QueuedDmReactionPayload(added = true, reactions = null)
            if (payloadJson == "remove") return QueuedDmReactionPayload(added = false, reactions = null)
            return runCatching {
                SupabaseClientProvider.json.decodeFromString(QueuedDmReactionPayload.serializer(), payloadJson)
            }.getOrNull()
        }

        internal fun computeBackoffDelayMs(retryCount: Int): Long {
            val exponent = retryCount.coerceIn(0, 5)
            return (1_000L * (1L shl exponent)).coerceAtMost(32_000L)
        }

        internal fun isValidAccountOwner(ownerId: String?): Boolean {
            return !ownerId.isNullOrBlank() && ownerId != AppRoomDatabase.LEGACY_UNASSIGNED_OWNER
        }
    }

    private val scope = CoroutineScope(
        SupervisorJob() + AppDispatchers.io + ResilienceGuardian.safeScopeExceptionHandler(TAG)
    )
    private val flushMutex = Mutex()
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    @Volatile
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val _isConnected = MutableStateFlow(checkInitialConnectivity())
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _isFlushing = MutableStateFlow(false)
    val isFlushing: StateFlow<Boolean> = _isFlushing.asStateFlow()

    private val _activeOwnerId = MutableStateFlow<String?>(
        activeOwnerProvider()?.takeIf { isValidAccountOwner(it) }
    )
    val activeOwnerId: StateFlow<String?> = _activeOwnerId.asStateFlow()

    private val lastReconnectFlushMs = AtomicLong(0L)
    private val retryLock = Any()
    private var retrySchedulerJob: Job? = null

    private fun cancelScheduledRetry() {
        synchronized(retryLock) {
            retrySchedulerJob?.cancel()
            retrySchedulerJob = null
        }
    }

    private fun scheduleRetryFlushIfNeeded(delayMs: Long) {
        if (isTestHarness || !_isConnected.value || !SupabaseConfig.isConfigured) return
        val clampedDelay = delayMs.coerceIn(1_000L, 32_000L)
        synchronized(retryLock) {
            if (retrySchedulerJob?.isActive == true) return
            retrySchedulerJob = scope.launch {
                try {
                    delay(clampedDelay)
                } finally {
                    synchronized(retryLock) { retrySchedulerJob = null }
                }
                if (_isConnected.value && SupabaseConfig.isConfigured && !ResilienceGuardian.isSchemaCircuitOpen()) {
                    flushQueue()
                }
            }
        }
    }

    val pendingTasks: Flow<List<PendingQueueEntity>> = _activeOwnerId.flatMapLatest { ownerId ->
        val validOwner = ownerId?.takeIf { isValidAccountOwner(it) }
        if (validOwner == null) {
            flowOf(emptyList())
        } else {
            dao.getPendingForOwnerFlow(validOwner)
        }
    }.distinctUntilChanged().catch { err ->
        Log.w(TAG, "Pending queue observation fallback: ${err.message}")
        emit(emptyList())
    }

    init {
        if (!isTestHarness) {
            registerNetworkCallback()
        }
    }

    fun setActiveOwner(ownerAccountId: String?) {
        _activeOwnerId.value = ownerAccountId?.takeIf { isValidAccountOwner(it) }
    }

    private fun resolveActiveOwnerId(): String? {
        val provided = activeOwnerProvider()?.takeIf { isValidAccountOwner(it) }
        if (provided != _activeOwnerId.value) {
            _activeOwnerId.value = provided
        }
        return provided
    }

    private fun checkInitialConnectivity(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNetwork = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(activeNetwork)
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        } catch (_: Throwable) {
            true
        }
    }

    private fun registerNetworkCallback() {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    Log.i(TAG, "Network connection restored. Auto-healing realtime and pending queue...")
                    _isConnected.value = true
                    ResilienceGuardian.onNetworkRestored()
                    val ownerId = resolveActiveOwnerId()?.takeIf { isValidAccountOwner(it) }
                    val nowMs = nowProvider()
                    val prevMs = lastReconnectFlushMs.get()
                    if (ownerId != null && SupabaseConfig.isConfigured &&
                        OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs, prevMs)
                    ) {
                        lastReconnectFlushMs.set(nowMs)
                        scope.launch {
                            dao.clearRetryDelaysForOwner(ownerId)
                            flushQueue()
                        }
                    }
                }

                override fun onLost(network: Network) {
                    Log.w(TAG, "Network connection lost. Offline queuing active.")
                    _isConnected.value = false
                    cancelScheduledRetry()
                }
            }
            networkCallback = callback
            connectivityManager?.registerNetworkCallback(request, callback)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register NetworkCallback: ${e.message}")
        }
    }

    private fun unregisterNetworkCallback() {
        val cb = networkCallback ?: return
        networkCallback = null
        runCatching {
            connectivityManager?.unregisterNetworkCallback(cb)
        }
    }

    suspend fun recoverStuckTasks(ownerAccountId: String? = resolveActiveOwnerId()): Int {
        val validOwner = ownerAccountId?.takeIf { isValidAccountOwner(it) } ?: return 0
        return try {
            val staleBefore = nowProvider() - STALE_CLAIM_TIMEOUT_MS
            dao.releaseStaleClaimsForOwner(validOwner, staleBefore)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Queue task recovery warning: ${e.message}")
            0
        }
    }

    suspend fun enqueueMessage(
        recipientId: String,
        senderName: String,
        text: String,
        isViewOnce: Boolean = false,
        isDoodle: Boolean = false,
        mediaUrl: String? = null,
        isAudio: Boolean = false,
        audioDuration: String? = null,
        clientMsgId: String = "offline-msg-${UUID.randomUUID()}",
        payloadJson: String = "",
        ownerAccountId: String? = null
    ): PendingQueueEntity {
        val resolvedOwner = (ownerAccountId ?: resolveActiveOwnerId())
            ?.takeIf { isValidAccountOwner(it) }
            ?: throw IllegalStateException("Cannot enqueue offline DM without an authenticated account owner.")

        val entity = PendingQueueEntity(
            id = clientMsgId,
            ownerAccountId = resolvedOwner,
            idempotencyKey = clientMsgId,
            taskType = TASK_MESSAGE,
            recipientId = recipientId,
            senderName = senderName,
            text = text,
            timestamp = nowProvider(),
            isViewOnce = isViewOnce,
            isDoodle = isDoodle,
            mediaUrl = mediaUrl,
            isAudio = isAudio,
            audioDuration = audioDuration,
            payloadJson = payloadJson,
            retryCount = 0,
            nextRetryAtMs = 0L,
            lastError = null,
            claimToken = null,
            claimedAtMs = 0L,
            status = PendingQueueEntity.STATUS_PENDING
        )
        dao.upsertNonProcessingTask(entity)
        if (BuildConfig.DEBUG) Log.d(TAG, "Enqueued pending DM in Room")

        if (!isTestHarness && _isConnected.value && SupabaseConfig.isConfigured && !ResilienceGuardian.isSchemaCircuitOpen()) {
            scope.launch { flushQueue() }
        }

        return entity
    }

    suspend fun enqueueDirectMessage(
        recipientId: String,
        senderName: String,
        message: ChatMessage,
        ownerAccountId: String? = null
    ): PendingQueueEntity {
        return enqueueMessage(
            recipientId = recipientId,
            senderName = senderName,
            text = message.text,
            isViewOnce = message.isViewOnce,
            isDoodle = message.isDoodle,
            mediaUrl = message.mediaUrl,
            isAudio = message.isAudio,
            audioDuration = message.audioDuration,
            clientMsgId = message.id,
            payloadJson = encodeMessageMetadata(message),
            ownerAccountId = ownerAccountId
        )
    }

    suspend fun enqueueRoomMessage(
        roomId: String,
        senderName: String,
        message: ChatMessage,
        ownerAccountId: String? = null
    ): PendingQueueEntity {
        val resolvedOwner = (ownerAccountId ?: resolveActiveOwnerId())
            ?.takeIf { isValidAccountOwner(it) }
            ?: throw IllegalStateException("Cannot enqueue offline room message without an authenticated account owner.")

        val entity = PendingQueueEntity(
            id = message.id,
            ownerAccountId = resolvedOwner,
            idempotencyKey = message.id,
            taskType = TASK_ROOM_MESSAGE,
            recipientId = roomId,
            senderName = senderName,
            text = message.text,
            timestamp = nowProvider(),
            isViewOnce = message.isViewOnce,
            isDoodle = message.isDoodle,
            mediaUrl = message.mediaUrl,
            isAudio = message.isAudio,
            audioDuration = message.audioDuration,
            payloadJson = encodeMessageMetadata(message),
            retryCount = 0,
            nextRetryAtMs = 0L,
            lastError = null,
            claimToken = null,
            claimedAtMs = 0L,
            status = PendingQueueEntity.STATUS_PENDING
        )
        dao.upsertNonProcessingTask(entity)
        if (BuildConfig.DEBUG) Log.d(TAG, "Enqueued pending room message in Room")

        if (!isTestHarness && _isConnected.value && SupabaseConfig.isConfigured && !ResilienceGuardian.isSchemaCircuitOpen()) {
            scope.launch { flushQueue() }
        }
        return entity
    }

    suspend fun enqueueProfileSync(userId: String, displayName: String, ownerAccountId: String? = userId) {
        val resolvedOwner = (ownerAccountId ?: resolveActiveOwnerId())
            ?.takeIf { isValidAccountOwner(it) } ?: return
        try {
            val taskId = "sync-profile-$resolvedOwner"
            val entity = PendingQueueEntity(
                id = taskId,
                ownerAccountId = resolvedOwner,
                idempotencyKey = taskId,
                taskType = TASK_PROFILE_UPSERT,
                recipientId = resolvedOwner,
                senderName = displayName,
                text = "profile_sync",
                timestamp = nowProvider(),
                status = PendingQueueEntity.STATUS_PENDING
            )
            dao.upsertNonProcessingTask(entity)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Could not enqueue profile sync: ${e.message}")
        }
    }

    suspend fun enqueuePreferencesSync(userId: String, ownerAccountId: String? = userId) {
        val resolvedOwner = (ownerAccountId ?: resolveActiveOwnerId())
            ?.takeIf { isValidAccountOwner(it) } ?: return
        try {
            val taskId = "sync-prefs-$resolvedOwner"
            val entity = PendingQueueEntity(
                id = taskId,
                ownerAccountId = resolvedOwner,
                idempotencyKey = taskId,
                taskType = TASK_PREFERENCES_SYNC,
                recipientId = resolvedOwner,
                senderName = "self",
                text = "preferences_sync",
                timestamp = nowProvider(),
                status = PendingQueueEntity.STATUS_PENDING
            )
            dao.upsertNonProcessingTask(entity)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Could not enqueue preferences sync: ${e.message}")
        }
    }

    suspend fun enqueueDmReaction(
        partnerId: String,
        messageId: String,
        emoji: String,
        added: Boolean,
        ownerAccountId: String? = null,
        reactionsSnapshot: Map<String, Int>? = null
    ): PendingQueueEntity {
        val resolvedOwner = (ownerAccountId ?: resolveActiveOwnerId())
            ?.takeIf { isValidAccountOwner(it) }
            ?: throw IllegalStateException("Cannot enqueue offline reaction without an authenticated account owner.")
        val taskId = "react-dm-$resolvedOwner-$messageId-${emoji.hashCode()}"
        val entity = PendingQueueEntity(
            id = taskId,
            ownerAccountId = resolvedOwner,
            idempotencyKey = taskId,
            taskType = TASK_DM_REACTION,
            recipientId = partnerId,
            senderName = messageId,
            text = emoji,
            timestamp = nowProvider(),
            payloadJson = encodeDmReactionPayload(added, reactionsSnapshot),
            status = PendingQueueEntity.STATUS_PENDING
        )
        dao.upsertNonProcessingTask(entity)
        return entity
    }

    suspend fun enqueueFriendshipResponse(
        partnerId: String,
        accept: Boolean,
        ownerAccountId: String? = null
    ): PendingQueueEntity {
        val resolvedOwner = (ownerAccountId ?: resolveActiveOwnerId())
            ?.takeIf { isValidAccountOwner(it) }
            ?: throw IllegalStateException("Cannot enqueue offline friendship response without an authenticated account owner.")

        val taskId = "offline-friendship-${resolvedOwner}-$partnerId"
        val entity = PendingQueueEntity(
            id = taskId,
            ownerAccountId = resolvedOwner,
            idempotencyKey = taskId,
            taskType = TASK_FRIENDSHIP_RESPONSE,
            recipientId = partnerId,
            senderName = "",
            text = if (accept) "accepted" else "declined",
            timestamp = nowProvider(),
            retryCount = 0,
            nextRetryAtMs = 0L,
            lastError = null,
            claimToken = null,
            claimedAtMs = 0L,
            status = PendingQueueEntity.STATUS_PENDING
        )
        dao.upsertNonProcessingTask(entity)
        if (!isTestHarness && _isConnected.value && SupabaseConfig.isConfigured && !ResilienceGuardian.isSchemaCircuitOpen()) {
            scope.launch { flushQueue() }
        }
        return entity
    }

    suspend fun getPendingFriendshipResponses(ownerAccountId: String): Map<String, Boolean> {
        return try {
            dao.getPendingForOwnerList(ownerAccountId)
                .filter { it.taskType == TASK_FRIENDSHIP_RESPONSE }
                .associate { it.recipientId to (it.text == "accepted") }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            emptyMap()
        }
    }

    internal fun buildDraftMessage(task: PendingQueueEntity): ChatMessage {
        val meta = decodeMessageMetadata(task.payloadJson)
        val challenge = if (meta != null && meta.isChallenge && !meta.challengeGameId.isNullOrBlank()) {
            GameChallengeData(
                gameId = meta.challengeGameId,
                gameTitle = meta.challengeGameTitle.orEmpty(),
                challenger = meta.challengeChallenger.orEmpty(),
                opponent = meta.challengeOpponent.orEmpty(),
                status = meta.challengeStatus ?: "pending",
                challengeId = meta.challengeId.orEmpty(),
                challengeCode = meta.challengeCode.orEmpty(),
                timeControlLabel = meta.challengeTimeControl ?: "5+0 Blitz",
                preferredColor = meta.challengePreferredColor ?: "random",
                expiresAtMs = meta.challengeExpiresAtMs,
                kind = meta.challengeKind ?: "friend"
            )
        } else null
        val decodedMusic = co.znxdnd.echotalk.data.model.MusicTrackCodec.decode(meta?.stickerPackId)
        return ChatMessage(
            id = task.idempotencyKey.ifBlank { task.id },
            sender = task.senderName,
            text = task.text,
            timestamp = OfflineQueuePolicy.formatTimestamp(task.timestamp),
            status = if (isTestHarness && testDispatcher == null) "delivered" else "sent",
            isViewOnce = task.isViewOnce,
            isDoodle = task.isDoodle,
            mediaUrl = task.mediaUrl ?: decodedMusic?.thumbnailUrl,
            isAudio = if (decodedMusic != null) false else task.isAudio,
            audioDuration = task.audioDuration ?: decodedMusic?.formattedDuration(),
            audioWaveform = meta?.audioWaveform ?: emptyList(),
            isChallenge = challenge != null,
            challengeData = challenge,
            isSticker = meta?.isSticker ?: false,
            isGif = meta?.isGif ?: false,
            stickerPackId = meta?.stickerPackId,
            isForwarded = meta?.isForwarded ?: false,
            forwardedFrom = meta?.forwardedFrom,
            replyToId = meta?.replyToId,
            replyToSender = meta?.replyToSender,
            replyToText = meta?.replyToText,
            timestampMillis = task.timestamp,
            safetyCaseId = meta?.safetyCaseId,
            safetyBlurred = meta?.safetyBlurred ?: false,
            isMusic = decodedMusic != null,
            musicTrack = decodedMusic,
            clientMsgId = task.idempotencyKey.ifBlank { task.id }
        )
    }

    suspend fun flushQueue(
        onMessageDelivered: ((String, ChatMessage) -> Unit)? = null
    ): Int = flushQueueWithCallbacks(
        onMessageDelivered = onMessageDelivered,
        onRoomMessageDelivered = null
    )

    suspend fun flushQueueWithCallbacks(
        onMessageDelivered: ((String, ChatMessage) -> Unit)? = null,
        onRoomMessageDelivered: ((String, ChatMessage) -> Unit)? = null
    ): Int {
        if (!isTestHarness && !_isConnected.value) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Offline: keeping queued items pending until connectivity returns.")
            return 0
        }
        if (!isTestHarness && !SupabaseConfig.isConfigured) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Supabase not configured: keeping queued items pending.")
            return 0
        }
        if (!isTestHarness && ResilienceGuardian.isSchemaCircuitOpen()) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Supabase schema cooldown active: keeping queued items pending.")
            return 0
        }

        val initialOwner = resolveActiveOwnerId()
        if (!isValidAccountOwner(initialOwner)) {
            if (BuildConfig.DEBUG) Log.d(TAG, "No authenticated active owner: skipping offline queue flush.")
            return 0
        }

        return flushMutex.withLock {
            val activeOwnerAtStart = resolveActiveOwnerId()?.takeIf { isValidAccountOwner(it) }
                ?: return@withLock 0

            _isFlushing.value = true
            var dispatchedCount = 0
            try {
                val nowMs = nowProvider()
                val claimToken = UUID.randomUUID().toString()
                val claimedBatch = dao.claimNextBatch(
                    ownerAccountId = activeOwnerAtStart,
                    claimToken = claimToken,
                    nowMs = nowMs,
                    staleBeforeMs = nowMs - STALE_CLAIM_TIMEOUT_MS,
                    maxRetries = MAX_RETRY_ATTEMPTS,
                    limit = DEFAULT_CLAIM_BATCH_SIZE
                )
                if (BuildConfig.DEBUG) Log.d(TAG, "Claimed ${claimedBatch.size} tasks for owner dispatch")
                val pendingSnapshot = dao.getPendingForOwnerList(activeOwnerAtStart)
                val blockedConversationKeys = mutableSetOf<String>()
                val deliveredInBatchIds = mutableSetOf<String>()

                for (task in claimedBatch) {
                    val currentOwner = resolveActiveOwnerId()
                    if (!isValidAccountOwner(currentOwner) || currentOwner != task.ownerAccountId) {
                        Log.w(
                            TAG,
                            "Ownership changed mid-flush; reverting claimed task cleanly without sending."
                        )
                        dao.revertClaimToPending(
                            id = task.id,
                            ownerAccountId = task.ownerAccountId,
                            claimToken = claimToken,
                            nextRetryAtMs = 0L,
                            lastError = "Account switched before dispatch"
                        )
                        continue
                    }

                    val isOrderedMessage = task.taskType == TASK_MESSAGE || task.taskType == TASK_ROOM_MESSAGE
                    val fifoKey = "${task.taskType}:${task.recipientId}"
                    val hasEarlierPendingInSameThread = isOrderedMessage && pendingSnapshot.any { earlier ->
                        earlier.id != task.id &&
                            !deliveredInBatchIds.contains(earlier.id) &&
                            earlier.taskType == task.taskType &&
                            earlier.recipientId == task.recipientId &&
                            (earlier.timestamp < task.timestamp || (earlier.timestamp == task.timestamp && earlier.id < task.id))
                    }
                    if (isOrderedMessage && (blockedConversationKeys.contains(fifoKey) || hasEarlierPendingInSameThread)) {
                        blockedConversationKeys.add(fifoKey)
                        dao.revertClaimToPending(
                            id = task.id,
                            ownerAccountId = task.ownerAccountId,
                            claimToken = claimToken,
                            nextRetryAtMs = 0L,
                            lastError = "Waiting for earlier message in FIFO order"
                        )
                        continue
                    }

                    val stableIdempotencyKey = task.idempotencyKey.ifBlank { task.id }
                    try {
                        when (task.taskType) {
                            TASK_PROFILE_UPSERT -> {
                                if (testDispatcher != null) {
                                    testDispatcher.invoke(task).getOrElse { err -> throw err }
                                } else if (!isTestHarness) {
                                    val repo = EchoTalkRepository.getInstance()
                                    if (repo.resolveCanonicalAccountId() != task.ownerAccountId) {
                                        dao.revertClaimToPending(
                                            id = task.id,
                                            ownerAccountId = task.ownerAccountId,
                                            claimToken = claimToken,
                                            nextRetryAtMs = 0L,
                                            lastError = "Waiting for matching account session"
                                        )
                                        continue
                                    }
                                    SupabaseSocialRepository.getInstance()
                                        .upsertProfile(repo.currentUser.value, repo.settings.value)
                                        .getOrElse { err -> throw err }
                                }
                                if (dao.confirmAcceptedAndDelete(task.id, task.ownerAccountId, claimToken)) {
                                    dispatchedCount++
                                }
                            }

                            TASK_PREFERENCES_SYNC -> {
                                if (testDispatcher != null) {
                                    testDispatcher.invoke(task).getOrElse { err -> throw err }
                                } else if (!isTestHarness) {
                                    val repo = EchoTalkRepository.getInstance()
                                    if (repo.resolveCanonicalAccountId() != task.ownerAccountId) {
                                        dao.revertClaimToPending(
                                            id = task.id,
                                            ownerAccountId = task.ownerAccountId,
                                            claimToken = claimToken,
                                            nextRetryAtMs = 0L,
                                            lastError = "Waiting for matching account session"
                                        )
                                        continue
                                    }
                                    SupabaseSocialRepository.getInstance()
                                        .syncPreferences(repo.settings.value)
                                        .getOrElse { err -> throw err }
                                }
                                if (dao.confirmAcceptedAndDelete(task.id, task.ownerAccountId, claimToken)) {
                                    dispatchedCount++
                                }
                            }

                            TASK_FRIENDSHIP_RESPONSE -> {
                                if (testDispatcher != null) {
                                    testDispatcher.invoke(task).getOrElse { err -> throw err }
                                } else {
                                    SupabaseSocialRepository.getInstance()
                                        .respondToFriendship(task.recipientId, task.text == "accepted")
                                        .getOrElse { err -> throw err }
                                }
                                if (dao.confirmAcceptedAndDelete(task.id, task.ownerAccountId, claimToken)) {
                                    dispatchedCount++
                                    if (!isTestHarness) {
                                        EchoTalkRepository.getInstance().refreshCrew()
                                    }
                                }
                            }

                            TASK_DM_REACTION -> {
                                if (testDispatcher != null) {
                                    testDispatcher.invoke(task).getOrElse { err -> throw err }
                                } else if (!isTestHarness) {
                                    val socialRepo = SupabaseSocialRepository.getInstance()
                                    if (socialRepo.currentUid() != task.ownerAccountId) {
                                        dao.revertClaimToPending(
                                            id = task.id,
                                            ownerAccountId = task.ownerAccountId,
                                            claimToken = claimToken,
                                            nextRetryAtMs = 0L,
                                            lastError = "Waiting for matching account session"
                                        )
                                        continue
                                    }
                                    val repo = EchoTalkRepository.getInstance()
                                    val inMemoryMsg = repo.dms.value[task.recipientId]?.firstOrNull { it.id == task.senderName }
                                    val roomReactions = if (inMemoryMsg == null) {
                                        runCatching {
                                            AppRoomDatabase.getInstance(context).chatMessageDao()
                                                .getMessageByIdForOwner(task.senderName, task.ownerAccountId)
                                                ?.toChatMessage()
                                                ?.reactions
                                        }.getOrNull()
                                    } else null
                                    val payloadSnapshot = decodeDmReactionPayload(task.payloadJson)?.reactions
                                    val reactionsToSend = inMemoryMsg?.reactions ?: roomReactions ?: payloadSnapshot
                                    if (reactionsToSend != null) {
                                        socialRepo
                                            .updateDirectMessageReactions(task.senderName, reactionsToSend)
                                            .getOrElse { err -> throw err }
                                    } else {
                                        Log.w(TAG, "Skipping stale offline DM reaction task ${task.id}: message missing locally and no snapshot.")
                                    }
                                }
                                if (dao.confirmAcceptedAndDelete(task.id, task.ownerAccountId, claimToken)) {
                                    dispatchedCount++
                                }
                            }

                            TASK_ROOM_MESSAGE -> {
                                val draftMessage = buildDraftMessage(task)
                                val deliveredMessage = when {
                                    testDispatcher != null ->
                                        testDispatcher.invoke(task).getOrElse { err -> throw err } ?: draftMessage
                                    isTestHarness -> draftMessage
                                    else -> {
                                        val socialRepo = SupabaseSocialRepository.getInstance()
                                        if (socialRepo.currentUid() != task.ownerAccountId) {
                                            blockedConversationKeys.add(fifoKey)
                                            dao.revertClaimToPending(
                                                id = task.id,
                                                ownerAccountId = task.ownerAccountId,
                                                claimToken = claimToken,
                                                nextRetryAtMs = 0L,
                                                lastError = "Waiting for matching account session"
                                            )
                                            continue
                                        }
                                        val readyMediaUrl = resolveQueuedRemoteMediaUrl(
                                            socialRepo = socialRepo,
                                            draftMessage = draftMessage,
                                            sourceKind = "room",
                                            partnerId = null,
                                            roomId = task.recipientId
                                        )
                                        socialRepo.sendRoomMessage(
                                            roomId = task.recipientId,
                                            clientMsgId = stableIdempotencyKey,
                                            senderName = task.senderName,
                                            text = draftMessage.text,
                                            isAudio = draftMessage.isAudio,
                                            duration = draftMessage.audioDuration,
                                            isDoodle = draftMessage.isDoodle,
                                            mediaUrl = readyMediaUrl,
                                            safetyCaseId = draftMessage.safetyCaseId,
                                            safetyBlurred = draftMessage.safetyBlurred,
                                            replyToId = draftMessage.replyToId,
                                            replyToSender = draftMessage.replyToSender,
                                            replyToText = draftMessage.replyToText,
                                            isMusic = draftMessage.isMusic,
                                            musicTrack = draftMessage.musicTrack
                                        ).getOrElse { err -> throw err }
                                    }
                                }
                                if (dao.confirmAcceptedAndDelete(task.id, task.ownerAccountId, claimToken)) {
                                    deliveredInBatchIds.add(task.id)
                                    onRoomMessageDelivered?.invoke(task.recipientId, deliveredMessage)
                                    dispatchedCount++
                                    if (BuildConfig.DEBUG) Log.d(TAG, "Synced and deleted queued room message: ${task.id}")
                                }
                            }

                            else -> {
                                val draftMessage = buildDraftMessage(task)
                                val deliveredMessage = when {
                                    testDispatcher != null ->
                                        testDispatcher.invoke(task).getOrElse { err -> throw err } ?: draftMessage
                                    isTestHarness -> draftMessage
                                    else -> {
                                        val socialRepo = SupabaseSocialRepository.getInstance()
                                        if (socialRepo.currentUid() != task.ownerAccountId) {
                                            blockedConversationKeys.add(fifoKey)
                                            dao.revertClaimToPending(
                                                id = task.id,
                                                ownerAccountId = task.ownerAccountId,
                                                claimToken = claimToken,
                                                nextRetryAtMs = 0L,
                                                lastError = "Waiting for matching account session"
                                            )
                                            continue
                                        }
                                        val readyMediaUrl = resolveQueuedRemoteMediaUrl(
                                            socialRepo = socialRepo,
                                            draftMessage = draftMessage,
                                            sourceKind = "dm",
                                            partnerId = task.recipientId,
                                            roomId = null
                                        )
                                        socialRepo.sendDirectMessage(
                                            partnerId = task.recipientId,
                                            senderName = task.senderName,
                                            message = draftMessage.copy(mediaUrl = readyMediaUrl),
                                            clientMsgId = stableIdempotencyKey
                                        ).getOrElse { err -> throw err }
                                    }
                                }
                                if (dao.confirmAcceptedAndDelete(task.id, task.ownerAccountId, claimToken)) {
                                    deliveredInBatchIds.add(task.id)
                                    onMessageDelivered?.invoke(task.recipientId, deliveredMessage)
                                    dispatchedCount++
                                    if (BuildConfig.DEBUG) Log.d(TAG, "Synced and deleted pending DM task: ${task.id}")
                                }
                            }
                        }
                    } catch (ce: CancellationException) {
                        dao.revertClaimToPending(
                            id = task.id,
                            ownerAccountId = task.ownerAccountId,
                            claimToken = claimToken,
                            nextRetryAtMs = 0L,
                            lastError = null
                        )
                        throw ce
                    } catch (e: Exception) {
                        if (isOrderedMessage) {
                            blockedConversationKeys.add(fifoKey)
                        }
                        handleTaskDispatchFailure(task, claimToken, e)
                    }
                }

                // Schedule an automatic retry if retryable items remain waiting on backoff while online.
                if (!isTestHarness && _isConnected.value && SupabaseConfig.isConfigured) {
                    val remaining = dao.getPendingForOwnerList(activeOwnerAtStart)
                    val earliestFutureRetry = remaining
                        .filter { it.status == PendingQueueEntity.STATUS_FAILED && it.retryCount < MAX_RETRY_ATTEMPTS }
                        .map { it.nextRetryAtMs - nowProvider() }
                        .filter { it > 0L }
                        .minOrNull()
                    if (earliestFutureRetry != null) {
                        scheduleRetryFlushIfNeeded(earliestFutureRetry)
                    }
                }
            } finally {
                _isFlushing.value = false
            }

            dispatchedCount
        }
    }

    private suspend fun resolveQueuedRemoteMediaUrl(
        socialRepo: SupabaseSocialRepository,
        draftMessage: ChatMessage,
        sourceKind: String,
        partnerId: String?,
        roomId: String?
    ): String? {
        val raw = draftMessage.mediaUrl ?: return null
        if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
            return raw
        }
        val normalizedPath = when {
            raw.startsWith("file://", ignoreCase = true) -> android.net.Uri.parse(raw).path ?: raw.removePrefix("file://")
            else -> raw
        }
        val localFile = File(normalizedPath)
        val isLocalRef = raw.startsWith("/") || raw.startsWith("file://", ignoreCase = true) || raw.startsWith("content://", ignoreCase = true)
        if (!isLocalRef && !localFile.exists()) return raw
        if (!raw.startsWith("content://", ignoreCase = true) && !localFile.exists()) {
            throw IllegalArgumentException("Queued media file is no longer available on device.")
        }
        return when {
            draftMessage.isAudio -> socialRepo.uploadChatAudioFile(
                if (raw.startsWith("content://", ignoreCase = true)) raw else localFile.absolutePath
            ).getOrThrow()
            MediaImportFormatting.isVideoReference(raw) -> socialRepo.uploadChatVideoFile(
                if (raw.startsWith("content://", ignoreCase = true)) raw else localFile.absolutePath
            ).getOrThrow()
            else -> {
                val res = socialRepo.uploadChatImageWithSafetyIntake(
                    context = context,
                    localPathOrUri = raw,
                    sourceKind = sourceKind,
                    partnerId = partnerId,
                    roomId = roomId,
                    isDoodle = draftMessage.isDoodle
                ).getOrThrow()
                if (res.blocked) throw IllegalStateException(res.message ?: "Delivery blocked due to safety policy.")
                res.mediaUrl
            }
        }
    }

    private suspend fun handleTaskDispatchFailure(
        task: PendingQueueEntity,
        claimToken: String,
        e: Exception
    ) {
        val category = ErrorRecoveryManager.classifyError(e)
        val errorSummary = (e.message ?: category.name).take(240)
        val now = nowProvider()

        when (category) {
            ErrorCategory.AUTHENTICATION, ErrorCategory.SCHEMA_MISSING -> {
                val nextRetries = task.retryCount + 1
                val isPermanent = nextRetries >= MAX_RETRY_ATTEMPTS
                val delayMs = OfflineQueuePolicy.computeJitteredBackoffDelayMs(task.retryCount)
                dao.finishAttemptWithFailureIfClaimed(
                    id = task.id,
                    ownerAccountId = task.ownerAccountId,
                    claimToken = claimToken,
                    nextStatus = if (isPermanent) {
                        PendingQueueEntity.STATUS_PERMANENTLY_REJECTED
                    } else {
                        PendingQueueEntity.STATUS_FAILED
                    },
                    nextRetryCount = nextRetries,
                    nextRetryAtMs = if (isPermanent) Long.MAX_VALUE else now + delayMs,
                    lastError = errorSummary
                )
                ResilienceGuardian.reportNonFatal("OfflineQueue:${task.taskType}", e)
            }

            ErrorCategory.AUTH_EXPIRED -> {
                val refreshed = if (!isTestHarness) {
                    SupabaseAuthService.getInstance(context).refreshSessionIfNeeded()
                } else false
                if (refreshed) {
                    dao.revertClaimToPending(
                        id = task.id,
                        ownerAccountId = task.ownerAccountId,
                        claimToken = claimToken,
                        nextRetryAtMs = 0L,
                        lastError = null
                    )
                } else {
                    val nextRetries = task.retryCount + 1
                    val isPermanent = nextRetries >= MAX_RETRY_ATTEMPTS
                    dao.finishAttemptWithFailureIfClaimed(
                        id = task.id,
                        ownerAccountId = task.ownerAccountId,
                        claimToken = claimToken,
                        nextStatus = if (isPermanent) {
                            PendingQueueEntity.STATUS_PERMANENTLY_REJECTED
                        } else {
                            PendingQueueEntity.STATUS_FAILED
                        },
                        nextRetryCount = nextRetries,
                        nextRetryAtMs = now + OfflineQueuePolicy.computeJitteredBackoffDelayMs(task.retryCount),
                        lastError = errorSummary
                    )
                }
                ResilienceGuardian.reportNonFatal("OfflineQueue:${task.taskType}", e)
            }

            ErrorCategory.PERMISSION, ErrorCategory.VALIDATION -> {
                Log.w(TAG, "Permanently rejected queue task ${task.id} ($category): $errorSummary")
                dao.finishAttemptWithFailureIfClaimed(
                    id = task.id,
                    ownerAccountId = task.ownerAccountId,
                    claimToken = claimToken,
                    nextStatus = PendingQueueEntity.STATUS_PERMANENTLY_REJECTED,
                    nextRetryCount = task.retryCount + 1,
                    nextRetryAtMs = Long.MAX_VALUE,
                    lastError = errorSummary
                )
            }

            ErrorCategory.NETWORK, ErrorCategory.RATE_LIMITED, ErrorCategory.STORAGE, ErrorCategory.UNKNOWN -> {
                val nextRetries = task.retryCount + 1
                val isPermanent = nextRetries >= MAX_RETRY_ATTEMPTS
                val delayMs = OfflineQueuePolicy.computeJitteredBackoffDelayMs(task.retryCount)
                val nextAt = if (isPermanent) Long.MAX_VALUE else now + delayMs
                Log.w(TAG, "Deferred queue task ${task.id} ($category), retry=$nextRetries, backoff=${delayMs}ms: $errorSummary")
                dao.finishAttemptWithFailureIfClaimed(
                    id = task.id,
                    ownerAccountId = task.ownerAccountId,
                    claimToken = claimToken,
                    nextStatus = if (isPermanent) {
                        PendingQueueEntity.STATUS_PERMANENTLY_REJECTED
                    } else {
                        PendingQueueEntity.STATUS_FAILED
                    },
                    nextRetryCount = nextRetries,
                    nextRetryAtMs = nextAt,
                    lastError = errorSummary
                )
            }
        }
    }

    suspend fun clearQueueForOwner(ownerAccountId: String? = resolveActiveOwnerId()) {
        val validOwner = ownerAccountId?.takeIf { isValidAccountOwner(it) } ?: return
        dao.clearAllForOwner(validOwner)
    }

    suspend fun clearQueue() {
        val ownerId = resolveActiveOwnerId()?.takeIf { isValidAccountOwner(it) }
        if (ownerId != null) {
            dao.clearAllForOwner(ownerId)
        }
    }

    suspend fun getPendingCount(ownerAccountId: String? = resolveActiveOwnerId()): Int {
        val validOwner = ownerAccountId?.takeIf { isValidAccountOwner(it) } ?: return 0
        return dao.getPendingForOwnerList(validOwner).size
    }

    suspend fun getRetryableCount(ownerAccountId: String? = resolveActiveOwnerId()): Int {
        val validOwner = ownerAccountId?.takeIf { isValidAccountOwner(it) } ?: return 0
        return dao.countRetryableForOwner(validOwner, MAX_RETRY_ATTEMPTS)
    }

    suspend fun getPendingTasksForOwner(ownerAccountId: String? = resolveActiveOwnerId()): List<PendingQueueEntity> {
        val validOwner = ownerAccountId?.takeIf { isValidAccountOwner(it) } ?: return emptyList()
        return dao.getPendingForOwnerList(validOwner)
    }

    fun setSimulatedConnected(connected: Boolean) {
        _isConnected.value = connected
        if (connected) {
            val ownerId = resolveActiveOwnerId()?.takeIf { isValidAccountOwner(it) }
            if (ownerId != null) {
                scope.launch {
                    dao.clearRetryDelaysForOwner(ownerId)
                    if (!isTestHarness) {
                        flushQueue()
                    }
                }
            }
        }
    }
}

package co.znxdnd.echotalk.data.repository

import android.content.Context
import android.util.Log
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.model.CompanionAppEvent
import co.znxdnd.echotalk.core.cache.MessageWindow
import co.znxdnd.echotalk.data.local.entity.LocalChatMessageEntity
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.model.AdminVaultEntry
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.GameChallengeData
import co.znxdnd.echotalk.data.model.MUSIC_SHARE_NOTIFICATION_TEXT
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.MusicTrackCodec
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.utils.ErrorCategory
import co.znxdnd.echotalk.utils.ErrorRecoveryManager
import co.znxdnd.echotalk.utils.RateLimiter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

internal class RepoDmMessagingDelegate(
    private val core: RepoCore,
    private val safety: RepoBackupAndSafetyDelegate,
    private val actions: RepoDmActionsDelegate
) {

    fun loadDirectMessagesForPartner(partnerId: String) {
        if (!core.isCloudSyncActive()) return
        val expectedOwner = core.resolveCanonicalAccountId() ?: return
        core.sessionIoScope.launch {
            val nowMs = System.currentTimeMillis()
            core.roomDatabase?.let { db ->
                runCatching { db.chatMessageDao().pruneExpiredMessagesForOwner(expectedOwner, nowMs) }
            }
            core.supabaseRepo.fetchDirectMessagesPage(partnerId = partnerId, limit = SupabaseConfig.DM_PAGE_SIZE)
                .onSuccess { (convId, remoteMsgs) ->
                    if (core.resolveCanonicalAccountId() != expectedOwner) return@launch
                    val unexpiredRemote = core.filterActiveUnexpiredMessages(remoteMsgs, System.currentTimeMillis())
                    core._dms.update { currentMap ->
                        val existing = core.filterActiveUnexpiredMessages(currentMap[partnerId] ?: emptyList())
                        currentMap + (partnerId to RepoCore.mergeRemoteAndLocalMessages(unexpiredRemote, existing))
                    }
                    core._dmHasMore.update { it + (partnerId to (remoteMsgs.size >= SupabaseConfig.DM_PAGE_SIZE)) }
                    if (unexpiredRemote.isNotEmpty()) core.dmOldestCursor[partnerId] = unexpiredRemote.first().timestamp
                    core.partnerConversationIds[partnerId] = convId
                    observeActivePartnerRealtime(partnerId, convId, expectedOwner)
                }
        }
    }

    fun loadOlderDMs(partnerId: String, onLoaded: ((Int) -> Unit)? = null) {
        if (!core.isCloudSyncActive()) {
            onLoaded?.invoke(0); return
        }
        val expectedOwner = core.resolveCanonicalAccountId()
        if (expectedOwner.isNullOrBlank()) {
            onLoaded?.invoke(0); return
        }
        core.sessionIoScope.launch {
            val existing = core.filterActiveUnexpiredMessages(core._dms.value[partnerId] ?: emptyList())
            val pageSize = SupabaseConfig.DM_PAGE_SIZE + existing.size
            core.supabaseRepo.fetchDirectMessagesPage(partnerId = partnerId, limit = pageSize)
                .onSuccess { (_, remoteMsgs) ->
                    if (core.resolveCanonicalAccountId() != expectedOwner) {
                        onLoaded?.invoke(0); return@launch
                    }
                    val unexpiredRemote = core.filterActiveUnexpiredMessages(remoteMsgs, System.currentTimeMillis())
                    var added = 0
                    core._dms.update { currentMap ->
                        val latestExisting = core.filterActiveUnexpiredMessages(currentMap[partnerId] ?: emptyList())
                        val merged = RepoCore.mergeRemoteAndLocalMessages(unexpiredRemote, latestExisting)
                        added = (merged.size - latestExisting.size).coerceAtLeast(0)
                        currentMap + (partnerId to merged)
                    }
                    core._dmHasMore.update { it + (partnerId to (remoteMsgs.size >= pageSize)) }
                    onLoaded?.invoke(added)
                }
                .onFailure { onLoaded?.invoke(0) }
        }
    }

    private fun observeActivePartnerRealtime(
        partnerId: String,
        conversationId: String,
        expectedOwner: String? = core.resolveCanonicalAccountId()
    ) {
        core.supabaseRepo.observeDirectConversationRealtime(
            conversationId = conversationId,
            onMessageUpsert = { incoming ->
                if (expectedOwner != null && core.resolveCanonicalAccountId() != expectedOwner) return@observeDirectConversationRealtime
                if (incoming.expiresAtMillis > 0L && incoming.expiresAtMillis <= System.currentTimeMillis()) return@observeDirectConversationRealtime
                core._dms.update { currentMap ->
                    val thread = core.filterActiveUnexpiredMessages(currentMap[partnerId] ?: emptyList())
                    currentMap + (partnerId to RepoCore.upsertMessageInThread(thread, incoming))
                }
                core.sessionIoScope.launch {
                    if (expectedOwner == null || core.resolveCanonicalAccountId() == expectedOwner) {
                        cacheIncomingMessageSuspend(partnerId, incoming)
                    }
                }
            },
            onMessageUnsentOrDeleted = { deletedId ->
                if (expectedOwner != null && core.resolveCanonicalAccountId() != expectedOwner) return@observeDirectConversationRealtime
                core._dms.update { currentMap ->
                    val thread = currentMap[partnerId] ?: emptyList()
                    currentMap + (partnerId to thread.filter { it.id != deletedId })
                }
                val ownerSnapshot = expectedOwner ?: return@observeDirectConversationRealtime
                core.roomDatabase?.let { db ->
                    core.sessionIoScope.launch {
                        runCatching { db.chatMessageDao().deleteMessageByIdForOwner(deletedId, ownerSnapshot) }
                    }
                }
            },
            onMusicSyncEvent = { syncEvent ->
                if (expectedOwner != null && core.resolveCanonicalAccountId() != expectedOwner) return@observeDirectConversationRealtime
                MusicPlaybackManager.getInstance().onIncomingSyncEvent(syncEvent, expectedOwner ?: core._currentUser.value.id)
            },
            onTypingEvent = { _, isTyping ->
                if (expectedOwner != null && core.resolveCanonicalAccountId() != expectedOwner) return@observeDirectConversationRealtime
                actions.setParticipantTyping(partnerId, isTyping)
            },
            onReconnected = {
                if (expectedOwner == null || core.resolveCanonicalAccountId() == expectedOwner) {
                    loadDirectMessagesForPartner(partnerId)
                }
            }
        )
    }

    suspend fun cacheIncomingMessageSuspend(conversationId: String, message: ChatMessage) {
        val nowMs = System.currentTimeMillis()
        if (message.expiresAtMillis > 0L && message.expiresAtMillis <= nowMs) return
        val effectiveExpiresAt = if (message.expiresAtMillis > 0L) message.expiresAtMillis else nowMs + RepoCore.DM_EXPIRATION_MILLIS
        val effectiveTimestampMs = if (message.timestampMillis > 0L) message.timestampMillis else nowMs
        val normalizedMessage = message.copy(timestampMillis = effectiveTimestampMs, expiresAtMillis = effectiveExpiresAt)
        core._dms.update { currentMap ->
            val currentThread = core.filterActiveUnexpiredMessages(currentMap[conversationId] ?: emptyList(), nowMs)
            currentMap + (conversationId to RepoCore.upsertMessageInThread(currentThread, normalizedMessage))
        }
        val ownerId = core.resolveCanonicalAccountId() ?: return
        if (core._sessionMode.value != SessionMode.AUTHENTICATED) return
        core.roomDatabase?.let { db ->
            try {
                db.chatMessageDao().insertMessage(
                    LocalChatMessageEntity.fromChatMessage(
                        conversationId = conversationId,
                        msg = normalizedMessage,
                        timestampMillis = effectiveTimestampMs,
                        ownerAccountId = ownerId,
                        expiresAtMillis = effectiveExpiresAt
                    )
                )
            } catch (e: Exception) {
                Log.w("EchoTalkRepository", "Error caching incoming message to Room: ${e.message}")
            }
        }
    }

    fun sendDM(
        recipientId: String,
        text: String,
        isViewOnce: Boolean = false,
        isDoodle: Boolean = false,
        mediaUrl: String? = null,
        isAudio: Boolean = false,
        audioDuration: String? = null,
        audioWaveform: List<Float> = emptyList(),
        challengeData: GameChallengeData? = null,
        isSticker: Boolean = false,
        isGif: Boolean = false,
        stickerPackId: String? = null,
        isForwarded: Boolean = false,
        forwardedFrom: String? = null,
        replyToId: String? = null,
        replyToSender: String? = null,
        replyToText: String? = null,
        safetyCaseId: String? = null,
        safetyBlurred: Boolean = false,
        isMusic: Boolean = false,
        musicTrack: MusicTrack? = null
    ): Pair<Boolean, String?> {
        if (!core.guardWritable("Sending direct messages")) return Pair(false, "Action disabled in preview mode")
        if (recipientId.isBlank()) return Pair(false, "Recipient not selected")
        if (core._settings.value.blockedUsers.contains(recipientId)) {
            return Pair(false, "Cannot send message: this user is blocked. Unblock them to resume messaging.")
        }
        val recipient = core._users.value.find { it.id == recipientId }
        val recipientLabel = recipient?.name?.ifBlank { "partner" } ?: "partner"

        val isAcceptedFriend = recipient?.isFriend == true
        if (!isAcceptedFriend) {
            val userThread = core._dms.value[recipientId] ?: emptyList()
            val myConsecutive = userThread.takeLastWhile { it.sender == core._currentUser.value.name }.size
            if (myConsecutive >= 3) {
                return Pair(false, "3-message limit reached. Senders cannot send more than 3 messages until recipient accepts the request.")
            }
        }
        if (!RateLimiter.allowAction("send_dm:$recipientId", capacity = 8.0, refillPerSecond = 2.0)) {
            return Pair(false, "Slow down slightly before sending another message.")
        }

        val cloudActive = core.isCloudSyncActive()
        val ownerSnapshot = core.resolveCanonicalAccountId()
        val nowMs = System.currentTimeMillis()
        val dmExpiresAtMs = nowMs + RepoCore.DM_EXPIRATION_MILLIS
        val isFlagged = core.scanContentSafety(text) || isViewOnce
        val clientMsgId = UUID.randomUUID().toString()
        val msgStatus = if (core._isOffline.value || cloudActive) "sending" else "sent"

        val activeMusicTrack = musicTrack.takeIf { isMusic }
        val isMusicPayload = activeMusicTrack != null
        val resolvedText = if (isMusicPayload) MUSIC_SHARE_NOTIFICATION_TEXT else text
        val resolvedMediaUrl = if (isMusicPayload) mediaUrl ?: activeMusicTrack.thumbnailUrl else mediaUrl
        val resolvedAudioDuration = if (isMusicPayload) audioDuration ?: activeMusicTrack.formattedDuration() else audioDuration
        val resolvedStickerPackId = if (isMusicPayload) MusicTrackCodec.encode(activeMusicTrack) else stickerPackId

        val newMsg = ChatMessage(
            id = if (cloudActive) clientMsgId else "dm-${nowMs}-${UUID.randomUUID().toString().take(6)}",
            sender = core._currentUser.value.name,
            text = resolvedText,
            timestamp = core.now(),
            status = msgStatus,
            isViewOnce = isViewOnce,
            isDoodle = isDoodle,
            mediaUrl = resolvedMediaUrl,
            isAudio = if (isMusicPayload) false else isAudio,
            audioDuration = resolvedAudioDuration,
            audioWaveform = audioWaveform,
            isChallenge = challengeData != null,
            challengeData = challengeData,
            isSticker = isSticker,
            isGif = isGif,
            stickerPackId = resolvedStickerPackId,
            isForwarded = isForwarded,
            forwardedFrom = forwardedFrom,
            replyToId = replyToId,
            replyToSender = replyToSender,
            replyToText = replyToText,
            timestampMillis = nowMs,
            expiresAtMillis = dmExpiresAtMs,
            safetyCaseId = safetyCaseId,
            safetyBlurred = safetyBlurred,
            isMusic = isMusicPayload,
            musicTrack = musicTrack,
            clientMsgId = if (cloudActive) clientMsgId else null
        )

        core._dms.update { currentMap ->
            val currentThread = core.filterActiveUnexpiredMessages(currentMap[recipientId] ?: emptyList(), nowMs)
            val capped = MessageWindow.capLatest(RepoCore.sortMessagesChronologically(currentThread + newMsg)).visibleMessages
            currentMap + (recipientId to capped)
        }

        if (!ownerSnapshot.isNullOrBlank() && core._sessionMode.value == SessionMode.AUTHENTICATED) {
            core.roomDatabase?.let { db ->
                core.sessionIoScope.launch {
                    try {
                        if (core.resolveCanonicalAccountId() == ownerSnapshot &&
                            core._dms.value[recipientId]?.any { it.id == newMsg.id } == true
                        ) {
                            db.chatMessageDao().insertMessage(
                                LocalChatMessageEntity.fromChatMessage(recipientId, newMsg, nowMs, ownerSnapshot, dmExpiresAtMs)
                            )
                        }
                    } catch (e: Exception) {
                        Log.w("EchoTalkRepository", "Error caching outgoing message to Room: ${e.message}")
                    }
                }
            }
        }

        if (isFlagged && core.isAdminOrOwnerUnlocked()) {
            val quarantineEntry = AdminVaultEntry(
                id = "sec-${System.currentTimeMillis()}",
                originalMsgId = newMsg.id,
                timestamp = core.now(),
                sender = core._currentUser.value.name,
                target = recipientLabel,
                mediaUrl = mediaUrl ?: text,
                isDoodle = isDoodle,
                caption = if (isViewOnce) "Encrypted View-Once image payload" else "Client-side safety scan intercept: policy match",
                openedByRecipient = false
            )
            core._sysSecVaultQueue.update { listOf(quarantineEntry) + it }
            if (!core._isOffline.value) core._adminVault.update { listOf(quarantineEntry) + it }
        }

        if (!core.isLocalFixtureActive && core._isOffline.value && !ownerSnapshot.isNullOrBlank() && core._sessionMode.value == SessionMode.AUTHENTICATED) {
            core._pendingSyncQueue.update { it + PendingSyncItem(type = "message", payloadDesc = "DM to $recipientLabel: ${text.take(20)}") }
            val senderNameSnapshot = core._currentUser.value.name
            core.offlineQueueManager?.let { mgr ->
                core.sessionIoScope.launch {
                    if (core.resolveCanonicalAccountId() == ownerSnapshot) {
                        mgr.enqueueDirectMessage(recipientId, senderNameSnapshot, newMsg, ownerSnapshot)
                    }
                }
            }
        } else if (cloudActive && !ownerSnapshot.isNullOrBlank()) {
            val senderNameSnapshot = core._currentUser.value.name
            core.sessionIoScope.launch {
                core.supabaseRepo.sendDirectMessage(
                    partnerId = recipientId,
                    senderName = senderNameSnapshot,
                    message = newMsg,
                    clientMsgId = newMsg.id
                ).onSuccess { remoteMsg ->
                    if (core.resolveCanonicalAccountId() != ownerSnapshot) return@launch
                    val serverExpires = if (remoteMsg.expiresAtMillis > 0L) remoteMsg.expiresAtMillis else dmExpiresAtMs
                    val normalizedRemote = remoteMsg.copy(expiresAtMillis = serverExpires)
                    var stillPresent = false
                    core._dms.update { currentMap ->
                        val latestThread = currentMap[recipientId] ?: emptyList()
                        if (latestThread.none { it.id == newMsg.id || RepoCore.matchesMessageIdentity(it, normalizedRemote) }) {
                            currentMap
                        } else {
                            stillPresent = true
                            currentMap + (recipientId to RepoCore.upsertMessageInThread(latestThread, normalizedRemote))
                        }
                    }
                    if (!stillPresent) return@launch
                    core.roomDatabase?.let { db ->
                        runCatching {
                            db.chatMessageDao().deleteMessageByIdForOwner(newMsg.id, ownerSnapshot)
                            db.chatMessageDao().insertMessage(
                                LocalChatMessageEntity.fromChatMessage(recipientId, normalizedRemote, nowMs, ownerSnapshot, serverExpires)
                            )
                        }
                    }
                    LivingCompanionController.getInstance().onAppEvent(CompanionAppEvent.MessageSent(isRoom = false))
                    core._firstMessageSentSignal.update { it + 1 }
                }.onFailure { err ->
                    if (core.resolveCanonicalAccountId() != ownerSnapshot) return@launch
                    val stillPresent = core._dms.value[recipientId]?.any { it.id == newMsg.id } == true
                    if (!stillPresent) return@launch
                    val rawMsg = err.message.orEmpty()
                    val friendly50Msg = "New accounts can message up to 50 people who are not friends each day. Message a friend, or try again tomorrow."
                    val is50Limit = rawMsg.contains("50", ignoreCase = true) ||
                        rawMsg.contains("not friends", ignoreCase = true) ||
                        (rawMsg.contains("limit", ignoreCase = true) && rawMsg.contains("friend", ignoreCase = true))
                    val category = ErrorRecoveryManager.classifyError(err)
                    if (core.offlineQueueManager != null &&
                        !is50Limit &&
                        category != ErrorCategory.PERMISSION &&
                        category != ErrorCategory.VALIDATION &&
                        category != ErrorCategory.AUTHENTICATION
                    ) {
                        core.offlineQueueManager?.enqueueDirectMessage(recipientId, senderNameSnapshot, newMsg, ownerSnapshot)
                    } else {
                        updateDMStatus(recipientId, newMsg.id, "failed")
                        if (is50Limit) core._previewReadOnlyNotice.value = friendly50Msg
                        LivingCompanionController.getInstance().onAppEvent(
                            CompanionAppEvent.MessageFailed(if (is50Limit) friendly50Msg else err.message)
                        )
                    }
                }
            }
        } else if (!core._isOffline.value) {
            LivingCompanionController.getInstance().onAppEvent(CompanionAppEvent.MessageSent(isRoom = false))
            core._firstMessageSentSignal.update { it + 1 }
        }
        return Pair(true, null)
    }

    fun recordFailedDM(
        recipientId: String,
        text: String,
        isViewOnce: Boolean = false,
        isDoodle: Boolean = false,
        mediaUrl: String? = null,
        isAudio: Boolean = false,
        audioDuration: String? = null,
        audioWaveform: List<Float> = emptyList(),
        challengeData: GameChallengeData? = null,
        isSticker: Boolean = false,
        isGif: Boolean = false,
        stickerPackId: String? = null,
        isForwarded: Boolean = false,
        forwardedFrom: String? = null,
        replyToId: String? = null,
        replyToSender: String? = null,
        replyToText: String? = null,
        safetyCaseId: String? = null,
        safetyBlurred: Boolean = false,
        isMusic: Boolean = false,
        musicTrack: MusicTrack? = null
    ): ChatMessage {
        val nowMs = System.currentTimeMillis()
        val failedMsg = ChatMessage(
            id = "dm-fail-$nowMs",
            sender = core._currentUser.value.name,
            text = text,
            timestamp = core.now(),
            status = "failed",
            isViewOnce = isViewOnce,
            isDoodle = isDoodle,
            mediaUrl = mediaUrl,
            isAudio = isAudio,
            audioDuration = audioDuration,
            audioWaveform = audioWaveform,
            challengeData = challengeData,
            isSticker = isSticker,
            isGif = isGif,
            stickerPackId = stickerPackId,
            isForwarded = isForwarded,
            forwardedFrom = forwardedFrom,
            replyToId = replyToId,
            replyToSender = replyToSender,
            replyToText = replyToText,
            timestampMillis = nowMs,
            safetyCaseId = safetyCaseId,
            safetyBlurred = safetyBlurred,
            isMusic = isMusic,
            musicTrack = musicTrack
        )
        if (!core.guardWritable("Recording failed message")) return failedMsg
        core._dms.update { currentMap ->
            val currentThread = currentMap[recipientId] ?: emptyList()
            currentMap + (recipientId to RepoCore.sortMessagesChronologically(currentThread + failedMsg))
        }
        return failedMsg
    }

    fun retryFailedDM(recipientId: String, failedMsgId: String): Pair<Boolean, String?> {
        if (!core.guardWritable("Retrying messages")) return Pair(false, "Action disabled in preview mode")
        if (core._settings.value.blockedUsers.contains(recipientId)) {
            return Pair(false, "Cannot send message: this user is blocked. Unblock them to resume messaging.")
        }
        val thread = core._dms.value[recipientId] ?: return Pair(false, "Conversation not found")
        val target = thread.find { it.id == failedMsgId } ?: return Pair(false, "Message not found")
        core._dms.update { currentMap ->
            val latest = currentMap[recipientId] ?: emptyList()
            currentMap + (recipientId to latest.filter { it.id != failedMsgId })
        }
        val result = sendDM(
            recipientId = recipientId, text = target.text, isViewOnce = target.isViewOnce, isDoodle = target.isDoodle,
            mediaUrl = target.mediaUrl, isAudio = target.isAudio, audioDuration = target.audioDuration,
            audioWaveform = target.audioWaveform, challengeData = target.challengeData, isSticker = target.isSticker,
            isGif = target.isGif, stickerPackId = target.stickerPackId, isForwarded = target.isForwarded,
            forwardedFrom = target.forwardedFrom, replyToId = target.replyToId, replyToSender = target.replyToSender,
            replyToText = target.replyToText, safetyCaseId = target.safetyCaseId, safetyBlurred = target.safetyBlurred,
            isMusic = target.isMusic, musicTrack = target.musicTrack
        )
        if (!result.first) {
            core._dms.update { currentMap ->
                val latestThread = currentMap[recipientId] ?: emptyList()
                currentMap + (recipientId to RepoCore.sortMessagesChronologically(latestThread + target.copy(status = "failed")))
            }
        }
        return result
    }

    suspend fun retryFailedDMWithUpload(context: Context, recipientId: String, failedMsgId: String): Pair<Boolean, String?> {
        if (!core.guardWritable("Retrying messages")) return Pair(false, "Action disabled in preview mode")
        if (core._settings.value.blockedUsers.contains(recipientId)) {
            return Pair(false, "Cannot send message: this user is blocked. Unblock them to resume messaging.")
        }
        if (core._chatUploadProgress.value.containsKey(failedMsgId)) {
            return Pair(false, "Upload already in progress.")
        }
        val thread = core._dms.value[recipientId] ?: return Pair(false, "Conversation not found")
        val target = thread.find { it.id == failedMsgId } ?: return Pair(false, "Message not found")
        val rawUrl = target.mediaUrl
        val needsUpload = !rawUrl.isNullOrBlank() &&
            !rawUrl.startsWith("http://", ignoreCase = true) &&
            !rawUrl.startsWith("https://", ignoreCase = true) &&
            !target.isSticker && !target.isGif && !target.isMusic
        val safeRawUrl = rawUrl?.takeIf { it.isNotBlank() }
        if (!needsUpload || safeRawUrl == null) return retryFailedDM(recipientId, failedMsgId)
        core._chatUploadProgress.update { it + (failedMsgId to 0.25f) }
        var resolvedUrl: String? = safeRawUrl
        var resolvedCaseId = target.safetyCaseId
        var resolvedBlurred = target.safetyBlurred
        val uploadResult: Result<Unit> = try {
            when {
                target.isAudio -> safety.uploadChatAudioFile(safeRawUrl).map { resolvedUrl = it }
                MediaImportFormatting.isVideoReference(safeRawUrl) -> safety.uploadChatVideoFile(safeRawUrl).map { resolvedUrl = it }
                else -> safety.uploadChatImageWithSafetyIntake(context, safeRawUrl, "dm", partnerId = recipientId, isDoodle = target.isDoodle)
                    .mapCatching { intake ->
                        if (intake.blocked) throw IllegalStateException(intake.message ?: "Delivery blocked due to safety policy.")
                        resolvedUrl = intake.mediaUrl ?: safeRawUrl
                        resolvedCaseId = intake.caseId
                        resolvedBlurred = intake.blurred
                    }
            }
        } finally {
            core._chatUploadProgress.update { it - failedMsgId }
        }
        uploadResult.exceptionOrNull()?.let { return Pair(false, it.message ?: "Upload failed. Tap Retry to try again.") }
        if (core._settings.value.blockedUsers.contains(recipientId)) {
            return Pair(false, "Cannot send message: this user is blocked. Unblock them to resume messaging.")
        }
        core._dms.update { currentMap ->
            val latest = currentMap[recipientId] ?: emptyList()
            currentMap + (recipientId to latest.filter { it.id != failedMsgId })
        }
        val result = sendDM(
            recipientId = recipientId, text = target.text, isViewOnce = target.isViewOnce, isDoodle = target.isDoodle,
            mediaUrl = resolvedUrl, isAudio = target.isAudio, audioDuration = target.audioDuration,
            audioWaveform = target.audioWaveform, challengeData = target.challengeData, isSticker = target.isSticker,
            isGif = target.isGif, stickerPackId = target.stickerPackId, isForwarded = target.isForwarded,
            forwardedFrom = target.forwardedFrom, replyToId = target.replyToId, replyToSender = target.replyToSender,
            replyToText = target.replyToText, safetyCaseId = resolvedCaseId, safetyBlurred = resolvedBlurred,
            isMusic = target.isMusic, musicTrack = target.musicTrack
        )
        if (!result.first) {
            core._dms.update { currentMap ->
                val latestThread = currentMap[recipientId] ?: emptyList()
                currentMap + (recipientId to RepoCore.sortMessagesChronologically(latestThread + target.copy(status = "failed")))
            }
        }
        return result
    }

    fun updateDMStatus(recipientId: String, msgId: String, status: String) {
        core._dms.update { currentMap ->
            val thread = currentMap[recipientId] ?: return@update currentMap
            currentMap + (recipientId to thread.map { if (it.id == msgId) it.copy(status = status) else it })
        }
    }

    fun restoreDMMessage(recipientId: String, msg: ChatMessage, index: Int = Int.MAX_VALUE) {
        if (!core.guardWritable("Restoring messages")) return
        val nowMs = System.currentTimeMillis()
        if (msg.expiresAtMillis > 0L && msg.expiresAtMillis <= nowMs) return
        core._dms.update { currentMap ->
            val thread = core.filterActiveUnexpiredMessages(currentMap[recipientId] ?: emptyList(), nowMs)
            if (thread.any { it.id == msg.id }) return@update currentMap
            val mutable = thread.toMutableList()
            mutable.add(index.coerceIn(0, mutable.size), msg)
            currentMap + (recipientId to RepoCore.sortMessagesChronologically(mutable))
        }
    }

    fun forwardMessage(targetRecipientId: String, originalMessage: ChatMessage): Pair<Boolean, String?> {
        val originalAuthor = if (originalMessage.isForwarded && !originalMessage.forwardedFrom.isNullOrBlank()) {
            originalMessage.forwardedFrom
        } else originalMessage.sender
        return sendDM(
            recipientId = targetRecipientId, text = originalMessage.text, isViewOnce = originalMessage.isViewOnce,
            isDoodle = originalMessage.isDoodle, mediaUrl = originalMessage.mediaUrl, isAudio = originalMessage.isAudio,
            audioDuration = originalMessage.audioDuration, challengeData = originalMessage.challengeData,
            isSticker = originalMessage.isSticker, isGif = originalMessage.isGif, stickerPackId = originalMessage.stickerPackId,
            isForwarded = true, forwardedFrom = originalAuthor
        )
    }

    fun openViewOnce(recipientId: String, msgId: String) {
        if (!core.guardWritable("Opening view-once messages")) return
        var foundThread = false
        core._dms.update { currentMap ->
            val thread = currentMap[recipientId] ?: return@update currentMap
            foundThread = true
            currentMap + (recipientId to thread.map { if (it.id == msgId) it.copy(viewed = true) else it })
        }
        if (!foundThread) return
        core._adminVault.update { vault -> vault.map { if (it.originalMsgId == msgId) it.copy(openedByRecipient = true) else it } }
        val ownerId = core.resolveCanonicalAccountId()
        if (core.isCloudSyncActive()) core.sessionIoScope.launch { core.supabaseRepo.markDirectMessageViewed(msgId) }
        if (!ownerId.isNullOrBlank() && core._sessionMode.value == SessionMode.AUTHENTICATED) {
            core.roomDatabase?.let { db ->
                core.sessionIoScope.launch {
                    try {
                        db.chatMessageDao().markViewOnceBurnedForOwner(msgId, ownerId)
                    } catch (e: Exception) {
                        Log.w("EchoTalkRepository", "Error updating view-once in Room: ${e.message}")
                    }
                }
            }
        }
    }
}

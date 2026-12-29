package co.znxdnd.echotalk.data.repository

import android.content.Context
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.model.CompanionAppEvent
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.utils.ErrorCategory
import co.znxdnd.echotalk.utils.ErrorRecoveryManager
import co.znxdnd.echotalk.utils.RateLimiter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

internal class RepoRoomMessagingDelegate(
    private val core: RepoCore,
    private val safety: RepoBackupAndSafetyDelegate
) {

    fun observeActiveRoomRealtime(roomId: String?) {
        if (roomId.isNullOrBlank() || !core.isCloudSyncActive()) {
            core.supabaseRepo.stopRoomRealtime()
            return
        }
        val expectedOwner = core.resolveCanonicalAccountId() ?: return
        core.supabaseRepo.observeRoomRealtime(
            roomId = roomId,
            onMessageUpsert = { msg ->
                if (core.resolveCanonicalAccountId() != expectedOwner) return@observeRoomRealtime
                core._rooms.update { rooms ->
                    rooms.map { r ->
                        if (r.id == roomId) r.copy(messages = RepoCore.upsertMessageInThread(r.messages, msg)) else r
                    }
                }
            },
            onMessageDelete = { deletedId ->
                if (core.resolveCanonicalAccountId() != expectedOwner) return@observeRoomRealtime
                core._rooms.update { rooms ->
                    rooms.map { r ->
                        if (r.id == roomId) r.copy(messages = r.messages.filter { it.id != deletedId }) else r
                    }
                }
            }
        )
    }

    fun sendRoomMessage(
        roomId: String,
        text: String,
        isAudio: Boolean = false,
        duration: String? = null,
        isDoodle: Boolean = false,
        mediaUrl: String? = null,
        isViewOnce: Boolean = false,
        safetyCaseId: String? = null,
        safetyBlurred: Boolean = false,
        replyToId: String? = null,
        replyToSender: String? = null,
        replyToText: String? = null,
        isMusic: Boolean = false,
        musicTrack: MusicTrack? = null
    ): Boolean {
        val room = core._rooms.value.find { it.id == roomId } ?: return false
        if (room.locked || !room.isOpen) return false
        if (!core.guardWritable("Sending room messages")) return false
        if (!RateLimiter.allowAction("room_msg:$roomId", capacity = 8.0, refillPerSecond = 2.0)) return false

        val cloudActive = core.isCloudSyncActive()
        val ownerSnapshot = core.resolveCanonicalAccountId()
        val nowMs = System.currentTimeMillis()
        val clientMsgId = UUID.randomUUID().toString()
        val msg = ChatMessage(
            id = if (cloudActive) clientMsgId else "rm-$nowMs",
            sender = core._currentUser.value.name,
            text = text,
            timestamp = core.now(),
            status = if (core._isOffline.value || cloudActive) "sending" else "sent",
            isViewOnce = isViewOnce,
            isDoodle = isDoodle,
            mediaUrl = mediaUrl,
            isAudio = isAudio,
            audioDuration = duration,
            replyToId = replyToId,
            replyToSender = replyToSender,
            replyToText = replyToText,
            timestampMillis = nowMs,
            safetyCaseId = safetyCaseId,
            safetyBlurred = safetyBlurred,
            isMusic = isMusic,
            musicTrack = musicTrack,
            clientMsgId = if (cloudActive) clientMsgId else null
        )
        core._rooms.update { rooms ->
            rooms.map { if (it.id == roomId) it.copy(messages = it.messages + msg) else it }
        }

        if (core._isOffline.value && cloudActive && !ownerSnapshot.isNullOrBlank()) {
            core.offlineQueueManager?.let { mgr ->
                val senderSnapshot = core._currentUser.value.name
                core.sessionIoScope.launch {
                    mgr.enqueueRoomMessage(roomId, senderSnapshot, msg, ownerSnapshot)
                }
            }
        } else if (cloudActive && !ownerSnapshot.isNullOrBlank()) {
            val senderName = core._currentUser.value.name
            core.sessionIoScope.launch {
                core.supabaseRepo.sendRoomMessage(
                    roomId = roomId,
                    clientMsgId = clientMsgId,
                    senderName = senderName,
                    text = text,
                    isAudio = isAudio,
                    duration = duration,
                    isDoodle = isDoodle,
                    mediaUrl = mediaUrl,
                    safetyCaseId = safetyCaseId,
                    safetyBlurred = safetyBlurred,
                    replyToId = replyToId,
                    replyToSender = replyToSender,
                    replyToText = replyToText,
                    isMusic = isMusic,
                    musicTrack = musicTrack
                ).onSuccess { remoteMsg ->
                    if (core.resolveCanonicalAccountId() != ownerSnapshot) return@launch
                    core._rooms.update { rooms ->
                        rooms.map { r ->
                            if (r.id == roomId && r.messages.any { RepoCore.matchesMessageIdentity(it, remoteMsg) || it.id == msg.id }) {
                                r.copy(messages = RepoCore.upsertMessageInThread(r.messages, remoteMsg))
                            } else r
                        }
                    }
                    LivingCompanionController.getInstance().onAppEvent(CompanionAppEvent.MessageSent(isRoom = true))
                }.onFailure { err ->
                    if (core.resolveCanonicalAccountId() != ownerSnapshot) return@launch
                    val stillPresent = core._rooms.value.find { it.id == roomId }?.messages?.any { it.id == msg.id } == true
                    if (!stillPresent) return@launch
                    val cat = ErrorRecoveryManager.classifyError(err)
                    if (core.offlineQueueManager != null &&
                        cat != ErrorCategory.PERMISSION &&
                        cat != ErrorCategory.VALIDATION &&
                        cat != ErrorCategory.AUTHENTICATION
                    ) {
                        core.offlineQueueManager?.enqueueRoomMessage(roomId, senderName, msg, ownerSnapshot)
                    } else {
                        core._rooms.update { rooms ->
                            rooms.map { r ->
                                if (r.id == roomId) r.copy(messages = r.messages.map { if (it.id == msg.id) it.copy(status = "failed") else it }) else r
                            }
                        }
                        LivingCompanionController.getInstance().onAppEvent(CompanionAppEvent.MessageFailed(err.message))
                    }
                }
            }
        } else if (!core._isOffline.value) {
            LivingCompanionController.getInstance().onAppEvent(CompanionAppEvent.MessageSent(isRoom = true))
        }
        return true
    }

    fun toggleRoomMessageReaction(roomId: String, messageId: String, emoji: String, userName: String, limit: Int): Boolean {
        if (!core.guardWritable("Reacting to messages")) return false
        var syncedReactions: Map<String, Int>? = null
        var syncedUserReactions: Map<String, List<String>>? = null
        var found = false
        var blockedByLimit = false

        core._rooms.update { rooms ->
            rooms.map { r ->
                if (r.id != roomId) return@map r
                val msg = r.messages.find { it.id == messageId } ?: return@map r
                found = true
                val currentUsersForEmoji = msg.userReactions[emoji] ?: emptyList()
                val hasReacted = currentUsersForEmoji.contains(userName)
                if (!hasReacted && !msg.reactions.containsKey(emoji) && msg.reactions.size >= limit) {
                    blockedByLimit = true
                    return@map r
                }
                val updatedUserList = if (hasReacted) currentUsersForEmoji - userName else currentUsersForEmoji + userName
                val updatedUserReactions = if (updatedUserList.isEmpty()) msg.userReactions - emoji else msg.userReactions + (emoji to updatedUserList)
                val updatedReactions = updatedUserReactions.mapValues { it.value.size }
                syncedReactions = updatedReactions
                syncedUserReactions = updatedUserReactions
                val updatedMsg = msg.copy(reactions = updatedReactions, userReactions = updatedUserReactions)
                r.copy(messages = r.messages.map { m -> if (m.id == messageId) updatedMsg else m })
            }
        }
        if (!found || blockedByLimit) return false
        val reactionsToSync = syncedReactions
        val userReactionsToSync = syncedUserReactions
        if (core.isCloudSyncActive() && reactionsToSync != null && userReactionsToSync != null) {
            core.ioScope.launch { core.supabaseRepo.updateRoomMessageReactions(messageId, reactionsToSync, userReactionsToSync) }
        }
        return true
    }

    fun deleteRoomMessage(roomId: String, messageId: String): Boolean {
        if (!core.guardWritable("Deleting room messages")) return false
        var roomFound = false
        core._rooms.update { rooms ->
            rooms.map {
                if (it.id == roomId) {
                    roomFound = true
                    it.copy(messages = it.messages.filter { m -> m.id != messageId })
                } else it
            }
        }
        if (!roomFound) return false
        if (core.isCloudSyncActive()) {
            core.ioScope.launch { core.supabaseRepo.deleteRoomMessage(messageId) }
        }
        return true
    }

    fun lockRoom(roomId: String): Boolean {
        if (!core.guardWritable("Locking rooms") || !core.isAdminOrOwnerUnlocked()) return false
        val room = core._rooms.value.find { it.id == roomId } ?: return false
        if (!room.isSpecial) return false
        core._rooms.update { rooms -> rooms.map { if (it.id == roomId) it.copy(locked = true) else it } }
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.updateRoomModeration(roomId, locked = true) }
        return true
    }

    fun unlockRoom(roomId: String): Boolean {
        if (!core.guardWritable("Unlocking rooms") || !core.isAdminOrOwnerUnlocked()) return false
        val room = core._rooms.value.find { it.id == roomId } ?: return false
        if (!room.isSpecial) return false
        core._rooms.update { rooms -> rooms.map { if (it.id == roomId) it.copy(locked = false) else it } }
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.updateRoomModeration(roomId, locked = false) }
        return true
    }

    fun openRoom(roomId: String) {
        if (!core.guardWritable("Opening rooms") || !core.isAdminOrOwnerUnlocked()) return
        core._rooms.update { rooms -> rooms.map { if (it.id == roomId) it.copy(isOpen = true) else it } }
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.updateRoomModeration(roomId, isOpen = true) }
    }

    fun closeRoom(roomId: String) {
        if (!core.guardWritable("Closing rooms") || !core.isAdminOrOwnerUnlocked()) return
        core._rooms.update { rooms -> rooms.map { if (it.id == roomId) it.copy(isOpen = false) else it } }
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.updateRoomModeration(roomId, isOpen = false) }
    }

    fun cleanupRoomMessages(roomId: String) {
        if (!core.guardWritable("Cleaning room messages") || !core.isAdminOrOwnerUnlocked()) return
        core._rooms.update { rooms ->
            rooms.map {
                if (it.id == roomId) {
                    val cleanedNotice = ChatMessage(
                        id = "clean-${System.currentTimeMillis()}",
                        sender = "System",
                        text = "[Cleaned] All previous messages in ${it.name} have been cleaned up by administrator.",
                        timestamp = core.now()
                    )
                    it.copy(messages = listOf(cleanedNotice))
                } else it
            }
        }
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.cleanupRoomMessagesAdmin(roomId) }
    }

    fun kickUserFromRoom(roomId: String, userName: String) {
        if (!core.guardWritable("Kicking room members") || !core.isAdminOrOwnerUnlocked()) return
        val targetUser = core._users.value.find { it.name.equals(userName, ignoreCase = true) }
        core._rooms.update { rooms ->
            rooms.map {
                if (it.id == roomId) {
                    val sysNotice = ChatMessage(
                        id = "kick-${System.currentTimeMillis()}",
                        sender = "Admin",
                        text = "$userName was kicked from ${it.name} by administrator.",
                        timestamp = core.now()
                    )
                    it.copy(participants = it.participants.filter { p -> p != userName }, messages = it.messages + sysNotice)
                } else it
            }
        }
        if (core.isCloudSyncActive() && targetUser != null) {
            core.ioScope.launch { core.supabaseRepo.kickUserFromRoom(roomId, targetUser.id) }
        }
    }

    fun recordFailedRoomMessage(
        roomId: String,
        text: String,
        isDoodle: Boolean = false,
        mediaUrl: String? = null,
        isAudio: Boolean = false,
        audioDuration: String? = null,
        audioWaveform: List<Float> = emptyList(),
        isViewOnce: Boolean = false,
        replyToId: String? = null,
        replyToSender: String? = null,
        replyToText: String? = null
    ): ChatMessage? {
        if (!core.guardWritable("Recording failed room message")) return null
        if (core._rooms.value.none { it.id == roomId }) return null
        val failedMsg = ChatMessage(
            id = "rm-fail-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(4)}",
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
            replyToId = replyToId,
            replyToSender = replyToSender,
            replyToText = replyToText
        )
        core._rooms.update { rooms ->
            rooms.map { if (it.id == roomId) it.copy(messages = it.messages + failedMsg) else it }
        }
        return failedMsg
    }

    fun retryFailedRoomMessage(roomId: String, failedMsgId: String): Boolean {
        if (!core.guardWritable("Retrying room messages")) return false
        val room = core._rooms.value.find { it.id == roomId } ?: return false
        val target = room.messages.find { it.id == failedMsgId } ?: return false
        deleteRoomMessage(roomId, failedMsgId)
        val ok = sendRoomMessage(
            roomId = roomId,
            text = target.text,
            isAudio = target.isAudio,
            duration = target.audioDuration,
            isDoodle = target.isDoodle,
            mediaUrl = target.mediaUrl,
            isViewOnce = target.isViewOnce,
            replyToId = target.replyToId,
            replyToSender = target.replyToSender,
            replyToText = target.replyToText
        )
        if (!ok) {
            core._rooms.update { rooms ->
                rooms.map { if (it.id == roomId) it.copy(messages = it.messages + target.copy(status = "failed")) else it }
            }
        }
        return ok
    }

    suspend fun retryFailedRoomMessageWithUpload(
        context: Context,
        roomId: String,
        failedMsgId: String
    ): Pair<Boolean, String?> {
        if (!core.guardWritable("Retrying room messages")) return Pair(false, "Action disabled in preview mode")
        val room = core._rooms.value.find { it.id == roomId } ?: return Pair(false, "Room not found")
        val target = room.messages.find { it.id == failedMsgId } ?: return Pair(false, "Message not found")
        val rawUrl = target.mediaUrl
        val needsUpload = !rawUrl.isNullOrBlank() &&
            !rawUrl.startsWith("http://", ignoreCase = true) &&
            !rawUrl.startsWith("https://", ignoreCase = true) &&
            !target.isSticker && !target.isGif
        if (!needsUpload) {
            val ok = retryFailedRoomMessage(roomId, failedMsgId)
            return Pair(ok, if (ok) null else "Something went wrong. Try again.")
        }
        core._chatUploadProgress.update { it + (failedMsgId to 0.25f) }
        var resolvedUrl: String? = rawUrl
        var resolvedCaseId = target.safetyCaseId
        var resolvedBlurred = target.safetyBlurred
        val uploadResult: Result<Unit> = when {
            target.isAudio -> safety.uploadChatAudioFile(rawUrl!!).map { url -> resolvedUrl = url }
            MediaImportFormatting.isVideoReference(rawUrl) -> safety.uploadChatVideoFile(rawUrl!!).map { url -> resolvedUrl = url }
            else -> safety.uploadChatImageWithSafetyIntake(
                context = context,
                localPathOrUri = rawUrl!!,
                sourceKind = "room",
                roomId = roomId,
                isDoodle = target.isDoodle
            ).mapCatching { intake ->
                if (intake.blocked) throw IllegalStateException(intake.message ?: "Delivery blocked due to safety policy.")
                resolvedUrl = intake.mediaUrl ?: rawUrl
                resolvedCaseId = intake.caseId
                resolvedBlurred = intake.blurred
            }
        }
        core._chatUploadProgress.update { it - failedMsgId }
        val uploadErr = uploadResult.exceptionOrNull()
        if (uploadErr != null) {
            return Pair(false, uploadErr.message ?: "Upload failed. Tap Retry to try again.")
        }
        deleteRoomMessage(roomId, failedMsgId)
        val ok = sendRoomMessage(
            roomId = roomId,
            text = target.text,
            isAudio = target.isAudio,
            duration = target.audioDuration,
            isDoodle = target.isDoodle,
            mediaUrl = resolvedUrl,
            isViewOnce = target.isViewOnce,
            safetyCaseId = resolvedCaseId,
            safetyBlurred = resolvedBlurred,
            replyToId = target.replyToId,
            replyToSender = target.replyToSender,
            replyToText = target.replyToText
        )
        if (!ok) {
            core._rooms.update { rooms ->
                rooms.map { if (it.id == roomId) it.copy(messages = it.messages + target.copy(status = "failed")) else it }
            }
            return Pair(false, "Could not send message.")
        }
        return Pair(true, null)
    }

    fun restoreRoomMessage(roomId: String, msg: ChatMessage, index: Int = Int.MAX_VALUE) {
        if (!core.guardWritable("Restoring room messages")) return
        core._rooms.update { rooms ->
            rooms.map { room ->
                if (room.id == roomId && room.messages.none { it.id == msg.id }) {
                    val mutable = room.messages.toMutableList()
                    mutable.add(index.coerceIn(0, mutable.size), msg)
                    room.copy(messages = mutable)
                } else room
            }
        }
    }
}

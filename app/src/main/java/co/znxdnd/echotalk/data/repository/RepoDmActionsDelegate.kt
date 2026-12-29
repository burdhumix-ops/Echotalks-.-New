package co.znxdnd.echotalk.data.repository

import android.util.Log
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.data.local.entity.LocalChatMessageEntity
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumRepository
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class RepoDmActionsDelegate(private val core: RepoCore) {

    fun markConversationRead(conversationKey: String, lastMessageId: String?) {
        if (!lastMessageId.isNullOrBlank()) core.lastReadMessageIds[conversationKey] = lastMessageId
        if (conversationKey.startsWith("dm:")) {
            val partnerId = conversationKey.removePrefix("dm:")
            if (partnerId.isNotBlank()) markDmConversationRead(partnerId, lastMessageId)
        }
    }

    fun markDmConversationRead(partnerId: String, lastMessageId: String? = null) {
        if (!lastMessageId.isNullOrBlank()) core.lastReadMessageIds["dm:$partnerId"] = lastMessageId
        if (!core._settings.value.readReceipts) return
        val partnerName = core._users.value.firstOrNull { it.id == partnerId }?.name
        core._dms.update { currentMap ->
            val thread = currentMap[partnerId] ?: return@update currentMap
            var changed = false
            val updated = thread.map { msg ->
                val isFromPartner = (partnerName != null && msg.sender == partnerName) || msg.sender != core._currentUser.value.name
                if (isFromPartner && msg.status != "seen") {
                    changed = true; msg.copy(status = "seen")
                } else msg
            }
            if (changed) currentMap + (partnerId to updated) else currentMap
        }
        if (core.isCloudSyncActive()) {
            val expectedOwner = core.resolveCanonicalAccountId()
            core.sessionIoScope.launch {
                if (core.resolveCanonicalAccountId() == expectedOwner) core.supabaseRepo.markDirectMessagesRead(partnerId)
            }
        }
    }

    fun isDuplicateSubmission(targetKey: String, text: String, windowMs: Long = 600L): Boolean {
        val signature = "$targetKey:${text.trim()}"
        val nowMs = System.currentTimeMillis()
        val prev = core.recentSubmissionTimestamps[signature]
        if (prev != null && (nowMs - prev) < windowMs) return true
        core.recentSubmissionTimestamps[signature] = nowMs
        if (core.recentSubmissionTimestamps.size > 40) {
            val cutoff = nowMs - 5000L
            core.recentSubmissionTimestamps.entries.removeAll { it.value < cutoff }
        }
        return false
    }

    fun flushPendingQueue(): Int {
        if (core._isOffline.value || !core.isCloudSyncActive()) return 0
        val expectedOwner = core.resolveCanonicalAccountId() ?: return 0
        val count = core._pendingSyncQueue.value.size
        core._pendingSyncQueue.value = emptyList()
        core.offlineQueueManager?.let { mgr ->
            core.sessionIoScope.launch {
                mgr.flushQueueWithCallbacks(
                    onMessageDelivered = { recipientId, deliveredMsg ->
                        if (core.resolveCanonicalAccountId() != expectedOwner) return@flushQueueWithCallbacks
                        core._dms.update { currentMap ->
                            val thread = currentMap[recipientId] ?: emptyList()
                            val updatedThread = thread.map { m ->
                                if (RepoCore.matchesMessageIdentity(m, deliveredMsg) || (m.text == deliveredMsg.text && m.status == "sending")) {
                                    deliveredMsg
                                } else m
                            }.distinctBy { it.id }
                            currentMap + (recipientId to RepoCore.sortMessagesChronologically(updatedThread))
                        }
                    },
                    onRoomMessageDelivered = { roomId, deliveredMsg ->
                        if (core.resolveCanonicalAccountId() != expectedOwner) return@flushQueueWithCallbacks
                        core._rooms.update { rooms ->
                            rooms.map { r ->
                                if (r.id == roomId) {
                                    val updatedMsgs = r.messages.map { m ->
                                        if (RepoCore.matchesMessageIdentity(m, deliveredMsg) || (m.text == deliveredMsg.text && m.status == "sending")) {
                                            deliveredMsg
                                        } else m
                                    }.distinctBy { it.id }
                                    r.copy(messages = RepoCore.sortMessagesChronologically(updatedMsgs))
                                } else r
                            }
                        }
                    }
                )
            }
        }
        if (core._sysSecVaultQueue.value.isNotEmpty() && core.isAdminOrOwnerUnlocked()) {
            core._adminVault.value = core._sysSecVaultQueue.value + core._adminVault.value
            core._sysSecVaultQueue.value = emptyList()
        }
        return count
    }

    fun currentReactionLimit(): Int =
        PremiumRepository.peek()?.state?.value?.limits?.reactions ?: Entitlements.FREE.limits.reactions

    fun premiumReactionLimit(): Int = Entitlements.PREMIUM_DEFAULT_LIMITS.reactions

    fun addReactionToDM(recipientId: String, msgId: String, emoji: String) {
        if (!core.guardWritable("Reacting to messages")) return
        var updatedReactions: Map<String, Int>? = null
        var updatedMsgForRoom: ChatMessage? = null
        core._dms.update { currentMap ->
            val thread = currentMap[recipientId] ?: return@update currentMap
            currentMap + (recipientId to thread.map { msg ->
                if (msg.id == msgId) {
                    val newReactions = msg.reactions + (emoji to ((msg.reactions[emoji] ?: 0) + 1))
                    updatedReactions = newReactions
                    msg.copy(reactions = newReactions).also { updatedMsgForRoom = it }
                } else msg
            })
        }
        persistDmReactionSideEffects(recipientId, msgId, updatedReactions, updatedMsgForRoom)
    }

    fun toggleReactionOnDM(recipientId: String, msgId: String, emoji: String): Boolean {
        if (!core.guardWritable("Reacting to messages")) return false
        val reactorName = core._currentUser.value.name.ifBlank { core._currentUser.value.id }
        var added = false
        var updatedReactions: Map<String, Int>? = null
        var updatedMsgForRoom: ChatMessage? = null
        val reactionLimit = currentReactionLimit()
        core._dms.update { currentMap ->
            val thread = currentMap[recipientId] ?: return@update currentMap
            currentMap + (recipientId to thread.map { msg ->
                if (msg.id == msgId) {
                    val currentReactors = msg.userReactions[emoji].orEmpty()
                    val alreadyReacted = currentReactors.contains(reactorName)
                    if (!alreadyReacted && !msg.reactions.containsKey(emoji) && msg.reactions.size >= reactionLimit) return@map msg
                    val nextReactors = if (alreadyReacted) currentReactors - reactorName else currentReactors + reactorName
                    val nextCount = if (alreadyReacted) ((msg.reactions[emoji] ?: 0) - 1).coerceAtLeast(0) else (msg.reactions[emoji] ?: 0) + 1
                    added = !alreadyReacted
                    val cleanedReactions = (msg.reactions + (emoji to nextCount)).filterValues { it > 0 }
                    val cleanedUserReactions = if (nextReactors.isEmpty()) msg.userReactions - emoji else msg.userReactions + (emoji to nextReactors)
                    updatedReactions = cleanedReactions
                    msg.copy(reactions = cleanedReactions, userReactions = cleanedUserReactions).also { updatedMsgForRoom = it }
                } else msg
            })
        }
        persistDmReactionSideEffects(recipientId, msgId, updatedReactions, updatedMsgForRoom)
        return added
    }

    private fun persistDmReactionSideEffects(
        recipientId: String,
        msgId: String,
        updatedReactions: Map<String, Int>?,
        updatedMsgForRoom: ChatMessage?
    ) {
        if (core.isCloudSyncActive() && updatedReactions != null) {
            core.sessionIoScope.launch { core.supabaseRepo.updateDirectMessageReactions(msgId, updatedReactions) }
        }
        val ownerId = core.resolveCanonicalAccountId()
        if (!ownerId.isNullOrBlank() && core._sessionMode.value == SessionMode.AUTHENTICATED && updatedMsgForRoom != null) {
            core.roomDatabase?.let { db ->
                core.sessionIoScope.launch {
                    runCatching {
                        val existing = db.chatMessageDao().getMessageByIdForOwner(msgId, ownerId)
                        val ts = updatedMsgForRoom.timestampMillis.takeIf { it > 0L } ?: existing?.timestampMillis ?: System.currentTimeMillis()
                        val exp = updatedMsgForRoom.expiresAtMillis.takeIf { it > 0L } ?: existing?.expiresAtMillis ?: (ts + RepoCore.DM_EXPIRATION_MILLIS)
                        db.chatMessageDao().insertMessage(
                            LocalChatMessageEntity.fromChatMessage(recipientId, updatedMsgForRoom, ts, ownerId, exp)
                        )
                    }
                }
            }
        }
    }

    fun deleteDM(recipientId: String, msgId: String) {
        if (!core.guardWritable("Deleting messages")) return
        var threadPresent = false
        core._dms.update { currentMap ->
            val thread = currentMap[recipientId] ?: return@update currentMap
            threadPresent = true
            currentMap + (recipientId to thread.filter { it.id != msgId })
        }
        if (!threadPresent) return
        if (core.isCloudSyncActive()) core.sessionIoScope.launch { core.supabaseRepo.unsendDirectMessage(msgId) }
        val ownerId = core.resolveCanonicalAccountId() ?: return
        if (core._sessionMode.value != SessionMode.AUTHENTICATED) return
        core.roomDatabase?.let { db ->
            core.sessionIoScope.launch {
                try {
                    db.chatMessageDao().deleteMessageByIdForOwner(msgId, ownerId)
                } catch (e: Exception) {
                    Log.w("EchoTalkRepository", "Error deleting DM from Room: ${e.message}")
                }
            }
        }
    }

    fun updateDMText(recipientId: String, msgId: String, newText: String) {
        if (!core.guardWritable("Editing messages")) return
        var threadPresent = false
        core._dms.update { currentMap ->
            val thread = currentMap[recipientId] ?: return@update currentMap
            threadPresent = true
            currentMap + (recipientId to thread.map { if (it.id == msgId) it.copy(text = newText) else it })
        }
        if (!threadPresent) return
        if (core.isCloudSyncActive()) core.sessionIoScope.launch { core.supabaseRepo.editDirectMessage(msgId, newText) }
        val ownerId = core.resolveCanonicalAccountId() ?: return
        if (core._sessionMode.value != SessionMode.AUTHENTICATED) return
        core.roomDatabase?.let { db ->
            core.sessionIoScope.launch {
                try {
                    val entity = db.chatMessageDao().getMessageByIdForOwner(msgId, ownerId)
                    if (entity != null) db.chatMessageDao().insertMessage(entity.copy(text = newText))
                } catch (e: Exception) {
                    Log.w("EchoTalkRepository", "Error updating DM in Room: ${e.message}")
                }
            }
        }
    }

    fun clearDMs(recipientId: String) {
        if (!core.guardWritable("Clearing messages")) return
        core._dms.update { it + (recipientId to emptyList()) }
        val ownerId = core.resolveCanonicalAccountId() ?: return
        if (core._sessionMode.value != SessionMode.AUTHENTICATED) return
        core.roomDatabase?.let { db ->
            core.sessionIoScope.launch {
                try {
                    db.chatMessageDao().deleteConversationForOwner(recipientId, ownerId)
                } catch (e: Exception) {
                    Log.w("EchoTalkRepository", "Error clearing conversation from Room: ${e.message}")
                }
            }
        }
    }

    fun archiveConversation(partnerId: String) {
        if (!core.guardWritable("Archiving conversations")) return
        core._archivedPartnerIds.value = core._archivedPartnerIds.value + partnerId
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.updateConversationFlags(partnerId, archived = true) }
    }

    fun unarchiveConversation(partnerId: String) {
        if (!core.guardWritable("Unarchiving conversations")) return
        core._archivedPartnerIds.value = core._archivedPartnerIds.value - partnerId
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.updateConversationFlags(partnerId, archived = false) }
    }

    fun deleteConversation(partnerId: String): List<ChatMessage> {
        if (!core.guardWritable("Deleting conversations")) return emptyList()
        val deleted = core._dms.value[partnerId] ?: emptyList()
        clearDMs(partnerId)
        core._archivedPartnerIds.value = core._archivedPartnerIds.value - partnerId
        core._pinnedPartnerIds.value = core._pinnedPartnerIds.value - partnerId
        if (core.isCloudSyncActive()) {
            core.ioScope.launch { core.supabaseRepo.updateConversationFlags(partnerId, pinned = false, archived = false) }
        }
        if (core._activePartnerId.value == partnerId) core._activePartnerId.value = null
        return deleted
    }

    fun currentPinnedChatsLimit(): Int =
        PremiumRepository.peek()?.state?.value?.limits?.pinnedChats ?: Entitlements.FREE.limits.pinnedChats

    fun premiumPinnedChatsLimit(): Int = Entitlements.PREMIUM_DEFAULT_LIMITS.pinnedChats

    fun togglePinConversation(partnerId: String): Boolean {
        if (!core.guardWritable("Pinning conversations")) return core._pinnedPartnerIds.value.contains(partnerId)
        val currentlyPinned = core._pinnedPartnerIds.value.contains(partnerId)
        if (!currentlyPinned && core._pinnedPartnerIds.value.size >= currentPinnedChatsLimit()) return false
        val nextPinned = !currentlyPinned
        core._pinnedPartnerIds.value = if (currentlyPinned) core._pinnedPartnerIds.value - partnerId else core._pinnedPartnerIds.value + partnerId
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.updateConversationFlags(partnerId, pinned = nextPinned) }
        return nextPinned
    }

    fun pinConversation(partnerId: String) {
        if (!core.guardWritable("Pinning conversations")) return
        if (!core._pinnedPartnerIds.value.contains(partnerId) && core._pinnedPartnerIds.value.size >= currentPinnedChatsLimit()) return
        core._pinnedPartnerIds.value = core._pinnedPartnerIds.value + partnerId
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.updateConversationFlags(partnerId, pinned = true) }
    }

    fun unpinConversation(partnerId: String) {
        if (!core.guardWritable("Unpinning conversations")) return
        core._pinnedPartnerIds.value = core._pinnedPartnerIds.value - partnerId
        if (core.isCloudSyncActive()) core.ioScope.launch { core.supabaseRepo.updateConversationFlags(partnerId, pinned = false) }
    }

    fun toggleMuteConversation(partnerId: String): Boolean {
        if (!core.guardWritable("Muting conversations")) return core._mutedPartnerIds.value.contains(partnerId)
        val currentlyMuted = core._mutedPartnerIds.value.contains(partnerId)
        core._mutedPartnerIds.value = if (currentlyMuted) core._mutedPartnerIds.value - partnerId else core._mutedPartnerIds.value + partnerId
        return !currentlyMuted
    }

    fun togglePinMessage(conversationId: String, messageId: String): Boolean {
        if (!core.guardWritable("Pinning messages")) return false
        val currentSet = core._pinnedMessageIds.value[conversationId] ?: emptySet()
        val nextSet = if (currentSet.contains(messageId)) currentSet - messageId else currentSet + messageId
        core._pinnedMessageIds.update { it + (conversationId to nextSet) }
        return nextSet.contains(messageId)
    }

    fun toggleBookmarkMessage(conversationId: String, messageId: String): Boolean {
        if (!core.guardWritable("Bookmarking messages")) return false
        val currentSet = core._bookmarkedMessageIds.value[conversationId] ?: emptySet()
        val nextSet = if (currentSet.contains(messageId)) currentSet - messageId else currentSet + messageId
        core._bookmarkedMessageIds.update { it + (conversationId to nextSet) }
        return nextSet.contains(messageId)
    }

    fun setParticipantTyping(partnerId: String, isTyping: Boolean) {
        if (!core._settings.value.typingIndicators && isTyping) return
        core._typingParticipants.value = if (isTyping) core._typingParticipants.value + (partnerId to true) else core._typingParticipants.value - partnerId
    }

    fun setUserTyping(recipientId: String, isTyping: Boolean) {
        if (!core._settings.value.typingIndicators) {
            core._userTypingStates.value = core._userTypingStates.value - recipientId
            return
        }
        val wasTyping = core._userTypingStates.value[recipientId] == true
        core._userTypingStates.value = if (isTyping) core._userTypingStates.value + (recipientId to true) else core._userTypingStates.value - recipientId
        if (wasTyping != isTyping && core.isCloudSyncActive()) {
            core.sessionIoScope.launch { core.supabaseRepo.broadcastTypingIndicator(isTyping) }
        }
    }

    fun triggerSimulatedTyping(
        partnerId: String,
        durationMs: Long = 2500L,
        responseText: String? = null,
        onCacheIncoming: suspend (String, ChatMessage) -> Unit
    ) {
        if (!BuildConfig.DEBUG || !core._settings.value.typingIndicators) return
        val expectedOwner = core.resolveCanonicalAccountId()
        CoroutineScope(
            core.sessionJob + AppDispatchers.main + ResilienceGuardian.safeScopeExceptionHandler("EchoTalkRepoTyping")
        ).launch {
            setParticipantTyping(partnerId, true)
            delay(durationMs)
            setParticipantTyping(partnerId, false)
            if (!responseText.isNullOrBlank() && core.resolveCanonicalAccountId() == expectedOwner) {
                val user = core._users.value.find { it.id == partnerId }
                val nowMs = System.currentTimeMillis()
                val incoming = ChatMessage(
                    id = "msg-$nowMs",
                    sender = user?.name ?: "Partner",
                    text = responseText,
                    timestamp = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()),
                    status = "delivered",
                    expiresAtMillis = nowMs + RepoCore.DM_EXPIRATION_MILLIS
                )
                onCacheIncoming(partnerId, incoming)
            }
        }
    }

    fun restoreConversation(partnerId: String, messages: List<ChatMessage>) {
        val nowMs = System.currentTimeMillis()
        val unexpired = core.filterActiveUnexpiredMessages(messages, nowMs)
        core._dms.value = core._dms.value + (partnerId to unexpired)
        val ownerId = core.resolveCanonicalAccountId() ?: return
        if (core._sessionMode.value != SessionMode.AUTHENTICATED) return
        core.roomDatabase?.let { db ->
            core.sessionIoScope.launch {
                try {
                    val entities = unexpired.map {
                        LocalChatMessageEntity.fromChatMessage(
                            conversationId = partnerId,
                            msg = it,
                            timestampMillis = nowMs,
                            ownerAccountId = ownerId,
                            expiresAtMillis = if (it.expiresAtMillis > 0L) it.expiresAtMillis else nowMs + RepoCore.DM_EXPIRATION_MILLIS
                        )
                    }
                    db.chatMessageDao().insertMessages(entities)
                } catch (e: Exception) {
                    Log.w("EchoTalkRepository", "Error restoring conversation to Room: ${e.message}")
                }
            }
        }
    }
}

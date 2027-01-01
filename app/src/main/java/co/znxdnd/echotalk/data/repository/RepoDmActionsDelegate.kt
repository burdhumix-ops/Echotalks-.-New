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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal class RepoDmActionsDelegate(private val core: RepoCore) {

    private val typingExpiryJobs = ConcurrentHashMap<String, Job>()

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
                                if (RepoCore.matchesMessageIdentity(m, deliveredMsg)) {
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
                                        if (RepoCore.matchesMessageIdentity(m, deliveredMsg)) {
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
        maxOf(
            co.znxdnd.echotalk.data.chat.MessageReactionRules.MAX_REACTIONS_PER_USER_PER_MESSAGE,
            PremiumRepository.peek()?.state?.value?.limits?.reactions ?: Entitlements.FREE.limits.reactions
        )

    fun premiumReactionLimit(): Int = Entitlements.PREMIUM_DEFAULT_LIMITS.reactions

    private fun resolveDmReactorKey(msg: ChatMessage, emoji: String): String {
        val current = core._currentUser.value
        val idKey = current.id.ifBlank { "" }
        val nameKey = current.name.ifBlank { "" }
        val primary = idKey.ifBlank { nameKey.ifBlank { "me" } }
        val cleanEmoji = emoji.trim()
        val reactors = msg.userReactions[cleanEmoji].orEmpty()
        // Backward compatibility for legacy messages recorded under display name before key unification.
        return if (idKey.isNotBlank() && nameKey.isNotBlank() && !reactors.contains(idKey) && reactors.contains(nameKey)) {
            nameKey
        } else {
            primary
        }
    }

    fun addReactionToDM(recipientId: String, msgId: String, emoji: String) {
        if (!core.guardWritable("Reacting to messages")) return
        var previousMsg: ChatMessage? = null
        var updatedMsg: ChatMessage? = null
        core._dms.update { currentMap ->
            val thread = currentMap[recipientId] ?: return@update currentMap
            currentMap + (recipientId to thread.map { msg ->
                if (msg.id == msgId) {
                    previousMsg = msg
                    val reactorKey = resolveDmReactorKey(msg, emoji)
                    val outcome = co.znxdnd.echotalk.data.chat.MessageReactionRules.toggleReaction(
                        message = msg,
                        userId = reactorKey,
                        emoji = emoji,
                        nowMillis = System.currentTimeMillis(),
                        maxPerUser = co.znxdnd.echotalk.data.chat.MessageReactionRules.MAX_REACTIONS_PER_USER_PER_MESSAGE
                    )
                    // addReactionToDM is additive: if already reacted, keep it instead of toggling off
                    if (!outcome.added) msg else outcome.updatedMessage.also { updatedMsg = it }
                } else msg
            })
        }
        val finalMsg = updatedMsg ?: return
        persistDmReactionSideEffects(recipientId, msgId, finalMsg.reactions, finalMsg, previousMsg, emoji, added = true)
    }

    fun toggleReactionOnDM(recipientId: String, msgId: String, emoji: String): Boolean {
        if (!core.guardWritable("Reacting to messages")) return false
        var added = false
        var previousMsg: ChatMessage? = null
        var updatedMsg: ChatMessage? = null
        core._dms.update { currentMap ->
            val thread = currentMap[recipientId] ?: return@update currentMap
            currentMap + (recipientId to thread.map { msg ->
                if (msg.id == msgId) {
                    previousMsg = msg
                    val reactorKey = resolveDmReactorKey(msg, emoji)
                    val outcome = co.znxdnd.echotalk.data.chat.MessageReactionRules.toggleReaction(
                        message = msg,
                        userId = reactorKey,
                        emoji = emoji,
                        nowMillis = System.currentTimeMillis(),
                        maxPerUser = co.znxdnd.echotalk.data.chat.MessageReactionRules.MAX_REACTIONS_PER_USER_PER_MESSAGE
                    )
                    added = outcome.added
                    if (outcome.rejectedReason != null) {
                        core._lastReactionNotice.value = outcome.rejectedReason
                        msg
                    } else {
                        outcome.updatedMessage.also { updatedMsg = it }
                    }
                } else msg
            })
        }
        val finalMsg = updatedMsg ?: return false
        persistDmReactionSideEffects(recipientId, msgId, finalMsg.reactions, finalMsg, previousMsg, emoji, added)
        return added
    }

    private fun revertDmReactionOptimistic(
        recipientId: String,
        msgId: String,
        previousMsg: ChatMessage?,
        notice: String,
        expectedOwner: String? = core.resolveCanonicalAccountId()
    ) {
        if (expectedOwner != null && core.resolveCanonicalAccountId() != expectedOwner) return
        if (previousMsg != null) {
            core._dms.update { currentMap ->
                val thread = currentMap[recipientId] ?: return@update currentMap
                currentMap + (recipientId to thread.map { msg ->
                    if (msg.id == msgId) {
                        msg.copy(
                            reactions = previousMsg.reactions,
                            userReactions = previousMsg.userReactions,
                            reactionTimestamps = previousMsg.reactionTimestamps
                        )
                    } else msg
                })
            }
            if (!expectedOwner.isNullOrBlank() && core._sessionMode.value == SessionMode.AUTHENTICATED) {
                core.roomDatabase?.let { db ->
                    core.sessionIoScope.launch {
                        if (core.resolveCanonicalAccountId() != expectedOwner) return@launch
                        try {
                            val existing = db.chatMessageDao().getMessageByIdForOwner(msgId, expectedOwner)
                            val ts = previousMsg.timestampMillis.takeIf { it > 0L }
                                ?: existing?.timestampMillis
                                ?: System.currentTimeMillis()
                            val exp = previousMsg.expiresAtMillis.takeIf { it > 0L }
                                ?: existing?.expiresAtMillis
                                ?: (ts + RepoCore.DM_EXPIRATION_MILLIS)
                            db.chatMessageDao().insertMessage(
                                LocalChatMessageEntity.fromChatMessage(recipientId, previousMsg, ts, expectedOwner, exp)
                            )
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            Log.w("EchoTalkRepository", "Error reverting DM reaction in Room: ${e.message}")
                        }
                    }
                }
            }
        }
        core._lastReactionNotice.value = notice
    }

    private fun persistDmReactionSideEffects(
        recipientId: String,
        msgId: String,
        updatedReactions: Map<String, Int>?,
        updatedMsgForRoom: ChatMessage?,
        previousMsg: ChatMessage? = null,
        emoji: String = "",
        added: Boolean = true
    ) {
        val ownerId = core.resolveCanonicalAccountId()
        if (core._isOffline.value && core.isCloudSyncActive() && !ownerId.isNullOrBlank() && emoji.isNotBlank()) {
            val mgr = core.offlineQueueManager
            if (mgr != null) {
                core.sessionIoScope.launch {
                    try {
                        mgr.enqueueDmReaction(
                            partnerId = recipientId,
                            messageId = msgId,
                            emoji = emoji,
                            added = added,
                            ownerAccountId = ownerId,
                            reactionsSnapshot = updatedReactions
                        )
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        revertDmReactionOptimistic(recipientId, msgId, previousMsg, "Couldn't save reaction offline.", ownerId)
                    }
                }
            } else {
                revertDmReactionOptimistic(recipientId, msgId, previousMsg, "Offline queue unavailable. Reaction removed.", ownerId)
                return
            }
        } else if (core.isCloudSyncActive() && updatedReactions != null) {
            val expectedOwner = ownerId
            core.sessionIoScope.launch {
                val res = core.supabaseRepo.updateDirectMessageReactions(msgId, updatedReactions)
                if (res.isFailure) {
                    val err = res.exceptionOrNull()
                    if (err is kotlinx.coroutines.CancellationException) throw err
                    if (expectedOwner == core.resolveCanonicalAccountId()) {
                        revertDmReactionOptimistic(recipientId, msgId, previousMsg, "Reaction couldn't be sent. Removed.", expectedOwner)
                    }
                }
            }
        }
        if (!ownerId.isNullOrBlank() && core._sessionMode.value == SessionMode.AUTHENTICATED && updatedMsgForRoom != null) {
            core.roomDatabase?.let { db ->
                core.sessionIoScope.launch {
                    if (core.resolveCanonicalAccountId() != ownerId) return@launch
                    try {
                        val existing = db.chatMessageDao().getMessageByIdForOwner(msgId, ownerId)
                        val ts = updatedMsgForRoom.timestampMillis.takeIf { it > 0L } ?: existing?.timestampMillis ?: System.currentTimeMillis()
                        val exp = updatedMsgForRoom.expiresAtMillis.takeIf { it > 0L } ?: existing?.expiresAtMillis ?: (ts + RepoCore.DM_EXPIRATION_MILLIS)
                        db.chatMessageDao().insertMessage(
                            LocalChatMessageEntity.fromChatMessage(recipientId, updatedMsgForRoom, ts, ownerId, exp)
                        )
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Log.w("EchoTalkRepository", "Error persisting DM reaction in Room: ${e.message}")
                    }
                }
            }
        }
    }

    fun restrictUser(partnerId: String) {
        if (!core.guardWritable("Restricting user")) return
        core._restrictedPartnerIds.update { it + partnerId }
        core.persistChatSettingsForActiveOwner()
    }

    fun unrestrictUser(partnerId: String) {
        if (!core.guardWritable("Unrestricting user")) return
        core._restrictedPartnerIds.update { it - partnerId }
        core.persistChatSettingsForActiveOwner()
    }

    fun muteConversationForDuration(partnerId: String, durationMillis: Long?) {
        if (!core.guardWritable("Muting conversation")) return
        if (durationMillis == null) {
            core._mutedPartnerIds.update { it - partnerId }
            core._mutedUntilMillis.update { it - partnerId }
        } else {
            core._mutedPartnerIds.update { it + partnerId }
            val until = if (durationMillis == Long.MAX_VALUE) Long.MAX_VALUE else System.currentTimeMillis() + durationMillis
            core._mutedUntilMillis.update { it + (partnerId to until) }
        }
        core.persistChatSettingsForActiveOwner()
    }

    fun setChatNickname(partnerId: String, forMe: Boolean, nickname: String?) {
        if (!core.guardWritable("Updating nickname")) return
        val clean = nickname?.trim()?.take(48)?.ifEmpty { null }
        core._dmNicknames.update { map ->
            val current = map[partnerId] ?: (null to null)
            val next = if (forMe) (clean to current.second) else (current.first to clean)
            if (next.first == null && next.second == null) map - partnerId else map + (partnerId to next)
        }
        core.persistChatSettingsForActiveOwner()
    }

    fun setChatTheme(partnerId: String, themeId: String) {
        if (!core.guardWritable("Updating chat theme")) return
        core._dmChatThemes.update { it + (partnerId to themeId) }
        core.persistChatSettingsForActiveOwner()
    }

    fun setChatWallpaper(partnerId: String, wallpaperId: String) {
        if (!core.guardWritable("Updating chat wallpaper")) return
        core._dmChatWallpapers.update { it + (partnerId to wallpaperId) }
        core.persistChatSettingsForActiveOwner()
    }

    fun setDisappearingSeconds(partnerId: String, seconds: Int?) {
        if (!core.guardWritable("Updating disappearing messages")) return
        core._dmDisappearingSeconds.update { map ->
            if (seconds == null || seconds <= 0) map - partnerId else map + (partnerId to seconds)
        }
        core.persistChatSettingsForActiveOwner()
    }

    fun markPartnerReactionSeen(partnerId: String) {
        core._unseenReactionPartners.update { it - partnerId }
        core.persistChatSettingsForActiveOwner()
    }

    fun markPartnerHasUnseenReaction(partnerId: String) {
        core._unseenReactionPartners.update { it + partnerId }
        core.persistChatSettingsForActiveOwner()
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
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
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
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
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
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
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
        if (!core.guardWritable("Muting conversations")) return isConversationMuted(partnerId)
        val currentlyMuted = isConversationMuted(partnerId)
        if (currentlyMuted) {
            core._mutedPartnerIds.value = core._mutedPartnerIds.value - partnerId
            core._mutedUntilMillis.update { it - partnerId }
        } else {
            core._mutedPartnerIds.value = core._mutedPartnerIds.value + partnerId
            core._mutedUntilMillis.update { it + (partnerId to Long.MAX_VALUE) }
        }
        core.persistChatSettingsForActiveOwner()
        return !currentlyMuted
    }

    fun muteConversation(partnerId: String) {
        if (!core.guardWritable("Muting conversations")) return
        core._mutedPartnerIds.value = core._mutedPartnerIds.value + partnerId
        core._mutedUntilMillis.update { it + (partnerId to Long.MAX_VALUE) }
        core.persistChatSettingsForActiveOwner()
    }

    fun unmuteConversation(partnerId: String) {
        if (!core.guardWritable("Unmuting conversations")) return
        core._mutedPartnerIds.value = core._mutedPartnerIds.value - partnerId
        core._mutedUntilMillis.update { it - partnerId }
        core.persistChatSettingsForActiveOwner()
    }

    fun isConversationMuted(partnerId: String): Boolean {
        core.pruneExpiredMutesInMemory()
        return core._mutedPartnerIds.value.contains(partnerId)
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
        typingExpiryJobs.remove(partnerId)?.cancel()
        if (isTyping) {
            core._typingParticipants.value = core._typingParticipants.value + (partnerId to true)
            val expectedOwner = core.resolveCanonicalAccountId()
            val expiryJob = core.sessionIoScope.launch {
                delay(6_000L)
                if (expectedOwner == null || core.resolveCanonicalAccountId() == expectedOwner) {
                    core._typingParticipants.value = core._typingParticipants.value - partnerId
                }
            }
            typingExpiryJobs[partnerId] = expiryJob
        } else {
            core._typingParticipants.value = core._typingParticipants.value - partnerId
        }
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
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.w("EchoTalkRepository", "Error restoring conversation to Room: ${e.message}")
                }
            }
        }
    }
}

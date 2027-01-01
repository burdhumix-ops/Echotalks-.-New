package co.znxdnd.echotalk.ui.screens.dms

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import co.znxdnd.echotalk.ai.GeminiChatService
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.data.experience.ExperienceCoordinator
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.experience.MessageMoodTag
import co.znxdnd.echotalk.data.experience.Part4ToggleKeys
import co.znxdnd.echotalk.data.experience.ReplyLaterEntry
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.translation.OfflineTranslationManager
import co.znxdnd.echotalk.ui.components.EchoConfirmationController
import co.znxdnd.echotalk.ui.components.ForwardMessageDialog
import co.znxdnd.echotalk.ui.components.MessengerFloatingTray
import co.znxdnd.echotalk.ui.components.SafetyReportDialog
import co.znxdnd.echotalk.ui.components.media.GalleryTab
import co.znxdnd.echotalk.ui.components.media.SharedMediaGalleryDialog
import co.znxdnd.echotalk.ui.components.part4.ChatRewindSheet
import co.znxdnd.echotalk.ui.components.part4.MessageMoodPickerDialog
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import co.znxdnd.echotalk.ui.screens.BubbleAccent
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.launch

@Composable
internal fun DmChatActionsDialogsHost(
    activePartner: User,
    currentUser: User,
    users: List<User>,
    partnerThread: List<ChatMessage>,
    displayedMessages: List<ChatMessage>,
    currentPinnedIds: Set<String>,
    currentBookmarkedIds: Set<String>,
    blockedUsers: Set<String>,
    repository: EchoTalkRepository,
    personalizationManager: PersonalizationManager,
    part4Store: ExperiencePart4Store,
    part4Toggles: Map<String, Boolean>,
    moodTags: Map<String, MessageMoodTag>,
    aiService: GeminiChatService?,
    onOpenSafetyCenter: (() -> Unit)?,
    clipboardManager: ClipboardManager,
    snackbarHostState: SnackbarHostState,
    confirmationController: EchoConfirmationController,
    translatedCache: SnapshotStateMap<String, String>,
    dissolvingMessageIds: SnapshotStateList<String>,
    selectedMessageForMenu: ChatMessage?,
    onSelectedMessageForMenuChange: (ChatMessage?) -> Unit,
    onReplyToMessage: (ChatMessage) -> Unit,
    onEditMessage: (ChatMessage) -> Unit,
    messageToForward: ChatMessage?,
    onMessageToForwardChange: (ChatMessage?) -> Unit,
    moodTagTargetMsg: ChatMessage?,
    onMoodTagTargetMsgChange: (ChatMessage?) -> Unit,
    showRewindSheet: Boolean,
    onShowRewindSheetChange: (Boolean) -> Unit,
    showSharedMediaDialog: Boolean,
    sharedMediaInitialTab: GalleryTab,
    onShowSharedMediaDialogChange: (Boolean) -> Unit,
    showAccentPicker: Boolean,
    onShowAccentPickerChange: (Boolean) -> Unit,
    reportMessageTarget: ChatMessage?,
    onReportMessageTargetChange: (ChatMessage?) -> Unit,
    reportUserTarget: User?,
    onReportUserTargetChange: (User?) -> Unit,
    blockUserTarget: User?,
    onBlockUserTargetChange: (User?) -> Unit,
    onJumpToMessage: (String) -> Unit,
    onSendError: (String?) -> Unit,
    entitlements: Entitlements = Entitlements.FREE,
    onOpenPremium: (() -> Unit)? = null,
    onReactionLimitReached: ((Int, Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()

    if (selectedMessageForMenu != null) {
        val menuMsg = selectedMessageForMenu
        val isMsgFromMe = (menuMsg.sender == currentUser.name)
        val drawerPrefs = remember(context) { co.znxdnd.echotalk.data.local.EmojiDrawerPreferences.getInstance(context) }
        val drawerSnap by drawerPrefs.state.collectAsState()
        val repoSettings by repository.settings.collectAsState()
        MessengerFloatingTray(
            message = menuMsg,
            isMe = isMsgFromMe,
            entitlements = entitlements,
            onOpenPremium = onOpenPremium,
            usageCounts = drawerSnap.reactionUsageCounts,
            quickReactionEmoji = repoSettings.quickReactionEmoji,
            onReactionSelect = { emoji ->
                val added = repository.toggleReactionOnDM(activePartner.id, menuMsg.id, emoji)
                if (added) drawerPrefs.recordReactionUsed(emoji)
                confirmationController.show(if (added) "Reaction added." else "Reaction removed.")
                onSelectedMessageForMenuChange(null)
            },
            onReactionLongPress = { emoji ->
                val added = repository.toggleReactionOnDM(activePartner.id, menuMsg.id, emoji)
                if (added) drawerPrefs.recordReactionUsed(emoji)
                confirmationController.show(if (added) "Sent big $emoji reaction." else "Reaction removed.")
                onSelectedMessageForMenuChange(null)
            },
            onReply = {
                onReplyToMessage(menuMsg)
                onSelectedMessageForMenuChange(null)
            },
            onForward = {
                onMessageToForwardChange(menuMsg)
                onSelectedMessageForMenuChange(null)
            },
            onCopy = {
                clipboardManager.setText(AnnotatedString(menuMsg.text))
                confirmationController.show("Message copied.")
                onSelectedMessageForMenuChange(null)
            },
            onEdit = {
                onEditMessage(menuMsg)
                onSelectedMessageForMenuChange(null)
            },
            onUnsend = {
                dissolvingMessageIds.add(menuMsg.id)
                onSelectedMessageForMenuChange(null)
            },
            onDelete = {
                dissolvingMessageIds.add(menuMsg.id)
                onSelectedMessageForMenuChange(null)
            },
            isTranslated = translatedCache.containsKey(menuMsg.id),
            onTranslate = {
                if (translatedCache.containsKey(menuMsg.id)) {
                    translatedCache.remove(menuMsg.id)
                } else {
                    val translator = OfflineTranslationManager.getInstance(context)
                    coroutineScope.launch {
                        val res = translator.translate(
                            text = menuMsg.text,
                            onlineFallback = { srcText, tgt ->
                                aiService?.translateText("Translate to $tgt keeping natural chat tone. Return only the translation: $srcText")
                            }
                        )
                        res.onSuccess { translatedCache[menuMsg.id] = it.translatedText }
                            .onFailure { err ->
                                confirmationController.show(err.message ?: "Translation unavailable.")
                            }
                    }
                }
                onSelectedMessageForMenuChange(null)
            },
            onSaveMoment = {
                ExperienceCoordinator.getInstance(context)
                    .personalMomentsManager
                    .saveMessageMoment(
                        message = menuMsg,
                        sourceLabel = activePartner.name,
                        targetUserId = activePartner.id
                    )
                LivingCompanionController.getInstance(context).onMomentSavedContext()
                confirmationController.show("Saved to your Moments.")
            },
            onPin = {
                val isNowPinned = repository.togglePinMessage(activePartner.id, menuMsg.id)
                confirmationController.show(if (isNowPinned) "Message pinned to top." else "Message unpinned.")
                onSelectedMessageForMenuChange(null)
            },
            isPinned = currentPinnedIds.contains(menuMsg.id),
            onBookmark = {
                val isNowBookmarked = repository.toggleBookmarkMessage(activePartner.id, menuMsg.id)
                confirmationController.show(if (isNowBookmarked) "Saved to bookmarks." else "Removed from bookmarks.")
                onSelectedMessageForMenuChange(null)
            },
            isBookmarked = currentBookmarkedIds.contains(menuMsg.id),
            onTagMood = if (part4Toggles[Part4ToggleKeys.MESSAGE_MOOD_TAGS] == true) {
                {
                    onMoodTagTargetMsgChange(menuMsg)
                    onSelectedMessageForMenuChange(null)
                }
            } else null,
            onReplyLater = if (part4Toggles[Part4ToggleKeys.REPLY_LATER_REMINDERS] == true) {
                {
                    part4Store.addReplyLater(
                        ReplyLaterEntry(
                            partnerId = activePartner.id,
                            partnerName = activePartner.name,
                            messageId = menuMsg.id,
                            previewText = menuMsg.text.ifBlank { "Shared media" },
                            savedAtMs = System.currentTimeMillis()
                        )
                    )
                    confirmationController.show("Added to reply later.")
                    onSelectedMessageForMenuChange(null)
                }
            } else null,
            onReport = if (!isMsgFromMe) {
                {
                    onReportMessageTargetChange(menuMsg)
                    onSelectedMessageForMenuChange(null)
                }
            } else null,
            onPlayMusic = menuMsg.musicTrack?.let { track ->
                {
                    co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().toggleTrackPlayback(
                        track = track,
                        messageId = menuMsg.id,
                        conversationId = activePartner.id,
                        isPreviewMode = false
                    )
                    onSelectedMessageForMenuChange(null)
                }
            },
            onSaveToSaved = if (menuMsg.isMusic) {
                {
                    val savedNow = repository.toggleBookmarkMessage(activePartner.id, menuMsg.id)
                    confirmationController.show(if (savedNow) "Saved to Saved messages." else "Removed from Saved messages.")
                    onSelectedMessageForMenuChange(null)
                }
            } else null,
            onAddToProfile = menuMsg.musicTrack?.takeIf { !it.isOnlineOnly }?.let { track ->
                {
                    val uid = currentUser.id
                    onSelectedMessageForMenuChange(null)
                    coroutineScope.launch {
                        val existing = co.znxdnd.echotalk.ui.screens.profile.fetchProfileTracks(uid)
                            .getOrElse { err ->
                                confirmationController.show(err.message ?: "Could not add track to profile.")
                                return@launch
                            }
                        val mappedSource = if (track.sourceType == co.znxdnd.echotalk.data.model.MusicSourceType.UPLOADED) {
                            "upload"
                        } else {
                            "licensed"
                        }
                        val candidate = co.znxdnd.echotalk.ui.screens.profile.ProfileTrack(
                            title = track.title,
                            artist = track.artist,
                            artwork = track.thumbnailUrl,
                            source = mappedSource,
                            trackRef = track.previewAudioUrl?.takeIf { it.isNotBlank() } ?: track.videoId,
                            durationMs = (track.durationSeconds.coerceAtLeast(1) * 1000L)
                        )
                        co.znxdnd.echotalk.ui.screens.profile.addTrackToProfile(uid, existing, candidate)
                            .onSuccess {
                                confirmationController.show("Added to profile.")
                            }
                            .onFailure { err ->
                                confirmationController.show(err.message ?: "Could not add track to profile.")
                            }
                    }
                }
            },
            onDismiss = { onSelectedMessageForMenuChange(null) }
        )
    }

    if (moodTagTargetMsg != null) {
        MessageMoodPickerDialog(
            currentTag = moodTags[moodTagTargetMsg.id],
            onSelectTag = { chosen ->
                part4Store.setMoodTag(moodTagTargetMsg.id, chosen)
                onMoodTagTargetMsgChange(null)
            },
            onDismiss = { onMoodTagTargetMsgChange(null) }
        )
    }

    if (showRewindSheet) {
        val anchors = remember(displayedMessages) {
            ExperiencePart4Store.computeDateAnchors(displayedMessages)
        }
        ChatRewindSheet(
            anchors = anchors,
            onSelectAnchor = { anchor ->
                onShowRewindSheetChange(false)
                onJumpToMessage(anchor.firstMessageId)
            },
            onDismiss = { onShowRewindSheetChange(false) }
        )
    }

    if (showSharedMediaDialog) {
        SharedMediaGalleryDialog(
            partner = activePartner,
            messages = partnerThread,
            pinnedMessageIds = currentPinnedIds,
            bookmarkedMessageIds = currentBookmarkedIds,
            initialTab = sharedMediaInitialTab,
            onDismiss = { onShowSharedMediaDialogChange(false) },
            onJumpToMessage = onJumpToMessage,
            onDeleteMessages = { ids ->
                ids.forEach { repository.deleteDM(activePartner.id, it) }
                confirmationController.show("${ids.size} items removed.")
            }
        )
    }

    if (messageToForward != null) {
        ForwardMessageDialog(
            message = messageToForward,
            users = users,
            currentUserId = currentUser.id,
            onForwardTo = { targetUser ->
                val (success, err) = repository.forwardMessage(
                    targetRecipientId = targetUser.id,
                    originalMessage = messageToForward
                )
                if (success) {
                    EchoHapticManager.getInstance(context).performMessageSent(view)
                    SoundEffectManager.getInstance(context).playSendMessage()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            message = "Message forwarded to ${targetUser.name}",
                            duration = SnackbarDuration.Short
                        )
                    }
                } else if (err != null) {
                    onSendError(err)
                }
                onMessageToForwardChange(null)
            },
            onDismiss = { onMessageToForwardChange(null) }
        )
    }

    if (showAccentPicker) {
        Dialog(onDismissRequest = { onShowAccentPickerChange(false) }) {
            Surface(
                modifier = Modifier.width(280.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Chat Bubble Color Accent", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    BubbleAccent.entries.forEach { accent ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    personalizationManager.setPersonalDmBubbleColor(accent.color)
                                    onShowAccentPickerChange(false)
                                    confirmationController.show("Changes saved.")
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(accent.color))
                            Text(accent.title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }

    if (reportMessageTarget != null) {
        val target = reportMessageTarget
        var isSubmittingReport by remember(target.id) { mutableStateOf(false) }
        var reportError by remember(target.id) { mutableStateOf<String?>(null) }

        SafetyReportDialog(
            title = "Report Message",
            subtitle = "This message and up to 5 surrounding messages before and after it will be reviewed by our team.",
            isSubmitting = isSubmittingReport,
            errorMessage = reportError,
            submitButtonTestTag = "dm_report_submit_button",
            onDismiss = { onReportMessageTargetChange(null) },
            onSubmit = { selectedReasonCode, reportNote ->
                isSubmittingReport = true
                reportError = null
                coroutineScope.launch {
                    val isImg = !target.mediaUrl.isNullOrBlank() &&
                        (target.isDoodle || target.mediaUrl.startsWith("http") || target.mediaUrl.startsWith("/"))
                    val result = repository.submitSafetyVaultReport(
                        subjectUserId = activePartner.id,
                        reasonCode = selectedReasonCode,
                        itemKind = if (isImg) "image" else "text",
                        itemRef = target.mediaUrl?.takeIf { it.isNotBlank() } ?: target.id,
                        itemText = target.text.ifBlank { reportNote },
                        contextKind = "dm",
                        messageId = target.id,
                        partnerId = activePartner.id
                    )
                    isSubmittingReport = false
                    result.onSuccess {
                        onReportMessageTargetChange(null)
                        confirmationController.show(
                            message = VaultReasonCodes.REPORT_CONFIRMATION_MESSAGE,
                            actionLabel = if (onOpenSafetyCenter != null) "See your reports" else null,
                            onAction = { onOpenSafetyCenter?.invoke() }
                        )
                    }.onFailure { err ->
                        reportError = err.message ?: "Could not submit report."
                    }
                }
            }
        )
    }

    if (reportUserTarget != null) {
        val targetUser = reportUserTarget
        var isSubmittingReport by remember(targetUser.id) { mutableStateOf(false) }
        var reportError by remember(targetUser.id) { mutableStateOf<String?>(null) }

        SafetyReportDialog(
            title = "Report ${targetUser.name}",
            subtitle = "Select a safety reason to send this report to our review team:",
            isSubmitting = isSubmittingReport,
            errorMessage = reportError,
            submitButtonTestTag = "dm_header_report_submit_button",
            onDismiss = { onReportUserTargetChange(null) },
            onSubmit = { selectedReasonCode, reportNote ->
                isSubmittingReport = true
                reportError = null
                coroutineScope.launch {
                    val result = repository.submitSafetyVaultReport(
                        subjectUserId = targetUser.id,
                        reasonCode = selectedReasonCode,
                        itemKind = "text",
                        itemRef = "dm:${targetUser.id}",
                        itemText = reportNote.ifBlank { "DM user report on @${targetUser.handle.removePrefix("@")}" },
                        contextKind = "dm",
                        partnerId = targetUser.id
                    )
                    isSubmittingReport = false
                    result.onSuccess {
                        onReportUserTargetChange(null)
                        confirmationController.show(
                            message = VaultReasonCodes.REPORT_CONFIRMATION_MESSAGE,
                            actionLabel = if (onOpenSafetyCenter != null) "See your reports" else null,
                            onAction = { onOpenSafetyCenter?.invoke() }
                        )
                    }.onFailure { err ->
                        reportError = err.message ?: "Could not submit report."
                    }
                }
            }
        )
    }

    if (blockUserTarget != null) {
        val targetUser = blockUserTarget
        val alreadyBlocked = blockedUsers.contains(targetUser.id)
        AlertDialog(
            onDismissRequest = { onBlockUserTargetChange(null) },
            title = {
                Text(
                    text = if (alreadyBlocked) "Unblock ${targetUser.name}?" else "Block ${targetUser.name}?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = if (alreadyBlocked) {
                        "They will be able to message and call you again."
                    } else {
                        "They won't be able to send you messages or calls."
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (alreadyBlocked) {
                            repository.unblockUser(targetUser.id)
                            coroutineScope.launch {
                                showUndoWithCommit(
                                    hostState = snackbarHostState,
                                    message = "${targetUser.name} unblocked",
                                    onRestore = { repository.blockUser(targetUser.id) },
                                    onCommit = {}
                                )
                            }
                        } else {
                            repository.blockUser(targetUser.id)
                            coroutineScope.launch {
                                showUndoWithCommit(
                                    hostState = snackbarHostState,
                                    message = "${targetUser.name} blocked",
                                    onRestore = { repository.unblockUser(targetUser.id) },
                                    onCommit = {}
                                )
                            }
                        }
                        onBlockUserTargetChange(null)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dm_header_block_confirm_button")
                ) {
                    Text(if (alreadyBlocked) "Unblock" else "Block")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { onBlockUserTargetChange(null) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

package co.znxdnd.echotalk.ui.screens.dms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.view.View
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.audio.VoiceNoteRecorder
import co.znxdnd.echotalk.data.drafts.DraftsRepository
import co.znxdnd.echotalk.data.media.MediaBatchSender
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaImportCoordinator
import co.znxdnd.echotalk.data.media.MediaStagingUiState
import co.znxdnd.echotalk.data.media.MediaPrecacheCoordinator
import co.znxdnd.echotalk.data.media.MediaStagingPresentation
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.translation.AiQuotaExhaustedDialog
import co.znxdnd.echotalk.translation.TranslationLine
import co.znxdnd.echotalk.ui.components.EchoConfirmationController
import co.znxdnd.echotalk.ui.components.PermissionRationaleDialog
import co.znxdnd.echotalk.ui.components.design.SuggestionFadeContainer
import co.znxdnd.echotalk.ui.components.TelegramInputBar
import co.znxdnd.echotalk.ui.components.media.InlineMediaStagingStrip
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun DmConversationComposer(
    context: Context,
    view: View,
    activePartnerRef: User,
    dmDraftKey: String,
    messageText: String,
    onMessageTextChange: (String) -> Unit,
    onClearPendingRestoreDraft: () -> Unit,
    replyingToMessage: ChatMessage?,
    onClearReply: () -> Unit,
    editingMessage: ChatMessage?,
    onClearEdit: () -> Unit,
    isSendViewOnce: Boolean,
    onToggleViewOnce: () -> Unit,
    onResetViewOnce: () -> Unit,
    isInputBlocked: Boolean,
    isRecording: Boolean,
    onRecordingChange: (Boolean) -> Unit,
    recordDuration: Int,
    liveVoiceLevel: Float,
    voiceRecorder: VoiceNoteRecorder,
    isAuroraPulse: Boolean,
    smartReplyChips: List<String>,
    dmMediaConfig: MediaImportConfig,
    dmMediaCoordinator: MediaImportCoordinator,
    dmMediaState: MediaStagingUiState,
    dmGalleryPicker: ActivityResultLauncher<PickVisualMediaRequest>,
    micPermissionLauncher: ActivityResultLauncher<String>,
    showMicRationale: Boolean,
    onShowMicRationaleChange: (Boolean) -> Unit,
    isPageTranslationOn: Boolean,
    entitlements: Entitlements,
    livePreviewText: String?,
    showAiQuotaDialog: Boolean,
    onDismissAiQuotaDialog: () -> Unit,
    onOpenPremium: (() -> Unit)?,
    repository: EchoTalkRepository,
    personalizationManager: PersonalizationManager,
    precacheCoordinator: MediaPrecacheCoordinator,
    draftsRepo: DraftsRepository,
    confirmationController: EchoConfirmationController,
    coroutineScope: CoroutineScope,
    onSendError: (String?) -> Unit,
    onToggleStickerDrawer: () -> Unit,
    onOpenPhotoEditor: () -> Unit,
    onOpenDoodle: () -> Unit,
    onToggleGamePicker: () -> Unit,
    onOpenMusicPicker: () -> Unit,
    onOpenScheduleSheet: () -> Unit,
    isEmojiDrawerOpen: Boolean = false,
    onToggleEmojiDrawer: (() -> Unit)? = null
) {
    SuggestionFadeContainer(visible = smartReplyChips.isNotEmpty() && !isInputBlocked && !isRecording) {
        Row(
            modifier = Modifier.fillMaxWidth().testTag("dm_smart_replies_row").padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            smartReplyChips.forEachIndexed { idx, chip ->
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .testTag("dm_smart_reply_chip_$idx")
                        .clickable {
                            if (!repository.isDuplicateSubmission("dm:${activePartnerRef.id}", chip)) {
                                val (ok, err) = repository.sendDM(recipientId = activePartnerRef.id, text = chip)
                                if (ok) {
                                    EchoHapticManager.getInstance(context).performMessageSent(view)
                                    SoundEffectManager.getInstance(context).playSendMessage()
                                } else {
                                    onSendError(err)
                                    confirmationController.show(err ?: "Something went wrong. Try again.")
                                }
                            }
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = chip,
                        fontSize = EchoTypeScale.minFontSize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    fun sendRecordedVoiceNote() {
        coroutineScope.launch {
            val recorded = voiceRecorder.stopAndSave()
            if (recorded != null) {
                val uploadRes = repository.uploadChatAudioFile(recorded.filePath)
                val uploadErr = uploadRes.exceptionOrNull()
                if (uploadErr != null) {
                    repository.recordFailedDM(
                        recipientId = activePartnerRef.id,
                        text = "Voice message (${recorded.formattedDuration})",
                        mediaUrl = recorded.filePath,
                        isAudio = true,
                        audioDuration = recorded.formattedDuration,
                        audioWaveform = recorded.waveform
                    )
                    onSendError(uploadErr.message)
                    EchoHapticManager.getInstance(context).performAlertReceived(view)
                } else {
                    val (ok, err) = repository.sendDM(
                        recipientId = activePartnerRef.id,
                        text = "Voice message (${recorded.formattedDuration})",
                        mediaUrl = uploadRes.getOrNull() ?: recorded.filePath,
                        isAudio = true,
                        audioDuration = recorded.formattedDuration,
                        audioWaveform = recorded.waveform
                    )
                    if (ok) {
                        EchoHapticManager.getInstance(context).performMessageSent(view)
                        SoundEffectManager.getInstance(context).playSendMessage()
                    } else {
                        repository.recordFailedDM(
                            recipientId = activePartnerRef.id,
                            text = "Voice message (${recorded.formattedDuration})",
                            mediaUrl = recorded.filePath,
                            isAudio = true,
                            audioDuration = recorded.formattedDuration,
                            audioWaveform = recorded.waveform
                        )
                        onSendError(err)
                    }
                }
            } else {
                confirmationController.show("Voice note too short.")
            }
        }
    }

    TelegramInputBar(
        messageText = messageText,
        onMessageChange = { newText ->
            onMessageTextChange(newText)
            personalizationManager.saveDmDraft(activePartnerRef.id, newText)
            precacheCoordinator.syncDmDraft(activePartnerRef.id, newText)
            repository.setUserTyping(activePartnerRef.id, newText.isNotBlank())
        },
        onOpenGallery = {
            dmGalleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        },
        isEmojiDrawerOpen = isEmojiDrawerOpen,
        onToggleEmojiDrawer = onToggleEmojiDrawer ?: onToggleStickerDrawer,
        suggestionStripContent = if (!isInputBlocked && !isRecording && messageText.length >= 2) {
            {
                val suggestedEmojis = androidx.compose.runtime.remember(messageText) {
                    co.znxdnd.echotalk.data.chat.EmojiCatalog.suggestForTyping(messageText, maxResults = 6)
                }
                val stickerManager = androidx.compose.runtime.remember(context) {
                    co.znxdnd.echotalk.data.stickers.TelegramStickerManager.getInstance(context)
                }
                val suggestedStickers = androidx.compose.runtime.remember(messageText) {
                    val token = messageText.trimEnd().substringAfterLast(' ').trim().lowercase()
                    if (token.length < 3) emptyList()
                    else stickerManager.getAllPacks().flatMap { it.stickers }
                        .filter { it.label.lowercase().contains(token) }
                        .take(3)
                }
                if (suggestedEmojis.isNotEmpty() || suggestedStickers.isNotEmpty()) {
                    androidx.compose.foundation.lazy.LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("dm_emoji_suggestion_strip"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(suggestedEmojis.size) { idx ->
                            val emoji = suggestedEmojis[idx]
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val lastSpace = messageText.trimEnd().lastIndexOf(' ')
                                        val prefix = if (lastSpace >= 0) messageText.substring(0, lastSpace + 1) else ""
                                        val updated = "$prefix$emoji "
                                        onMessageTextChange(updated)
                                        personalizationManager.saveDmDraft(activePartnerRef.id, updated)
                                        co.znxdnd.echotalk.data.local.EmojiDrawerPreferences.getInstance(context)
                                            .recordRecentEmoji(emoji)
                                    }
                                    .testTag("dm_suggest_emoji_$idx")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(emoji, fontSize = 18.sp)
                                }
                            }
                        }
                        items(suggestedStickers.size) { idx ->
                            val sticker = suggestedStickers[idx]
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val (ok, err) = repository.sendDM(
                                            recipientId = activePartnerRef.id,
                                            text = sticker.emoji,
                                            mediaUrl = sticker.mediaUrl,
                                            isSticker = true,
                                            stickerPackId = sticker.packId
                                        )
                                        if (ok) {
                                            EchoHapticManager.getInstance(context).performMessageSent(view)
                                            SoundEffectManager.getInstance(context).playSendMessage()
                                            onMessageTextChange("")
                                            personalizationManager.saveDmDraft(activePartnerRef.id, "")
                                        } else {
                                            onSendError(err)
                                        }
                                    }
                                    .testTag("dm_suggest_sticker_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(sticker.emoji, fontSize = 15.sp)
                                    Text(sticker.label, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        } else null,
        hasStagedMedia = dmMediaState.hasAnyItems,
        extraOverlayContent = if (dmMediaState.hasAnyItems || isRecording) {
            {
                if (dmMediaState.hasAnyItems) {
                    InlineMediaStagingStrip(
                        state = dmMediaState,
                        config = dmMediaConfig,
                        onOpenStagingSheet = { dmMediaCoordinator.setPresentation(MediaStagingPresentation.SHEET) },
                        onOpenFullScreenStudio = { idx ->
                            dmMediaCoordinator.selectIndex(idx)
                            dmMediaCoordinator.setPresentation(MediaStagingPresentation.FULLSCREEN_STUDIO)
                        },
                        onAddMore = { dmGalleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                        onRemoveItem = dmMediaCoordinator::removeItem,
                        onClearAll = dmMediaCoordinator::clearAll
                    )
                }
                if (isRecording) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = echoAdaptiveSurfaceColor(AuroraGlassTint.PINK, MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                                val mins = recordDuration / 60
                                val secs = recordDuration % 60
                                Text(
                                    text = "REC $mins:${secs.toString().padStart(2, '0')}",
                                    color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isAuroraPulse) AuroraPulseInkPrimary.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.14f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(liveVoiceLevel.coerceIn(0.08f, 1f))
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFEF4444))
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        onRecordingChange(false)
                                        voiceRecorder.cancelRecording()
                                        confirmationController.show("Voice note discarded.")
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Cancel Recording", tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                                }
                                Button(
                                    onClick = {
                                        onRecordingChange(false)
                                        sendRecordedVoiceNote()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Send", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        } else null,
        onSendMessage = {
            if (dmMediaState.hasAnyItems) {
                if (!dmMediaState.isSendingBatch) {
                    val replyTarget = replyingToMessage
                    val draftFallback = messageText
                    coroutineScope.launch {
                        val res = MediaBatchSender.sendStagedBatch(
                            context = context,
                            coordinator = dmMediaCoordinator,
                            repository = repository,
                            sourceKind = "dm",
                            partnerId = activePartnerRef.id,
                            fallbackCaptionText = draftFallback,
                            replyTo = replyTarget
                        )
                        if (res.sentCount > 0) {
                            EchoHapticManager.getInstance(context).performMessageSent(view)
                            SoundEffectManager.getInstance(context).playSendMessage()
                            if (res.failedCount == 0) {
                                onMessageTextChange("")
                                personalizationManager.saveDmDraft(activePartnerRef.id, "")
                                onClearPendingRestoreDraft()
                                draftsRepo.delete(dmDraftKey)
                                onResetViewOnce()
                                onClearReply()
                                onSendError(null)
                            }
                        }
                        if (!res.firstError.isNullOrBlank()) {
                            onSendError(res.firstError)
                            EchoHapticManager.getInstance(context).performAlertReceived(view)
                        }
                    }
                }
            } else if (messageText.isNotBlank()) {
                repository.setUserTyping(activePartnerRef.id, false)
                val editingTarget = editingMessage
                if (editingTarget != null) {
                    repository.updateDMText(activePartnerRef.id, editingTarget.id, messageText.trim())
                    EchoHapticManager.getInstance(context).performPixelConfirm(view)
                    onMessageTextChange("")
                    personalizationManager.saveDmDraft(activePartnerRef.id, "")
                    onClearPendingRestoreDraft()
                    coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                    onClearEdit()
                    confirmationController.show("Changes saved.")
                } else {
                    val trimmedBody = messageText.trim()
                    val replyTarget = replyingToMessage
                    if (!repository.isDuplicateSubmission("dm:${activePartnerRef.id}", trimmedBody)) {
                        val (ok, err) = repository.sendDM(
                            recipientId = activePartnerRef.id,
                            text = trimmedBody,
                            isViewOnce = isSendViewOnce,
                            replyToId = replyTarget?.id,
                            replyToSender = replyTarget?.sender,
                            replyToText = replyTarget?.text?.take(140)
                        )
                        if (ok) {
                            EchoHapticManager.getInstance(context).performMessageSent(view)
                            SoundEffectManager.getInstance(context).playSendMessage()
                            onMessageTextChange("")
                            personalizationManager.saveDmDraft(activePartnerRef.id, "")
                            onClearPendingRestoreDraft()
                            coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                            onResetViewOnce()
                            onClearReply()
                            onSendError(null)
                        } else {
                            EchoHapticManager.getInstance(context).performAlertReceived(view)
                            val failed = repository.recordFailedDM(
                                recipientId = activePartnerRef.id,
                                text = trimmedBody,
                                isViewOnce = isSendViewOnce,
                                replyToId = replyTarget?.id,
                                replyToSender = replyTarget?.sender,
                                replyToText = replyTarget?.text
                            )
                            onMessageTextChange("")
                            personalizationManager.saveDmDraft(activePartnerRef.id, "")
                            onClearPendingRestoreDraft()
                            coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                            onResetViewOnce()
                            onClearReply()
                            onSendError(err)
                            confirmationController.show(
                                message = err ?: "Something went wrong. Try again.",
                                actionLabel = "Retry",
                                onAction = {
                                    val retryRes = repository.retryFailedDM(activePartnerRef.id, failed.id)
                                    if (!retryRes.first) {
                                        onSendError(retryRes.second ?: "Retry failed.")
                                        EchoHapticManager.getInstance(context).performAlertReceived(view)
                                    } else {
                                        onSendError(null)
                                        EchoHapticManager.getInstance(context).performMessageSent(view)
                                        SoundEffectManager.getInstance(context).playSendMessage()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        },
        onSendLike = {
            if (!repository.isDuplicateSubmission("dm:${activePartnerRef.id}", "👍")) {
                val (ok, err) = repository.sendDM(recipientId = activePartnerRef.id, text = "👍")
                if (ok) {
                    EchoHapticManager.getInstance(context).performMessageSent(view)
                    SoundEffectManager.getInstance(context).playSendMessage()
                } else {
                    onSendError(err)
                    confirmationController.show(err ?: "Something went wrong. Try again.")
                }
            }
        },
        onOpenStickerDrawer = onToggleStickerDrawer,
        isSendViewOnce = isSendViewOnce,
        onToggleViewOnce = {
            onToggleViewOnce()
            if (dmMediaState.hasAnyItems) dmMediaCoordinator.setAllViewOnce(!isSendViewOnce)
        },
        onOpenPhotoEditor = onOpenPhotoEditor,
        onOpenDoodle = onOpenDoodle,
        onToggleVoiceRecording = {
            if (isRecording) {
                onRecordingChange(false)
                sendRecordedVoiceNote()
            } else {
                val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    MusicPlaybackManager.getInstance().onVoiceRecordingOrCallStarted()
                    if (voiceRecorder.startRecording()) {
                        onRecordingChange(true)
                        EchoHapticManager.getInstance(context).performPixelClick(view)
                    } else {
                        confirmationController.show("Unable to access microphone.")
                    }
                } else {
                    onShowMicRationaleChange(true)
                }
            }
        },
        isRecording = isRecording,
        onOpenGameChallenge = onToggleGamePicker,
        onOpenMusicPicker = onOpenMusicPicker,
        onOpenSchedule = onOpenScheduleSheet,
        isInputBlocked = isInputBlocked,
        placeholder = if (editingMessage != null) "Edit message..." else "Message ${activePartnerRef.name}...",
        replyingToText = replyingToMessage?.let { "${it.sender}: ${it.text.take(40)}" },
        onCancelReply = onClearReply,
        editingMessageText = editingMessage?.let { it.text.take(40) },
        onCancelEdit = {
            onClearEdit()
            onMessageTextChange("")
            personalizationManager.saveDmDraft(activePartnerRef.id, "")
            onClearPendingRestoreDraft()
            coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
        }
    )

    if (isPageTranslationOn && entitlements.isPremium) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp)) {
            TranslationLine(translation = livePreviewText)
        }
    }

    if (showAiQuotaDialog) {
        AiQuotaExhaustedDialog(
            onSeePremium = {
                onDismissAiQuotaDialog()
                if (onOpenPremium != null) {
                    onOpenPremium()
                } else {
                    confirmationController.show("Open Settings → Premium to unlock 100 AI translations a day.")
                }
            },
            onDismiss = onDismissAiQuotaDialog
        )
    }

    if (showMicRationale) {
        PermissionRationaleDialog(
            title = stringResource(R.string.permission_mic_title),
            body = stringResource(R.string.permission_mic_body),
            dialogTestTag = "dm_mic_rationale_dialog",
            continueTestTag = "dm_mic_rationale_continue",
            dismissTestTag = "dm_mic_rationale_not_now",
            onContinue = {
                onShowMicRationaleChange(false)
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { onShowMicRationaleChange(false) }
        )
    }
}

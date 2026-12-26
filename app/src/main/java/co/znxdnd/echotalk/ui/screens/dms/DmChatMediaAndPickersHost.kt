package co.znxdnd.echotalk.ui.screens.dms

import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.data.editor.EditorMediaKind
import co.znxdnd.echotalk.data.media.MediaBatchSender
import co.znxdnd.echotalk.data.media.MediaImportCoordinator
import co.znxdnd.echotalk.data.media.MediaStagingUiState
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.MusicTrackCodec
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.scheduling.ScheduledMessageStore
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.LimitKey
import co.znxdnd.echotalk.premium.limit
import co.znxdnd.echotalk.premium.premiumTargetLimit
import co.znxdnd.echotalk.ui.components.DoodleCanvasDialog
import co.znxdnd.echotalk.ui.components.EchoConfirmationController
import co.znxdnd.echotalk.ui.components.MediaLightboxDialog
import co.znxdnd.echotalk.ui.components.MusicPickerSheet
import co.znxdnd.echotalk.ui.components.PhotoEditorDialog
import co.znxdnd.echotalk.ui.components.TelegramStickerDrawer
import co.znxdnd.echotalk.ui.components.ViewOnceViewerDialog
import co.znxdnd.echotalk.ui.components.media.MediaStagingOverlayHost
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.screens.editor.EditorScreenDialog
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DmChatMediaAndPickersHost(
    activePartner: User,
    currentUser: User,
    partnerThread: List<ChatMessage>,
    messageText: String,
    replyingToMessage: ChatMessage?,
    repository: EchoTalkRepository,
    scheduledMessageStore: ScheduledMessageStore,
    dmMediaCoordinator: MediaImportCoordinator,
    dmMediaState: MediaStagingUiState,
    dmGalleryPicker: ActivityResultLauncher<PickVisualMediaRequest>,
    confirmationController: EchoConfirmationController,
    showStickerDrawer: Boolean,
    onDismissStickerDrawer: () -> Unit,
    showMusicPickerDialog: Boolean,
    onDismissMusicPickerDialog: () -> Unit,
    showPhotoEditorDialog: Boolean,
    editorInitialUri: Uri?,
    onClosePhotoEditor: () -> Unit,
    showScheduleSheet: Boolean,
    onDismissScheduleSheet: () -> Unit,
    activeMediaLightboxMessage: ChatMessage?,
    onOpenEditorWithUri: (Uri) -> Unit,
    onDismissMediaLightbox: () -> Unit,
    onReportMessageFromViewer: (ChatMessage) -> Unit,
    showDoodleDialog: Boolean,
    onDismissDoodleDialog: () -> Unit,
    activeViewOnceMessage: ChatMessage?,
    onDismissViewOnce: () -> Unit,
    onClearComposerAfterBatchSend: () -> Unit,
    onClearComposerAfterSchedule: () -> Unit,
    onSendError: (String?) -> Unit,
    entitlements: Entitlements = Entitlements.FREE,
    onOpenPremium: (() -> Unit)? = null,
    onScheduledLimitReached: ((Int, Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()

    if (showStickerDrawer) {
        TelegramStickerDrawer(
            entitlements = entitlements,
            onOpenPremium = onOpenPremium,
            onSendSticker = { sticker ->
                val (ok, err) = repository.sendDM(
                    recipientId = activePartner.id,
                    text = sticker.emoji,
                    mediaUrl = sticker.mediaUrl,
                    isSticker = true,
                    stickerPackId = sticker.packId
                )
                if (ok) {
                    EchoHapticManager.getInstance(context).performMessageSent(view)
                    SoundEffectManager.getInstance(context).playSendMessage()
                } else {
                    onSendError(err)
                }
            },
            onSendGif = { gif ->
                val (ok, err) = repository.sendDM(
                    recipientId = activePartner.id,
                    text = gif.title,
                    mediaUrl = gif.mediaUrl,
                    isGif = true
                )
                if (ok) {
                    EchoHapticManager.getInstance(context).performMessageSent(view)
                    SoundEffectManager.getInstance(context).playSendMessage()
                } else {
                    onSendError(err)
                }
            },
            onSendEmoji = { emoji ->
                val (ok, err) = repository.sendDM(recipientId = activePartner.id, text = emoji)
                if (ok) {
                    EchoHapticManager.getInstance(context).performMessageSent(view)
                    SoundEffectManager.getInstance(context).playSendMessage()
                } else {
                    onSendError(err)
                }
            },
            onDismiss = onDismissStickerDrawer
        )
    }

    if (showMusicPickerDialog) {
        MusicPickerSheet(
            onDismiss = onDismissMusicPickerDialog,
            onTrackSelected = { track ->
                val (ok, err) = repository.sendDM(
                    recipientId = activePartner.id,
                    text = MusicTrackCodec.toTransportText(track),
                    mediaUrl = track.thumbnailUrl,
                    audioDuration = track.formattedDuration(),
                    isMusic = true,
                    musicTrack = track
                )
                if (ok) {
                    EchoHapticManager.getInstance(context).performMessageSent(view)
                    SoundEffectManager.getInstance(context).playSendMessage()
                    onSendError(null)
                } else {
                    onSendError(err)
                    confirmationController.show(err ?: "Could not share track.")
                }
            }
        )
    }

    MediaStagingOverlayHost(
        coordinator = dmMediaCoordinator,
        primaryActionLabel = "Send",
        onAddMore = {
            dmGalleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        },
        onPrimarySend = {
            val replyTarget = replyingToMessage
            val draftFallback = messageText
            if (dmMediaState.hasAnyItems && !dmMediaState.isSendingBatch) {
                coroutineScope.launch {
                    val res = MediaBatchSender.sendStagedBatch(
                        context = context,
                        coordinator = dmMediaCoordinator,
                        repository = repository,
                        sourceKind = "dm",
                        partnerId = activePartner.id,
                        fallbackCaptionText = draftFallback,
                        replyTo = replyTarget
                    )
                    if (res.sentCount > 0) {
                        EchoHapticManager.getInstance(context).performMessageSent(view)
                        SoundEffectManager.getInstance(context).playSendMessage()
                        if (res.failedCount == 0) {
                            onClearComposerAfterBatchSend()
                        }
                    }
                    if (!res.firstError.isNullOrBlank()) {
                        onSendError(res.firstError)
                        EchoHapticManager.getInstance(context).performAlertReceived(view)
                    }
                }
            }
        }
    )

    if (showPhotoEditorDialog && editorInitialUri != null) {
        EditorScreenDialog(
            initialUri = editorInitialUri,
            mediaKind = EditorMediaKind.PHOTO,
            purpose = "chat",
            primaryActionLabel = "Send",
            onExportComplete = { renderedPath, _, _ ->
                onClosePhotoEditor()
                coroutineScope.launch {
                    val intake = repository.uploadChatImageWithSafetyIntake(
                        context = context,
                        localPathOrUri = renderedPath,
                        sourceKind = "dm",
                        partnerId = activePartner.id
                    )
                    intake.onSuccess { res ->
                        if (res.blocked) {
                            onSendError(res.message ?: "Delivery blocked due to safety policy.")
                            EchoHapticManager.getInstance(context).performAlertReceived(view)
                        } else {
                            val (ok, err) = repository.sendDM(
                                recipientId = activePartner.id,
                                text = "Studio Edited Photo",
                                mediaUrl = res.mediaUrl ?: renderedPath,
                                isViewOnce = false,
                                safetyCaseId = res.caseId,
                                safetyBlurred = res.blurred
                            )
                            if (ok) {
                                EchoHapticManager.getInstance(context).performMessageSent(view)
                                SoundEffectManager.getInstance(context).playSendMessage()
                                onSendError(null)
                            } else {
                                repository.recordFailedDM(recipientId = activePartner.id, text = "Studio Edited Photo", mediaUrl = renderedPath)
                                onSendError(err ?: "Could not send photo.")
                                EchoHapticManager.getInstance(context).performAlertReceived(view)
                            }
                        }
                    }.onFailure { err ->
                        repository.recordFailedDM(recipientId = activePartner.id, text = "Studio Edited Photo", mediaUrl = renderedPath)
                        onSendError(err.message ?: "Could not upload image.")
                        EchoHapticManager.getInstance(context).performAlertReceived(view)
                    }
                }
            },
            onDismiss = onClosePhotoEditor
        )
    } else if (showPhotoEditorDialog) {
        PhotoEditorDialog(
            initialImageUri = null,
            onSend = { viewOnce ->
                val (ok, err) = repository.sendDM(
                    recipientId = activePartner.id,
                    text = if (viewOnce) "View Once Edited Photo" else "Edited Photo",
                    mediaUrl = "edited_photo",
                    isViewOnce = viewOnce
                )
                if (ok) {
                    EchoHapticManager.getInstance(context).performMessageSent(view)
                    SoundEffectManager.getInstance(context).playSendMessage()
                    onSendError(null)
                } else {
                    onSendError(err ?: "Could not send photo.")
                    EchoHapticManager.getInstance(context).performAlertReceived(view)
                }
            },
            onSendRendered = { viewOnce, renderedPath ->
                if (!renderedPath.isNullOrBlank()) {
                    coroutineScope.launch {
                        val intake = repository.uploadChatImageWithSafetyIntake(
                            context = context,
                            localPathOrUri = renderedPath,
                            sourceKind = "dm",
                            partnerId = activePartner.id
                        )
                        intake.onSuccess { res ->
                            if (res.blocked) {
                                onSendError(res.message ?: "Delivery blocked due to safety policy.")
                                EchoHapticManager.getInstance(context).performAlertReceived(view)
                            } else {
                                val caption = if (viewOnce) "View Once Studio Photo" else "Studio Edited Photo"
                                val (ok, err) = repository.sendDM(
                                    recipientId = activePartner.id,
                                    text = caption,
                                    mediaUrl = res.mediaUrl ?: renderedPath,
                                    isViewOnce = viewOnce,
                                    safetyCaseId = res.caseId,
                                    safetyBlurred = res.blurred
                                )
                                if (ok) {
                                    EchoHapticManager.getInstance(context).performMessageSent(view)
                                    SoundEffectManager.getInstance(context).playSendMessage()
                                    onSendError(null)
                                } else {
                                    repository.recordFailedDM(recipientId = activePartner.id, text = caption, mediaUrl = renderedPath, isViewOnce = viewOnce)
                                    onSendError(err ?: "Could not send photo.")
                                    EchoHapticManager.getInstance(context).performAlertReceived(view)
                                }
                            }
                        }.onFailure { err ->
                            val caption = if (viewOnce) "View Once Studio Photo" else "Studio Edited Photo"
                            repository.recordFailedDM(recipientId = activePartner.id, text = caption, mediaUrl = renderedPath, isViewOnce = viewOnce)
                            onSendError(err.message ?: "Could not upload image.")
                            EchoHapticManager.getInstance(context).performAlertReceived(view)
                        }
                    }
                } else {
                    val (ok, err) = repository.sendDM(
                        recipientId = activePartner.id,
                        text = if (viewOnce) "View Once Studio Photo" else "Studio Edited Photo",
                        mediaUrl = "edited_photo",
                        isViewOnce = viewOnce
                    )
                    if (ok) {
                        EchoHapticManager.getInstance(context).performMessageSent(view)
                        SoundEffectManager.getInstance(context).playSendMessage()
                        onSendError(null)
                    } else {
                        onSendError(err ?: "Could not send photo.")
                        EchoHapticManager.getInstance(context).performAlertReceived(view)
                    }
                }
            },
            onDismiss = onClosePhotoEditor
        )
    }

    if (showScheduleSheet) {
        var scheduleError by remember { mutableStateOf<String?>(null) }
        var showCustomTimePicker by remember { mutableStateOf(false) }
        val timePickerState = rememberTimePickerState(
            initialHour = (LocalTime.now().hour + 1) % 24,
            initialMinute = LocalTime.now().minute
        )
        ModalBottomSheet(
            onDismissRequest = onDismissScheduleSheet,
            containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Schedule message",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (messageText.isBlank()) {
                    Text(
                        text = "Type a message in the composer first, then choose a time to send it.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "\"${messageText.trim().take(80)}\"",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                scheduleError?.let { err ->
                    Text(text = err, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }

                val scheduleAt: (Long) -> Unit = { targetMs ->
                    coroutineScope.launch {
                        val maxAllowed = entitlements.limit(LimitKey.SCHEDULED_MESSAGES)
                        val existingCount = scheduledMessageStore.getAll().size
                        if (existingCount >= maxAllowed && messageText.isNotBlank()) {
                            onDismissScheduleSheet()
                            onScheduledLimitReached?.invoke(
                                maxAllowed,
                                entitlements.premiumTargetLimit(LimitKey.SCHEDULED_MESSAGES)
                            )
                            return@launch
                        }
                        val res = scheduledMessageStore.schedule(
                            conversationId = activePartner.id,
                            senderName = currentUser.name,
                            text = messageText,
                            sendAtMillis = targetMs,
                            maxAllowed = maxAllowed
                        )
                        res.onSuccess {
                            onClearComposerAfterSchedule()
                            onDismissScheduleSheet()
                            confirmationController.show("Message scheduled.")
                        }.onFailure { e ->
                            scheduleError = e.message ?: "Could not schedule message."
                        }
                    }
                }

                val zone = ZoneId.systemDefault()
                val laterTodayMs = remember {
                    val now = ZonedDateTime.now(zone)
                    val evening = LocalDate.now(zone).atTime(18, 0).atZone(zone)
                    if (evening.isAfter(now.plusMinutes(5))) evening.toInstant().toEpochMilli()
                    else now.plusHours(3).toInstant().toEpochMilli()
                }
                val tomorrowMorningMs = remember {
                    LocalDate.now(zone).plusDays(1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { scheduleAt(laterTodayMs) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Later today", fontWeight = FontWeight.Medium)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { scheduleAt(tomorrowMorningMs) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Tomorrow morning", fontWeight = FontWeight.Medium)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { showCustomTimePicker = !showCustomTimePicker }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.EditCalendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Pick a time", fontWeight = FontWeight.Medium)
                    }
                }

                if (showCustomTimePicker) {
                    TimePicker(state = timePickerState)
                    Button(
                        onClick = {
                            val now = ZonedDateTime.now(zone)
                            var candidate = LocalDate.now(zone)
                                .atTime(timePickerState.hour, timePickerState.minute)
                                .atZone(zone)
                            if (!candidate.isAfter(now)) {
                                candidate = candidate.plusDays(1)
                            }
                            scheduleAt(candidate.toInstant().toEpochMilli())
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Schedule at chosen time")
                    }
                }
            }
        }
    }

    if (activeMediaLightboxMessage != null) {
        val targetMsg = activeMediaLightboxMessage
        val photoMessages = remember(partnerThread) {
            partnerThread.filter {
                val mUrl = it.mediaUrl
                !it.isViewOnce && !it.isAudio && !it.isSticker && !it.isMusic &&
                    !mUrl.isNullOrBlank() &&
                    (mUrl.startsWith("/") || mUrl.startsWith("http") || mUrl.startsWith("content://") || mUrl.startsWith("file://"))
            }
        }
        val viewerItems = remember(photoMessages, targetMsg) {
            val list = if (photoMessages.any { it.id == targetMsg.id }) photoMessages else listOf(targetMsg)
            list.mapNotNull { m ->
                val url = m.mediaUrl ?: return@mapNotNull null
                MediaViewerItem(
                    id = m.id,
                    imageUrl = url,
                    caption = m.text.takeIf { it.isNotBlank() },
                    collectionKind = "moment",
                    collectionRefId = m.id
                )
            }
        }
        val initialIdx = viewerItems.indexOfFirst { it.id == targetMsg.id }.coerceAtLeast(0)
        if (viewerItems.isNotEmpty()) {
            MediaViewer(
                items = viewerItems,
                initialIndex = initialIdx,
                onDismiss = onDismissMediaLightbox,
                onReport = { item ->
                    val matched = partnerThread.firstOrNull { it.id == item.id } ?: targetMsg
                    onDismissMediaLightbox()
                    onReportMessageFromViewer(matched)
                }
            )
        } else {
            MediaLightboxDialog(
                message = targetMsg,
                onDismiss = onDismissMediaLightbox,
                onEditInStudio = { pathOrUrl ->
                    onDismissMediaLightbox()
                    val parsed = if (pathOrUrl.startsWith("/")) {
                        Uri.fromFile(File(pathOrUrl))
                    } else {
                        Uri.parse(pathOrUrl)
                    }
                    onOpenEditorWithUri(parsed)
                }
            )
        }
    }

    if (showDoodleDialog) {
        DoodleCanvasDialog(
            recipientName = activePartner.name,
            onDismiss = onDismissDoodleDialog,
            onSendDoodle = { viewOnce, strokeCount ->
                val (ok, err) = repository.sendDM(
                    recipientId = activePartner.id,
                    text = if (viewOnce) "View Once Doodle Artwork" else "Doodle Artwork ($strokeCount strokes)",
                    isDoodle = true,
                    isViewOnce = viewOnce
                )
                if (ok) {
                    EchoHapticManager.getInstance(context).performMessageSent(view)
                    SoundEffectManager.getInstance(context).playSendMessage()
                    onSendError(null)
                } else {
                    onSendError(err ?: "Could not send doodle.")
                    EchoHapticManager.getInstance(context).performAlertReceived(view)
                }
            },
            onSendRenderedDoodle = { viewOnce, strokeCount, renderedPath ->
                if (!renderedPath.isNullOrBlank()) {
                    coroutineScope.launch {
                        val caption = if (viewOnce) "View Once Studio Artwork" else "Studio Artwork ($strokeCount strokes)"
                        val intake = repository.uploadChatImageWithSafetyIntake(
                            context = context,
                            localPathOrUri = renderedPath,
                            sourceKind = "dm",
                            partnerId = activePartner.id,
                            isDoodle = true
                        )
                        intake.onSuccess { res ->
                            if (res.blocked) {
                                onSendError(res.message ?: "Delivery blocked due to safety policy.")
                                EchoHapticManager.getInstance(context).performAlertReceived(view)
                            } else {
                                val (ok, err) = repository.sendDM(
                                    recipientId = activePartner.id,
                                    text = caption,
                                    mediaUrl = res.mediaUrl ?: renderedPath,
                                    isDoodle = true,
                                    isViewOnce = viewOnce,
                                    safetyCaseId = res.caseId,
                                    safetyBlurred = res.blurred
                                )
                                if (ok) {
                                    EchoHapticManager.getInstance(context).performMessageSent(view)
                                    SoundEffectManager.getInstance(context).playSendMessage()
                                    onSendError(null)
                                } else {
                                    repository.recordFailedDM(recipientId = activePartner.id, text = caption, mediaUrl = renderedPath, isDoodle = true, isViewOnce = viewOnce)
                                    onSendError(err ?: "Could not send doodle.")
                                    EchoHapticManager.getInstance(context).performAlertReceived(view)
                                }
                            }
                        }.onFailure { err ->
                            repository.recordFailedDM(recipientId = activePartner.id, text = caption, mediaUrl = renderedPath, isDoodle = true, isViewOnce = viewOnce)
                            onSendError(err.message ?: "Could not upload doodle.")
                            EchoHapticManager.getInstance(context).performAlertReceived(view)
                        }
                    }
                } else {
                    val (ok, err) = repository.sendDM(
                        recipientId = activePartner.id,
                        text = if (viewOnce) "View Once Studio Artwork" else "Studio Artwork ($strokeCount strokes)",
                        mediaUrl = renderedPath,
                        isDoodle = true,
                        isViewOnce = viewOnce
                    )
                    if (ok) {
                        EchoHapticManager.getInstance(context).performMessageSent(view)
                        SoundEffectManager.getInstance(context).playSendMessage()
                        onSendError(null)
                    } else {
                        onSendError(err ?: "Could not send doodle.")
                        EchoHapticManager.getInstance(context).performAlertReceived(view)
                    }
                }
            }
        )
    }

    if (activeViewOnceMessage != null) {
        ViewOnceViewerDialog(
            senderName = activeViewOnceMessage.sender,
            mediaUrl = activeViewOnceMessage.mediaUrl,
            onBurned = { repository.openViewOnce(activePartner.id, activeViewOnceMessage.id) },
            onDismiss = onDismissViewOnce
        )
    }
}

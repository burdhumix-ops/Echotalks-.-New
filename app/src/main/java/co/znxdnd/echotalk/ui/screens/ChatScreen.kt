package co.znxdnd.echotalk.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import co.znxdnd.echotalk.utils.MessageTimelineUtils
import co.znxdnd.echotalk.ui.components.JumpToLatestButton
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.SubcomposeAsyncImage
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.audio.VoiceNoteRecorder
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.DoodleCanvasDialog
import co.znxdnd.echotalk.ui.components.ForwardMessageDialog
import co.znxdnd.echotalk.ui.components.IosChatBubble
import co.znxdnd.echotalk.ui.components.IosMessageInputDock
import co.znxdnd.echotalk.ui.components.ListenTogetherBanner
import co.znxdnd.echotalk.ui.components.MediaLightboxDialog
import co.znxdnd.echotalk.ui.components.MessengerFloatingTray
import co.znxdnd.echotalk.ui.components.MusicPickerSheet
import co.znxdnd.echotalk.ui.components.PhotoEditorDialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.znxdnd.echotalk.data.media.MediaBatchSender
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.media.MediaStagingPresentation
import co.znxdnd.echotalk.data.media.rememberMediaImportCoordinator
import co.znxdnd.echotalk.ui.components.media.InlineMediaStagingStrip
import co.znxdnd.echotalk.ui.components.media.MediaStagingOverlayHost
import co.znxdnd.echotalk.ui.components.ViewOnceViewerDialog
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * iOS-inspired Material 3 ChatScreen with grouped message bubbles, translucent frosted header,
 * keyword search pill, attachment icon & drawer (Photo Picker, Pro Studio, Sketch, View-Once),
 * voice note recording, media lightbox, and conversation drawer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    repository: EchoTalkRepository = EchoTalkRepository.getInstance(),
    recipientId: String = "",
    recipientName: String = "",
    recipientAvatar: String = "",
    onBack: (() -> Unit)? = null,
    onViewProfile: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val soundEffectManager = remember(context) { SoundEffectManager.getInstance(context) }
    val hapticManager = remember(context) { EchoHapticManager.getInstance(context) }
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val liveVoiceLevel by voiceRecorder.liveLevel.collectAsState()

    val currentUser by repository.currentUser.collectAsState()
    val users by repository.users.collectAsState()
    val localDms by repository.dms.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedMessageForMenu by remember { mutableStateOf<ChatMessage?>(null) }
    var messageToForward by remember { mutableStateOf<ChatMessage?>(null) }
    var lightboxMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var viewOnceMessage by remember { mutableStateOf<ChatMessage?>(null) }

    val experienceCoordinator = remember(context) {
        co.znxdnd.echotalk.data.experience.ExperienceCoordinator.getInstance(context)
    }
    val personalizationConfig by experienceCoordinator.personalizationManager.config.collectAsState()
    val expSettingsRepo = remember(context) {
        co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository.getInstance(context)
    }
    val expToggles by expSettingsRepo.toggles.collectAsState()
    val startersSwitchOn = co.znxdnd.echotalk.data.experience.ExperienceFeatureRules.isEnabled(
        expToggles,
        co.znxdnd.echotalk.data.experience.ExperienceToggleKeys.CONVERSATION_STARTERS
    )
    var messageText by remember(recipientId) {
        mutableStateOf(experienceCoordinator.conversationManager.loadDmDraft(recipientId))
    }
    LaunchedEffect(recipientId) {
        expSettingsRepo.load()
    }
    val typingParticipants by repository.typingParticipants.collectAsState()
    val isPartnerTyping = typingParticipants[recipientId] == true
    val conversationMessages = localDms[recipientId].orEmpty()
    var isViewOnce by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var showPhotoEditor by remember { mutableStateOf(false) }
    var photoEditorInitialUri by remember { mutableStateOf<Uri?>(null) }
    var showSketchDialog by remember { mutableStateOf(false) }
    var showMusicPicker by remember { mutableStateOf(false) }

    val mediaImportConfig = remember {
        MediaImportConfig(maxItems = 10, allowVideo = true, allowViewOnce = true, allowInlineStripMinimize = true)
    }
    val mediaCoordinator = rememberMediaImportCoordinator(config = mediaImportConfig)
    val mediaStagingState by mediaCoordinator.state.collectAsStateWithLifecycle()

    var replyingToMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }

    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }

    var showChatDrawer by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSoundMuted by remember { mutableStateOf(soundEffectManager.isMuted()) }

    var lastSeenIncomingMessageId by remember { mutableStateOf<String?>(null) }
    var hasInitializedList by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.cancelRecording()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording) {
                delay(1000)
                recordSeconds += 1
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            hapticManager.performPixelClick(view)
            mediaCoordinator.enqueueUris(uris, MediaStagingPresentation.SHEET)
            showAttachmentMenu = false
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceRecorder.startRecording()) {
                isRecording = true
                hapticManager.performPixelClick(view)
            } else {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Unable to start microphone recording")
                }
            }
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Microphone permission required for voice notes")
            }
        }
    }

    BackHandler(enabled = mediaStagingState.presentation != MediaStagingPresentation.HIDDEN || showMusicPicker || showAttachmentMenu || isSearchActive || showChatDrawer || onBack != null) {
        when {
            mediaStagingState.presentation == MediaStagingPresentation.FULLSCREEN_STUDIO -> {
                mediaCoordinator.setPresentation(MediaStagingPresentation.SHEET)
            }
            mediaStagingState.presentation == MediaStagingPresentation.SHEET -> {
                mediaCoordinator.setPresentation(MediaStagingPresentation.INLINE_STRIP)
            }
            mediaStagingState.presentation == MediaStagingPresentation.INLINE_STRIP -> {
                mediaCoordinator.clearAll()
            }
            showMusicPicker -> showMusicPicker = false
            showAttachmentMenu -> showAttachmentMenu = false
            isSearchActive -> {
                isSearchActive = false
                searchQuery = ""
            }
            showChatDrawer -> showChatDrawer = false
            else -> onBack?.invoke()
        }
    }

    val localMessages = localDms[recipientId] ?: emptyList()
    val combinedMessages = remember(localMessages) {
        if (localMessages.all { it.timestampMillis == 0L }) {
            localMessages
        } else {
            localMessages.sortedWith(compareBy<ChatMessage> { if (it.timestampMillis > 0L) it.timestampMillis else Long.MAX_VALUE })
        }
    }

    LaunchedEffect(combinedMessages) {
        if (combinedMessages.isNotEmpty()) {
            val latest = combinedMessages.last()
            if (hasInitializedList && latest.sender != currentUser.name && latest.id != lastSeenIncomingMessageId) {
                soundEffectManager.playReceiveMessage()
            }
            if (latest.sender != currentUser.name) {
                lastSeenIncomingMessageId = latest.id
            }
            repository.markDmConversationRead(recipientId, latest.id)
            hasInitializedList = true
        }
    }

    val displayedMessages = remember(combinedMessages, searchQuery) {
        if (searchQuery.isBlank()) combinedMessages
        else combinedMessages.filter { it.text.contains(searchQuery, ignoreCase = true) }
    }

    val timelineItems = remember(displayedMessages) {
        MessageTimelineUtils.computeTimelineItems(displayedMessages)
    }

    val isNearBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            if (total == 0) true
            else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= total - 3
            }
        }
    }

    var unreadWhileScrolledUp by remember(recipientId) { mutableIntStateOf(0) }
    var previousMessageCount by remember(recipientId) { mutableIntStateOf(0) }
    var hasScrolledInitially by remember(recipientId) { mutableStateOf(false) }

    LaunchedEffect(isNearBottom) {
        if (isNearBottom) unreadWhileScrolledUp = 0
    }

    LaunchedEffect(displayedMessages.size, searchQuery) {
        if (displayedMessages.isEmpty()) {
            previousMessageCount = 0
            return@LaunchedEffect
        }
        val latest = displayedMessages.last()
        val delta = (displayedMessages.size - previousMessageCount).coerceAtLeast(0)
        if (!hasScrolledInitially) {
            listState.scrollToItem(displayedMessages.lastIndex)
            hasScrolledInitially = true
        } else if (isNearBottom || latest.sender == currentUser.name) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
            unreadWhileScrolledUp = 0
        } else if (delta > 0 && latest.sender != currentUser.name) {
            unreadWhileScrolledUp += delta
        }
        previousMessageCount = displayedMessages.size
    }

    fun sendStagedMediaBatch() {
        if (isSending || !mediaStagingState.hasAnyItems) return
        isSending = true
        val replyTarget = replyingToMessage
        val fallbackCaption = messageText.trim()
        coroutineScope.launch {
            val result = MediaBatchSender.sendStagedBatch(
                context = context,
                coordinator = mediaCoordinator,
                repository = repository,
                sourceKind = "dm",
                partnerId = recipientId,
                fallbackCaptionText = fallbackCaption,
                replyTo = replyTarget
            )
            isSending = false
            if (result.sentCount > 0) {
                hapticManager.performMessageSent(view)
                soundEffectManager.playSendMessage()
                if (result.failedCount == 0) {
                    messageText = ""
                    experienceCoordinator.conversationManager.onDmSent(recipientId)
                    replyingToMessage = null
                    isViewOnce = false
                    showAttachmentMenu = false
                }
            }
            if (!result.firstError.isNullOrBlank()) {
                snackbarHostState.showSnackbar(result.firstError)
            }
        }
    }

    fun sendCurrentMessage() {
        if (mediaStagingState.hasAnyItems) {
            sendStagedMediaBatch()
            return
        }
        val trimmed = messageText.trim()
        if (trimmed.isBlank() || isSending) return

        val editingTarget = editingMessage
        if (editingTarget != null && trimmed.isNotBlank()) {
            repository.updateDMText(recipientId, editingTarget.id, trimmed)
            hapticManager.performPixelConfirm(view)
            messageText = ""
            editingMessage = null
            return
        }

        isSending = true
        val replyTarget = replyingToMessage
        coroutineScope.launch {
            val (ok, err) = repository.sendDM(
                recipientId = recipientId,
                text = trimmed,
                isViewOnce = isViewOnce,
                mediaUrl = null,
                replyToId = replyTarget?.id,
                replyToSender = replyTarget?.sender,
                replyToText = replyTarget?.text
            )
            isSending = false
            if (ok) {
                hapticManager.performMessageSent(view)
                soundEffectManager.playSendMessage()
                messageText = ""
                repository.setUserTyping(recipientId, false)
                experienceCoordinator.conversationManager.onDmSent(recipientId)
                replyingToMessage = null
                isViewOnce = false
                showAttachmentMenu = false
            } else if (!err.isNullOrBlank()) {
                snackbarHostState.showSnackbar(err)
            }
        }
    }

    val primaryGlow = MaterialTheme.colorScheme.primary

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_screen"),
        containerColor = echoScaffoldContainerColor(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = echoAdaptiveSurfaceColor(
                    AuroraGlassTint.CYAN,
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                ),
                tonalElevation = if (ThemeManager.colors.isGlassyAtmospheric) 0.dp else 2.dp
            ) {
                Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onViewProfile?.invoke(recipientId) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Box(modifier = Modifier.size(38.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary,
                                                    MaterialTheme.colorScheme.secondary
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (recipientAvatar.isNotBlank()) {
                                        SubcomposeAsyncImage(
                                            model = co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest(
                                                data = recipientAvatar,
                                                width = 48.dp
                                            ),
                                            contentDescription = recipientName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                            error = {
                                                Text(
                                                    text = recipientName.take(1).uppercase(),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    fontSize = 15.sp
                                                )
                                            }
                                        )
                                    } else {
                                        Text(
                                            text = recipientName.take(1).uppercase(),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontSize = 15.sp
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(1.5.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF34C759))
                                )
                            }

                            Column {
                                Text(
                                    text = recipientName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isPartnerTyping) "typing..." else "Active now",
                                    fontSize = 11.sp,
                                    color = if (isPartnerTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                val partnerUser = users.firstOrNull { it.id == recipientId } ?: User(
                                    id = recipientId,
                                    name = recipientName,
                                    handle = "@${recipientName.lowercase().replace(Regex("[^a-z0-9_]"), "").take(10).ifBlank { "user" }}",
                                    country = "Global",
                                    countryCode = "GL",
                                    gender = "Non-Binary",
                                    age = 24,
                                    online = true,
                                    isFriend = true,
                                    avatarUrl = recipientAvatar
                                )
                                CallController.getInstance().startOutgoingCall(partnerUser, CallType.AUDIO)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_audio_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = "Audio Call",
                                tint = Color(0xFF10B981)
                            )
                        }

                        IconButton(
                            onClick = {
                                val partnerUser = users.firstOrNull { it.id == recipientId } ?: User(
                                    id = recipientId,
                                    name = recipientName,
                                    handle = "@${recipientName.lowercase().replace(Regex("[^a-z0-9_]"), "").take(10).ifBlank { "user" }}",
                                    country = "Global",
                                    countryCode = "GL",
                                    gender = "Non-Binary",
                                    age = 24,
                                    online = true,
                                    isFriend = true,
                                    avatarUrl = recipientAvatar
                                )
                                CallController.getInstance().startOutgoingCall(partnerUser, CallType.VIDEO)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_video_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = "Video Call",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = {
                                isSearchActive = !isSearchActive
                                if (!isSearchActive) searchQuery = ""
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_search_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search Messages",
                                tint = if (isSearchActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = {
                                val nextState = !showChatDrawer
                                showChatDrawer = nextState
                                if (nextState) {
                                    soundEffectManager.playOpenDrawer()
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_drawer_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open Chat Drawer",
                                tint = if (showChatDrawer) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isSearchActive,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                TextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = {
                                        Text("Search in conversation...", fontSize = 13.sp)
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("chat_search_input"),
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent
                                    )
                                )
                                if (searchQuery.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${displayedMessages.size}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { searchQuery = "" }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear Search",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )

                    ListenTogetherBanner(
                        conversationId = repository.resolveMusicSyncConversationId(recipientId),
                        partnerId = recipientId,
                        partnerName = recipientName
                    )
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                IosMessageInputDock(
                    messageText = messageText,
                    onMessageChange = {
                        messageText = it
                        experienceCoordinator.conversationManager.onDmDraftChanged(recipientId, it)
                        repository.setUserTyping(recipientId, it.isNotBlank())
                    },
                    onSendMessage = { sendCurrentMessage() },
                showAttachmentMenu = showAttachmentMenu,
                onToggleAttachmentMenu = {
                    hapticManager.performTelegramDmContextMenu(view)
                    showAttachmentMenu = !showAttachmentMenu
                },
                onPickPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onOpenPhotoStudio = {
                    showAttachmentMenu = false
                    photoEditorInitialUri = mediaStagingState.activeItem?.activeUri
                    showPhotoEditor = true
                },
                onOpenSketchCanvas = {
                    showAttachmentMenu = false
                    showSketchDialog = true
                },
                onOpenMusicPicker = {
                    showAttachmentMenu = false
                    showMusicPicker = true
                    soundEffectManager.playOpenDrawer()
                },
                isViewOnce = isViewOnce,
                onToggleViewOnce = {
                    isViewOnce = !isViewOnce
                    if (mediaStagingState.hasAnyItems) {
                        mediaCoordinator.setAllViewOnce(isViewOnce)
                    }
                },
                pendingAttachmentUri = null,
                onEditPendingAttachment = {
                    mediaCoordinator.setPresentation(MediaStagingPresentation.SHEET)
                },
                onClearPendingAttachment = { mediaCoordinator.clearAll() },
                hasStagedMedia = mediaStagingState.hasAnyItems,
                stagedOverlayContent = {
                    InlineMediaStagingStrip(
                        state = mediaStagingState,
                        config = mediaImportConfig,
                        onOpenStagingSheet = { mediaCoordinator.setPresentation(MediaStagingPresentation.SHEET) },
                        onOpenFullScreenStudio = { idx ->
                            mediaCoordinator.selectIndex(idx)
                            mediaCoordinator.setPresentation(MediaStagingPresentation.FULLSCREEN_STUDIO)
                        },
                        onAddMore = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        onRemoveItem = mediaCoordinator::removeItem,
                        onClearAll = mediaCoordinator::clearAll
                    )
                },
                replyingTo = replyingToMessage,
                onCancelReply = { replyingToMessage = null },
                editingMessage = editingMessage,
                onCancelEdit = {
                    editingMessage = null
                    messageText = ""
                },
                isRecording = isRecording,
                recordSeconds = recordSeconds,
                liveVoiceLevel = liveVoiceLevel,
                onStartVoiceRecording = {
                    showAttachmentMenu = false
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().onVoiceRecordingOrCallStarted()
                        if (voiceRecorder.startRecording()) {
                            isRecording = true
                            hapticManager.performPixelClick(view)
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Unable to start microphone")
                            }
                        }
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onStopAndSendVoiceRecording = {
                    isRecording = false
                    coroutineScope.launch {
                        val recorded = voiceRecorder.stopAndSave()
                        if (recorded != null) {
                            val uploadRes = repository.uploadChatAudioFile(recorded.filePath)
                            val remoteOrErr = uploadRes.exceptionOrNull()
                            if (remoteOrErr != null) {
                                repository.recordFailedDM(
                                    recipientId = recipientId,
                                    text = "Voice message (${recorded.formattedDuration})",
                                    mediaUrl = recorded.filePath,
                                    isAudio = true,
                                    audioDuration = recorded.formattedDuration,
                                    audioWaveform = recorded.waveform
                                )
                                snackbarHostState.showSnackbar(remoteOrErr.message ?: "Could not upload voice note.")
                            } else {
                                val (ok, err) = repository.sendDM(
                                    recipientId = recipientId,
                                    text = "Voice message (${recorded.formattedDuration})",
                                    mediaUrl = uploadRes.getOrNull() ?: recorded.filePath,
                                    isAudio = true,
                                    audioDuration = recorded.formattedDuration,
                                    audioWaveform = recorded.waveform
                                )
                                if (ok) {
                                    hapticManager.performMessageSent(view)
                                    soundEffectManager.playSendMessage()
                                } else {
                                    repository.recordFailedDM(
                                        recipientId = recipientId,
                                        text = "Voice message (${recorded.formattedDuration})",
                                        mediaUrl = recorded.filePath,
                                        isAudio = true,
                                        audioDuration = recorded.formattedDuration,
                                        audioWaveform = recorded.waveform
                                    )
                                    if (!err.isNullOrBlank()) {
                                        snackbarHostState.showSnackbar(err)
                                    }
                                }
                            }
                        } else {
                            snackbarHostState.showSnackbar("Voice note was too short")
                        }
                    }
                },
                onCancelVoiceRecording = {
                    isRecording = false
                    voiceRecorder.cancelRecording()
                }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .echoScreenBackground()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.8f, size.height * 0.14f),
                            radius = size.maxDimension * 0.55f
                        )
                    )
                }
        ) {
            if (displayedMessages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.widthIn(max = 300.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (searchQuery.isNotBlank()) Icons.Default.Search else Icons.Default.ChatBubbleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = if (searchQuery.isNotBlank()) "No matching messages" else "Start a conversation",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "No messages contain \"$searchQuery\"."
                            } else {
                                "Send a message or tap the + button to share photos, sketches, or voice notes with $recipientName."
                            },
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_messages_lazy_column"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    itemsIndexed(
                        items = timelineItems,
                        key = { index, item ->
                            item.message.id.ifBlank { "${item.message.timestamp}_${item.message.text.hashCode()}_$index" }
                        }
                    ) { _, item ->
                        val msg = item.message
                        val isMe = msg.sender == currentUser.name

                        Column(modifier = Modifier.fillMaxWidth().animateItem()) {
                            if (item.dateDividerLabel != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    ) {
                                        Text(
                                            text = item.dateDividerLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            IosChatBubble(
                                message = msg,
                                isMe = isMe,
                                isFirstInGroup = item.isFirstInGroup,
                                isLastInGroup = item.isLastInGroup,
                                onLongPress = { selectedMessageForMenu = msg },
                                onOpenMedia = { lightboxMessage = it },
                                onOpenViewOnce = { viewOnceMessage = it },
                                onReactionTap = { emoji ->
                                    repository.addReactionToDM(recipientId, msg.id, emoji)
                                },
                                onRetryFailed = {
                                    coroutineScope.launch {
                                        val (ok, err) = repository.retryFailedDMWithUpload(context, recipientId, msg.id)
                                        if (ok) {
                                            hapticManager.performMessageSent(view)
                                            soundEffectManager.playSendMessage()
                                        } else if (!err.isNullOrBlank()) {
                                            snackbarHostState.showSnackbar(err)
                                        }
                                    }
                                },
                                musicConversationId = repository.resolveMusicSyncConversationId(recipientId),
                                musicPartnerId = recipientId,
                                musicPartnerName = recipientName
                            )
                        }
                    }
                }

                JumpToLatestButton(
                    visible = !isNearBottom && timelineItems.isNotEmpty(),
                    unreadCount = unreadWhileScrolledUp,
                    onClick = {
                        unreadWhileScrolledUp = 0
                        coroutineScope.launch {
                            if (timelineItems.isNotEmpty()) {
                                listState.animateScrollToItem(timelineItems.lastIndex)
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp)
                        .testTag("chat_jump_to_latest_button")
                )
            }
        }
    }

    selectedMessageForMenu?.let { menuMsg ->
        val isMenuMe = menuMsg.sender == currentUser.name
        MessengerFloatingTray(
            message = menuMsg,
            isMe = isMenuMe,
            onReactionSelect = { emoji ->
                repository.addReactionToDM(recipientId, menuMsg.id, emoji)
                selectedMessageForMenu = null
            },
            onReply = {
                replyingToMessage = menuMsg
                editingMessage = null
                selectedMessageForMenu = null
            },
            onForward = {
                messageToForward = menuMsg
                selectedMessageForMenu = null
            },
            onCopy = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Message", menuMsg.text))
                selectedMessageForMenu = null
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Copied to clipboard")
                }
            },
            onEdit = {
                if (isMenuMe && menuMsg.text.isNotBlank()) {
                    editingMessage = menuMsg
                    replyingToMessage = null
                    messageText = menuMsg.text
                }
                selectedMessageForMenu = null
            },
            onUnsend = {
                repository.deleteDM(recipientId, menuMsg.id)
                selectedMessageForMenu = null
            },
            onDelete = {
                repository.deleteDM(recipientId, menuMsg.id)
                selectedMessageForMenu = null
            },
            onTranslate = {
                selectedMessageForMenu = null
                val translator = co.znxdnd.echotalk.translation.OfflineTranslationManager.getInstance(context)
                coroutineScope.launch {
                    val result = translator.translate(text = menuMsg.text)
                    val message = result.fold(
                        onSuccess = { it.translatedText },
                        onFailure = { it.message ?: "Translation unavailable." }
                    )
                    snackbarHostState.showSnackbar(message)
                }
            },
            onSaveMoment = {
                experienceCoordinator.personalMomentsManager.saveMessageMoment(
                    message = menuMsg,
                    sourceLabel = recipientName,
                    targetUserId = recipientId
                )
                co.znxdnd.echotalk.companion.controller.LivingCompanionController
                    .getInstance(context)
                    .onMomentSavedContext()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Saved to your Moments")
                }
            },
            onDismiss = { selectedMessageForMenu = null }
        )
    }

    messageToForward?.let { forwardingMsg ->
        ForwardMessageDialog(
            message = forwardingMsg,
            users = users,
            currentUserId = currentUser.id,
            onForwardTo = { targetUser ->
                val (success, err) = repository.forwardMessage(
                    targetRecipientId = targetUser.id,
                    originalMessage = forwardingMsg
                )
                if (success) {
                    hapticManager.performMessageSent(view)
                    soundEffectManager.playSendMessage()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Message forwarded to ${targetUser.name}")
                    }
                } else if (err != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(err)
                    }
                }
                messageToForward = null
            },
            onDismiss = { messageToForward = null }
        )
    }

    MediaStagingOverlayHost(
        coordinator = mediaCoordinator,
        primaryActionLabel = "Send",
        onAddMore = {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        },
        onPrimarySend = { sendStagedMediaBatch() }
    )

    if (showPhotoEditor) {
        val initialUri = photoEditorInitialUri
        if (initialUri != null) {
            co.znxdnd.echotalk.ui.screens.editor.EditorScreenDialog(
                initialUri = initialUri,
                mediaKind = co.znxdnd.echotalk.data.editor.EditorMediaKind.PHOTO,
                purpose = "chat",
                primaryActionLabel = "Send",
                onExportComplete = { renderedPath, _, _ ->
                    showPhotoEditor = false
                    val caption = messageText.trim().ifBlank { "Studio Photo" }
                    coroutineScope.launch {
                        val intake = repository.uploadChatImageWithSafetyIntake(
                            context = context,
                            localPathOrUri = renderedPath,
                            sourceKind = "dm",
                            partnerId = recipientId
                        )
                        intake.onSuccess { res ->
                            if (res.blocked) {
                                snackbarHostState.showSnackbar(res.message ?: "Delivery blocked due to safety policy.")
                            } else {
                                val (ok, err) = repository.sendDM(
                                    recipientId = recipientId,
                                    text = caption,
                                    isViewOnce = false,
                                    mediaUrl = res.mediaUrl ?: renderedPath,
                                    safetyCaseId = res.caseId,
                                    safetyBlurred = res.blurred
                                )
                                if (ok) {
                                    hapticManager.performMessageSent(view)
                                    soundEffectManager.playSendMessage()
                                    messageText = ""
                                    photoEditorInitialUri = null
                                } else {
                                    repository.recordFailedDM(recipientId = recipientId, text = caption, mediaUrl = renderedPath)
                                    if (!err.isNullOrBlank()) snackbarHostState.showSnackbar(err)
                                }
                            }
                        }.onFailure { err ->
                            repository.recordFailedDM(recipientId = recipientId, text = caption, mediaUrl = renderedPath)
                            snackbarHostState.showSnackbar(err.message ?: "Could not upload image.")
                        }
                    }
                },
                onDismiss = {
                    showPhotoEditor = false
                    photoEditorInitialUri = null
                }
            )
        } else {
            PhotoEditorDialog(
                initialImageUri = null,
                onSend = { _ -> showPhotoEditor = false },
                onSendRendered = { viewOnce, renderedPath ->
                    showPhotoEditor = false
                    if (!renderedPath.isNullOrBlank()) {
                        val caption = messageText.trim().ifBlank {
                            if (viewOnce) "View-Once Studio Photo" else "Studio Photo"
                        }
                        coroutineScope.launch {
                            val intake = repository.uploadChatImageWithSafetyIntake(
                                context = context,
                                localPathOrUri = renderedPath,
                                sourceKind = "dm",
                                partnerId = recipientId
                            )
                            intake.onSuccess { res ->
                                if (res.blocked) {
                                    snackbarHostState.showSnackbar(res.message ?: "Delivery blocked due to safety policy.")
                                } else {
                                    val (ok, err) = repository.sendDM(
                                        recipientId = recipientId,
                                        text = caption,
                                        isViewOnce = viewOnce,
                                        mediaUrl = res.mediaUrl ?: renderedPath,
                                        safetyCaseId = res.caseId,
                                        safetyBlurred = res.blurred
                                    )
                                    if (ok) {
                                        hapticManager.performMessageSent(view)
                                        soundEffectManager.playSendMessage()
                                        messageText = ""
                                        photoEditorInitialUri = null
                                    } else {
                                        repository.recordFailedDM(recipientId = recipientId, text = caption, isViewOnce = viewOnce, mediaUrl = renderedPath)
                                        if (!err.isNullOrBlank()) snackbarHostState.showSnackbar(err)
                                    }
                                }
                            }.onFailure { err ->
                                repository.recordFailedDM(recipientId = recipientId, text = caption, isViewOnce = viewOnce, mediaUrl = renderedPath)
                                snackbarHostState.showSnackbar(err.message ?: "Could not upload image.")
                            }
                        }
                    }
                },
                onDismiss = {
                    showPhotoEditor = false
                    photoEditorInitialUri = null
                }
            )
        }
    }

    if (showSketchDialog) {
        DoodleCanvasDialog(
            recipientName = recipientName,
            onDismiss = { showSketchDialog = false },
            onSendDoodle = { _, _ -> showSketchDialog = false },
            onSendRenderedDoodle = { viewOnce, _, renderedPath ->
                showSketchDialog = false
                if (!renderedPath.isNullOrBlank()) {
                    val caption = if (viewOnce) "View-Once Sketch" else "Sketch"
                    coroutineScope.launch {
                        val intake = repository.uploadChatImageWithSafetyIntake(
                            context = context,
                            localPathOrUri = renderedPath,
                            sourceKind = "dm",
                            partnerId = recipientId,
                            isDoodle = true
                        )
                        intake.onSuccess { res ->
                            if (res.blocked) {
                                snackbarHostState.showSnackbar(res.message ?: "Delivery blocked due to safety policy.")
                            } else {
                                val (ok, err) = repository.sendDM(
                                    recipientId = recipientId,
                                    text = caption,
                                    isViewOnce = viewOnce,
                                    isDoodle = true,
                                    mediaUrl = res.mediaUrl ?: renderedPath,
                                    safetyCaseId = res.caseId,
                                    safetyBlurred = res.blurred
                                )
                                if (ok) {
                                    hapticManager.performMessageSent(view)
                                    soundEffectManager.playSendMessage()
                                } else {
                                    repository.recordFailedDM(recipientId = recipientId, text = caption, isViewOnce = viewOnce, isDoodle = true, mediaUrl = renderedPath)
                                    if (!err.isNullOrBlank()) snackbarHostState.showSnackbar(err)
                                }
                            }
                        }.onFailure { err ->
                            repository.recordFailedDM(recipientId = recipientId, text = caption, isViewOnce = viewOnce, isDoodle = true, mediaUrl = renderedPath)
                            snackbarHostState.showSnackbar(err.message ?: "Could not upload doodle.")
                        }
                    }
                }
            }
        )
    }

    if (showMusicPicker) {
        MusicPickerSheet(
            onDismiss = { showMusicPicker = false },
            onTrackSelected = { track ->
                val (ok, err) = repository.sendDM(
                    recipientId = recipientId,
                    text = co.znxdnd.echotalk.data.model.MusicTrackCodec.toTransportText(track),
                    mediaUrl = track.thumbnailUrl,
                    audioDuration = track.formattedDuration(),
                    isMusic = true,
                    musicTrack = track
                )
                if (ok) {
                    hapticManager.performMessageSent(view)
                    soundEffectManager.playSendMessage()
                } else if (!err.isNullOrBlank()) {
                    coroutineScope.launch { snackbarHostState.showSnackbar(err) }
                }
            }
        )
    }

    lightboxMessage?.let { mediaMsg ->
        MediaLightboxDialog(
            message = mediaMsg,
            onDismiss = { lightboxMessage = null },
            onEditInStudio = { path ->
                lightboxMessage = null
                photoEditorInitialUri = if (path.startsWith("http") || path.startsWith("content://") || path.startsWith("file://")) {
                    Uri.parse(path)
                } else {
                    Uri.fromFile(File(path))
                }
                showPhotoEditor = true
            }
        )
    }

    viewOnceMessage?.let { secretMsg ->
        ViewOnceViewerDialog(
            senderName = secretMsg.sender,
            mediaUrl = secretMsg.mediaUrl,
            onBurned = {
                repository.openViewOnce(recipientId, secretMsg.id)
            },
            onDismiss = { viewOnceMessage = null }
        )
    }

    if (showChatDrawer) {
        ModalBottomSheet(
            onDismissRequest = { showChatDrawer = false },
            modifier = Modifier.testTag("chat_drawer"),
            containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = recipientName.take(1).uppercase(),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column {
                            Text(
                                text = recipientName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Conversation Options",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { showChatDrawer = false }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Drawer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (!isSoundMuted) {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    },
                                    contentDescription = null,
                                    tint = if (!isSoundMuted) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Sound Effects",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Low-latency SoundPool chimes",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = !isSoundMuted,
                                onCheckedChange = { enabled ->
                                    soundEffectManager.setMuted(!enabled)
                                    isSoundMuted = !enabled
                                    if (enabled) soundEffectManager.playSendMessage()
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = { soundEffectManager.playSendMessage() },
                                label = { Text("Send Clip", fontSize = 11.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { soundEffectManager.playReceiveMessage() },
                                label = { Text("Receive Clip", fontSize = 11.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { soundEffectManager.playOpenDrawer() },
                                label = { Text("Drawer Clip", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showChatDrawer = false
                                isSearchActive = true
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Search Conversation by Keyword",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                repository.clearDMs(recipientId)
                                showChatDrawer = false
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Clear Local Chat Messages",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

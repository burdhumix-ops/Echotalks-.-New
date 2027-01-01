package co.znxdnd.echotalk.ui.screens.dms

import android.content.Context
import android.net.Uri
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.znxdnd.echotalk.ai.GeminiChatService
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.audio.VoiceNoteRecorder
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.data.chat.ChatAppearanceConfig
import co.znxdnd.echotalk.data.drafts.DraftContent
import co.znxdnd.echotalk.data.drafts.DraftRules
import co.znxdnd.echotalk.data.drafts.DraftsRepository
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.experience.MessageMoodTag
import co.znxdnd.echotalk.data.experience.Part4ToggleKeys
import co.znxdnd.echotalk.data.local.settingsDataStore
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaImportCoordinator
import co.znxdnd.echotalk.data.media.MediaStagingUiState
import co.znxdnd.echotalk.data.media.MediaPrecacheCoordinator
import co.znxdnd.echotalk.data.media.MediaStagingPresentation
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.ChatBackgroundPreset
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.OwnerPreviewSession
import co.znxdnd.echotalk.data.scheduling.ScheduledMessageStore
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.translation.OfflineTranslationManager
import co.znxdnd.echotalk.translation.SharedLiveTranslationCache
import co.znxdnd.echotalk.translation.TranslationRoute
import co.znxdnd.echotalk.translation.chooseRoute
import co.znxdnd.echotalk.translation.consumeAiTranslation
import co.znxdnd.echotalk.translation.translationKey
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.EchoConfirmationController
import co.znxdnd.echotalk.ui.components.ListenTogetherBanner
import co.znxdnd.echotalk.ui.components.media.GalleryTab
import co.znxdnd.echotalk.ui.layout.AdaptiveLayoutState
import co.znxdnd.echotalk.ui.screens.ChatScreen
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.MessageTimelineUtils
import co.znxdnd.echotalk.utils.SmartReplyRanker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DmConversationPane(
    paneModifier: Modifier,
    context: Context,
    view: View,
    @Suppress("DEPRECATION") clipboardManager: ClipboardManager,
    activePartnerRef: User,
    currentUser: User,
    users: List<User>,
    dms: Map<String, List<ChatMessage>>,
    typingParticipants: Map<String, Boolean>,
    inFlightFriendRequestIds: Set<String>,
    declinedRequestPartnerIds: Set<String>,
    friendRequesterIds: Map<String, String>,
    blockedUsers: Set<String>,
    chatBackground: ChatBackgroundPreset,
    chatAppearance: ChatAppearanceConfig,
    activeBubbleColor: Color,
    ownerPreviewSession: OwnerPreviewSession?,
    adaptiveLayout: AdaptiveLayoutState,
    repository: EchoTalkRepository,
    personalizationManager: PersonalizationManager,
    precacheCoordinator: MediaPrecacheCoordinator,
    presenceRepo: PresenceRepository,
    draftsRepo: DraftsRepository,
    scheduledMessageStore: ScheduledMessageStore,
    part4Store: ExperiencePart4Store,
    part4Toggles: Map<String, Boolean>,
    moodTags: Map<String, MessageMoodTag>,
    callController: CallController,
    aiService: GeminiChatService?,
    offlineTranslator: OfflineTranslationManager,
    entitlements: Entitlements,
    snackbarHostState: SnackbarHostState,
    confirmationController: EchoConfirmationController,
    showFirestoreChatScreen: Boolean,
    onDismissFirestoreChatScreen: () -> Unit,
    safetyNotePrefsLoaded: Boolean,
    dismissedSafetyNoteKeys: Set<String>,
    dmSafetyNotePrefKey: Preferences.Key<Set<String>>,
    onDismissSafetyNote: (String) -> Unit,
    messageText: String,
    onMessageTextChange: (String) -> Unit,
    isSendViewOnce: Boolean,
    onToggleViewOnce: () -> Unit,
    onResetViewOnce: () -> Unit,
    replyingToMessage: ChatMessage?,
    onReplyingToMessageChange: (ChatMessage?) -> Unit,
    editingMessage: ChatMessage?,
    onEditingMessageChange: (ChatMessage?) -> Unit,
    showDoodleDialog: Boolean,
    onShowDoodleDialogChange: (Boolean) -> Unit,
    showPhotoEditorDialog: Boolean,
    editorInitialUri: Uri?,
    onOpenPhotoEditorWithUri: (Uri?) -> Unit,
    onClosePhotoEditor: () -> Unit,
    activeViewOnceMessage: ChatMessage?,
    onActiveViewOnceMessageChange: (ChatMessage?) -> Unit,
    activeMediaLightboxMessage: ChatMessage?,
    onActiveMediaLightboxMessageChange: (ChatMessage?) -> Unit,
    showGamePicker: Boolean,
    onShowGamePickerChange: (Boolean) -> Unit,
    showStickerDrawer: Boolean,
    onShowStickerDrawerChange: (Boolean) -> Unit,
    showMusicPickerDialog: Boolean,
    onShowMusicPickerDialogChange: (Boolean) -> Unit,
    dmMediaConfig: MediaImportConfig,
    dmMediaCoordinator: MediaImportCoordinator,
    dmMediaState: MediaStagingUiState,
    dmGalleryPicker: ActivityResultLauncher<PickVisualMediaRequest>,
    micPermissionLauncher: ActivityResultLauncher<String>,
    isPageTranslationOn: Boolean,
    onPageTranslationChange: (Boolean) -> Unit,
    translatedCache: SnapshotStateMap<String, String>,
    showAiQuotaDialog: Boolean,
    onShowAiQuotaDialogChange: (Boolean) -> Unit,
    livePreviewText: String?,
    showAccentPicker: Boolean,
    onShowAccentPickerChange: (Boolean) -> Unit,
    onOpenBackgroundDialog: () -> Unit,
    selectedMessageForMenu: ChatMessage?,
    onSelectedMessageForMenuChange: (ChatMessage?) -> Unit,
    reportMessageTarget: ChatMessage?,
    onReportMessageTargetChange: (ChatMessage?) -> Unit,
    reportUserTarget: User?,
    onReportUserTargetChange: (User?) -> Unit,
    blockUserTarget: User?,
    onBlockUserTargetChange: (User?) -> Unit,
    messageToForward: ChatMessage?,
    onMessageToForwardChange: (ChatMessage?) -> Unit,
    moodTagTargetMsg: ChatMessage?,
    onMoodTagTargetMsgChange: (ChatMessage?) -> Unit,
    showRewindSheet: Boolean,
    onShowRewindSheetChange: (Boolean) -> Unit,
    onRequestDeletePartner: (User) -> Unit,
    dissolvingMessageIds: SnapshotStateList<String>,
    sendErrorMessage: String?,
    onSendErrorMessageChange: (String?) -> Unit,
    isRecording: Boolean,
    onRecordingChange: (Boolean) -> Unit,
    recordDuration: Int,
    showMicRationale: Boolean,
    onShowMicRationaleChange: (Boolean) -> Unit,
    voiceRecorder: VoiceNoteRecorder,
    liveVoiceLevel: Float,
    dmChatSearchActive: Boolean,
    onDmChatSearchActiveChange: (Boolean) -> Unit,
    dmChatSearchQuery: String,
    onDmChatSearchQueryChange: (String) -> Unit,
    pinnedMessageIdsMap: Map<String, Set<String>>,
    bookmarkedMessageIdsMap: Map<String, Set<String>>,
    highlightedMessageId: String?,
    onHighlightedMessageIdChange: (String?) -> Unit,
    showSharedMediaDialog: Boolean,
    onShowSharedMediaDialogChange: (Boolean) -> Unit,
    sharedMediaInitialTab: GalleryTab,
    onSharedMediaInitialTabChange: (GalleryTab) -> Unit,
    onLaunchGameChallenge: (String, String) -> Unit,
    onViewProfile: (User) -> Unit,
    onOpenSafetyCenter: (() -> Unit)?,
    onOpenPremium: (() -> Unit)?,
    onReactionLimitReached: (Int, Int) -> Unit,
    onScheduledLimitReached: (Int, Int) -> Unit,
    onPinLimitReached: (Int, Int) -> Unit = { _, _ -> }
) {
    val coroutineScope = rememberCoroutineScope()
    val weatherLifecycleOwner = LocalLifecycleOwner.current

    if (showFirestoreChatScreen) {
        Box(modifier = paneModifier) {
            ChatScreen(
                repository = repository,
                recipientId = activePartnerRef.id,
                recipientName = activePartnerRef.name,
                recipientAvatar = activePartnerRef.avatarUrl,
                onBack = onDismissFirestoreChatScreen,
                onViewProfile = { onViewProfile(activePartnerRef) }
            )
        }
        return
    }

    var showChatInfoPage by remember(activePartnerRef.id) { mutableStateOf(false) }
    var showInlineEmojiDrawer by remember(activePartnerRef.id) { mutableStateOf(false) }
    var inlineDrawerExpanded by remember(activePartnerRef.id) { mutableStateOf(false) }
    var previewStickerPackId by remember(activePartnerRef.id) { mutableStateOf<String?>(null) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    var capturedImeHeightDp by remember { mutableStateOf(300.dp) }
    LaunchedEffect(imeBottomPx) {
        if (imeBottomPx > 0) {
            val h = with(density) { imeBottomPx.toDp() }
            if (h >= 200.dp) capturedImeHeightDp = h
        }
    }
    val lastReactionNotice by repository.lastReactionNotice.collectAsState()
    LaunchedEffect(lastReactionNotice) {
        val note = lastReactionNotice
        if (!note.isNullOrBlank()) {
            confirmationController.show(note)
            repository.clearReactionNotice()
        }
    }
    LaunchedEffect(activePartnerRef.id) {
        repository.markPartnerReactionSeen(activePartnerRef.id)
        co.znxdnd.echotalk.data.local.EmojiDrawerPreferences.getInstance(context)
            .clearPartnerUnseenReaction(activePartnerRef.id)
    }

    BackHandler(enabled = !showFirestoreChatScreen) {
        when {
            showChatInfoPage -> showChatInfoPage = false
            previewStickerPackId != null -> previewStickerPackId = null
            showInlineEmojiDrawer && inlineDrawerExpanded -> inlineDrawerExpanded = false
            showInlineEmojiDrawer -> showInlineEmojiDrawer = false
            dmMediaState.presentation == MediaStagingPresentation.FULLSCREEN_STUDIO ->
                dmMediaCoordinator.setPresentation(MediaStagingPresentation.SHEET)
            dmMediaState.presentation == MediaStagingPresentation.SHEET ->
                dmMediaCoordinator.setPresentation(MediaStagingPresentation.INLINE_STRIP)
            selectedMessageForMenu != null -> onSelectedMessageForMenuChange(null)
            showStickerDrawer -> onShowStickerDrawerChange(false)
            showMusicPickerDialog -> onShowMusicPickerDialogChange(false)
            showGamePicker -> onShowGamePickerChange(false)
            showPhotoEditorDialog -> onClosePhotoEditor()
            showDoodleDialog -> onShowDoodleDialogChange(false)
            else -> repository.setActivePartner(null)
        }
    }

    val partnerThreadRef = dms[activePartnerRef.id] ?: emptyList()
    val isPartnerTyping = typingParticipants[activePartnerRef.id] == true
    LaunchedEffect(activePartnerRef.id, isPageTranslationOn, partnerThreadRef.size, entitlements.isPremium) {
        if (isPageTranslationOn && entitlements.isPremium) {
            val targetLang = java.util.Locale.getDefault().language.ifBlank { "en" }
            partnerThreadRef.forEach { m ->
                if (!translatedCache.containsKey(m.id) &&
                    m.sender != currentUser.name &&
                    m.text.isNotBlank() &&
                    !m.isMusic && !m.isAudio && !m.isSticker && !m.isChallenge
                ) {
                    val cacheKey = translationKey(targetLang, m.text)
                    val cached = SharedLiveTranslationCache.instance.get(cacheKey)
                    if (cached != null) {
                        translatedCache[m.id] = cached
                    } else {
                        val res = offlineTranslator.translate(
                            text = m.text,
                            targetLanguageCode = targetLang,
                            onlineFallback = { srcText, tgt ->
                                val quota = runCatching { consumeAiTranslation() }.getOrNull()
                                if (quota != null && !quota.allowed) {
                                    onShowAiQuotaDialogChange(true)
                                    null
                                } else {
                                    aiService?.translateText("Translate to $tgt keeping natural chat tone. Return only the translation: $srcText")
                                }
                            }
                        )
                        res.onSuccess {
                            SharedLiveTranslationCache.instance.put(cacheKey, it.translatedText)
                            if (translatedCache.size >= 300 && !translatedCache.containsKey(m.id)) {
                                translatedCache.keys.firstOrNull()?.let { oldest -> translatedCache.remove(oldest) }
                            }
                            translatedCache[m.id] = it.translatedText
                        }
                    }
                }
            }
        }
    }

    val dmHasMoreMap by repository.dmHasMore.collectAsState()
    val hasMoreOlderDms = SupabaseConfig.isConfigured && (dmHasMoreMap[activePartnerRef.id] == true)
    var isLoadingOlderDms by remember(activePartnerRef.id) { mutableStateOf(false) }
    val consecutiveCount = partnerThreadRef.takeLastWhile { it.sender != currentUser.name }.size
    val myConsecutiveCount = partnerThreadRef.takeLastWhile { it.sender == currentUser.name }.size
    val isPending = !activePartnerRef.isFriend
    val isInputBlocked = isPending && myConsecutiveCount >= 3

    val dmScrollKey = "dm:${activePartnerRef.id}"
    val savedDmScroll = remember(dmScrollKey) { repository.getScrollPosition(dmScrollKey) }
    val startIdx = remember(dmScrollKey) {
        when {
            savedDmScroll.first > 0 -> savedDmScroll.first.coerceAtMost(partnerThreadRef.size)
            partnerThreadRef.isNotEmpty() -> partnerThreadRef.size
            else -> 0
        }
    }
    val listState = key(dmScrollKey) {
        rememberLazyListState(
            initialFirstVisibleItemIndex = startIdx,
            initialFirstVisibleItemScrollOffset = if (savedDmScroll.first > 0) savedDmScroll.second else 0
        )
    }
    val lastReadMessageId = remember(dmScrollKey) { repository.getLastReadMessageId(dmScrollKey) }
    val newMessagesDividerIndex = remember(partnerThreadRef, lastReadMessageId) {
        if (lastReadMessageId.isNullOrBlank()) -1
        else {
            val idx = partnerThreadRef.indexOfFirst { it.id == lastReadMessageId }
            if (idx >= 0 && idx < partnerThreadRef.lastIndex) idx + 1 else -1
        }
    }
    val currentPinnedIds = pinnedMessageIdsMap[activePartnerRef.id] ?: emptySet()
    val currentBookmarkedIds = bookmarkedMessageIdsMap[activePartnerRef.id] ?: emptySet()
    val displayedMessages = remember(partnerThreadRef, dmChatSearchActive, dmChatSearchQuery) {
        if (dmChatSearchActive && dmChatSearchQuery.isNotBlank()) {
            partnerThreadRef.filter {
                it.text.contains(dmChatSearchQuery, ignoreCase = true) ||
                    it.sender.contains(dmChatSearchQuery, ignoreCase = true)
            }
        } else partnerThreadRef
    }
    val timelineItems = remember(displayedMessages, newMessagesDividerIndex, dmChatSearchQuery) {
        MessageTimelineUtils.computeTimelineItems(
            messages = displayedMessages,
            unreadDividerIndex = if (dmChatSearchQuery.isBlank()) newMessagesDividerIndex else -1
        )
    }
    val reduceMotionForJump = EchoAnimations.isMotionReduced()
    val jumpToMessage: (String) -> Unit = { targetId ->
        val targetIndex = timelineItems.indexOfFirst { it.message.id == targetId }
        if (targetIndex >= 0) {
            val listItemIndex = targetIndex + if (hasMoreOlderDms) 1 else 0
            EchoHapticManager.getInstance(context).performPixelTick(view)
            onHighlightedMessageIdChange(targetId)
            coroutineScope.launch {
                if (reduceMotionForJump) listState.scrollToItem(listItemIndex)
                else listState.animateScrollToItem(listItemIndex)
                delay(2000)
                if (highlightedMessageId == targetId) onHighlightedMessageIdChange(null)
            }
        }
    }
    val isNearBottom by remember(partnerThreadRef.size, dmScrollKey) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems <= 1) true
            else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= totalItems - 2
            }
        }
    }
    var unreadWhileScrolledUp by remember(dmScrollKey) { mutableIntStateOf(0) }
    var previousThreadSize by remember(dmScrollKey) { mutableIntStateOf(partnerThreadRef.size) }
    var lastKnownIncomingDmId by remember(activePartnerRef.id) { mutableStateOf<String?>(null) }
    var dmHistoryInitialized by remember(activePartnerRef.id) { mutableStateOf(false) }

    DisposableEffect(dmScrollKey) {
        onDispose {
            repository.saveScrollPosition(dmScrollKey, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            partnerThreadRef.lastOrNull()?.id?.let { repository.markConversationRead(dmScrollKey, it) }
        }
    }
    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        repository.saveScrollPosition(dmScrollKey, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        if (isNearBottom) unreadWhileScrolledUp = 0
    }
    LaunchedEffect(partnerThreadRef.size, activePartnerRef.id) {
        if (partnerThreadRef.isNotEmpty()) {
            val latest = partnerThreadRef.last()
            val addedCount = (partnerThreadRef.size - previousThreadSize).coerceAtLeast(0)
            previousThreadSize = partnerThreadRef.size

            if (isNearBottom || latest.sender == currentUser.name) {
                val targetIdx = (partnerThreadRef.lastIndex + if (hasMoreOlderDms) 1 else 0).coerceAtLeast(0)
                if (EchoAnimations.isMotionReduced()) listState.scrollToItem(targetIdx)
                else listState.animateScrollToItem(targetIdx)
                unreadWhileScrolledUp = 0
            } else if (addedCount > 0) {
                unreadWhileScrolledUp += addedCount
            }

            if (dmHistoryInitialized && latest.sender != currentUser.name && latest.id != lastKnownIncomingDmId) {
                SoundEffectManager.getInstance(context).playReceiveMessage()
            }
            if (latest.sender != currentUser.name) lastKnownIncomingDmId = latest.id
            if (isNearBottom) repository.markDmConversationRead(activePartnerRef.id, latest.id)
            dmHistoryInitialized = true
        }
    }

    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val archivedPartnerIds by repository.archivedPartnerIds.collectAsState()
    val pinnedPartnerIds by repository.pinnedPartnerIds.collectAsState()
    val isChatPinned = pinnedPartnerIds.contains(activePartnerRef.id)
    val isChatArchived = archivedPartnerIds.contains(activePartnerRef.id)
    var showChatThemeDialog by remember(activePartnerRef.id) { mutableStateOf(false) }
    var showPartnerBioDialog by remember(activePartnerRef.id) { mutableStateOf(false) }

    val nicknamesMapForHeader by repository.dmNicknames.collectAsState()
    val partnerHeaderNickname = nicknamesMapForHeader[activePartnerRef.id]?.second

    Column(modifier = paneModifier.echoScreenBackground()) {
        DmConversationTopBar(
            activePartner = activePartnerRef,
            displayNameOverride = partnerHeaderNickname,
            currentUserId = currentUser.id,
            isPartnerTyping = isPartnerTyping,
            isPartnerBlocked = blockedUsers.contains(activePartnerRef.id),
            isTwoPaneSplit = adaptiveLayout.isTwoPaneSplit,
            isShortAndNarrow = adaptiveLayout.isShortAndNarrow,
            isAuroraPulse = isAuroraPulse,
            activeBubbleColor = activeBubbleColor,
            dmChatSearchActive = dmChatSearchActive,
            dmChatSearchQuery = dmChatSearchQuery,
            isPageTranslationOn = isPageTranslationOn,
            chatRewindEnabled = part4Toggles[Part4ToggleKeys.CHAT_REWIND] == true,
            isChatPinned = isChatPinned,
            isChatArchived = isChatArchived,
            pinnedMessages = partnerThreadRef.filter { currentPinnedIds.contains(it.id) },
            partnerThread = partnerThreadRef,
            presenceRepo = presenceRepo,
            onBack = { repository.setActivePartner(null) },
            onViewProfile = { showChatInfoPage = true },
            onAudioCall = { callController.startOutgoingCall(activePartnerRef, CallType.AUDIO) },
            onVideoCall = { callController.startOutgoingCall(activePartnerRef, CallType.VIDEO) },
            onToggleChatSearch = {
                val next = !dmChatSearchActive
                onDmChatSearchActiveChange(next)
                if (!next) onDmChatSearchQueryChange("")
            },
            onChatSearchQueryChange = onDmChatSearchQueryChange,
            onCloseChatSearch = { onDmChatSearchActiveChange(false) },
            onOpenSharedMedia = { tab ->
                onSharedMediaInitialTabChange(tab)
                onShowSharedMediaDialogChange(true)
            },
            onToggleTranslation = { next ->
                if (next && !entitlements.isPremium) {
                    onPageTranslationChange(false)
                    confirmationController.show(
                        message = "Live translation is included with Premium.",
                        actionLabel = if (onOpenPremium != null) "See Premium" else null,
                        onAction = { onOpenPremium?.invoke() }
                    )
                } else {
                    onPageTranslationChange(next)
                    if (!next) translatedCache.clear()
                }
            },
            onOpenTranslateBio = { showPartnerBioDialog = true },
            onTogglePinChat = {
                if (!isChatPinned && !repository.canPinMoreConversations(activePartnerRef.id)) {
                    onPinLimitReached(repository.currentPinnedChatsLimit(), repository.premiumPinnedChatsLimit())
                } else {
                    val nowPinned = repository.togglePinConversation(activePartnerRef.id)
                    confirmationController.show(if (nowPinned) "${activePartnerRef.name} pinned." else "${activePartnerRef.name} unpinned.")
                }
            },
            onToggleArchiveChat = {
                val partnerId = activePartnerRef.id
                val partnerName = activePartnerRef.name
                val wasArchived = isChatArchived
                if (wasArchived) {
                    repository.unarchiveConversation(partnerId)
                } else {
                    repository.archiveConversation(partnerId)
                    if (!adaptiveLayout.isTwoPaneSplit) {
                        repository.setActivePartner(null)
                    }
                }
                confirmationController.show(
                    message = if (wasArchived) "$partnerName moved to All Chats." else "$partnerName archived.",
                    actionLabel = "Undo",
                    onAction = {
                        if (wasArchived) {
                            repository.archiveConversation(partnerId)
                        } else {
                            repository.unarchiveConversation(partnerId)
                        }
                    }
                )
            },
            onOpenChatTheme = { showChatThemeDialog = true },
            onOpenWallpaper = onOpenBackgroundDialog,
            onOpenAccentPicker = { onShowAccentPickerChange(true) },
            onOpenRewindSheet = { onShowRewindSheetChange(true) },
            onReportUser = { onReportUserTargetChange(activePartnerRef) },
            onToggleBlockUser = { onBlockUserTargetChange(activePartnerRef) },
            onRequestDeleteChat = { onRequestDeletePartner(activePartnerRef) },
            onJumpToMessage = jumpToMessage,
            onUnpinMessage = { pinId -> repository.togglePinMessage(activePartnerRef.id, pinId) }
        )

        val isDeclinedPartner = activePartnerRef.friendStatus == "declined" || declinedRequestPartnerIds.contains(activePartnerRef.id)
        val requestRequester = friendRequesterIds[activePartnerRef.id]
        val isOutgoingRequestByMe = isPending && (requestRequester == currentUser.id || (requestRequester == null && myConsecutiveCount > 0 && consecutiveCount == 0))
        val isPartnerRequestInFlight = inFlightFriendRequestIds.contains(activePartnerRef.id)

        if (isPending) {
            DmRequestStatusStrip(
                activePartner = activePartnerRef,
                myConsecutiveCount = myConsecutiveCount,
                isDeclinedPartner = isDeclinedPartner,
                isOutgoingRequestByMe = isOutgoingRequestByMe,
                isPartnerRequestInFlight = isPartnerRequestInFlight,
                isAuroraPulse = isAuroraPulse,
                repository = repository,
                snackbarHostState = snackbarHostState
            )
        }

        var resolvedConversationId by remember(activePartnerRef.id) { mutableStateOf(activePartnerRef.id) }
        LaunchedEffect(activePartnerRef.id) {
            val canLookupCloudConv = SupabaseConfig.isConfigured &&
                !repository.isPreSignInPreviewSession.value &&
                SupabaseSocialRepository.getInstance().currentUid() != null
            if (canLookupCloudConv) {
                SupabaseSocialRepository.getInstance().getOrCreateConversationId(activePartnerRef.id).getOrNull()?.takeIf { it.isNotBlank() }?.let {
                    resolvedConversationId = it
                }
            }
        }

        val showNonFriendSafetyNote = safetyNotePrefsLoaded && !activePartnerRef.isFriend && !dismissedSafetyNoteKeys.contains(resolvedConversationId)
        DmNonFriendSafetyBanner(
            visible = showNonFriendSafetyNote,
            onDismiss = {
                val dismissedKey = resolvedConversationId
                onDismissSafetyNote(dismissedKey)
                coroutineScope.launch {
                    context.settingsDataStore.edit { prefs ->
                        val existing = prefs[dmSafetyNotePrefKey] ?: emptySet()
                        prefs[dmSafetyNotePrefKey] = existing + dismissedKey
                    }
                }
            }
        )

        val dmSyncConvId = remember(activePartnerRef.id, resolvedConversationId) {
            resolvedConversationId.ifBlank { repository.resolveMusicSyncConversationId(activePartnerRef.id) }
        }
        val dmDraftKey = remember(resolvedConversationId) { DraftRules.dmKey(resolvedConversationId) }
        var pendingRestoreDraft by remember(activePartnerRef.id) { mutableStateOf<DraftContent?>(null) }
        var restoreDraftDismissed by remember(activePartnerRef.id) { mutableStateOf(false) }
        var showScheduleSheet by remember(activePartnerRef.id) { mutableStateOf(false) }
        val scheduledEntries by scheduledMessageStore.entriesForConversationFlow(activePartnerRef.id).collectAsStateWithLifecycle(initialValue = emptyList())

        LaunchedEffect(dmDraftKey) {
            if (ownerPreviewSession == null && !repository.isPreSignInPreviewSession.value) {
                draftsRepo.get(dmDraftKey).getOrNull()?.takeIf { it.body.isNotBlank() && it.body.trim() != messageText.trim() }?.let {
                    pendingRestoreDraft = it
                    restoreDraftDismissed = false
                }
            }
        }
        LaunchedEffect(messageText, dmDraftKey) {
            if (ownerPreviewSession == null && !repository.isPreSignInPreviewSession.value) {
                delay(DraftRules.AUTOSAVE_DELAY_MS)
                val trimmed = messageText.trim()
                if (trimmed.isNotEmpty()) draftsRepo.save(dmDraftKey, null, trimmed)
                else draftsRepo.delete(dmDraftKey)
            }
        }

        DmDraftRestoreBanner(
            draft = pendingRestoreDraft,
            visible = pendingRestoreDraft != null && !restoreDraftDismissed,
            onRestore = { draft ->
                onMessageTextChange(draft.body)
                personalizationManager.saveDmDraft(activePartnerRef.id, draft.body)
                pendingRestoreDraft = null
            },
            onDismiss = {
                restoreDraftDismissed = true
                pendingRestoreDraft = null
                coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
            }
        )

        DmScheduledMessagesBanner(
            scheduledEntries = scheduledEntries,
            onCancelEntry = { entryId -> coroutineScope.launch { scheduledMessageStore.remove(entryId) } }
        )
        ListenTogetherBanner(
            conversationId = dmSyncConvId,
            partnerId = activePartnerRef.id,
            partnerName = activePartnerRef.name
        )
        DmGameChallengeDrawer(
            visible = showGamePicker,
            activePartner = activePartnerRef,
            currentUserName = currentUser.name,
            isAuroraPulse = isAuroraPulse,
            repository = repository,
            onDismiss = { onShowGamePickerChange(false) }
        )

        DmConversationMessageList(
            modifier = Modifier.weight(1f),
            context = context,
            view = view,
            weatherLifecycleOwner = weatherLifecycleOwner,
            activePartnerRef = activePartnerRef,
            currentUser = currentUser,
            dmSyncConvId = dmSyncConvId,
            partnerThreadRef = partnerThreadRef,
            displayedMessages = displayedMessages,
            timelineItems = timelineItems,
            listState = listState,
            lastReadMessageId = lastReadMessageId,
            dmChatSearchQuery = dmChatSearchQuery,
            hasMoreOlderDms = hasMoreOlderDms,
            isLoadingOlderDms = isLoadingOlderDms,
            onLoadOlderDms = {
                isLoadingOlderDms = true
                repository.loadOlderDMs(activePartnerRef.id) { isLoadingOlderDms = false }
            },
            chatBackground = chatBackground,
            isAuroraPulse = isAuroraPulse,
            activeBubbleColor = activeBubbleColor,
            chatAppearance = chatAppearance,
            isPageTranslationOn = isPageTranslationOn,
            entitlements = entitlements,
            offlineTranslator = offlineTranslator,
            aiService = aiService,
            onShowAiQuotaDialog = { onShowAiQuotaDialogChange(true) },
            translatedCache = translatedCache,
            dissolvingMessageIds = dissolvingMessageIds,
            currentPinnedIds = currentPinnedIds,
            currentBookmarkedIds = currentBookmarkedIds,
            part4Toggles = part4Toggles,
            moodTags = moodTags,
            highlightedMessageId = highlightedMessageId,
            isNearBottom = isNearBottom,
            unreadWhileScrolledUp = unreadWhileScrolledUp,
            onResetUnreadWhileScrolledUp = { unreadWhileScrolledUp = 0 },
            repository = repository,
            snackbarHostState = snackbarHostState,
            confirmationController = confirmationController,
            coroutineScope = coroutineScope,
            onLongPressMessage = onSelectedMessageForMenuChange,
            onOpenViewOnce = onActiveViewOnceMessageChange,
            onOpenMediaLightbox = onActiveMediaLightboxMessageChange,
            onLaunchGameChallenge = onLaunchGameChallenge,
            onReactionLimitReached = onReactionLimitReached,
            onSendError = onSendErrorMessageChange,
            onJumpToMessage = jumpToMessage,
            onStickerPackTap = { packId -> previewStickerPackId = packId }
        )

        if (sendErrorMessage != null) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0x28E11D48)).padding(horizontal = 12.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sendErrorMessage,
                    fontSize = 11.sp,
                    color = Color(0xFFFB7185),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onSendErrorMessageChange(null) }) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss error", tint = Color.Gray, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (adaptiveLayout.isTabletop && adaptiveLayout.hinge.hasHinge) {
            Spacer(modifier = Modifier.height(adaptiveLayout.hinge.hingeThicknessDp.coerceAtLeast(16.dp)))
        }

        val latestThreadMessage = partnerThreadRef.lastOrNull()
        val latestIncomingMessageId = if (latestThreadMessage != null && !latestThreadMessage.sender.equals(currentUser.name, ignoreCase = true)) {
            latestThreadMessage.id
        } else null
        var replySuggestionDelayElapsed by remember(activePartnerRef.id, latestIncomingMessageId) { mutableStateOf(false) }
        LaunchedEffect(activePartnerRef.id, latestIncomingMessageId) {
            replySuggestionDelayElapsed = false
            if (latestIncomingMessageId != null) {
                delay(SmartReplyRanker.REPLY_SUGGESTION_DELAY_MS)
                replySuggestionDelayElapsed = true
            }
        }
        val smartReplyChips = remember(partnerThreadRef, currentUser.name, activePartnerRef.id, activePartnerRef.online, messageText, replySuggestionDelayElapsed) {
            SmartReplyRanker.suggestRepliesIfEligible(
                thread = partnerThreadRef,
                currentUserName = currentUser.name,
                partner = activePartnerRef,
                isComposerEmpty = messageText.isBlank(),
                delayElapsedAfterIncoming = replySuggestionDelayElapsed
            )
        }

        DmConversationComposer(
            context = context,
            view = view,
            activePartnerRef = activePartnerRef,
            dmDraftKey = dmDraftKey,
            messageText = messageText,
            onMessageTextChange = onMessageTextChange,
            onClearPendingRestoreDraft = { pendingRestoreDraft = null },
            replyingToMessage = replyingToMessage,
            onClearReply = { onReplyingToMessageChange(null) },
            editingMessage = editingMessage,
            onClearEdit = { onEditingMessageChange(null) },
            isSendViewOnce = isSendViewOnce,
            onToggleViewOnce = onToggleViewOnce,
            onResetViewOnce = onResetViewOnce,
            isInputBlocked = isInputBlocked,
            isRecording = isRecording,
            onRecordingChange = onRecordingChange,
            recordDuration = recordDuration,
            liveVoiceLevel = liveVoiceLevel,
            voiceRecorder = voiceRecorder,
            isAuroraPulse = isAuroraPulse,
            smartReplyChips = smartReplyChips,
            dmMediaConfig = dmMediaConfig,
            dmMediaCoordinator = dmMediaCoordinator,
            dmMediaState = dmMediaState,
            dmGalleryPicker = dmGalleryPicker,
            micPermissionLauncher = micPermissionLauncher,
            showMicRationale = showMicRationale,
            onShowMicRationaleChange = onShowMicRationaleChange,
            isPageTranslationOn = isPageTranslationOn,
            entitlements = entitlements,
            livePreviewText = livePreviewText,
            showAiQuotaDialog = showAiQuotaDialog,
            onDismissAiQuotaDialog = { onShowAiQuotaDialogChange(false) },
            onOpenPremium = onOpenPremium,
            repository = repository,
            personalizationManager = personalizationManager,
            precacheCoordinator = precacheCoordinator,
            draftsRepo = draftsRepo,
            confirmationController = confirmationController,
            coroutineScope = coroutineScope,
            onSendError = onSendErrorMessageChange,
            onToggleStickerDrawer = { onShowStickerDrawerChange(!showStickerDrawer) },
            onOpenPhotoEditor = { onOpenPhotoEditorWithUri(null) },
            onOpenDoodle = { onShowDoodleDialogChange(true) },
            onToggleGamePicker = {
                val next = !showGamePicker
                onShowGamePickerChange(next)
                if (next) SoundEffectManager.getInstance(context).playOpenDrawer()
            },
            onOpenMusicPicker = {
                onShowMusicPickerDialogChange(true)
                SoundEffectManager.getInstance(context).playOpenDrawer()
            },
            onOpenScheduleSheet = { showScheduleSheet = true },
            isEmojiDrawerOpen = showInlineEmojiDrawer,
            onToggleEmojiDrawer = {
                if (showInlineEmojiDrawer) {
                    showInlineEmojiDrawer = false
                    inlineDrawerExpanded = false
                    keyboardController?.show()
                } else {
                    keyboardController?.hide()
                    showInlineEmojiDrawer = true
                }
            }
        )

        if (showInlineEmojiDrawer) {
            co.znxdnd.echotalk.ui.components.InlineEmojiDrawer(
                drawerHeight = capturedImeHeightDp,
                isExpandedFullScreen = inlineDrawerExpanded,
                onExpandedFullScreenChange = { inlineDrawerExpanded = it },
                onInsertEmoji = { emoji ->
                    val updated = messageText + emoji
                    onMessageTextChange(updated)
                    personalizationManager.saveDmDraft(activePartnerRef.id, updated)
                },
                onBackspace = {
                    if (messageText.isNotEmpty()) {
                        val lastCodePoint = Character.codePointBefore(messageText, messageText.length)
                        val dropCount = Character.charCount(lastCodePoint)
                        val updated = messageText.dropLast(dropCount)
                        onMessageTextChange(updated)
                        personalizationManager.saveDmDraft(activePartnerRef.id, updated)
                    }
                },
                onSendSticker = { sticker ->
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
                    } else {
                        onSendErrorMessageChange(err)
                    }
                },
                onSendGif = { url, title, _ ->
                    val (ok, err) = repository.sendDM(
                        recipientId = activePartnerRef.id,
                        text = title.ifBlank { "GIF" },
                        mediaUrl = url,
                        isGif = true
                    )
                    if (ok) {
                        EchoHapticManager.getInstance(context).performMessageSent(view)
                        SoundEffectManager.getInstance(context).playSendMessage()
                    } else {
                        onSendErrorMessageChange(err)
                    }
                },
                onDismiss = {
                    showInlineEmojiDrawer = false
                    inlineDrawerExpanded = false
                }
            )
        }

        DmChatActionsDialogsHost(
            activePartner = activePartnerRef,
            currentUser = currentUser,
            users = users,
            partnerThread = partnerThreadRef,
            displayedMessages = displayedMessages,
            currentPinnedIds = currentPinnedIds,
            currentBookmarkedIds = currentBookmarkedIds,
            blockedUsers = blockedUsers,
            repository = repository,
            personalizationManager = personalizationManager,
            part4Store = part4Store,
            part4Toggles = part4Toggles,
            moodTags = moodTags,
            aiService = aiService,
            onOpenSafetyCenter = onOpenSafetyCenter,
            clipboardManager = clipboardManager,
            snackbarHostState = snackbarHostState,
            confirmationController = confirmationController,
            translatedCache = translatedCache,
            dissolvingMessageIds = dissolvingMessageIds,
            selectedMessageForMenu = selectedMessageForMenu,
            onSelectedMessageForMenuChange = onSelectedMessageForMenuChange,
            onReplyToMessage = onReplyingToMessageChange,
            onEditMessage = { msg ->
                onEditingMessageChange(msg)
                onMessageTextChange(msg.text)
            },
            messageToForward = messageToForward,
            onMessageToForwardChange = onMessageToForwardChange,
            moodTagTargetMsg = moodTagTargetMsg,
            onMoodTagTargetMsgChange = onMoodTagTargetMsgChange,
            showRewindSheet = showRewindSheet,
            onShowRewindSheetChange = onShowRewindSheetChange,
            showSharedMediaDialog = showSharedMediaDialog,
            sharedMediaInitialTab = sharedMediaInitialTab,
            onShowSharedMediaDialogChange = onShowSharedMediaDialogChange,
            showAccentPicker = showAccentPicker,
            onShowAccentPickerChange = onShowAccentPickerChange,
            reportMessageTarget = reportMessageTarget,
            onReportMessageTargetChange = onReportMessageTargetChange,
            reportUserTarget = reportUserTarget,
            onReportUserTargetChange = onReportUserTargetChange,
            blockUserTarget = blockUserTarget,
            onBlockUserTargetChange = onBlockUserTargetChange,
            onJumpToMessage = jumpToMessage,
            onSendError = onSendErrorMessageChange,
            entitlements = entitlements,
            onOpenPremium = onOpenPremium,
            onReactionLimitReached = onReactionLimitReached
        )

        DmChatMediaAndPickersHost(
            activePartner = activePartnerRef,
            currentUser = currentUser,
            partnerThread = partnerThreadRef,
            messageText = messageText,
            replyingToMessage = replyingToMessage,
            repository = repository,
            scheduledMessageStore = scheduledMessageStore,
            dmMediaCoordinator = dmMediaCoordinator,
            dmMediaState = dmMediaState,
            dmGalleryPicker = dmGalleryPicker,
            confirmationController = confirmationController,
            showStickerDrawer = showStickerDrawer,
            onDismissStickerDrawer = { onShowStickerDrawerChange(false) },
            showMusicPickerDialog = showMusicPickerDialog,
            onDismissMusicPickerDialog = { onShowMusicPickerDialogChange(false) },
            showPhotoEditorDialog = showPhotoEditorDialog,
            editorInitialUri = editorInitialUri,
            onClosePhotoEditor = onClosePhotoEditor,
            showScheduleSheet = showScheduleSheet,
            onDismissScheduleSheet = { showScheduleSheet = false },
            activeMediaLightboxMessage = activeMediaLightboxMessage,
            onOpenEditorWithUri = onOpenPhotoEditorWithUri,
            onDismissMediaLightbox = { onActiveMediaLightboxMessageChange(null) },
            onReportMessageFromViewer = { target -> onReportMessageTargetChange(target) },
            showDoodleDialog = showDoodleDialog,
            onDismissDoodleDialog = { onShowDoodleDialogChange(false) },
            activeViewOnceMessage = activeViewOnceMessage,
            onDismissViewOnce = { onActiveViewOnceMessageChange(null) },
            onClearComposerAfterBatchSend = {
                onMessageTextChange("")
                personalizationManager.saveDmDraft(activePartnerRef.id, "")
                onResetViewOnce()
                onReplyingToMessageChange(null)
                onSendErrorMessageChange(null)
            },
            onClearComposerAfterSchedule = {
                onMessageTextChange("")
                personalizationManager.saveDmDraft(activePartnerRef.id, "")
                pendingRestoreDraft = null
                coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
            },
            onSendError = onSendErrorMessageChange,
            entitlements = entitlements,
            onOpenPremium = onOpenPremium,
            onScheduledLimitReached = onScheduledLimitReached
        )

        if (showChatThemeDialog) {
            DmChatThemeDialog(
                chatBackground = chatBackground,
                chatAppearance = chatAppearance,
                personalizationManager = personalizationManager,
                onOpenWallpaperPicker = onOpenBackgroundDialog,
                onThemeUpdated = { msg -> confirmationController.show(msg) },
                onDismiss = { showChatThemeDialog = false }
            )
        }

        if (showPartnerBioDialog) {
            DmPartnerBioTranslateDialog(
                partner = activePartnerRef,
                onOpenProfile = { onViewProfile(activePartnerRef) },
                onDismiss = { showPartnerBioDialog = false }
            )
        }
    }

    if (showChatInfoPage) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showChatInfoPage = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val rooms by repository.rooms.collectAsState()
            val restrictedIds by repository.restrictedPartnerIds.collectAsState()
            val mutedIds by repository.mutedPartnerIds.collectAsState()
            val nicknamesMap by repository.dmNicknames.collectAsState()
            val disappearingMap by repository.dmDisappearingSeconds.collectAsState()
            val nickPair = nicknamesMap[activePartnerRef.id]
            val onlineText = when {
                blockedUsers.contains(activePartnerRef.id) -> "Blocked"
                activePartnerRef.online -> "Online"
                else -> "Last seen recently"
            }
            ChatInfoPage(
                partner = activePartnerRef,
                currentUser = currentUser,
                messages = partnerThreadRef,
                allRooms = rooms,
                isMuted = mutedIds.contains(activePartnerRef.id),
                isRestricted = restrictedIds.contains(activePartnerRef.id),
                isBlocked = blockedUsers.contains(activePartnerRef.id),
                partnerNickname = nickPair?.second,
                myNickname = nickPair?.first,
                disappearingSeconds = disappearingMap[activePartnerRef.id],
                respectPrivacyOnlineText = onlineText,
                onBack = { showChatInfoPage = false },
                onOpenProfile = {
                    showChatInfoPage = false
                    onViewProfile(activePartnerRef)
                },
                onAudioCall = {
                    showChatInfoPage = false
                    callController.startOutgoingCall(activePartnerRef, CallType.AUDIO)
                },
                onVideoCall = {
                    showChatInfoPage = false
                    callController.startOutgoingCall(activePartnerRef, CallType.VIDEO)
                },
                onSearchInChat = {
                    showChatInfoPage = false
                    onDmChatSearchActiveChange(true)
                },
                onMuteForDuration = { dur ->
                    repository.muteConversationForDuration(activePartnerRef.id, dur)
                    confirmationController.show(if (dur == null) "Unmuted." else "Notifications muted.")
                },
                onOpenThemeWallpaper = {
                    showChatInfoPage = false
                    showChatThemeDialog = true
                },
                onSaveNicknames = { pNick, mNick ->
                    repository.setChatNickname(activePartnerRef.id, forMe = false, nickname = pNick)
                    repository.setChatNickname(activePartnerRef.id, forMe = true, nickname = mNick)
                    confirmationController.show("Nicknames updated.")
                },
                onSetDisappearingSeconds = { secs ->
                    repository.setDisappearingSeconds(activePartnerRef.id, secs)
                    confirmationController.show(if (secs == null) "Disappearing messages turned off." else "Disappearing timer updated.")
                },
                onShareProfile = {
                    showChatInfoPage = false
                    confirmationController.show("Select a chat to share ${activePartnerRef.name}'s profile.")
                },
                onCreateGroupWithPartner = {
                    showChatInfoPage = false
                    confirmationController.show("Create a new group in Rooms with ${activePartnerRef.name}.")
                },
                onToggleRestrict = {
                    if (restrictedIds.contains(activePartnerRef.id)) {
                        repository.unrestrictUser(activePartnerRef.id)
                        confirmationController.show("${activePartnerRef.name} unrestricted.")
                    } else {
                        repository.restrictUser(activePartnerRef.id)
                        confirmationController.show("${activePartnerRef.name} moved to Message requests.")
                    }
                },
                onToggleBlock = {
                    showChatInfoPage = false
                    onBlockUserTargetChange(activePartnerRef)
                },
                onReport = { reason ->
                    repository.submitSafetyReport(activePartnerRef.name, reason)
                    confirmationController.show("Report submitted.")
                },
                onClearHistory = { forBoth ->
                    repository.clearDMs(activePartnerRef.id)
                    confirmationController.show(if (forBoth) "History cleared for both." else "History cleared.")
                    showChatInfoPage = false
                },
                onDeleteChat = { forBoth ->
                    repository.deleteConversation(activePartnerRef.id)
                    confirmationController.show(if (forBoth) "Chat deleted for both." else "Chat deleted.")
                    showChatInfoPage = false
                },
                onShowMessageInChat = { msg ->
                    showChatInfoPage = false
                    jumpToMessage(msg.id)
                },
                onForwardMessage = { msg ->
                    showChatInfoPage = false
                    onMessageToForwardChange(msg)
                },
                onSaveMediaMessage = { msg ->
                    repository.toggleBookmarkMessage(activePartnerRef.id, msg.id)
                    confirmationController.show("Saved to bookmarks.")
                },
                onDeleteMessage = { msg ->
                    repository.deleteDM(activePartnerRef.id, msg.id)
                    confirmationController.show("Message deleted.")
                },
                onOpenMediaItem = { msg ->
                    showChatInfoPage = false
                    onActiveMediaLightboxMessageChange(msg)
                },
                onOpenGroupRoom = { room ->
                    showChatInfoPage = false
                    repository.setActiveRoom(room.id)
                },
                hasMoreOlderMedia = hasMoreOlderDms,
                onLoadOlderMedia = { repository.loadOlderDMs(activePartnerRef.id) {} }
            )
        }
    }

    previewStickerPackId?.let { packId ->
        co.znxdnd.echotalk.ui.components.StickerPackPreviewSheet(
            packId = packId,
            onDismiss = { previewStickerPackId = null },
            onSendSticker = { sticker ->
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
                } else {
                    onSendErrorMessageChange(err)
                }
            }
        )
    }
}

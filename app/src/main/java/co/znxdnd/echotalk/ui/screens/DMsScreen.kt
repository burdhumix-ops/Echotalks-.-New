package co.znxdnd.echotalk.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.ai.GeminiChatService
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.audio.VoiceNoteRecorder
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.data.chat.ChatAppearanceConfig
import co.znxdnd.echotalk.data.chat.ChatAppearanceStore
import co.znxdnd.echotalk.data.drafts.DraftContent
import co.znxdnd.echotalk.data.drafts.DraftRules
import co.znxdnd.echotalk.data.drafts.DraftsRepository
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.experience.Part4ToggleKeys
import co.znxdnd.echotalk.data.folders.DmFolder
import co.znxdnd.echotalk.data.folders.DmFoldersLogic
import co.znxdnd.echotalk.data.folders.DmFoldersStore
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaPrecacheCoordinator
import co.znxdnd.echotalk.data.media.MediaStagingPresentation
import co.znxdnd.echotalk.data.media.rememberMediaImportCoordinator
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.FriendRequestsPartitioner
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.personalization.SmartPersonalizationEngine
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.StoriesRepository
import co.znxdnd.echotalk.data.scheduling.ScheduledMessageStore
import co.znxdnd.echotalk.translation.ChatTranslationPreferences
import co.znxdnd.echotalk.translation.OfflineTranslationManager
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.weather.LivingCompanionCueAdapter
import co.znxdnd.echotalk.companion.weather.ReactionPlayer
import co.znxdnd.echotalk.companion.weather.pickReachTarget
import co.znxdnd.echotalk.companion.weather.reactionPlan
import co.znxdnd.echotalk.companion.weather.varyPlan
import co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder
import co.znxdnd.echotalk.premium.DataStorePremiumCache
import co.znxdnd.echotalk.premium.LimitReachedDialog
import co.znxdnd.echotalk.premium.PremiumRepository
import co.znxdnd.echotalk.premium.limit
import co.znxdnd.echotalk.premium.premiumTargetLimit
import co.znxdnd.echotalk.translation.AiQuotaExhaustedDialog
import co.znxdnd.echotalk.translation.SharedLiveTranslationCache
import co.znxdnd.echotalk.translation.TranslationLine
import co.znxdnd.echotalk.translation.TranslationRoute
import co.znxdnd.echotalk.translation.chooseRoute
import co.znxdnd.echotalk.translation.consumeAiTranslation
import co.znxdnd.echotalk.translation.liveTranslationPreview
import co.znxdnd.echotalk.translation.translationKey
import co.znxdnd.echotalk.ui.motion.isBatterySaverOn
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion
import co.znxdnd.echotalk.weather.FrameGovernor
import co.znxdnd.echotalk.weather.WeatherEffectController
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.WeatherOverlay
import co.znxdnd.echotalk.weather.deviceTier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.flow.MutableStateFlow
import co.znxdnd.echotalk.ui.components.*
import co.znxdnd.echotalk.ui.components.media.GalleryTab
import co.znxdnd.echotalk.ui.layout.rememberAdaptiveLayoutState
import co.znxdnd.echotalk.ui.screens.dms.*
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import co.znxdnd.echotalk.utils.ConversationSearchEngine
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.MessageTimelineUtils
import co.znxdnd.echotalk.utils.SmartReplyRanker
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.edit
import co.znxdnd.echotalk.data.local.settingsDataStore
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import co.znxdnd.echotalk.data.media.MediaBatchSender
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import coil.compose.AsyncImage
import co.znxdnd.echotalk.ui.components.design.*
import co.znxdnd.echotalk.ui.components.part4.*
import co.znxdnd.echotalk.ui.components.media.*
import co.znxdnd.echotalk.ui.theme.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DM_SAFETY_NOTE_DISMISSED_KEYS = stringSetPreferencesKey("dm_safety_note_dismissed_ids")

enum class BubbleAccent(val id: String, val title: String, val color: androidx.compose.ui.graphics.Color) {
    DEFAULT("default", "Classic Theme", androidx.compose.ui.graphics.Color(0xFF6366F1)),
    SUNSET_PINK("sunset", "Sunset Pink", androidx.compose.ui.graphics.Color(0xFFF43F5E)),
    ELECTRIC_CYAN("cyan", "Electric Cyan", androidx.compose.ui.graphics.Color(0xFF06B6D4)),
    EMERALD_GLOW("emerald", "Emerald Glow", androidx.compose.ui.graphics.Color(0xFF10B981)),
    MIDNIGHT_PURPLE("purple", "Midnight Purple", androidx.compose.ui.graphics.Color(0xFF8B5CF6))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DMsScreen(
    repository: EchoTalkRepository,
    onLaunchGameChallenge: (String, String) -> Unit,
    onViewProfile: (User) -> Unit,
    aiService: GeminiChatService? = null,
    onOpenSafetyCenter: (() -> Unit)? = null,
    onOpenPremium: (() -> Unit)? = null,
    aidenOverlayVisible: Boolean = false
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    val users by repository.users.collectAsState()
    val crewLoadState by repository.crewLoadState.collectAsState()
    val crewLoadError by repository.crewLoadError.collectAsState()
    val currentUser by repository.currentUser.collectAsState()
    val settings by repository.settings.collectAsState()
    val dms by repository.dms.collectAsState()
    val activePartnerId by repository.activePartnerId.collectAsState()
    val archivedPartnerIds by repository.archivedPartnerIds.collectAsState()
    val pinnedPartnerIds by repository.pinnedPartnerIds.collectAsState()
    val typingParticipants by repository.typingParticipants.collectAsState()
    val inFlightFriendRequestIds by repository.inFlightFriendRequestIds.collectAsState()
    val declinedRequestPartnerIds by repository.declinedRequestPartnerIds.collectAsState()
    val canceledRequestPartnerIds by repository.canceledRequestPartnerIds.collectAsState()
    val friendRequesterIds by repository.friendRequesterIds.collectAsState()
    val friendRequestTimestamps by repository.friendRequestTimestamps.collectAsState()
    val requestHistorySnapshots by repository.requestHistorySnapshots.collectAsState()
    val privacySyncError by repository.privacySyncError.collectAsState()
    val chatBackground by repository.chatBackground.collectAsState()
    val activeTheme by repository.theme.collectAsState()
    val semanticColors = remember(activeTheme) { ThemeManager.getSemanticColors(activeTheme) }
    val personalizationManager = remember(context) { PersonalizationManager.getInstance(context) }
    val personalizationConfig by personalizationManager.config.collectAsState()
    val precacheCoordinator = remember(context) { MediaPrecacheCoordinator.getInstance(context) }
    LaunchedEffect(Unit) {
        precacheCoordinator.pruneDrafts()
    }
    LaunchedEffect(users, dms) {
        val urlsToWarm = buildList {
            users.take(24).forEach { if (it.avatarUrl.isNotBlank()) add(it.avatarUrl) }
            dms.values.flatten().takeLast(20).forEach { msg ->
                if (!msg.mediaUrl.isNullOrBlank()) add(msg.mediaUrl)
            }
        }
        precacheCoordinator.precacheUrls(urlsToWarm)
    }
    val chatAppearanceStore = remember(context) { ChatAppearanceStore.getInstance(context) }
    val chatAppearance by chatAppearanceStore.configFlow.collectAsStateWithLifecycle(initialValue = ChatAppearanceConfig())
    val scheduledMessageStore = remember(context) { ScheduledMessageStore.getInstance(context) }
    val presenceRepo = remember { PresenceRepository.getInstance() }
    val draftsRepo = remember { DraftsRepository.getInstance() }
    val part4Store = remember(context) { ExperiencePart4Store.getInstance(context) }
    val dmFoldersStore = remember(context) { DmFoldersStore.getInstance(context) }
    val customFolders by dmFoldersStore.folders.collectAsStateWithLifecycle()
    var showFolderEditor by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<DmFolder?>(null) }
    var partnerForFolders by remember { mutableStateOf<User?>(null) }
    val part4Toggles by part4Store.toggleStates.collectAsStateWithLifecycle()
    val moodTags by part4Store.moodTags.collectAsStateWithLifecycle()
    val replyLaterItems by part4Store.replyLaterItems.collectAsStateWithLifecycle()
    var moodTagTargetMsg by remember(activePartnerId) { mutableStateOf<ChatMessage?>(null) }
    var showRewindSheet by remember(activePartnerId) { mutableStateOf(false) }
    var whileAwayDismissed by remember { mutableStateOf(false) }

    var selectedFolderTab by remember {
        mutableStateOf(
            if (personalizationConfig.personalizationEnabled) personalizationConfig.lastDmFolderTab else "all"
        )
    }
    var searchQuery by remember {
        mutableStateOf(
            if (personalizationConfig.personalizationEnabled) personalizationConfig.lastDmSearchQuery else ""
        )
    }
    var showBackgroundDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val confirmationController = rememberEchoConfirmationController(snackbarHostState)

    var messageText by remember(activePartnerId) {
        mutableStateOf(
            if (activePartnerId != null) personalizationManager.getDmDraft(activePartnerId!!) else ""
        )
    }
    var isSendViewOnce by remember { mutableStateOf(false) }
    var replyingToMessage by remember(activePartnerId) { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember(activePartnerId) { mutableStateOf<ChatMessage?>(null) }
    var showDoodleDialog by remember { mutableStateOf(false) }
    var showPhotoEditorDialog by remember { mutableStateOf(false) }
    var editorInitialUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var activeViewOnceMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var activeMediaLightboxMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showGamePicker by remember { mutableStateOf(false) }
    var sendErrorMessage by remember(activePartnerId) { mutableStateOf<String?>(null) }
    var showStickerDrawer by remember { mutableStateOf(false) }
    var showMusicPickerDialog by remember { mutableStateOf(false) }

    val dmMediaConfig = remember {
        MediaImportConfig(maxItems = 10, allowVideo = true, allowViewOnce = true, allowInlineStripMinimize = true)
    }
    val dmMediaCoordinator = rememberMediaImportCoordinator(config = dmMediaConfig)
    val dmMediaState by dmMediaCoordinator.state.collectAsStateWithLifecycle()
    val dmGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            EchoHapticManager.getInstance(context).performPixelClick(view)
            dmMediaCoordinator.enqueueUris(uris, MediaStagingPresentation.SHEET)
        }
    }
    LaunchedEffect(activePartnerId) {
        dmMediaCoordinator.clearAll()
    }

    val callController = remember { CallController.getInstance() }

    var isPageTranslationOn by remember(currentUser.id, activePartnerId) {
        mutableStateOf(
            ChatTranslationPreferences.isEnabled(context, currentUser.id, activePartnerId.orEmpty())
        )
    }
    val translatedCache = remember(activePartnerId) { mutableStateMapOf<String, String>() }
    val premiumRepo = remember(context) {
        PremiumRepository.getOrInit(DataStorePremiumCache.getInstance(context))
    }
    val entitlements by premiumRepo.state.collectAsStateWithLifecycle()
    val offlineTranslator = remember(context) { OfflineTranslationManager.getInstance(context) }
    var showAiQuotaDialog by remember { mutableStateOf(false) }
    var limitDialogBounds by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var livePreviewText by remember(activePartnerId) { mutableStateOf<String?>(null) }
    val composerTextFlow = remember(activePartnerId) { MutableStateFlow("") }
    val livePreviewOnFlow = remember(activePartnerId) { MutableStateFlow(false) }
    LaunchedEffect(messageText) { composerTextFlow.value = messageText }
    LaunchedEffect(isPageTranslationOn, entitlements.isPremium) {
        livePreviewOnFlow.value = isPageTranslationOn && entitlements.isPremium
    }
    LaunchedEffect(activePartnerId, composerTextFlow, livePreviewOnFlow) {
        val targetLang = java.util.Locale.getDefault().language.ifBlank { "en" }
        liveTranslationPreview(composerTextFlow, livePreviewOnFlow) { text ->
            val cacheKey = translationKey(targetLang, text)
            val cached = SharedLiveTranslationCache.instance.get(cacheKey)
            val route = chooseRoute(
                cached = cached != null,
                sourceLanguageDownloaded = false,
                online = true
            )
            when (route) {
                TranslationRoute.CACHED -> cached
                TranslationRoute.ON_DEVICE, TranslationRoute.AI -> {
                    val res = offlineTranslator.translate(
                        text = text,
                        targetLanguageCode = targetLang,
                        onlineFallback = { src, tgt ->
                            val quota = runCatching { consumeAiTranslation() }.getOrNull()
                            if (quota != null && !quota.allowed) {
                                showAiQuotaDialog = true
                                null
                            } else {
                                aiService?.let { svc ->
                                    runCatching { svc.translateText("Translate to $tgt only, no notes: $src") }.getOrNull()
                                }
                            }
                        }
                    )
                    res.getOrNull()?.translatedText?.also {
                        SharedLiveTranslationCache.instance.put(cacheKey, it)
                    }
                }
                TranslationRoute.UNAVAILABLE -> null
            }
        }.collect { livePreviewText = it }
    }

    var showFirestoreChatScreen by remember { mutableStateOf(false) }
    var showLettersInbox by rememberSaveable { mutableStateOf(false) }
    var showRubyChat by rememberSaveable { mutableStateOf(false) }

    val activeBubbleColor = if (personalizationConfig.hasCustomDmBubbleColor) {
        personalizationConfig.personalDmBubbleColor
    } else {
        MaterialTheme.colorScheme.primary
    }
    var showAccentPicker by remember { mutableStateOf(false) }

    var selectedMessageForMenu by remember { mutableStateOf<ChatMessage?>(null) }
    var reportMessageTarget by remember(activePartnerId) { mutableStateOf<ChatMessage?>(null) }
    var reportUserTarget by remember(activePartnerId) { mutableStateOf<User?>(null) }
    var blockUserTarget by remember(activePartnerId) { mutableStateOf<User?>(null) }
    var messageToForward by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedPartnerForActions by remember { mutableStateOf<User?>(null) }
    val dissolvingMessageIds = remember { mutableStateListOf<String>() }
    val dissolvingConversationIds = remember { mutableStateListOf<String>() }
    var partnerPendingDeletion by remember { mutableStateOf<User?>(null) }

    var safetyNotePrefsLoaded by remember { mutableStateOf(false) }
    var dismissedSafetyNoteKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(context) {
        context.settingsDataStore.data.collect { prefs ->
            dismissedSafetyNoteKeys = prefs[DM_SAFETY_NOTE_DISMISSED_KEYS] ?: emptySet()
            safetyNotePrefsLoaded = true
        }
    }

    var isRecording by remember { mutableStateOf(false) }
    var recordDuration by remember { mutableIntStateOf(0) }
    var showMicRationale by remember { mutableStateOf(false) }
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val liveVoiceLevel by voiceRecorder.liveLevel.collectAsState()
    var dmChatSearchActive by remember(activePartnerId) { mutableStateOf(false) }
    var dmChatSearchQuery by remember(activePartnerId) { mutableStateOf("") }
    val pinnedMessageIdsMap by repository.pinnedMessageIds.collectAsStateWithLifecycle()
    val bookmarkedMessageIdsMap by repository.bookmarkedMessageIds.collectAsStateWithLifecycle()
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var showSharedMediaDialog by remember { mutableStateOf(false) }
    var sharedMediaInitialTab by remember { mutableStateOf(GalleryTab.MEDIA) }

    val storiesRepository = remember(context) { StoriesRepository.getInstance(context) }
    val storyGroups by storiesRepository.storyGroups.collectAsState()
    val pendingCleanupCount by storiesRepository.pendingCleanupCount.collectAsState()
    var showStoryComposer by remember { mutableStateOf(false) }
    var activeStoryOwnerId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentUser.id, users.size) {
        storiesRepository.sweepExpiredStories()
        storiesRepository.refreshStories(users, currentUser)
    }

    DisposableEffect(Unit) {
        onDispose { voiceRecorder.cancelRecording() }
    }

    val activePartner = users.find { it.id == activePartnerId }
    val isPartnerTyping = activePartnerId?.let { typingParticipants[it] == true } ?: false
    val partnerThread = activePartnerId?.let { dms[it] } ?: emptyList()

    val acceptedPartners = users.filter { it.id != currentUser.id && it.isFriend }
    val requestPartners = users.filter { it.id != currentUser.id && !it.isFriend }
    val partitionedRequests = remember(
        users, currentUser.id, currentUser.name, friendRequesterIds, declinedRequestPartnerIds,
        canceledRequestPartnerIds, friendRequestTimestamps, requestHistorySnapshots, dms
    ) {
        FriendRequestsPartitioner.partition(
            users = users,
            currentUserId = currentUser.id,
            currentUserName = currentUser.name,
            requesterIds = friendRequesterIds,
            declinedIds = declinedRequestPartnerIds,
            canceledIds = canceledRequestPartnerIds,
            requestTimestamps = friendRequestTimestamps,
            historySnapshots = requestHistorySnapshots,
            dms = dms
        )
    }

    val unreadPartners = remember(acceptedPartners, dms, currentUser.name) {
        acceptedPartners.filter { partner ->
            val thread = dms[partner.id] ?: emptyList()
            val last = thread.lastOrNull()
            last != null && last.sender != currentUser.name && last.status != "seen"
        }
    }

    val archivedPartners = remember(users, archivedPartnerIds) {
        users.filter { archivedPartnerIds.contains(it.id) }
    }

    val displayedPartners = remember(
        selectedFolderTab, acceptedPartners, unreadPartners, requestPartners, archivedPartners, archivedPartnerIds, dms, customFolders
    ) {
        val customFolderId = DmFoldersLogic.folderIdFromTab(selectedFolderTab)
        if (customFolderId != null) {
            val folder = customFolders.firstOrNull { it.id == customFolderId }
            val memberIds = folder?.memberPartnerIds ?: emptySet()
            val allActive = (acceptedPartners + requestPartners.filter { dms.containsKey(it.id) })
                .filter { !archivedPartnerIds.contains(it.id) }
            allActive.filter { memberIds.contains(it.id) }
        } else {
            when (selectedFolderTab) {
                "personal" -> acceptedPartners.filter { !archivedPartnerIds.contains(it.id) }
                "unread" -> unreadPartners.filter { !archivedPartnerIds.contains(it.id) }
                "requests" -> requestPartners.filter { !archivedPartnerIds.contains(it.id) }
                "archive" -> archivedPartners
                else -> {
                    val withThreads = requestPartners.filter { dms.containsKey(it.id) }
                    (acceptedPartners + withThreads).filter { !archivedPartnerIds.contains(it.id) }
                }
            }
        }
    }

    val sortedPartners = remember(displayedPartners, pinnedPartnerIds, dms, personalizationConfig) {
        SmartPersonalizationEngine.rankConversations(
            partners = displayedPartners,
            pinnedIds = pinnedPartnerIds,
            dms = dms,
            config = personalizationConfig
        )
    }

    val filteredPartners = remember(sortedPartners, dms, searchQuery) {
        if (searchQuery.isBlank()) sortedPartners
        else ConversationSearchEngine.searchDmPartners(sortedPartners, dms, searchQuery)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceRecorder.startRecording()) {
                isRecording = true
                EchoHapticManager.getInstance(context).performPixelClick(view)
            } else {
                confirmationController.show("Microphone unavailable right now.")
            }
        } else {
            confirmationController.show("Microphone permission is needed for voice messages.")
        }
    }
    var lastKnownIncomingDmId by remember(activePartnerId) { mutableStateOf<String?>(null) }
    var dmHistoryInitialized by remember(activePartnerId) { mutableStateOf(false) }

    val ownerPreviewSession by repository.ownerPreviewSession.collectAsState()

    LaunchedEffect(searchQuery, selectedFolderTab, ownerPreviewSession) {
        if (ownerPreviewSession == null) {
            personalizationManager.setLastDmSearchState(searchQuery, selectedFolderTab)
            if (searchQuery.trim().length >= 2) {
                delay(700)
                personalizationManager.recordDmSearch(searchQuery)
            }
        }
    }

    LaunchedEffect(activePartnerId) {
        if (activePartnerId != null) {
            val savedDraft = personalizationManager.getDmDraft(activePartnerId!!)
            if (savedDraft.isNotBlank()) {
                confirmationController.show("Draft restored.")
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordDuration = 0
            while (isRecording) {
                delay(1000)
                recordDuration += 1
            }
        }
    }

    if (ownerPreviewSession != null) {
        DmPreviewPrivacyShield(currentUser = currentUser, onExitPreview = { repository.exitOwnerPreview() })
        return
    }

    val adaptiveLayout = rememberAdaptiveLayoutState()
    val dmListSavedScroll = remember { repository.getScrollPosition("tab:dms") }
    val dmListState = rememberLazyListState(
        initialFirstVisibleItemIndex = dmListSavedScroll.first,
        initialFirstVisibleItemScrollOffset = dmListSavedScroll.second
    )

    LaunchedEffect(Unit) {
        repository.scrollToTopEvents.collect { tabId ->
            if (tabId == NavTab.DMS.id && (activePartner == null || adaptiveLayout.isTwoPaneSplit)) {
                dmListState.animateScrollToItem(0)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            repository.saveScrollPosition("tab:dms", dmListState.firstVisibleItemIndex, dmListState.firstVisibleItemScrollOffset)
        }
    }

    LaunchedEffect(dmListState.firstVisibleItemIndex, dmListState.firstVisibleItemScrollOffset) {
        repository.saveScrollPosition("tab:dms", dmListState.firstVisibleItemIndex, dmListState.firstVisibleItemScrollOffset)
    }

    // -------------------------------------------------------------
    // RENDER CONVERSATION PANE
    // -------------------------------------------------------------
    val coroutineScope = rememberCoroutineScope()
    val renderConversationPane: @Composable (User, Modifier) -> Unit = { activePartnerRef, paneModifier ->
        if (showFirestoreChatScreen) {
            Box(modifier = paneModifier) {
                ChatScreen(
                    repository = repository,
                    recipientId = activePartnerRef.id,
                    recipientName = activePartnerRef.name,
                    recipientAvatar = activePartnerRef.avatarUrl,
                    onBack = { showFirestoreChatScreen = false },
                    onViewProfile = { onViewProfile(activePartnerRef) }
                )
            }
        } else {
            BackHandler(enabled = !showFirestoreChatScreen) {
                when {
                    dmMediaState.presentation == MediaStagingPresentation.FULLSCREEN_STUDIO -> {
                        dmMediaCoordinator.setPresentation(MediaStagingPresentation.SHEET)
                    }
                    dmMediaState.presentation == MediaStagingPresentation.SHEET -> {
                        dmMediaCoordinator.setPresentation(MediaStagingPresentation.INLINE_STRIP)
                    }
                    selectedMessageForMenu != null -> selectedMessageForMenu = null
                    showStickerDrawer -> showStickerDrawer = false
                    showMusicPickerDialog -> showMusicPickerDialog = false
                    showGamePicker -> showGamePicker = false
                    showPhotoEditorDialog -> showPhotoEditorDialog = false
                    showDoodleDialog -> showDoodleDialog = false
                    else -> repository.setActivePartner(null)
                }
            }

            val partnerThreadRef = dms[activePartnerRef.id] ?: emptyList()
            LaunchedEffect(activePartnerRef.id, isPageTranslationOn, partnerThreadRef.size, entitlements.isPremium) {
                if (isPageTranslationOn && entitlements.isPremium) {
                    val targetLang = java.util.Locale.getDefault().language.ifBlank { "en" }
                    val translator = OfflineTranslationManager.getInstance(context)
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
                                val res = translator.translate(
                                    text = m.text,
                                    targetLanguageCode = targetLang,
                                    onlineFallback = { srcText, tgt ->
                                        val quota = runCatching { consumeAiTranslation() }.getOrNull()
                                        if (quota != null && !quota.allowed) {
                                            showAiQuotaDialog = true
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
                    highlightedMessageId = targetId
                    coroutineScope.launch {
                        if (reduceMotionForJump) listState.scrollToItem(listItemIndex)
                        else listState.animateScrollToItem(listItemIndex)
                        delay(2000)
                        if (highlightedMessageId == targetId) highlightedMessageId = null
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
                    if (latest.sender != currentUser.name) {
                        lastKnownIncomingDmId = latest.id
                    }
                    if (isNearBottom) {
                        repository.markDmConversationRead(activePartnerRef.id, latest.id)
                    }
                    dmHistoryInitialized = true
                }
            }

            val isAuroraPulse = ThemeManager.colors.isAuroraPulse

            Column(modifier = paneModifier.echoScreenBackground()) {
                DmConversationTopBar(
                    activePartner = activePartnerRef,
                    currentUserId = currentUser.id,
                    isPartnerTyping = isPartnerTyping,
                    isPartnerBlocked = settings.blockedUsers.contains(activePartnerRef.id),
                    isTwoPaneSplit = adaptiveLayout.isTwoPaneSplit,
                    isShortAndNarrow = adaptiveLayout.isShortAndNarrow,
                    isAuroraPulse = isAuroraPulse,
                    activeBubbleColor = activeBubbleColor,
                    dmChatSearchActive = dmChatSearchActive,
                    dmChatSearchQuery = dmChatSearchQuery,
                    isPageTranslationOn = isPageTranslationOn,
                    chatRewindEnabled = part4Toggles[Part4ToggleKeys.CHAT_REWIND] == true,
                    pinnedMessages = partnerThreadRef.filter { currentPinnedIds.contains(it.id) },
                    partnerThread = partnerThreadRef,
                    presenceRepo = presenceRepo,
                    onBack = { repository.setActivePartner(null) },
                    onViewProfile = { onViewProfile(activePartnerRef) },
                    onAudioCall = { callController.startOutgoingCall(activePartnerRef, CallType.AUDIO) },
                    onVideoCall = { callController.startOutgoingCall(activePartnerRef, CallType.VIDEO) },
                    onToggleChatSearch = {
                        dmChatSearchActive = !dmChatSearchActive
                        if (!dmChatSearchActive) dmChatSearchQuery = ""
                    },
                    onChatSearchQueryChange = { dmChatSearchQuery = it },
                    onCloseChatSearch = { dmChatSearchActive = false },
                    onOpenSharedMedia = { tab ->
                        sharedMediaInitialTab = tab
                        showSharedMediaDialog = true
                    },
                    onToggleTranslation = { next ->
                        if (next && !entitlements.isPremium) {
                            isPageTranslationOn = false
                            confirmationController.show(
                                message = "Live translation is included with Premium.",
                                actionLabel = if (onOpenPremium != null) "See Premium" else null,
                                onAction = { onOpenPremium?.invoke() }
                            )
                        } else {
                            isPageTranslationOn = next
                            if (!next) translatedCache.clear()
                        }
                    },
                    onOpenWallpaper = { showBackgroundDialog = true },
                    onOpenAccentPicker = { showAccentPicker = true },
                    onOpenRewindSheet = { showRewindSheet = true },
                    onReportUser = { reportUserTarget = activePartnerRef },
                    onToggleBlockUser = { blockUserTarget = activePartnerRef },
                    onRequestDeleteChat = { partnerPendingDeletion = activePartnerRef },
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
                        dismissedSafetyNoteKeys = dismissedSafetyNoteKeys + dismissedKey
                        coroutineScope.launch {
                            context.settingsDataStore.edit { prefs ->
                                val existing = prefs[DM_SAFETY_NOTE_DISMISSED_KEYS] ?: emptySet()
                                prefs[DM_SAFETY_NOTE_DISMISSED_KEYS] = existing + dismissedKey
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
                        messageText = draft.body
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
                    onDismiss = { showGamePicker = false }
                )

                val weatherPrefs by CustomizationStateHolder.weatherPrefs.collectAsStateWithLifecycle()
                val reduceMotionWeather = rememberReduceMotion()
                val batterySaverOn = remember(context) { isBatterySaverOn(context) }
                val weatherTier = remember(context) { deviceTier(context) }
                val weatherLifecycleOwner = LocalLifecycleOwner.current
                val companionController = remember(context) { LivingCompanionController.getInstance(context) }
                val companionCueAdapter = remember(companionController) {
                    LivingCompanionCueAdapter(companionController)
                }
                companionCueAdapter.batterySaver = batterySaverOn
                val reactionPlayer = remember(coroutineScope, companionCueAdapter) {
                    ReactionPlayer(scope = coroutineScope, sink = companionCueAdapter)
                }
                var messageAreaSize by remember { mutableStateOf(Size.Zero) }
                var messageAreaOriginInRoot by remember { mutableStateOf(Offset.Zero) }
                val messageBubbleBounds = remember(activePartnerRef.id) { mutableStateMapOf<String, Rect>() }
                var lastWeatherMsgId by remember(activePartnerRef.id) { mutableStateOf("init") }
                var activeWeatherKind by remember(activePartnerRef.id) { mutableStateOf<WeatherKind?>(null) }
                var weatherBudgetScale by remember { mutableFloatStateOf(1f) }
                val weatherGovernor = remember { FrameGovernor { weatherBudgetScale = it } }
                val weatherController = remember(activePartnerRef.id, coroutineScope) {
                    WeatherEffectController(
                        scope = coroutineScope,
                        onPlay = { kind ->
                            activeWeatherKind = kind
                            if (weatherPrefs.companionReacts) {
                                val target = if (messageAreaSize.width > 0f && messageAreaSize.height > 0f) {
                                    pickReachTarget(messageAreaSize, messageBubbleBounds.values.toList())
                                } else null
                                val plan = varyPlan(reactionPlan(kind, target), lastWeatherMsgId)
                                reactionPlayer.play(
                                    plan = plan,
                                    reduceMotion = reduceMotionWeather,
                                    batterySaver = batterySaverOn
                                )
                            }
                        },
                        onStop = {
                            activeWeatherKind = null
                            reactionPlayer.cancel()
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .onSizeChanged { messageAreaSize = Size(it.width.toFloat(), it.height.toFloat()) }
                        .onGloballyPositioned { coords ->
                            messageAreaOriginInRoot = coords.boundsInRoot().topLeft
                        }
                        .pointerInput(reactionPlayer) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.type == PointerEventType.Press) {
                                        reactionPlayer.interrupt()
                                    }
                                }
                            }
                        }
                ) {
                    if (chatBackground.gradientColors != null) {
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                Brush.verticalGradient(colors = chatBackground.gradientColors!!.map { Color(it) })
                            )
                        )
                    } else if (chatBackground.imageUrl != null) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(data = chatBackground.imageUrl, width = 480.dp, height = 720.dp),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!isAuroraPulse) {
                        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0E1621)))
                    }

                    if (chatBackground.scrimAlpha > 0f && (!isAuroraPulse || chatBackground.gradientColors != null || chatBackground.imageUrl != null)) {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = chatBackground.scrimAlpha)))
                    }
                    var knownMessageIds by remember(activePartnerRef.id) {
                        mutableStateOf(partnerThreadRef.map { it.id }.toSet())
                    }
                    LaunchedEffect(activePartnerRef.id) {
                        CustomizationStateHolder.hydrate(context) { currentUser.id }
                    }
                    LaunchedEffect(partnerThreadRef.lastOrNull()?.id, weatherPrefs, isPageTranslationOn, entitlements.isPremium) {
                        val newest = partnerThreadRef.lastOrNull() ?: return@LaunchedEffect
                        if (newest.id !in knownMessageIds) {
                            knownMessageIds = knownMessageIds + newest.id
                            lastWeatherMsgId = newest.id
                            val shouldPauseForBattery = batterySaverOn && weatherPrefs.pauseInBatterySaver
                            if (!shouldPauseForBattery) {
                                weatherController.onNewMessage(
                                    messageId = newest.id,
                                    text = newest.text,
                                    enabled = weatherPrefs.enabledKinds(),
                                    arrivedNow = true
                                )
                            }
                            if (isPageTranslationOn && entitlements.isPremium &&
                                !newest.sender.equals(currentUser.name, ignoreCase = true) &&
                                newest.text.isNotBlank() &&
                                !translatedCache.containsKey(newest.id)
                            ) {
                                val targetLang = java.util.Locale.getDefault().language.ifBlank { "en" }
                                val cacheKey = translationKey(targetLang, newest.text)
                                val cached = SharedLiveTranslationCache.instance.get(cacheKey)
                                if (cached != null) {
                                    translatedCache[newest.id] = cached
                                } else {
                                    coroutineScope.launch {
                                        val res = offlineTranslator.translate(
                                            text = newest.text,
                                            targetLanguageCode = targetLang,
                                            onlineFallback = { src, tgt ->
                                                val quota = runCatching { consumeAiTranslation() }.getOrNull()
                                                if (quota != null && !quota.allowed) {
                                                    showAiQuotaDialog = true
                                                    null
                                                } else {
                                                    aiService?.let { svc ->
                                                        runCatching { svc.translateText("Translate to $tgt only, no notes: $src") }.getOrNull()
                                                    }
                                                }
                                            }
                                        )
                                        res.getOrNull()?.translatedText?.let { tr ->
                                            SharedLiveTranslationCache.instance.put(cacheKey, tr)
                                            translatedCache[newest.id] = tr
                                        }
                                    }
                                }
                            }
                        }
                    }
                    LaunchedEffect(weatherLifecycleOwner, weatherController, reactionPlayer) {
                        weatherLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                            try {
                                awaitCancellation()
                            } finally {
                                weatherController.cancel()
                                reactionPlayer.cancel()
                            }
                        }
                    }
                    val showWeatherLayer = activeWeatherKind != null && !(batterySaverOn && weatherPrefs.pauseInBatterySaver)
                    if (showWeatherLayer) {
                        WeatherOverlay(
                            kind = activeWeatherKind,
                            intensity = weatherPrefs.intensityValue(),
                            reduceMotion = reduceMotionWeather,
                            batterySaver = batterySaverOn,
                            tier = weatherTier,
                            budgetScale = weatherBudgetScale,
                            onFrameDtMs = { weatherGovernor.onFrame(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        if (part4Toggles[Part4ToggleKeys.ANNIVERSARY_CARDS] == true && partnerThreadRef.isNotEmpty()) {
                            item(key = "private_anniversary_card", contentType = "private_anniversary_card") {
                                PrivateAnniversaryCard(
                                    text = ExperiencePart4Store.buildPrivateAnniversaryText(activePartnerRef.name)
                                )
                            }
                        }
                        if (hasMoreOlderDms) {
                            item(key = "load_older_dms", contentType = "load_more") {
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                                    TextButton(
                                        enabled = !isLoadingOlderDms,
                                        onClick = {
                                            isLoadingOlderDms = true
                                            repository.loadOlderDMs(activePartnerRef.id) { isLoadingOlderDms = false }
                                        }
                                    ) {
                                        Text(text = if (isLoadingOlderDms) "Loading..." else "Load older messages", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }

                        itemsIndexed(
                            timelineItems,
                            key = { _, item -> item.message.id },
                            contentType = { _, item ->
                                when {
                                    item.message.isMusic -> "dm_music"
                                    item.message.isChallenge -> "dm_challenge"
                                    !item.message.mediaUrl.isNullOrBlank() -> "dm_media"
                                    else -> "dm_text"
                                }
                            }
                        ) { _, item ->
                            val msg = item.message
                            val showUnreadHere = item.message.id == lastReadMessageId && dmChatSearchQuery.isBlank()
                            val isMe = msg.sender == currentUser.name
                            val isDissolving = dissolvingMessageIds.contains(msg.id)
                            val bubbleColor = if (isMe) activeBubbleColor else MaterialTheme.colorScheme.surfaceVariant
                            val isTranslated = translatedCache.containsKey(msg.id)
                            val showLiveTranslationLine = isPageTranslationOn && entitlements.isPremium && !isMe && msg.text.isNotBlank() && !msg.isMusic && !msg.isAudio && !msg.isSticker && !msg.isChallenge
                            val displayedText = if (isTranslated && !showLiveTranslationLine) translatedCache[msg.id] ?: msg.text else msg.text

                            val itemTopSpacing = when {
                                item.dateDividerLabel != null || showUnreadHere -> 6.dp
                                item.isFirstInGroup -> 10.dp
                                else -> 2.dp
                            }

                            DisposableEffect(msg.id) {
                                onDispose { messageBubbleBounds.remove(msg.id) }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = itemTopSpacing)
                                    .onGloballyPositioned { coords ->
                                        val r = coords.boundsInRoot()
                                        val rel = Rect(
                                            left = (r.left - messageAreaOriginInRoot.x - 12f).coerceAtLeast(0f),
                                            top = (r.top - messageAreaOriginInRoot.y - 12f).coerceAtLeast(0f),
                                            right = r.right - messageAreaOriginInRoot.x + 12f,
                                            bottom = r.bottom - messageAreaOriginInRoot.y + 12f
                                        )
                                        messageBubbleBounds[msg.id] = rel
                                    }
                                    .animateItem()
                                    .viewportFadeIn(key = msg.id, slideOffsetDp = 12f)
                            ) {
                                item.dateDividerLabel?.let { TelegramDateDivider(text = it) }
                                if (showUnreadHere) ChatNewMessagesDivider()

                                TelegramDustDisintegrator(
                                    isDissolving = isDissolving,
                                    onDissolved = {
                                        val deletedIdx = partnerThreadRef.indexOfFirst { it.id == msg.id }.coerceAtLeast(0)
                                        repository.deleteDM(activePartnerRef.id, msg.id)
                                        dissolvingMessageIds.remove(msg.id)
                                        confirmationController.show(
                                            message = "Message deleted.",
                                            actionLabel = "Undo",
                                            onAction = { repository.restoreDMMessage(activePartnerRef.id, msg, deletedIdx) }
                                        )
                                    }
                                ) {
                                    TelegramChatBubble(
                                        message = msg,
                                        isMe = isMe,
                                        bubbleColor = bubbleColor,
                                        displayedText = displayedText,
                                        onLongPress = { selectedMessageForMenu = msg },
                                        onTap = {
                                            if (msg.isViewOnce) activeViewOnceMessage = msg
                                            else {
                                                val mUrl = msg.mediaUrl
                                                val isOpenableMedia = msg.isDoodle || (!mUrl.isNullOrBlank() && (mUrl.startsWith("/") || mUrl.startsWith("http") || mUrl.startsWith("content://") || mUrl.startsWith("file://")))
                                                if (isOpenableMedia) activeMediaLightboxMessage = msg
                                            }
                                        },
                                        onViewOnceClick = { activeViewOnceMessage = msg },
                                        onLaunchGame = { gameId, challenger -> onLaunchGameChallenge(gameId, challenger) },
                                        onReactionClick = { emoji ->
                                            if (!repository.canAddReactionEmoji(msg, emoji)) {
                                                limitDialogBounds = repository.currentReactionLimit() to repository.premiumReactionLimit()
                                            } else {
                                                val added = repository.toggleReactionOnDM(activePartnerRef.id, msg.id, emoji)
                                                confirmationController.show(if (added) "Reaction added." else "Reaction removed.")
                                            }
                                        },
                                        messageTextSizeSp = chatAppearance.resolvedTextSize.sp.coerceAtLeast(12f),
                                        bubbleStyle = chatAppearance.resolvedBubbleStyle,
                                        chatDensity = chatAppearance.resolvedDensity,
                                        onRetryFailed = {
                                            coroutineScope.launch {
                                                val (ok, err) = repository.retryFailedDMWithUpload(context, activePartnerRef.id, msg.id)
                                                if (ok) {
                                                    EchoHapticManager.getInstance(context).performMessageSent(view)
                                                    SoundEffectManager.getInstance(context).playSendMessage()
                                                } else {
                                                    sendErrorMessage = err
                                                    confirmationController.show(err ?: "Something went wrong. Try again.")
                                                }
                                            }
                                        },
                                        isFirstInGroup = item.isFirstInGroup,
                                        isLastInGroup = item.isLastInGroup,
                                        showMetadata = item.isLastInGroup,
                                        musicConversationId = dmSyncConvId,
                                        musicPartnerId = activePartnerRef.id,
                                        musicPartnerName = activePartnerRef.name,
                                        onReplyClick = { replyTargetId ->
                                            if (!replyTargetId.isNullOrBlank()) jumpToMessage(replyTargetId)
                                        },
                                        isPinned = currentPinnedIds.contains(msg.id),
                                        isBookmarked = currentBookmarkedIds.contains(msg.id),
                                        moodTag = if (part4Toggles[Part4ToggleKeys.MESSAGE_MOOD_TAGS] == true) moodTags[msg.id] else null,
                                        modifier = if (msg.id == highlightedMessageId) {
                                            Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                        } else Modifier
                                    )
                                }
                                if (showLiveTranslationLine) {
                                    TranslationLine(
                                        translation = translatedCache[msg.id],
                                        modifier = Modifier.padding(start = 12.dp, end = 48.dp, top = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    JumpToLatestButton(
                        visible = !isNearBottom && displayedMessages.isNotEmpty(),
                        unreadCount = unreadWhileScrolledUp,
                        onClick = {
                            coroutineScope.launch {
                                if (displayedMessages.isNotEmpty()) {
                                    val targetIdx = (displayedMessages.lastIndex + if (hasMoreOlderDms) 1 else 0).coerceAtLeast(0)
                                    if (EchoAnimations.isMotionReduced()) listState.scrollToItem(targetIdx)
                                    else listState.animateScrollToItem(targetIdx)
                                    unreadWhileScrolledUp = 0
                                }
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 12.dp)
                    )

                    EchoConfirmationSnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                if (sendErrorMessage != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().background(Color(0x28E11D48)).padding(horizontal = 12.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = sendErrorMessage ?: "",
                            fontSize = 11.sp,
                            color = Color(0xFFFB7185),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { sendErrorMessage = null }, modifier = Modifier.size(22.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss error", tint = Color.Gray, modifier = Modifier.size(13.dp))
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
                                                sendErrorMessage = err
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

                TelegramInputBar(
                    messageText = messageText,
                    onMessageChange = { newText ->
                        messageText = newText
                        personalizationManager.saveDmDraft(activePartnerRef.id, newText)
                        precacheCoordinator.syncDmDraft(activePartnerRef.id, newText)
                        repository.setUserTyping(activePartnerRef.id, newText.isNotBlank())
                    },
                    onOpenGallery = {
                        dmGalleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    },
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
                                                    isRecording = false
                                                    voiceRecorder.cancelRecording()
                                                    confirmationController.show("Voice note discarded.")
                                                },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Cancel Recording", tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                                            }
                                            Button(
                                                onClick = {
                                                    isRecording = false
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
                                                                sendErrorMessage = uploadErr.message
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
                                                                    sendErrorMessage = err
                                                                }
                                                            }
                                                        }
                                                    }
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
                            if (dmMediaState.hasAnyItems && !dmMediaState.isSendingBatch) {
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
                                            messageText = ""
                                            personalizationManager.saveDmDraft(activePartnerRef.id, "")
                                            pendingRestoreDraft = null
                                            draftsRepo.delete(dmDraftKey)
                                            isSendViewOnce = false
                                            replyingToMessage = null
                                            sendErrorMessage = null
                                        }
                                    }
                                    if (!res.firstError.isNullOrBlank()) {
                                        sendErrorMessage = res.firstError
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
                                messageText = ""
                                personalizationManager.saveDmDraft(activePartnerRef.id, "")
                                pendingRestoreDraft = null
                                coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                                editingMessage = null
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
                                        messageText = ""
                                        personalizationManager.saveDmDraft(activePartnerRef.id, "")
                                        pendingRestoreDraft = null
                                        coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                                        isSendViewOnce = false
                                        replyingToMessage = null
                                        sendErrorMessage = null
                                    } else {
                                        EchoHapticManager.getInstance(context).performAlertReceived(view)
                                        val failed = repository.recordFailedDM(
                                            recipientId = activePartnerRef.id,
                                            text = trimmedBody,
                                            isViewOnce = isSendViewOnce,
                                            replyToId = replyingToMessage?.id,
                                            replyToSender = replyingToMessage?.sender,
                                            replyToText = replyingToMessage?.text
                                        )
                                        messageText = ""
                                        personalizationManager.saveDmDraft(activePartnerRef.id, "")
                                        pendingRestoreDraft = null
                                        coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                                        isSendViewOnce = false
                                        replyingToMessage = null
                                        sendErrorMessage = err
                                        confirmationController.show(
                                            message = err ?: "Something went wrong. Try again.",
                                            actionLabel = "Retry",
                                            onAction = {
                                                val retryRes = repository.retryFailedDM(activePartnerRef.id, failed.id)
                                                if (!retryRes.first) {
                                                    sendErrorMessage = retryRes.second ?: "Retry failed."
                                                    EchoHapticManager.getInstance(context).performAlertReceived(view)
                                                } else {
                                                    sendErrorMessage = null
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
                                sendErrorMessage = err
                                confirmationController.show(err ?: "Something went wrong. Try again.")
                            }
                        }
                    },
                    onOpenStickerDrawer = { showStickerDrawer = true },
                    isSendViewOnce = isSendViewOnce,
                    onToggleViewOnce = {
                        isSendViewOnce = !isSendViewOnce
                        if (dmMediaState.hasAnyItems) dmMediaCoordinator.setAllViewOnce(isSendViewOnce)
                    },
                    onOpenPhotoEditor = { showPhotoEditorDialog = true },
                    onOpenDoodle = { showDoodleDialog = true },
                    onToggleVoiceRecording = {
                        if (isRecording) {
                            isRecording = false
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
                                        sendErrorMessage = uploadErr.message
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
                                            sendErrorMessage = err
                                        }
                                    }
                                } else {
                                    confirmationController.show("Voice note too short.")
                                }
                            }
                        } else {
                            val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().onVoiceRecordingOrCallStarted()
                                if (voiceRecorder.startRecording()) {
                                    isRecording = true
                                    EchoHapticManager.getInstance(context).performPixelClick(view)
                                } else {
                                    confirmationController.show("Unable to access microphone.")
                                }
                            } else {
                                showMicRationale = true
                            }
                        }
                    },
                    isRecording = isRecording,
                    onOpenGameChallenge = {
                        val next = !showGamePicker
                        showGamePicker = next
                        if (next) SoundEffectManager.getInstance(context).playOpenDrawer()
                    },
                    onOpenMusicPicker = {
                        showMusicPickerDialog = true
                        SoundEffectManager.getInstance(context).playOpenDrawer()
                    },
                    onOpenSchedule = { showScheduleSheet = true },
                    isInputBlocked = isInputBlocked,
                    placeholder = if (editingMessage != null) "Edit message..." else "Message ${activePartnerRef.name}...",
                    replyingToText = replyingToMessage?.let { "${it.sender}: ${it.text.take(40)}" },
                    onCancelReply = { replyingToMessage = null },
                    editingMessageText = editingMessage?.let { it.text.take(40) },
                    onCancelEdit = {
                        editingMessage = null
                        messageText = ""
                        personalizationManager.saveDmDraft(activePartnerRef.id, "")
                        pendingRestoreDraft = null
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
                            showAiQuotaDialog = false
                            if (onOpenPremium != null) {
                                onOpenPremium()
                            } else {
                                confirmationController.show("Open Settings → Premium to unlock 100 AI translations a day.")
                            }
                        },
                        onDismiss = { showAiQuotaDialog = false }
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
                    blockedUsers = settings.blockedUsers,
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
                    onSelectedMessageForMenuChange = { selectedMessageForMenu = it },
                    onReplyToMessage = { replyingToMessage = it },
                    onEditMessage = { msg ->
                        editingMessage = msg
                        messageText = msg.text
                    },
                    messageToForward = messageToForward,
                    onMessageToForwardChange = { messageToForward = it },
                    moodTagTargetMsg = moodTagTargetMsg,
                    onMoodTagTargetMsgChange = { moodTagTargetMsg = it },
                    showRewindSheet = showRewindSheet,
                    onShowRewindSheetChange = { showRewindSheet = it },
                    showSharedMediaDialog = showSharedMediaDialog,
                    sharedMediaInitialTab = sharedMediaInitialTab,
                    onShowSharedMediaDialogChange = { showSharedMediaDialog = it },
                    showAccentPicker = showAccentPicker,
                    onShowAccentPickerChange = { showAccentPicker = it },
                    reportMessageTarget = reportMessageTarget,
                    onReportMessageTargetChange = { reportMessageTarget = it },
                    reportUserTarget = reportUserTarget,
                    onReportUserTargetChange = { reportUserTarget = it },
                    blockUserTarget = blockUserTarget,
                    onBlockUserTargetChange = { blockUserTarget = it },
                    onJumpToMessage = jumpToMessage,
                    onSendError = { sendErrorMessage = it },
                    entitlements = entitlements,
                    onOpenPremium = onOpenPremium,
                    onReactionLimitReached = { cur, max -> limitDialogBounds = cur to max }
                )

                if (showMicRationale) {
                    PermissionRationaleDialog(
                        title = androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.permission_mic_title),
                        body = androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.permission_mic_body),
                        dialogTestTag = "dm_mic_rationale_dialog",
                        continueTestTag = "dm_mic_rationale_continue",
                        dismissTestTag = "dm_mic_rationale_not_now",
                        onContinue = {
                            showMicRationale = false
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onDismiss = { showMicRationale = false }
                    )
                }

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
                    onDismissStickerDrawer = { showStickerDrawer = false },
                    showMusicPickerDialog = showMusicPickerDialog,
                    onDismissMusicPickerDialog = { showMusicPickerDialog = false },
                    showPhotoEditorDialog = showPhotoEditorDialog,
                    editorInitialUri = editorInitialUri,
                    onClosePhotoEditor = {
                        showPhotoEditorDialog = false
                        editorInitialUri = null
                    },
                    showScheduleSheet = showScheduleSheet,
                    onDismissScheduleSheet = { showScheduleSheet = false },
                    activeMediaLightboxMessage = activeMediaLightboxMessage,
                    onOpenEditorWithUri = { uri ->
                        editorInitialUri = uri
                        showPhotoEditorDialog = true
                    },
                    onDismissMediaLightbox = { activeMediaLightboxMessage = null },
                    onReportMessageFromViewer = { target -> reportMessageTarget = target },
                    showDoodleDialog = showDoodleDialog,
                    onDismissDoodleDialog = { showDoodleDialog = false },
                    activeViewOnceMessage = activeViewOnceMessage,
                    onDismissViewOnce = { activeViewOnceMessage = null },
                    onClearComposerAfterBatchSend = {
                        messageText = ""
                        personalizationManager.saveDmDraft(activePartnerRef.id, "")
                        isSendViewOnce = false
                        replyingToMessage = null
                        sendErrorMessage = null
                    },
                    onClearComposerAfterSchedule = {
                        messageText = ""
                        personalizationManager.saveDmDraft(activePartnerRef.id, "")
                        pendingRestoreDraft = null
                        coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                    },
                    onSendError = { sendErrorMessage = it },
                    entitlements = entitlements,
                    onOpenPremium = onOpenPremium,
                    onScheduledLimitReached = { cur, max -> limitDialogBounds = cur to max }
                )
            }
        }
    }

    // -------------------------------------------------------------
    // RENDER INBOX PANE
    // -------------------------------------------------------------
    val renderInboxPane: @Composable (Modifier) -> Unit = { paneModifier ->
        DmInboxPane(
            paneModifier = paneModifier,
            repository = repository,
            personalizationManager = personalizationManager,
            personalizationConfig = personalizationConfig,
            storiesRepository = storiesRepository,
            part4Store = part4Store,
            part4Toggles = part4Toggles,
            replyLaterItems = replyLaterItems,
            whileAwayDismissed = whileAwayDismissed,
            onDismissWhileAway = { whileAwayDismissed = true },
            users = users,
            currentUser = currentUser,
            dms = dms,
            acceptedPartners = acceptedPartners,
            requestPartners = requestPartners,
            unreadPartners = unreadPartners,
            archivedPartners = archivedPartners,
            filteredPartners = filteredPartners,
            archivedPartnerIds = archivedPartnerIds,
            pinnedPartnerIds = pinnedPartnerIds,
            typingParticipants = typingParticipants,
            activePartner = activePartner,
            activePartnerId = activePartnerId,
            selectedFolderTab = selectedFolderTab,
            onSelectFolderTab = { selectedFolderTab = it },
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            partitionedRequests = partitionedRequests,
            crewLoadState = crewLoadState,
            crewLoadError = crewLoadError,
            inFlightFriendRequestIds = inFlightFriendRequestIds,
            dmPermissions = settings.dmPermissions,
            privacySyncError = privacySyncError,
            storyGroups = storyGroups,
            pendingCleanupCount = pendingCleanupCount,
            dmListState = dmListState,
            isTwoPaneSplit = adaptiveLayout.isTwoPaneSplit,
            dissolvingConversationIds = dissolvingConversationIds,
            snackbarHostState = snackbarHostState,
            onOpenBackgroundDialog = { showBackgroundDialog = true },
            onOpenFirestoreCloudChats = { showFirestoreChatScreen = true },
            onOpenStoryComposer = { showStoryComposer = true },
            onOpenStoryGroup = { group -> activeStoryOwnerId = group.owner.id },
            onOpenLettersInbox = { showLettersInbox = true },
            onSelectPartnerForActions = { partner -> selectedPartnerForActions = partner },
            onRequestDeletePartner = { partner -> partnerPendingDeletion = partner },
            ghostMode = settings.ghostMode,
            showOnlineStatus = settings.onlineStatus,
            onUpdateGhostMode = { repository.updateGhostMode(it) },
            onUpdateShowOnlineStatus = { repository.updateOnlineStatus(it) },
            entitlements = entitlements,
            onPinLimitReached = { cur, max -> limitDialogBounds = cur to max },
            onFolderLimitReached = { cur, max -> limitDialogBounds = cur to max },
            customFolders = customFolders,
            onOpenCreateFolder = {
                editingFolder = null
                showFolderEditor = true
            },
            onEditFolder = { folder ->
                editingFolder = folder
                showFolderEditor = true
            },
            onViewPartnerProfile = onViewProfile,
            onOpenRubyChat = { showRubyChat = true }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (adaptiveLayout.isTwoPaneSplit) {
            Row(modifier = Modifier.fillMaxSize()) {
                renderInboxPane(Modifier.weight(0.38f).fillMaxHeight())
                VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
                Box(modifier = Modifier.weight(0.62f).fillMaxHeight()) {
                    if (activePartner != null) {
                        renderConversationPane(activePartner, Modifier.fillMaxSize())
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().echoScreenBackground().testTag("dm_two_pane_empty_state"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Forum,
                                    contentDescription = "Select a conversation",
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Select a conversation",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pick any chat on the left to read messages or send a reply without leaving your inbox.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (activePartner != null) {
                renderConversationPane(activePartner, Modifier.fillMaxSize())
            } else {
                renderInboxPane(Modifier.fillMaxSize())
            }
        }

        if (showLettersInbox) {
            BackHandler { showLettersInbox = false }
            co.znxdnd.echotalk.ui.screens.letters.LettersInboxScreen(
                currentUserId = currentUser.id,
                friends = acceptedPartners,
                onBack = { showLettersInbox = false },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!showLettersInbox && !showRubyChat) {
            val rubyState = remember(showRubyChat) {
                co.znxdnd.echotalk.companion.ruby.RubyPrefsStore.load(context)
            }
            co.znxdnd.echotalk.companion.ruby.RubyVisitSafeAreaWidget(
                rubyVisitsEnabled = rubyState.settings.rubyVisitsChats,
                aidenOverlayVisible = aidenOverlayVisible,
                onOpenRubyChat = { showRubyChat = true },
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }

        if (showRubyChat) {
            co.znxdnd.echotalk.companion.ruby.RubyChatScreen(
                onBack = { showRubyChat = false },
                onOpenSafetyCenter = onOpenSafetyCenter,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    DmInboxModalsHost(
        repository = repository,
        storiesRepository = storiesRepository,
        currentUser = currentUser,
        users = users,
        blockedUsers = settings.blockedUsers,
        dms = dms,
        chatBackground = chatBackground,
        showBackgroundDialog = showBackgroundDialog,
        onDismissBackgroundDialog = { showBackgroundDialog = false },
        showStoryComposer = showStoryComposer,
        onShowStoryComposerChange = { showStoryComposer = it },
        activeStoryOwnerId = activeStoryOwnerId,
        onActiveStoryOwnerIdChange = { activeStoryOwnerId = it },
        storyGroups = storyGroups,
        selectedPartnerForActions = selectedPartnerForActions,
        onDismissPartnerActions = { selectedPartnerForActions = null },
        partnerPendingDeletion = partnerPendingDeletion,
        onRequestDeletePartner = { partnerPendingDeletion = it },
        onDismissDeletePartner = { partnerPendingDeletion = null },
        activePartnerId = activePartnerId,
        dissolvingConversationIds = dissolvingConversationIds,
        snackbarHostState = snackbarHostState,
        confirmationController = confirmationController,
        onViewProfile = onViewProfile,
        onPinLimitReached = { cur, max -> limitDialogBounds = cur to max },
        onAssignFolders = { partner -> partnerForFolders = partner }
    )

    if (showFolderEditor) {
        val assignablePartners = remember(acceptedPartners, requestPartners, dms, archivedPartnerIds) {
            (acceptedPartners + requestPartners.filter { dms.containsKey(it.id) })
                .distinctBy { it.id }
                .filter { !archivedPartnerIds.contains(it.id) }
        }
        DmFolderEditorSheet(
            editingFolder = editingFolder,
            availablePartners = assignablePartners,
            folderCount = customFolders.size,
            folderLimit = entitlements.limit(co.znxdnd.echotalk.premium.LimitKey.FOLDERS),
            onSaveCreate = { name, memberIds ->
                val res = dmFoldersStore.createFolder(
                    name = name,
                    initialMemberIds = memberIds,
                    maxAllowed = entitlements.limit(co.znxdnd.echotalk.premium.LimitKey.FOLDERS),
                    premiumTarget = entitlements.premiumTargetLimit(co.znxdnd.echotalk.premium.LimitKey.FOLDERS)
                )
                if (res is co.znxdnd.echotalk.data.folders.FolderMutationResult.Success) {
                    res.affectedId?.let { newId ->
                        selectedFolderTab = DmFoldersLogic.tabIdFor(newId)
                    }
                    confirmationController.show("Folder \"$name\" created.")
                }
                res
            },
            onSaveRenameAndMembers = { folderId, name, memberIds ->
                val res = dmFoldersStore.renameFolder(folderId, name)
                if (res is co.znxdnd.echotalk.data.folders.FolderMutationResult.Success) {
                    val existing = customFolders.firstOrNull { it.id == folderId }?.memberPartnerIds ?: emptySet()
                    (existing - memberIds).forEach { removed -> dmFoldersStore.togglePartnerInFolder(folderId, removed) }
                    (memberIds - existing).forEach { added -> dmFoldersStore.togglePartnerInFolder(folderId, added) }
                    confirmationController.show("Folder updated.")
                }
                res
            },
            onDeleteFolder = { folderId ->
                if (selectedFolderTab == DmFoldersLogic.tabIdFor(folderId)) {
                    selectedFolderTab = "all"
                }
                dmFoldersStore.deleteFolder(folderId)
                confirmationController.show("Folder deleted.")
            },
            onLimitReached = { cur, max -> limitDialogBounds = cur to max },
            onDismiss = {
                showFolderEditor = false
                editingFolder = null
            }
        )
    }

    partnerForFolders?.let { targetPartner ->
        AssignChatToFoldersDialog(
            partner = targetPartner,
            folders = customFolders,
            onSave = { targetIds ->
                dmFoldersStore.setFoldersForPartner(targetPartner.id, targetIds)
                confirmationController.show("Folders updated for ${targetPartner.name}.")
            },
            onCreateNewFolder = {
                val limit = entitlements.limit(co.znxdnd.echotalk.premium.LimitKey.FOLDERS)
                if (customFolders.size >= limit) {
                    limitDialogBounds = limit to entitlements.premiumTargetLimit(co.znxdnd.echotalk.premium.LimitKey.FOLDERS)
                } else {
                    editingFolder = null
                    showFolderEditor = true
                }
            },
            onDismiss = { partnerForFolders = null }
        )
    }

    limitDialogBounds?.let { (currentLimit, premiumLimit) ->
        LimitReachedDialog(
            currentLimit = currentLimit,
            premiumLimit = premiumLimit,
            onSeePremium = {
                limitDialogBounds = null
                if (onOpenPremium != null) {
                    onOpenPremium()
                } else {
                    confirmationController.show("Open Settings → Premium to raise limits to $premiumLimit.")
                }
            },
            onDismiss = { limitDialogBounds = null }
        )
    }
}

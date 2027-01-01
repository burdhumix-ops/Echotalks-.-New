package co.znxdnd.echotalk.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.znxdnd.echotalk.ai.GeminiChatService
import co.znxdnd.echotalk.audio.VoiceNoteRecorder
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.companion.ruby.RubyChatScreen
import co.znxdnd.echotalk.companion.ruby.RubyPrefsStore
import co.znxdnd.echotalk.companion.ruby.RubyVisitSafeAreaWidget
import co.znxdnd.echotalk.data.chat.ChatAppearanceConfig
import co.znxdnd.echotalk.data.chat.ChatAppearanceStore
import co.znxdnd.echotalk.data.drafts.DraftsRepository
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.folders.DmFolder
import co.znxdnd.echotalk.data.folders.DmFoldersLogic
import co.znxdnd.echotalk.data.folders.DmFoldersStore
import co.znxdnd.echotalk.data.folders.FolderMutationResult
import co.znxdnd.echotalk.data.local.settingsDataStore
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
import co.znxdnd.echotalk.premium.DataStorePremiumCache
import co.znxdnd.echotalk.premium.LimitKey
import co.znxdnd.echotalk.premium.LimitReachedDialog
import co.znxdnd.echotalk.premium.PremiumRepository
import co.znxdnd.echotalk.premium.limit
import co.znxdnd.echotalk.premium.premiumTargetLimit
import co.znxdnd.echotalk.translation.ChatTranslationPreferences
import co.znxdnd.echotalk.translation.OfflineTranslationManager
import co.znxdnd.echotalk.translation.SharedLiveTranslationCache
import co.znxdnd.echotalk.translation.TranslationRoute
import co.znxdnd.echotalk.translation.chooseRoute
import co.znxdnd.echotalk.translation.consumeAiTranslation
import co.znxdnd.echotalk.translation.liveTranslationPreview
import co.znxdnd.echotalk.translation.translationKey
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.media.GalleryTab
import co.znxdnd.echotalk.ui.components.rememberEchoConfirmationController
import co.znxdnd.echotalk.ui.layout.rememberAdaptiveLayoutState
import co.znxdnd.echotalk.ui.screens.dms.AssignChatToFoldersDialog
import co.znxdnd.echotalk.ui.screens.dms.DmConversationPane
import co.znxdnd.echotalk.ui.screens.dms.DmFolderEditorSheet
import co.znxdnd.echotalk.ui.screens.dms.DmInboxModalsHost
import co.znxdnd.echotalk.ui.screens.dms.DmInboxPane
import co.znxdnd.echotalk.ui.screens.dms.DmPreviewPrivacyShield
import co.znxdnd.echotalk.ui.screens.letters.LettersInboxScreen
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import co.znxdnd.echotalk.utils.ConversationSearchEngine
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

private val DM_SAFETY_NOTE_DISMISSED_KEYS = stringSetPreferencesKey("dm_safety_note_dismissed_ids")

enum class BubbleAccent(val id: String, val title: String, val color: Color) {
    DEFAULT("default", "Classic Theme", Color(0xFF6366F1)),
    SUNSET_PINK("sunset", "Sunset Pink", Color(0xFFF43F5E)),
    ELECTRIC_CYAN("cyan", "Electric Cyan", Color(0xFF06B6D4)),
    EMERALD_GLOW("emerald", "Emerald Glow", Color(0xFF10B981)),
    MIDNIGHT_PURPLE("purple", "Midnight Purple", Color(0xFF8B5CF6))
}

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
    @Suppress("DEPRECATION")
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
    val ownerPreviewSession by repository.ownerPreviewSession.collectAsState()

    val personalizationManager = remember(context) { PersonalizationManager.getInstance(context) }
    val personalizationConfig by personalizationManager.config.collectAsState()
    val precacheCoordinator = remember(context) { MediaPrecacheCoordinator.getInstance(context) }
    LaunchedEffect(Unit) { precacheCoordinator.pruneDrafts() }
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
        mutableStateOf(if (personalizationConfig.personalizationEnabled) personalizationConfig.lastDmFolderTab else "all")
    }
    var searchQuery by remember {
        mutableStateOf(if (personalizationConfig.personalizationEnabled) personalizationConfig.lastDmSearchQuery else "")
    }
    var showBackgroundDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val confirmationController = rememberEchoConfirmationController(snackbarHostState)

    var messageText by remember(activePartnerId) {
        mutableStateOf(activePartnerId?.let { personalizationManager.getDmDraft(it) } ?: "")
    }
    var isSendViewOnce by remember { mutableStateOf(false) }
    var replyingToMessage by remember(activePartnerId) { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember(activePartnerId) { mutableStateOf<ChatMessage?>(null) }
    var showDoodleDialog by remember { mutableStateOf(false) }
    var showPhotoEditorDialog by remember { mutableStateOf(false) }
    var editorInitialUri by remember { mutableStateOf<Uri?>(null) }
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
    LaunchedEffect(activePartnerId) { dmMediaCoordinator.clearAll() }

    val callController = remember { CallController.getInstance() }
    var isPageTranslationOn by remember(currentUser.id, activePartnerId) {
        mutableStateOf(ChatTranslationPreferences.isEnabled(context, currentUser.id, activePartnerId.orEmpty()))
    }
    val translatedCache = remember(activePartnerId) { mutableStateMapOf<String, String>() }
    val premiumRepo = remember(context) { PremiumRepository.getOrInit(DataStorePremiumCache.getInstance(context)) }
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
        val targetLang = Locale.getDefault().language.ifBlank { "en" }
        liveTranslationPreview(composerTextFlow, livePreviewOnFlow) { text ->
            val cacheKey = translationKey(targetLang, text)
            val cached = SharedLiveTranslationCache.instance.get(cacheKey)
            val route = chooseRoute(cached = cached != null, sourceLanguageDownloaded = false, online = true)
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
                    res.getOrNull()?.translatedText?.also { SharedLiveTranslationCache.instance.put(cacheKey, it) }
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
    DisposableEffect(Unit) { onDispose { voiceRecorder.cancelRecording() } }

    val activePartner = users.find { it.id == activePartnerId }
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
            val last = dms[partner.id].orEmpty().lastOrNull()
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
            val memberIds = customFolders.firstOrNull { it.id == customFolderId }?.memberPartnerIds ?: emptySet()
            (acceptedPartners + requestPartners.filter { dms.containsKey(it.id) })
                .filter { !archivedPartnerIds.contains(it.id) && memberIds.contains(it.id) }
        } else {
            when (selectedFolderTab) {
                "personal" -> acceptedPartners.filter { !archivedPartnerIds.contains(it.id) }
                "unread" -> unreadPartners.filter { !archivedPartnerIds.contains(it.id) }
                "requests" -> requestPartners.filter { !archivedPartnerIds.contains(it.id) }
                "archive" -> archivedPartners
                else -> (acceptedPartners + requestPartners.filter { dms.containsKey(it.id) })
                    .filter { !archivedPartnerIds.contains(it.id) }
            }
        }
    }
    val sortedPartners = remember(displayedPartners, pinnedPartnerIds, dms, personalizationConfig) {
        SmartPersonalizationEngine.rankConversations(displayedPartners, pinnedPartnerIds, dms, personalizationConfig)
    }
    val filteredPartners = remember(sortedPartners, dms, searchQuery) {
        if (searchQuery.isBlank()) sortedPartners else ConversationSearchEngine.searchDmPartners(sortedPartners, dms, searchQuery)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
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
        val partnerIdSnapshot = activePartnerId
        if (partnerIdSnapshot != null && personalizationManager.getDmDraft(partnerIdSnapshot).isNotBlank()) {
            confirmationController.show("Draft restored.")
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
        onDispose { repository.saveScrollPosition("tab:dms", dmListState.firstVisibleItemIndex, dmListState.firstVisibleItemScrollOffset) }
    }
    LaunchedEffect(dmListState.firstVisibleItemIndex, dmListState.firstVisibleItemScrollOffset) {
        repository.saveScrollPosition("tab:dms", dmListState.firstVisibleItemIndex, dmListState.firstVisibleItemScrollOffset)
    }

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

    val renderActiveConversation: @Composable (User, Modifier) -> Unit = { partnerRef, paneModifier ->
        DmConversationPane(
            paneModifier = paneModifier,
            context = context,
            view = view,
            clipboardManager = clipboardManager,
            activePartnerRef = partnerRef,
            currentUser = currentUser,
            users = users,
            dms = dms,
            typingParticipants = typingParticipants,
            inFlightFriendRequestIds = inFlightFriendRequestIds,
            declinedRequestPartnerIds = declinedRequestPartnerIds,
            friendRequesterIds = friendRequesterIds,
            blockedUsers = settings.blockedUsers,
            chatBackground = chatBackground,
            chatAppearance = chatAppearance,
            activeBubbleColor = activeBubbleColor,
            ownerPreviewSession = ownerPreviewSession,
            adaptiveLayout = adaptiveLayout,
            repository = repository,
            personalizationManager = personalizationManager,
            precacheCoordinator = precacheCoordinator,
            presenceRepo = presenceRepo,
            draftsRepo = draftsRepo,
            scheduledMessageStore = scheduledMessageStore,
            part4Store = part4Store,
            part4Toggles = part4Toggles,
            moodTags = moodTags,
            callController = callController,
            aiService = aiService,
            offlineTranslator = offlineTranslator,
            entitlements = entitlements,
            snackbarHostState = snackbarHostState,
            confirmationController = confirmationController,
            showFirestoreChatScreen = showFirestoreChatScreen,
            onDismissFirestoreChatScreen = { showFirestoreChatScreen = false },
            safetyNotePrefsLoaded = safetyNotePrefsLoaded,
            dismissedSafetyNoteKeys = dismissedSafetyNoteKeys,
            dmSafetyNotePrefKey = DM_SAFETY_NOTE_DISMISSED_KEYS,
            onDismissSafetyNote = { dismissedSafetyNoteKeys = dismissedSafetyNoteKeys + it },
            messageText = messageText,
            onMessageTextChange = { messageText = it },
            isSendViewOnce = isSendViewOnce,
            onToggleViewOnce = { isSendViewOnce = !isSendViewOnce },
            onResetViewOnce = { isSendViewOnce = false },
            replyingToMessage = replyingToMessage,
            onReplyingToMessageChange = { replyingToMessage = it },
            editingMessage = editingMessage,
            onEditingMessageChange = { editingMessage = it },
            showDoodleDialog = showDoodleDialog,
            onShowDoodleDialogChange = { showDoodleDialog = it },
            showPhotoEditorDialog = showPhotoEditorDialog,
            editorInitialUri = editorInitialUri,
            onOpenPhotoEditorWithUri = { uri ->
                editorInitialUri = uri
                showPhotoEditorDialog = true
            },
            onClosePhotoEditor = {
                showPhotoEditorDialog = false
                editorInitialUri = null
            },
            activeViewOnceMessage = activeViewOnceMessage,
            onActiveViewOnceMessageChange = { activeViewOnceMessage = it },
            activeMediaLightboxMessage = activeMediaLightboxMessage,
            onActiveMediaLightboxMessageChange = { activeMediaLightboxMessage = it },
            showGamePicker = showGamePicker,
            onShowGamePickerChange = { showGamePicker = it },
            showStickerDrawer = showStickerDrawer,
            onShowStickerDrawerChange = { showStickerDrawer = it },
            showMusicPickerDialog = showMusicPickerDialog,
            onShowMusicPickerDialogChange = { showMusicPickerDialog = it },
            dmMediaConfig = dmMediaConfig,
            dmMediaCoordinator = dmMediaCoordinator,
            dmMediaState = dmMediaState,
            dmGalleryPicker = dmGalleryPicker,
            micPermissionLauncher = micPermissionLauncher,
            isPageTranslationOn = isPageTranslationOn,
            onPageTranslationChange = { isPageTranslationOn = it },
            translatedCache = translatedCache,
            showAiQuotaDialog = showAiQuotaDialog,
            onShowAiQuotaDialogChange = { showAiQuotaDialog = it },
            livePreviewText = livePreviewText,
            showAccentPicker = showAccentPicker,
            onShowAccentPickerChange = { showAccentPicker = it },
            onOpenBackgroundDialog = { showBackgroundDialog = true },
            selectedMessageForMenu = selectedMessageForMenu,
            onSelectedMessageForMenuChange = { selectedMessageForMenu = it },
            reportMessageTarget = reportMessageTarget,
            onReportMessageTargetChange = { reportMessageTarget = it },
            reportUserTarget = reportUserTarget,
            onReportUserTargetChange = { reportUserTarget = it },
            blockUserTarget = blockUserTarget,
            onBlockUserTargetChange = { blockUserTarget = it },
            messageToForward = messageToForward,
            onMessageToForwardChange = { messageToForward = it },
            moodTagTargetMsg = moodTagTargetMsg,
            onMoodTagTargetMsgChange = { moodTagTargetMsg = it },
            showRewindSheet = showRewindSheet,
            onShowRewindSheetChange = { showRewindSheet = it },
            onRequestDeletePartner = { partnerPendingDeletion = it },
            dissolvingMessageIds = dissolvingMessageIds,
            sendErrorMessage = sendErrorMessage,
            onSendErrorMessageChange = { sendErrorMessage = it },
            isRecording = isRecording,
            onRecordingChange = { isRecording = it },
            recordDuration = recordDuration,
            showMicRationale = showMicRationale,
            onShowMicRationaleChange = { showMicRationale = it },
            voiceRecorder = voiceRecorder,
            liveVoiceLevel = liveVoiceLevel,
            dmChatSearchActive = dmChatSearchActive,
            onDmChatSearchActiveChange = { dmChatSearchActive = it },
            dmChatSearchQuery = dmChatSearchQuery,
            onDmChatSearchQueryChange = { dmChatSearchQuery = it },
            pinnedMessageIdsMap = pinnedMessageIdsMap,
            bookmarkedMessageIdsMap = bookmarkedMessageIdsMap,
            highlightedMessageId = highlightedMessageId,
            onHighlightedMessageIdChange = { highlightedMessageId = it },
            showSharedMediaDialog = showSharedMediaDialog,
            onShowSharedMediaDialogChange = { showSharedMediaDialog = it },
            sharedMediaInitialTab = sharedMediaInitialTab,
            onSharedMediaInitialTabChange = { sharedMediaInitialTab = it },
            onLaunchGameChallenge = onLaunchGameChallenge,
            onViewProfile = onViewProfile,
            onOpenSafetyCenter = onOpenSafetyCenter,
            onOpenPremium = onOpenPremium,
            onReactionLimitReached = { cur, max -> limitDialogBounds = cur to max },
            onScheduledLimitReached = { cur, max -> limitDialogBounds = cur to max },
            onPinLimitReached = { cur, max -> limitDialogBounds = cur to max }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (adaptiveLayout.isTwoPaneSplit) {
            Row(modifier = Modifier.fillMaxSize()) {
                renderInboxPane(Modifier.weight(0.38f).fillMaxHeight())
                VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
                Box(modifier = Modifier.weight(0.62f).fillMaxHeight()) {
                    if (activePartner != null) {
                        renderActiveConversation(activePartner, Modifier.fillMaxSize())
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
        } else if (activePartner != null) {
            renderActiveConversation(activePartner, Modifier.fillMaxSize())
        } else {
            renderInboxPane(Modifier.fillMaxSize())
        }

        if (showLettersInbox) {
            BackHandler { showLettersInbox = false }
            LettersInboxScreen(
                currentUserId = currentUser.id,
                friends = acceptedPartners,
                onBack = { showLettersInbox = false },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!showLettersInbox && !showRubyChat) {
            val rubyState = remember(showRubyChat) { RubyPrefsStore.load(context) }
            RubyVisitSafeAreaWidget(
                rubyVisitsEnabled = rubyState.settings.rubyVisitsChats,
                aidenOverlayVisible = aidenOverlayVisible,
                onOpenRubyChat = { showRubyChat = true },
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }

        if (showRubyChat) {
            RubyChatScreen(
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
            folderLimit = entitlements.limit(LimitKey.FOLDERS),
            onSaveCreate = { name, memberIds ->
                val res = dmFoldersStore.createFolder(
                    name = name,
                    initialMemberIds = memberIds,
                    maxAllowed = entitlements.limit(LimitKey.FOLDERS),
                    premiumTarget = entitlements.premiumTargetLimit(LimitKey.FOLDERS)
                )
                if (res is FolderMutationResult.Success) {
                    res.affectedId?.let { newId -> selectedFolderTab = DmFoldersLogic.tabIdFor(newId) }
                    confirmationController.show("Folder \"$name\" created.")
                }
                res
            },
            onSaveRenameAndMembers = { folderId, name, memberIds ->
                val res = dmFoldersStore.renameFolder(folderId, name)
                if (res is FolderMutationResult.Success) {
                    val existing = customFolders.firstOrNull { it.id == folderId }?.memberPartnerIds ?: emptySet()
                    (existing - memberIds).forEach { dmFoldersStore.togglePartnerInFolder(folderId, it) }
                    (memberIds - existing).forEach { dmFoldersStore.togglePartnerInFolder(folderId, it) }
                    confirmationController.show("Folder updated.")
                }
                res
            },
            onDeleteFolder = { folderId ->
                if (selectedFolderTab == DmFoldersLogic.tabIdFor(folderId)) selectedFolderTab = "all"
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
                val limit = entitlements.limit(LimitKey.FOLDERS)
                if (customFolders.size >= limit) {
                    limitDialogBounds = limit to entitlements.premiumTargetLimit(LimitKey.FOLDERS)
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
                if (onOpenPremium != null) onOpenPremium()
                else confirmationController.show("Open Settings → Premium to raise limits to $premiumLimit.")
            },
            onDismiss = { limitDialogBounds = null }
        )
    }
}

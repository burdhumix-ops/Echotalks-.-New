package co.znxdnd.echotalk.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.ui.screens.dms.ChatBackgroundDialog
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import co.znxdnd.echotalk.utils.PoliteSoundSynthesizer
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.audio.VoiceNoteRecorder
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import android.view.HapticFeedbackConstants
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.ai.GeminiChatService
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.companion.interaction.AnchorRole
import co.znxdnd.echotalk.companion.interaction.InteractionAnchor
import co.znxdnd.echotalk.companion.interaction.InteractiveResponseType
import co.znxdnd.echotalk.companion.interaction.registerInteractiveElement
import co.znxdnd.echotalk.companion.physics.SurfaceMaterial
import co.znxdnd.echotalk.companion.physics.SurfaceShape
import co.znxdnd.echotalk.companion.physics.registerPhysicsSurface
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.GameChallengeData
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.personalization.SmartPersonalizationEngine
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import co.znxdnd.echotalk.data.local.settingsDataStore
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.model.UserStoryGroup
import co.znxdnd.echotalk.data.repository.ChatBackgroundPreset
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.StoriesRepository
import co.znxdnd.echotalk.data.stickers.TelegramGifItem
import co.znxdnd.echotalk.data.stickers.TelegramStickerItem
import co.znxdnd.echotalk.data.stickers.TelegramStickerManager
import androidx.activity.result.PickVisualMediaRequest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.znxdnd.echotalk.data.chat.ChatAppearanceConfig
import co.znxdnd.echotalk.data.chat.ChatAppearanceStore
import co.znxdnd.echotalk.data.drafts.DraftContent
import co.znxdnd.echotalk.data.drafts.DraftRules
import co.znxdnd.echotalk.data.drafts.DraftsRepository
import co.znxdnd.echotalk.data.media.MediaBatchSender
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaStagingPresentation
import co.znxdnd.echotalk.data.media.rememberMediaImportCoordinator
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.data.quickreplies.QuickRepliesStore
import co.znxdnd.echotalk.data.scheduling.ScheduledMessageStore
import co.znxdnd.echotalk.ui.components.*
import co.znxdnd.echotalk.ui.components.media.InlineMediaStagingStrip
import co.znxdnd.echotalk.ui.components.media.MediaStagingOverlayHost
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.components.presence.PresenceChip
import co.znxdnd.echotalk.ui.layout.rememberAdaptiveLayoutState
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes
import co.znxdnd.echotalk.utils.ConversationSearchEngine
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.MessageTimelineUtils
import co.znxdnd.echotalk.utils.SmartReplyRanker
import androidx.compose.ui.text.style.TextOverflow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DM_SAFETY_NOTE_DISMISSED_KEYS = stringSetPreferencesKey("dm_safety_note_dismissed_ids")

enum class BubbleAccent(val id: String, val title: String, val color: Color) {
    DEFAULT("default", "Classic Theme", Color(0xFF6366F1)),
    SUNSET_PINK("sunset", "Sunset Pink", Color(0xFFF43F5E)),
    ELECTRIC_CYAN("cyan", "Electric Cyan", Color(0xFF06B6D4)),
    EMERALD_GLOW("emerald", "Emerald Glow", Color(0xFF10B981)),
    MIDNIGHT_PURPLE("purple", "Midnight Purple", Color(0xFF8B5CF6))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DMsScreen(
    repository: EchoTalkRepository,
    onLaunchGameChallenge: (String, String) -> Unit,
    onViewProfile: (User) -> Unit,
    aiService: GeminiChatService? = null,
    onOpenSafetyCenter: (() -> Unit)? = null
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
    val chatAppearanceStore = remember(context) { ChatAppearanceStore.getInstance(context) }
    val chatAppearance by chatAppearanceStore.configFlow.collectAsStateWithLifecycle(initialValue = ChatAppearanceConfig())
    val quickRepliesStore = remember(context) { QuickRepliesStore.getInstance(context) }
    val quickReplies by quickRepliesStore.repliesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val scheduledMessageStore = remember(context) { ScheduledMessageStore.getInstance(context) }
    val presenceRepo = remember { PresenceRepository.getInstance() }
    val draftsRepo = remember { DraftsRepository.getInstance() }

    // Telegram folder tabs state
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

    // Active conversation states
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

    // Per-chat auto-translate memory (offline-first engine with optional online fallback)
    var isPageTranslationOn by remember(currentUser.id, activePartnerId) {
        mutableStateOf(
            co.znxdnd.echotalk.translation.ChatTranslationPreferences
                .isEnabled(context, currentUser.id, activePartnerId.orEmpty())
        )
    }
    val translatedCache = remember(activePartnerId) { mutableStateMapOf<String, String>() }

    // Standalone Cloud Firestore Chat View toggle
    var showFirestoreChatScreen by remember { mutableStateOf(false) }
    var showLettersInbox by rememberSaveable { mutableStateOf(false) }

    // Custom Chat Bubble Accent synced with PersonalizationManager (defaults to active theme primary)
    val activeBubbleColor = if (personalizationConfig.hasCustomDmBubbleColor) {
        personalizationConfig.personalDmBubbleColor
    } else {
        MaterialTheme.colorScheme.primary
    }
    var showAccentPicker by remember { mutableStateOf(false) }

    // Message selection context menu & dissolve animation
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

    // Voice recording & in-chat search
    var isRecording by remember { mutableStateOf(false) }
    var recordDuration by remember { mutableIntStateOf(0) }
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val liveVoiceLevel by voiceRecorder.liveLevel.collectAsState()
    var dmChatSearchActive by remember(activePartnerId) { mutableStateOf(false) }
    var dmChatSearchQuery by remember(activePartnerId) { mutableStateOf("") }
    val pinnedMessageIdsMap by repository.pinnedMessageIds.collectAsStateWithLifecycle()
    val bookmarkedMessageIdsMap by repository.bookmarkedMessageIds.collectAsStateWithLifecycle()
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var showSharedMediaDialog by remember { mutableStateOf(false) }
    var sharedMediaInitialTab by remember { mutableStateOf(co.znxdnd.echotalk.ui.components.media.GalleryTab.MEDIA) }

    // Stories state (Drive + Supabase stories/story_views)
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
        onDispose {
            voiceRecorder.cancelRecording()
        }
    }

    val activePartner = users.find { it.id == activePartnerId }
    val isPartnerTyping = activePartnerId?.let { typingParticipants[it] == true } ?: false
    val currentThread = activePartnerId?.let { dms[it] } ?: emptyList()

    val acceptedPartners = users.filter { it.id != currentUser.id && it.isFriend }
    val requestPartners = users.filter { it.id != currentUser.id && !it.isFriend }
    val partitionedRequests = remember(
        users,
        currentUser.id,
        currentUser.name,
        friendRequesterIds,
        declinedRequestPartnerIds,
        canceledRequestPartnerIds,
        friendRequestTimestamps,
        requestHistorySnapshots,
        dms
    ) {
        co.znxdnd.echotalk.data.model.FriendRequestsPartitioner.partition(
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

    // Telegram Folder Tab Filtering: active tabs exclude archived conversations
    val displayedPartners = remember(
        selectedFolderTab,
        acceptedPartners,
        unreadPartners,
        requestPartners,
        archivedPartners,
        archivedPartnerIds,
        dms
    ) {
        when (selectedFolderTab) {
            "personal" -> acceptedPartners.filter { !archivedPartnerIds.contains(it.id) }
            "unread" -> unreadPartners.filter { !archivedPartnerIds.contains(it.id) }
            "requests" -> requestPartners.filter { !archivedPartnerIds.contains(it.id) }
            "archive" -> archivedPartners
            else -> {
                // "all" - friends plus active requests with conversation threads, excluding archived
                val withThreads = requestPartners.filter { dms.containsKey(it.id) }
                (acceptedPartners + withThreads).filter { !archivedPartnerIds.contains(it.id) }
            }
        }
    }

    // Pinned conversations float to the top, with lightweight recent-conversation personalization
    val sortedPartners = remember(displayedPartners, pinnedPartnerIds, dms, personalizationConfig) {
        SmartPersonalizationEngine.rankConversations(
            partners = displayedPartners,
            pinnedIds = pinnedPartnerIds,
            dms = dms,
            config = personalizationConfig
        )
    }

    val filteredPartners = remember(sortedPartners, dms, searchQuery) {
        if (searchQuery.isBlank()) {
            sortedPartners
        } else {
            ConversationSearchEngine.searchDmPartners(sortedPartners, dms, searchQuery)
        }
    }

    val coroutineScope = rememberCoroutineScope()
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

    // Persist DM search state & settled searches locally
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
        val isAuroraShield = ThemeManager.colors.isAuroraPulse
        Box(
            modifier = Modifier
                .fillMaxSize()
                .echoScreenBackground()
                .padding(24.dp)
                .testTag("preview_dm_privacy_shield"),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = echoAdaptiveSurfaceColor(
                        tint = AuroraGlassTint.DIALOG,
                        fallback = MaterialTheme.colorScheme.surfaceVariant
                    )
                ),
                border = if (isAuroraShield) {
                    auroraGlassBorder(1f, AuroraGlassTint.DIALOG)
                } else {
                    null
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Shielded",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Text(
                        text = "Private Messages Protected",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Direct messages and sensitive personal information are protected while previewing ${currentUser.name}'s account (${currentUser.handle}). Private chats remain strictly inaccessible in read-only preview mode.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        ),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = { repository.exitOwnerPreview() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dm_shield_exit_preview_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Exit Preview",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Exit Preview",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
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
            if (tabId == NavTab.DMS.id && activePartner == null) {
                dmListState.animateScrollToItem(0)
            } else if (tabId == NavTab.DMS.id && adaptiveLayout.isTwoPaneSplit) {
                dmListState.animateScrollToItem(0)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            repository.saveScrollPosition(
                "tab:dms",
                dmListState.firstVisibleItemIndex,
                dmListState.firstVisibleItemScrollOffset
            )
        }
    }

    LaunchedEffect(dmListState.firstVisibleItemIndex, dmListState.firstVisibleItemScrollOffset) {
        repository.saveScrollPosition(
            "tab:dms",
            dmListState.firstVisibleItemIndex,
            dmListState.firstVisibleItemScrollOffset
        )
    }

    // -------------------------------------------------------------
    // TELEGRAM 1-ON-1 PRIVATE CHAT (PM) PANE
    // -------------------------------------------------------------
    val renderConversationPane: @Composable (User, Modifier) -> Unit = { activePartner, paneModifier ->
        if (showFirestoreChatScreen) {
            Box(modifier = paneModifier) {
                ChatScreen(
                    repository = repository,
                    recipientId = activePartner.id,
                    recipientName = activePartner.name,
                    recipientAvatar = activePartner.avatarUrl,
                    onBack = { showFirestoreChatScreen = false },
                    onViewProfile = { onViewProfile(activePartner) }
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

        val partnerThread = dms[activePartner.id] ?: emptyList()
        LaunchedEffect(activePartner.id, isPageTranslationOn, partnerThread.size) {
            if (isPageTranslationOn) {
                val translator = co.znxdnd.echotalk.translation.OfflineTranslationManager.getInstance(context)
                partnerThread.forEach { m ->
                    if (!translatedCache.containsKey(m.id) &&
                        m.sender != currentUser.name &&
                        m.text.isNotBlank() &&
                        !m.isMusic &&
                        !m.isAudio &&
                        !m.isSticker &&
                        !m.isChallenge
                    ) {
                        val res = translator.translate(
                            text = m.text,
                            onlineFallback = { srcText, tgt ->
                                aiService?.generateQuickReply("Translate to $tgt keeping natural chat tone. Return only the translation: $srcText")
                            }
                        )
                        res.onSuccess { translatedCache[m.id] = it.translatedText }
                    }
                }
            }
        }
        val dmHasMoreMap by repository.dmHasMore.collectAsState()
        val hasMoreOlderDms = SupabaseConfig.isConfigured && (dmHasMoreMap[activePartner.id] == true)
        var isLoadingOlderDms by remember(activePartner.id) { mutableStateOf(false) }
        val consecutiveCount = partnerThread.takeLastWhile { it.sender != currentUser.name }.size
        val myConsecutiveCount = partnerThread.takeLastWhile { it.sender == currentUser.name }.size
        val isPending = !activePartner.isFriend
        val isInputBlocked = isPending && myConsecutiveCount >= 3

        val dmScrollKey = "dm:${activePartner.id}"
        val savedDmScroll = remember(dmScrollKey) { repository.getScrollPosition(dmScrollKey) }
        val startIdx = remember(dmScrollKey) {
            when {
                savedDmScroll.first > 0 -> savedDmScroll.first.coerceAtMost(partnerThread.size)
                partnerThread.isNotEmpty() -> partnerThread.size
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
        val newMessagesDividerIndex = remember(partnerThread, lastReadMessageId) {
            if (lastReadMessageId.isNullOrBlank()) -1
            else {
                val idx = partnerThread.indexOfFirst { it.id == lastReadMessageId }
                if (idx >= 0 && idx < partnerThread.lastIndex) idx + 1 else -1
            }
        }
        val currentPinnedIds = pinnedMessageIdsMap[activePartner.id] ?: emptySet()
        val currentBookmarkedIds = bookmarkedMessageIdsMap[activePartner.id] ?: emptySet()
        val displayedMessages = remember(partnerThread, dmChatSearchActive, dmChatSearchQuery) {
            if (dmChatSearchActive && dmChatSearchQuery.isNotBlank()) {
                partnerThread.filter {
                    it.text.contains(dmChatSearchQuery, ignoreCase = true) ||
                        it.sender.contains(dmChatSearchQuery, ignoreCase = true)
                }
            } else {
                partnerThread
            }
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
                    if (reduceMotionForJump) {
                        listState.scrollToItem(listItemIndex)
                    } else {
                        listState.animateScrollToItem(listItemIndex)
                    }
                    delay(2000)
                    if (highlightedMessageId == targetId) {
                        highlightedMessageId = null
                    }
                }
            }
        }
        val isNearBottom by remember(partnerThread.size, dmScrollKey) {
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
        var previousThreadSize by remember(dmScrollKey) { mutableIntStateOf(partnerThread.size) }

        DisposableEffect(dmScrollKey) {
            onDispose {
                repository.saveScrollPosition(
                    dmScrollKey,
                    listState.firstVisibleItemIndex,
                    listState.firstVisibleItemScrollOffset
                )
                partnerThread.lastOrNull()?.id?.let {
                    repository.markConversationRead(dmScrollKey, it)
                }
            }
        }

        LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
            repository.saveScrollPosition(
                dmScrollKey,
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset
            )
            if (isNearBottom) {
                unreadWhileScrolledUp = 0
            }
        }

        LaunchedEffect(partnerThread.size, activePartner.id) {
            if (partnerThread.isNotEmpty()) {
                val latest = partnerThread.last()
                val addedCount = (partnerThread.size - previousThreadSize).coerceAtLeast(0)
                previousThreadSize = partnerThread.size

                if (isNearBottom || latest.sender == currentUser.name) {
                    val targetIdx = (partnerThread.lastIndex + if (hasMoreOlderDms) 1 else 0).coerceAtLeast(0)
                    if (EchoAnimations.isMotionReduced()) {
                        listState.scrollToItem(targetIdx)
                    } else {
                        listState.animateScrollToItem(targetIdx)
                    }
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
                    repository.markDmConversationRead(activePartner.id, latest.id)
                }
                dmHistoryInitialized = true
            }
        }

        val isAuroraPulse = ThemeManager.colors.isAuroraPulse

        Column(
            modifier = paneModifier
                .echoScreenBackground()
        ) {
            var showHeaderOverflowMenu by remember(activePartnerId) { mutableStateOf(false) }

            // Slim Borderless Telegram PM Top App Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .registerPhysicsSurface(
                        surfaceId = "dm_active_header_surface",
                        material = SurfaceMaterial.WALKABLE_BAR,
                        shape = SurfaceShape.RECTANGLE
                    )
                    .registerInteractiveElement(
                        elementId = "dm_active_header_surface",
                        isInteractive = true,
                        isGrabbable = true,
                        isSittable = true,
                        anchors = listOf(
                            InteractionAnchor("dm_header_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                            InteractionAnchor("dm_header_hang", AnchorRole.HANG_EDGE, 0.2f, 1f),
                            InteractionAnchor("dm_header_peek", AnchorRole.PEEK_CORNER, 0.88f, 1f)
                        ),
                        responseType = InteractiveResponseType.PEEK_EDGE,
                        isSafeForAutonomousPlay = true
                    )
                    .background(
                        if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.CYAN)
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                    )
                    .then(if (!adaptiveLayout.isTwoPaneSplit) Modifier.statusBarsPadding() else Modifier)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (adaptiveLayout.isShortAndNarrow) 44.dp else 58.dp)
                        .padding(
                            horizontal = if (adaptiveLayout.isShortAndNarrow) 4.dp else 6.dp,
                            vertical = if (adaptiveLayout.isShortAndNarrow) 2.dp else 6.dp
                        ),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (adaptiveLayout.isShortAndNarrow) 4.dp else 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = { repository.setActivePartner(null) },
                            modifier = Modifier.size(if (adaptiveLayout.isShortAndNarrow) 34.dp else 42.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Telegram Partner Avatar
                        Box(
                            modifier = Modifier
                                .size(if (adaptiveLayout.isShortAndNarrow) 32.dp else 40.dp)
                                .clip(CircleShape)
                                .clickable { onViewProfile(activePartner) }
                        ) {
                            if (activePartner.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = rememberBoundedImageRequest(
                                        data = activePartner.avatarUrl,
                                        width = if (adaptiveLayout.isShortAndNarrow) 32.dp else 40.dp
                                    ),
                                    contentDescription = activePartner.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = activePartner.name.take(1),
                                        fontSize = if (adaptiveLayout.isShortAndNarrow) 14.sp else 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            val headerDotColor by animateColorAsState(
                                targetValue = if (activePartner.online) Color(0xFF10B981) else MaterialTheme.colorScheme.outline,
                                animationSpec = tween(220),
                                label = "HeaderAvatarPresenceColor"
                            )
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(headerDotColor)
                                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                    .align(Alignment.BottomEnd)
                                    .semantics {
                                        contentDescription = if (activePartner.online) "Online" else "Offline"
                                    }
                                    .testTag("chat_header_presence_dot_${activePartner.id}")
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onViewProfile(activePartner) }
                                .padding(start = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = activePartner.name,
                                    fontSize = if (adaptiveLayout.isShortAndNarrow) 13.5.sp else 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (activePartner.isVerified) {
                                    BlueTickBadge(size = 14.dp)
                                }
                                val headerFlag = visibleCountryFlag(activePartner)
                                if (headerFlag.isNotBlank()) {
                                    Text(
                                        text = headerFlag,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            TelegramChatHeaderSubtitle(
                                isTyping = isPartnerTyping,
                                isOnline = activePartner.online,
                                partnerName = activePartner.name,
                                lastSeenAtMillis = activePartner.lastSeenAtMillis,
                                modifier = Modifier.testTag("chat_header_status_${activePartner.id}")
                            )
                            var partnerPresence by remember(activePartner.id) { mutableStateOf<PresenceState?>(null) }
                            LaunchedEffect(activePartner.id) {
                                partnerPresence = presenceRepo.presenceFor(activePartner.id).getOrNull()
                            }
                            PresenceChip(
                                state = partnerPresence,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }

                    // Compact fixed-width action controls: Audio Call, Video Call, Overflow Menu
                    val isPartnerBlocked = settings.blockedUsers.contains(activePartner.id)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        // Audio Call
                        IconButton(
                            onClick = {
                                if (!isPartnerBlocked) {
                                    callController.startOutgoingCall(activePartner, CallType.AUDIO)
                                }
                            },
                            enabled = !isPartnerBlocked,
                            modifier = Modifier
                                .size(if (adaptiveLayout.isShortAndNarrow) 34.dp else 42.dp)
                                .graphicsLayer { alpha = if (!isPartnerBlocked) 1.0f else 0.4f }
                                .testTag("dm_audio_call_button")
                        ) {
                            Icon(
                                Icons.Default.Phone,
                                contentDescription = "Audio Call",
                                tint = if (!isPartnerBlocked) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(if (adaptiveLayout.isShortAndNarrow) 17.dp else 20.dp)
                            )
                        }

                        // Video Call
                        IconButton(
                            onClick = {
                                if (!isPartnerBlocked) {
                                    callController.startOutgoingCall(activePartner, CallType.VIDEO)
                                }
                            },
                            enabled = !isPartnerBlocked,
                            modifier = Modifier
                                .size(if (adaptiveLayout.isShortAndNarrow) 34.dp else 42.dp)
                                .graphicsLayer { alpha = if (!isPartnerBlocked) 1.0f else 0.4f }
                                .testTag("dm_video_call_button")
                        ) {
                            Icon(
                                Icons.Default.Videocam,
                                contentDescription = "Video Call",
                                tint = if (!isPartnerBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(if (adaptiveLayout.isShortAndNarrow) 17.dp else 20.dp)
                            )
                        }

                        // Overflow Menu
                        Box {
                            IconButton(
                                onClick = { showHeaderOverflowMenu = true },
                                modifier = Modifier
                                    .size(if (adaptiveLayout.isShortAndNarrow) 34.dp else 42.dp)
                                    .testTag("dm_header_overflow_button")
                            ) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "More chat options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(if (adaptiveLayout.isShortAndNarrow) 17.dp else 20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showHeaderOverflowMenu,
                                onDismissRequest = { showHeaderOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (dmChatSearchActive) "Close search" else "Search in chat",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = null,
                                            tint = if (dmChatSearchActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailingIcon = if (dmChatSearchActive) {
                                        {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Active",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        dmChatSearchActive = !dmChatSearchActive
                                        if (!dmChatSearchActive) dmChatSearchQuery = ""
                                        showHeaderOverflowMenu = false
                                    },
                                    modifier = Modifier.testTag("dm_chat_search_toggle")
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Shared Media & Files",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.PhotoLibrary,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        sharedMediaInitialTab = co.znxdnd.echotalk.ui.components.media.GalleryTab.MEDIA
                                        showSharedMediaDialog = true
                                        showHeaderOverflowMenu = false
                                    },
                                    modifier = Modifier.testTag("dm_header_shared_media")
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Pinned & Saved",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.PushPin,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        sharedMediaInitialTab = co.znxdnd.echotalk.ui.components.media.GalleryTab.SAVED
                                        showSharedMediaDialog = true
                                        showHeaderOverflowMenu = false
                                    },
                                    modifier = Modifier.testTag("dm_header_pinned_messages")
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Translate",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Translate,
                                            contentDescription = null,
                                            tint = if (isPageTranslationOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailingIcon = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = if (isPageTranslationOn) "On" else "Off",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isPageTranslationOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (isPageTranslationOn) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = "Translation enabled",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        val nextEnabled = !isPageTranslationOn
                                        isPageTranslationOn = nextEnabled
                                        co.znxdnd.echotalk.translation.ChatTranslationPreferences
                                            .setEnabled(context, currentUser.id, activePartner.id, nextEnabled)
                                        if (!nextEnabled) {
                                            translatedCache.clear()
                                        }
                                        showHeaderOverflowMenu = false
                                    }
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Wallpaper",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Wallpaper,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showHeaderOverflowMenu = false
                                        showBackgroundDialog = true
                                    }
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Accent color",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Palette,
                                            contentDescription = null,
                                            tint = activeBubbleColor
                                        )
                                    },
                                    trailingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(activeBubbleColor)
                                        )
                                    },
                                    onClick = {
                                        showHeaderOverflowMenu = false
                                        showAccentPicker = true
                                    }
                                )

                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Report",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Flag,
                                            contentDescription = "Report user",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showHeaderOverflowMenu = false
                                        reportUserTarget = activePartner
                                    },
                                    modifier = Modifier.testTag("dm_header_report_item")
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isPartnerBlocked) "Unblock" else "Block",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Block,
                                            contentDescription = if (isPartnerBlocked) "Unblock user" else "Block user",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showHeaderOverflowMenu = false
                                        blockUserTarget = activePartner
                                    },
                                    modifier = Modifier.testTag("dm_header_block_item")
                                )

                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Delete chat",
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete Chat",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showHeaderOverflowMenu = false
                                        partnerPendingDeletion = activePartner
                                    },
                                    modifier = Modifier.testTag("delete_pm_header_btn")
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f), thickness = 0.5.dp)

                AnimatedVisibility(visible = dmChatSearchActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        OutlinedTextField(
                            value = dmChatSearchQuery,
                            onValueChange = { dmChatSearchQuery = it },
                            placeholder = { Text("Search messages in chat...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dm_chat_search_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            )
                        )
                        val matchCount = if (dmChatSearchQuery.isBlank()) {
                            partnerThread.size
                        } else {
                            partnerThread.count {
                                it.text.contains(dmChatSearchQuery, ignoreCase = true) ||
                                    it.sender.contains(dmChatSearchQuery, ignoreCase = true)
                            }
                        }
                        if (dmChatSearchQuery.isNotBlank()) {
                            Text(
                                text = "$matchCount",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                if (dmChatSearchQuery.isNotEmpty()) dmChatSearchQuery = ""
                                else dmChatSearchActive = false
                            }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Search", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                val pinnedMessages = remember(partnerThread, currentPinnedIds) {
                    partnerThread.filter { currentPinnedIds.contains(it.id) }
                }
                if (pinnedMessages.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clickable {
                                val targetPin = pinnedMessages.lastOrNull()
                                if (targetPin != null) {
                                    jumpToMessage(targetPin.id)
                                }
                            }
                            .testTag("dm_pinned_message_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.PushPin,
                                contentDescription = "Pinned message",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            val latestPin = pinnedMessages.last()
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pinned message (${pinnedMessages.size})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${latestPin.sender}: ${latestPin.text.ifBlank { if (latestPin.isAudio) "[Voice Note]" else "[Media]" }}",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = {
                                    repository.togglePinMessage(activePartner.id, latestPin.id)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Unpin message", modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            // Slim Request Strip (3-message limit, cancel outgoing, declined indicator, 48dp touch targets)
            val isDeclinedPartner = activePartner.friendStatus == "declined" ||
                declinedRequestPartnerIds.contains(activePartner.id)
            val requestRequester = friendRequesterIds[activePartner.id]
            val isOutgoingRequestByMe = isPending && (
                requestRequester == currentUser.id ||
                    (requestRequester == null && myConsecutiveCount > 0 && consecutiveCount == 0)
                )
            val isPartnerRequestInFlight = inFlightFriendRequestIds.contains(activePartner.id)
            if (isPending) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.VIOLET) else Color(0xE61E293B))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isDeclinedPartner -> "Request declined"
                            myConsecutiveCount >= 3 -> "Request ($myConsecutiveCount/3) • Wait for ${activePartner.name}"
                            else -> "Request ($myConsecutiveCount/3) • Accept to unlock chat"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDeclinedPartner) {
                            MaterialTheme.colorScheme.error
                        } else if (isAuroraPulse) Color(0xFF92400E) else Color(0xFFFBBF24),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                            .then(
                                if (isDeclinedPartner) Modifier.testTag("dm_request_declined_banner") else Modifier
                            )
                    )

                    var isRespondingToRequest by remember(activePartner.id) { mutableStateOf(false) }
                    var pendingStripConfirmAction by remember(activePartner.id) { mutableStateOf<String?>(null) }
                    val requestBusy = isRespondingToRequest || isPartnerRequestInFlight
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isOutgoingRequestByMe && !isDeclinedPartner) {
                            OutlinedButton(
                                onClick = { if (!requestBusy) pendingStripConfirmAction = "cancel" },
                                enabled = !requestBusy,
                                shape = RoundedCornerShape(10.dp),
                                border = null,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dm_cancel_friend_request_button")
                            ) {
                                Text("Cancel request", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else if (!isDeclinedPartner) {
                            Button(
                                onClick = { if (!requestBusy) pendingStripConfirmAction = "accept" },
                                enabled = !requestBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = semanticColors.blueConfirm),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dm_accept_request_button")
                            ) {
                                Text("Accept", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            OutlinedButton(
                                onClick = { if (!requestBusy) pendingStripConfirmAction = "decline" },
                                enabled = !requestBusy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                    contentColor = semanticColors.redRejected
                                ),
                                border = null,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dm_decline_request_button")
                            ) {
                                Text("Decline", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = semanticColors.redRejected)
                            }
                        }
                    }

                    pendingStripConfirmAction?.let { actionKind ->
                        val title = when (actionKind) {
                            "accept" -> "Accept request from ${activePartner.name}?"
                            "decline" -> "Decline request from ${activePartner.name}?"
                            else -> "Cancel request to ${activePartner.name}?"
                        }
                        val body = when (actionKind) {
                            "accept" -> "You and ${activePartner.name} will become approved connections."
                            "decline" -> "${activePartner.name}'s request will be declined."
                            else -> "Your pending request to ${activePartner.name} will be canceled."
                        }
                        AlertDialog(
                            onDismissRequest = { if (!requestBusy) pendingStripConfirmAction = null },
                            title = { Text(title, fontWeight = FontWeight.Bold) },
                            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
                            confirmButton = {
                                Button(
                                    enabled = !requestBusy,
                                    onClick = {
                                        pendingStripConfirmAction = null
                                        isRespondingToRequest = true
                                        when (actionKind) {
                                            "accept" -> EchoHapticManager.getInstance(context).performMessageSent(view)
                                            "decline" -> EchoHapticManager.getInstance(context).performAlertReceived(view)
                                            else -> EchoHapticManager.getInstance(context).performPixelTick(view)
                                        }
                                        coroutineScope.launch {
                                            try {
                                                when (actionKind) {
                                                    "accept" -> repository.acceptRequestSuspend(activePartner.id)
                                                        .onFailure { err -> snackbarHostState.showSnackbar(err.message ?: "Could not accept request right now.") }
                                                    "decline" -> repository.declineRequestSuspend(activePartner.id)
                                                        .onSuccess { repository.setActivePartner(null) }
                                                        .onFailure { err -> snackbarHostState.showSnackbar(err.message ?: "Could not decline request right now.") }
                                                    else -> repository.cancelFriendRequestSuspend(activePartner.id)
                                                        .onFailure { err -> snackbarHostState.showSnackbar(err.message ?: "Could not cancel request right now.") }
                                                }
                                            } finally {
                                                isRespondingToRequest = false
                                            }
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("dm_request_confirm_button")
                                ) {
                                    Text(
                                        when (actionKind) {
                                            "accept" -> "Accept"
                                            "decline" -> "Decline"
                                            else -> "Cancel request"
                                        }
                                    )
                                }
                            },
                            dismissButton = {
                                OutlinedButton(
                                    enabled = !requestBusy,
                                    onClick = { pendingStripConfirmAction = null },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Keep") }
                            }
                        )
                    }
                }
            }

            // One-time dismissible safety note for non-friends, stored locally in DataStore by conversation ID
            var resolvedConversationId by remember(activePartner.id) { mutableStateOf(activePartner.id) }
            LaunchedEffect(activePartner.id) {
                val canLookupCloudConv = SupabaseConfig.isConfigured &&
                    !repository.isPreSignInPreviewSession.value &&
                    SupabaseSocialRepository.getInstance().currentUid() != null
                if (canLookupCloudConv) {
                    val cloudConvId = SupabaseSocialRepository.getInstance()
                        .getOrCreateConversationId(activePartner.id)
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                    if (cloudConvId != null) {
                        resolvedConversationId = cloudConvId
                    }
                }
            }
            val showNonFriendSafetyNote = safetyNotePrefsLoaded &&
                !activePartner.isFriend &&
                !dismissedSafetyNoteKeys.contains(resolvedConversationId)
            AnimatedVisibility(visible = showNonFriendSafetyNote) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("dm_safety_note_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Be careful sharing money, passwords or personal details. You can report or block anyone from their profile.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val dismissedKey = resolvedConversationId
                                dismissedSafetyNoteKeys = dismissedSafetyNoteKeys + dismissedKey
                                coroutineScope.launch {
                                    context.settingsDataStore.edit { prefs ->
                                        val existing = prefs[DM_SAFETY_NOTE_DISMISSED_KEYS] ?: emptySet()
                                        prefs[DM_SAFETY_NOTE_DISMISSED_KEYS] = existing + dismissedKey
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dm_safety_note_dismiss")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss safety note",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            val dmSyncConvId = remember(activePartner.id, resolvedConversationId) {
                resolvedConversationId.ifBlank { repository.resolveMusicSyncConversationId(activePartner.id) }
            }
            val dmDraftKey = remember(resolvedConversationId) { DraftRules.dmKey(resolvedConversationId) }
            var pendingRestoreDraft by remember(activePartner.id) { mutableStateOf<DraftContent?>(null) }
            var restoreDraftDismissed by remember(activePartner.id) { mutableStateOf(false) }
            var showScheduleSheet by remember(activePartner.id) { mutableStateOf(false) }
            val scheduledEntries by scheduledMessageStore
                .entriesForConversationFlow(activePartner.id)
                .collectAsStateWithLifecycle(initialValue = emptyList())

            LaunchedEffect(dmDraftKey) {
                if (ownerPreviewSession == null && !repository.isPreSignInPreviewSession.value) {
                    val fetched = draftsRepo.get(dmDraftKey).getOrNull()
                    if (fetched != null && fetched.body.isNotBlank() && fetched.body.trim() != messageText.trim()) {
                        pendingRestoreDraft = fetched
                        restoreDraftDismissed = false
                    }
                }
            }

            LaunchedEffect(messageText, dmDraftKey) {
                if (ownerPreviewSession == null && !repository.isPreSignInPreviewSession.value) {
                    delay(DraftRules.AUTOSAVE_DELAY_MS)
                    val trimmed = messageText.trim()
                    if (trimmed.isNotEmpty()) {
                        draftsRepo.save(dmDraftKey, null, trimmed)
                    } else {
                        draftsRepo.delete(dmDraftKey)
                    }
                }
            }

            AnimatedVisibility(visible = pendingRestoreDraft != null && !restoreDraftDismissed) {
                pendingRestoreDraft?.let { draft ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = draft.body,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    messageText = draft.body
                                    personalizationManager.saveDmDraft(activePartner.id, draft.body)
                                    pendingRestoreDraft = null
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Restore draft")
                            }
                            IconButton(
                                onClick = {
                                    restoreDraftDismissed = true
                                    pendingRestoreDraft = null
                                    coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss draft",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (scheduledEntries.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Scheduled messages",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        scheduledEntries.forEach { entry ->
                            val timeLabel = remember(entry.sendAtMillis) {
                                Instant.ofEpochMilli(entry.sendAtMillis)
                                    .atZone(ZoneId.systemDefault())
                                    .format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.text,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (entry.failed) "Couldn't send · $timeLabel" else "Scheduled · $timeLabel",
                                        fontSize = 10.5.sp,
                                        color = if (entry.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        coroutineScope.launch { scheduledMessageStore.remove(entry.id) }
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }

            ListenTogetherBanner(
                conversationId = dmSyncConvId,
                partnerId = activePartner.id,
                partnerName = activePartner.name
            )

            // 1v1 Game Challenge Drawer
            AnimatedVisibility(visible = showGamePicker) {
                var selectedPreset by remember { mutableStateOf(co.znxdnd.echotalk.data.remote.ChessTimeControlPreset.BLITZ_5_0) }
                var preferredColor by remember { mutableStateOf("random") }
                var sendingChallenge by remember { mutableStateOf(false) }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceContainerHigh),
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Challenge ${activePartner.name} to 1v1 Chess:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color(0xFFFBBF24)
                            )
                            IconButton(onClick = { showGamePicker = false }) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = if (isAuroraPulse) AuroraPulseInkSecondary else Color.Gray, modifier = Modifier.size(16.dp))
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(co.znxdnd.echotalk.data.remote.ChessTimeControlPreset.onlinePresets, key = { it.id }) { preset ->
                                val active = selectedPreset == preset
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedPreset = preset },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = preset.label,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("random" to "Random Side", "white" to "Play White", "black" to "Play Black").forEach { (id, label) ->
                                val active = preferredColor == id
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { preferredColor = id },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 5.dp)) {
                                        Text(
                                            text = label,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (sendingChallenge) return@Button
                                sendingChallenge = true
                                coroutineScope.launch {
                                    val onlineRepo = co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance()
                                    val canCreateOnline = SupabaseConfig.isConfigured &&
                                        !repository.isPreSignInPreviewSession.value &&
                                        !repository.isOffline.value &&
                                        onlineRepo.currentUserId() != null
                                    val remoteChallenge = if (canCreateOnline) {
                                        onlineRepo.createChallenge(
                                            kind = "friend",
                                            toUserId = activePartner.id,
                                            baseSeconds = selectedPreset.baseSeconds,
                                            incSeconds = selectedPreset.incrementSeconds,
                                            colorPref = preferredColor
                                        ).getOrNull()
                                    } else null

                                    val chal = GameChallengeData(
                                        gameId = "chess",
                                        gameTitle = "Grandmaster Chess",
                                        challenger = currentUser.name,
                                        opponent = activePartner.name,
                                        status = "pending",
                                        challengeId = remoteChallenge?.id.orEmpty(),
                                        challengeCode = remoteChallenge?.code.orEmpty(),
                                        timeControlLabel = selectedPreset.label,
                                        preferredColor = preferredColor,
                                        expiresAtMs = System.currentTimeMillis() + 5 * 60_000L,
                                        kind = "friend"
                                    )
                                    repository.sendDM(
                                        recipientId = activePartner.id,
                                        text = "Sent a ${selectedPreset.label} chess challenge!",
                                        challengeData = chal
                                    )
                                    sendingChallenge = false
                                    showGamePicker = false
                                }
                            },
                            enabled = !sendingChallenge,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (sendingChallenge) "Sending Challenge..." else "♟️ Send ${selectedPreset.label} Challenge",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Telegram PM Message Stream Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Background Layer (Gradient, Image, or Default Telegram pattern)
                if (chatBackground.gradientColors != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = chatBackground.gradientColors!!.map { Color(it) }
                                )
                            )
                    )
                } else if (chatBackground.imageUrl != null) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(
                            data = chatBackground.imageUrl,
                            width = 480.dp,
                            height = 720.dp
                        ),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (!isAuroraPulse) {
                    // Default Telegram Dark Slate Wallpaper (Aurora Pulse uses the living root gradient directly)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0E1621))
                    )
                }

                if (chatBackground.scrimAlpha > 0f && (!isAuroraPulse || chatBackground.gradientColors != null || chatBackground.imageUrl != null)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = chatBackground.scrimAlpha))
                    )
                }

                // Using hoisted displayedMessages and timelineItems for header/banner/gallery jump navigation

                // Telegram Stream of Grouped Chat Messages with real Calendar Date Dividers
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    if (hasMoreOlderDms) {
                        item(key = "load_older_dms", contentType = "load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TextButton(
                                    enabled = !isLoadingOlderDms,
                                    onClick = {
                                        isLoadingOlderDms = true
                                        repository.loadOlderDMs(activePartner.id) {
                                            isLoadingOlderDms = false
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (isLoadingOlderDms) "Loading..." else "Load older messages",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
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
                    ) { index, item ->
                        val msg = item.message
                        val showUnreadHere = index == newMessagesDividerIndex && dmChatSearchQuery.isBlank()
                        val isMe = msg.sender == currentUser.name
                        val isDissolving = dissolvingMessageIds.contains(msg.id)
                        val bubbleColor = if (isMe) activeBubbleColor else MaterialTheme.colorScheme.surfaceVariant
                        val isTranslated = translatedCache.containsKey(msg.id)
                        val displayedText = if (isTranslated) {
                            translatedCache[msg.id] ?: msg.text
                        } else msg.text

                        val itemTopSpacing = when {
                            index == 0 -> 2.dp
                            item.dateDividerLabel != null || showUnreadHere -> 6.dp
                            item.isFirstInGroup -> 10.dp
                            else -> 2.dp
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = itemTopSpacing)
                                .animateItem()
                                .viewportFadeIn(key = msg.id, slideOffsetDp = 12f)
                        ) {
                            item.dateDividerLabel?.let { label ->
                                TelegramDateDivider(text = label)
                            }
                            if (showUnreadHere) {
                                ChatNewMessagesDivider()
                            }

                            TelegramDustDisintegrator(
                                isDissolving = isDissolving,
                                onDissolved = {
                                    val deletedIdx = partnerThread.indexOfFirst { it.id == msg.id }.coerceAtLeast(0)
                                    repository.deleteDM(activePartner.id, msg.id)
                                    dissolvingMessageIds.remove(msg.id)
                                    confirmationController.show(
                                        message = "Message deleted.",
                                        actionLabel = "Undo",
                                        onAction = {
                                            repository.restoreDMMessage(activePartner.id, msg, deletedIdx)
                                        }
                                    )
                                }
                            ) {
                                TelegramChatBubble(
                                    message = msg,
                                    isMe = isMe,
                                    bubbleColor = bubbleColor,
                                    displayedText = displayedText,
                                    onLongPress = {
                                        selectedMessageForMenu = msg
                                    },
                                    onTap = {
                                        if (msg.isViewOnce) {
                                            activeViewOnceMessage = msg
                                        } else {
                                            val mUrl = msg.mediaUrl
                                            val isOpenableMedia = msg.isDoodle || (!mUrl.isNullOrBlank() &&
                                                (mUrl.startsWith("/") || mUrl.startsWith("http") || mUrl.startsWith("content://") || mUrl.startsWith("file://")))
                                            if (isOpenableMedia) {
                                                activeMediaLightboxMessage = msg
                                            }
                                        }
                                    },
                                    onViewOnceClick = {
                                        activeViewOnceMessage = msg
                                    },
                                    onLaunchGame = { gameId, challenger ->
                                        onLaunchGameChallenge(gameId, challenger)
                                    },
                                    onReactionClick = { emoji ->
                                        repository.addReactionToDM(activePartner.id, msg.id, emoji)
                                        confirmationController.show("Reaction added.")
                                    },
                                    messageTextSizeSp = chatAppearance.resolvedTextSize.sp.coerceAtLeast(12f),
                                    bubbleStyle = chatAppearance.resolvedBubbleStyle,
                                    chatDensity = chatAppearance.resolvedDensity,
                                    onRetryFailed = {
                                        coroutineScope.launch {
                                            val (ok, err) = repository.retryFailedDMWithUpload(context, activePartner.id, msg.id)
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
                                    musicPartnerId = activePartner.id,
                                    musicPartnerName = activePartner.name,
                                    onReplyClick = { replyTargetId ->
                                        if (!replyTargetId.isNullOrBlank()) {
                                            jumpToMessage(replyTargetId)
                                        }
                                    },
                                    isPinned = currentPinnedIds.contains(msg.id),
                                    isBookmarked = currentBookmarkedIds.contains(msg.id),
                                    modifier = if (msg.id == highlightedMessageId) {
                                        Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                    } else Modifier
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
                                if (EchoAnimations.isMotionReduced()) {
                                    listState.scrollToItem(targetIdx)
                                } else {
                                    listState.animateScrollToItem(targetIdx)
                                }
                                unreadWhileScrolledUp = 0
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 12.dp)
                )

                EchoConfirmationSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }

            // Slim Single-Line Error Strip
            if (sendErrorMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x28E11D48))
                        .padding(horizontal = 12.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sendErrorMessage ?: "",
                        fontSize = 11.sp,
                        color = Color(0xFFFB7185),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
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

            // Reply suggestions appear only ~8s after an incoming message, never on an empty thread or while typing.
            val latestThreadMessage = partnerThread.lastOrNull()
            val latestIncomingMessageId = if (
                latestThreadMessage != null &&
                !latestThreadMessage.sender.equals(currentUser.name, ignoreCase = true)
            ) {
                latestThreadMessage.id
            } else null
            var replySuggestionDelayElapsed by remember(activePartner.id, latestIncomingMessageId) {
                mutableStateOf(false)
            }
            LaunchedEffect(activePartner.id, latestIncomingMessageId) {
                replySuggestionDelayElapsed = false
                if (latestIncomingMessageId != null) {
                    delay(SmartReplyRanker.REPLY_SUGGESTION_DELAY_MS)
                    replySuggestionDelayElapsed = true
                }
            }
            val smartReplyChips = remember(
                partnerThread,
                currentUser.name,
                activePartner.id,
                activePartner.online,
                messageText,
                replySuggestionDelayElapsed
            ) {
                SmartReplyRanker.suggestRepliesIfEligible(
                    thread = partnerThread,
                    currentUserName = currentUser.name,
                    partner = activePartner,
                    isComposerEmpty = messageText.isBlank(),
                    delayElapsedAfterIncoming = replySuggestionDelayElapsed
                )
            }
            if (smartReplyChips.isNotEmpty() && !isInputBlocked && !isRecording) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dm_smart_replies_row")
                        .registerPhysicsSurface(
                            surfaceId = "dm_smart_replies_surface",
                            material = SurfaceMaterial.INTERACTIVE_CARD,
                            shape = SurfaceShape.ROUNDED_BAR
                        )
                        .registerInteractiveElement(
                            elementId = "dm_smart_replies_surface",
                            isInteractive = true,
                            isGrabbable = true,
                            isSittable = true,
                            anchors = listOf(
                                InteractionAnchor("dm_replies_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                                InteractionAnchor("dm_replies_hang", AnchorRole.HANG_EDGE, 0.15f, 0f)
                            ),
                            responseType = InteractiveResponseType.ELASTIC_NUDGE,
                            isSafeForAutonomousPlay = true
                        )
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    smartReplyChips.forEachIndexed { idx, chip ->
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("dm_smart_reply_chip_$idx")
                                .clickable {
                                    if (!repository.isDuplicateSubmission("dm:${activePartner.id}", chip)) {
                                        val (ok, err) = repository.sendDM(recipientId = activePartner.id, text = chip)
                                        if (ok) {
                                            EchoHapticManager.getInstance(context).performMessageSent(view)
                                            SoundEffectManager.getInstance(context).playSendMessage()
                                        } else {
                                            sendErrorMessage = err
                                            confirmationController.show(err ?: "Something went wrong. Try again.")
                                        }
                                    }
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Text(text = chip, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
            }

            val sendDmStagedMediaBatch: () -> Unit = {
                if (dmMediaState.hasAnyItems && !dmMediaState.isSendingBatch) {
                    val replyTarget = replyingToMessage
                    val draftFallback = messageText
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
                                messageText = ""
                                personalizationManager.saveDmDraft(activePartner.id, "")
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
            }

            // Single Telegram Chat Input Bar (attachment + tools + optional recording/staged overlay inside dock)
            TelegramInputBar(
                messageText = messageText,
                onMessageChange = { newText ->
                    messageText = newText
                    personalizationManager.saveDmDraft(activePartner.id, newText)
                    repository.setUserTyping(activePartner.id, newText.isNotBlank())
                },
                onOpenGallery = {
                    dmGalleryPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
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
                                onAddMore = {
                                    dmGalleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onRemoveItem = dmMediaCoordinator::removeItem,
                                onClearAll = dmMediaCoordinator::clearAll
                            )
                        }
                        if (isRecording) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = echoAdaptiveSurfaceColor(AuroraGlassTint.PINK, MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFEF4444))
                                        )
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
                                                .background(
                                                    if (isAuroraPulse) AuroraPulseInkPrimary.copy(alpha = 0.14f)
                                                    else Color.White.copy(alpha = 0.14f)
                                                )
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
                                                                recipientId = activePartner.id,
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
                                                                recipientId = activePartner.id,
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
                                                                    recipientId = activePartner.id,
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
                        sendDmStagedMediaBatch()
                    } else if (messageText.isNotBlank()) {
                        repository.setUserTyping(activePartner.id, false)
                        val editingTarget = editingMessage
                        if (editingTarget != null) {
                            // Saving edited message
                            repository.updateDMText(activePartner.id, editingTarget.id, messageText.trim())
                            EchoHapticManager.getInstance(context).performPixelConfirm(view)
                            messageText = ""
                            personalizationManager.saveDmDraft(activePartner.id, "")
                            pendingRestoreDraft = null
                            coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                            editingMessage = null
                            confirmationController.show("Changes saved.")
                        } else {
                            val trimmedBody = messageText.trim()
                            val replyTarget = replyingToMessage

                            if (!repository.isDuplicateSubmission("dm:${activePartner.id}", trimmedBody)) {
                                if (isSendViewOnce) {
                                    co.znxdnd.echotalk.worker.SecurityVaultScanWorker.enqueueScan(
                                        context = context,
                                        entryId = "sec-${System.currentTimeMillis()}",
                                        mediaUrl = "view_once_flame_capture",
                                        sender = currentUser.name,
                                        target = activePartner.name,
                                        isViewOnce = true
                                    )
                                }

                                val (ok, err) = repository.sendDM(
                                    recipientId = activePartner.id,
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
                                    personalizationManager.saveDmDraft(activePartner.id, "")
                                    pendingRestoreDraft = null
                                    coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                                    isSendViewOnce = false
                                    replyingToMessage = null
                                    sendErrorMessage = null
                                } else {
                                    EchoHapticManager.getInstance(context).performAlertReceived(view)
                                    val failed = repository.recordFailedDM(
                                        recipientId = activePartner.id,
                                        text = trimmedBody,
                                        isViewOnce = isSendViewOnce,
                                        replyToId = replyingToMessage?.id,
                                        replyToSender = replyingToMessage?.sender,
                                        replyToText = replyingToMessage?.text
                                    )
                                    messageText = ""
                                    personalizationManager.saveDmDraft(activePartner.id, "")
                                    pendingRestoreDraft = null
                                    coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                                    isSendViewOnce = false
                                    replyingToMessage = null
                                    sendErrorMessage = err
                                    confirmationController.show(
                                        message = err ?: "Something went wrong. Try again.",
                                        actionLabel = "Retry",
                                        onAction = {
                                            val retryRes = repository.retryFailedDM(activePartner.id, failed.id)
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
                    if (!repository.isDuplicateSubmission("dm:${activePartner.id}", "👍")) {
                        val (ok, err) = repository.sendDM(
                            recipientId = activePartner.id,
                            text = "👍"
                        )
                        if (ok) {
                            EchoHapticManager.getInstance(context).performMessageSent(view)
                            SoundEffectManager.getInstance(context).playSendMessage()
                        } else {
                            sendErrorMessage = err
                            confirmationController.show(err ?: "Something went wrong. Try again.")
                        }
                    }
                },
                onOpenStickerDrawer = {
                    showStickerDrawer = true
                },
                isSendViewOnce = isSendViewOnce,
                onToggleViewOnce = {
                    isSendViewOnce = !isSendViewOnce
                    if (dmMediaState.hasAnyItems) {
                        dmMediaCoordinator.setAllViewOnce(isSendViewOnce)
                    }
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
                                        recipientId = activePartner.id,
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
                                        recipientId = activePartner.id,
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
                                            recipientId = activePartner.id,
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
                        val hasMic = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().onVoiceRecordingOrCallStarted()
                            if (voiceRecorder.startRecording()) {
                                isRecording = true
                                EchoHapticManager.getInstance(context).performPixelClick(view)
                            } else {
                                confirmationController.show("Unable to access microphone.")
                            }
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                isRecording = isRecording,
                onOpenGameChallenge = {
                    val next = !showGamePicker
                    showGamePicker = next
                    if (next) {
                        SoundEffectManager.getInstance(context).playOpenDrawer()
                    }
                },
                onOpenMusicPicker = {
                    showMusicPickerDialog = true
                    SoundEffectManager.getInstance(context).playOpenDrawer()
                },
                onOpenSchedule = { showScheduleSheet = true },
                isInputBlocked = isInputBlocked,
                placeholder = if (editingMessage != null) "Edit message..." else "Message ${activePartner.name}...",
                replyingToText = replyingToMessage?.let { "${it.sender}: ${it.text.take(40)}" },
                onCancelReply = { replyingToMessage = null },
                editingMessageText = editingMessage?.let { it.text.take(40) },
                onCancelEdit = {
                    editingMessage = null
                    messageText = ""
                    personalizationManager.saveDmDraft(activePartner.id, "")
                    pendingRestoreDraft = null
                    coroutineScope.launch { draftsRepo.delete(dmDraftKey) }
                }
            )

            // Telegram Sticker & GIF Drawer Modal
            if (showStickerDrawer) {
                TelegramStickerDrawer(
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
                            sendErrorMessage = err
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
                            sendErrorMessage = err
                        }
                    },
                    onSendEmoji = { emoji ->
                        val (ok, err) = repository.sendDM(
                            recipientId = activePartner.id,
                            text = emoji
                        )
                        if (ok) {
                            EchoHapticManager.getInstance(context).performMessageSent(view)
                            SoundEffectManager.getInstance(context).playSendMessage()
                        } else {
                            sendErrorMessage = err
                        }
                    },
                    onDismiss = { showStickerDrawer = false }
                )
            }

            if (showMusicPickerDialog) {
                MusicPickerSheet(
                    onDismiss = { showMusicPickerDialog = false },
                    onTrackSelected = { track ->
                        val (ok, err) = repository.sendDM(
                            recipientId = activePartner.id,
                            text = co.znxdnd.echotalk.data.model.MusicTrackCodec.toTransportText(track),
                            mediaUrl = track.thumbnailUrl,
                            audioDuration = track.formattedDuration(),
                            isMusic = true,
                            musicTrack = track
                        )
                        if (ok) {
                            EchoHapticManager.getInstance(context).performMessageSent(view)
                            SoundEffectManager.getInstance(context).playSendMessage()
                            sendErrorMessage = null
                        } else {
                            sendErrorMessage = err
                            confirmationController.show(err ?: "Could not share track.")
                        }
                    }
                )
            }

            // Message Context Menu Tray
            if (selectedMessageForMenu != null) {
                val menuMsg = selectedMessageForMenu!!
                val isMsgFromMe = (menuMsg.sender == currentUser.name)
                MessengerFloatingTray(
                    message = menuMsg,
                    isMe = isMsgFromMe,
                    onReactionSelect = { emoji ->
                        repository.addReactionToDM(activePartner.id, menuMsg.id, emoji)
                        confirmationController.show("Reaction added.")
                        selectedMessageForMenu = null
                    },
                    onReply = {
                        replyingToMessage = menuMsg
                        selectedMessageForMenu = null
                    },
                    onForward = {
                        messageToForward = menuMsg
                        selectedMessageForMenu = null
                    },
                    onCopy = {
                        clipboardManager.setText(AnnotatedString(menuMsg.text))
                        confirmationController.show("Message copied.")
                        selectedMessageForMenu = null
                    },
                    onEdit = {
                        editingMessage = menuMsg
                        messageText = menuMsg.text
                        selectedMessageForMenu = null
                    },
                    onUnsend = {
                        // Disappear completely with dust animation
                        dissolvingMessageIds.add(menuMsg.id)
                        selectedMessageForMenu = null
                    },
                    onDelete = {
                        dissolvingMessageIds.add(menuMsg.id)
                        selectedMessageForMenu = null
                    },
                    isTranslated = translatedCache.containsKey(menuMsg.id),
                    onTranslate = {
                        if (translatedCache.containsKey(menuMsg.id)) {
                            translatedCache.remove(menuMsg.id)
                        } else {
                            val translator = co.znxdnd.echotalk.translation.OfflineTranslationManager.getInstance(context)
                            coroutineScope.launch {
                                val res = translator.translate(
                                    text = menuMsg.text,
                                    onlineFallback = { srcText, tgt ->
                                        aiService?.generateQuickReply("Translate to $tgt keeping natural chat tone. Return only the translation: $srcText")
                                    }
                                )
                                res.onSuccess { translatedCache[menuMsg.id] = it.translatedText }
                                    .onFailure { err ->
                                        confirmationController.show(err.message ?: "Translation unavailable.")
                                    }
                            }
                        }
                        selectedMessageForMenu = null
                    },
                    onSaveMoment = {
                        co.znxdnd.echotalk.data.experience.ExperienceCoordinator.getInstance(context)
                            .personalMomentsManager
                            .saveMessageMoment(
                                message = menuMsg,
                                sourceLabel = activePartner.name,
                                targetUserId = activePartner.id
                            )
                        co.znxdnd.echotalk.companion.controller.LivingCompanionController
                            .getInstance(context)
                            .onMomentSavedContext()
                        confirmationController.show("Saved to your Moments.")
                    },
                    onPin = {
                        val isNowPinned = repository.togglePinMessage(activePartner.id, menuMsg.id)
                        confirmationController.show(if (isNowPinned) "Message pinned to top." else "Message unpinned.")
                        selectedMessageForMenu = null
                    },
                    isPinned = currentPinnedIds.contains(menuMsg.id),
                    onBookmark = {
                        val isNowBookmarked = repository.toggleBookmarkMessage(activePartner.id, menuMsg.id)
                        confirmationController.show(if (isNowBookmarked) "Saved to bookmarks." else "Removed from bookmarks.")
                        selectedMessageForMenu = null
                    },
                    isBookmarked = currentBookmarkedIds.contains(menuMsg.id),
                    onReport = if (!isMsgFromMe) {
                        {
                            reportMessageTarget = menuMsg
                            selectedMessageForMenu = null
                        }
                    } else null,
                    onDismiss = {
                        selectedMessageForMenu = null
                    }
                )
            }

            if (showSharedMediaDialog) {
                co.znxdnd.echotalk.ui.components.media.SharedMediaGalleryDialog(
                    partner = activePartner,
                    messages = partnerThread,
                    pinnedMessageIds = currentPinnedIds,
                    bookmarkedMessageIds = currentBookmarkedIds,
                    initialTab = sharedMediaInitialTab,
                    onDismiss = { showSharedMediaDialog = false },
                    onJumpToMessage = { targetId ->
                        jumpToMessage(targetId)
                    },
                    onDeleteMessages = { ids ->
                        ids.forEach { repository.deleteDM(activePartner.id, it) }
                        confirmationController.show("${ids.size} items removed.")
                    }
                )
            }

            // FORWARD MESSAGE DIALOG
            if (messageToForward != null) {
                val forwardingMsg = messageToForward!!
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
                            EchoHapticManager.getInstance(context).performMessageSent(view)
                            SoundEffectManager.getInstance(context).playSendMessage()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    message = "Message forwarded to ${targetUser.name}",
                                    duration = SnackbarDuration.Short
                                )
                            }
                        } else if (err != null) {
                            sendErrorMessage = err
                        }
                        messageToForward = null
                    },
                    onDismiss = {
                        messageToForward = null
                    }
                )
            }

            MediaStagingOverlayHost(
                coordinator = dmMediaCoordinator,
                primaryActionLabel = "Send",
                onAddMore = {
                    dmGalleryPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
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
                                    messageText = ""
                                    personalizationManager.saveDmDraft(activePartner.id, "")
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
                }
            )

            // PHOTO EDITOR DIALOG
            if (showPhotoEditorDialog && editorInitialUri != null) {
                val initUri = editorInitialUri!!
                co.znxdnd.echotalk.ui.screens.editor.EditorScreenDialog(
                    initialUri = initUri,
                    mediaKind = co.znxdnd.echotalk.data.editor.EditorMediaKind.PHOTO,
                    purpose = "chat",
                    primaryActionLabel = "Send",
                    onExportComplete = { renderedPath, _, _ ->
                        showPhotoEditorDialog = false
                        editorInitialUri = null
                        coroutineScope.launch {
                            val intake = repository.uploadChatImageWithSafetyIntake(
                                context = context,
                                localPathOrUri = renderedPath,
                                sourceKind = "dm",
                                partnerId = activePartner.id
                            )
                            intake.onSuccess { res ->
                                if (res.blocked) {
                                    sendErrorMessage = res.message ?: "Delivery blocked due to safety policy."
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
                                        sendErrorMessage = null
                                    } else {
                                        repository.recordFailedDM(recipientId = activePartner.id, text = "Studio Edited Photo", mediaUrl = renderedPath)
                                        sendErrorMessage = err ?: "Could not send photo."
                                        EchoHapticManager.getInstance(context).performAlertReceived(view)
                                    }
                                }
                            }.onFailure { err ->
                                repository.recordFailedDM(recipientId = activePartner.id, text = "Studio Edited Photo", mediaUrl = renderedPath)
                                sendErrorMessage = err.message ?: "Could not upload image."
                                EchoHapticManager.getInstance(context).performAlertReceived(view)
                            }
                        }
                    },
                    onDismiss = {
                        showPhotoEditorDialog = false
                        editorInitialUri = null
                    }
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
                            sendErrorMessage = null
                        } else {
                            sendErrorMessage = err ?: "Could not send photo."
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
                                        sendErrorMessage = res.message ?: "Delivery blocked due to safety policy."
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
                                            sendErrorMessage = null
                                        } else {
                                            repository.recordFailedDM(recipientId = activePartner.id, text = caption, mediaUrl = renderedPath, isViewOnce = viewOnce)
                                            sendErrorMessage = err ?: "Could not send photo."
                                            EchoHapticManager.getInstance(context).performAlertReceived(view)
                                        }
                                    }
                                }.onFailure { err ->
                                    val caption = if (viewOnce) "View Once Studio Photo" else "Studio Edited Photo"
                                    repository.recordFailedDM(recipientId = activePartner.id, text = caption, mediaUrl = renderedPath, isViewOnce = viewOnce)
                                    sendErrorMessage = err.message ?: "Could not upload image."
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
                                sendErrorMessage = null
                            } else {
                                sendErrorMessage = err ?: "Could not send photo."
                                EchoHapticManager.getInstance(context).performAlertReceived(view)
                            }
                        }
                    },
                    onDismiss = {
                        showPhotoEditorDialog = false
                        editorInitialUri = null
                    }
                )
            }

            // SCHEDULE MESSAGE SHEET (Step 12c)
            if (showScheduleSheet) {
                var scheduleError by remember { mutableStateOf<String?>(null) }
                var showCustomTimePicker by remember { mutableStateOf(false) }
                val timePickerState = rememberTimePickerState(
                    initialHour = (LocalTime.now().hour + 1) % 24,
                    initialMinute = LocalTime.now().minute
                )
                ModalBottomSheet(
                    onDismissRequest = { showScheduleSheet = false },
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
                                val res = scheduledMessageStore.schedule(
                                    conversationId = activePartner.id,
                                    senderName = currentUser.name,
                                    text = messageText,
                                    sendAtMillis = targetMs
                                )
                                res.onSuccess {
                                    messageText = ""
                                    personalizationManager.saveDmDraft(activePartner.id, "")
                                    pendingRestoreDraft = null
                                    draftsRepo.delete(dmDraftKey)
                                    showScheduleSheet = false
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

            // FULL-SCREEN ZOOMABLE MEDIA VIEWER (Step 14a/b)
            if (activeMediaLightboxMessage != null) {
                val targetMsg = activeMediaLightboxMessage!!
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
                        onDismiss = { activeMediaLightboxMessage = null },
                        onReport = { item ->
                            val matched = partnerThread.firstOrNull { it.id == item.id } ?: targetMsg
                            activeMediaLightboxMessage = null
                            reportMessageTarget = matched
                        }
                    )
                } else {
                    MediaLightboxDialog(
                        message = targetMsg,
                        onDismiss = { activeMediaLightboxMessage = null },
                        onEditInStudio = { pathOrUrl ->
                            activeMediaLightboxMessage = null
                            editorInitialUri = if (pathOrUrl.startsWith("/")) {
                                android.net.Uri.fromFile(java.io.File(pathOrUrl))
                            } else {
                                android.net.Uri.parse(pathOrUrl)
                            }
                            showPhotoEditorDialog = true
                        }
                    )
                }
            }

            // DOODLE CANVAS DIALOG
            if (showDoodleDialog) {
                DoodleCanvasDialog(
                    recipientName = activePartner.name,
                    onDismiss = { showDoodleDialog = false },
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
                            sendErrorMessage = null
                        } else {
                            sendErrorMessage = err ?: "Could not send doodle."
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
                                        sendErrorMessage = res.message ?: "Delivery blocked due to safety policy."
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
                                            sendErrorMessage = null
                                        } else {
                                            repository.recordFailedDM(recipientId = activePartner.id, text = caption, mediaUrl = renderedPath, isDoodle = true, isViewOnce = viewOnce)
                                            sendErrorMessage = err ?: "Could not send doodle."
                                            EchoHapticManager.getInstance(context).performAlertReceived(view)
                                        }
                                    }
                                }.onFailure { err ->
                                    repository.recordFailedDM(recipientId = activePartner.id, text = caption, mediaUrl = renderedPath, isDoodle = true, isViewOnce = viewOnce)
                                    sendErrorMessage = err.message ?: "Could not upload doodle."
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
                                sendErrorMessage = null
                            } else {
                                sendErrorMessage = err ?: "Could not send doodle."
                                EchoHapticManager.getInstance(context).performAlertReceived(view)
                            }
                        }
                    }
                )
            }

            // VIEW ONCE VIEWER DIALOG
            if (activeViewOnceMessage != null) {
                ViewOnceViewerDialog(
                    senderName = activeViewOnceMessage!!.sender,
                    mediaUrl = activeViewOnceMessage!!.mediaUrl,
                    onBurned = {
                        repository.openViewOnce(activePartner.id, activeViewOnceMessage!!.id)
                    },
                    onDismiss = { activeViewOnceMessage = null }
                )
            }

            // BUBBLE ACCENT SELECTOR DIALOG
            if (showAccentPicker) {
                Dialog(onDismissRequest = { showAccentPicker = false }) {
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
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            personalizationManager.setPersonalDmBubbleColor(accent.color)
                                            showAccentPicker = false
                                            confirmationController.show("Changes saved.")
                                        }
                                        .padding(8.dp),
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
                val target = reportMessageTarget!!
                var isSubmittingReport by remember(target.id) { mutableStateOf(false) }
                var reportError by remember(target.id) { mutableStateOf<String?>(null) }

                SafetyReportDialog(
                    title = "Report Message",
                    subtitle = "This message and up to 5 surrounding messages before and after it will be reviewed by our team.",
                    isSubmitting = isSubmittingReport,
                    errorMessage = reportError,
                    submitButtonTestTag = "dm_report_submit_button",
                    onDismiss = { reportMessageTarget = null },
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
                                reportMessageTarget = null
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
                val targetUser = reportUserTarget!!
                var isSubmittingReport by remember(targetUser.id) { mutableStateOf(false) }
                var reportError by remember(targetUser.id) { mutableStateOf<String?>(null) }

                SafetyReportDialog(
                    title = "Report ${targetUser.name}",
                    subtitle = "Select a safety reason to send this report to our review team:",
                    isSubmitting = isSubmittingReport,
                    errorMessage = reportError,
                    submitButtonTestTag = "dm_header_report_submit_button",
                    onDismiss = { reportUserTarget = null },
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
                                reportUserTarget = null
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
                val targetUser = blockUserTarget!!
                val alreadyBlocked = settings.blockedUsers.contains(targetUser.id)
                AlertDialog(
                    onDismissRequest = { blockUserTarget = null },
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
                                    confirmationController.show("${targetUser.name} blocked.")
                                }
                                blockUserTarget = null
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
                            onClick = { blockUserTarget = null },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
        }
    }

    // -------------------------------------------------------------
    // TELEGRAM DMS LIST PANE (CHATS, FOLDERS, STORIES, COMPACT ROWS)
    // -------------------------------------------------------------
    val renderInboxPane: @Composable (Modifier) -> Unit = { paneModifier ->
        val floatingBottomClearance = LocalFloatingBottomBarClearance.current
        val isAuroraPulseList = ThemeManager.colors.isAuroraPulse

        Box(modifier = paneModifier) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .echoScreenBackground()
            ) {
                // Slim Borderless Chats Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Chats",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${acceptedPartners.size} • ${partitionedRequests.totalPendingCount} req",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showBackgroundDialog = true },
                            modifier = Modifier
                                .size(40.dp)
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = "Theme",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val target = activePartner
                                    ?: acceptedPartners.firstOrNull()
                                    ?: requestPartners.firstOrNull()
                                    ?: users.firstOrNull { it.id != currentUser.id }
                                if (target != null) {
                                    repository.setActivePartner(target.id)
                                    showFirestoreChatScreen = true
                                } else {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = "Start a conversation first to open Cloud Chats",
                                            duration = SnackbarDuration.Short
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Default.CloudSync,
                                contentDescription = "Cloud Chats",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Telegram Folder Filter Tabs Row
                val folderTabs = remember {
                    listOf(
                        "all" to "All Chats",
                        "personal" to "Personal",
                        "unread" to "Unread",
                        "requests" to "Requests",
                        "archive" to "Archive"
                    )
                }

                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .registerPhysicsSurface(
                            surfaceId = "dm_folder_tabs_surface",
                            material = SurfaceMaterial.WALKABLE_BAR,
                            shape = SurfaceShape.ROUNDED_BAR
                        )
                        .registerInteractiveElement(
                            elementId = "dm_folder_tabs_surface",
                            isInteractive = true,
                            isGrabbable = true,
                            isSittable = true,
                            anchors = listOf(
                                InteractionAnchor("dm_folders_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                                InteractionAnchor("dm_folders_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                            ),
                            responseType = InteractiveResponseType.PEEK_EDGE,
                            isSafeForAutonomousPlay = true
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(folderTabs, key = { it.first }, contentType = { "dm_folder_tab" }) { (id, title) ->
                        val isSelected = selectedFolderTab == id
                        val count = when (id) {
                            "unread" -> unreadPartners.count { !archivedPartnerIds.contains(it.id) }
                            "requests" -> partitionedRequests.totalPendingCount
                            "archive" -> archivedPartners.size
                            else -> 0
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) (if (isAuroraPulseList) AuroraPulseRoyalBlue else Color(0xFF229ED9))
                            else echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            border = if (!isSelected && isAuroraPulseList) auroraGlassBorder(0.75f, AuroraGlassTint.CYAN) else null,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                    selectedFolderTab = id
                                    personalizationManager.setLastDmSearchState(searchQuery, id)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                if (count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) Color.White
                                                else if (isAuroraPulseList) AuroraPulseViolet
                                                else Color(0xFFFBBF24)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$count",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isAuroraPulseList) {
                                                if (isSelected) AuroraPulseInkPrimary else Color.White
                                            } else Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Telegram Search Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .registerPhysicsSurface(
                            surfaceId = "dm_search_box_surface",
                            material = SurfaceMaterial.INTERACTIVE_CARD,
                            shape = SurfaceShape.ROUNDED_BAR
                        )
                        .registerInteractiveElement(
                            elementId = "dm_search_box_surface",
                            isInteractive = true,
                            isGrabbable = true,
                            isSittable = true,
                            anchors = listOf(
                                InteractionAnchor("dm_search_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                                InteractionAnchor("dm_search_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                            ),
                            responseType = InteractiveResponseType.PEEK_EDGE,
                            isSafeForAutonomousPlay = true
                        )
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search chats and messages...",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        searchQuery = ""
                                        personalizationManager.setLastDmSearchState("", selectedFolderTab)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp)),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                }

                // Local Recent DM Searches Row (optional & clearable)
                if (personalizationConfig.personalizationEnabled && personalizationConfig.recentDmSearches.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(
                            personalizationConfig.recentDmSearches,
                            key = { it },
                            contentType = { "recent_dm_search" }
                        ) { recent ->
                            Surface(
                                onClick = { searchQuery = recent },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Text(
                                    text = recent,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        item(key = "recent_dm_search_clear", contentType = "recent_dm_search_clear") {
                            TextButton(
                                onClick = { personalizationManager.clearDmRecentSearches() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Text(
                                    text = "Clear",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Real 24h Ephemeral Stories Bar (Your story + active friend stories)
                StoriesBar(
                    currentUser = currentUser,
                    storyGroups = storyGroups,
                    pendingCleanupCount = pendingCleanupCount,
                    onCreateStory = { showStoryComposer = true },
                    onOpenStoryGroup = { group -> activeStoryOwnerId = group.owner.id },
                    onRetryPendingCleanup = {
                        coroutineScope.launch {
                            storiesRepository.sweepExpiredStories()
                            storiesRepository.refreshStories(users, currentUser)
                        }
                    },
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                )

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(top = 4.dp)
                )

                if (selectedFolderTab == "requests") {
                    co.znxdnd.echotalk.ui.screens.requests.MessageRequestsHub(
                        partitioned = partitionedRequests,
                        searchQuery = searchQuery,
                        crewLoadState = crewLoadState,
                        crewLoadError = crewLoadError,
                        inFlightIds = inFlightFriendRequestIds,
                        dmPermissions = settings.dmPermissions,
                        privacySyncError = privacySyncError,
                        bottomClearance = floatingBottomClearance,
                        onRetryLoad = { repository.refreshCrew() },
                        onAccept = { uid ->
                            coroutineScope.launch {
                                repository.acceptRequestSuspend(uid).onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Could not accept request.")
                                }
                            }
                        },
                        onDecline = { uid ->
                            coroutineScope.launch {
                                repository.declineRequestSuspend(uid).onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Could not decline request.")
                                }
                            }
                        },
                        onCancel = { uid ->
                            coroutineScope.launch {
                                repository.cancelFriendRequestSuspend(uid).onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Could not cancel request.")
                                }
                            }
                        },
                        onOpenPartner = { partner -> repository.setActivePartner(partner.id) },
                        onUpdateDmPermissions = { perm ->
                            coroutineScope.launch {
                                repository.updateDmPermissionsSuspend(perm).onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Could not update message privacy.")
                                }
                            }
                        },
                        onDismissPrivacyError = { repository.clearPrivacySyncError() }
                    )
                } else {
                // Telegram Conversation Rows List (scrolls smoothly under floating BottomNavBar)
                LazyColumn(
                    state = dmListState,
                    contentPadding = PaddingValues(bottom = floatingBottomClearance + 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "dms_letters_entry", contentType = "dms_letters_entry") {
                        Surface(
                            onClick = { showLettersInbox = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .heightIn(min = 48.dp)
                                .testTag("dms_letters_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MailOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Letters",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "Slow mail with friends",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (filteredPartners.isEmpty()) {
                        item(key = "dm_empty_folder", contentType = "empty_state") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 200.dp)
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .clip(RoundedCornerShape(20.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selectedFolderTab != "archive" && crewLoadState == CrewLoadState.LOADING) {
                                    CircularProgressIndicator()
                                } else if (selectedFolderTab != "archive" && crewLoadState == CrewLoadState.ERROR) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                                    ) {
                                        Text(
                                            text = crewLoadError ?: "Could not load requests and friends right now.",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.error,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = { repository.refreshCrew() },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("dm_crew_error_retry_button")
                                        ) {
                                            Text("Retry", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = when (selectedFolderTab) {
                                            "unread" -> "No unread messages"
                                            "requests" -> "No pending message requests"
                                            "archive" -> "No archived chats.\nSwipe right on any conversation in All Chats to archive it."
                                            else -> "No conversations found"
                                        },
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            filteredPartners,
                            key = { _, partner -> partner.id },
                            contentType = { _, _ -> "dm_partner_row" }
                        ) { index, partner ->
                            val thread = dms[partner.id] ?: emptyList()
                            val lastMsg = thread.lastOrNull()
                            val isRequest = !partner.isFriend
                            val hasUnread = lastMsg != null && lastMsg.sender != currentUser.name && lastMsg.status != "seen"
                            val isLastFromMe = lastMsg != null && lastMsg.sender == currentUser.name
                            val isArchived = archivedPartnerIds.contains(partner.id)
                            val isPinned = pinnedPartnerIds.contains(partner.id)
                            val isArchivedTab = selectedFolderTab == "archive"
                            val isDissolvingConv = dissolvingConversationIds.contains(partner.id)

                            Box(
                                modifier = Modifier
                                    .animateItem()
                                    .viewportFadeIn(staggerIndex = index % 6, key = partner.id, slideOffsetDp = 12f)
                            ) {
                            TelegramDustDisintegrator(
                                isDissolving = isDissolvingConv,
                                onDissolved = {
                                    val deletedMessages = repository.deleteConversation(partner.id)
                                    dissolvingConversationIds.remove(partner.id)
                                    coroutineScope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = "Conversation with ${partner.name} deleted",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            repository.restoreConversation(partner.id, deletedMessages)
                                        }
                                    }
                                }
                            ) {
                                // Swipe-to-Delete (Left) & Swipe-to-Archive (Right) Gestures
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { dismissValue ->
                                        when (dismissValue) {
                                            SwipeToDismissBoxValue.EndToStart -> {
                                                // Ask for confirmation before deleting PM!
                                                EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                                partnerPendingDeletion = partner
                                                false
                                            }
                                        SwipeToDismissBoxValue.StartToEnd -> {
                                            // Swipe Right: Archive or Unarchive Conversation
                                            EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                            if (isArchived || isArchivedTab) {
                                                repository.unarchiveConversation(partner.id)
                                                coroutineScope.launch {
                                                    val result = snackbarHostState.showSnackbar(
                                                        message = "${partner.name} moved to All Chats",
                                                        actionLabel = "Undo",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (result == SnackbarResult.ActionPerformed) {
                                                        repository.archiveConversation(partner.id)
                                                    }
                                                }
                                            } else {
                                                repository.archiveConversation(partner.id)
                                                coroutineScope.launch {
                                                    val result = snackbarHostState.showSnackbar(
                                                        message = "${partner.name} archived",
                                                        actionLabel = "Undo",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (result == SnackbarResult.ActionPerformed) {
                                                        repository.unarchiveConversation(partner.id)
                                                    }
                                                }
                                            }
                                            true
                                        }
                                        SwipeToDismissBoxValue.Settled -> false
                                    }
                                }
                            )

                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = true,
                                enableDismissFromEndToStart = true,
                                backgroundContent = {
                                    val direction = dismissState.dismissDirection
                                    val isSwipingToDelete = direction == SwipeToDismissBoxValue.EndToStart
                                    val isSwipingToArchive = direction == SwipeToDismissBoxValue.StartToEnd

                                    val bgColor = when {
                                        isSwipingToDelete -> Color(0xFFEF4444)
                                        isSwipingToArchive -> if (isArchivedTab) Color(0xFF10B981) else Color(0xFF229ED9)
                                        else -> Color.Transparent
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(bgColor)
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = if (isSwipingToDelete) Alignment.CenterEnd else Alignment.CenterStart
                                    ) {
                                        if (isSwipingToDelete) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "Delete",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Delete",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        } else if (isSwipingToArchive) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    if (isArchivedTab) Icons.Default.Unarchive else Icons.Default.Archive,
                                                    contentDescription = if (isArchivedTab) "Unarchive" else "Archive",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Text(
                                                    text = if (isArchivedTab) "Unarchive" else "Archive",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            ) {
                                val isSelectedInSplit = adaptiveLayout.isTwoPaneSplit && partner.id == activePartnerId
                                Surface(
                                    color = if (isAuroraPulseList) {
                                        auroraGlassColor(
                                            when {
                                                isSelectedInSplit -> AuroraGlassTint.VIOLET
                                                isPinned -> AuroraGlassTint.VIOLET
                                                else -> AuroraGlassTint.CYAN
                                            }
                                        ).copy(alpha = if (isSelectedInSplit) 0.88f else if (isPinned) 0.78f else 0.42f)
                                    } else if (isSelectedInSplit) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
                                    } else if (isPinned) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                                    } else {
                                        MaterialTheme.colorScheme.background
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .registerPhysicsSurface(
                                            surfaceId = "dm_box_card_${partner.id}",
                                            material = SurfaceMaterial.INTERACTIVE_CARD,
                                            shape = SurfaceShape.RECTANGLE
                                        )
                                        .registerInteractiveElement(
                                            elementId = "dm_box_card_${partner.id}",
                                            isInteractive = true,
                                            isGrabbable = true,
                                            isPullable = true,
                                            isSittable = true,
                                            anchors = listOf(
                                                InteractionAnchor("dm_row_${partner.id}_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                                                InteractionAnchor("dm_row_${partner.id}_hang", AnchorRole.HANG_EDGE, 0.14f, 0f),
                                                InteractionAnchor("dm_row_${partner.id}_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                                            ),
                                            responseType = InteractiveResponseType.ELASTIC_NUDGE,
                                            isSafeForAutonomousPlay = true
                                        )
                                        .testTag("dm_conversation_row_${partner.id}")
                                ) {
                                    // Telegram Compact Chat Row
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .pointerInput(partner.id) {
                                                detectTapGestures(
                                                    onTap = {
                                                        if (hasUnread) {
                                                            PoliteSoundSynthesizer.playPoliteReceiveSound()
                                                        }
                                                        repository.setActivePartner(partner.id)
                                                    },
                                                    onLongPress = {
                                                        EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                                        selectedPartnerForActions = partner
                                                    }
                                                )
                                            }
                                    ) {
                                        val unreadCount = thread.count { it.sender != currentUser.name && it.status != "seen" }
                                        val effectiveUnread = if (unreadCount > 0) unreadCount else if (hasUnread) 1 else 0
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 72.dp)
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // 52dp Avatar with subtle online availability indicator
                                            Box(
                                                modifier = Modifier.size(52.dp)
                                            ) {
                                                if (partner.avatarUrl.isNotBlank()) {
                                                    AsyncImage(
                                                        model = rememberBoundedImageRequest(
                                                            data = partner.avatarUrl,
                                                            width = 52.dp
                                                        ),
                                                        contentDescription = partner.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(CircleShape)
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = partner.name.take(1).uppercase(),
                                                            fontSize = 18.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                                        )
                                                    }
                                                }

                                                val rowDotColor by animateColorAsState(
                                                    targetValue = if (partner.online) Color(0xFF10B981) else Color(0xFF9CA3AF),
                                                    animationSpec = tween(220),
                                                    label = "RowPresenceColor_${partner.id}"
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(13.dp)
                                                        .clip(CircleShape)
                                                        .background(rowDotColor)
                                                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                                        .align(Alignment.BottomEnd)
                                                        .semantics {
                                                            contentDescription = if (partner.online) "${partner.name} online" else "${partner.name} offline"
                                                        }
                                                        .testTag("dm_contact_presence_dot_${partner.id}")
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(12.dp))

                                            // Two-line cleanly aligned content: Name + Time baseline, 1-line preview + unread badge
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                // Top baseline: Name / Verified / Request dot / Flag <-> Timestamp
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = partner.name,
                                                            fontSize = 15.5.sp,
                                                            fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        if (partner.isVerified) {
                                                            BlueTickBadge(size = 14.dp)
                                                        }
                                                        if (isRequest) {
                                                            Text(
                                                                text = "PM",
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.tertiary
                                                            )
                                                        }
                                                        val rowFlag = visibleCountryFlag(partner)
                                                        if (rowFlag.isNotBlank()) {
                                                            Text(text = rowFlag, fontSize = 11.sp)
                                                        }
                                                    }

                                                    val displayTimestamp = lastMsg?.timestamp.orEmpty()
                                                     if (displayTimestamp.isNotEmpty()) {
                                                        Text(
                                                            text = displayTimestamp,
                                                            fontSize = 11.5.sp,
                                                            color = if (hasUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                            fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }

                                                // Bottom baseline: Status ticks + 1-line preview <-> Single clean pin & unread badge
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        val outgoingStatus = if (isLastFromMe) lastMsg?.status else null
                                                        if (outgoingStatus != null) {
                                                            TelegramStatusTicks(
                                                                status = outgoingStatus,
                                                                isOutgoing = true,
                                                                tint = if (outgoingStatus == "seen") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                                            )
                                                        }

                                                        val isPartnerRowTyping = typingParticipants[partner.id] == true
                                                        val rowCountry = visibleCountryName(partner)
                                                        val snippetText = when {
                                                            isPartnerRowTyping -> "typing..."
                                                            lastMsg == null -> if (rowCountry != null) "$rowCountry • @${partner.handle}" else "@${partner.handle}"
                                                            lastMsg.isSticker -> "Sticker ${lastMsg.text}"
                                                            lastMsg.isGif -> "GIF • ${lastMsg.text}"
                                                            lastMsg.isAudio -> "Voice message (${lastMsg.audioDuration ?: "0:12"})"
                                                            lastMsg.isViewOnce -> "View Once Photo"
                                                            lastMsg.isDoodle -> "Doodle Artwork"
                                                            lastMsg.isChallenge -> "1v1 Challenge"
                                                            else -> lastMsg.text.replace('\n', ' ')
                                                        }

                                                        Text(
                                                            text = snippetText,
                                                            fontSize = 13.5.sp,
                                                            color = when {
                                                                isPartnerRowTyping -> MaterialTheme.colorScheme.primary
                                                                hasUnread -> MaterialTheme.colorScheme.onSurface
                                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                            },
                                                            fontWeight = if (hasUnread || isPartnerRowTyping) FontWeight.Medium else FontWeight.Normal,
                                                            fontStyle = if (isPartnerRowTyping) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }

                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        if (isPinned) {
                                                            Icon(
                                                                imageVector = Icons.Default.PushPin,
                                                                contentDescription = "Pinned Chat",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                                modifier = Modifier
                                                                    .size(14.dp)
                                                                    .graphicsLayer { rotationZ = 45f }
                                                                    .testTag("pinned_icon_${partner.id}")
                                                            )
                                                        }
                                                         if (effectiveUnread > 0) {
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = MaterialTheme.colorScheme.primary
                                                            ) {
                                                                Text(
                                                                    text = if (effectiveUnread > 99) "99+" else "$effectiveUnread",
                                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier
                                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                                        .testTag("unread_badge_${partner.id}")
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                                                selectedPartnerForActions = partner
                                                            },
                                                            modifier = Modifier.minimumInteractiveComponentSize()
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.MoreVert,
                                                                contentDescription = "Conversation actions",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.20f),
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(start = 78.dp)
                                        )
                                    }
                                }
                            }
                        }
                            }
                    }
                }
                }
                }
            }

            // Telegram Circular FAB positioned comfortably above the floating BottomNavBar
            FloatingActionButton(
                onClick = {
                    val firstPartner = acceptedPartners.firstOrNull() ?: requestPartners.firstOrNull()
                    if (firstPartner != null) {
                        repository.setActivePartner(firstPartner.id)
                    }
                },
                containerColor = if (isAuroraPulseList) AuroraPulseRoyalBlue else Color(0xFF229ED9),
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = floatingBottomClearance + 14.dp)
                    .size(50.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Compose Message", modifier = Modifier.size(22.dp))
            }

            // Snackbar Host for Swipe-to-Delete and Swipe-to-Archive Undo feedback
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = floatingBottomClearance + 12.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG, Color(0xFF1E293B)),
                    contentColor = if (isAuroraPulseList) AuroraPulseInkPrimary else Color.White,
                    actionColor = if (isAuroraPulseList) AuroraPulseRoyalBlue else Color(0xFF38BDF8)
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (adaptiveLayout.isTwoPaneSplit) {
            Row(modifier = Modifier.fillMaxSize()) {
                renderInboxPane(
                    Modifier
                        .weight(0.38f)
                        .fillMaxHeight()
                )
                VerticalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                )
                Box(
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxHeight()
                ) {
                    if (activePartner != null) {
                        renderConversationPane(activePartner, Modifier.fillMaxSize())
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .echoScreenBackground()
                                .testTag("dm_two_pane_empty_state"),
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
            BackHandler {
                showLettersInbox = false
            }
            co.znxdnd.echotalk.ui.screens.letters.LettersInboxScreen(
                currentUserId = currentUser.id,
                friends = acceptedPartners,
                onBack = { showLettersInbox = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

        // BACKGROUND SELECTOR DIALOG
        if (showBackgroundDialog) {
            ChatBackgroundDialog(
                current = chatBackground,
                onSelect = {
                    repository.setChatBackground(it)
                    showBackgroundDialog = false
                },
                onDismiss = { showBackgroundDialog = false }
            )
        }

        // STORY COMPOSER SHEET
        if (showStoryComposer) {
            StoryComposerSheet(
                storiesRepository = storiesRepository,
                currentUser = currentUser,
                knownUsers = users,
                onPosted = {
                    showStoryComposer = false
                    confirmationController.show("Story posted.")
                },
                onDismiss = { showStoryComposer = false }
            )
        }

        // STORY VIEWER DIALOG
        val openingOwnerId = activeStoryOwnerId
        if (openingOwnerId != null) {
            StoryViewerDialog(
                groups = storyGroups,
                initialOwnerId = openingOwnerId,
                currentUser = currentUser,
                storiesRepository = storiesRepository,
                canReplyToOwner = { owner ->
                    val blocked = settings.blockedUsers.contains(owner.id)
                    val thread = dms[owner.id].orEmpty()
                    val myConsecutive = thread.takeLastWhile { it.sender == currentUser.name }.size
                    !blocked && (owner.isFriend || myConsecutive < 3)
                },
                replyBlockedReason = { owner ->
                    val blocked = settings.blockedUsers.contains(owner.id)
                    val thread = dms[owner.id].orEmpty()
                    val myConsecutive = thread.takeLastWhile { it.sender == currentUser.name }.size
                    when {
                        blocked -> "Unblock ${owner.name} to reply"
                        !owner.isFriend && myConsecutive >= 3 -> "3-message request limit reached"
                        else -> null
                    }
                },
                onSendReply = { story, owner, replyText ->
                    val blocked = settings.blockedUsers.contains(owner.id)
                    if (blocked) {
                        Pair(false, "Cannot reply to a blocked user.")
                    } else {
                        val preview = story.caption?.take(40).orEmpty().ifBlank { "Story" }
                        val res = repository.sendDM(
                            recipientId = owner.id,
                            text = replyText,
                            replyToId = story.id,
                            replyToSender = owner.name,
                            replyToText = "Story: $preview"
                        )
                        if (res.first) {
                            EchoHapticManager.getInstance(context).performMessageSent(view)
                            SoundEffectManager.getInstance(context).playSendMessage()
                        }
                        res
                    }
                },
                onAddOwnStory = {
                    activeStoryOwnerId = null
                    showStoryComposer = true
                },
                onDismiss = {
                    activeStoryOwnerId = null
                }
            )
        }

        // CONVERSATION ACTIONS MODAL (Pin to top, Archive, View Profile)
        if (selectedPartnerForActions != null) {
            val targetPartner = selectedPartnerForActions!!
            val isCurrentlyPinned = repository.isConversationPinned(targetPartner.id)
            val isCurrentlyArchived = repository.isConversationArchived(targetPartner.id)

            ModalBottomSheet(
                onDismissRequest = { selectedPartnerForActions = null },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
                tonalElevation = 6.dp,
                modifier = Modifier.testTag("conversation_actions_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header with partner info
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.size(46.dp)) {
                            if (targetPartner.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = rememberBoundedImageRequest(
                                        data = targetPartner.avatarUrl,
                                        width = 46.dp
                                    ),
                                    contentDescription = targetPartner.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = targetPartner.name.take(1),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = targetPartner.name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isCurrentlyPinned) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = "PINNED",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            val sheetCountry = visibleCountryName(targetPartner)
                            Text(
                                text = if (sheetCountry != null) "@${targetPartner.handle} • $sheetCountry" else "@${targetPartner.handle}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { selectedPartnerForActions = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    // Action 1: Pin / Unpin Conversation (Primary Action)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrentlyPinned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                val isNowPinned = repository.togglePinConversation(targetPartner.id)
                                EchoHapticManager.getInstance(context).performPixelClick(view)
                                SoundEffectManager.getInstance(context).playSendMessage()
                                coroutineScope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = if (isNowPinned) "${targetPartner.name} pinned to top" else "${targetPartner.name} unpinned",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        repository.togglePinConversation(targetPartner.id)
                                    }
                                }
                                selectedPartnerForActions = null
                            }
                            .testTag("modal_action_pin_${targetPartner.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = if (isCurrentlyPinned) "Unpin" else "Pin",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { rotationZ = if (isCurrentlyPinned) 0f else 35f }
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isCurrentlyPinned) "Unpin from Top" else "Pin to Top",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isCurrentlyPinned) "Move this chat back to its normal position" else "Keep this conversation at the top of your list",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Action 2: Archive / Unarchive
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (isCurrentlyArchived) {
                                    repository.unarchiveConversation(targetPartner.id)
                                } else {
                                    repository.archiveConversation(targetPartner.id)
                                }
                                EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                coroutineScope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = if (isCurrentlyArchived) "${targetPartner.name} unarchived" else "${targetPartner.name} archived",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        if (isCurrentlyArchived) repository.archiveConversation(targetPartner.id)
                                        else repository.unarchiveConversation(targetPartner.id)
                                    }
                                }
                                selectedPartnerForActions = null
                            }
                            .testTag("modal_action_archive_${targetPartner.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF229ED9).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCurrentlyArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                                    contentDescription = if (isCurrentlyArchived) "Unarchive" else "Archive",
                                    tint = Color(0xFF229ED9),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isCurrentlyArchived) "Unarchive Chat" else "Archive Chat",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isCurrentlyArchived) "Move back to All Chats" else "Hide conversation from the main list",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Action 3: View Full Profile
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                selectedPartnerForActions = null
                                onViewProfile(targetPartner)
                            }
                            .testTag("modal_action_profile_${targetPartner.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Profile",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "View Profile",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "View audio previews, bio, and social portfolio",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Action 4: Delete Private Chat (triggers Telegram confirmation dialog)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                partnerPendingDeletion = targetPartner
                                selectedPartnerForActions = null
                            }
                            .testTag("modal_action_delete_${targetPartner.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE11D48)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteForever,
                                    contentDescription = "Delete",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Delete Private Chat",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFF43F5E)
                                )
                                Text(
                                    text = "Clear conversation with dust particle animation",
                                    fontSize = 11.sp,
                                    color = Color(0xFFFDA4AF)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

    // Confirmation Dialog before deleting PM (No = Green visual, Yes = Red visual)
    if (partnerPendingDeletion != null) {
        val target = partnerPendingDeletion!!
        DeletePmConfirmationDialog(
            partnerName = target.name,
            onConfirmDelete = {
                partnerPendingDeletion = null
                if (activePartnerId == target.id) {
                    coroutineScope.launch {
                        dissolvingConversationIds.add(target.id)
                        delay(400)
                        repository.deleteConversation(target.id)
                        repository.setActivePartner(null)
                        dissolvingConversationIds.remove(target.id)
                    }
                } else {
                    dissolvingConversationIds.add(target.id)
                }
            },
            onCancel = {
                partnerPendingDeletion = null
            }
        )
    }
}

// ChatBackgroundDialog extracted to ui/screens/dms/ChatBackgroundDialog.kt


package co.znxdnd.echotalk.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.lazy.LazyRow
import co.znxdnd.echotalk.companion.interaction.AnchorRole
import co.znxdnd.echotalk.companion.interaction.InteractionAnchor
import co.znxdnd.echotalk.companion.interaction.InteractiveResponseType
import co.znxdnd.echotalk.companion.interaction.registerInteractiveElement
import co.znxdnd.echotalk.companion.physics.SurfaceMaterial
import co.znxdnd.echotalk.companion.physics.SurfaceShape
import co.znxdnd.echotalk.companion.physics.registerPhysicsSurface
import co.znxdnd.echotalk.data.experience.ExperienceCoordinator
import co.znxdnd.echotalk.data.experience.RoomActivityState
import co.znxdnd.echotalk.data.experience.RoomTopicManager
import co.znxdnd.echotalk.data.experience.SocialActivityAnalyzer
import co.znxdnd.echotalk.data.media.MediaPrecacheCoordinator
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.ChatRoom
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.AudioWaveformBar
import co.znxdnd.echotalk.ui.components.DoodleCanvasDialog
import co.znxdnd.echotalk.ui.components.EchoConfirmationSnackbarHost
import co.znxdnd.echotalk.ui.components.InteractiveFilterPill
import co.znxdnd.echotalk.ui.components.InteractiveSemanticButton
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.SemanticActionRole
import co.znxdnd.echotalk.ui.components.PublicGroupChatTimelineView
import co.znxdnd.echotalk.ui.components.SafetyReportDialog
import co.znxdnd.echotalk.ui.components.rememberEchoConfirmationController
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.layout.rememberAdaptiveLayoutState
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import co.znxdnd.echotalk.weather.RoomWeatherLayer
import co.znxdnd.echotalk.audio.SoundEffectManager
import androidx.activity.result.PickVisualMediaRequest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.znxdnd.echotalk.data.media.MediaBatchSender
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.media.MediaStagingPresentation
import co.znxdnd.echotalk.data.media.rememberMediaImportCoordinator
import co.znxdnd.echotalk.ui.components.MediaLightboxDialog
import co.znxdnd.echotalk.ui.components.collections.AddToCollectionSheet
import co.znxdnd.echotalk.ui.components.media.InlineMediaStagingStrip
import co.znxdnd.echotalk.ui.components.media.MediaStagingOverlayHost
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.identity.CompanionIdentity
import co.znxdnd.echotalk.companion.model.CompanionAppEvent
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabChatDialog
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabCompanionCard
import co.znxdnd.echotalk.companion.ruby.RubyPrefsStore
import co.znxdnd.echotalk.companion.weather.CompanionCue
import co.znxdnd.echotalk.companion.weather.LivingCompanionCueAdapter
import co.znxdnd.echotalk.premium.LimitReachedDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomsScreen(
    repository: EchoTalkRepository,
    onOpenDoodle: () -> Unit = {},
    onOpenSafetyCenter: (() -> Unit)? = null,
    onOpenPremium: (() -> Unit)? = null,
    aidenOverlayVisible: Boolean = false
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val rooms by repository.rooms.collectAsState()
    val currentUser by repository.currentUser.collectAsState()
    val users by repository.users.collectAsState()
    val settings by repository.settings.collectAsState()
    val activeRoomId by repository.activeRoomId.collectAsState()
    val isHydratingRemote by repository.isHydratingRemote.collectAsState()
    val experienceCoordinator = remember(context) { ExperienceCoordinator.getInstance(context) }
    val personalizationManager = remember(context) { PersonalizationManager.getInstance(context) }
    val personalizationConfig by personalizationManager.config.collectAsState()
    val cooldowns by experienceCoordinator.personalizationRepository.cooldowns.collectAsState()
    val confirmationController = rememberEchoConfirmationController()
    val roomScope = rememberCoroutineScope()

    var showAdminPanel by remember { mutableStateOf(false) }
    var showMembersDrawer by remember { mutableStateOf(false) }
    var showRoomDoodleDialog by remember { mutableStateOf(false) }
    var showRoomOverflowMenu by remember(activeRoomId) { mutableStateOf(false) }
    var showSaveRoomCollectionSheet by remember(activeRoomId) { mutableStateOf(false) }
    var showRoomMemberPickerMode by remember(activeRoomId) { mutableStateOf<String?>(null) } // "report" | "block"
    var selectedMemberForAction by remember(activeRoomId) { mutableStateOf<String?>(null) }
    var reportRoomParticipantName by remember(activeRoomId) { mutableStateOf<String?>(null) }
    var blockRoomParticipantName by remember(activeRoomId) { mutableStateOf<String?>(null) }
    var activeRoomMediaLightbox by remember(activeRoomId) { mutableStateOf<ChatMessage?>(null) }
    var reportRoomMessageTarget by remember(activeRoomId) { mutableStateOf<ChatMessage?>(null) }

    val roomMediaConfig = remember {
        MediaImportConfig(maxItems = 10, allowVideo = true, allowViewOnce = false, allowInlineStripMinimize = true)
    }
    val roomMediaCoordinator = rememberMediaImportCoordinator(config = roomMediaConfig)
    val roomMediaState by roomMediaCoordinator.state.collectAsStateWithLifecycle()
    val roomGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            EchoHapticManager.getInstance(context).performPixelClick(view)
            roomMediaCoordinator.enqueueUris(uris, MediaStagingPresentation.SHEET)
        }
    }
    LaunchedEffect(activeRoomId) {
        roomMediaCoordinator.clearAll()
    }
    val precacheCoordinator = remember(context) { MediaPrecacheCoordinator.getInstance(context) }
    LaunchedEffect(rooms) {
        val urls = rooms.flatMap { room ->
            room.messages.takeLast(12).mapNotNull { it.mediaUrl }
        }
        precacheCoordinator.precacheUrls(urls)
    }
    var showRoomChessDialog by remember { mutableStateOf(false) }
    var isCreatingRoomChess by remember { mutableStateOf(false) }
    var roomChessError by remember { mutableStateOf<String?>(null) }
    var messageText by remember(activeRoomId) {
        mutableStateOf(
            activeRoomId?.let { personalizationManager.getRoomDraft(it) } ?: ""
        )
    }
    var reactionLimitDialogBounds by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val companionController = remember(context) { LivingCompanionController.getInstance(context) }
    var showVipPasscodeDialog by remember { mutableStateOf(false) }
    var vipPasscodeInput by remember { mutableStateOf("") }
    var vipPasscodeError by remember { mutableStateOf("") }
    val isRoleGatewayUnlocked by repository.isRoleGatewayUnlocked.collectAsState()
    val isUserAdminOrOwner = isRoleGatewayUnlocked && (currentUser.role == "owner" || currentUser.role == "admin")
    var vipUnlocked by remember(isUserAdminOrOwner) { mutableStateOf(isUserAdminOrOwner) }
    val visibleRooms = remember(rooms) { rooms.filterNot { it.type == "voice" } }
    var selectedCategory by remember {
        mutableStateOf(
            if (personalizationConfig.personalizationEnabled &&
                personalizationConfig.lastRoomCategory != "🎙️ Audio Rooms"
            ) personalizationConfig.lastRoomCategory
            else "All Spaces"
        )
    }

    val activeRoom = visibleRooms.find { it.id == activeRoomId }
    var showRubyChat by remember { mutableStateOf(false) }
    val rubyState = remember(showRubyChat) { RubyPrefsStore.load(context) }

    LaunchedEffect(activeRoom?.id) {
        activeRoom?.let { companionController.onAppEvent(CompanionAppEvent.RoomJoined(it.name)) }
    }

    BackHandler(enabled = roomMediaState.presentation != MediaStagingPresentation.HIDDEN || showRoomDoodleDialog || activeRoom != null) {
        when {
            roomMediaState.presentation == MediaStagingPresentation.FULLSCREEN_STUDIO -> {
                roomMediaCoordinator.setPresentation(MediaStagingPresentation.SHEET)
            }
            roomMediaState.presentation == MediaStagingPresentation.SHEET -> {
                roomMediaCoordinator.setPresentation(MediaStagingPresentation.INLINE_STRIP)
            }
            roomMediaState.presentation == MediaStagingPresentation.INLINE_STRIP -> {
                roomMediaCoordinator.clearAll()
            }
            showRoomDoodleDialog -> showRoomDoodleDialog = false
            else -> {
                repository.setActiveRoom(null)
                showAdminPanel = false
                showMembersDrawer = false
            }
        }
    }

    val adaptiveLayout = rememberAdaptiveLayoutState()
    val savedRoomsScroll = remember { repository.getScrollPosition("tab:rooms") }
    val roomsListState = rememberLazyListState(
        initialFirstVisibleItemIndex = savedRoomsScroll.first,
        initialFirstVisibleItemScrollOffset = savedRoomsScroll.second
    )
    LaunchedEffect(Unit) {
        repository.scrollToTopEvents.collect { tabId ->
            if (tabId == NavTab.ROOMS.id) {
                roomsListState.animateScrollToItem(0)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            repository.saveScrollPosition(
                "tab:rooms",
                roomsListState.firstVisibleItemIndex,
                roomsListState.firstVisibleItemScrollOffset
            )
        }
    }

    LaunchedEffect(roomsListState.firstVisibleItemIndex, roomsListState.firstVisibleItemScrollOffset) {
        repository.saveScrollPosition(
            "tab:rooms",
            roomsListState.firstVisibleItemIndex,
            roomsListState.firstVisibleItemScrollOffset
        )
    }

    LaunchedEffect(activeRoomId) {
        activeRoomId?.let { id ->
            val savedDraft = personalizationManager.getRoomDraft(id)
            if (savedDraft.isNotBlank()) {
                confirmationController.show("Draft restored.")
            }
        }
    }

    val isAuroraPulse = ThemeManager.colors.isAuroraPulse

    Box(modifier = Modifier.fillMaxSize()) {
    // -------------------------------------------------------------
    // FULL-SCREEN ROOM VIEW (Dedicated 100% immersive mode)
    // -------------------------------------------------------------
    if (activeRoom != null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .echoScreenBackground()
        ) {
            // Slim borderless Room Header Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.CYAN) else Color.Transparent)
                    .registerPhysicsSurface(
                        surfaceId = "room_header_bar_surface",
                        material = SurfaceMaterial.WALKABLE_BAR,
                        shape = SurfaceShape.RECTANGLE
                    )
                    .registerInteractiveElement(
                        elementId = "room_header_bar_surface",
                        isInteractive = true,
                        isGrabbable = true,
                        isSittable = true,
                        anchors = listOf(
                            InteractionAnchor("room_header_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                            InteractionAnchor("room_header_hang", AnchorRole.HANG_EDGE, 0.2f, 1f),
                            InteractionAnchor("room_header_peek", AnchorRole.PEEK_CORNER, 0.88f, 1f)
                        ),
                        responseType = InteractiveResponseType.PEEK_EDGE,
                        isSafeForAutonomousPlay = true
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (adaptiveLayout.isShortAndNarrow) 4.dp else 8.dp,
                            vertical = if (adaptiveLayout.isShortAndNarrow) 2.dp else 4.dp
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (adaptiveLayout.isShortAndNarrow) 4.dp else 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = {
                                repository.setActiveRoom(null)
                                showAdminPanel = false
                                showMembersDrawer = false
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Rooms",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = activeRoom.name,
                                    fontSize = if (adaptiveLayout.isShortAndNarrow) 13.5.sp else 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                if (activeRoom.isSpecial) {
                                    Text(
                                        text = "VIP 48H",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFBBF24),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0x33FBBF24))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                if (activeRoom.locked) {
                                    Icon(Icons.Default.Lock, contentDescription = "Locked", tint = Color(0xFFFBBF24), modifier = Modifier.size(13.dp))
                                }
                            }
                            Text(
                                text = "${activeRoom.participants.size} inside • ${if (activeRoom.isOpen) "Open" else "Closed"}",
                                fontSize = if (adaptiveLayout.isShortAndNarrow) 9.5.sp else 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Top Controls: Open Chess, Members Drawer & Admin Button
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (adaptiveLayout.isShortAndNarrow) 4.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    roomChessError = null
                                    showRoomChessDialog = true
                                }
                                .testTag("room_open_chess_button"),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text("♟️", fontSize = 11.sp)
                                Text(
                                    text = "Chess",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val next = !showMembersDrawer
                                    showMembersDrawer = next
                                    if (next) {
                                        SoundEffectManager.getInstance(context).playOpenDrawer()
                                    }
                                },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(13.dp))
                                Text(text = "${activeRoom.participants.size}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isUserAdminOrOwner) {
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showAdminPanel = !showAdminPanel },
                                color = if (showAdminPanel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = "Admin",
                                        tint = if (showAdminPanel) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Admin",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (showAdminPanel) Color.White else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showRoomOverflowMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("room_header_overflow_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Room options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showRoomOverflowMenu,
                                onDismissRequest = { showRoomOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Save to collection") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.BookmarkBorder,
                                            contentDescription = "Save room to collection"
                                        )
                                    },
                                    onClick = {
                                        showRoomOverflowMenu = false
                                        showSaveRoomCollectionSheet = true
                                    },
                                    modifier = Modifier.testTag("room_header_bookmark_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Report") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Flag,
                                            contentDescription = "Report room or member",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showRoomOverflowMenu = false
                                        val otherParticipants = activeRoom.participants.filter {
                                            !it.equals(currentUser.name, ignoreCase = true)
                                        }
                                        if (otherParticipants.size == 1) {
                                            reportRoomParticipantName = otherParticipants.first()
                                        } else {
                                            showRoomMemberPickerMode = "report"
                                        }
                                    },
                                    modifier = Modifier.testTag("room_header_report_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Block member") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Block,
                                            contentDescription = "Block member",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showRoomOverflowMenu = false
                                        val otherParticipants = activeRoom.participants.filter {
                                            !it.equals(currentUser.name, ignoreCase = true)
                                        }
                                        if (otherParticipants.size == 1) {
                                            blockRoomParticipantName = otherParticipants.first()
                                        } else {
                                            showRoomMemberPickerMode = "block"
                                        }
                                    },
                                    modifier = Modifier.testTag("room_header_block_item")
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f), thickness = 0.5.dp)
            }

            // Collapsible Admin Panel
            AnimatedVisibility(visible = showAdminPanel && isUserAdminOrOwner) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerHigh),
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Administrator Deck: ${activeRoom.name}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Enforcing app_logic rules",
                                fontSize = 10.sp,
                                color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.Gray
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Lock / Unlock Button (Only special room can be locked!)
                            InteractiveSemanticButton(
                                onClick = {
                                    if (activeRoom.locked) repository.unlockRoom(activeRoom.id)
                                    else repository.lockRoom(activeRoom.id)
                                },
                                enabled = activeRoom.isSpecial,
                                role = if (activeRoom.locked) SemanticActionRole.CONFIRM_BLUE else SemanticActionRole.NEUTRAL,
                                text = if (activeRoom.locked) "Unlock Room" else "Lock Room",
                                icon = if (activeRoom.locked) Icons.Default.LockOpen else Icons.Default.Lock,
                                fontSize = 11.sp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            )

                            // Open / Close Room
                            InteractiveSemanticButton(
                                onClick = {
                                    if (activeRoom.isOpen) {
                                        repository.closeRoom(activeRoom.id)
                                        roomScope.launch {
                                            co.znxdnd.echotalk.ui.components.showUndo(
                                                hostState = confirmationController.hostState,
                                                message = "${activeRoom.name} closed.",
                                                onUndo = { repository.openRoom(activeRoom.id) }
                                            )
                                        }
                                    } else {
                                        repository.openRoom(activeRoom.id)
                                    }
                                },
                                role = if (activeRoom.isOpen) SemanticActionRole.CONFIRM_BLUE else SemanticActionRole.NEUTRAL,
                                text = if (activeRoom.isOpen) "Close Room" else "Open Room",
                                fontSize = 11.sp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            )

                            // Cleanup Messages (Destructive Action)
                            InteractiveSemanticButton(
                                onClick = { repository.cleanupRoomMessages(activeRoom.id) },
                                role = SemanticActionRole.DESTRUCTIVE_RED,
                                text = "Cleanup",
                                icon = Icons.Default.Delete,
                                fontSize = 11.sp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            )

                            // Admin Reaction Policy Controls
                            var showReactionPolicyDialog by remember(activeRoom.id) { mutableStateOf(false) }
                            InteractiveSemanticButton(
                                onClick = { showReactionPolicyDialog = true },
                                role = SemanticActionRole.NEUTRAL,
                                text = if (activeRoom.reactionsEnabled) "Reactions: On" else "Reactions: Off",
                                fontSize = 11.sp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            )
                            if (showReactionPolicyDialog) {
                                var policyEnabled by remember(activeRoom.id) { mutableStateOf(activeRoom.reactionsEnabled) }
                                var allowedSet by remember(activeRoom.id) {
                                    mutableStateOf(activeRoom.allowedReactionEmojis?.toSet() ?: emptySet())
                                }
                                val choices = remember {
                                    co.znxdnd.echotalk.data.chat.EmojiCatalog.defaultQuickReactions
                                }
                                AlertDialog(
                                    onDismissRequest = { showReactionPolicyDialog = false },
                                    title = { Text("Reaction settings") },
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Allow reactions", style = MaterialTheme.typography.bodyMedium)
                                                Switch(
                                                    checked = policyEnabled,
                                                    onCheckedChange = { policyEnabled = it },
                                                    modifier = Modifier.testTag("room_reactions_enabled_switch")
                                                )
                                            }
                                            if (policyEnabled) {
                                                Text(
                                                    text = if (allowedSet.isEmpty()) "All emoji allowed (tap to restrict):"
                                                    else "Allowed emoji (${allowedSet.size} selected):",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    choices.forEach { emoji ->
                                                        val picked = allowedSet.contains(emoji)
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = if (picked) MaterialTheme.colorScheme.primaryContainer
                                                            else MaterialTheme.colorScheme.surfaceVariant,
                                                            modifier = Modifier
                                                                .minimumInteractiveComponentSize()
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .clickable {
                                                                    allowedSet = if (picked) allowedSet - emoji else allowedSet + emoji
                                                                }
                                                        ) {
                                                            Box(
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Text(emoji, fontSize = 18.sp)
                                                            }
                                                        }
                                                    }
                                                }
                                                if (allowedSet.isNotEmpty()) {
                                                    TextButton(onClick = { allowedSet = emptySet() }) {
                                                        Text("Allow all emoji")
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(
                                            onClick = {
                                                repository.updateRoomReactionPolicy(
                                                    roomId = activeRoom.id,
                                                    reactionsEnabled = policyEnabled,
                                                    allowedEmojis = allowedSet.takeIf { it.isNotEmpty() }?.toList()
                                                )
                                                showReactionPolicyDialog = false
                                            },
                                            modifier = Modifier.testTag("room_reactions_policy_save")
                                        ) { Text("Save") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showReactionPolicyDialog = false }) { Text("Cancel") }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Members Drawer
            AnimatedVisibility(visible = showMembersDrawer) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Active Room Participants (${activeRoom.participants.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activeRoom.participants.forEach { person ->
                                val isSelf = person.equals(currentUser.name, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .then(
                                            if (!isSelf) {
                                                Modifier.clickable { selectedMemberForAction = person }
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    shape = RoundedCornerShape(10.dp),
                                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHighest)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(text = person, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                        if (isUserAdminOrOwner && !isSelf) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Kick $person",
                                                tint = Color(0xFFFB7185),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(16.dp)
                                                    .clickable {
                                                        EchoHapticManager.getInstance(context).performPixelClick(view)
                                                        repository.kickUserFromRoom(activeRoom.id, person)
                                                    }
                                                    .testTag("room_kick_member_$person")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Slim Single-Line Room Status Strips
            if (activeRoom.locked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x22FBBF24))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(13.dp))
                    Text(
                        text = "Room Locked • Messaging paused by admin",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFFBBF24),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            if (!activeRoom.isOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x22FB7185))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(13.dp))
                    Text(
                        text = "Room Closed • Closed by administrator",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFFB7185),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            // DEDICATED PUBLIC GROUP CHAT TIMELINE (MAIN ROOM, ENGLISH PRACTICE, VIP, ETC.)
            val roomScrollKey = "room:${activeRoom.id}"
                val savedRoomScroll = remember(roomScrollKey) { repository.getScrollPosition(roomScrollKey) }
                val lastReadId = remember(roomScrollKey) { repository.getLastReadMessageId(roomScrollKey) }
                val initialRoomMsgIds = remember(activeRoom.id) { activeRoom.messages.map { it.id }.toSet() }
                RoomWeatherLayer(
                    roomId = activeRoom.id,
                    latestMessageId = activeRoom.messages.lastOrNull()?.id,
                    latestMessageText = activeRoom.messages.lastOrNull()?.text,
                    initialMessageIds = initialRoomMsgIds,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                PublicGroupChatTimelineView(
                    messages = activeRoom.messages,
                    currentUserName = currentUser.name,
                    messageText = messageText,
                    onReportMessage = { msg -> reportRoomMessageTarget = msg },
                    onMessageTextChange = { updated ->
                        messageText = updated
                        personalizationManager.saveRoomDraft(activeRoom.id, updated)
                        precacheCoordinator.syncRoomDraft(activeRoom.id, updated)
                    },
                    onSendMessage = { replyTo ->
                        if (roomMediaState.hasAnyItems) {
                            if (!roomMediaState.isSendingBatch) {
                                val draftFallback = messageText
                                roomScope.launch {
                                    val res = MediaBatchSender.sendStagedBatch(
                                        context = context,
                                        coordinator = roomMediaCoordinator,
                                        repository = repository,
                                        sourceKind = "room",
                                        roomId = activeRoom.id,
                                        fallbackCaptionText = draftFallback,
                                        replyTo = replyTo
                                    )
                                    if (res.sentCount > 0) {
                                        EchoHapticManager.getInstance(context).performMessageSent(view)
                                        SoundEffectManager.getInstance(context).playSendMessage()
                                        if (res.failedCount == 0) {
                                            messageText = ""
                                            personalizationManager.saveRoomDraft(activeRoom.id, "")
                                        }
                                    }
                                    if (!res.firstError.isNullOrBlank()) {
                                        confirmationController.show(res.firstError)
                                    }
                                }
                            }
                        } else {
                            val trimmed = messageText.trim()
                            if (trimmed.isNotEmpty() && !repository.isDuplicateSubmission(roomScrollKey, trimmed)) {
                                val sent = repository.sendRoomMessage(
                                    roomId = activeRoom.id,
                                    text = trimmed,
                                    replyToId = replyTo?.id,
                                    replyToSender = replyTo?.sender,
                                    replyToText = replyTo?.text
                                )
                                if (sent) {
                                    EchoHapticManager.getInstance(context).performMessageSent(view)
                                    SoundEffectManager.getInstance(context).playSendMessage()
                                    messageText = ""
                                    personalizationManager.saveRoomDraft(activeRoom.id, "")
                                } else {
                                    val failed = repository.recordFailedRoomMessage(
                                        roomId = activeRoom.id,
                                        text = trimmed,
                                        replyToId = replyTo?.id,
                                        replyToSender = replyTo?.sender,
                                        replyToText = replyTo?.text
                                    )
                                    messageText = ""
                                    personalizationManager.saveRoomDraft(activeRoom.id, "")
                                    EchoHapticManager.getInstance(context).performAlertReceived(view)
                                    confirmationController.show(
                                        message = "Something went wrong. Try again.",
                                        actionLabel = if (failed != null) "Retry" else null,
                                        onAction = if (failed != null) {
                                            {
                                                val ok = repository.retryFailedRoomMessage(activeRoom.id, failed.id)
                                                if (!ok) {
                                                    EchoHapticManager.getInstance(context).performAlertReceived(view)
                                                    confirmationController.show("Retry failed.")
                                                } else {
                                                    EchoHapticManager.getInstance(context).performMessageSent(view)
                                                    SoundEffectManager.getInstance(context).playSendMessage()
                                                }
                                            }
                                        } else null
                                    )
                                }
                            }
                        }
                    },
                    onReactMessage = { msg, emoji ->
                        val alreadyReacted = msg.userReactions[emoji]?.contains(currentUser.name) == true
                        if (!alreadyReacted && !repository.canAddReactionEmoji(msg, emoji)) {
                            reactionLimitDialogBounds = repository.currentReactionLimit() to repository.premiumReactionLimit()
                        } else {
                            val ok = repository.toggleRoomMessageReaction(activeRoom.id, msg.id, emoji, currentUser.name)
                            EchoHapticManager.getInstance(context).performPixelClick(view)
                            if (ok && !alreadyReacted) {
                                confirmationController.show("Reaction added.")
                            }
                        }
                    },
                    onDeleteMessage = { msg ->
                        val idx = activeRoom.messages.indexOfFirst { it.id == msg.id }.coerceAtLeast(0)
                        repository.deleteRoomMessage(activeRoom.id, msg.id)
                        EchoHapticManager.getInstance(context).performTelegramMediaDelete(view)
                        confirmationController.show(
                            message = "Message deleted.",
                            actionLabel = "Undo",
                            onAction = {
                                repository.restoreRoomMessage(activeRoom.id, msg, idx)
                            }
                        )
                    },
                    isLocked = activeRoom.locked || !activeRoom.isOpen,
                    roomKey = roomScrollKey,
                    initialScrollIndex = savedRoomScroll.first,
                    initialScrollOffset = savedRoomScroll.second,
                    onScrollPositionChanged = { idx, off ->
                        repository.saveScrollPosition(roomScrollKey, idx, off)
                    },
                    lastReadMessageId = lastReadId,
                    onMarkRead = { lastId ->
                        repository.markConversationRead(roomScrollKey, lastId)
                    },
                    onCopySuccess = {
                        confirmationController.show("Message copied.")
                    },
                    onRetryFailed = { failedMsg ->
                        roomScope.launch {
                            val (ok, err) = repository.retryFailedRoomMessageWithUpload(context, activeRoom.id, failedMsg.id)
                            if (!ok) {
                                confirmationController.show(err ?: "Something went wrong. Try again.")
                            }
                        }
                    },
                    onOpenDoodle = {
                        showRoomDoodleDialog = true
                        onOpenDoodle()
                    },
                    onOpenGallery = {
                        roomGalleryPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    hasStagedMedia = roomMediaState.hasAnyItems,
                    composerExtraOverlayContent = if (roomMediaState.hasAnyItems) {
                        {
                            InlineMediaStagingStrip(
                                state = roomMediaState,
                                config = roomMediaConfig,
                                onOpenStagingSheet = { roomMediaCoordinator.setPresentation(MediaStagingPresentation.SHEET) },
                                onOpenFullScreenStudio = { idx ->
                                    roomMediaCoordinator.selectIndex(idx)
                                    roomMediaCoordinator.setPresentation(MediaStagingPresentation.FULLSCREEN_STUDIO)
                                },
                                onAddMore = {
                                    roomGalleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onRemoveItem = roomMediaCoordinator::removeItem,
                                onClearAll = roomMediaCoordinator::clearAll
                            )
                        }
                    } else null,
                    onOpenMedia = { mediaMsg -> activeRoomMediaLightbox = mediaMsg },
                    onSaveMoment = { savedMsg ->
                        experienceCoordinator.personalMomentsManager.saveMessageMoment(
                            message = savedMsg,
                            sourceLabel = activeRoom.name,
                            targetRoomId = activeRoom.id
                        )
                        co.znxdnd.echotalk.companion.controller.LivingCompanionController
                            .getInstance(context)
                            .onMomentSavedContext()
                        confirmationController.show("Saved to your Moments.")
                    },
                    messageTextSizeSp = personalizationConfig.messageTextSizeSp,
                    modifier = Modifier.fillMaxSize()
                )
                }

            MediaStagingOverlayHost(
                coordinator = roomMediaCoordinator,
                primaryActionLabel = "Post to Room",
                onAddMore = {
                    roomGalleryPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onPrimarySend = {
                    if (!roomMediaState.isSendingBatch && roomMediaState.hasAnyItems) {
                        val draftFallback = messageText
                        roomScope.launch {
                            val res = MediaBatchSender.sendStagedBatch(
                                context = context,
                                coordinator = roomMediaCoordinator,
                                repository = repository,
                                sourceKind = "room",
                                roomId = activeRoom.id,
                                fallbackCaptionText = draftFallback
                            )
                            if (res.sentCount > 0) {
                                EchoHapticManager.getInstance(context).performMessageSent(view)
                                SoundEffectManager.getInstance(context).playSendMessage()
                                if (res.failedCount == 0) {
                                    messageText = ""
                                    personalizationManager.saveRoomDraft(activeRoom.id, "")
                                }
                            }
                            if (!res.firstError.isNullOrBlank()) {
                                confirmationController.show(res.firstError)
                            }
                        }
                    }
                }
            )

            activeRoomMediaLightbox?.let { lightboxMsg ->
                val url = lightboxMsg.mediaUrl
                val isVideo = MediaImportFormatting.isVideoReference(url)
                if (!url.isNullOrBlank() && !isVideo) {
                    MediaViewer(
                        items = listOf(
                            MediaViewerItem(
                                id = lightboxMsg.id,
                                imageUrl = url,
                                caption = lightboxMsg.text.ifBlank { null },
                                collectionKind = "room",
                                collectionRefId = activeRoom.id
                            )
                        ),
                        onDismiss = { activeRoomMediaLightbox = null },
                        onReport = {
                            reportRoomMessageTarget = lightboxMsg
                            activeRoomMediaLightbox = null
                        }
                    )
                } else {
                    MediaLightboxDialog(
                        message = lightboxMsg,
                        onDismiss = { activeRoomMediaLightbox = null }
                    )
                }
            }

            if (showRoomChessDialog) {
                co.znxdnd.echotalk.ui.components.ChessChallengeComposerDialog(
                    targetTitle = "Post Open Chess Challenge",
                    subtitle = "First room member to accept plays immediately (10m expiry)",
                    isSubmitting = isCreatingRoomChess,
                    errorText = roomChessError,
                    confirmLabel = "Post Open Challenge",
                    onDismiss = { showRoomChessDialog = false },
                    onConfirm = { preset, colorPref ->
                        isCreatingRoomChess = true
                        roomChessError = null
                        roomScope.launch {
                            val onlineRepo = co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance()
                            val onlineReady = co.znxdnd.echotalk.data.remote.SupabaseConfig.isConfigured &&
                                !repository.isPreSignInPreviewSession.value &&
                                !repository.isOffline.value &&
                                onlineRepo.currentUserId() != null
                            if (!onlineReady) {
                                isCreatingRoomChess = false
                                roomChessError = "Sign in while online to post a live room challenge."
                                return@launch
                            }
                            val res = onlineRepo.createChallenge(
                                kind = "open_room",
                                roomId = activeRoom.id,
                                baseSeconds = preset.baseSeconds,
                                incSeconds = preset.incrementSeconds,
                                colorPref = colorPref
                            )
                            res.onSuccess { ch ->
                                repository.sendRoomMessage(
                                    roomId = activeRoom.id,
                                    text = "♟️ Open Chess Challenge • ${preset.label} • Tap Accept to play! [echotalk:chess_open:${ch.id}|${preset.label}]"
                                )
                                isCreatingRoomChess = false
                                showRoomChessDialog = false
                                confirmationController.show("Open Chess Challenge posted!")
                            }.onFailure { err ->
                                isCreatingRoomChess = false
                                roomChessError = err.message ?: "Unable to post open challenge"
                            }
                        }
                    }
                )
            }
        }
    } else {
        // -------------------------------------------------------------
        // ROOMS LIST VIEW (Clean text lounges & VIP space)
        // -------------------------------------------------------------
        val filteredRooms = when (selectedCategory) {
            "💬 Text Lounges" -> visibleRooms.filter { it.type == "text" && !it.isSpecial }
            "👑 VIP Lounge" -> visibleRooms.filter { it.isSpecial }
            else -> visibleRooms
        }
        val rankedRoomCandidates = remember(filteredRooms, personalizationConfig, cooldowns) {
            experienceCoordinator.roomRecommendationRepository.getRankedRooms(
                rooms = filteredRooms,
                config = personalizationConfig,
                cooldownUntilMap = cooldowns
            )
        }
        val orderedRooms = remember(rankedRoomCandidates) { rankedRoomCandidates.map { it.item } }
        val roomMetadataMap = remember(visibleRooms) {
            experienceCoordinator.roomRecommendationRepository.getMetadataMap(visibleRooms)
        }
        val recentRoomToResume = remember(visibleRooms, personalizationConfig) {
            if (!personalizationConfig.personalizationEnabled) null
            else personalizationConfig.recentRoomIds.firstOrNull()?.let { recentId ->
                visibleRooms.firstOrNull { it.id == recentId && it.isOpen && !it.locked }
            }
        }

        val floatingBottomClearance = LocalFloatingBottomBarClearance.current

        PullToRefreshBox(
            isRefreshing = isHydratingRemote,
            onRefresh = {
                EchoHapticManager.getInstance(context).performPixelClick(view)
                repository.hydrateFromSupabase()
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("rooms_pull_to_refresh"),
            contentAlignment = Alignment.TopCenter
        ) {
        LazyColumn(
            state = roomsListState,
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .padding(horizontal = adaptiveLayout.contentPadding),
            contentPadding = PaddingValues(top = 6.dp, bottom = floatingBottomClearance + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "rooms_header", contentType = "rooms_header") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(
                        alpha = co.znxdnd.echotalk.ui.screens.profile.ProfileBlurSpecs.COMPACT_BAR_SURFACE_ALPHA
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("rooms_glass_header")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rooms",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${visibleRooms.size} Spaces",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

                item(key = "rooms_categories_row", contentType = "filter_pills") {
                    val categories = remember { listOf("All Spaces", "💬 Text Lounges", "👑 VIP Lounge") }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(categories, key = { it }, contentType = { "room_category_pill" }) { cat ->
                        InteractiveFilterPill(
                            label = cat,
                            isSelected = selectedCategory == cat,
                            onSelect = {
                                selectedCategory = cat
                                personalizationManager.setLastRoomCategory(cat)
                            }
                        )
                    }
                }
            }

            item(key = "ruby_rooms_card", contentType = "ruby_card") {
                RubyCrossTabCompanionCard(
                    tabId = "rooms",
                    rubyVisitsEnabled = rubyState.settings.rubyVisitsChats,
                    aidenOverlayVisible = aidenOverlayVisible,
                    onOpenRubyChat = { showRubyChat = true }
                )
            }

            if (recentRoomToResume != null && selectedCategory == "All Spaces") {
                item(key = "rooms_continue_pill", contentType = "rooms_continue_pill") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                experienceCoordinator.feedbackManager.onRoomVisited(recentRoomToResume.id)
                                repository.setActiveRoom(recentRoomToResume.id)
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
                        tonalElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = "Continue",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Jump back into ${recentRoomToResume.name}",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = SocialActivityAnalyzer.buildChapterHint(recentRoomToResume),
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "Resume",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Sleek room cards with theme-aware interaction styling
            itemsIndexed(
                orderedRooms,
                key = { _, room -> room.id },
                contentType = { _, room -> room.type }
            ) { index, room ->
                val cardTint = when (index % 4) {
                    0 -> AuroraGlassTint.CYAN
                    1 -> AuroraGlassTint.BLUE
                    2 -> AuroraGlassTint.VIOLET
                    else -> AuroraGlassTint.PINK
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .viewportFadeIn(staggerIndex = index % 6, key = room.id)
                        .registerPhysicsSurface(
                            surfaceId = "room_card_${room.id}",
                            material = SurfaceMaterial.INTERACTIVE_CARD,
                            shape = SurfaceShape.RECTANGLE
                        )
                        .registerInteractiveElement(
                            elementId = "room_card_${room.id}",
                            isInteractive = true,
                            isGrabbable = true,
                            isPullable = true,
                            isSittable = true,
                            anchors = listOf(
                                InteractionAnchor("room_card_${room.id}_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                                InteractionAnchor("room_card_${room.id}_hang", AnchorRole.HANG_EDGE, 0.14f, 0f),
                                InteractionAnchor("room_card_${room.id}_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                            ),
                            responseType = InteractiveResponseType.ELASTIC_NUDGE,
                            isSafeForAutonomousPlay = true
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .clickable {
                            if (room.id == "r-special" && !vipUnlocked && !isUserAdminOrOwner) {
                                showVipPasscodeDialog = true
                            } else {
                                personalizationManager.recordRoomVisit(room.id)
                                repository.setActiveRoom(room.id)
                            }
                        },
                    shape = RoundedCornerShape(24.dp),
                    color = echoAdaptiveSurfaceColor(cardTint, MaterialTheme.colorScheme.surfaceContainerHigh),
                    tonalElevation = if (isAuroraPulse) 0.dp else 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            // Icon Box
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (room.isSpecial) Color(0x33FBBF24)
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (room.isSpecial) "👑" else "💬",
                                    fontSize = 22.sp
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                val roomMeta = roomMetadataMap[room.id] ?: RoomTopicManager.buildMetadata(room)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = room.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (room.isSpecial) {
                                        Text(
                                            text = "Special 2-Day",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFBBF24),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0x33FBBF24))
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    } else {
                                        val activityBg = when (roomMeta.activityState) {
                                            RoomActivityState.LIVELY -> Color(0x2810B981)
                                            RoomActivityState.ACTIVE -> Color(0x2438BDF8)
                                            RoomActivityState.QUIET -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                        val activityInk = when (roomMeta.activityState) {
                                            RoomActivityState.LIVELY -> Color(0xFF10B981)
                                            RoomActivityState.ACTIVE -> MaterialTheme.colorScheme.primary
                                            RoomActivityState.QUIET -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Text(
                                            text = roomMeta.activityState.displayLabel,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = activityInk,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(activityBg)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = room.subtitle,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Text(
                                    text = "${roomMeta.chapterHint} • ${room.description}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Join Room",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (orderedRooms.isEmpty()) {
                item(key = "rooms_empty_state", contentType = "rooms_empty_state") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp)
                            .testTag("rooms_empty_state"),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forum,
                                contentDescription = "No rooms found",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No rooms in \"$selectedCategory\"",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Switch back to All Spaces or refresh to check for active rooms.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                if (selectedCategory != "All Spaces") {
                                    Button(
                                        onClick = {
                                            EchoHapticManager.getInstance(context).performPixelClick(view)
                                            selectedCategory = "All Spaces"
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("rooms_empty_show_all_button")
                                    ) {
                                        Text("Show All Spaces")
                                    }
                                }
                                FilledTonalButton(
                                    onClick = {
                                        EchoHapticManager.getInstance(context).performPixelClick(view)
                                        repository.hydrateFromSupabase()
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("rooms_empty_refresh_button")
                                ) {
                                    Text("Refresh")
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    // Modal for VIP Lounge access (strictly enforces server-verified admin/owner role)
    if (showVipPasscodeDialog) {
        Dialog(onDismissRequest = { showVipPasscodeDialog = false }) {
            Surface(
                modifier = Modifier
                    .width(310.dp)
                    .wrapContentHeight(),
                shape = RoundedCornerShape(24.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
                border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG) else null,
                tonalElevation = if (isAuroraPulse) 0.dp else 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "VIP Lounge Access",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Locked VIP rooms require an authenticated session with server-verified admin or owner permissions.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (vipPasscodeError.isNotEmpty()) {
                        Text(text = vipPasscodeError, fontSize = 11.sp, color = Color(0xFFFB7185))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { showVipPasscodeDialog = false },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                roomScope.launch {
                                    val result = repository.verifyAndUnlockRoleGateway()
                                    if (result.isSuccess) {
                                        vipUnlocked = true
                                        showVipPasscodeDialog = false
                                        vipPasscodeInput = ""
                                        vipPasscodeError = ""
                                        personalizationManager.recordRoomVisit("r-special")
                                        repository.setActiveRoom("r-special")
                                    } else {
                                        vipPasscodeError = result.exceptionOrNull()?.message
                                            ?: "Server-verified admin or owner role required."
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("vip_verify_access_button")
                        ) {
                            Text("Verify Access")
                        }
                    }
                }
            }
        }
    }

    if (showRoomDoodleDialog && activeRoom != null) {
        DoodleCanvasDialog(
            recipientName = activeRoom.name,
            onDismiss = { showRoomDoodleDialog = false },
            onSendDoodle = { viewOnce, strokeCount ->
                val ok = repository.sendRoomMessage(
                    roomId = activeRoom.id,
                    text = if (viewOnce) "View-Once Doodle ($strokeCount strokes)" else "Doodle Artwork ($strokeCount strokes)",
                    isDoodle = true,
                    isViewOnce = viewOnce
                )
                showRoomDoodleDialog = false
                if (ok) {
                    EchoHapticManager.getInstance(context).performMessageSent(view)
                    SoundEffectManager.getInstance(context).playSendMessage()
                    confirmationController.show("Doodle shared in ${activeRoom.name}!")
                } else {
                    confirmationController.show("Could not send doodle right now.")
                }
            },
            onSendRenderedDoodle = { viewOnce, strokeCount, renderedPath ->
                if (!renderedPath.isNullOrBlank()) {
                    roomScope.launch {
                        val caption = if (viewOnce) "View-Once Doodle ($strokeCount strokes)" else "Doodle Artwork ($strokeCount strokes)"
                        val intake = repository.uploadChatImageWithSafetyIntake(
                            context = context,
                            localPathOrUri = renderedPath,
                            sourceKind = "room",
                            roomId = activeRoom.id,
                            isDoodle = true
                        )
                        showRoomDoodleDialog = false
                        intake.onSuccess { res ->
                            if (res.blocked) {
                                EchoHapticManager.getInstance(context).performAlertReceived(view)
                                confirmationController.show(res.message ?: "Delivery blocked due to safety policy.")
                            } else {
                                val ok = repository.sendRoomMessage(
                                    roomId = activeRoom.id,
                                    text = caption,
                                    isDoodle = true,
                                    mediaUrl = res.mediaUrl ?: renderedPath,
                                    isViewOnce = viewOnce,
                                    safetyCaseId = res.caseId,
                                    safetyBlurred = res.blurred
                                )
                                if (ok) {
                                    EchoHapticManager.getInstance(context).performMessageSent(view)
                                    SoundEffectManager.getInstance(context).playSendMessage()
                                    confirmationController.show("Doodle shared in ${activeRoom.name}!")
                                } else {
                                    repository.recordFailedRoomMessage(
                                        roomId = activeRoom.id,
                                        text = caption,
                                        isDoodle = true,
                                        mediaUrl = renderedPath,
                                        isViewOnce = viewOnce
                                    )
                                    confirmationController.show("Could not send doodle right now.")
                                }
                            }
                        }.onFailure { err ->
                            repository.recordFailedRoomMessage(
                                roomId = activeRoom.id,
                                text = caption,
                                isDoodle = true,
                                mediaUrl = renderedPath,
                                isViewOnce = viewOnce
                            )
                            confirmationController.show(err.message ?: "Could not upload doodle.")
                        }
                    }
                } else {
                    val ok = repository.sendRoomMessage(
                        roomId = activeRoom.id,
                        text = if (viewOnce) "View-Once Doodle ($strokeCount strokes)" else "Doodle Artwork ($strokeCount strokes)",
                        isDoodle = true,
                        mediaUrl = renderedPath,
                        isViewOnce = viewOnce
                    )
                    showRoomDoodleDialog = false
                    if (ok) {
                        EchoHapticManager.getInstance(context).performMessageSent(view)
                        SoundEffectManager.getInstance(context).playSendMessage()
                        confirmationController.show("Doodle shared in ${activeRoom.name}!")
                    } else {
                        confirmationController.show("Could not send doodle right now.")
                    }
                }
            }
        )
    }

    val reportTarget = reportRoomMessageTarget
    if (reportTarget != null && activeRoom != null) {
        val target = reportTarget
        var isSubmittingReport by remember(target.id) { mutableStateOf(false) }
        var reportError by remember(target.id) { mutableStateOf<String?>(null) }

        SafetyReportDialog(
            title = "Report Room Message",
            subtitle = "This message and up to 5 surrounding messages before and after it will be reviewed by our team.",
            isSubmitting = isSubmittingReport,
            errorMessage = reportError,
            submitButtonTestTag = "room_report_submit_button",
            onDismiss = { reportRoomMessageTarget = null },
            onSubmit = { selectedReasonCode, reportNote ->
                isSubmittingReport = true
                reportError = null
                roomScope.launch {
                    val matchedUid = users.find {
                        it.name.equals(target.sender, ignoreCase = true) ||
                            it.handle.removePrefix("@").equals(target.sender.removePrefix("@"), ignoreCase = true)
                    }?.id
                    val isImg = !target.mediaUrl.isNullOrBlank() &&
                        (target.isDoodle || target.mediaUrl.startsWith("http") || target.mediaUrl.startsWith("/"))
                    val result = repository.submitSafetyVaultReport(
                        subjectUserId = matchedUid,
                        subjectIdentifier = target.sender,
                        reasonCode = selectedReasonCode,
                        itemKind = if (isImg) "image" else "text",
                        itemRef = target.mediaUrl?.takeIf { it.isNotBlank() } ?: target.id,
                        itemText = target.text.ifBlank { reportNote },
                        contextKind = "room",
                        messageId = target.id,
                        roomId = activeRoom.id
                    )
                    isSubmittingReport = false
                    result.onSuccess {
                        reportRoomMessageTarget = null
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

    val memberForAction = selectedMemberForAction
    if (memberForAction != null && activeRoom != null) {
        val person = memberForAction
        val matchedUser = users.find {
            it.name.equals(person, ignoreCase = true) ||
                it.handle.removePrefix("@").equals(person.removePrefix("@"), ignoreCase = true)
        }
        val isBlocked = matchedUser != null && settings.blockedUsers.contains(matchedUser.id)
        AlertDialog(
            onDismissRequest = { selectedMemberForAction = null },
            title = { Text(person, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            selectedMemberForAction = null
                            reportRoomParticipantName = person
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Report $person")
                    }
                    OutlinedButton(
                        onClick = {
                            selectedMemberForAction = null
                            blockRoomParticipantName = person
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBlocked) "Unblock $person" else "Block $person")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { selectedMemberForAction = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }

    val pickerMode = showRoomMemberPickerMode
    if (pickerMode != null && activeRoom != null) {
        val mode = pickerMode
        val candidates = (activeRoom.participants + activeRoom.messages.map { it.sender })
            .distinct()
            .filter { it.isNotBlank() && !it.equals(currentUser.name, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { showRoomMemberPickerMode = null },
            title = {
                Text(
                    text = if (mode == "report") "Choose member to report" else "Choose member to block",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                if (candidates.isEmpty()) {
                    Text(
                        text = "No other members are currently in this room.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidates.forEach { person ->
                            OutlinedButton(
                                onClick = {
                                    showRoomMemberPickerMode = null
                                    if (mode == "report") {
                                        reportRoomParticipantName = person
                                    } else {
                                        blockRoomParticipantName = person
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(person)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showRoomMemberPickerMode = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    val reportParticipant = reportRoomParticipantName
    if (reportParticipant != null && activeRoom != null) {
        val targetName = reportParticipant
        var isSubmittingReport by remember(targetName) { mutableStateOf(false) }
        var reportError by remember(targetName) { mutableStateOf<String?>(null) }

        SafetyReportDialog(
            title = "Report $targetName",
            subtitle = "Select a safety reason to send this report from ${activeRoom.name} to our review team:",
            isSubmitting = isSubmittingReport,
            errorMessage = reportError,
            submitButtonTestTag = "room_member_report_submit_button",
            onDismiss = { reportRoomParticipantName = null },
            onSubmit = { selectedReasonCode, reportNote ->
                isSubmittingReport = true
                reportError = null
                roomScope.launch {
                    val matchedUid = users.find {
                        it.name.equals(targetName, ignoreCase = true) ||
                            it.handle.removePrefix("@").equals(targetName.removePrefix("@"), ignoreCase = true)
                    }?.id
                    val result = repository.submitSafetyVaultReport(
                        subjectUserId = matchedUid,
                        subjectIdentifier = targetName,
                        reasonCode = selectedReasonCode,
                        itemKind = "text",
                        itemRef = "room:${activeRoom.id}:$targetName",
                        itemText = reportNote.ifBlank { "Room report in ${activeRoom.name} on $targetName" },
                        contextKind = "room",
                        roomId = activeRoom.id
                    )
                    isSubmittingReport = false
                    result.onSuccess {
                        reportRoomParticipantName = null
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

    blockRoomParticipantName?.let { targetName ->
        val matchedUser = users.find {
            it.name.equals(targetName, ignoreCase = true) ||
                it.handle.removePrefix("@").equals(targetName.removePrefix("@"), ignoreCase = true)
        }
        val alreadyBlocked = matchedUser != null && settings.blockedUsers.contains(matchedUser.id)
        AlertDialog(
            onDismissRequest = { blockRoomParticipantName = null },
            title = {
                Text(
                    text = if (alreadyBlocked) "Unblock $targetName?" else "Block $targetName?",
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
                        if (matchedUser != null) {
                            if (alreadyBlocked) {
                                repository.unblockUser(matchedUser.id)
                                roomScope.launch {
                                    showUndoWithCommit(
                                        hostState = confirmationController.hostState,
                                        message = "$targetName unblocked.",
                                        onRestore = { repository.blockUser(matchedUser.id) },
                                        onCommit = {}
                                    )
                                }
                            } else {
                                repository.blockUser(matchedUser.id)
                                roomScope.launch {
                                    showUndoWithCommit(
                                        hostState = confirmationController.hostState,
                                        message = "$targetName blocked.",
                                        onRestore = { repository.unblockUser(matchedUser.id) },
                                        onCommit = {}
                                    )
                                }
                            }
                        } else {
                            confirmationController.show("Could not resolve $targetName's profile to block.")
                        }
                        blockRoomParticipantName = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (alreadyBlocked) "Unblock" else "Block")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { blockRoomParticipantName = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }



    if (showSaveRoomCollectionSheet && activeRoom != null) {
        AddToCollectionSheet(
            kind = "room",
            refId = activeRoom.id,
            itemTitle = activeRoom.name,
            onDismiss = { showSaveRoomCollectionSheet = false }
        )
    }

    reactionLimitDialogBounds?.let { (currentLimit, premiumLimit) ->
        LimitReachedDialog(
            currentLimit = currentLimit,
            premiumLimit = premiumLimit,
            onSeePremium = {
                reactionLimitDialogBounds = null
                if (onOpenPremium != null) {
                    onOpenPremium()
                } else {
                    confirmationController.show("Open Settings → Premium to raise reactions to $premiumLimit.")
                }
            },
            onDismiss = { reactionLimitDialogBounds = null }
        )
    }

    val snackbarBottomOffset = if (activeRoom != null) 78.dp else (LocalFloatingBottomBarClearance.current + 10.dp)
    EchoConfirmationSnackbarHost(
        hostState = confirmationController.hostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(
                bottom = snackbarBottomOffset,
                start = 14.dp,
                end = 14.dp
            )
    )
    }

    RubyCrossTabChatDialog(
        visible = showRubyChat,
        onDismiss = { showRubyChat = false },
        onOpenSafetyCenter = onOpenSafetyCenter
    )
}

package co.znxdnd.echotalk.ui.components

import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.ui.components.collections.AddToCollectionSheet
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.components.presence.PresenceChip
import co.znxdnd.echotalk.ui.components.profile.AlbumsSection
import co.znxdnd.echotalk.ui.components.profile.ProfileStoriesShelf
import co.znxdnd.echotalk.ui.components.profile.QuestionCardsSection
import co.znxdnd.echotalk.ui.components.profile.SavedStoryViewer
import co.znxdnd.echotalk.ui.screens.albums.AlbumDetailScreen
import co.znxdnd.echotalk.ui.screens.profile.AvatarFullScreenViewer
import co.znxdnd.echotalk.ui.screens.profile.FriendFactsBar
import co.znxdnd.echotalk.ui.screens.profile.PrivateNoteSheet
import co.znxdnd.echotalk.ui.screens.profile.ProfileAccentGate
import co.znxdnd.echotalk.ui.screens.profile.ProfileBioBlock
import co.znxdnd.echotalk.ui.screens.profile.ProfileCompactCollapsingBar
import co.znxdnd.echotalk.ui.screens.profile.ProfileLinkHelper
import co.znxdnd.echotalk.ui.screens.profile.ProfileMuteSheet
import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistBar
import co.znxdnd.echotalk.ui.screens.profile.ProfileShareSheet
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabKind
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabSettings
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabSpecs
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabsView
import co.znxdnd.echotalk.ui.screens.profile.ProfileTrack
import co.znxdnd.echotalk.ui.screens.profile.SharedMediaItem
import co.znxdnd.echotalk.ui.screens.profile.TabContentState
import co.znxdnd.echotalk.ui.screens.profile.TabPageCache
import co.znxdnd.echotalk.ui.screens.profile.computeBannerParallaxOffsetPx
import co.znxdnd.echotalk.ui.screens.profile.fetchMutualFriendCountRpc
import co.znxdnd.echotalk.ui.screens.profile.fetchProfileTracks
import co.znxdnd.echotalk.ui.screens.profile.formatProfileFactLine
import co.znxdnd.echotalk.ui.screens.profile.profileLayerBlur
import co.znxdnd.echotalk.ui.screens.profile.saveFriendPrivateNote
import co.znxdnd.echotalk.ui.screens.profile.setChatMuteRpc
import co.znxdnd.echotalk.ui.screens.profile.sharedMediaWithRpc
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.getGenderIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class VirtualGiftItem(
    val id: String,
    val name: String,
    val emoji: String,
    val cost: String
)

val VIRTUAL_GIFTS = listOf(
    VirtualGiftItem("diamond", "Blue Diamond", "\uD83D\uDC8E", "50 Sparks"),
    VirtualGiftItem("rose", "Velvet Rose", "\uD83C\uDF39", "20 Sparks"),
    VirtualGiftItem("headphones", "Gold Studio Phones", "\uD83C\uDFA7", "100 Sparks"),
    VirtualGiftItem("coffee", "Artisan Coffee", "\u2615", "10 Sparks"),
    VirtualGiftItem("rocket", "Cosmic Rocket", "\uD83D\uDE80", "200 Sparks"),
    VirtualGiftItem("crown", "Crown of Honor", "\uD83D\uDC51", "500 Sparks")
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FullBleedProfileDialog(
    user: User,
    onStartDM: (User) -> Unit,
    onDismiss: () -> Unit,
    repository: EchoTalkRepository = EchoTalkRepository.getInstance(),
    onLaunchGameChallenge: ((String, String) -> Unit)? = null,
    onOpenSafetyCenter: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val viewerRepo = remember { EchoTalkRepository.getInstance() }
    val isRoleGatewayUnlocked by viewerRepo.isRoleGatewayUnlocked.collectAsState()
    val viewerUser by viewerRepo.currentUser.collectAsState()
    val viewerSettings by viewerRepo.settings.collectAsState()
    val inFlightFriendIds by repository.inFlightFriendRequestIds.collectAsState()
    val declinedFriendIds by repository.declinedRequestPartnerIds.collectAsState()
    val friendRequesterIds by repository.friendRequesterIds.collectAsState()
    val users by repository.users.collectAsState()
    val liveUser = users.firstOrNull { it.id == user.id } ?: user
    val dialogScope = rememberCoroutineScope()
    val isPartnerBlocked = viewerSettings.blockedUsers.contains(liveUser.id)
    val showRoleChip = isRoleGatewayUnlocked && (viewerUser.role == "owner" || viewerUser.role == "admin")

    // Audio Preview playback simulation
    var isPlayingAudio by remember { mutableStateOf(false) }
    var audioProgress by remember { mutableFloatStateOf(0f) }

    // Heart Like animation
    var heartPop by remember { mutableStateOf(false) }
    val heartScale by animateFloatAsState(
        targetValue = if (heartPop) 1.35f else 1.0f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 600f),
        finishedListener = { heartPop = false },
        label = "HeartScalePop"
    )

    // Virtual Gift Bottom Sheet
    var showGiftSheet by remember { mutableStateOf(false) }
    var showChessChallengeDialog by remember { mutableStateOf(false) }
    var isSendingChessChallenge by remember { mutableStateOf(false) }
    var showReportProfileDialog by remember { mutableStateOf(false) }
    var showBlockProfileDialog by remember { mutableStateOf(false) }
    var showFriendRequestConfirm by remember { mutableStateOf(false) }
    var showMoreActionsMenu by remember { mutableStateOf(false) }
    var bioExpanded by remember { mutableStateOf(false) }
    var selectedSavedStory by remember { mutableStateOf<SavedStoryRow?>(null) }
    var showLetterThread by remember { mutableStateOf(false) }
    var showCollectionSheet by remember { mutableStateOf(false) }
    var selectedAlbum by remember { mutableStateOf<ProfileAlbum?>(null) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    var presenceState by remember(user.id) { mutableStateOf<PresenceState?>(null) }
    val expSettingsRepo = remember(context) { co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository.getInstance(context) }
    val expToggles by expSettingsRepo.toggles.collectAsState()
    val expFeaturesRepo = remember { co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository.getInstance() }
    var showMoodBoard by remember { mutableStateOf(false) }
    var showSharedPlaylist by remember { mutableStateOf(false) }
    var showQuietInviteSheet by remember { mutableStateOf(false) }
    var showTimeCapsule by remember { mutableStateOf(false) }
    var activeQuietSession by remember { mutableStateOf<co.znxdnd.echotalk.data.experience.QuietRoomSession?>(null) }
    var translatedBioText by remember(liveUser.id, liveUser.bio) { mutableStateOf<String?>(null) }
    var bioTranslationStatus by remember(liveUser.id, liveUser.bio) { mutableStateOf<String?>(null) }
    var isStaleOffline by remember(liveUser.id) { mutableStateOf(false) }
    val pinnedPartnerIds by repository.pinnedPartnerIds.collectAsState()
    val archivedPartnerIds by repository.archivedPartnerIds.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val profileScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    val showCompactHeader by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 280 }
    }
    var showAvatarViewer by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showPrivateNoteSheet by remember { mutableStateOf(false) }
    var showMuteSheet by remember { mutableStateOf(false) }
    var privateNoteDraft by remember(liveUser.id) { mutableStateOf("") }
    var mutualFriendsCount by remember(liveUser.id) { mutableIntStateOf(0) }
    var profileTracks by remember(liveUser.id) { mutableStateOf<List<ProfileTrack>>(emptyList()) }
    val tabCache = remember(liveUser.id) { TabPageCache<SharedMediaItem>() }
    val tabStates = remember(liveUser.id) { mutableStateMapOf<ProfileTabKind, TabContentState>() }
    val tabCounts = remember(liveUser.id) { mutableStateMapOf<ProfileTabKind, Int>() }
    val playbackState by co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().playbackState.collectAsState()
    val resolvedAccent = ProfileAccentGate.effectiveAccent(
        isPremium = !liveUser.profileAccentId.isNullOrBlank(),
        selectedAccentId = liveUser.profileAccentId,
        themePrimary = MaterialTheme.colorScheme.primary
    )

    LaunchedEffect(user.id) {
        val snapshotCache = co.znxdnd.echotalk.ui.screens.profile.ProfileSnapshotCache.shared
        val validSnap = snapshotCache.getValid(user.id)
        if (validSnap != null && profileTracks.isEmpty()) {
            profileTracks = validSnap.tracks
        }
        presenceState = PresenceRepository.getInstance().presenceFor(user.id).getOrNull()
        expSettingsRepo.load()
        val tracksResult = fetchProfileTracks(user.id)
        tracksResult.onSuccess { fetched ->
            profileTracks = fetched
            isStaleOffline = false
            snapshotCache.put(
                user.id,
                co.znxdnd.echotalk.ui.screens.profile.ProfileCachedSnapshot(
                    user = liveUser,
                    tracks = fetched,
                    tabSettings = liveUser.profileTabSettings ?: ProfileTabSettings()
                )
            )
        }.onFailure {
            val stale = snapshotCache.getStaleIfOffline(user.id)
            if (stale != null) {
                profileTracks = stale.tracks
                isStaleOffline = true
            }
        }
        if (user.id != viewerUser.id && (liveUser.friendStatus == "accepted" || liveUser.isFriend)) {
            mutualFriendsCount = fetchMutualFriendCountRpc(user.id).getOrDefault(0)
        }
        val partnerTabs = listOf(
            ProfileTabKind.PHOTOS,
            ProfileTabKind.MOMENTS,
            ProfileTabKind.MUSIC,
            ProfileTabKind.AUDIO,
            ProfileTabKind.LINKS,
            ProfileTabKind.GIFS
        )
        partnerTabs.forEach { tab ->
            val cached = tabCache.getValid(tab)
            if (cached != null) {
                tabCounts[tab] = cached.size
                tabStates[tab] = if (cached.isEmpty()) TabContentState.Empty else TabContentState.Loaded(cached)
            } else {
                sharedMediaWithRpc(user.id, tab, ProfileTabSpecs.PAGE_SIZE).onSuccess { items ->
                    tabCache.put(tab, items)
                    tabCounts[tab] = items.size
                    tabStates[tab] = if (items.isEmpty()) TabContentState.Empty else TabContentState.Loaded(items)
                }
            }
        }
    }

    co.znxdnd.echotalk.ui.screens.profile.AidenVisitorGlanceEffect(
        isFriend = (user.id != viewerUser.id) && (liveUser.friendStatus == "accepted" || liveUser.isFriend),
        isOwnProfile = user.id == viewerUser.id,
        onGlance = {
            profileScope.launch {
                snackbarHostState.showSnackbar("Aiden noticed ${liveUser.name}'s profile.")
            }
        }
    )
    co.znxdnd.echotalk.ui.screens.profile.ProfileAutoplayEffect(
        profileUserId = liveUser.id,
        tracks = profileTracks,
        isOwnProfile = liveUser.id == viewerUser.id
    )

    val milestonesRepo = remember(context) {
        co.znxdnd.echotalk.data.milestones.MilestonesRepository.getInstance(context)
    }
    val milestonePrefs by milestonesRepo.preferencesFlow.collectAsState(
        initial = co.znxdnd.echotalk.data.milestones.MilestonePreferences()
    )
    var milestoneSummary by remember(user.id) {
        mutableStateOf<co.znxdnd.echotalk.data.milestones.FriendMilestoneSummary?>(null)
    }
    var milestoneRefreshKey by remember { mutableIntStateOf(0) }
    val isFriendAccepted = user.friendStatus == "accepted" || user.isFriend
    LaunchedEffect(user.id, isFriendAccepted, milestonePrefs.showMilestoneCards, milestoneRefreshKey) {
        if (user.id != viewerUser.id && isFriendAccepted && milestonePrefs.showMilestoneCards) {
            milestoneSummary = milestonesRepo.loadFriendMilestone(user.id).getOrNull()
        } else {
            milestoneSummary = null
        }
    }

    // Multi-photo list (at least 1, up to 6)
    val photoList = remember(user) {
        if (user.photos.isNotEmpty()) user.photos else listOf(user.avatarUrl)
    }
    val pagerState = rememberPagerState(pageCount = { photoList.size })

    // Audio waveform simulation
    LaunchedEffect(isPlayingAudio) {
        if (isPlayingAudio) {
            val steps = 50
            for (i in 0..steps) {
                audioProgress = i / steps.toFloat()
                delay(100)
            }
            isPlayingAudio = false
            audioProgress = 0f
        }
    }

    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    Dialog(
        onDismissRequest = {
            if (showLetterThread) {
                showLetterThread = false
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isAuroraPulse) {
                AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
            }
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = if (isAuroraPulse) Color.Transparent else MaterialTheme.colorScheme.background
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 36.dp)
            ) {
                // Top Slidable Photo Carousel Container with half-speed parallax
                item {
                    val bannerParallaxPx = computeBannerParallaxOffsetPx(
                        if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 0f
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 8.dp)
                            .height(390.dp)
                            .clip(RoundedCornerShape(28.dp))
                    ) {
                        val scrollOffsetDp = with(androidx.compose.ui.platform.LocalDensity.current) {
                            (if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset else 240).toDp().value
                        }
                        val bannerBlurDp = co.znxdnd.echotalk.ui.screens.profile.ProfileBlurSpecs.bannerBlurDp(
                            scrollOffsetDp = scrollOffsetDp,
                            isFastFling = listState.isScrollInProgress
                        )
                        val bannerLegacyScrim = co.znxdnd.echotalk.ui.screens.profile.ProfileBlurSpecs.bannerLegacyScrimAlpha(scrollOffsetDp)
                        // Horizontal Photo Pager
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { translationY = bannerParallaxPx }
                                .profileLayerBlur(bannerBlurDp.dp)
                        ) { page ->
                            val currentPhoto = photoList.getOrElse(page) { "" }
                            if (currentPhoto.isNotBlank()) {
                                AsyncImage(
                                    model = rememberBoundedImageRequest(
                                        data = currentPhoto,
                                        width = 400.dp,
                                        height = 390.dp
                                    ),
                                    contentDescription = "${user.name} photo $page",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable {
                                            if (page == 0 && liveUser.avatarUrl.isNotBlank()) {
                                                showAvatarViewer = true
                                            } else {
                                                viewerStartIndex = page
                                            }
                                        }
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    Color(0xFF6366F1),
                                                    Color(0xFFEC4899)
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = user.name.take(2).uppercase(),
                                        fontSize = 48.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Gradient mask for top controls & bottom info
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0x99000000),
                                            Color.Transparent,
                                            Color.Transparent,
                                            Color(0xD9000000)
                                        )
                                    )
                                )
                        )
                        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S && bannerLegacyScrim > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = bannerLegacyScrim))
                            )
                        }

                        // Top Navigation / Close Row (inside photo container, no duplicate statusBarsPadding)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("profile_close_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Close",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PresenceChip(state = presenceState)
                                val declaredHeaderFlag = visibleCountryFlag(user)
                                if (declaredHeaderFlag.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color(0x66000000)
                                    ) {
                                        Text(
                                            text = declaredHeaderFlag,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showCollectionSheet = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x66000000))
                                        .testTag("profile_save_collection_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BookmarkBorder,
                                        contentDescription = "Save profile to collection",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Expandable Pagination Dots overlayed at bottom center
                        if (photoList.size > 1) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(photoList.size) { index ->
                                    val isSelected = pagerState.currentPage == index
                                    val dotWidth by animateDpAsState(
                                        targetValue = if (isSelected) 18.dp else 6.dp,
                                        animationSpec = tween(durationMillis = 300),
                                        label = "DotWidth"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(6.dp)
                                            .width(dotWidth)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.4f))
                                    )
                                }
                            }
                        }
                    }
                }

                // Action Bar: Primary Message + Secondary Like, Gift, Request + More Menu (Call, Video, Write a letter, Report, Block)
                item {
                    val isInFlight = inFlightFriendIds.contains(liveUser.id)
                    val isPending = liveUser.friendStatus == "pending"
                    val isAccepted = liveUser.friendStatus == "accepted" || liveUser.isFriend
                    val isDeclined = liveUser.friendStatus == "declined" || declinedFriendIds.contains(liveUser.id)
                    val requesterId = friendRequesterIds[liveUser.id]
                    val isOutgoingPending = isPending && (requesterId == null || requesterId == viewerUser.id)

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("profile_action_bar_row"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Primary Action: Message
                        EPrimaryButton(
                            text = "Message",
                            onClick = {
                                EchoHapticManager.getInstance(context).performPixelClick(view)
                                onDismiss()
                                onStartDM(user)
                            },
                            modifier = Modifier.testTag("profile_message_button"),
                            leadingIcon = Icons.AutoMirrored.Filled.Send
                        )

                        // Secondary: Friend Request
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(enabled = !isInFlight && !isAccepted) {
                                    EchoHapticManager.getInstance(context).performPixelConfirm(view)
                                    if (isOutgoingPending) {
                                        dialogScope.launch {
                                            repository.cancelFriendRequestSuspend(liveUser.id)
                                                .onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "Could not cancel request.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                        }
                                    } else if (viewerSettings.askBeforeFriendRequest) {
                                        showFriendRequestConfirm = true
                                    } else {
                                        dialogScope.launch {
                                            repository.sendFriendRequestSuspend(liveUser.id, confirmedByUser = true)
                                                .onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "Could not send request.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                        }
                                    }
                                }
                                .testTag("profile_friend_action_button"),
                            shape = RoundedCornerShape(20.dp),
                            color = when {
                                isAccepted -> MaterialTheme.colorScheme.primaryContainer
                                isPending -> MaterialTheme.colorScheme.tertiaryContainer
                                isDeclined -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = when {
                                        isInFlight -> "Sending..."
                                        isAccepted -> "✓ Friends"
                                        isOutgoingPending -> "Cancel request"
                                        isPending -> "Accept"
                                        isDeclined -> "Declined"
                                        else -> "Request"
                                    },
                                    fontSize = EchoTypeScale.minFontSize,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isAccepted -> MaterialTheme.colorScheme.onPrimaryContainer
                                        isPending -> MaterialTheme.colorScheme.onTertiaryContainer
                                        isDeclined -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // More Menu (Voice Call, Video Call, Gift, Write a letter, Private note, Share, Copy link, Mute, Report, Block)
                        Box {
                            IconButton(
                                onClick = {
                                    EchoHapticManager.getInstance(context).performPixelClick(view)
                                    showMoreActionsMenu = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .testTag("profile_more_actions_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More actions",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showMoreActionsMenu,
                                onDismissRequest = { showMoreActionsMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Voice Call") },
                                    leadingIcon = { Icon(Icons.Default.Call, contentDescription = null) },
                                    onClick = {
                                        showMoreActionsMenu = false
                                        EchoHapticManager.getInstance(context).performPixelClick(view)
                                        onDismiss()
                                        CallController.getInstance().startOutgoingCall(user, CallType.AUDIO)
                                    },
                                    modifier = Modifier.testTag("profile_voice_call_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Video Call") },
                                    leadingIcon = { Icon(Icons.Default.Videocam, contentDescription = null) },
                                    onClick = {
                                        showMoreActionsMenu = false
                                        EchoHapticManager.getInstance(context).performPixelClick(view)
                                        onDismiss()
                                        CallController.getInstance().startOutgoingCall(user, CallType.VIDEO)
                                    },
                                    modifier = Modifier.testTag("profile_video_call_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Gift") },
                                    leadingIcon = { Icon(Icons.Default.CardGiftcard, contentDescription = null) },
                                    onClick = {
                                        showMoreActionsMenu = false
                                        EchoHapticManager.getInstance(context).performPixelClick(view)
                                        showGiftSheet = true
                                    },
                                    modifier = Modifier.testTag("profile_gift_button")
                                )
                                if (isAccepted && user.id != viewerUser.id) {
                                    DropdownMenuItem(
                                        text = { Text("Write a letter") },
                                        leadingIcon = { Icon(Icons.Default.MailOutline, contentDescription = null) },
                                        onClick = {
                                            showMoreActionsMenu = false
                                            showLetterThread = true
                                        },
                                        modifier = Modifier.testTag("profile_write_letter_button")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Private note") },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                        onClick = {
                                            showMoreActionsMenu = false
                                            showPrivateNoteSheet = true
                                        },
                                        modifier = Modifier.testTag("profile_private_note_menu_item")
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Share") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = {
                                        showMoreActionsMenu = false
                                        showShareSheet = true
                                    },
                                    modifier = Modifier.testTag("profile_share_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy link") },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        showMoreActionsMenu = false
                                        val link = ProfileLinkHelper.buildProfileLink(liveUser.handle)
                                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(link))
                                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("profile_copy_link_menu_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("Send contact card") },
                                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                                    onClick = {
                                        showMoreActionsMenu = false
                                        val cardText = co.znxdnd.echotalk.ui.screens.profile.ProfileContactCardHelper
                                            .buildContactCardText(liveUser.name, liveUser.handle, liveUser.bio)
                                        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_TEXT, cardText)
                                        }
                                        context.startActivity(android.content.Intent.createChooser(sendIntent, "Send contact card"))
                                    },
                                    modifier = Modifier.testTag("profile_contact_card_menu_item")
                                )
                                if (isAccepted && user.id != viewerUser.id) {
                                    DropdownMenuItem(
                                        text = { Text("Invite to a quiet room") },
                                        leadingIcon = { Icon(Icons.Default.SelfImprovement, contentDescription = null) },
                                        onClick = {
                                            showMoreActionsMenu = false
                                            showQuietInviteSheet = true
                                        },
                                        modifier = Modifier.testTag("profile_quiet_room_menu_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Send a time capsule") },
                                        leadingIcon = { Icon(Icons.Default.HourglassTop, contentDescription = null) },
                                        onClick = {
                                            showMoreActionsMenu = false
                                            showTimeCapsule = true
                                        },
                                        modifier = Modifier.testTag("profile_time_capsule_menu_item")
                                    )
                                    val isPinned = pinnedPartnerIds.contains(liveUser.id)
                                    DropdownMenuItem(
                                        text = { Text(if (isPinned) "Unpin chat" else "Pin chat") },
                                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                                        onClick = {
                                            showMoreActionsMenu = false
                                            val ok = repository.togglePinConversation(liveUser.id)
                                            val msg = when {
                                                !isPinned && !ok -> "Pin limit reached."
                                                isPinned -> "Chat unpinned"
                                                else -> "Chat pinned"
                                            }
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.testTag("profile_pin_chat_menu_item")
                                    )
                                    val isArchived = archivedPartnerIds.contains(liveUser.id)
                                    DropdownMenuItem(
                                        text = { Text(if (isArchived) "Unarchive chat" else "Archive chat") },
                                        leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null) },
                                        onClick = {
                                            showMoreActionsMenu = false
                                            if (isArchived) {
                                                repository.unarchiveConversation(liveUser.id)
                                                Toast.makeText(context, "Chat unarchived", Toast.LENGTH_SHORT).show()
                                            } else {
                                                repository.archiveConversation(liveUser.id)
                                                Toast.makeText(context, "Chat archived", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.testTag("profile_archive_chat_menu_item")
                                    )
                                }
                                if (user.id != viewerUser.id) {
                                    DropdownMenuItem(
                                        text = { Text("Mute") },
                                        leadingIcon = { Icon(Icons.Default.NotificationsOff, contentDescription = null) },
                                        onClick = {
                                            showMoreActionsMenu = false
                                            showMuteSheet = true
                                        },
                                        modifier = Modifier.testTag("profile_mute_menu_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Report") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Flag,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showMoreActionsMenu = false
                                            showReportProfileDialog = true
                                        },
                                        modifier = Modifier.testTag("profile_report_button")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isPartnerBlocked) "Unblock" else "Block") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Block,
                                                contentDescription = null,
                                                tint = if (isPartnerBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            showMoreActionsMenu = false
                                            showBlockProfileDialog = true
                                        },
                                        modifier = Modifier.testTag("profile_block_button")
                                    )
                                }
                            }
                        }

                        if (showFriendRequestConfirm) {
                            val isIncoming = isPending && !requesterId.isNullOrBlank() && requesterId != viewerUser.id
                            FriendRequestConfirmDialog(
                                targetName = liveUser.name,
                                isIncomingPending = isIncoming,
                                onDismiss = { showFriendRequestConfirm = false },
                                onConfirm = {
                                    showFriendRequestConfirm = false
                                    dialogScope.launch {
                                        repository.sendFriendRequestSuspend(liveUser.id, confirmedByUser = true)
                                            .onFailure { err ->
                                                Toast.makeText(
                                                    context,
                                                    err.message ?: "Could not send request.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                    }
                                }
                            )
                        }
                    }
                }

                // Profile V2: Friend Facts ("Friends since" + number-only mutual friends) & Playlist Bar
                if (liveUser.id != viewerUser.id) {
                    item {
                        FriendFactsBar(
                            isFriend = isFriendAccepted,
                            acceptedAtIso = liveUser.acceptedAtIso,
                            mutualCount = mutualFriendsCount,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }
                item {
                    ProfilePlaylistBar(
                        tracks = profileTracks,
                        visibility = liveUser.profileTabSettings?.musicVisibility ?: "everyone",
                        isOwner = liveUser.id == viewerUser.id,
                        isFriend = isFriendAccepted,
                        playingTrackId = playbackState.takeIf { it.isPlaying }?.activeMessageId,
                        backgroundPlaybackEnabled = viewerSettings.keepMusicPlayingInBackground,
                        onPlayTrack = { track ->
                            val platform = if (track.source.equals("upload", ignoreCase = true)) "Uploaded" else "Licensed"
                            val playable = co.znxdnd.echotalk.data.model.MusicTrack(
                                videoId = track.trackRef.ifBlank { track.id },
                                title = track.title,
                                artist = track.artist,
                                thumbnailUrl = track.artwork,
                                durationSeconds = (track.durationMs / 1000L).toInt().coerceAtLeast(1),
                                previewAudioUrl = track.trackRef.takeIf { it.startsWith("https://") },
                                sourcePlatform = platform
                            )
                            co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().toggleTrackPlayback(
                                track = playable,
                                messageId = track.id,
                                conversationId = null,
                                isPreviewMode = false
                            )
                        },
                        onPausePlayback = {
                            co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().pause()
                        },
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                // Friendship Milestone Card under profile header
                val activeMilestone = milestoneSummary
                if (isFriendAccepted && milestonePrefs.showMilestoneCards && activeMilestone != null) {
                    item {
                        co.znxdnd.echotalk.ui.components.milestones.FriendMilestoneCard(
                            summary = activeMilestone,
                            onAddMemoryNote = { note ->
                                profileScope.launch {
                                    milestonesRepo.addMemoryNote(user.id, note)
                                        .onSuccess { milestoneRefreshKey++ }
                                        .onFailure { err ->
                                            Toast.makeText(
                                                context,
                                                err.message ?: "Could not save memory note.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                }
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }

                // Friendship Weather & Shared Little Things (only on a friend's profile)
                if (user.id != viewerUser.id && user.id.isNotBlank()) {
                    val moodBoardsOn = co.znxdnd.echotalk.data.experience.ExperienceFeatureRules.isEnabled(
                        expToggles,
                        co.znxdnd.echotalk.data.experience.ExperienceToggleKeys.MOOD_BOARDS
                    )
                    val quietRoomsOn = co.znxdnd.echotalk.data.experience.ExperienceFeatureRules.isEnabled(
                        expToggles,
                        co.znxdnd.echotalk.data.experience.ExperienceToggleKeys.QUIET_ROOM_INVITES
                    )
                    val playlistsOn = co.znxdnd.echotalk.data.experience.ExperienceFeatureRules.isEnabled(
                        expToggles,
                        co.znxdnd.echotalk.data.experience.ExperienceToggleKeys.ROOM_PLAYLISTS
                    )
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            co.znxdnd.echotalk.ui.components.experience.FriendshipWeatherCard(
                                friendId = user.id
                            )
                            val milestoneLabels = remember(activeMilestone) {
                                buildList {
                                    activeMilestone?.progress?.currentMilestoneLabel?.let { add(it) }
                                    activeMilestone?.progress?.daysTogether?.takeIf { it > 0 }?.let { add("$it days together") }
                                    activeMilestone?.progress?.nextMilestoneLabel?.let { add("Next: $it") }
                                }
                            }
                            co.znxdnd.echotalk.ui.screens.profile.MilestoneChipsRow(
                                isFriend = isFriendAccepted,
                                milestones = milestoneLabels
                            )
                            if (isFriendAccepted && activeMilestone != null && activeMilestone.memories.isNotEmpty()) {
                                co.znxdnd.echotalk.ui.screens.profile.FriendMemoriesRow(
                                    friendName = liveUser.name,
                                    onClick = {
                                        profileScope.launch {
                                            snackbarHostState.showSnackbar("${activeMilestone.memories.size} memories saved with ${liveUser.name}")
                                        }
                                    }
                                )
                            }
                            if (isFriendAccepted && (moodBoardsOn || quietRoomsOn || playlistsOn)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (moodBoardsOn) {
                                        co.znxdnd.echotalk.ui.screens.profile.SharedMoodBoardButton(
                                            hasMoodBoard = true,
                                            onClick = { showMoodBoard = true }
                                        )
                                    }
                                    if (quietRoomsOn) {
                                        OutlinedButton(
                                            onClick = { showQuietInviteSheet = true },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("profile_sit_together_button")
                                        ) {
                                            Text("Sit together")
                                        }
                                    }
                                    if (playlistsOn) {
                                        co.znxdnd.echotalk.ui.screens.profile.ListeningTogetherChip(
                                            hasSharedQueue = true,
                                            onClick = { showSharedPlaylist = true }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Saved Stories Shelf
                item {
                    ProfileStoriesShelf(
                        posterId = user.id,
                        isCurrentUser = (user.id == viewerUser.id),
                        onStoryClick = { selectedSavedStory = it }
                    )
                }

                // 1v1 Challenge Shortcut Banner
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                showChessChallengeDialog = true
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, Color(0x1F6366F1)),
                        border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.VIOLET)
                        else null
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(text = "\uD83C\uDFAE", fontSize = 24.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Challenge to 1v1 Arcade Game",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                                )
                                Text(
                                    text = "Send instant Chess invite to ${user.name}",
                                    fontSize = 11.sp,
                                    color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.7f)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = if (isAuroraPulse) AuroraPulseViolet else Color(0xFF818CF8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // User Details Stack Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Name, Age (only when declared) & Handle
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = user.name,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onBackground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                val ageDisplay = visibleAgeText(user)
                                if (ageDisplay != null) {
                                    Text(
                                        text = ageDisplay,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                                    )
                                }
                                if (user.isVerified) {
                                    BlueTickBadge(size = 18.dp)
                                }
                            }
                            val factLine = formatProfileFactLine(liveUser.handle, liveUser.createdAt)
                            val declaredCountry = visibleCountryName(user)
                            val declaredFlag = visibleCountryFlag(user)
                            val handleSubtitle = buildString {
                                append(factLine.ifBlank { user.handle })
                                if (declaredCountry != null) {
                                    val countryPart = listOf(declaredFlag, declaredCountry)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" ")
                                    append(" • ")
                                    append(countryPart)
                                }
                            }
                            Text(
                                text = handleSubtitle,
                                fontSize = EchoTypeScale.minFontSize,
                                color = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("profile_fact_line")
                            )
                            val lastSeenLabel = co.znxdnd.echotalk.ui.screens.profile.formatLastSeenLine(
                                online = liveUser.online,
                                lastSeenAtMillis = liveUser.lastSeenAtMillis,
                                showLastSeen = true
                            )
                            if (lastSeenLabel != null) {
                                Text(
                                    text = lastSeenLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("profile_last_seen_line")
                                )
                            }
                            if (isStaleOffline) {
                                Text(
                                    text = "Offline · Showing saved profile",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("profile_offline_badge")
                                )
                            }
                            co.znxdnd.echotalk.ui.screens.profile.ProfileBadgesRow(
                                isVerified = liveUser.isVerified,
                                showPremiumBadge = !liveUser.profileAccentId.isNullOrBlank(),
                                createdAtMillis = liveUser.createdAt
                            )
                            co.znxdnd.echotalk.ui.screens.profile.InterestsAndLanguagesChips(
                                countryFlag = visibleCountryFlag(user).takeIf { it.isNotBlank() },
                                countryLabel = visibleCountryName(user),
                                languageCodes = emptyList(),
                                interests = emptyList()
                            )
                        }

                        // Chips Row: Gender, Role (if unlocked), Trust Badges (Country verified, New)
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Gender Chip
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = echoAdaptiveSurfaceColor(AuroraGlassTint.PINK, Color(0x1AFFFFFF)),
                                border = if (isAuroraPulse) auroraGlassBorder(0.75f, AuroraGlassTint.PINK) else null
                            ) {
                                Text(
                                    text = "${getGenderIcon(user.gender)} ${user.gender}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            // Role Chip (hidden unless verified admin/owner unlocked with PIN)
                            if (showRoleChip) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, Color(0x1A6366F1))
                                ) {
                                    Text(
                                        text = user.role.replaceFirstChar { it.uppercase() },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isAuroraPulse) AuroraPulseViolet else Color(0xFF818CF8),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            TrustBadgesChipRow(user = user)
                        }

                        // 5-Second Audio Preview Card
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { isPlayingAudio = !isPlayingAudio },
                            shape = RoundedCornerShape(16.dp),
                            color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, Color(0x14FFFFFF)),
                            border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.BLUE)
                            else null
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(if (isAuroraPulse) AuroraPulseRoyalBlue else Color(0xFF6366F1)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isPlayingAudio) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = "Play Audio Preview",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Column {
                                            Text(
                                                text = user.audioPreviewTitle.ifBlank { "5-Second Ambient Voice / Music Snippet" },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                                            )
                                            Text(
                                                text = if (isPlayingAudio) "Playing audio snippet... (5s)" else "Tap to listen to ${user.name}'s voice / audio track",
                                                fontSize = 10.sp,
                                                color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.7f)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "5.0s",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAuroraPulse) AuroraPulseRoyalBlue else Color(0xFF818CF8)
                                    )
                                }

                                if (isPlayingAudio || audioProgress > 0f) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { audioProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp),
                                        color = if (isAuroraPulse) AuroraPulseRoyalBlue else Color(0xFF818CF8),
                                        trackColor = if (isAuroraPulse) AuroraPulseInkPrimary.copy(alpha = 0.14f) else Color(0x33FFFFFF)
                                    )
                                }
                            }
                        }

                        // Bio Text Block (3 lines collapsed with Read more / Show less toggle)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val resolvedBio = user.bio.ifBlank { "No bio added yet. Discover more on EchoTalk!" }
                            var hasBioOverflow by remember(resolvedBio) { mutableStateOf(false) }
                            Text(
                                text = "ABOUT",
                                fontSize = EchoTypeScale.minFontSize,
                                fontWeight = FontWeight.Bold,
                                color = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 1.sp
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
                                border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.CYAN) else null
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = resolvedBio,
                                        fontSize = EchoTypeScale.body.fontSize,
                                        color = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 20.sp,
                                        maxLines = if (bioExpanded) Int.MAX_VALUE else 3,
                                        overflow = TextOverflow.Ellipsis,
                                        onTextLayout = { layoutResult ->
                                            if (!bioExpanded) {
                                                hasBioOverflow = layoutResult.hasVisualOverflow
                                            }
                                        },
                                        modifier = Modifier.testTag("profile_bio_text")
                                    )
                                    if (hasBioOverflow || bioExpanded) {
                                        TextButton(
                                            onClick = { bioExpanded = !bioExpanded },
                                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("profile_bio_toggle_button")
                                        ) {
                                            Text(
                                                text = if (bioExpanded) "Show less" else "Read more",
                                                fontSize = EchoTypeScale.minFontSize,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    co.znxdnd.echotalk.ui.screens.profile.TranslateBioRow(
                                        visible = user.bio.isNotBlank() && user.id != viewerUser.id,
                                        translatedText = translatedBioText,
                                        quotaMessage = bioTranslationStatus,
                                        onTranslate = {
                                            profileScope.launch {
                                                bioTranslationStatus = "Translating..."
                                                val outcome = co.znxdnd.echotalk.ui.screens.profile.ProfileBioTranslationHelper
                                                    .translateBio(context, user.bio)
                                                translatedBioText = outcome.translatedText
                                                bioTranslationStatus = outcome.statusMessage
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        // Profile Banner Preview if available
                        if (user.bannerUrl.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "BANNER HIGHLIGHT",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAuroraPulse) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.5f),
                                    letterSpacing = 1.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                ) {
                                    AsyncImage(
                                        model = rememberBoundedImageRequest(
                                            data = user.bannerUrl,
                                            width = 360.dp,
                                            height = 130.dp
                                        ),
                                        contentDescription = "User Banner",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        QuestionCardsSection(
                            userId = user.id,
                            isOwnProfile = (user.id == viewerUser.id)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        AlbumsSection(
                            userId = user.id,
                            isOwnProfile = (user.id == viewerUser.id),
                            onOpenAlbum = { selectedAlbum = it }
                        )
                    }
                }

                val partnerTabs = ProfileTabRules.visibleTabs(
                    isOwnProfile = false,
                    countsByTab = tabCounts.toMap()
                )
                val initialPartnerTab = ProfileTabRules.initialTab(
                    preferredMainTab = ProfileTabKind.fromKey(liveUser.profileTabSettings?.mainTab),
                    availableTabs = partnerTabs,
                    countsByTab = tabCounts.toMap()
                )
                if (partnerTabs.isNotEmpty()) {
                    item {
                        ProfileTabsView(
                            tabs = partnerTabs,
                            initialTab = initialPartnerTab,
                            isOwnProfile = false,
                            statesByTab = tabStates.toMap(),
                            onTabOpened = { tab ->
                                if (tabStates[tab] == null) {
                                    tabStates[tab] = TabContentState.Loading
                                    profileScope.launch {
                                        sharedMediaWithRpc(liveUser.id, tab, ProfileTabSpecs.PAGE_SIZE).fold(
                                            onSuccess = { items ->
                                                tabCache.put(tab, items)
                                                tabCounts[tab] = items.size
                                                tabStates[tab] = if (items.isEmpty()) TabContentState.Empty else TabContentState.Loaded(items)
                                            },
                                            onFailure = { err ->
                                                tabStates[tab] = TabContentState.Error(err.message ?: "Could not load ${tab.label}.")
                                            }
                                        )
                                    }
                                }
                            },
                            onRetryTab = { tab ->
                                tabStates[tab] = TabContentState.Loading
                                profileScope.launch {
                                    sharedMediaWithRpc(liveUser.id, tab, ProfileTabSpecs.PAGE_SIZE).fold(
                                        onSuccess = { items ->
                                            tabCache.put(tab, items)
                                            tabCounts[tab] = items.size
                                            tabStates[tab] = if (items.isEmpty()) TabContentState.Empty else TabContentState.Loaded(items)
                                        },
                                        onFailure = { err ->
                                            tabStates[tab] = TabContentState.Error(err.message ?: "Could not load ${tab.label}.")
                                        }
                                    )
                                }
                            },
                            onOpenPhoto = { item ->
                                if (item.url.isNotBlank()) {
                                    viewerStartIndex = 0
                                }
                            },
                            onOpenLink = { item ->
                                runCatching {
                                    val openIntent = android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(item.url)
                                    )
                                    context.startActivity(openIntent)
                                }
                            },
                            onPlayAudio = { item ->
                                val playable = co.znxdnd.echotalk.data.model.MusicTrack(
                                    videoId = item.id,
                                    title = item.title.ifBlank { "Shared audio" },
                                    artist = liveUser.name,
                                    thumbnailUrl = "",
                                    durationSeconds = 30,
                                    previewAudioUrl = item.url.takeIf { it.startsWith("https://") },
                                    sourcePlatform = "Uploaded"
                                )
                                co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().toggleTrackPlayback(
                                    track = playable,
                                    messageId = item.id,
                                    conversationId = null,
                                    isPreviewMode = false
                                )
                            },
                            onJumpToDate = { tab, beforeIso ->
                                tabStates[tab] = TabContentState.Loading
                                profileScope.launch {
                                    sharedMediaWithRpc(liveUser.id, tab, ProfileTabSpecs.PAGE_SIZE, beforeIso = beforeIso).fold(
                                        onSuccess = { items ->
                                            tabStates[tab] = if (items.isEmpty()) TabContentState.Empty else TabContentState.Loaded(items)
                                        },
                                        onFailure = { err ->
                                            tabStates[tab] = TabContentState.Error(err.message ?: "Could not load ${tab.label}.")
                                        }
                                    )
                                }
                            },
                            onSaveItem = { item ->
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(item.url.ifBlank { item.title }))
                                profileScope.launch { snackbarHostState.showSnackbar("Saved ${item.title.ifBlank { "item" }}") }
                            },
                            onForwardItem = { item ->
                                val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, item.url.ifBlank { item.title })
                                }
                                context.startActivity(android.content.Intent.createChooser(sendIntent, "Forward"))
                            },
                            onOpenItemInChat = {
                                onDismiss()
                                onStartDM(user)
                            },
                            indicatorColor = resolvedAccent,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }

            ProfileCompactCollapsingBar(
                visible = showCompactHeader,
                displayName = liveUser.name,
                avatarUrl = liveUser.avatarUrl,
                onShare = { showShareSheet = true },
                onMore = { showMoreActionsMenu = true },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            )

            if (showAvatarViewer) {
                AvatarFullScreenViewer(
                    avatarUrl = liveUser.avatarUrl,
                    displayName = liveUser.name,
                    onDismiss = { showAvatarViewer = false }
                )
            }

            if (showShareSheet) {
                ProfileShareSheet(
                    username = liveUser.handle,
                    displayName = liveUser.name,
                    onDismiss = { showShareSheet = false }
                )
            }

            if (showPrivateNoteSheet) {
                PrivateNoteSheet(
                    initialNote = privateNoteDraft,
                    onSave = { savedNote ->
                        privateNoteDraft = savedNote
                        profileScope.launch {
                            saveFriendPrivateNote(viewerUser.id, liveUser.id, savedNote)
                                .onSuccess {
                                    Toast.makeText(context, "Private note saved.", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Could not save note.", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    onDismiss = { showPrivateNoteSheet = false }
                )
            }

            if (showMuteSheet) {
                ProfileMuteSheet(
                    onSelectOption = { option ->
                        profileScope.launch {
                            setChatMuteRpc(liveUser.id, option)
                                .onSuccess {
                                    Toast.makeText(context, "Notifications: ${option.label}", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Could not update mute setting.", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    onDismiss = { showMuteSheet = false }
                )
            }

            // Virtual Gifting Bottom Sheet Modal
            if (showGiftSheet) {
                AlertDialog(
                    onDismissRequest = { showGiftSheet = false },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showGiftSheet = false }) {
                            Text("Cancel", color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.7f))
                        }
                    },
                    containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG, Color(0xFF131B2B)),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(text = "\uD83C\uDF81", fontSize = 22.sp)
                            Text(
                                "Send a Gift to ${user.name}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                            )
                        }
                    },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Gifts give instant spark boosts and send celebratory animations in DMs!",
                                fontSize = 11.sp,
                                color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.7f)
                            )

                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(VIRTUAL_GIFTS, key = { it.name }) { gift ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                EchoHapticManager.getInstance(context).performPixelConfirm(view)
                                                repository.sendVirtualGift(user.id, gift.name, gift.emoji)
                                                Toast.makeText(context, "Sent ${gift.emoji} ${gift.name} to ${user.name}!", Toast.LENGTH_SHORT).show()
                                                showGiftSheet = false
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = echoAdaptiveSurfaceColor(AuroraGlassTint.PINK, Color(0x1AFFFFFF)),
                                        border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.PINK)
                                        else null
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(text = gift.emoji, fontSize = 28.sp)
                                            Text(
                                                text = gift.name,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                                            )
                                            Text(
                                                text = gift.cost,
                                                fontSize = 9.sp,
                                                color = if (isAuroraPulse) Color(0xFFB45309) else Color(0xFFFBBF24)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                )
            }

            if (showChessChallengeDialog) {
                var challengeErr by remember { mutableStateOf<String?>(null) }
                ChessChallengeComposerDialog(
                    targetTitle = "Challenge ${user.name}",
                    subtitle = "Send a timed 1v1 Chess match invite",
                    isSubmitting = isSendingChessChallenge,
                    errorText = challengeErr,
                    onDismiss = { showChessChallengeDialog = false },
                    onConfirm = { preset, colorPref ->
                        isSendingChessChallenge = true
                        challengeErr = null
                        profileScope.launch {
                            val onlineRepo = co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance()
                            val created = onlineRepo.createChallenge(
                                kind = "friend",
                                toUserId = user.id,
                                baseSeconds = preset.baseSeconds,
                                incSeconds = preset.incrementSeconds,
                                colorPref = colorPref
                            )
                            val ch = created.getOrNull()
                            val expiresAtMs = ch?.expiresAt?.let { onlineRepo.parseIsoMs(it) }
                                ?: (System.currentTimeMillis() + 5 * 60_000L)
                            repository.sendDM(
                                recipientId = user.id,
                                text = "♟️ Challenged you to ${preset.label} Chess!",
                                challengeData = co.znxdnd.echotalk.data.model.GameChallengeData(
                                    gameId = ch?.gameId ?: "chess",
                                    gameTitle = "Grandmaster Chess",
                                    challenger = repository.currentUser.value.name,
                                    opponent = user.name,
                                    status = "pending",
                                    challengeId = ch?.id ?: "",
                                    challengeCode = ch?.code ?: "",
                                    timeControlLabel = preset.label,
                                    preferredColor = colorPref,
                                    expiresAtMs = expiresAtMs,
                                    kind = "friend"
                                )
                            )
                            isSendingChessChallenge = false
                            showChessChallengeDialog = false
                            ch?.let {
                                onlineRepo.setPendingNavigation(
                                    co.znxdnd.echotalk.data.remote.PendingChessNavigation(
                                        challengeId = it.id,
                                        challengeCode = it.code,
                                        gameId = it.gameId,
                                        opponentName = user.name
                                    )
                                )
                            }
                            onDismiss()
                            onLaunchGameChallenge?.invoke("chess", user.name)
                        }
                    }
                )
            }

            if (showReportProfileDialog) {
                var isSubmittingReport by remember { mutableStateOf(false) }
                var reportError by remember { mutableStateOf<String?>(null) }

                SafetyReportDialog(
                    title = "Report ${user.name}",
                    subtitle = "Select a safety reason to send this profile to our review team:",
                    isSubmitting = isSubmittingReport,
                    errorMessage = reportError,
                    submitButtonTestTag = "profile_report_submit_button",
                    onDismiss = { showReportProfileDialog = false },
                    onSubmit = { selectedReasonCode, reportNote ->
                        isSubmittingReport = true
                        reportError = null
                        profileScope.launch {
                            val result = viewerRepo.submitSafetyVaultReport(
                                subjectUserId = user.id,
                                reasonCode = selectedReasonCode,
                                itemKind = "text",
                                itemRef = "profile:${user.id}",
                                itemText = reportNote.ifBlank { "Profile report on @${user.handle.removePrefix("@")}" },
                                contextKind = "profile"
                            )
                            isSubmittingReport = false
                            result.onSuccess {
                                showReportProfileDialog = false
                                profileScope.launch {
                                    if (onOpenSafetyCenter != null) {
                                        val actionResult = snackbarHostState.showSnackbar(
                                            message = VaultReasonCodes.REPORT_CONFIRMATION_MESSAGE,
                                            actionLabel = "See your reports",
                                            duration = SnackbarDuration.Long
                                        )
                                        if (actionResult == SnackbarResult.ActionPerformed) {
                                            onDismiss()
                                            onOpenSafetyCenter()
                                        }
                                    } else {
                                        snackbarHostState.showSnackbar(
                                            message = VaultReasonCodes.REPORT_CONFIRMATION_MESSAGE,
                                            duration = SnackbarDuration.Short
                                        )
                                    }
                                }
                            }.onFailure { err ->
                                reportError = err.message ?: "Could not submit report."
                            }
                        }
                    }
                )
            }

            if (showLetterThread) {
                androidx.activity.compose.BackHandler {
                    showLetterThread = false
                }
                co.znxdnd.echotalk.ui.screens.letters.LetterThreadScreen(
                    partnerId = user.id,
                    partnerName = user.name,
                    currentUserId = viewerUser.id,
                    repository = remember { co.znxdnd.echotalk.data.letters.LettersRepository.getInstance() },
                    onBack = { showLetterThread = false },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (showBlockProfileDialog) {
                AlertDialog(
                    onDismissRequest = { showBlockProfileDialog = false },
                    title = {
                        Text(
                            text = if (isPartnerBlocked) "Unblock ${user.name}?" else "Block ${user.name}?",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    },
                    text = {
                        Text(
                            text = if (isPartnerBlocked) {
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
                                if (isPartnerBlocked) {
                                    viewerRepo.unblockUser(user.id)
                                    profileScope.launch {
                                        showUndoWithCommit(
                                            hostState = snackbarHostState,
                                            message = "${user.name} unblocked",
                                            onRestore = { viewerRepo.blockUser(user.id) },
                                            onCommit = {}
                                        )
                                    }
                                } else {
                                    viewerRepo.blockUser(user.id)
                                    Toast.makeText(context, "${user.name} blocked.", Toast.LENGTH_SHORT).show()
                                }
                                showBlockProfileDialog = false
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_block_confirm_button")
                        ) {
                            Text(if (isPartnerBlocked) "Unblock" else "Block")
                        }
                    },
                    dismissButton = {
                        OutlinedButton(
                            onClick = { showBlockProfileDialog = false },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            selectedSavedStory?.let { storyRow ->
                SavedStoryViewer(
                    row = storyRow,
                    isCurrentUser = (user.id == viewerUser.id),
                    onDismiss = { selectedSavedStory = null }
                )
            }

            if (showCollectionSheet) {
                AddToCollectionSheet(
                    kind = "profile",
                    refId = user.id,
                    itemTitle = user.name,
                    onDismiss = { showCollectionSheet = false }
                )
            }

            selectedAlbum?.let { album ->
                Dialog(
                    onDismissRequest = { selectedAlbum = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    AlbumDetailScreen(
                        album = album,
                        ownerUserId = user.id,
                        isOwnAlbum = (user.id == viewerUser.id),
                        onBack = { selectedAlbum = null }
                    )
                }
            }

            viewerStartIndex?.let { startIdx ->
                val viewerItems = remember(photoList, user.id, user.name) {
                    photoList.filter { it.isNotBlank() }.mapIndexed { idx, url ->
                        MediaViewerItem(
                            id = "profile_photo_${user.id}_$idx",
                            imageUrl = url,
                            caption = user.name,
                            collectionKind = "profile",
                            collectionRefId = user.id
                        )
                    }
                }
                if (viewerItems.isNotEmpty()) {
                    MediaViewer(
                        items = viewerItems,
                        initialIndex = startIdx.coerceIn(0, viewerItems.lastIndex),
                        onDismiss = { viewerStartIndex = null },
                        onReport = if (user.id != viewerUser.id) {
                            {
                                viewerStartIndex = null
                                showReportProfileDialog = true
                            }
                        } else null
                    )
                }
            }

            if (showMoodBoard) {
                Dialog(
                    onDismissRequest = { showMoodBoard = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                ) {
                    co.znxdnd.echotalk.ui.screens.experience.MoodBoardScreen(
                        friendId = user.id,
                        friendName = user.name,
                        currentUserId = viewerUser.id,
                        onBack = { showMoodBoard = false }
                    )
                }
            }

            if (showSharedPlaylist) {
                Dialog(
                    onDismissRequest = { showSharedPlaylist = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                ) {
                    co.znxdnd.echotalk.ui.screens.experience.SharedPlaylistScreen(
                        friendId = user.id,
                        friendName = user.name,
                        onBack = { showSharedPlaylist = false }
                    )
                }
            }

            if (showQuietInviteSheet) {
                co.znxdnd.echotalk.ui.screens.experience.QuietRoomInviteSheet(
                    friendName = user.name,
                    onSelectMinutes = { minutes ->
                        showQuietInviteSheet = false
                        profileScope.launch {
                            expFeaturesRepo.inviteQuietRoom(user.id, minutes)
                                .onSuccess { sessionId ->
                                    activeQuietSession = co.znxdnd.echotalk.data.experience.QuietRoomSession(
                                        id = sessionId,
                                        status = "invited",
                                        minutes = minutes,
                                        iAmHost = true,
                                        otherName = user.name
                                    )
                                }
                                .onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Could not start a quiet room.")
                                }
                        }
                    },
                    onDismiss = { showQuietInviteSheet = false }
                )
            }

            activeQuietSession?.let { session ->
                Dialog(
                    onDismissRequest = { activeQuietSession = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                ) {
                    co.znxdnd.echotalk.ui.screens.experience.QuietRoomScreen(
                        session = session,
                        onClose = { activeQuietSession = null },
                        onPlayPlaylist = {
                            activeQuietSession = null
                            showSharedPlaylist = true
                        }
                    )
                }
            }

            if (showTimeCapsule) {
                Dialog(
                    onDismissRequest = { showTimeCapsule = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                ) {
                    co.znxdnd.echotalk.ui.screens.experience.TimeCapsuleScreen(
                        friends = listOf(liveUser),
                        onBack = { showTimeCapsule = false }
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            )
        }
        }
    }
}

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
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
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

@OptIn(ExperimentalMaterial3Api::class)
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
    var activeQuietSession by remember { mutableStateOf<co.znxdnd.echotalk.data.experience.QuietRoomSession?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val profileScope = rememberCoroutineScope()

    LaunchedEffect(user.id) {
        presenceState = PresenceRepository.getInstance().presenceFor(user.id).getOrNull()
        expSettingsRepo.load()
    }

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
                color = if (isAuroraPulse) Color.Transparent else Color(0xFF0B0F17)
            ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 36.dp)
            ) {
                // Top Slidable Photo Carousel Container with status bar breathing room and 28.dp rounded corners
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 8.dp)
                            .height(390.dp)
                            .clip(RoundedCornerShape(28.dp))
                    ) {
                        // Horizontal Photo Pager
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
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
                                        .clickable { viewerStartIndex = page }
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

                        // Top Navigation / Close Row (inside photo container, no duplicate statusBarsPadding)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { onDismiss() },
                                shape = CircleShape,
                                color = Color(0x66000000)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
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

                // Action Bar (Like, Message, Call, Video, Friend, Gift 🎁)
                item {
                    val actionBarScrollState = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                if (actionBarScrollState.canScrollForward) {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colorStops = arrayOf(
                                                0.88f to Color.Black,
                                                1.0f to Color.Transparent
                                            )
                                        ),
                                        blendMode = BlendMode.DstIn
                                    )
                                }
                            }
                            .horizontalScroll(actionBarScrollState)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("profile_action_bar_row"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Like Button: Pill container with heart icon and total like counter
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    heartPop = true
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    repository.toggleLikeUser(user.id)
                                },
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0x26EF4444)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (user.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Like",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .scale(heartScale)
                                )
                                Text(
                                    text = "${user.likesCount}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF4444),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // Message Button: Primary accent color, triggers lead-to-request DM
                        Button(
                            onClick = {
                                onDismiss()
                                onStartDM(user)
                            },
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF2563EB),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Message",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // Voice Call Icon Pill
                        Surface(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onDismiss()
                                    CallController.getInstance().startOutgoingCall(user, CallType.AUDIO)
                                },
                            shape = CircleShape,
                            color = Color(0x2610B981)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Call,
                                    contentDescription = "Voice Call ${user.name}",
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Video Call Icon Pill
                        Surface(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onDismiss()
                                    CallController.getInstance().startOutgoingCall(user, CallType.VIDEO)
                                },
                            shape = CircleShape,
                            color = Color(0x266366F1)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = "Video Call ${user.name}",
                                    tint = Color(0xFF818CF8),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // + Friend Button: State-driven container with confirmation, double-tap guard & cancel
                        val isInFlight = inFlightFriendIds.contains(liveUser.id)
                        val isPending = liveUser.friendStatus == "pending"
                        val isAccepted = liveUser.friendStatus == "accepted" || liveUser.isFriend
                        val isDeclined = liveUser.friendStatus == "declined" || declinedFriendIds.contains(liveUser.id)
                        val requesterId = friendRequesterIds[liveUser.id]
                        val isOutgoingPending = isPending && (requesterId == null || requesterId == viewerUser.id)
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(enabled = !isInFlight && !isAccepted) {
                                    view.performHapticFeedback(EchoHapticManager.HAPTIC_CONFIRM)
                                    if (isOutgoingPending) {
                                        dialogScope.launch {
                                            repository.cancelFriendRequestSuspend(liveUser.id)
                                                .onFailure { err ->
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        err.message ?: "Could not cancel request.",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                        }
                                    } else if (viewerSettings.askBeforeFriendRequest) {
                                        showFriendRequestConfirm = true
                                    } else {
                                        dialogScope.launch {
                                            repository.sendFriendRequestSuspend(liveUser.id, confirmedByUser = true)
                                                .onFailure { err ->
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        err.message ?: "Could not send request.",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                        }
                                    }
                                }
                                .testTag("profile_friend_action_button"),
                            shape = RoundedCornerShape(20.dp),
                            color = when {
                                isAccepted -> Color(0x3310B981)
                                isPending -> Color(0x33F59E0B)
                                isDeclined -> Color(0x33EF4444)
                                isAuroraPulse -> auroraGlassColor(AuroraGlassTint.CYAN)
                                else -> Color(0x26FFFFFF)
                            },
                            border = null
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
                                        isDeclined -> "Request declined"
                                        else -> "+ Friend"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isAccepted -> if (isAuroraPulse) Color(0xFF047857) else Color(0xFF10B981)
                                        isPending -> if (isAuroraPulse) Color(0xFF92400E) else Color(0xFFFBBF24)
                                        isDeclined -> Color(0xFFFCA5A5)
                                        isAuroraPulse -> AuroraPulseInkPrimary
                                        else -> Color.White
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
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
                                                android.widget.Toast.makeText(
                                                    context,
                                                    err.message ?: "Could not send request.",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                    }
                                }
                            )
                        }

                        // Gift 🎁 Button: Gradient accent button
                        Surface(
                            modifier = Modifier
                                .widthIn(min = 72.dp)
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { showGiftSheet = true }
                                .testTag("profile_gift_button"),
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Transparent
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(0xFF8B5CF6),
                                                Color(0xFFEC4899)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(text = "\uD83C\uDF81", fontSize = 14.sp, maxLines = 1, softWrap = false)
                                    Text(
                                        text = "Gift",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        if (isAccepted && user.id != viewerUser.id) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { showLetterThread = true }
                                    .testTag("profile_write_letter_button"),
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0x266366F1)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MailOutline,
                                        contentDescription = "Write a letter",
                                        tint = Color(0xFF818CF8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Write a letter",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        if (user.id != viewerUser.id) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { showReportProfileDialog = true }
                                    .testTag("profile_report_button"),
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0x26EF4444)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Flag,
                                        contentDescription = "Report ${user.name}",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Report",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFEF4444),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { showBlockProfileDialog = true }
                                    .testTag("profile_block_button"),
                                shape = RoundedCornerShape(20.dp),
                                color = if (isPartnerBlocked) Color(0x2610B981) else Color(0x1FFFFFFF)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Block,
                                        contentDescription = if (isPartnerBlocked) "Unblock ${user.name}" else "Block ${user.name}",
                                        tint = if (isPartnerBlocked) Color(0xFF10B981) else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isPartnerBlocked) "Unblock" else "Block",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPartnerBlocked) Color(0xFF10B981) else Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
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
                            if (isFriendAccepted && (moodBoardsOn || quietRoomsOn || playlistsOn)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (moodBoardsOn) {
                                        OutlinedButton(
                                            onClick = { showMoodBoard = true },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("profile_our_board_button")
                                        ) {
                                            Text("Our board")
                                        }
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
                                        OutlinedButton(
                                            onClick = { showSharedPlaylist = true },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("profile_our_playlist_button")
                                        ) {
                                            Text("Our playlist")
                                        }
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
                                    color = Color.White
                                )
                                val ageDisplay = visibleAgeText(user)
                                if (ageDisplay != null) {
                                    Text(
                                        text = ageDisplay,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                                if (user.isVerified) {
                                    BlueTickBadge(size = 18.dp)
                                }
                            }
                            val declaredCountry = visibleCountryName(user)
                            val declaredFlag = visibleCountryFlag(user)
                            val handleSubtitle = if (declaredCountry != null) {
                                val countryPart = listOf(declaredFlag, declaredCountry)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" ")
                                "${user.handle} • $countryPart"
                            } else {
                                user.handle
                            }
                            Text(
                                text = handleSubtitle,
                                fontSize = 12.sp,
                                color = if (isAuroraPulse) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.6f)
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

                        // Bio Text Block
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "ABOUT",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAuroraPulse) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.5f),
                                letterSpacing = 1.sp
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, Color(0x0FFFFFFF)),
                                border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.CYAN) else null
                            ) {
                                Text(
                                    text = user.bio.ifBlank { "No bio added yet. Discover more on EchoTalk!" },
                                    fontSize = 13.sp,
                                    color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White.copy(alpha = 0.9f),
                                    lineHeight = 19.sp,
                                    modifier = Modifier.padding(14.dp)
                                )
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
                                                view.performHapticFeedback(EchoHapticManager.HAPTIC_CONFIRM)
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

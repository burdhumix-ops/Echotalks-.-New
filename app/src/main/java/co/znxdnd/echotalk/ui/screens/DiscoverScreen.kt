package co.znxdnd.echotalk.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.discover.DiscoverCard
import co.znxdnd.echotalk.data.discover.DiscoverDeckResponse
import co.znxdnd.echotalk.data.discover.DiscoverRepository
import co.znxdnd.echotalk.data.discover.DiscoverRules
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceStore
import co.znxdnd.echotalk.data.experience.ExperienceToggleKeys
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.discover.DiscoverCardView
import co.znxdnd.echotalk.ui.components.discover.DiscoverIdleFrostOverlay
import co.znxdnd.echotalk.ui.components.discover.DiscoverInfoSheet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    repository: EchoTalkRepository,
    onStartDM: (User) -> Unit,
    onViewProfile: (User) -> Unit,
    onLaunchGameChallenge: (String, String) -> Unit,
    onOpenCollections: () -> Unit = {},
    onOpenLanguagePartners: () -> Unit = {},
    onOpenMoments: (String?) -> Unit = {},
    onOpenTopic: (String) -> Unit = {},
    onOpenLetter: (String) -> Unit = {},
    onOpenSafetyCenter: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val discoverRepo = remember { DiscoverRepository.getInstance() }
    val experienceSettingsRepo = remember(context) { ExperienceSettingsRepository.getInstance(context) }
    val experienceToggles by experienceSettingsRepo.toggles.collectAsState()
    val showReasons = ExperienceFeatureRules.isEnabled(
        experienceToggles,
        ExperienceToggleKeys.DISCOVER_REASONS
    )

    LaunchedEffect(Unit) {
        experienceSettingsRepo.load()
    }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var deckResponse by remember { mutableStateOf<DiscoverDeckResponse?>(null) }
    var remainingCards by remember { mutableStateOf<List<DiscoverCard>>(emptyList()) }
    var initialDeckCount by remember { mutableIntStateOf(0) }

    var showInfoSheet by remember { mutableStateOf(false) }
    var showLocalPrivacySheet by remember { mutableStateOf(false) }
    var cardInteractionTick by remember { mutableIntStateOf(0) }

    // Undo state for "Not for me"
    var lastHiddenCard by remember { mutableStateOf<DiscoverCard?>(null) }
    var undoSecondsRemaining by remember { mutableIntStateOf(0) }
    var pendingHideJob by remember { mutableStateOf<Job?>(null) }

    fun commitPendingHide() {
        val card = lastHiddenCard ?: return
        pendingHideJob?.cancel()
        coroutineScope.launch {
            discoverRepo.hide(card.userId)
        }
        lastHiddenCard = null
        undoSecondsRemaining = 0
    }

    fun loadDeck() {
        coroutineScope.launch {
            commitPendingHide()
            isLoading = true
            errorMessage = null
            discoverRepo.getDeck()
                .onSuccess { deck ->
                    deckResponse = deck
                    remainingCards = deck.cards
                    initialDeckCount = deck.cards.size
                    isLoading = false
                }
                .onFailure { err ->
                    errorMessage = err.message ?: "Could not load Discover."
                    isLoading = false
                }
        }
    }

    LaunchedEffect(Unit) {
        loadDeck()
    }

    DisposableEffect(Unit) {
        onDispose {
            commitPendingHide()
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Discover",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("discover_header_title")
                        )
                        Text(
                            text = "A few people picked for you today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("discover_header_subtitle")
                        )
                    }

                    IconButton(
                        onClick = { showInfoSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("discover_info_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Discover information",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        bottomBar = {
            // 5-second Undo Banner
            if (lastHiddenCard != null && undoSecondsRemaining > 0) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("discover_undo_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hidden from Discover (${undoSecondsRemaining}s)",
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(
                            onClick = {
                                val card = lastHiddenCard
                                if (card != null) {
                                    pendingHideJob?.cancel()
                                    remainingCards = listOf(card) + remainingCards
                                    lastHiddenCard = null
                                    undoSecondsRemaining = 0
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("discover_undo_btn")
                        ) {
                            Text(
                                text = "Undo",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.inversePrimary
                            )
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.testTag("discover_screen")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    DiscoverSkeletonCard()
                }

                errorMessage != null -> {
                    DiscoverMessageState(
                        title = "Something went wrong",
                        message = errorMessage ?: "Could not load Discover.",
                        actionLabel = "Retry",
                        onAction = { loadDeck() },
                        testTag = "discover_error_state"
                    )
                }

                deckResponse?.enabled == false || deckResponse?.reason == "paused" -> {
                    DiscoverMessageState(
                        title = "Discover is resting",
                        message = "Discover is resting right now. Your friends and messages are not affected.",
                        icon = Icons.Default.NightsStay,
                        actionLabel = "Refresh",
                        onAction = { loadDeck() },
                        testTag = "discover_paused_state"
                    )
                }

                deckResponse?.reason == "hidden" -> {
                    DiscoverMessageState(
                        title = "You're hidden",
                        message = "You're hidden from Discover. Turn it on in Privacy.",
                        icon = Icons.Default.Lock,
                        actionLabel = "Privacy",
                        onAction = {
                            onOpenPrivacy()
                            showLocalPrivacySheet = true
                        },
                        testTag = "discover_hidden_state"
                    )
                }

                deckResponse?.reason == "caught_up" || remainingCards.isEmpty() -> {
                    DiscoverMessageState(
                        title = "All caught up",
                        message = "You've seen today's people. New people tomorrow.",
                        icon = Icons.Default.Refresh,
                        actionLabel = "Check again",
                        onAction = { loadDeck() },
                        testTag = "discover_caught_up_state"
                    )
                }

                else -> {
                    val currentCard = remainingCards.first()
                    val cardIndex = (initialDeckCount - remainingCards.size).coerceAtLeast(0)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(currentCard.userId) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Initial)
                                        cardInteractionTick++
                                    }
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedContent(
                            targetState = currentCard,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(200)) togetherWith
                                    fadeOut(animationSpec = tween(200))
                            },
                            label = "DiscoverCardSlide"
                        ) { card ->
                            DiscoverCardView(
                                card = card,
                                cardsLeft = remainingCards.size,
                                totalCards = initialDeckCount.coerceAtLeast(remainingCards.size),
                                showReasons = showReasons,
                                onSayHello = {
                                    commitPendingHide()
                                    cardInteractionTick++
                                    remainingCards = remainingCards.drop(1)
                                    val user = User(
                                        id = card.userId,
                                        name = card.name,
                                        avatarUrl = card.avatarUrl
                                    )
                                    onStartDM(user)
                                },
                                onNotForMe = {
                                    commitPendingHide()
                                    cardInteractionTick++
                                    val targetCard = card
                                    remainingCards = remainingCards.drop(1)
                                    lastHiddenCard = targetCard
                                    undoSecondsRemaining = DiscoverRules.UNDO_WINDOW_SECONDS

                                    pendingHideJob = coroutineScope.launch {
                                        for (s in DiscoverRules.UNDO_WINDOW_SECONDS downTo 1) {
                                            undoSecondsRemaining = s
                                            delay(1000L)
                                        }
                                        commitPendingHide()
                                    }
                                }
                            )
                        }
                        DiscoverIdleFrostOverlay(
                            cardIndex = cardIndex,
                            interactionKey = "${currentCard.userId}_$cardInteractionTick"
                        )
                    }
                }
            }
        }
    }

    if (showInfoSheet) {
        DiscoverInfoSheet(onDismiss = { showInfoSheet = false })
    }

    if (showLocalPrivacySheet) {
        LocalPrivacyToggleSheet(
            onDismiss = { showLocalPrivacySheet = false },
            onChanged = { loadDeck() }
        )
    }
}

@Composable
private fun DiscoverSkeletonCard() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("discover_skeleton_card"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(100.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )

            Box(
                modifier = Modifier
                    .size(136.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )

            Box(
                modifier = Modifier
                    .width(160.dp)
                    .height(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )

            Box(
                modifier = Modifier
                    .width(200.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        }
    }
}

@Composable
private fun DiscoverMessageState(
    title: String,
    message: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String = "discover_message_state"
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )

        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTag}_action_btn")
            ) {
                Text(text = actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalPrivacyToggleSheet(
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val state by ExperienceStore.state.collectAsState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("discover_local_privacy_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Privacy Preferences",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Show me in Discover",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "When this is off, people won't see you in Discover. You can still message and be messaged.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.shareInterestsForDiscovery,
                    onCheckedChange = { isChecked ->
                        coroutineScope.launch {
                            ExperienceStore.setShareInterestsForDiscovery(isChecked)
                            onChanged()
                        }
                    },
                    modifier = Modifier.testTag("discover_privacy_sheet_switch")
                )
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Done", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun DiscoverProfileCard(
    user: User,
    onCardClick: () -> Unit = {},
    onLikeClick: () -> Unit = {},
    onAddFriendClick: () -> Unit = {},
    onChallengeClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    DiscoverCardView(
        card = DiscoverCard(
            userId = user.id,
            name = user.name,
            avatarUrl = user.avatarUrl,
            kind = "match",
            reasons = emptyList()
        ),
        cardsLeft = 1,
        totalCards = 1,
        onSayHello = onCardClick,
        onNotForMe = {},
        modifier = modifier
    )
}


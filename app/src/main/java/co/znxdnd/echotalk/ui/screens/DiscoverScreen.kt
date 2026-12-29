package co.znxdnd.echotalk.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.interaction.AnchorRole
import co.znxdnd.echotalk.companion.interaction.InteractionAnchor
import co.znxdnd.echotalk.companion.interaction.InteractionPriorityManager
import co.znxdnd.echotalk.companion.interaction.InteractiveResponseType
import co.znxdnd.echotalk.companion.interaction.registerInteractiveElement
import co.znxdnd.echotalk.companion.physics.SurfaceMaterial
import co.znxdnd.echotalk.companion.physics.SurfaceShape
import co.znxdnd.echotalk.companion.physics.registerPhysicsSurface
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabChatDialog
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabCompanionCard
import co.znxdnd.echotalk.companion.ruby.RubyPrefsStore
import co.znxdnd.echotalk.data.discover.DiscoverCard
import co.znxdnd.echotalk.data.discover.DiscoverDeckResponse
import co.znxdnd.echotalk.data.discover.DiscoverRepository
import co.znxdnd.echotalk.data.discover.DiscoverRules
import co.znxdnd.echotalk.data.experience.ExperienceCoordinator
import co.znxdnd.echotalk.data.experience.InterestGraphRepository
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.EditProfileDialog
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.defaultFindPeopleRpc
import co.znxdnd.echotalk.ui.components.design.EChip
import co.znxdnd.echotalk.ui.components.discover.DiscoverProfileCard
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.components.visibleCountryFlag
import co.znxdnd.echotalk.ui.components.visibleCountryName
import co.znxdnd.echotalk.ui.layout.rememberAdaptiveLayoutState
import co.znxdnd.echotalk.ui.screens.profile.QrScanSheet
import co.znxdnd.echotalk.ui.theme.EchoMetrics
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import co.znxdnd.echotalk.ui.theme.specialBorderOrNull
import co.znxdnd.echotalk.ui.theme.specialCardTint
import co.znxdnd.echotalk.utils.ConversationSearchEngine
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
    aidenOverlayVisible: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val companionController = remember(context) { LivingCompanionController.getInstance(context) }
    var showRubyChat by remember { mutableStateOf(false) }
    val rubyState = remember(showRubyChat) { RubyPrefsStore.load(context) }
    val experienceCoordinator = remember(context) { ExperienceCoordinator.getInstance(context) }
    val personalizationManager = remember { PersonalizationManager.getInstance(context) }
    val personalizationConfig by personalizationManager.config.collectAsState()
    val discoverRepo = remember { DiscoverRepository.getInstance() }
    val users by repository.users.collectAsState()
    val currentUser by repository.currentUser.collectAsState()
    val settings by repository.settings.collectAsState()
    val inFlightFriendRequestIds by repository.inFlightFriendRequestIds.collectAsState()
    val declinedRequestPartnerIds by repository.declinedRequestPartnerIds.collectAsState()
    val friendRequesterIds by repository.friendRequesterIds.collectAsState()
    val discoverScope = rememberCoroutineScope()

    var deckResponse by remember { mutableStateOf<DiscoverDeckResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var deckError by remember { mutableStateOf<String?>(null) }
    var challengeTargetUser by remember { mutableStateOf<User?>(null) }
    var friendRequestConfirmTarget by remember { mutableStateOf<User?>(null) }
    var isSendingChallenge by remember { mutableStateOf(false) }
    var challengeErrorText by remember { mutableStateOf<String?>(null) }

    var selectedGender by remember {
        mutableStateOf(if (personalizationConfig.personalizationEnabled) personalizationConfig.lastDiscoverGender else "All")
    }
    var minAge by remember {
        mutableFloatStateOf(if (personalizationConfig.personalizationEnabled) personalizationConfig.lastDiscoverMinAge else 18f)
    }
    var maxAge by remember {
        mutableFloatStateOf(if (personalizationConfig.personalizationEnabled) personalizationConfig.lastDiscoverMaxAge else 35f)
    }
    var selectedCountry by remember {
        mutableStateOf(if (personalizationConfig.personalizationEnabled) personalizationConfig.lastDiscoverCountry else "All")
    }
    var searchQuery by remember {
        mutableStateOf(if (personalizationConfig.personalizationEnabled) personalizationConfig.lastDiscoverSearchQuery else "")
    }
    var showAgeFilterMenu by remember { mutableStateOf(false) }
    var showTopicsDrawer by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var profileReminderDismissed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showDeckInfoDialog by remember { mutableStateOf(false) }

    fun loadServerDeck() {
        discoverScope.launch {
            isLoading = true
            deckError = null
            discoverRepo.getDeck()
                .onSuccess { deck ->
                    deckResponse = deck
                    deckError = null
                    isLoading = false
                }
                .onFailure { err ->
                    deckResponse = null
                    deckError = err.message?.takeIf { it.isNotBlank() }
                        ?: "Could not load Discover right now. Check your connection and try again."
                    isLoading = false
                }
        }
    }

    LaunchedEffect(Unit) {
        loadServerDeck()
    }

    LaunchedEffect(selectedGender, selectedCountry, minAge, maxAge) {
        personalizationManager.setLastDiscoverFilters(selectedGender, selectedCountry, minAge, maxAge)
        if (selectedGender != "All" || selectedCountry != "All") {
            companionController.onInterestsUpdatedContext()
        }
    }

    LaunchedEffect(searchQuery) {
        personalizationManager.setLastDiscoverSearchQuery(searchQuery)
        if (searchQuery.trim().length >= 2) {
            delay(650L)
            personalizationManager.recordDiscoverSearch(searchQuery)
        }
    }

    val availableCountries = remember(users) {
        listOf("All") + users
            .filter { it.countryDeclared }
            .mapNotNull { visibleCountryName(it) }
            .distinct()
            .sorted()
    }

    // Map server deck cards to User objects and apply filters
    val deckCards = deckResponse?.cards.orEmpty()
    val usersMap = remember(users) { users.associateBy { it.id } }

    val mappedCandidates = remember(deckCards, usersMap, selectedGender, minAge, maxAge, selectedCountry, searchQuery) {
        val ageFilterAtDefault = minAge == 18f && maxAge == 35f
        deckCards.mapNotNull { card ->
            val user = usersMap[card.userId] ?: User(
                id = card.userId,
                name = card.name.ifBlank { "Explorer" },
                handle = "@${card.userId.take(8)}",
                avatarUrl = card.avatarUrl
            )
            val genderOk = selectedGender == "All" || user.gender.equals(selectedGender, ignoreCase = true)
            val ageOk = if (user.ageDeclared) {
                user.age in minAge.toInt()..maxAge.toInt()
            } else {
                ageFilterAtDefault
            }
            val countryOk = selectedCountry == "All" ||
                (user.countryDeclared && visibleCountryName(user).equals(selectedCountry, ignoreCase = true))
            if (genderOk && ageOk && countryOk) {
                val hint = if (DiscoverRules.isExploreCard(card)) {
                    DiscoverRules.EXPLORE_LABEL
                } else {
                    DiscoverRules.getVisibleReasons(card).firstOrNull()
                }
                user to hint
            } else {
                null
            }
        }
    }

    val filteredPairs = remember(mappedCandidates, searchQuery) {
        if (searchQuery.isBlank()) {
            mappedCandidates
        } else {
            val searched = ConversationSearchEngine.searchUsers(
                mappedCandidates.map { it.first },
                searchQuery,
                onlineFirst = true
            )
            val hintMap = mappedCandidates.toMap()
            searched.map { user -> user to hintMap[user] }
        }
    }

    val filteredUsers = filteredPairs.map { it.first }
    val hintByUserId = filteredPairs.mapNotNull { (user, hint) -> hint?.let { user.id to it } }.toMap()

    val initialGridPos = remember { repository.getScrollPosition("tab:discover") }
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = initialGridPos.first,
        initialFirstVisibleItemScrollOffset = initialGridPos.second
    )
    LaunchedEffect(Unit) {
        repository.scrollToTopEvents.collect { tabId ->
            if (tabId == NavTab.DISCOVER.id) {
                gridState.animateScrollToItem(0)
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            repository.saveScrollPosition(
                "tab:discover",
                gridState.firstVisibleItemIndex,
                gridState.firstVisibleItemScrollOffset
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .echoScreenBackground()
    ) {
        val focusManager = LocalFocusManager.current
        var isSearchFocused by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surface.copy(
                        alpha = co.znxdnd.echotalk.ui.screens.profile.ProfileBlurSpecs.COMPACT_BAR_SURFACE_ALPHA
                    )
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Discover",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("discover_header_title")
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = "${filteredUsers.count { it.online }} Online",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Text(
                        text = "Daily deck",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("discover_header_subtitle")
                    )
                }

                var showQrScanner by remember { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showQrScanner = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("discover_scan_qr_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Scan profile QR",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { showDeckInfoDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("discover_info_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "About Daily Deck",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { loadServerDeck() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("discover_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Deck",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (showQrScanner) {
                        QrScanSheet(
                            onProfileScanned = { scannedUsername ->
                                discoverScope.launch {
                                    val found = users.firstOrNull {
                                        it.handle.removePrefix("@").equals(scannedUsername, ignoreCase = true)
                                    } ?: defaultFindPeopleRpc(scannedUsername, 5).getOrDefault(emptyList())
                                        .firstOrNull { (it.username ?: "").equals(scannedUsername, ignoreCase = true) }
                                        ?.let { person ->
                                            User(
                                                id = person.id,
                                                name = person.displayName,
                                                handle = "@${person.username ?: scannedUsername}",
                                                avatarUrl = person.avatarUrl,
                                                isVerified = person.isVerified
                                            )
                                        }
                                    if (found != null) {
                                        onViewProfile(found)
                                    } else {
                                        android.widget.Toast.makeText(
                                            context,
                                            "No profile found for @$scannedUsername",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            onDismiss = { showQrScanner = false }
                        )
                    }
                    if (selectedGender != "All" || selectedCountry != "All" || minAge > 18f || maxAge < 35f || searchQuery.isNotBlank()) {
                        TextButton(
                            onClick = {
                                selectedGender = "All"
                                selectedCountry = "All"
                                minAge = 18f
                                maxAge = 35f
                                searchQuery = ""
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Reset", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            co.znxdnd.echotalk.ui.components.PeopleSearchBar(
                onSelectPerson = { person ->
                    val resolved = users.firstOrNull { it.id == person.id }
                        ?: User(
                            id = person.id,
                            name = person.displayName,
                            handle = person.username.orEmpty(),
                            avatarUrl = person.avatarUrl,
                            isVerified = person.isVerified
                        )
                    onViewProfile(resolved)
                },
                testTagPrefix = "discover_people_search"
            )

            // Slim Borderless Tonal Search Bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isSearchFocused) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                tonalElevation = if (isSearchFocused) 2.dp else 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = EchoMetrics.searchBarHeight)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = if (isSearchFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { isSearchFocused = it.isFocused }
                            .testTag("discover_search_input"),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search name, handle, country...",
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
            }

            if (personalizationConfig.personalizationEnabled &&
                personalizationConfig.recentDiscoverSearches.isNotEmpty() &&
                searchQuery.isBlank()
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(personalizationConfig.recentDiscoverSearches, key = { it }) { recentTerm ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { searchQuery = recentTerm }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = "Recent search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = recentTerm,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    item {
                        TextButton(
                            onClick = { personalizationManager.clearDiscoverRecentSearches() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Clear", fontSize = EchoTypeScale.minFontSize)
                        }
                    }
                }
            }
        }

        // Filter Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Single horizontally scrollable filter chip row
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_filter_chip_row"),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val genderOptions = listOf("All", "Male", "Female", "Non-Binary")
                items(genderOptions, key = { "gender_$it" }) { gender ->
                    val isSelected = selectedGender == gender
                    val label = when (gender) {
                        "Male" -> "\u2642\uFE0F Male"
                        "Female" -> "\u2640\uFE0F Female"
                        "Non-Binary" -> "\u2728 Non-Binary"
                        else -> "All Genders"
                    }
                    EChip(
                        label = label,
                        selected = isSelected,
                        onClick = { selectedGender = gender },
                        modifier = Modifier.testTag("discover_gender_chip_$gender")
                    )
                }

                item(key = "discover_age_filter_chip") {
                    EChip(
                        label = "Age: ${minAge.toInt()}–${maxAge.toInt()}",
                        selected = minAge > 18f || maxAge < 35f,
                        onClick = { showAgeFilterMenu = !showAgeFilterMenu },
                        modifier = Modifier.testTag("discover_age_filter_chip")
                    )
                }

                if (personalizationConfig.personalizationEnabled) {
                    item(key = "discover_topics_filter_chip") {
                        val selectedTopicCount = personalizationConfig.selectedInterests.size
                        EChip(
                            label = if (selectedTopicCount > 0) "Topics ($selectedTopicCount)" else "Topics",
                            selected = selectedTopicCount > 0,
                            onClick = { showTopicsDrawer = !showTopicsDrawer },
                            modifier = Modifier.testTag("discover_topics_filter_chip")
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showTopicsDrawer && personalizationConfig.personalizationEnabled) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 2.dp
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pick topics you enjoy",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (personalizationConfig.selectedInterests.isNotEmpty()) {
                                TextButton(
                                    onClick = { personalizationManager.setSelectedInterests(emptyList()) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Clear", fontSize = 10.sp)
                                }
                            }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(
                                InterestGraphRepository.CURATED_TOPICS,
                                key = { it },
                                contentType = { "discover_topic_chip" }
                            ) { topic ->
                                val active = personalizationConfig.selectedInterests.any { it.equals(topic, ignoreCase = true) }
                                FilterChip(
                                    selected = active,
                                    onClick = { experienceCoordinator.interestGraphRepository.toggleInterest(topic) },
                                    label = {
                                        Text(
                                            text = topic,
                                            fontSize = 11.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showAgeFilterMenu) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 3.dp
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Target Age Range: ${minAge.toInt()} to ${maxAge.toInt()} years",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = {
                                    minAge = 18f
                                    maxAge = 35f
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text("Reset Age", fontSize = 10.sp)
                            }
                        }

                        RangeSlider(
                            value = minAge..maxAge,
                            onValueChange = { range ->
                                minAge = range.start
                                maxAge = range.endInclusive
                            },
                            valueRange = 18f..45f,
                            steps = 26,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(
                    availableCountries,
                    key = { it },
                    contentType = { "discover_country_chip" }
                ) { country ->
                    val isSelected = selectedCountry == country
                    val flag = if (country == "All") {
                        "\uD83C\uDF10"
                    } else {
                        users.firstOrNull {
                            it.countryDeclared && visibleCountryName(it).equals(country, ignoreCase = true)
                        }?.let { visibleCountryFlag(it) }.orEmpty()
                    }
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { selectedCountry = country },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (flag.isNotBlank()) {
                                Text(text = flag, fontSize = 13.sp, maxLines = 1, softWrap = false)
                            }
                            Text(
                                text = country,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }

        val showIdentityPrompt = !profileReminderDismissed &&
            currentUser.id.isNotBlank() &&
            (!currentUser.ageDeclared || !currentUser.countryDeclared)
        AnimatedVisibility(visible = showIdentityPrompt) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showEditProfileDialog = true }
                    .testTag("discover_complete_identity_card"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Set your age and country to complete your profile.",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    IconButton(
                        onClick = { profileReminderDismissed = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("discover_complete_identity_dismiss")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss profile reminder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        val floatingBottomClearance = LocalFloatingBottomBarClearance.current

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = floatingBottomClearance),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (deckError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = floatingBottomClearance),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(specialCardTint())
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = "Connection error",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Couldn't load Discover",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = deckError ?: "Check your connection and try again.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Button(
                            onClick = { loadServerDeck() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("discover_error_retry_button")
                        ) {
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else if (filteredUsers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = floatingBottomClearance),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(specialCardTint())
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = "\uD83D\uDD0D", fontSize = 42.sp)
                        Text(
                            text = if (deckResponse?.reason == "caught_up") "You're All Caught Up!" else "No Profiles Match Filters",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (deckResponse?.reason == "caught_up") {
                                "Check back tomorrow for a fresh daily deck of recommendations."
                            } else {
                                "Try adjusting your gender, country, or age sliders to discover more members."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        } else {
            val adaptiveLayout = rememberAdaptiveLayoutState()
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(adaptiveLayout.gridColumns),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = floatingBottomClearance + 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "ruby_discover_card", contentType = "ruby_card") {
                    RubyCrossTabCompanionCard(
                        tabId = "discover",
                        rubyVisitsEnabled = rubyState.settings.rubyVisitsChats,
                        aidenOverlayVisible = aidenOverlayVisible,
                        onOpenRubyChat = { showRubyChat = true }
                    )
                }
                itemsIndexed(
                    filteredUsers,
                    key = { _, user -> user.id },
                    contentType = { _, _ -> "discover_profile_card" }
                ) { index, user ->
                    Box(
                        modifier = Modifier
                            .animateItem()
                            .viewportFadeIn(staggerIndex = index % 6, key = user.id)
                    ) {
                        val isInFlight = inFlightFriendRequestIds.contains(user.id)
                        val isDeclined = user.friendStatus == "declined" || declinedRequestPartnerIds.contains(user.id)
                        val requesterId = friendRequesterIds[user.id]
                        val isOutgoingPending = user.friendStatus == "pending" &&
                            (requesterId == null || requesterId == currentUser.id)
                        DiscoverProfileCard(
                            user = user,
                            subtleHint = hintByUserId[user.id],
                            onCardClick = { onViewProfile(user) },
                            onLikeClick = { repository.toggleLikeUser(user.id) },
                            isFriendActionInFlight = isInFlight,
                            isDeclined = isDeclined,
                            onAddFriendClick = {
                                if (isInFlight || user.isFriend || user.friendStatus == "accepted") return@DiscoverProfileCard
                                if (isOutgoingPending) {
                                    discoverScope.launch {
                                        repository.cancelFriendRequestSuspend(user.id)
                                            .onFailure { err ->
                                                android.widget.Toast.makeText(
                                                    context,
                                                    err.message ?: "Could not cancel request.",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                    }
                                } else if (settings.askBeforeFriendRequest) {
                                    friendRequestConfirmTarget = user
                                } else {
                                    discoverScope.launch {
                                        repository.sendFriendRequestSuspend(user.id, confirmedByUser = true)
                                            .onFailure { err ->
                                                android.widget.Toast.makeText(
                                                    context,
                                                    err.message ?: "Could not send request.",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                    }
                                }
                            },
                            onChallengeClick = {
                                challengeErrorText = null
                                challengeTargetUser = user
                            }
                        )
                    }
                }
            }
        }
    }

    val confirmTarget = friendRequestConfirmTarget
    if (confirmTarget != null) {
        val requesterId = friendRequesterIds[confirmTarget.id]
        val isIncomingPending = confirmTarget.friendStatus == "pending" &&
            !requesterId.isNullOrBlank() &&
            requesterId != currentUser.id
        co.znxdnd.echotalk.ui.components.FriendRequestConfirmDialog(
            targetName = confirmTarget.name,
            isIncomingPending = isIncomingPending,
            onDismiss = { friendRequestConfirmTarget = null },
            onConfirm = {
                val targetId = confirmTarget.id
                friendRequestConfirmTarget = null
                discoverScope.launch {
                    repository.sendFriendRequestSuspend(targetId, confirmedByUser = true)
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

    if (showEditProfileDialog) {
        EditProfileDialog(
            currentUser = currentUser,
            repository = repository,
            onDismiss = { showEditProfileDialog = false }
        )
    }

    val targetUser = challengeTargetUser
    if (targetUser != null) {
        co.znxdnd.echotalk.ui.components.ChessChallengeComposerDialog(
            targetTitle = "Challenge ${targetUser.name}",
            subtitle = "Casual 1v1 invite • Sent directly via DM & push",
            isSubmitting = isSendingChallenge,
            errorText = challengeErrorText,
            confirmLabel = "Send Challenge",
            onDismiss = { challengeTargetUser = null },
            onConfirm = { preset, colorPref ->
                isSendingChallenge = true
                challengeErrorText = null
                discoverScope.launch {
                    val onlineRepo = co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance()
                    val onlineReady = co.znxdnd.echotalk.data.remote.SupabaseConfig.isConfigured &&
                        !repository.isPreSignInPreviewSession.value &&
                        !repository.isOffline.value &&
                        onlineRepo.currentUserId() != null
                    val created = if (onlineReady) {
                        onlineRepo.createChallenge(
                            kind = "friend",
                            toUserId = targetUser.id,
                            baseSeconds = preset.baseSeconds,
                            incSeconds = preset.incrementSeconds,
                            colorPref = colorPref
                        ).getOrNull()
                    } else null

                    repository.sendDM(
                        recipientId = targetUser.id,
                        text = "Sent a ${preset.label} chess challenge!",
                        challengeData = co.znxdnd.echotalk.data.model.GameChallengeData(
                            gameId = "chess",
                            gameTitle = "Grandmaster Chess",
                            challenger = currentUser.name,
                            opponent = targetUser.name,
                            status = "pending",
                            challengeId = created?.id.orEmpty(),
                            challengeCode = created?.code.orEmpty(),
                            timeControlLabel = preset.label,
                            preferredColor = colorPref,
                            expiresAtMs = System.currentTimeMillis() + 5 * 60_000L,
                            kind = "friend"
                        )
                    )
                    if (created != null) {
                        onlineRepo.setPendingNavigation(
                            co.znxdnd.echotalk.data.remote.PendingChessNavigation(
                                challengeId = created.id,
                                opponentName = targetUser.name
                            )
                        )
                    }
                    isSendingChallenge = false
                    challengeTargetUser = null
                    onLaunchGameChallenge("chess", targetUser.name)
                }
            }
        )
    }

    if (showDeckInfoDialog) {
        AlertDialog(
            onDismissRequest = { showDeckInfoDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("About Daily Deck", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "EchoTalk refreshes a curated deck of people daily. Use search, gender, age, country, or topic pills to narrow your view, and tap Refresh to reload the latest deck.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showDeckInfoDialog = false },
                    modifier = Modifier.testTag("discover_info_dismiss_btn")
                ) {
                    Text("Got it", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    RubyCrossTabChatDialog(
        visible = showRubyChat,
        onDismiss = { showRubyChat = false },
        onOpenSafetyCenter = onOpenSafetyCenter
    )
}

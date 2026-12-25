package co.znxdnd.echotalk.ui.screens.communities

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.communities.CommunityRepository
import co.znxdnd.echotalk.data.communities.CommunitySummary
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunitiesScreen(
    currentUserId: String,
    onBack: () -> Unit,
    initialCommunityId: String? = null,
    modifier: Modifier = Modifier,
    onOpenSafetyCenter: (() -> Unit)? = null
) {
    val repository = remember { CommunityRepository.getInstance() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var communities by remember { mutableStateOf<List<CommunitySummary>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var selectedFilter by rememberSaveable { mutableStateOf("all") }
    var selectedCommunityId by rememberSaveable { mutableStateOf<String?>(initialCommunityId) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(initialCommunityId) {
        if (!initialCommunityId.isNullOrBlank()) {
            selectedCommunityId = initialCommunityId
        }
    }

    BackHandler(enabled = selectedCommunityId == null && !showCreateDialog) {
        onBack()
    }

    LaunchedEffect(refreshKey, currentUserId) {
        isLoading = true
        errorMessage = null
        repository.listCommunities()
            .onSuccess { list ->
                communities = list
                isLoading = false
            }
            .onFailure { err ->
                errorMessage = err.message ?: "Could not load communities."
                isLoading = false
            }
    }

    val activeDetailCommunity = remember(selectedCommunityId, communities) {
        selectedCommunityId?.let { id -> communities.firstOrNull { it.id == id } }
    }

    if (activeDetailCommunity != null) {
        CommunityDetailScreen(
            community = activeDetailCommunity,
            currentUserId = currentUserId,
            repository = repository,
            onBack = {
                selectedCommunityId = null
                refreshKey++
            },
            onMembershipChanged = {
                refreshKey++
            },
            modifier = modifier,
            onOpenSafetyCenter = onOpenSafetyCenter,
            onLeftCommunity = { left ->
                selectedCommunityId = null
                refreshKey++
                scope.launch {
                    co.znxdnd.echotalk.ui.components.showUndo(
                        hostState = snackbarHostState,
                        message = "Left ${left.name}",
                        onUndo = {
                            scope.launch {
                                repository.requestJoin(left.id)
                                refreshKey++
                            }
                        }
                    )
                }
            }
        )
        return
    }

    val filteredCommunities = remember(communities, selectedFilter) {
        when (selectedFilter) {
            "all" -> communities
            "mine" -> communities.filter { it.isActiveMember || it.isPendingMember }
            else -> communities.filter { it.category == selectedFilter }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .echoScreenBackground(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Communities",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("communities_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { showCreateDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .heightIn(min = 48.dp)
                            .testTag("communities_create_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "all") {
                    FilterChip(
                        selected = selectedFilter == "all",
                        onClick = { selectedFilter = "all" },
                        label = { Text("All") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                item(key = "mine") {
                    FilterChip(
                        selected = selectedFilter == "mine",
                        onClick = { selectedFilter = "mine" },
                        label = { Text("My Communities") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                items(CommunityMath.CATEGORIES, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedFilter == cat.id,
                        onClick = { selectedFilter = cat.id },
                        label = { Text(cat.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.widthIn(max = 420.dp)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { refreshKey++ },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
                filteredCommunities.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.widthIn(max = 420.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "No communities here yet",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Start a space around a shared interest or choose another category.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Create Community")
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredCommunities, key = { it.id }) { community ->
                            CommunityListCard(
                                community = community,
                                onOpen = {
                                    if (community.isActiveMember) {
                                        selectedCommunityId = community.id
                                    } else {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Join this community to view its feed, events, and members.")
                                        }
                                    }
                                },
                                onJoinClick = {
                                    scope.launch {
                                        repository.requestJoin(community.id)
                                            .onSuccess { status ->
                                                refreshKey++
                                                val msg = if (status == "active") {
                                                    "Joined ${community.name}"
                                                } else {
                                                    "Join request sent to ${community.name}"
                                                }
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                            .onFailure { err ->
                                                snackbarHostState.showSnackbar(err.message ?: "Could not join community.")
                                            }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCommunityDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, description, category, joinMode, onResult ->
                scope.launch {
                    repository.createCommunity(name, description, category, joinMode)
                        .onSuccess { newId ->
                            onResult(null)
                            showCreateDialog = false
                            refreshKey++
                            selectedCommunityId = newId
                        }
                        .onFailure { err ->
                            onResult(err.message ?: "Could not create community.")
                        }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommunityListCard(
    community: CommunitySummary,
    onOpen: () -> Unit,
    onJoinClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .testTag("community_card_${community.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = community.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (community.description.isNotBlank()) {
                        Text(
                            text = community.description,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = CommunityMath.categoryLabel(community.category),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (community.joinMode == "approval") Icons.Default.Lock else Icons.Default.Public,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (community.joinMode == "approval") "Approval required" else "Open",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = "${community.memberCount} ${if (community.memberCount == 1) "member" else "members"}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                when {
                    community.isActiveMember -> {
                        Button(
                            onClick = onOpen,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("community_open_${community.id}")
                        ) {
                            Text("Open")
                        }
                    }
                    community.isPendingMember -> {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("community_pending_${community.id}")
                        ) {
                            Text("Pending")
                        }
                    }
                    else -> {
                        Button(
                            onClick = onJoinClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("community_join_${community.id}")
                        ) {
                            Text(if (community.joinMode == "approval") "Request to join" else "Join")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCommunityDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, category: String, joinMode: String, onResult: (String?) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(CommunityMath.CATEGORIES.first().id) }
    var requireApproval by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text("Create Community", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("Community name") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_community_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 500) description = it },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_community_desc_input")
                )
                Text("Category", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CommunityMath.CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.id,
                            onClick = { if (!isSubmitting) selectedCategory = cat.id },
                            label = { Text(cat.label, fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Require join approval", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(
                            text = "Moderators approve new members before they can view posts.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = requireApproval,
                        onCheckedChange = { if (!isSubmitting) requireApproval = it }
                    )
                }
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.length < 3) {
                        errorText = "Community name must be at least 3 characters."
                        return@Button
                    }
                    isSubmitting = true
                    errorText = null
                    onCreate(
                        trimmed,
                        description.trim(),
                        selectedCategory,
                        if (requireApproval) "approval" else "open"
                    ) { err ->
                        isSubmitting = false
                        errorText = err
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("create_community_submit_button")
            ) {
                Text(if (isSubmitting) "Creating..." else "Create")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

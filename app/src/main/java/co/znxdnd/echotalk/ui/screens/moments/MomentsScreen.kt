package co.znxdnd.echotalk.ui.screens.moments

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabChatDialog
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabCompanionCard
import co.znxdnd.echotalk.companion.ruby.RubyPrefsStore
import co.znxdnd.echotalk.data.moments.MomentItem
import co.znxdnd.echotalk.data.moments.MomentReplyItem
import co.znxdnd.echotalk.data.moments.MomentRules
import co.znxdnd.echotalk.data.moments.MomentsRepository
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.ui.components.SafetyReportDialog
import co.znxdnd.echotalk.ui.components.actions.ActionSheet
import co.znxdnd.echotalk.ui.components.actions.ActionSheetItem
import co.znxdnd.echotalk.ui.components.collections.AddToCollectionSheet
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MomentsScreen(
    onBack: () -> Unit,
    highlightedMomentId: String? = null,
    onNavigateToSafetyCenter: (() -> Unit)? = null,
    aidenOverlayVisible: Boolean = false
) {
    val context = LocalContext.current
    val repo = remember { MomentsRepository.getInstance() }
    val supabaseRepo = remember { SupabaseSocialRepository.getInstance() }
    val companionController = remember(context) { LivingCompanionController.getInstance(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Feed, 1=Mine, 2=Archived
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var allMoments by remember { mutableStateOf<List<MomentItem>>(emptyList()) }
    var showComposer by remember { mutableStateOf(false) }
    var showRubyChat by remember { mutableStateOf(false) }
    val rubyState = remember(showRubyChat) { RubyPrefsStore.load(context) }

    var actionMoment by remember { mutableStateOf<MomentItem?>(null) }
    var deleteConfirmMoment by remember { mutableStateOf<MomentItem?>(null) }
    var repliesMoment by remember { mutableStateOf<MomentItem?>(null) }
    var saveMoment by remember { mutableStateOf<MomentItem?>(null) }
    var viewerItems by remember { mutableStateOf<List<MediaViewerItem>?>(null) }
    var reportMoment by remember { mutableStateOf<MomentItem?>(null) }
    var reportSubmitting by remember { mutableStateOf(false) }
    var reportError by remember { mutableStateOf<String?>(null) }

    suspend fun loadMoments(isPullRefresh: Boolean = false) {
        if (isPullRefresh) refreshing = true else loading = true
        errorText = null
        val res = co.znxdnd.echotalk.ui.screens.profile.retryWithBackoff(
            attempts = 2,
            initialDelayMs = 200L
        ) {
            repo.feed(limit = 60, before = null)
        }
        loading = false
        refreshing = false
        res.onSuccess { allMoments = it }
            .onFailure { errorText = it.message ?: "Could not load moments." }
    }

    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        loadMoments()
    }

    LaunchedEffect(highlightedMomentId, allMoments) {
        val targetId = highlightedMomentId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val target = allMoments.firstOrNull { it.id == targetId } ?: return@LaunchedEffect
        selectedTab = when {
            target.isMine && target.archived -> 2
            target.isMine -> 1
            else -> 0
        }
    }

    val filteredMoments = remember(allMoments, selectedTab, highlightedMomentId) {
        val base = when (selectedTab) {
            1 -> allMoments.filter { it.isMine && !it.archived }
            2 -> allMoments.filter { it.isMine && it.archived }
            else -> allMoments.filter { !it.isMine }
        }
        if (!highlightedMomentId.isNullOrBlank()) {
            val hit = base.filter { it.id == highlightedMomentId }
            val rest = base.filterNot { it.id == highlightedMomentId }
            hit + rest
        } else {
            base
        }
    }

    LaunchedEffect(highlightedMomentId, filteredMoments.size) {
        if (!highlightedMomentId.isNullOrBlank() && filteredMoments.firstOrNull()?.id == highlightedMomentId) {
            listState.animateScrollToItem(0)
        }
    }

    Scaffold(
        topBar = {
            co.znxdnd.echotalk.ui.components.EchoGlassTopBar(
                title = "Moments",
                collapsed = true,
                onBack = onBack,
                backButtonTestTag = "moments_back_btn"
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showComposer = true },
                modifier = Modifier.testTag("moments_fab_create")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New moment")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                listOf("Feed", "Mine", "Archived").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(label)
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { loadMoments(isPullRefresh = true) } },
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    loading && allMoments.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    errorText != null && allMoments.isEmpty() -> {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = errorText.orEmpty(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { scope.launch { loadMoments() } },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    filteredMoments.isEmpty() -> {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = when (selectedTab) {
                                    1 -> "You haven't posted a moment yet."
                                    2 -> "Archived moments appear here."
                                    else -> "No moments from friends right now."
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(key = "ruby_moments_card", contentType = "ruby_card") {
                                RubyCrossTabCompanionCard(
                                    tabId = "moments",
                                    rubyVisitsEnabled = rubyState.settings.rubyVisitsChats,
                                    aidenOverlayVisible = aidenOverlayVisible,
                                    onOpenRubyChat = { showRubyChat = true }
                                )
                            }
                            items(
                                items = filteredMoments,
                                key = { it.id },
                                contentType = { if (it.isMine) "own_moment" else "friend_moment" }
                            ) { moment ->
                                Box(modifier = Modifier.animateItem()) {
                                    if (moment.isMine) {
                                        val nextArchived = !moment.archived
                                        val dismissState = rememberSwipeToDismissBoxState(
                                            confirmValueChange = { value ->
                                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                                    val previous = allMoments
                                                    allMoments = allMoments.map {
                                                        if (it.id == moment.id) it.copy(archived = nextArchived) else it
                                                    }
                                                    scope.launch {
                                                        showUndoWithCommit(
                                                            hostState = snackbarHostState,
                                                            message = if (nextArchived) "Moment archived" else "Moved back to active",
                                                            onRestore = { allMoments = previous },
                                                            onCommit = {
                                                                repo.archive(moment.id, nextArchived).getOrThrow()
                                                            },
                                                            onError = { err ->
                                                                scope.launch { snackbarHostState.showSnackbar(err) }
                                                            }
                                                        )
                                                    }
                                                    true
                                                } else false
                                            }
                                        )
                                        SwipeToDismissBox(
                                            state = dismissState,
                                            enableDismissFromStartToEnd = false,
                                            backgroundContent = {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(MaterialTheme.colorScheme.secondaryContainer)
                                                        .padding(horizontal = 20.dp),
                                                    contentAlignment = Alignment.CenterEnd
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (nextArchived) Icons.Filled.Archive else Icons.Filled.Unarchive,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                        Text(
                                                            text = if (nextArchived) "Archive" else "Unarchive",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                    }
                                                }
                                            }
                                        ) {
                                            MomentCard(
                                                moment = moment,
                                                highlighted = moment.id == highlightedMomentId,
                                                repo = repo,
                                                onReact = { kind ->
                                                    scope.launch {
                                                        repo.react(moment.id, kind).onSuccess { newKind ->
                                                            allMoments = allMoments.map { item ->
                                                                if (item.id == moment.id) {
                                                                    val delta = when {
                                                                        item.myReaction == null && newKind != null -> 1
                                                                        item.myReaction != null && newKind == null -> -1
                                                                        else -> 0
                                                                    }
                                                                    item.copy(
                                                                        myReaction = newKind,
                                                                        reactionCount = (item.reactionCount + delta).coerceAtLeast(0)
                                                                    )
                                                                } else item
                                                            }
                                                        }
                                                    }
                                                },
                                                onOpenReplies = { repliesMoment = moment },
                                                onBookmark = { saveMoment = moment },
                                                onOpenMenu = { actionMoment = moment },
                                                onOpenPhoto = { url ->
                                                    viewerItems = listOf(
                                                        MediaViewerItem(
                                                            id = moment.id,
                                                            imageUrl = url,
                                                            caption = moment.body.takeIf { it.isNotBlank() },
                                                            collectionKind = "moment",
                                                            collectionRefId = moment.id
                                                        )
                                                    )
                                                }
                                            )
                                        }
                                    } else {
                                        MomentCard(
                                            moment = moment,
                                            highlighted = moment.id == highlightedMomentId,
                                            repo = repo,
                                            onReact = { kind ->
                                                scope.launch {
                                                    repo.react(moment.id, kind).onSuccess { newKind ->
                                                        allMoments = allMoments.map { item ->
                                                            if (item.id == moment.id) {
                                                                val delta = when {
                                                                    item.myReaction == null && newKind != null -> 1
                                                                    item.myReaction != null && newKind == null -> -1
                                                                    else -> 0
                                                                }
                                                                item.copy(
                                                                    myReaction = newKind,
                                                                    reactionCount = (item.reactionCount + delta).coerceAtLeast(0)
                                                                )
                                                            } else item
                                                        }
                                                    }
                                                }
                                            },
                                            onOpenReplies = { repliesMoment = moment },
                                            onBookmark = { saveMoment = moment },
                                            onOpenMenu = { actionMoment = moment },
                                            onOpenPhoto = { url ->
                                                viewerItems = listOf(
                                                    MediaViewerItem(
                                                        id = moment.id,
                                                        imageUrl = url,
                                                        caption = moment.body.takeIf { it.isNotBlank() },
                                                        collectionKind = "moment",
                                                        collectionRefId = moment.id
                                                    )
                                                )
                                            }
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

    if (showComposer) {
        MomentComposerSheet(
            onDismiss = { showComposer = false },
            onPublished = {
                showComposer = false
                companionController.onMomentSavedContext()
                scope.launch { loadMoments(isPullRefresh = true) }
            }
        )
    }

    actionMoment?.let { target ->
        val items = buildList {
            add(
                ActionSheetItem(
                    label = "Save to collection",
                    icon = Icons.Filled.BookmarkBorder,
                    onClick = { saveMoment = target }
                )
            )
            if (target.isMine) {
                val nextArchived = !target.archived
                add(
                    ActionSheetItem(
                        label = if (nextArchived) "Archive" else "Unarchive",
                        icon = if (nextArchived) Icons.Filled.Archive else Icons.Filled.Unarchive,
                        onClick = {
                            val previous = allMoments
                            allMoments = allMoments.map {
                                if (it.id == target.id) it.copy(archived = nextArchived) else it
                            }
                            scope.launch {
                                showUndoWithCommit(
                                    hostState = snackbarHostState,
                                    message = if (nextArchived) "Moment archived" else "Moment unarchived",
                                    onRestore = { allMoments = previous },
                                    onCommit = { repo.archive(target.id, nextArchived).getOrThrow() },
                                    onError = { err -> scope.launch { snackbarHostState.showSnackbar(err) } }
                                )
                            }
                        }
                    )
                )
                add(
                    ActionSheetItem(
                        label = "Delete moment",
                        icon = Icons.Filled.Delete,
                        isDestructive = true,
                        onClick = { deleteConfirmMoment = target }
                    )
                )
            } else {
                add(
                    ActionSheetItem(
                        label = "Report moment",
                        icon = Icons.Filled.Flag,
                        isDestructive = true,
                        onClick = {
                            reportError = null
                            reportMoment = target
                        }
                    )
                )
            }
        }
        ActionSheet(
            title = target.authorName,
            items = items,
            onDismiss = { actionMoment = null }
        )
    }

    deleteConfirmMoment?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmMoment = null },
            title = { Text("Delete moment?") },
            text = { Text("You can undo this for 5 seconds.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        deleteConfirmMoment = null
                        val previous = allMoments
                        allMoments = allMoments.filterNot { it.id == target.id }
                        scope.launch {
                            showUndoWithCommit(
                                hostState = snackbarHostState,
                                message = "Moment deleted",
                                onRestore = { allMoments = previous },
                                onCommit = { repo.delete(target.id, target.mediaPath).getOrThrow() },
                                onError = { err -> scope.launch { snackbarHostState.showSnackbar(err) } }
                            )
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteConfirmMoment = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    repliesMoment?.let { target ->
        MomentRepliesSheet(
            moment = target,
            onDismiss = { repliesMoment = null },
            onReplyAdded = {
                allMoments = allMoments.map {
                    if (it.id == target.id) it.copy(replyCount = it.replyCount + 1) else it
                }
            }
        )
    }

    saveMoment?.let { target ->
        AddToCollectionSheet(
            kind = "moment",
            refId = target.id,
            itemTitle = target.body.ifBlank { "Moment by ${target.authorName}" },
            onDismiss = { saveMoment = null }
        )
    }

    viewerItems?.let { list ->
        MediaViewer(
            items = list,
            onDismiss = { viewerItems = null },
            onReport = { viewerItem ->
                viewerItems = null
                val found = allMoments.firstOrNull { it.id == viewerItem.id }
                if (found != null && !found.isMine) {
                    reportMoment = found
                }
            }
        )
    }

    reportMoment?.let { target ->
        SafetyReportDialog(
            title = "Report moment",
            subtitle = "Tell us what is wrong with this moment.",
            isSubmitting = reportSubmitting,
            errorMessage = reportError,
            onDismiss = {
                if (!reportSubmitting) reportMoment = null
            },
            onSubmit = { reasonCode, note ->
                if (reportSubmitting) return@SafetyReportDialog
                reportSubmitting = true
                reportError = null
                scope.launch {
                    val res = supabaseRepo.submitSafetyReport(
                        subjectUserId = target.authorId,
                        reasonCode = reasonCode,
                        itemKind = if (target.mediaPath != null) "image" else "text",
                        itemRef = target.id,
                        itemText = note.ifBlank { target.body },
                        contextKind = "moment"
                    )
                    reportSubmitting = false
                    res.onSuccess {
                        reportMoment = null
                        val snack = snackbarHostState.showSnackbar(
                            message = "Thank you. Our team will review it.",
                            actionLabel = if (onNavigateToSafetyCenter != null) "See your reports" else null
                        )
                        if (snack == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                            onNavigateToSafetyCenter?.invoke()
                        }
                    }.onFailure { err ->
                        reportError = err.message ?: "Could not submit report."
                    }
                }
            }
        )
    }

    RubyCrossTabChatDialog(
        visible = showRubyChat,
        onDismiss = { showRubyChat = false },
        onOpenSafetyCenter = onNavigateToSafetyCenter
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MomentCard(
    moment: MomentItem,
    highlighted: Boolean,
    repo: MomentsRepository,
    onReact: (String) -> Unit,
    onOpenReplies: () -> Unit,
    onBookmark: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenPhoto: (String) -> Unit
) {
    val context = LocalContext.current
    var signedPhotoUrl by remember(moment.id, moment.mediaPath) { mutableStateOf<String?>(null) }

    LaunchedEffect(moment.mediaPath) {
        val path = moment.mediaPath
        if (!path.isNullOrBlank()) {
            repo.signedUrl(path).onSuccess { signedPhotoUrl = it }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = {},
                onLongClick = onOpenMenu
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = moment.authorName.ifBlank { "Member" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = MomentRules.formatTimeLeft(moment.expiresAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onBookmark) {
                    Icon(
                        imageVector = Icons.Filled.BookmarkBorder,
                        contentDescription = "Save to collection"
                    )
                }
                IconButton(onClick = onOpenMenu) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More actions"
                    )
                }
            }

            if (moment.body.isNotBlank()) {
                Text(
                    text = moment.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            val currentSignedUrl = signedPhotoUrl
            if (currentSignedUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(currentSignedUrl)
                        .size(1000)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Moment photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenPhoto(currentSignedUrl) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MomentRules.ALLOWED_REACTIONS.forEach { kind ->
                        val active = moment.myReaction == kind
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (active) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onReact(kind) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(MomentRules.reactionEmoji(kind))
                                if (active || moment.reactionCount > 0 && kind == MomentRules.ALLOWED_REACTIONS.first()) {
                                    // Keep clean
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    co.znxdnd.echotalk.ui.components.experience.ThankButton(
                        kind = "moment",
                        refId = moment.id,
                        isAuthor = moment.isMine
                    )
                    TextButton(
                        onClick = onOpenReplies,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChatBubbleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("${moment.replyCount}")
                    }
                }
            }

            if (moment.reactionCount > 0) {
                Text(
                    text = "${moment.reactionCount} reactions",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MomentRepliesSheet(
    moment: MomentItem,
    onDismiss: () -> Unit,
    onReplyAdded: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val repo = remember { MomentsRepository.getInstance() }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var replies by remember { mutableStateOf<List<MomentReplyItem>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var replyText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableStateOf(0) }

    LaunchedEffect(moment.id, refreshTrigger) {
        loading = true
        errorMessage = null
        val res = repo.replies(moment.id)
        if (res.isSuccess) {
            replies = res.getOrDefault(emptyList())
        } else {
            errorMessage = res.exceptionOrNull()?.message ?: "Could not load replies."
        }
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Replies",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (loading) {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (errorMessage != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { refreshTrigger++ },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Retry")
                    }
                }
            } else if (replies.isEmpty()) {
                Text(
                    text = "No replies yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(replies, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = item.authorName.ifBlank { "Member" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { if (it.length <= MomentRules.MAX_REPLY_LENGTH) replyText = it },
                    label = { Text("Write a reply") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (sending || !MomentRules.isValidReply(replyText)) return@Button
                        sending = true
                        scope.launch {
                            val res = repo.reply(moment.id, replyText)
                            sending = false
                            res.onSuccess {
                                replyText = ""
                                onReplyAdded()
                                refreshTrigger++
                            }.onFailure { err ->
                                errorMessage = err.message ?: "Could not post reply."
                            }
                        }
                    },
                    enabled = MomentRules.isValidReply(replyText) && !sending,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Send")
                }
            }
        }
    }
}

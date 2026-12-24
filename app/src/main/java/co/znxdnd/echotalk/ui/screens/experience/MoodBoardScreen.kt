package co.znxdnd.echotalk.ui.screens.experience

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.automirrored.filled.Note
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository
import co.znxdnd.echotalk.data.experience.MoodBoardItem
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.specialCardTint
import co.znxdnd.echotalk.ui.theme.specialScreenBackground
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MoodBoardScreen(
    friendId: String,
    friendName: String,
    currentUserId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repo = remember { ExperienceFeaturesRepository.getInstance() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var visible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var boardId by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<MoodBoardItem>>(emptyList()) }
    var disabledMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showAddSheet by remember { mutableStateOf(false) }
    var textEntryKind by remember { mutableStateOf<String?>(null) } // "song" or "note"
    var textDraft by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var pendingRemoveJob by remember { mutableStateOf<Job?>(null) }
    var pendingRemoveItem by remember { mutableStateOf<MoodBoardItem?>(null) }

    fun commitPendingRemove() {
        val item = pendingRemoveItem ?: return
        pendingRemoveJob?.cancel()
        pendingRemoveJob = null
        pendingRemoveItem = null
        scope.launch { repo.removeMoodBoardItem(item.id) }
    }

    fun loadBoard() {
        scope.launch {
            isLoading = true
            errorMessage = null
            disabledMessage = null
            val boardResult = repo.getOrCreateMoodBoard(friendId)
            boardResult.onSuccess { id ->
                boardId = id
                repo.listMoodBoardItems(id)
                    .onSuccess { list ->
                        items = list
                        isLoading = false
                    }
                    .onFailure { err ->
                        errorMessage = err.message ?: "Could not load your board."
                        isLoading = false
                    }
            }.onFailure { err ->
                val msg = err.message.orEmpty().lowercase()
                if (msg.contains("turn") || msg.contains("off") || msg.contains("disabled")) {
                    disabledMessage = "This friend has turned off mood boards."
                } else {
                    errorMessage = err.message ?: "Could not open your board."
                }
                isLoading = false
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val activeBoard = boardId ?: return@rememberLauncherForActivityResult
        if (uri != null && currentUserId.isNotBlank()) {
            isBusy = true
            scope.launch {
                repo.addMoodBoardPhotoItem(context, activeBoard, currentUserId, uri)
                    .onSuccess { loadBoard() }
                    .onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Could not add photo.")
                    }
                isBusy = false
            }
        }
    }

    LaunchedEffect(friendId) {
        visible = true
        loadBoard()
    }

    DisposableEffect(Unit) {
        onDispose { commitPendingRemove() }
    }

    val screenBg = specialScreenBackground(MaterialTheme.colorScheme.background)
    val isSpecial = activeSpecialPalette() != null
    val cardColor = if (isSpecial) specialCardTint() else MaterialTheme.colorScheme.surfaceVariant
    val primaryText = activeSpecialTextPrimary()
    val secondaryText = activeSpecialTextSecondary()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("mood_board_screen"),
        containerColor = screenBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            val part4Store = remember(context) { co.znxdnd.echotalk.data.experience.ExperiencePart4Store.getInstance(context) }
            val part4Toggles by part4Store.toggleStates.collectAsState()
            val canExportBoardImage = part4Toggles[co.znxdnd.echotalk.data.experience.Part4ToggleKeys.MOOD_BOARD_IMAGE_EXPORT] == true

            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Our board",
                            color = primaryText,
                            fontWeight = FontWeight.SemiBold
                        )
                        val privacyLabel = if (friendName.isNotBlank()) {
                            "Private board • Between you and $friendName"
                        } else {
                            "Private board • Just between the two of you"
                        }
                        Text(
                            text = privacyLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryText,
                            modifier = Modifier.testTag("mood_board_privacy_subtitle")
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mood_board_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = primaryText
                        )
                    }
                },
                actions = {
                    if (canExportBoardImage) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        val file = co.znxdnd.echotalk.utils.MoodBoardBitmapExporter.exportMoodBoardToPngFile(
                                            context = context,
                                            friendName = friendName,
                                            items = items
                                        )
                                        val intent = co.znxdnd.echotalk.utils.MoodBoardBitmapExporter.createShareIntent(
                                            context = context,
                                            file = file,
                                            friendName = friendName
                                        )
                                        context.startActivity(android.content.Intent.createChooser(intent, "Share board image"))
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(err.message ?: "Could not export board image.")
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mood_board_export_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share board as image",
                                tint = primaryText
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = screenBg)
            )
        },
        floatingActionButton = {
            if (boardId != null && disabledMessage == null) {
                FloatingActionButton(
                    onClick = { showAddSheet = true },
                    modifier = Modifier.testTag("mood_board_add_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add to board")
                }
            }
        }
    ) { padding ->
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 12 }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> CircularProgressIndicator()
                    disabledMessage != null -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardColor,
                            modifier = Modifier
                                .padding(24.dp)
                                .testTag("mood_board_disabled_card")
                        ) {
                            Text(
                                text = disabledMessage ?: "",
                                style = MaterialTheme.typography.bodyLarge,
                                color = primaryText,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                    errorMessage != null -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(text = errorMessage ?: "", color = primaryText)
                            Button(
                                onClick = { loadBoard() },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) { Text("Retry") }
                        }
                    }
                    items.isEmpty() -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardColor,
                            modifier = Modifier
                                .padding(24.dp)
                                .testTag("mood_board_empty_state")
                        ) {
                            Text(
                                text = "Your board is empty. Add something that makes you think of them.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = primaryText,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(items, key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = cardColor,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {},
                                            onLongClick = {
                                                if (!item.isMine) return@combinedClickable
                                                commitPendingRemove()
                                                items = items.filterNot { it.id == item.id }
                                                pendingRemoveItem = item
                                                pendingRemoveJob = scope.launch {
                                                    delay(ExperienceFeatureRules.UNDO_WINDOW_MS)
                                                    commitPendingRemove()
                                                }
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Removed from board.",
                                                        actionLabel = "Undo",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        pendingRemoveJob?.cancel()
                                                        pendingRemoveJob = null
                                                        pendingRemoveItem = null
                                                        items = listOf(item) + items
                                                    }
                                                }
                                            }
                                        )
                                        .testTag("mood_board_item_${item.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (item.kind == "photo" && !item.signedUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = item.signedUrl,
                                                contentDescription = item.textValue ?: "Board photo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(220.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            val icon = when (item.kind) {
                                                "photo" -> Icons.Default.Photo
                                                "song" -> Icons.Default.MusicNote
                                                else -> Icons.AutoMirrored.Filled.Note
                                            }
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = item.kind,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = when (item.kind) {
                                                    "photo" -> "Photo"
                                                    "song" -> "Song"
                                                    else -> "Note"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = secondaryText
                                            )
                                        }
                                        if (!item.textValue.isNullOrBlank()) {
                                            Text(
                                                text = item.textValue,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = primaryText
                                            )
                                        }
                                        Text(
                                            text = if (item.isMine) "Added by you · Hold to remove" else "Added by ${item.addedByName.ifBlank { "friend" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = secondaryText
                                        )
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(72.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Add to your board",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(
                    onClick = {
                        showAddSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("mood_board_add_photo_btn")
                ) {
                    Icon(Icons.Default.Photo, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Photo")
                }
                OutlinedButton(
                    onClick = {
                        showAddSheet = false
                        textDraft = ""
                        textEntryKind = "song"
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("mood_board_add_song_btn")
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Song")
                }
                OutlinedButton(
                    onClick = {
                        showAddSheet = false
                        textDraft = ""
                        textEntryKind = "note"
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("mood_board_add_note_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Note, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Note")
                }
            }
        }
    }

    if (textEntryKind != null) {
        val kind = textEntryKind ?: "note"
        ModalBottomSheet(
            onDismissRequest = { textEntryKind = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (kind == "song") "Add a song" else "Add a note",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { if (it.length <= ExperienceFeatureRules.MOOD_BOARD_MAX_TEXT) textDraft = it },
                    label = { Text(if (kind == "song") "Title and artist" else "Your note") },
                    supportingText = { Text("${textDraft.length} / ${ExperienceFeatureRules.MOOD_BOARD_MAX_TEXT}") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val activeBoard = boardId ?: return@Button
                        isBusy = true
                        scope.launch {
                            repo.addMoodBoardTextItem(activeBoard, kind, textDraft)
                                .onSuccess {
                                    textEntryKind = null
                                    textDraft = ""
                                    loadBoard()
                                }
                                .onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Could not add item.")
                                }
                            isBusy = false
                        }
                    },
                    enabled = textDraft.isNotBlank() && !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Save")
                }
            }
        }
    }
}

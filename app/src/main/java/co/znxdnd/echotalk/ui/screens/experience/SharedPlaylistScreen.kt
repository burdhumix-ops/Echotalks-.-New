package co.znxdnd.echotalk.ui.screens.experience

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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository
import co.znxdnd.echotalk.data.experience.SharedPlaylistItem
import co.znxdnd.echotalk.ui.components.MusicPickerSheet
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
fun SharedPlaylistScreen(
    friendId: String,
    friendName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val repo = remember { ExperienceFeaturesRepository.getInstance() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var visible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var playlistId by remember { mutableStateOf<String?>(null) }
    var tracks by remember { mutableStateOf<List<SharedPlaylistItem>>(emptyList()) }
    var disabledMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPicker by remember { mutableStateOf(false) }

    var pendingRemoveJob by remember { mutableStateOf<Job?>(null) }
    var pendingRemoveItem by remember { mutableStateOf<SharedPlaylistItem?>(null) }

    fun commitPendingRemove() {
        val item = pendingRemoveItem ?: return
        pendingRemoveJob?.cancel()
        pendingRemoveJob = null
        pendingRemoveItem = null
        scope.launch { repo.removeSharedPlaylistTrack(item.id) }
    }

    fun loadPlaylist() {
        scope.launch {
            isLoading = true
            errorMessage = null
            disabledMessage = null
            repo.getOrCreateSharedPlaylist(friendId)
                .onSuccess { id ->
                    playlistId = id
                    repo.listSharedPlaylistItems(id)
                        .onSuccess { list ->
                            tracks = list
                            isLoading = false
                        }
                        .onFailure { err ->
                            errorMessage = err.message ?: "Could not load playlist."
                            isLoading = false
                        }
                }
                .onFailure { err ->
                    val msg = err.message.orEmpty().lowercase()
                    if (msg.contains("turn") || msg.contains("off") || msg.contains("disabled")) {
                        disabledMessage = "This friend has turned off shared playlists."
                    } else {
                        errorMessage = err.message ?: "Could not open playlist."
                    }
                    isLoading = false
                }
        }
    }

    LaunchedEffect(friendId) {
        visible = true
        loadPlaylist()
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
            .testTag("shared_playlist_screen"),
        containerColor = screenBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Our playlist",
                            color = primaryText,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (friendName.isNotBlank()) {
                            Text(
                                text = friendName,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryText
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("shared_playlist_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = primaryText
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = screenBg)
            )
        },
        floatingActionButton = {
            if (playlistId != null && disabledMessage == null) {
                FloatingActionButton(
                    onClick = { showPicker = true },
                    modifier = Modifier.testTag("shared_playlist_add_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add track")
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
                            modifier = Modifier.padding(24.dp)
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
                                onClick = { loadPlaylist() },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("shared_playlist_retry_btn")
                            ) { Text("Retry") }
                        }
                    }
                    tracks.isEmpty() -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardColor,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Your shared playlist is empty. Add a track from the music catalogue.",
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
                            items(tracks, key = { it.id }) { item ->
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
                                                tracks = tracks.filterNot { it.id == item.id }
                                                pendingRemoveItem = item
                                                pendingRemoveJob = scope.launch {
                                                    delay(ExperienceFeatureRules.UNDO_WINDOW_MS)
                                                    commitPendingRemove()
                                                }
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Removed track.",
                                                        actionLabel = "Undo",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        pendingRemoveJob?.cancel()
                                                        pendingRemoveJob = null
                                                        pendingRemoveItem = null
                                                        tracks = listOf(item) + tracks
                                                    }
                                                }
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MusicNote,
                                            contentDescription = "Track",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = primaryText
                                            )
                                            Text(
                                                text = if (item.isMine) "Added by you · Hold to remove" else "Added by ${item.addedByName.ifBlank { "friend" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = secondaryText
                                            )
                                        }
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

    if (showPicker) {
        MusicPickerSheet(
            onDismiss = { showPicker = false },
            onTrackSelected = { track ->
                showPicker = false
                val activePlaylist = playlistId ?: return@MusicPickerSheet
                val validation = ExperienceFeatureRules.validatePlaylistTrack(track.videoId, tracks.size)
                if (validation != null) {
                    scope.launch { snackbarHostState.showSnackbar(validation) }
                    return@MusicPickerSheet
                }
                scope.launch {
                    repo.addSharedPlaylistTrack(activePlaylist, track.videoId, track.title)
                        .onSuccess { loadPlaylist() }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Could not add track.")
                        }
                }
            }
        )
    }
}

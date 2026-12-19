package co.znxdnd.echotalk.ui.screens.albums

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.albums.AlbumPhoto
import co.znxdnd.echotalk.data.albums.AlbumRules
import co.znxdnd.echotalk.data.albums.AlbumsRepository
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.ui.components.actions.ActionSheet
import co.znxdnd.echotalk.ui.components.actions.ActionSheetItem
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AlbumDetailScreen(
    album: ProfileAlbum,
    ownerUserId: String,
    isOwnAlbum: Boolean,
    onBack: () -> Unit,
    onChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val repo = remember { AlbumsRepository.getInstance() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var currentAlbum by remember { mutableStateOf(album) }
    var signedUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var pendingAddUri by remember { mutableStateOf<Uri?>(null) }
    var captionInput by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var actionPhoto by remember { mutableStateOf<AlbumPhoto?>(null) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }

    suspend fun refreshAlbum() {
        repo.albumsFor(ownerUserId).onSuccess { list ->
            list.firstOrNull { it.id == currentAlbum.id }?.let { currentAlbum = it }
        }
    }

    LaunchedEffect(currentAlbum.photos) {
        val nextUrls = signedUrls.toMutableMap()
        currentAlbum.photos.forEach { photo ->
            if (photo.mediaPath.isNotBlank() && !nextUrls.containsKey(photo.id)) {
                repo.signedUrl(photo.mediaPath).onSuccess { nextUrls[photo.id] = it }
            }
        }
        signedUrls = nextUrls
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingAddUri = uri
            captionInput = ""
        }
    }

    fun removePhotoWithUndo(photo: AlbumPhoto) {
        val previousAlbum = currentAlbum
        currentAlbum = currentAlbum.copy(photos = currentAlbum.photos.filterNot { it.id == photo.id })
        scope.launch {
            showUndoWithCommit(
                hostState = snackbarHostState,
                message = "Photo removed",
                onRestore = { currentAlbum = previousAlbum },
                onCommit = {
                    repo.removePhoto(photo.id, photo.mediaPath).getOrThrow()
                    onChanged()
                },
                onError = { err -> scope.launch { snackbarHostState.showSnackbar(err) } }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentAlbum.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (isOwnAlbum && AlbumRules.canAddPhoto(currentAlbum.photos.size)) {
                FloatingActionButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("album_add_photo_fab")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Add photo")
                }
            }
        }
    ) { innerPadding ->
        if (currentAlbum.photos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isOwnAlbum) "Tap Add photo to put pictures in this album." else "No photos in this album yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                itemsIndexed(currentAlbum.photos, key = { _, p -> p.id }) { idx, photo ->
                    val url = signedUrls[photo.id]
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = { if (url != null) viewerStartIndex = idx },
                                onLongClick = { if (isOwnAlbum) actionPhoto = photo }
                            )
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                if (url != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(url)
                                            .size(400)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = photo.caption ?: "Album photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                }
                                if (isOwnAlbum) {
                                    IconButton(
                                        onClick = { actionPhoto = photo },
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.MoreVert,
                                            contentDescription = "Photo actions",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            if (!photo.caption.isNullOrBlank()) {
                                Text(
                                    text = photo.caption,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingAddUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { if (!uploading) pendingAddUri = null },
            title = { Text("Add caption") },
            text = {
                OutlinedTextField(
                    value = captionInput,
                    onValueChange = { if (it.length <= AlbumRules.MAX_CAPTION_LENGTH) captionInput = it },
                    label = { Text("Caption (optional)") },
                    singleLine = true,
                    supportingText = { Text("${captionInput.length}/${AlbumRules.MAX_CAPTION_LENGTH}") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (uploading) return@Button
                        uploading = true
                        scope.launch {
                            val res = repo.addPhoto(context, currentAlbum.id, uri, captionInput)
                            uploading = false
                            res.onSuccess {
                                pendingAddUri = null
                                refreshAlbum()
                                onChanged()
                            }.onFailure { err ->
                                pendingAddUri = null
                                snackbarHostState.showSnackbar(err.message ?: "Could not add photo.")
                            }
                        }
                    },
                    enabled = !uploading,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (uploading) "Adding..." else "Add photo")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingAddUri = null },
                    enabled = !uploading,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    actionPhoto?.let { photo ->
        ActionSheet(
            title = photo.caption?.ifBlank { "Photo" } ?: "Photo",
            items = listOf(
                ActionSheetItem(
                    label = "Remove photo",
                    icon = Icons.Filled.Delete,
                    isDestructive = true,
                    onClick = { removePhotoWithUndo(photo) }
                )
            ),
            onDismiss = { actionPhoto = null }
        )
    }

    viewerStartIndex?.let { startIdx ->
        val viewerList = currentAlbum.photos.mapNotNull { photo ->
            val u = signedUrls[photo.id] ?: return@mapNotNull null
            MediaViewerItem(
                id = photo.id,
                imageUrl = u,
                caption = photo.caption,
                collectionKind = "profile",
                collectionRefId = ownerUserId
            )
        }
        if (viewerList.isNotEmpty()) {
            MediaViewer(
                items = viewerList,
                initialIndex = startIdx.coerceIn(0, viewerList.lastIndex),
                onDismiss = { viewerStartIndex = null }
            )
        } else {
            viewerStartIndex = null
        }
    }
}

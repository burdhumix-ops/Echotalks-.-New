package co.znxdnd.echotalk.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.WindowManager
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.exifinterface.media.ExifInterface
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.model.StoryItem
import co.znxdnd.echotalk.data.model.StoryMediaType
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.StoriesRepository
import co.znxdnd.echotalk.data.stories.DriveService
import co.znxdnd.echotalk.data.stories.PreparedMedia
import co.znxdnd.echotalk.data.stories.PrepareResult
import co.znxdnd.echotalk.data.stories.StoryMediaPipeline
import co.znxdnd.echotalk.data.stories.StoryQuality
import co.znxdnd.echotalk.data.stories.StoryRules
import co.znxdnd.echotalk.data.stories.StoryUploader
import co.znxdnd.echotalk.data.stories.StoryVisibility
import co.znxdnd.echotalk.data.stories.UploadState
import co.znxdnd.echotalk.ui.theme.specialScreenBackground
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.PlayArrow
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private data class QueuedStoryDraft(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val isVideo: Boolean = false,
    val durationMs: Long = 0L,
    val hasLocation: Boolean = false,
    val removeLocation: Boolean = true,
    val quality: StoryQuality = StoryQuality.ORIGINAL,
    val prepared: PreparedMedia? = null,
    val isPreparing: Boolean = false,
    val prepareError: String? = null
)

@Composable
fun StoryComposerSheet(
    storiesRepository: StoriesRepository,
    currentUser: User,
    knownUsers: List<User>,
    onPosted: (StoryItem) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var drafts by remember { mutableStateOf<List<QueuedStoryDraft>>(emptyList()) }
    var activeDraftIndex by remember { mutableStateOf(0) }
    var editingDraftId by remember { mutableStateOf<String?>(null) }

    var selectedQuality by remember { mutableStateOf(StoryQuality.ORIGINAL) }
    var selectedVisibility by remember { mutableStateOf(StoryVisibility.FRIENDS) }
    var caption by remember { mutableStateOf("") }
    val selectedStickers = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var selectedAudioTrack by remember { mutableStateOf<String?>(null) }
    var showConsentDialog by remember { mutableStateOf(false) }
    var batchTotalCount by remember { mutableStateOf(0) }
    var batchCompletedCount by remember { mutableStateOf(0) }
    var isBatchActive by remember { mutableStateOf(false) }

    val activeDraft = drafts.getOrNull(activeDraftIndex.coerceIn(0, (drafts.size - 1).coerceAtLeast(0)))
    val selectedUri = activeDraft?.uri
    val isVideo = activeDraft?.isVideo ?: false
    val videoDurationMs = activeDraft?.durationMs ?: 0L
    val mediaHasLocation = activeDraft?.hasLocation ?: false
    val removeLocation = activeDraft?.removeLocation ?: true
    val preparedMedia = activeDraft?.prepared
    val isPreparing = drafts.any { it.isPreparing }
    val prepareError = activeDraft?.prepareError

    val uploadState by StoryUploader.state.collectAsState()
    val isUploading = isBatchActive || uploadState is UploadState.Uploading || uploadState is UploadState.Preparing

    // Keep screen on while uploading
    DisposableEffect(isUploading) {
        if (isUploading) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    fun cleanupAllDrafts() {
        drafts.forEach { it.prepared?.file?.delete() }
        drafts = emptyList()
    }

    fun updateDraft(draftId: String, transform: (QueuedStoryDraft) -> QueuedStoryDraft) {
        drafts = drafts.map { if (it.id == draftId) transform(it) else it }
    }

    fun prepareSingleDraft(draftId: String, uri: Uri, isVid: Boolean, qual: StoryQuality, remLoc: Boolean) {
        val oldFile = drafts.firstOrNull { it.id == draftId }?.prepared?.file
        oldFile?.delete()
        updateDraft(draftId) {
            it.copy(
                uri = uri,
                isVideo = isVid,
                quality = qual,
                removeLocation = remLoc,
                prepared = null,
                isPreparing = true,
                prepareError = null
            )
        }
        scope.launch {
            val res = if (isVid) {
                StoryMediaPipeline.prepareVideo(context, uri, qual, remLoc)
            } else {
                StoryMediaPipeline.preparePhoto(context, uri, qual, remLoc)
            }
            when (res) {
                is PrepareResult.Success -> {
                    updateDraft(draftId) {
                        it.copy(prepared = res.media, isPreparing = false, prepareError = null)
                    }
                }
                is PrepareResult.Error -> {
                    updateDraft(draftId) {
                        it.copy(isPreparing = false, prepareError = res.message)
                    }
                }
            }
        }
    }

    fun startBatchOrNextUpload() {
        val act = activity ?: return
        val readyList = drafts.filter { it.prepared != null }
        val nextDraft = readyList.firstOrNull() ?: return
        val nextReady = nextDraft.prepared ?: return
        if (!isBatchActive) {
            isBatchActive = true
            batchTotalCount = readyList.size
            batchCompletedCount = 0
        }
        StoryUploader.uploadStory(
            activity = act,
            preparedMedia = nextReady,
            caption = caption,
            quality = nextDraft.quality,
            visibility = selectedVisibility
        )
    }

    val consentAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && activity != null) {
            scope.launch {
                when (DriveService.authorize(activity)) {
                    is DriveService.Auth.Token -> {
                        DriveService.setConnected(context, true)
                        DriveService.setConsentSeen(context)
                        showConsentDialog = false
                        startBatchOrNextUpload()
                    }
                    else -> {
                        isBatchActive = false
                        StoryUploader.resetState()
                        activeDraft?.let { d ->
                            updateDraft(d.id) { it.copy(prepareError = "Connect Google Drive to post stories.") }
                        }
                    }
                }
            }
        } else {
            isBatchActive = false
            StoryUploader.resetState()
        }
    }

    LaunchedEffect(uploadState) {
        when (val s = uploadState) {
            is UploadState.Posted -> {
                storiesRepository.refreshStories(knownUsers = knownUsers, currentUser = currentUser)
                val uploadedDraft = drafts.firstOrNull { it.prepared != null }
                val uploadedPrepared = uploadedDraft?.prepared
                val posted = storiesRepository.storyGroups.value
                    .flatMap { it.stories }
                    .firstOrNull { it.id == s.storyId }
                    ?: StoryItem(
                        id = s.storyId,
                        ownerId = currentUser.id,
                        driveFileId = "",
                        mediaType = if (uploadedDraft?.isVideo == true) StoryMediaType.VIDEO else StoryMediaType.IMAGE,
                        mimeType = uploadedPrepared?.mimeType ?: "image/jpeg",
                        width = uploadedPrepared?.width ?: 0,
                        height = uploadedPrepared?.height ?: 0,
                        durationMs = uploadedPrepared?.durationMs ?: 5000,
                        caption = caption.take(200).takeIf { it.isNotBlank() },
                        createdAtMillis = System.currentTimeMillis(),
                        expiresAtMillis = System.currentTimeMillis() + 24 * 60 * 60 * 1000L,
                        quality = selectedQuality.stored,
                        visibility = selectedVisibility.stored,
                        sizeBytes = uploadedPrepared?.sizeBytes,
                        stickers = selectedStickers.toList(),
                        audioTrackTitle = selectedAudioTrack
                    )
                if (uploadedDraft != null) {
                    uploadedDraft.prepared?.file?.delete()
                    drafts = drafts.filterNot { it.id == uploadedDraft.id }
                    activeDraftIndex = activeDraftIndex.coerceIn(0, (drafts.size - 1).coerceAtLeast(0))
                }
                batchCompletedCount += 1
                StoryUploader.resetState()

                val nextReadyDraft = drafts.firstOrNull { it.prepared != null }
                val nextPrepared = nextReadyDraft?.prepared
                if (nextReadyDraft != null && nextPrepared != null && activity != null) {
                    StoryUploader.uploadStory(
                        activity = activity,
                        preparedMedia = nextPrepared,
                        caption = caption,
                        quality = nextReadyDraft.quality,
                        visibility = selectedVisibility
                    )
                } else {
                    isBatchActive = false
                    cleanupAllDrafts()
                    onPosted(posted)
                }
            }
            is UploadState.NeedsConsent -> {
                consentAuthLauncher.launch(IntentSenderRequest.Builder(s.intent).build())
            }
            is UploadState.Failed -> {
                isBatchActive = false
            }
            else -> {}
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            if (uploadState is UploadState.Failed) StoryUploader.resetState()
            val available = (5 - drafts.size).coerceAtLeast(0)
            val chosen = if (drafts.isEmpty()) uris.take(5) else uris.take(available)
            if (chosen.isEmpty()) return@rememberLauncherForActivityResult

            val firstNewIdx = drafts.size
            val newDrafts = chosen.map { uri ->
                val mime = context.contentResolver.getType(uri).orEmpty()
                val isVid = mime.startsWith("video/") || MediaImportFormatting.isVideoReference(uri.toString())
                QueuedStoryDraft(
                    uri = uri,
                    isVideo = isVid,
                    quality = selectedQuality,
                    removeLocation = true,
                    isPreparing = true
                )
            }
            drafts = drafts + newDrafts
            activeDraftIndex = if (firstNewIdx == 0) 0 else firstNewIdx

            newDrafts.forEach { d ->
                scope.launch {
                    val inspected = withContext(Dispatchers.IO) {
                        var hasLoc = false
                        var dur = 0L
                        if (d.isVideo) {
                            val r = MediaMetadataRetriever()
                            try {
                                r.setDataSource(context, d.uri)
                                dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                                val loc = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
                                hasLoc = !loc.isNullOrBlank()
                            } catch (_: Exception) {
                            } finally {
                                runCatching { r.release() }
                            }
                        } else {
                            try {
                                context.contentResolver.openInputStream(d.uri)?.use { stream ->
                                    val tempFile = File(context.cacheDir, "probe_exif_${System.currentTimeMillis()}_${d.id.take(4)}")
                                    tempFile.outputStream().use { stream.copyTo(it) }
                                    val exif = ExifInterface(tempFile.absolutePath)
                                    val lat = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)
                                    val lon = exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE)
                                    hasLoc = !lat.isNullOrBlank() || !lon.isNullOrBlank()
                                    tempFile.delete()
                                }
                            } catch (_: Exception) {
                            }
                        }
                        dur to hasLoc
                    }

                    val (dur, hasLoc) = inspected
                    updateDraft(d.id) { it.copy(durationMs = dur, hasLocation = hasLoc) }
                    if (d.isVideo && dur > StoryRules.MAX_VIDEO_MS) {
                        updateDraft(d.id) {
                            it.copy(isPreparing = false, prepareError = "Videos can be up to 90 seconds.")
                        }
                    } else {
                        prepareSingleDraft(d.id, d.uri, d.isVideo, selectedQuality, true)
                    }
                }
            }
        }
    }

    // Consent dialog
    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text("Google Drive Storage", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "EchoTalks saves your stories in a folder called EchoTalks Stories in your Google Drive. Stories shared with friends or the public can be opened by anyone who has the link. Only-me stories are never shared. You can see and delete these files from Storage settings at any time."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (activity != null) {
                            scope.launch {
                                when (val auth = DriveService.authorize(activity)) {
                                    is DriveService.Auth.Token -> {
                                        DriveService.setConnected(context, true)
                                        DriveService.setConsentSeen(context)
                                        showConsentDialog = false
                                        startBatchOrNextUpload()
                                    }
                                    is DriveService.Auth.NeedsConsent -> {
                                        consentAuthLauncher.launch(
                                            IntentSenderRequest.Builder(auth.intent).build()
                                        )
                                    }
                                    is DriveService.Auth.Failed -> {
                                        showConsentDialog = false
                                        activeDraft?.let { d ->
                                            updateDraft(d.id) { it.copy(prepareError = "Connect Google Drive to post stories.") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showConsentDialog = false
                    cleanupAllDrafts()
                    onDismiss()
                }) {
                    Text("Not now")
                }
            }
        )
    }

    val editDraft = drafts.firstOrNull { it.id == editingDraftId }
    if (editDraft != null) {
        val kind = if (editDraft.isVideo) {
            co.znxdnd.echotalk.data.editor.EditorMediaKind.VIDEO
        } else {
            co.znxdnd.echotalk.data.editor.EditorMediaKind.PHOTO
        }
        co.znxdnd.echotalk.ui.screens.editor.EditorScreenDialog(
            initialUri = editDraft.uri,
            mediaKind = kind,
            purpose = "story",
            primaryActionLabel = "Apply",
            onExportComplete = { renderedPath, _, _ ->
                val editedUri = Uri.fromFile(File(renderedPath))
                prepareSingleDraft(editDraft.id, editedUri, editDraft.isVideo, editDraft.quality, editDraft.removeLocation)
                editingDraftId = null
            },
            onDismiss = { editingDraftId = null }
        )
    }

    Dialog(
        onDismissRequest = {
            if (!isUploading) {
                cleanupAllDrafts()
                if (uploadState is UploadState.Failed) StoryUploader.resetState()
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = specialScreenBackground(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (!isUploading) {
                                cleanupAllDrafts()
                                if (uploadState is UploadState.Failed) StoryUploader.resetState()
                                onDismiss()
                            }
                        },
                        enabled = !isUploading,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("story_composer_close")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Story composer")
                    }

                    Text(
                        text = "New Story",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.size(48.dp))
                }

                // Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Media Preview Carousel
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF0A0F1C)),
                        contentAlignment = Alignment.Center
                    ) {
                        val ready = preparedMedia
                        when {
                            activeDraft?.isPreparing == true -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "Preparing media...",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            ready != null && ready.mediaType == "image" -> {
                                AsyncImage(
                                    model = ready.file,
                                    contentDescription = "Story image preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            ready != null && ready.mediaType == "video" -> {
                                StoryLocalVideoPreview(
                                    file = ready.file,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = "Share stories to your profile",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Pick up to 5 photos or videos • Stored securely in Google Drive",
                                        color = Color.White.copy(alpha = 0.65f),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        if (activeDraft != null && !activeDraft.isVideo && !activeDraft.isPreparing && !isUploading) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Black.copy(alpha = 0.64f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { editingDraftId = activeDraft.id }
                                    .testTag("story_edit_studio_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("Studio", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        // Overlay Active Stickers
                        if (selectedStickers.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                selectedStickers.forEach { sticker ->
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { selectedStickers.remove(sticker) }
                                            .testTag("story_composer_preview_sticker_$sticker")
                                    ) {
                                        Text(
                                            text = sticker,
                                            fontSize = 28.sp,
                                            modifier = Modifier.padding(6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Overlay Active Audio Track
                        if (selectedAudioTrack != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.75f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedAudioTrack = null }
                                    .testTag("story_composer_preview_audio_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Audiotrack,
                                        contentDescription = null,
                                        tint = Color(0xFF67E8F9),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = selectedAudioTrack.orEmpty(),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove audio",
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Multi-story Filmstrip Rail
                    if (drafts.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(drafts, key = { _, d -> d.id }) { idx, d ->
                                val isSel = idx == activeDraftIndex
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF0F172A))
                                        .border(
                                            width = if (isSel) 2.dp else 1.dp,
                                            color = if (isSel) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable(!isUploading) { activeDraftIndex = idx }
                                ) {
                                    AsyncImage(
                                        model = if (d.isVideo) d.uri else (d.prepared?.file ?: d.uri),
                                        contentDescription = "Story ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (d.isVideo) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .align(Alignment.Center)
                                        )
                                    }
                                    if (d.isPreparing) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.45f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .minimumInteractiveComponentSize()
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .clickable(!isUploading) {
                                                d.prepared?.file?.delete()
                                                drafts = drafts.filterNot { it.id == d.id }
                                                activeDraftIndex = activeDraftIndex.coerceIn(0, (drafts.size - 1).coerceAtLeast(0))
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove story", tint = Color.White, modifier = Modifier.size(11.dp))
                                    }
                                }
                            }
                            if (drafts.size < 5 && !isUploading) {
                                item(key = "story_add_more") {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable {
                                                mediaPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Add more stories", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    // Media Picker Button
                    OutlinedButton(
                        onClick = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        enabled = !isUploading && drafts.size < 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("story_pick_media_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (drafts.isEmpty()) "Add photos or videos" else "Add more (${drafts.size}/5)",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Remove location checkbox
                    if (mediaHasLocation) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = !removeLocation
                                    prepareSingleDraft(activeDraft.id, activeDraft.uri, activeDraft.isVideo, selectedQuality, next)
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = removeLocation,
                                onCheckedChange = {
                                    prepareSingleDraft(activeDraft.id, activeDraft.uri, activeDraft.isVideo, selectedQuality, it)
                                },
                                modifier = Modifier.testTag("story_remove_location_checkbox")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Remove location",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    // Quality Selection
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Quality",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StoryQuality.entries.forEach { qual ->
                                val selected = selectedQuality == qual
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(
                                            width = if (selected) 2.dp else 0.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable(!isUploading && !isPreparing) {
                                            selectedQuality = qual
                                            activeDraft?.let { d ->
                                                prepareSingleDraft(d.id, d.uri, d.isVideo, qual, d.removeLocation)
                                            }
                                        }
                                        .testTag("story_quality_${qual.stored}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = qual.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                        Text(
                            text = when (selectedQuality) {
                                StoryQuality.ORIGINAL -> "Your file as it is. Largest size."
                                StoryQuality.HD -> "Up to 1080p. Looks the same on most screens. Smaller size."
                                StoryQuality.SD -> "Up to 720p. Smallest size, good for slow connections."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Visibility Selection
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Visibility",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StoryVisibility.entries.forEach { vis ->
                                val selected = selectedVisibility == vis
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(
                                            width = if (selected) 2.dp else 0.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable(!isUploading) {
                                            selectedVisibility = vis
                                        }
                                        .testTag("story_visibility_${vis.stored}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = vis.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                        Text(
                            text = when (selectedVisibility) {
                                StoryVisibility.FRIENDS -> "Only your friends can see this story."
                                StoryVisibility.PUBLIC -> "Anyone who can see your profile can see this story."
                                StoryVisibility.ONLY_ME -> "Only you can see this story. It is never shared by link."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Caption
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= 200) caption = it },
                        label = { Text("Caption (optional)") },
                        supportingText = { Text("${caption.length}/200") },
                        enabled = !isUploading,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_caption_input")
                    )

                    // Story Stickers Picker
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "STORY STICKERS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        val stickerOptions = remember {
                            listOf("🔥", "✨", "🎉", "☕", "⚡", "👑", "🎮", "🎧", "💡", "🌸", "🚀", "💯", "💖", "🍦", "🏆")
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(stickerOptions) { st ->
                                val isSelected = selectedStickers.contains(st)
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            if (isSelected) selectedStickers.remove(st)
                                            else if (selectedStickers.size < 5) selectedStickers.add(st)
                                        }
                                        .testTag("story_sticker_option_$st")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = st, fontSize = 20.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Background Audio Track Overlay
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AUDIO OVERLAY",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 1.sp
                            )
                            if (selectedAudioTrack != null) {
                                Text(
                                    text = "Clear",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable { selectedAudioTrack = null }
                                        .padding(4.dp)
                                )
                            }
                        }
                        val audioTracks = remember {
                            listOf(
                                "Chill Lo-Fi Beat 🎧",
                                "Neon Synthwave 🌌",
                                "Rainy Acoustic 🌧️",
                                "Upbeat Arcade 🕹️",
                                "Midnight Coffee ☕",
                                "Tokyo City Pop 🏙️"
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(audioTracks) { track ->
                                val isSelected = selectedAudioTrack == track
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            selectedAudioTrack = if (isSelected) null else track
                                        }
                                        .testTag("story_audio_track_${track.take(8)}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Audiotrack,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = track,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Ready summary note
                    val ready = preparedMedia
                    if (ready != null && !isPreparing) {
                        val sizeMb = (ready.sizeBytes / (1024 * 1024)).coerceAtLeast(1)
                        val resolutionLabel = when {
                            selectedQuality == StoryQuality.ORIGINAL -> "Original"
                            ready.width > 0 && ready.height > 0 -> {
                                val short = minOf(ready.width, ready.height)
                                if (short >= 1080) "1080p" else "${short}p"
                            }
                            else -> selectedQuality.label
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Ready to post: $resolutionLabel, $sizeMb MB",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (ready.note.isNotBlank()) {
                                Text(
                                    text = ready.note,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Error presentation
                    val activeError = prepareError ?: (uploadState as? UploadState.Failed)?.message
                    if (activeError != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = activeError,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontSize = 13.sp
                                )
                                if ((uploadState as? UploadState.Failed)?.isStorageFull == true) {
                                    Button(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com/settings/storage"))
                                            context.startActivity(intent)
                                        }
                                    ) {
                                        Text("Open Google Drive Storage")
                                    }
                                }
                            }
                        }
                    }

                    // Upload progress
                    if (isUploading) {
                        val pct = (uploadState as? UploadState.Uploading)?.percent ?: 0f
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { pct.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            Text(
                                text = if (batchTotalCount > 1) {
                                    "Posting story ${(batchCompletedCount + 1).coerceAtMost(batchTotalCount)} of $batchTotalCount... Keep EchoTalks open."
                                } else {
                                    "Keep EchoTalks open until your story is posted."
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Post button
                    val readyCount = drafts.count { it.prepared != null }
                    val canPost = readyCount > 0 && !isPreparing && !isUploading &&
                        (!isVideo || videoDurationMs <= StoryRules.MAX_VIDEO_MS)

                    Button(
                        onClick = {
                            if (!DriveService.hasSeenConsent(context)) {
                                showConsentDialog = true
                            } else {
                                startBatchOrNextUpload()
                            }
                        },
                        enabled = canPost,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("story_post_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isUploading -> "Posting..."
                                readyCount > 1 -> "Post $readyCount Stories"
                                else -> "Post Story"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun StoryLocalVideoPreview(
    file: File,
    modifier: Modifier = Modifier
) {
    androidx.compose.runtime.key(file.absolutePath) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoURI(Uri.fromFile(file))
                    setOnPreparedListener { mp ->
                        mp.isLooping = true
                        start()
                    }
                }
            },
            modifier = modifier
        )
    }
}

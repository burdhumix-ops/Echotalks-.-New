package co.znxdnd.echotalk.data.media

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import co.znxdnd.echotalk.data.stories.StoryQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class MediaImportCoordinator(
    private val appContext: Context,
    private val scope: CoroutineScope,
    val config: MediaImportConfig = MediaImportConfig(),
    private val useStoryLimits: Boolean = false
) {
    private val _state = MutableStateFlow(MediaStagingUiState())
    val state: StateFlow<MediaStagingUiState> = _state.asStateFlow()

    private val prepJobs = ConcurrentHashMap<String, Job>()
    private val probedCache = ConcurrentHashMap<String, ProbedMedia>()

    fun enqueueUris(
        uris: List<Uri>,
        openPresentation: MediaStagingPresentation = MediaStagingPresentation.SHEET
    ) {
        if (uris.isEmpty()) return
        val existing = _state.value.items
        val availableSlots = (config.maxItems - existing.size).coerceAtLeast(0)
        if (availableSlots == 0) return

        val accepted = uris.take(availableSlots)
        val firstNewIndex = existing.size

        val newItems = accepted.map { uri ->
            val id = UUID.randomUUID().toString()
            StagedMediaItem(
                id = id,
                sourceUri = uri,
                kind = if (MediaImportFormatting.isVideoReference(uri.toString())) MediaKind.VIDEO else MediaKind.IMAGE,
                quality = config.defaultQuality,
                status = MediaPrepStatus.Queued
            )
        }

        _state.update { current ->
            current.copy(
                items = current.items + newItems,
                activeIndex = if (current.items.isEmpty()) 0 else firstNewIndex,
                presentation = openPresentation,
                sendError = null
            )
        }

        newItems.forEach { item ->
            startPreparation(item.id, item.activeUri, item.quality, item.stripLocation)
        }
    }

    private fun startPreparation(
        itemId: String,
        uri: Uri,
        quality: StoryQuality,
        stripLocation: Boolean
    ) {
        prepJobs[itemId]?.cancel()
        prepJobs[itemId] = scope.launch {
            updateItem(itemId) {
                it.copy(status = MediaPrepStatus.Preparing(0.15f, "Reading media..."))
            }

            val probed = MediaImportEngine.probeAndCacheUri(appContext, uri).getOrElse { err ->
                updateItem(itemId) {
                    it.copy(status = MediaPrepStatus.Failed(err.message ?: "Unable to read media."))
                }
                return@launch
            }

            if (probed.kind == MediaKind.VIDEO && !config.allowVideo) {
                MediaImportEngine.cleanupStagingFiles(probed.cachedSourceFile, probed.thumbnailFile)
                updateItem(itemId) {
                    it.copy(status = MediaPrepStatus.Failed("Videos are not supported here.", recoverable = false))
                }
                return@launch
            }

            probedCache[itemId] = probed
            updateItem(itemId) {
                it.copy(
                    kind = probed.kind,
                    hasLocationMetadata = probed.hasLocation,
                    previewThumbnailFile = probed.thumbnailFile,
                    durationMs = probed.durationMs,
                    status = MediaPrepStatus.Preparing(0.45f, if (probed.kind == MediaKind.VIDEO) "Preparing video..." else "Optimizing photo...")
                )
            }

            val resultStatus = MediaImportEngine.prepareItem(
                context = appContext,
                probed = probed,
                quality = quality,
                stripLocation = stripLocation,
                useStoryLimits = useStoryLimits,
                maxVideoDurationMs = config.maxVideoDurationMs,
                onProgress = { progress, label ->
                    updateItem(itemId) {
                        it.copy(status = MediaPrepStatus.Preparing(progress, label))
                    }
                }
            )

            updateItem(itemId) { item ->
                item.copy(
                    previewThumbnailFile = (resultStatus as? MediaPrepStatus.Ready)?.thumbnailFile ?: item.previewThumbnailFile,
                    status = resultStatus
                )
            }
        }
    }

    fun applyEditedImage(itemId: String, renderedFilePath: String) {
        val file = File(renderedFilePath)
        if (!file.exists()) return
        val editedUri = Uri.fromFile(file)
        updateItem(itemId) { it.copy(editedUri = editedUri) }
        val item = _state.value.items.firstOrNull { it.id == itemId } ?: return
        startPreparation(itemId, editedUri, item.quality, item.stripLocation)
    }

    fun retryItem(itemId: String) {
        val item = _state.value.items.firstOrNull { it.id == itemId } ?: return
        startPreparation(itemId, item.activeUri, item.quality, item.stripLocation)
    }

    fun updateQuality(itemId: String, quality: StoryQuality) {
        val item = _state.value.items.firstOrNull { it.id == itemId } ?: return
        if (item.quality == quality) return
        updateItem(itemId) { it.copy(quality = quality) }
        val probed = probedCache[itemId]
        if (probed != null) {
            prepJobs[itemId]?.cancel()
            prepJobs[itemId] = scope.launch {
                val res = MediaImportEngine.prepareItem(
                    context = appContext,
                    probed = probed,
                    quality = quality,
                    stripLocation = item.stripLocation,
                    useStoryLimits = useStoryLimits,
                    maxVideoDurationMs = config.maxVideoDurationMs,
                    onProgress = { progress, label ->
                        updateItem(itemId) { it.copy(status = MediaPrepStatus.Preparing(progress, label)) }
                    }
                )
                updateItem(itemId) { it.copy(status = res) }
            }
        } else {
            startPreparation(itemId, item.activeUri, quality, item.stripLocation)
        }
    }

    fun toggleStripLocation(itemId: String) {
        val item = _state.value.items.firstOrNull { it.id == itemId } ?: return
        val next = !item.stripLocation
        updateItem(itemId) { it.copy(stripLocation = next) }
        val probed = probedCache[itemId]
        if (probed != null) {
            prepJobs[itemId]?.cancel()
            prepJobs[itemId] = scope.launch {
                val res = MediaImportEngine.prepareItem(
                    context = appContext,
                    probed = probed,
                    quality = item.quality,
                    stripLocation = next,
                    useStoryLimits = useStoryLimits,
                    maxVideoDurationMs = config.maxVideoDurationMs,
                    onProgress = { progress, label ->
                        updateItem(itemId) { it.copy(status = MediaPrepStatus.Preparing(progress, label)) }
                    }
                )
                updateItem(itemId) { it.copy(status = res) }
            }
        }
    }

    fun toggleViewOnce(itemId: String) {
        updateItem(itemId) { it.copy(isViewOnce = !it.isViewOnce) }
    }

    fun setAllViewOnce(viewOnce: Boolean) {
        _state.update { s ->
            s.copy(items = s.items.map { it.copy(isViewOnce = viewOnce) })
        }
    }

    fun setBatchCaption(caption: String) {
        _state.update { it.copy(batchCaption = caption) }
    }

    fun selectIndex(index: Int) {
        _state.update { s ->
            if (s.items.isEmpty()) s
            else s.copy(activeIndex = index.coerceIn(0, s.items.lastIndex))
        }
    }

    fun setPresentation(mode: MediaStagingPresentation) {
        _state.update { s ->
            if (s.items.isEmpty()) s.copy(presentation = MediaStagingPresentation.HIDDEN)
            else s.copy(presentation = mode)
        }
    }

    fun setSendingBatch(sending: Boolean, progress: Float = 0f, error: String? = null) {
        _state.update {
            it.copy(
                isSendingBatch = sending,
                batchProgress = progress.coerceIn(0f, 1f),
                sendError = error
            )
        }
    }

    fun removeItem(itemId: String) {
        prepJobs.remove(itemId)?.cancel()
        val probed = probedCache.remove(itemId)
        val removed = _state.value.items.firstOrNull { it.id == itemId }
        val readyFile = (removed?.status as? MediaPrepStatus.Ready)?.preparedFile
        MediaImportEngine.cleanupStagingFiles(probed?.cachedSourceFile, probed?.thumbnailFile, readyFile)

        _state.update { s ->
            val remaining = s.items.filterNot { it.id == itemId }
            val nextIdx = if (remaining.isEmpty()) 0 else s.activeIndex.coerceIn(0, remaining.lastIndex)
            val nextMode = if (remaining.isEmpty()) MediaStagingPresentation.HIDDEN else s.presentation
            s.copy(
                items = remaining,
                activeIndex = nextIdx,
                presentation = nextMode,
                sendError = null
            )
        }
    }

    fun clearAll() {
        prepJobs.values.forEach { it.cancel() }
        prepJobs.clear()
        val existing = _state.value.items
        existing.forEach { item ->
            val ready = (item.status as? MediaPrepStatus.Ready)?.preparedFile
            val probed = probedCache.remove(item.id)
            MediaImportEngine.cleanupStagingFiles(probed?.cachedSourceFile, probed?.thumbnailFile, ready)
        }
        probedCache.clear()
        _state.value = MediaStagingUiState()
    }

    private fun updateItem(itemId: String, transform: (StagedMediaItem) -> StagedMediaItem) {
        _state.update { s ->
            s.copy(items = s.items.map { if (it.id == itemId) transform(it) else it })
        }
    }
}

@Composable
fun rememberMediaImportCoordinator(
    config: MediaImportConfig = MediaImportConfig(),
    useStoryLimits: Boolean = false
): MediaImportCoordinator {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val coordinator = remember(config, useStoryLimits) {
        MediaImportCoordinator(
            appContext = context,
            scope = scope,
            config = config,
            useStoryLimits = useStoryLimits
        )
    }
    DisposableEffect(coordinator) {
        onDispose {
            coordinator.clearAll()
        }
    }
    return coordinator
}

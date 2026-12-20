package co.znxdnd.echotalk.ui.screens.editor

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.znxdnd.echotalk.data.editor.AiFilterSuggestion
import co.znxdnd.echotalk.data.editor.AiSuggestResult
import co.znxdnd.echotalk.data.editor.BeforeAfterShareCard
import co.znxdnd.echotalk.data.editor.CaptionCue
import co.znxdnd.echotalk.data.editor.ColorAdjustmentsDoc
import co.znxdnd.echotalk.data.editor.DrawStroke
import co.znxdnd.echotalk.data.editor.EditDocument
import co.znxdnd.echotalk.data.editor.EditDraftStore
import co.znxdnd.echotalk.data.editor.EditHistory
import co.znxdnd.echotalk.data.editor.EditRenderer
import co.znxdnd.echotalk.data.editor.EditRules
import co.znxdnd.echotalk.data.editor.EditorAiSuggester
import co.znxdnd.echotalk.data.editor.EditorAspectRatio
import co.znxdnd.echotalk.data.editor.EditorMediaKind
import co.znxdnd.echotalk.data.editor.ExportPreset
import co.znxdnd.echotalk.data.editor.ExportVersionRecord
import co.znxdnd.echotalk.data.editor.FilterPresets
import co.znxdnd.echotalk.data.editor.FilterRecipe
import co.znxdnd.echotalk.data.editor.MusicClipDoc
import co.znxdnd.echotalk.data.editor.NormalizedCropRect
import co.znxdnd.echotalk.data.editor.RenderOutcome
import co.znxdnd.echotalk.data.editor.StickerLayer
import co.znxdnd.echotalk.data.editor.TextLayer
import co.znxdnd.echotalk.data.editor.VoiceOverClipDoc
import co.znxdnd.echotalk.data.media.compat.MediaProbe
import co.znxdnd.echotalk.data.media.compat.ProbedMediaKind
import co.znxdnd.echotalk.data.media.compat.SafeImageDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class EditorViewModel(
    initialDoc: EditDocument,
    private val draftStore: EditDraftStore,
    private val aiSuggester: EditorAiSuggester = EditorAiSuggester()
) : ViewModel() {

    private val _state = MutableStateFlow(
        EditorUiState(
            history = EditHistory(initialDoc),
            activeTool = if (initialDoc.mediaKind == EditorMediaKind.PHOTO) EditorTool.FILTERS else EditorTool.TRIM,
            drafts = draftStore.listDrafts(),
            customPresets = draftStore.listCustomPresets(),
            filterRecipes = draftStore.listFilterRecipes(),
            exportVersions = draftStore.getExportVersions(initialDoc.id),
            showTipKey = "tip_${initialDoc.mediaKind.name.lowercase()}".takeUnless { draftStore.isTipDismissed(it) }
        )
    )
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private var deleteUndoJob: Job? = null
    private var deletedVersionsBackup: List<ExportVersionRecord> = emptyList()

    fun dismissTip() {
        val key = _state.value.showTipKey ?: return
        draftStore.markTipDismissed(key)
        _state.update { it.copy(showTipKey = null) }
    }

    fun selectTool(tool: EditorTool) = _state.update { it.copy(activeTool = tool, statusMessage = null) }

    fun loadMedia(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMedia = true, mediaError = null) }
            val probe = withContext(Dispatchers.IO) { MediaProbe.probeUri(context, uri) }
            if (!probe.ok) {
                _state.update { it.copy(isLoadingMedia = false, mediaError = probe.userMessage) }
                return@launch
            }
            val kind = when (probe.kind) {
                ProbedMediaKind.VIDEO -> EditorMediaKind.VIDEO
                ProbedMediaKind.AUDIO -> EditorMediaKind.AUDIO
                else -> EditorMediaKind.PHOTO
            }
            var bmp: Bitmap? = null
            if (kind == EditorMediaKind.PHOTO) {
                when (val decoded = withContext(Dispatchers.IO) { SafeImageDecoder.decodeForDisplay(context, uri) }) {
                    is SafeImageDecoder.DecodeOutcome.Success -> bmp = decoded.bitmap
                    is SafeImageDecoder.DecodeOutcome.Failure -> {
                        _state.update { it.copy(isLoadingMedia = false, mediaError = decoded.userMessage) }
                        return@launch
                    }
                }
            }
            _state.update { s ->
                val updated = s.doc.copy(
                    sourceUri = uri.toString(),
                    mediaKind = kind,
                    sourceDurationMs = probe.durationMs,
                    sourceWidth = probe.width,
                    sourceHeight = probe.height,
                    sourceSizeBytes = probe.sizeBytes,
                    trimEndMs = if (s.doc.trimEndMs <= 0L) probe.durationMs else s.doc.trimEndMs.coerceAtMost(probe.durationMs)
                )
                s.copy(history = EditHistory(updated), previewBitmap = bmp, isLoadingMedia = false, mediaError = null)
            }
        }
    }

    fun updateDoc(transform: (EditDocument) -> EditDocument) =
        _state.update { s -> s.copy(history = s.history.push(transform(s.doc))) }

    fun undo() = _state.update { it.copy(history = it.history.undo()) }
    fun redo() = _state.update { it.copy(history = it.history.redo()) }
    fun setPlayhead(ms: Long) = _state.update { it.copy(playheadMs = ms.coerceAtLeast(0L)) }
    fun setTrim(startMs: Long, endMs: Long) = updateDoc {
        it.copy(
            trimStartMs = startMs.coerceIn(0L, it.sourceDurationMs.coerceAtLeast(0L)),
            trimEndMs = endMs.coerceIn(0L, it.sourceDurationMs.coerceAtLeast(0L))
        )
    }
    fun splitAtPlayhead() = updateDoc { EditRules.splitSegmentsAt(it, _state.value.playheadMs) }
    fun deleteSegment(id: String) = updateDoc { EditRules.deleteSegment(it, id) }
    fun setSpeed(speed: Float) = updateDoc { it.copy(speed = EditRules.clampSpeed(speed)) }
    fun setVolume(vol: Int) = updateDoc { it.copy(videoVolume = EditRules.clampVolume(vol)) }
    fun setVoiceVolume(vol: Int) = updateDoc {
        val clamped = EditRules.clampVolume(vol)
        it.copy(voiceOverClips = it.voiceOverClips.map { c -> c.copy(volume = clamped) })
    }
    fun setFilter(id: String, intensity: Int = _state.value.doc.filterIntensity) =
        updateDoc { it.copy(filterId = id, filterIntensity = EditRules.clampFilterIntensity(intensity)) }
    fun setAdjustments(adj: ColorAdjustmentsDoc) = updateDoc {
        it.copy(
            adjustments = ColorAdjustmentsDoc(
                EditRules.clampAdjustment(adj.brightness),
                EditRules.clampAdjustment(adj.contrast),
                EditRules.clampAdjustment(adj.saturation),
                EditRules.clampAdjustment(adj.warmth)
            )
        )
    }
    fun applyAutoEnhance() = setAdjustments(FilterPresets.AUTO_ENHANCE_ADJUSTMENTS)
    fun setAspectRatio(ratio: EditorAspectRatio) = updateDoc { it.copy(aspectRatioId = ratio.id) }
    fun setCrop(rect: NormalizedCropRect) = updateDoc { it.copy(cropRect = EditRules.clampCropRect(rect)) }
    fun rotate90() = updateDoc { it.copy(rotationDeg = EditRules.normalizeRotation(it.rotationDeg + 90)) }
    fun toggleFlipH() = updateDoc { it.copy(flipHorizontal = !it.flipHorizontal) }
    fun toggleFlipV() = updateDoc { it.copy(flipVertical = !it.flipVertical) }
    fun setCoverFrame(ms: Long) = updateDoc { it.copy(coverFrameTimeMs = ms.coerceAtLeast(0L)) }
    fun addTextLayer(layer: TextLayer) = updateDoc { it.copy(textLayers = it.textLayers + layer) }
    fun updateTextLayer(layer: TextLayer) = updateDoc { it.copy(textLayers = it.textLayers.map { l -> if (l.id == layer.id) layer else l }) }
    fun addStickerLayer(layer: StickerLayer) = updateDoc { it.copy(stickerLayers = it.stickerLayers + layer) }
    fun updateStickerLayer(layer: StickerLayer) = updateDoc { it.copy(stickerLayers = it.stickerLayers.map { l -> if (l.id == layer.id) layer else l }) }
    fun addStroke(stroke: DrawStroke) = updateDoc { it.copy(drawingStrokes = it.drawingStrokes + stroke) }
    fun undoLastStroke() = updateDoc { it.copy(drawingStrokes = it.drawingStrokes.dropLast(1)) }
    fun setMusic(clip: MusicClipDoc?) = updateDoc { it.copy(musicClip = clip) }
    fun addVoiceOver(clip: VoiceOverClipDoc) = updateDoc { it.copy(voiceOverClips = it.voiceOverClips + clip) }
    fun setCaptions(cues: List<CaptionCue>) = updateDoc { it.copy(captions = cues) }
    fun setExportPreset(id: String) = updateDoc { it.copy(exportPresetId = id) }

    fun saveDraft() {
        val list = draftStore.saveDraft(_state.value.doc.copy(updatedAtMs = System.currentTimeMillis()))
        _state.update { it.copy(drafts = list, statusMessage = "Saved to drafts.") }
    }

    fun openDraft(doc: EditDocument) =
        _state.update { it.copy(history = EditHistory(doc), exportVersions = draftStore.getExportVersions(doc.id), statusMessage = null) }

    fun deleteDraftWithUndo(draftId: String) {
        deleteUndoJob?.cancel()
        deletedVersionsBackup = draftStore.getExportVersions(draftId)
        val removed = draftStore.deleteDraft(draftId) ?: return
        _state.update { it.copy(drafts = draftStore.listDrafts(), recentlyDeletedDraft = removed, statusMessage = "Draft deleted.") }
        deleteUndoJob = viewModelScope.launch {
            delay(EditRules.DRAFT_UNDO_WINDOW_MS)
            _state.update { it.copy(recentlyDeletedDraft = null) }
            deletedVersionsBackup = emptyList()
        }
    }

    fun undoDeleteDraft() {
        val removed = _state.value.recentlyDeletedDraft ?: return
        deleteUndoJob?.cancel()
        draftStore.restoreDraft(removed, deletedVersionsBackup)
        deletedVersionsBackup = emptyList()
        _state.update { it.copy(drafts = draftStore.listDrafts(), recentlyDeletedDraft = null, statusMessage = "Draft restored.") }
    }

    fun saveFilterRecipe(name: String) {
        val d = _state.value.doc
        val list = draftStore.saveFilterRecipe(FilterRecipe(UUID.randomUUID().toString(), name.trim().take(24), d.filterId, d.filterIntensity, d.adjustments))
        _state.update { it.copy(filterRecipes = list, statusMessage = "Filter recipe saved.") }
    }

    fun applyFilterRecipe(r: FilterRecipe) =
        updateDoc { it.copy(filterId = r.filterId, filterIntensity = r.filterIntensity, adjustments = r.adjustments) }

    fun saveCustomPreset(name: String, maxShortSide: Int?, bitrateMbps: Int?) {
        val ok = draftStore.saveCustomPreset(
            ExportPreset("custom_${UUID.randomUUID()}", name.trim().take(24), maxShortSide, bitrateMbps?.times(1_000_000), maxShortSide?.times(2), 88, false)
        )
        _state.update { it.copy(customPresets = draftStore.listCustomPresets(), statusMessage = if (ok) "Preset saved." else "You can save up to 5 custom presets.") }
    }

    fun exportMedia(context: Context, onReady: (File, String) -> Unit) {
        if (_state.value.isExporting) return
        val doc = _state.value.doc
        val preset = EditRules.presetById(doc.exportPresetId, _state.value.customPresets)
        viewModelScope.launch {
            _state.update { it.copy(isExporting = true, exportStageLabel = "Preparing your file…", exportProgress = 0.05f, statusMessage = null) }
            when (val res = EditRenderer.render(context, doc, preset) { p -> _state.update { it.copy(exportProgress = p) } }) {
                is RenderOutcome.Success -> {
                    val v = draftStore.recordExportVersion(
                        doc.id,
                        ExportVersionRecord(UUID.randomUUID().toString(), System.currentTimeMillis(), preset.id, preset.name, res.file.absolutePath, res.sizeBytes, res.width, res.height, res.durationMs)
                    )
                    _state.update { it.copy(isExporting = false, exportStageLabel = "", exportProgress = 1f, exportVersions = v) }
                    onReady(res.file, res.mimeType)
                }
                is RenderOutcome.Failure -> _state.update { it.copy(isExporting = false, exportStageLabel = "", exportProgress = 0f, statusMessage = res.userMessage) }
            }
        }
    }

    fun exportBeforeAfterCard(context: Context, caption: String, onReady: (File) -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(isExporting = true, exportStageLabel = "Preparing your file…") }
            val file = withContext(Dispatchers.IO) { BeforeAfterShareCard.generate(context, _state.value.doc, caption) }
            _state.update { it.copy(isExporting = false, exportStageLabel = "", statusMessage = if (file != null) "Share card ready." else "Could not create share card.") }
            if (file != null) onReady(file)
        }
    }

    fun requestAiSuggestions(userHint: String) {
        viewModelScope.launch {
            _state.update { it.copy(aiState = AiSuggestUiState.Loading) }
            val s = _state.value
            when (val res = aiSuggester.suggest(s.doc.mediaKind, s.doc.targetPurpose, userHint, s.previewBitmap)) {
                is AiSuggestResult.Success -> _state.update { it.copy(aiState = AiSuggestUiState.Success(res.suggestions)) }
                is AiSuggestResult.Error -> _state.update { it.copy(aiState = AiSuggestUiState.Error(res.message)) }
            }
        }
    }

    fun applyAiFilter(s: AiFilterSuggestion) = updateDoc {
        it.copy(filterId = s.filterId, filterIntensity = s.intensity, adjustments = ColorAdjustmentsDoc(s.brightness, s.contrast, s.saturation, s.warmth))
    }

    fun applyAiCaption(caption: String) = _state.update { it.copy(appliedCaptionSuggestion = caption, statusMessage = "Caption added.") }
}

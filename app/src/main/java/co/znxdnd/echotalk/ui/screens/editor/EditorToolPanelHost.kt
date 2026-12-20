package co.znxdnd.echotalk.ui.screens.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.editor.ColorAdjustmentsDoc
import co.znxdnd.echotalk.data.editor.NormalizedCropRect
import co.znxdnd.echotalk.ui.components.editor.EditorAdjustPanel
import co.znxdnd.echotalk.ui.components.editor.EditorAiSuggestPanel
import co.znxdnd.echotalk.ui.components.editor.EditorCaptionsPanel
import co.znxdnd.echotalk.ui.components.editor.EditorCropPanel
import co.znxdnd.echotalk.ui.components.editor.EditorDrawPanel
import co.znxdnd.echotalk.ui.components.editor.EditorFiltersPanel
import co.znxdnd.echotalk.ui.components.editor.EditorMusicPanel
import co.znxdnd.echotalk.ui.components.editor.EditorSpeedPanel
import co.znxdnd.echotalk.ui.components.editor.EditorStickerPanel
import co.znxdnd.echotalk.ui.components.editor.EditorTextPanel
import co.znxdnd.echotalk.ui.components.editor.EditorVoiceOverPanel
import co.znxdnd.echotalk.ui.components.editor.EditorVolumePanel

@Composable
internal fun EditorToolPanelHost(
    tool: EditorTool,
    state: EditorUiState,
    vm: EditorViewModel,
    brushColorArgb: Long,
    brushWidth: Float,
    isEraser: Boolean,
    onBrushColorChange: (Long) -> Unit,
    onBrushWidthChange: (Float) -> Unit,
    onToggleEraser: () -> Unit,
    onOpenMusicPicker: () -> Unit,
    onOpenStickerDrawer: () -> Unit
) {
    when (tool) {
        EditorTool.FILTERS -> EditorFiltersPanel(
            selectedFilterId = state.doc.filterId,
            intensity = state.doc.filterIntensity,
            previewBitmap = state.previewBitmap,
            recipes = state.filterRecipes,
            onSelectFilter = { id -> vm.setFilter(id) },
            onIntensityChange = { v -> vm.setFilter(state.doc.filterId, v) },
            onApplyRecipe = vm::applyFilterRecipe,
            onSaveRecipe = vm::saveFilterRecipe
        )
        EditorTool.ADJUST -> EditorAdjustPanel(
            adjustments = state.doc.adjustments,
            onChange = vm::setAdjustments,
            onAutoEnhance = vm::applyAutoEnhance,
            onReset = { vm.setAdjustments(ColorAdjustmentsDoc()) }
        )
        EditorTool.CROP -> EditorCropPanel(
            selectedRatioId = state.doc.aspectRatioId,
            rotationDeg = state.doc.rotationDeg,
            onSelectRatio = vm::setAspectRatio,
            onRotate90 = vm::rotate90,
            onFlipH = vm::toggleFlipH,
            onFlipV = vm::toggleFlipV,
            onResetCrop = { vm.setCrop(NormalizedCropRect()) }
        )
        EditorTool.SPEED -> EditorSpeedPanel(speed = state.doc.speed, onSpeedChange = vm::setSpeed)
        EditorTool.VOLUME -> EditorVolumePanel(
            videoVolume = state.doc.videoVolume,
            musicVolume = state.doc.musicClip?.volume,
            voiceVolume = state.doc.voiceOverClips.firstOrNull()?.volume,
            onVideoVolumeChange = vm::setVolume,
            onMusicVolumeChange = { v -> state.doc.musicClip?.let { vm.setMusic(it.copy(volume = v)) } },
            onVoiceVolumeChange = vm::setVoiceVolume
        )
        EditorTool.TEXT -> EditorTextPanel(onAddTextLayer = vm::addTextLayer)
        EditorTool.STICKERS -> EditorStickerPanel(
            onAddSticker = vm::addStickerLayer,
            onOpenStickerDrawer = onOpenStickerDrawer
        )
        EditorTool.DRAW -> EditorDrawPanel(
            selectedColorArgb = brushColorArgb,
            brushWidth = brushWidth,
            isEraser = isEraser,
            onColorChange = onBrushColorChange,
            onWidthChange = onBrushWidthChange,
            onToggleEraser = onToggleEraser,
            onUndoStroke = vm::undoLastStroke
        )
        EditorTool.MUSIC -> EditorMusicPanel(
            musicClip = state.doc.musicClip,
            onOpenMusicPicker = onOpenMusicPicker,
            onVolumeChange = { v -> state.doc.musicClip?.let { vm.setMusic(it.copy(volume = v)) } },
            onRemoveMusic = { vm.setMusic(null) }
        )
        EditorTool.VOICE -> EditorVoiceOverPanel(
            voiceOvers = state.doc.voiceOverClips,
            playheadMs = state.playheadMs,
            onAddVoiceOver = vm::addVoiceOver
        )
        EditorTool.CAPTIONS -> EditorCaptionsPanel(
            captions = state.doc.captions,
            playheadMs = state.playheadMs,
            onUpdateCaptions = vm::setCaptions
        )
        EditorTool.AI_SUGGEST -> EditorAiSuggestPanel(
            aiState = state.aiState,
            onRequestSuggestions = vm::requestAiSuggestions,
            onApplyCaption = vm::applyAiCaption,
            onApplyFilter = vm::applyAiFilter
        )
        EditorTool.TRIM, EditorTool.COVER -> Box(modifier = Modifier.height(12.dp))
    }
}

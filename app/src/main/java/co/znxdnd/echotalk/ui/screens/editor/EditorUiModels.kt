package co.znxdnd.echotalk.ui.screens.editor

import android.graphics.Bitmap
import co.znxdnd.echotalk.data.editor.AiEditorSuggestions
import co.znxdnd.echotalk.data.editor.EditDocument
import co.znxdnd.echotalk.data.editor.EditHistory
import co.znxdnd.echotalk.data.editor.EditorMediaKind
import co.znxdnd.echotalk.data.editor.ExportPreset
import co.znxdnd.echotalk.data.editor.ExportVersionRecord
import co.znxdnd.echotalk.data.editor.FilterRecipe

enum class EditorTool(val label: String) {
    TRIM("Trim"),
    SPEED("Speed"),
    FILTERS("Filters"),
    ADJUST("Adjust"),
    CROP("Crop"),
    TEXT("Text"),
    STICKERS("Stickers"),
    DRAW("Draw"),
    MUSIC("Music"),
    VOICE("Voice"),
    CAPTIONS("Captions"),
    COVER("Cover"),
    VOLUME("Volume"),
    AI_SUGGEST("AI Ideas")
}

sealed interface AiSuggestUiState {
    data object Idle : AiSuggestUiState
    data object Loading : AiSuggestUiState
    data class Success(val data: AiEditorSuggestions) : AiSuggestUiState
    data class Error(val message: String) : AiSuggestUiState
}

data class EditorUiState(
    val history: EditHistory,
    val activeTool: EditorTool = EditorTool.FILTERS,
    val previewBitmap: Bitmap? = null,
    val isLoadingMedia: Boolean = false,
    val mediaError: String? = null,
    val isExporting: Boolean = false,
    val exportStageLabel: String = "",
    val exportProgress: Float = 0f,
    val statusMessage: String? = null,
    val drafts: List<EditDocument> = emptyList(),
    val customPresets: List<ExportPreset> = emptyList(),
    val filterRecipes: List<FilterRecipe> = emptyList(),
    val exportVersions: List<ExportVersionRecord> = emptyList(),
    val recentlyDeletedDraft: EditDocument? = null,
    val showTipKey: String? = null,
    val playheadMs: Long = 0L,
    val selectedSegmentId: String? = null,
    val aiState: AiSuggestUiState = AiSuggestUiState.Idle,
    val appliedCaptionSuggestion: String? = null
) {
    val doc: EditDocument get() = history.current
}

fun toolsForMediaKind(kind: EditorMediaKind): List<EditorTool> = when (kind) {
    EditorMediaKind.PHOTO -> listOf(
        EditorTool.FILTERS, EditorTool.ADJUST, EditorTool.CROP,
        EditorTool.TEXT, EditorTool.STICKERS, EditorTool.DRAW, EditorTool.AI_SUGGEST
    )
    EditorMediaKind.VIDEO -> listOf(
        EditorTool.TRIM, EditorTool.SPEED, EditorTool.FILTERS, EditorTool.ADJUST,
        EditorTool.CROP, EditorTool.TEXT, EditorTool.STICKERS, EditorTool.DRAW,
        EditorTool.MUSIC, EditorTool.VOICE, EditorTool.CAPTIONS, EditorTool.COVER,
        EditorTool.VOLUME, EditorTool.AI_SUGGEST
    )
    EditorMediaKind.AUDIO -> listOf(
        EditorTool.TRIM, EditorTool.SPEED, EditorTool.VOLUME,
        EditorTool.VOICE, EditorTool.CAPTIONS, EditorTool.AI_SUGGEST
    )
}

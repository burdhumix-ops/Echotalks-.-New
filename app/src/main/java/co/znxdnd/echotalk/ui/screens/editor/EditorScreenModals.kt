package co.znxdnd.echotalk.ui.screens.editor

import android.content.Context
import androidx.compose.runtime.Composable
import co.znxdnd.echotalk.data.editor.MusicClipDoc
import co.znxdnd.echotalk.data.editor.StickerLayer
import co.znxdnd.echotalk.ui.components.MusicPickerSheet
import co.znxdnd.echotalk.ui.components.TelegramStickerDrawer
import co.znxdnd.echotalk.ui.components.editor.EditorDraftsDialog
import co.znxdnd.echotalk.ui.components.editor.EditorSaveOptionsDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Hosts modal dialogs and sheets used by [EditorScreen]:
 * Save Options, Drafts Manager, real [MusicPickerSheet], and real [TelegramStickerDrawer].
 */
@Composable
internal fun EditorScreenModals(
    context: Context,
    scope: CoroutineScope,
    state: EditorUiState,
    vm: EditorViewModel,
    showSaveDialog: Boolean,
    showDraftsDialog: Boolean,
    showMusicPicker: Boolean,
    showStickerDrawer: Boolean,
    onDismissSave: () -> Unit,
    onOpenDrafts: () -> Unit,
    onDismissDrafts: () -> Unit,
    onDismissMusicPicker: () -> Unit,
    onDismissStickerDrawer: () -> Unit,
    onExportComplete: (renderedFilePath: String, mimeType: String, targetPurpose: String) -> Unit
) {
    if (showSaveDialog) {
        EditorSaveOptionsDialog(
            doc = state.doc,
            customPresets = state.customPresets,
            exportVersions = state.exportVersions,
            onSelectPreset = vm::setExportPreset,
            onSaveCustomPreset = vm::saveCustomPreset,
            onSaveDraft = {
                vm.saveDraft()
                onDismissSave()
            },
            onSaveToGallery = {
                onDismissSave()
                vm.exportMedia(context) { f, m -> scope.launch { saveEditorFileToGallery(context, f, m) } }
            },
            onUseAsStory = {
                onDismissSave()
                vm.exportMedia(context) { f, m -> onExportComplete(f.absolutePath, m, "story") }
            },
            onUseAsPost = {
                onDismissSave()
                vm.exportMedia(context) { f, m -> onExportComplete(f.absolutePath, m, "post") }
            },
            onExportBeforeAfter = { cap ->
                onDismissSave()
                vm.exportBeforeAfterCard(context, cap) { file -> shareEditorFile(context, file, "image/jpeg") }
            },
            onOpenDrafts = {
                onDismissSave()
                onOpenDrafts()
            },
            onDismiss = onDismissSave
        )
    }

    if (showDraftsDialog) {
        EditorDraftsDialog(
            drafts = state.drafts,
            recentlyDeletedDraft = state.recentlyDeletedDraft,
            onOpenDraft = {
                vm.openDraft(it)
                onDismissDrafts()
            },
            onDeleteDraft = vm::deleteDraftWithUndo,
            onUndoDelete = vm::undoDeleteDraft,
            onDismiss = onDismissDrafts
        )
    }

    if (showMusicPicker) {
        MusicPickerSheet(
            onDismiss = onDismissMusicPicker,
            onTrackSelected = { track ->
                val playableUri = track.previewAudioUrl?.takeIf { it.isNotBlank() } ?: track.youtubeWatchUrl()
                vm.setMusic(
                    MusicClipDoc(
                        trackId = track.videoId,
                        title = track.title,
                        artist = track.artist,
                        uriOrUrl = playableUri,
                        startOffsetMs = 0L,
                        volume = state.doc.musicClip?.volume ?: 70
                    )
                )
                onDismissMusicPicker()
            }
        )
    }

    if (showStickerDrawer) {
        TelegramStickerDrawer(
            onSendSticker = { sticker ->
                val ref = sticker.mediaUrl.takeIf { it.isNotBlank() } ?: sticker.emoji
                vm.addStickerLayer(
                    StickerLayer(
                        id = UUID.randomUUID().toString(),
                        stickerRef = ref,
                        label = sticker.label.ifBlank { sticker.emoji },
                        isEmoji = sticker.mediaUrl.isBlank()
                    )
                )
                onDismissStickerDrawer()
            },
            onSendGif = { gif ->
                val ref = gif.mediaUrl.takeIf { it.isNotBlank() } ?: gif.previewEmoji
                vm.addStickerLayer(
                    StickerLayer(
                        id = UUID.randomUUID().toString(),
                        stickerRef = ref,
                        label = gif.title.ifBlank { gif.previewEmoji },
                        isEmoji = gif.mediaUrl.isBlank()
                    )
                )
                onDismissStickerDrawer()
            },
            onSendEmoji = { emoji ->
                vm.addStickerLayer(
                    StickerLayer(
                        id = UUID.randomUUID().toString(),
                        stickerRef = emoji,
                        label = emoji,
                        isEmoji = true
                    )
                )
                onDismissStickerDrawer()
            },
            onDismiss = onDismissStickerDrawer
        )
    }
}

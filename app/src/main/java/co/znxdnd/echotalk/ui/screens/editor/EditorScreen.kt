package co.znxdnd.echotalk.ui.screens.editor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.data.editor.EditDocument
import co.znxdnd.echotalk.data.editor.EditDraftStore
import co.znxdnd.echotalk.data.editor.EditorMediaKind
import co.znxdnd.echotalk.data.media.compat.FallbackMediaPlayer
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.MotionTestHooks
import co.znxdnd.echotalk.ui.components.editor.EditorTimelineBar
import co.znxdnd.echotalk.ui.components.editor.EditorTipBanner
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import kotlinx.coroutines.delay
import java.io.File
import java.util.UUID

/**
 * Full-screen calm photo, video, and audio editor.
 * Zero bottom nav bar, zero infinite animations, theme-token contrast for Aiko & Ichiro,
 * 48dp touch targets, and strict non-destructive editing (never uploads before Post/Share).
 */
@Composable
fun EditorScreenDialog(
    initialUri: Uri,
    mediaKind: EditorMediaKind = EditorMediaKind.PHOTO,
    purpose: String = "post",
    primaryActionLabel: String = "Next",
    onExportComplete: (renderedFilePath: String, mimeType: String, targetPurpose: String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        EditorScreen(initialUri, mediaKind, purpose, primaryActionLabel, onExportComplete, onDismiss)
    }
}

@Composable
fun EditorScreen(
    initialUri: Uri,
    mediaKind: EditorMediaKind = EditorMediaKind.PHOTO,
    purpose: String = "post",
    primaryActionLabel: String = "Next",
    onExportComplete: (renderedFilePath: String, mimeType: String, targetPurpose: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draftStore = remember(context) { EditDraftStore(File(context.filesDir, "editor_drafts")) }
    val vm = remember(initialUri, purpose) {
        EditorViewModel(
            initialDoc = EditDocument(UUID.randomUUID().toString(), UUID.randomUUID().toString(), initialUri.toString(), mediaKind, targetPurpose = purpose),
            draftStore = draftStore
        )
    }
    val state by vm.state.collectAsState()
    val mediaPlayer = remember(context) { FallbackMediaPlayer(context) }
    val playbackState by mediaPlayer.playbackState.collectAsState()
    val isPlaying by mediaPlayer.isPlaying.collectAsState()

    var brushColorArgb by remember { mutableLongStateOf(0xFFFFFFFFL) }
    var brushWidth by remember { mutableFloatStateOf(8f) }
    var isEraser by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showDraftsDialog by remember { mutableStateOf(false) }
    var showMusicPicker by remember { mutableStateOf(false) }
    var showStickerDrawer by remember { mutableStateOf(false) }

    val special = activeSpecialPalette()
    val barBg = special?.glassTop ?: MaterialTheme.colorScheme.surface
    val barFg = activeSpecialTextPrimary()
    val barSubFg = activeSpecialTextSecondary()
    val reduceMotion = MotionTestHooks.isMotionPaused || EchoAnimations.isMotionReduced()
    val tools = remember(state.doc.mediaKind) { toolsForMediaKind(state.doc.mediaKind) }

    BackHandler { onDismiss() }

    LaunchedEffect(initialUri) { vm.loadMedia(context, initialUri) }
    LaunchedEffect(state.doc.sourceUri, state.doc.mediaKind) {
        if (state.doc.mediaKind != EditorMediaKind.PHOTO) mediaPlayer.load(Uri.parse(state.doc.sourceUri))
    }
    LaunchedEffect(state.doc.speed) { mediaPlayer.setSpeed(state.doc.speed) }
    LaunchedEffect(state.doc.videoVolume) { mediaPlayer.setVolume(state.doc.videoVolume) }
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            vm.setPlayhead(mediaPlayer.currentPositionMs())
            delay(150L)
        }
    }
    DisposableEffect(mediaPlayer) { onDispose { mediaPlayer.release() } }

    Surface(modifier = Modifier.fillMaxSize().testTag("editor_screen"), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars)) {
            Row(
                modifier = Modifier.fillMaxWidth().background(barBg).padding(horizontal = 8.dp, vertical = 4.dp).testTag("editor_top_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close editor", tint = barFg)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = vm::undo, enabled = state.history.canUndo, modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_undo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (state.history.canUndo) barFg else barSubFg.copy(alpha = 0.4f))
                    }
                    IconButton(onClick = vm::redo, enabled = state.history.canRedo, modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_redo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (state.history.canRedo) barFg else barSubFg.copy(alpha = 0.4f))
                    }
                    IconButton(onClick = { showSaveDialog = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_save_menu_btn")) {
                        Icon(Icons.Default.Save, contentDescription = "Save options", tint = barFg)
                    }
                    Button(
                        onClick = { vm.exportMedia(context) { f, mime -> onExportComplete(f.absolutePath, mime, state.doc.targetPurpose) } },
                        enabled = !state.isExporting && state.mediaError == null,
                        modifier = Modifier.minimumInteractiveComponentSize().padding(start = 4.dp).testTag("editor_next_btn")
                    ) {
                        Text(primaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            state.showTipKey?.let { key -> EditorTipBanner(tipKey = key, onGotIt = vm::dismissTip) }

            if (state.isExporting) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(state.exportStageLabel.ifBlank { "Preparing your file…" }, style = MaterialTheme.typography.labelMedium)
                    LinearProgressIndicator(progress = { state.exportProgress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }

            (state.mediaError ?: state.statusMessage)?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.mediaError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("editor_status_text")
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                EditorPreviewStage(
                    doc = state.doc, previewBitmap = state.previewBitmap,
                    mediaPlayer = if (state.doc.mediaKind != EditorMediaKind.PHOTO) mediaPlayer else null,
                    playbackError = playbackState.errorMessage, isDrawMode = state.activeTool == EditorTool.DRAW,
                    brushColorArgb = brushColorArgb, brushWidth = brushWidth, isEraser = isEraser,
                    onRetryPlayback = mediaPlayer::retryFromError, onAddStroke = vm::addStroke,
                    onUpdateTextLayer = vm::updateTextLayer, onUpdateStickerLayer = vm::updateStickerLayer
                )
            }

            if (state.doc.mediaKind != EditorMediaKind.PHOTO && state.activeTool in setOf(EditorTool.TRIM, EditorTool.COVER, EditorTool.CAPTIONS, EditorTool.VOICE)) {
                EditorTimelineBar(
                    doc = state.doc, playheadMs = state.playheadMs, isPlaying = isPlaying,
                    onTogglePlay = mediaPlayer::togglePlayPause,
                    onSeek = { ms -> vm.setPlayhead(ms); mediaPlayer.seekTo(ms) },
                    onTrimChange = vm::setTrim, onSplit = vm::splitAtPlayhead,
                    onDeleteSelected = { state.doc.segments.lastOrNull()?.id?.let(vm::deleteSegment) },
                    onSetCoverFrame = vm::setCoverFrame,
                    showCoverButton = state.doc.mediaKind == EditorMediaKind.VIDEO
                )
            }

            AnimatedContent(
                targetState = state.activeTool,
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "EditorToolPanel"
            ) { tool ->
                EditorToolPanelHost(
                    tool = tool, state = state, vm = vm,
                    brushColorArgb = brushColorArgb, brushWidth = brushWidth, isEraser = isEraser,
                    onBrushColorChange = { brushColorArgb = it },
                    onBrushWidthChange = { brushWidth = it },
                    onToggleEraser = { isEraser = !isEraser },
                    onOpenMusicPicker = { showMusicPicker = true },
                    onOpenStickerDrawer = { showStickerDrawer = true }
                )
            }

            Surface(color = barBg, modifier = Modifier.fillMaxWidth().testTag("editor_tool_dock")) {
                LazyRow(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(tools, key = { it.name }) { tool ->
                        val selected = state.activeTool == tool
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .widthIn(min = 56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else barBg)
                                .clickable { vm.selectTool(tool) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("editor_tool_${tool.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(editorToolIcon(tool), contentDescription = tool.label, tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else barFg, modifier = Modifier.size(20.dp))
                            Text(tool.label, style = MaterialTheme.typography.labelSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else barFg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    EditorScreenModals(
        context = context,
        scope = scope,
        state = state,
        vm = vm,
        showSaveDialog = showSaveDialog,
        showDraftsDialog = showDraftsDialog,
        showMusicPicker = showMusicPicker,
        showStickerDrawer = showStickerDrawer,
        onDismissSave = { showSaveDialog = false },
        onOpenDrafts = { showDraftsDialog = true },
        onDismissDrafts = { showDraftsDialog = false },
        onDismissMusicPicker = { showMusicPicker = false },
        onDismissStickerDrawer = { showStickerDrawer = false },
        onExportComplete = onExportComplete
    )
}

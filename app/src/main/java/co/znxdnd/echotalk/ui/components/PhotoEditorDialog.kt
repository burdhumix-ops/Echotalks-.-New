package co.znxdnd.echotalk.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.image.ColorAdjustments
import co.znxdnd.echotalk.image.CropTransformState
import co.znxdnd.echotalk.image.EditorBrushStyle
import co.znxdnd.echotalk.image.EditorStroke
import co.znxdnd.echotalk.image.EditorTextOverlay
import co.znxdnd.echotalk.image.FilterPreset
import co.znxdnd.echotalk.image.ImageHistogram
import co.znxdnd.echotalk.image.ProImageEngine
import co.znxdnd.echotalk.ui.components.editor.AdjustPanel
import co.znxdnd.echotalk.ui.components.editor.AdjustParam
import co.znxdnd.echotalk.ui.components.editor.CropPanel
import co.znxdnd.echotalk.ui.components.editor.DiscardEditsDialog
import co.znxdnd.echotalk.ui.components.editor.DrawPanel
import co.znxdnd.echotalk.ui.components.editor.EditorFooterBar
import co.znxdnd.echotalk.ui.components.editor.EditorHistoryState
import co.znxdnd.echotalk.ui.components.editor.EditorHistoryStateSaver
import co.znxdnd.echotalk.ui.components.editor.EditorSnapshot
import co.znxdnd.echotalk.ui.components.editor.EditorTabDock
import co.znxdnd.echotalk.ui.components.editor.EditorTopBar
import co.znxdnd.echotalk.ui.components.editor.ExportStatusOverlay
import co.znxdnd.echotalk.ui.components.editor.FiltersPanel
import co.znxdnd.echotalk.ui.components.editor.TextPanel
import co.znxdnd.echotalk.ui.components.editor.rememberEditorInkPalette
import co.znxdnd.echotalk.ui.layout.rememberAdaptiveLayoutState
import co.znxdnd.echotalk.ui.theme.EchoElevation
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.util.UUID
import kotlin.math.min
import kotlin.math.roundToInt

typealias StudioEditorTab = co.znxdnd.echotalk.ui.components.editor.StudioEditorTab

private fun loadEditorBitmap(context: Context, uri: Uri?): Bitmap {
    if (uri != null) {
        try {
            val scheme = uri.scheme?.lowercase()
            if (scheme == "http" || scheme == "https") {
                val downloaded = URL(uri.toString()).openStream().use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
                if (downloaded != null) {
                    return if (downloaded.config == Bitmap.Config.ARGB_8888) downloaded
                    else downloaded.copy(Bitmap.Config.ARGB_8888, false)
                }
            } else if (scheme == null || scheme == "file") {
                val path = uri.path
                if (!path.isNullOrBlank()) {
                    val file = File(path)
                    if (file.exists()) {
                        val decoded = BitmapFactory.decodeFile(file.absolutePath)
                        if (decoded != null) {
                            return if (decoded.config == Bitmap.Config.ARGB_8888) decoded
                            else decoded.copy(Bitmap.Config.ARGB_8888, false)
                        }
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                if (decoded != null) {
                    return if (decoded.config == Bitmap.Config.ARGB_8888) decoded
                    else decoded.copy(Bitmap.Config.ARGB_8888, false)
                }
            }
        } catch (_: Throwable) {
        }
    }

    val rawRes = BitmapFactory.decodeResource(context.resources, R.drawable.ic_echotalk_logo_1792796066052)
    if (rawRes != null) {
        return if (rawRes.config == Bitmap.Config.ARGB_8888) rawRes
        else rawRes.copy(Bitmap.Config.ARGB_8888, false)
    }

    val bmp = Bitmap.createBitmap(720, 720, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val drawable = ContextCompat.getDrawable(context, R.drawable.ic_echotalk_logo_1792796066052)
    if (drawable != null) {
        drawable.setBounds(0, 0, 720, 720)
        drawable.draw(canvas)
    } else {
        canvas.drawColor(android.graphics.Color.DKGRAY)
    }
    return bmp
}

private fun buildOrientedPreviewBitmap(
    source: Bitmap,
    transform: CropTransformState,
    applyCrop: Boolean
): Bitmap {
    val matrix = Matrix()
    if (transform.rotationDegrees != 0) matrix.postRotate(transform.rotationDegrees.toFloat())
    val sx = if (transform.flipHorizontal) -1f else 1f
    val sy = if (transform.flipVertical) -1f else 1f
    if (sx < 0f || sy < 0f) matrix.postScale(sx, sy)
    val oriented = if (!matrix.isIdentity) {
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    } else {
        source
    }
    if (!applyCrop || !transform.hasCrop) return oriented
    val l = (transform.left * oriented.width).roundToInt().coerceIn(0, oriented.width - 1)
    val t = (transform.top * oriented.height).roundToInt().coerceIn(0, oriented.height - 1)
    val r = (transform.right * oriented.width).roundToInt().coerceIn(l + 1, oriented.width)
    val b = (transform.bottom * oriented.height).roundToInt().coerceIn(t + 1, oriented.height)
    return Bitmap.createBitmap(oriented, l, t, (r - l).coerceAtLeast(1), (b - t).coerceAtLeast(1))
}

private fun computeFittedRect(container: IntSize, imgWidth: Int, imgHeight: Int): Rect {
    if (container.width <= 0 || container.height <= 0 || imgWidth <= 0 || imgHeight <= 0) {
        return Rect.Zero
    }
    val cw = container.width.toFloat()
    val ch = container.height.toFloat()
    val scale = min(cw / imgWidth.toFloat(), ch / imgHeight.toFloat())
    val rw = imgWidth * scale
    val rh = imgHeight * scale
    val left = (cw - rw) * 0.5f
    val top = (ch - rh) * 0.5f
    return Rect(left, top, left + rw, top + rh)
}

@Composable
fun PhotoEditorDialog(
    onSend: (isViewOnce: Boolean) -> Unit,
    onDismiss: () -> Unit,
    initialImageUri: Uri? = null,
    onSendRendered: ((isViewOnce: Boolean, renderedFilePath: String?) -> Unit)? = null,
    primaryActionLabel: String = "Send",
    allowViewOnceToggle: Boolean = true
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { EchoHapticManager.getInstance(context) }
    val scope = rememberCoroutineScope()
    val adaptive = rememberAdaptiveLayoutState()
    val inkPalette = rememberEditorInkPalette()

    var selectedUriString by rememberSaveable(initialImageUri) {
        mutableStateOf(initialImageUri?.toString())
    }
    val selectedUri = remember(selectedUriString) {
        selectedUriString?.let { Uri.parse(it) }
    }

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fastPreviewBase by remember { mutableStateOf<Bitmap?>(null) }
    var filterThumbnails by remember { mutableStateOf<Map<FilterPreset, ImageBitmap>>(emptyMap()) }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            haptic.performPixelClick(view)
            selectedUriString = uri.toString()
        }
    }

    LaunchedEffect(selectedUri) {
        val loaded = withContext(AppDispatchers.io) { loadEditorBitmap(context, selectedUri) }
        val preview = withContext(AppDispatchers.default) {
            ProImageEngine.buildPreviewBitmap(loaded, maxLongSide = 1080)
        }
        sourceBitmap = loaded
        fastPreviewBase = preview
    }

    LaunchedEffect(fastPreviewBase) {
        val base = fastPreviewBase ?: return@LaunchedEffect
        val thumbs = withContext(AppDispatchers.default) {
            FilterPreset.entries.associateWith { preset ->
                ProImageEngine.renderFilterThumbnail(base, preset, sizePx = 120).asImageBitmap()
            }
        }
        filterThumbnails = thumbs
    }

    var activeTab by rememberSaveable { mutableStateOf(StudioEditorTab.FILTERS) }
    var activeAdjustParam by rememberSaveable { mutableStateOf(AdjustParam.EXPOSURE) }
    var activeBrushStyle by rememberSaveable { mutableStateOf(EditorBrushStyle.PEN) }
    var brushColor by remember { mutableStateOf(inkPalette.getOrElse(1) { Color.White }) }
    var brushSizePx by rememberSaveable { mutableFloatStateOf(10f) }

    var history by rememberSaveable(stateSaver = EditorHistoryStateSaver) {
        mutableStateOf(EditorHistoryState())
    }
    val state = history.current

    var dragBaseline by remember { mutableStateOf<EditorSnapshot?>(null) }
    var autoEnhanceBase by remember { mutableStateOf<ColorAdjustments?>(null) }
    var autoEnhanceStrength by rememberSaveable { mutableFloatStateOf(1f) }

    var activeStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedTextId by rememberSaveable { mutableStateOf<String?>(null) }
    var showTextDialog by remember { mutableStateOf(false) }
    var editingTextId by remember { mutableStateOf<String?>(null) }
    var showHistogram by rememberSaveable { mutableStateOf(false) }
    var isComparing by remember { mutableStateOf(false) }
    var isViewOnce by rememberSaveable { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val previewBitmap = remember(fastPreviewBase, state.transform, activeTab) {
        fastPreviewBase?.let {
            buildOrientedPreviewBitmap(it, state.transform, applyCrop = activeTab != StudioEditorTab.CROP)
        }
    }

    var histogram by remember { mutableStateOf<ImageHistogram?>(null) }
    LaunchedEffect(previewBitmap, state.adjustments, showHistogram, isComparing) {
        if (!showHistogram) {
            histogram = null
            return@LaunchedEffect
        }
        val bmp = previewBitmap ?: return@LaunchedEffect
        histogram = withContext(AppDispatchers.default) {
            val maxSide = 96f
            val scale = min(maxSide / bmp.width.coerceAtLeast(1), maxSide / bmp.height.coerceAtLeast(1)).coerceAtMost(1f)
            val w = (bmp.width * scale).roundToInt().coerceAtLeast(16)
            val h = (bmp.height * scale).roundToInt().coerceAtLeast(16)
            val proxy = Bitmap.createScaledBitmap(bmp, w, h, true)
            try {
                if (isComparing) {
                    ProImageEngine.computeHistogram(proxy)
                } else {
                    val graded = Bitmap.createBitmap(proxy.width, proxy.height, Bitmap.Config.ARGB_8888)
                    val c = AndroidCanvas(graded)
                    val p = android.graphics.Paint().apply {
                        colorFilter = android.graphics.ColorMatrixColorFilter(ProImageEngine.buildColorMatrix(state.adjustments))
                    }
                    c.drawBitmap(proxy, 0f, 0f, p)
                    val hist = ProImageEngine.computeHistogram(graded)
                    graded.recycle()
                    hist
                }
            } finally {
                if (proxy !== bmp) proxy.recycle()
            }
        }
    }

    val fittedRect = remember(canvasSize, previewBitmap) {
        val bmp = previewBitmap
        if (bmp == null) Rect.Zero else computeFittedRect(canvasSize, bmp.width, bmp.height)
    }

    val liveColorMatrix = remember(state.adjustments) {
        ColorMatrix(ProImageEngine.buildColorMatrix(state.adjustments))
    }

    fun requestClose() {
        if (isExporting) return
        if (history.hasUnsavedEdits) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    fun performSendExport() {
        val src = sourceBitmap ?: return
        if (isExporting) return
        exportError = null
        isExporting = true
        scope.launch {
            val renderResult = withContext(AppDispatchers.default) {
                runCatching {
                    val finalBmp = ProImageEngine.renderFinalBitmap(
                        source = src,
                        adjustments = state.adjustments,
                        transform = state.transform,
                        strokes = state.strokes,
                        textOverlays = state.textOverlays
                    )
                    try {
                        ProImageEngine.saveBitmapToCache(context, finalBmp).getOrThrow()
                    } finally {
                        finalBmp.recycle()
                    }
                }
            }
            renderResult.onSuccess { renderedPath ->
                haptic.performTelegramMessageSent(view)
                if (onSendRendered != null) {
                    onSendRendered(isViewOnce, renderedPath)
                } else {
                    onSend(isViewOnce)
                }
                isExporting = false
                onDismiss()
            }.onFailure { err ->
                isExporting = false
                exportError = err.message ?: "Export failed"
                haptic.performPixelReject(view)
            }
        }
    }

    fun performSaveToGallery() {
        val src = sourceBitmap ?: return
        if (isExporting) return
        exportError = null
        isExporting = true
        scope.launch {
            val savedResult = withContext(AppDispatchers.default) {
                runCatching {
                    val finalBmp = ProImageEngine.renderFinalBitmap(
                        source = src,
                        adjustments = state.adjustments,
                        transform = state.transform,
                        strokes = state.strokes,
                        textOverlays = state.textOverlays
                    )
                    try {
                        ProImageEngine.saveBitmapToGallery(context, finalBmp).getOrThrow()
                    } finally {
                        finalBmp.recycle()
                    }
                }
            }
            isExporting = false
            savedResult.onSuccess {
                haptic.performPixelConfirm(view)
                Toast.makeText(context, "Saved to gallery", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                haptic.performPixelReject(view)
                Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cs = MaterialTheme.colorScheme
    val tokens = ThemeManager.tokens
    val semantic = ThemeManager.semanticColors
    val useSideBySide = adaptive.isTwoPaneSplit && !adaptive.isShortAndNarrow
    val outerPadding = if (adaptive.isShortAndNarrow) EchoSpacing.xs else EchoSpacing.md

    Dialog(
        onDismissRequest = { requestClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = cs.surface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = outerPadding, vertical = EchoSpacing.xs)
            ) {
                @Composable
                fun TopBarSlot() {
                    EditorTopBar(
                        canUndo = history.canUndo,
                        canRedo = history.canRedo,
                        isComparing = isComparing,
                        showHistogram = showHistogram,
                        isExporting = isExporting,
                        hasSource = sourceBitmap != null,
                        onClose = { requestClose() },
                        onComparePressChanged = { isComparing = it },
                        onUndo = {
                            history = history.undo()
                            haptic.performPixelTick(view)
                        },
                        onRedo = {
                            history = history.redo()
                            haptic.performPixelTick(view)
                        },
                        onResetAll = {
                            haptic.performTelegramMediaDelete(view)
                            autoEnhanceBase = null
                            autoEnhanceStrength = 1f
                            history = history.resetAll()
                        },
                        onToggleHistogram = {
                            haptic.performPixelTick(view)
                            showHistogram = !showHistogram
                        },
                        onSaveToGallery = { performSaveToGallery() },
                        onPickPhoto = {
                            pickPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }

                @Composable
                fun CanvasViewportSlot(modifier: Modifier) {
                    Surface(
                        modifier = modifier,
                        shape = EchoRadius.cardShape,
                        color = cs.scrim,
                        tonalElevation = EchoElevation.subtle,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { canvasSize = it },
                            contentAlignment = Alignment.Center
                        ) {
                        val bmp = previewBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Photo Studio Canvas",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                                colorFilter = if (isComparing) null else ColorFilter.colorMatrix(liveColorMatrix)
                            )
                        } else if (EchoAnimations.isMotionReduced()) {
                            Text(
                                text = "Loading photo…",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp
                            )
                        } else {
                            CircularProgressIndicator(color = cs.primary)
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (activeTab == StudioEditorTab.DRAW && fittedRect.width > 4f) {
                                        Modifier.pointerInput(activeBrushStyle, brushColor, brushSizePx, fittedRect) {
                                            detectDragGestures(
                                                onDragStart = { pos ->
                                                    if (fittedRect.contains(pos)) {
                                                        haptic.performTelegramPhotoBrushStroke(view)
                                                        val norm = Offset(
                                                            ((pos.x - fittedRect.left) / fittedRect.width).coerceIn(0f, 1f),
                                                            ((pos.y - fittedRect.top) / fittedRect.height).coerceIn(0f, 1f)
                                                        )
                                                        activeStrokePoints = listOf(norm)
                                                    }
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    if (activeStrokePoints.isNotEmpty()) {
                                                        val p = change.position
                                                        val norm = Offset(
                                                            ((p.x - fittedRect.left) / fittedRect.width).coerceIn(0f, 1f),
                                                            ((p.y - fittedRect.top) / fittedRect.height).coerceIn(0f, 1f)
                                                        )
                                                        activeStrokePoints = activeStrokePoints + norm
                                                    }
                                                },
                                                onDragEnd = {
                                                    if (activeStrokePoints.isNotEmpty()) {
                                                        val minSpan = min(fittedRect.width, fittedRect.height).coerceAtLeast(1f)
                                                        val stroke = EditorStroke(
                                                            normalizedPoints = activeStrokePoints,
                                                            color = brushColor,
                                                            strokeWidthFraction = (brushSizePx / minSpan).coerceIn(0.005f, 0.14f),
                                                            style = activeBrushStyle
                                                        )
                                                        history = history.commit(state.copy(strokes = state.strokes + stroke))
                                                        activeStrokePoints = emptyList()
                                                    }
                                                },
                                                onDragCancel = { activeStrokePoints = emptyList() }
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            if (fittedRect.width <= 4f || isComparing) return@Canvas

                            val vig = state.adjustments.vignette
                            if (vig > 0.01f) {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            cs.scrim.copy(alpha = (vig * 0.76f).coerceIn(0f, 0.85f))
                                        ),
                                        center = fittedRect.center,
                                        radius = maxOf(fittedRect.width, fittedRect.height) * 0.68f
                                    ),
                                    topLeft = fittedRect.topLeft,
                                    size = fittedRect.size
                                )
                            }

                            val minDim = min(fittedRect.width, fittedRect.height)
                            fun drawEditorStroke(stroke: EditorStroke) {
                                val absPts = stroke.normalizedPoints.map { n ->
                                    Offset(fittedRect.left + n.x * fittedRect.width, fittedRect.top + n.y * fittedRect.height)
                                }
                                if (absPts.isEmpty()) return
                                val path = ProImageEngine.buildSmoothComposePath(absPts)
                                val w = (stroke.strokeWidthFraction * minDim).coerceAtLeast(2.5f)
                                when (stroke.style) {
                                    EditorBrushStyle.NEON -> {
                                        drawPath(path, stroke.color.copy(alpha = 0.38f), style = Stroke(w * 2.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                        drawPath(path, Color.White, style = Stroke(w * 0.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                    EditorBrushStyle.HIGHLIGHTER -> {
                                        drawPath(path, stroke.color.copy(alpha = 0.42f), style = Stroke(w * 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                    EditorBrushStyle.REDACT_MOSAIC -> {
                                        drawPath(path, cs.surfaceVariant.copy(alpha = 0.78f), style = Stroke(w * 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                        drawPath(path, cs.primary.copy(alpha = 0.30f), style = Stroke(w * 0.45f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                    EditorBrushStyle.PEN -> {
                                        drawPath(path, stroke.color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                }
                            }

                            state.strokes.forEach { drawEditorStroke(it) }

                            if (activeStrokePoints.isNotEmpty()) {
                                drawEditorStroke(
                                    EditorStroke(
                                        normalizedPoints = activeStrokePoints,
                                        color = brushColor,
                                        strokeWidthFraction = (brushSizePx / minDim.coerceAtLeast(1f)),
                                        style = activeBrushStyle
                                    )
                                )
                            }
                        }

                        if (!isComparing && activeTab != StudioEditorTab.CROP && fittedRect.width > 4f) {
                            state.textOverlays.forEach { overlay ->
                                DraggableTextOverlayItem(
                                    overlay = overlay,
                                    imageRect = fittedRect,
                                    isSelected = activeTab == StudioEditorTab.TEXT && selectedTextId == overlay.id,
                                    onSelect = {
                                        selectedTextId = overlay.id
                                        activeTab = StudioEditorTab.TEXT
                                    },
                                    onMove = { nx, ny ->
                                        if (dragBaseline == null) dragBaseline = state
                                        val updated = state.textOverlays.map {
                                            if (it.id == overlay.id) it.copy(xFraction = nx, yFraction = ny) else it
                                        }
                                        history = history.preview(state.copy(textOverlays = updated))
                                    },
                                    onMoveEnd = {
                                        val base = dragBaseline
                                        if (base != null) {
                                            history = history.commitFrom(base)
                                            dragBaseline = null
                                        }
                                    },
                                    onDelete = {
                                        haptic.performTelegramMediaDelete(view)
                                        val filtered = state.textOverlays.filterNot { it.id == overlay.id }
                                        history = history.commit(state.copy(textOverlays = filtered))
                                        selectedTextId = filtered.lastOrNull()?.id
                                    }
                                )
                            }
                        }

                        if (activeTab == StudioEditorTab.CROP && fittedRect.width > 4f) {
                            CropOverlayBox(
                                imageRect = fittedRect,
                                cropState = state.transform,
                                onCropChange = { updated ->
                                    if (dragBaseline == null) dragBaseline = state
                                    history = history.preview(state.copy(transform = updated))
                                },
                                onCropCommit = {
                                    val base = dragBaseline
                                    if (base != null) {
                                        history = history.commitFrom(base)
                                        dragBaseline = null
                                    }
                                }
                            )
                        }

                        if (showHistogram && histogram != null && activeTab != StudioEditorTab.CROP) {
                            RgbHistogramHud(
                                histogram = histogram!!,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(EchoSpacing.sm)
                                    .testTag("photo_editor_histogram_hud")
                            )
                        }

                        if (isComparing) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(EchoSpacing.sm),
                                shape = EchoRadius.pillShape,
                                color = semantic.greenSuccessContainer,
                                border = BorderStroke(1.dp, semantic.greenSuccess.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "ORIGINAL",
                                    color = semantic.onGreenSuccess,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                        }
                    }
                }

                @Composable
                fun ToolsCardSlot(modifier: Modifier = Modifier) {
                    Surface(
                        modifier = modifier,
                        shape = EchoRadius.cardShape,
                        color = cs.surfaceVariant.copy(alpha = 0.68f),
                        tonalElevation = EchoElevation.card,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = EchoSpacing.md, vertical = EchoSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
                        ) {
                            when (activeTab) {
                                StudioEditorTab.FILTERS -> {
                                    FiltersPanel(
                                        selectedPreset = state.adjustments.filterPreset,
                                        filterIntensity = state.adjustments.filterIntensity,
                                        thumbnails = filterThumbnails,
                                        onSelectPreset = { preset ->
                                            haptic.performTelegramPhotoColorSelect(view)
                                            history = history.commit(
                                                state.copy(adjustments = state.adjustments.copy(filterPreset = preset))
                                            )
                                        },
                                        onPreviewIntensity = { intensity ->
                                            if (dragBaseline == null) dragBaseline = state
                                            history = history.preview(
                                                state.copy(adjustments = state.adjustments.copy(filterIntensity = intensity))
                                            )
                                        },
                                        onCommitIntensity = {
                                            val base = dragBaseline
                                            if (base != null) {
                                                history = history.commitFrom(base)
                                                dragBaseline = null
                                            }
                                        }
                                    )
                                }

                                StudioEditorTab.ADJUST -> {
                                    AdjustPanel(
                                        adjustments = state.adjustments,
                                        activeParam = activeAdjustParam,
                                        autoEnhanceActive = autoEnhanceBase != null,
                                        autoEnhanceStrength = autoEnhanceStrength,
                                        onSelectParam = { param ->
                                            haptic.performPixelTick(view)
                                            activeAdjustParam = param
                                        },
                                        onAutoEnhanceTap = {
                                            val bmp = previewBitmap ?: return@AdjustPanel
                                            haptic.performPixelConfirm(view)
                                            val computed = ProImageEngine.computeAutoEnhance(bmp)
                                            autoEnhanceBase = computed
                                            autoEnhanceStrength = 1f
                                            val nextAdj = EditorHistoryState.interpolateAutoEnhance(
                                                basePreset = state.adjustments.filterPreset,
                                                baseIntensity = state.adjustments.filterIntensity,
                                                target = computed,
                                                strength = 1f
                                            )
                                            history = history.commit(state.copy(adjustments = nextAdj))
                                        },
                                        onAutoEnhanceStrengthChange = { strength ->
                                            val target = autoEnhanceBase ?: return@AdjustPanel
                                            if (dragBaseline == null) dragBaseline = state
                                            autoEnhanceStrength = strength
                                            val nextAdj = EditorHistoryState.interpolateAutoEnhance(
                                                basePreset = state.adjustments.filterPreset,
                                                baseIntensity = state.adjustments.filterIntensity,
                                                target = target,
                                                strength = strength
                                            )
                                            history = history.preview(state.copy(adjustments = nextAdj))
                                        },
                                        onAutoEnhanceStrengthCommit = {
                                            val base = dragBaseline
                                            if (base != null) {
                                                history = history.commitFrom(base)
                                                dragBaseline = null
                                            }
                                        },
                                        onPreviewValue = { param, value ->
                                            if (dragBaseline == null) dragBaseline = state
                                            autoEnhanceBase = null
                                            history = history.preview(
                                                state.copy(adjustments = param.write(state.adjustments, value))
                                            )
                                        },
                                        onCommitValue = {
                                            val base = dragBaseline
                                            if (base != null) {
                                                history = history.commitFrom(base)
                                                dragBaseline = null
                                            }
                                        },
                                        onResetParam = { param ->
                                            autoEnhanceBase = null
                                            history = history.resetParam(param)
                                        }
                                    )
                                }

                                StudioEditorTab.CROP -> {
                                    CropPanel(
                                        currentPreset = state.transform.aspectPreset,
                                        onSelectAspect = { preset ->
                                            haptic.performPixelClick(view)
                                            val imgAspect = previewBitmap?.let {
                                                it.width.toFloat() / it.height.toFloat().coerceAtLeast(1f)
                                            } ?: 1f
                                            history = history.commit(
                                                state.copy(
                                                    transform = ProImageEngine.enforceAspectRatio(
                                                        state.transform,
                                                        preset,
                                                        imgAspect
                                                    )
                                                )
                                            )
                                        },
                                        onRotate90 = {
                                            haptic.performPixelClick(view)
                                            val nextRot = (state.transform.rotationDegrees + 90) % 360
                                            history = history.commit(
                                                state.copy(transform = state.transform.copy(rotationDegrees = nextRot))
                                            )
                                        },
                                        onFlipHorizontal = {
                                            haptic.performPixelClick(view)
                                            history = history.commit(
                                                state.copy(
                                                    transform = state.transform.copy(
                                                        flipHorizontal = !state.transform.flipHorizontal
                                                    )
                                                )
                                            )
                                        },
                                        onResetCrop = {
                                            haptic.performPixelTick(view)
                                            history = history.commit(state.copy(transform = CropTransformState()))
                                        }
                                    )
                                }

                                StudioEditorTab.DRAW -> {
                                    DrawPanel(
                                        activeBrushStyle = activeBrushStyle,
                                        brushColor = brushColor,
                                        brushSizePx = brushSizePx,
                                        onSelectBrushStyle = { style ->
                                            haptic.performTelegramPhotoToolSwitch(view)
                                            activeBrushStyle = style
                                        },
                                        onSelectColor = { color ->
                                            haptic.performTelegramPhotoColorSelect(view)
                                            brushColor = color
                                        },
                                        onBrushSizeChange = { brushSizePx = it }
                                    )
                                }

                                StudioEditorTab.TEXT -> {
                                    val selectedOverlay = state.textOverlays.firstOrNull { it.id == selectedTextId }
                                    TextPanel(
                                        selectedOverlay = selectedOverlay,
                                        onAddText = {
                                            editingTextId = null
                                            showTextDialog = true
                                        },
                                        onEditText = { overlay ->
                                            editingTextId = overlay.id
                                            showTextDialog = true
                                        },
                                        onStyleChange = { overlay, style ->
                                            val updated = state.textOverlays.map {
                                                if (it.id == overlay.id) it.copy(style = style) else it
                                            }
                                            history = history.commit(state.copy(textOverlays = updated))
                                        },
                                        onColorChange = { overlay, color ->
                                            val updated = state.textOverlays.map {
                                                if (it.id == overlay.id) it.copy(color = color) else it
                                            }
                                            history = history.commit(state.copy(textOverlays = updated))
                                        },
                                        onScalePreview = { overlay, scale ->
                                            if (dragBaseline == null) dragBaseline = state
                                            val updated = state.textOverlays.map {
                                                if (it.id == overlay.id) it.copy(scale = scale) else it
                                            }
                                            history = history.preview(state.copy(textOverlays = updated))
                                        },
                                        onScaleCommit = {
                                            val base = dragBaseline
                                            if (base != null) {
                                                history = history.commitFrom(base)
                                                dragBaseline = null
                                            }
                                        }
                                    )
                                }
                            }

                            EditorTabDock(
                                activeTab = activeTab,
                                onSelectTab = { tab ->
                                    haptic.performTelegramPhotoToolSwitch(view)
                                    activeTab = tab
                                }
                            )

                            EditorFooterBar(
                                allowViewOnceToggle = allowViewOnceToggle,
                                isViewOnce = isViewOnce,
                                onToggleViewOnce = { next ->
                                    haptic.performMessengerFlameTap(view)
                                    isViewOnce = next
                                },
                                primaryActionLabel = primaryActionLabel,
                                isExporting = isExporting,
                                canExport = sourceBitmap != null,
                                onSendClick = { performSendExport() }
                            )
                        }
                    }
                }

                if (useSideBySide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(EchoSpacing.md)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.15f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
                        ) {
                            TopBarSlot()
                            CanvasViewportSlot(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(0.85f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            ToolsCardSlot(modifier = Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
                    ) {
                        TopBarSlot()
                        CanvasViewportSlot(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                        ToolsCardSlot(modifier = Modifier.fillMaxWidth())
                    }
                }

                ExportStatusOverlay(
                    isExporting = isExporting,
                    errorMessage = exportError,
                    onRetry = { performSendExport() },
                    onCancelError = { exportError = null }
                )
            }
        }
    }

    if (showDiscardDialog) {
        DiscardEditsDialog(
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            },
            onKeepEditing = { showDiscardDialog = false }
        )
    }

    if (showTextDialog) {
        val currentText = editingTextId?.let { id ->
            state.textOverlays.firstOrNull { it.id == id }?.text
        } ?: ""
        TextOverlayInputDialog(
            initialText = currentText,
            onConfirm = { caption ->
                if (editingTextId != null) {
                    val updated = state.textOverlays.map {
                        if (it.id == editingTextId) it.copy(text = caption) else it
                    }
                    history = history.commit(state.copy(textOverlays = updated))
                } else {
                    val item = EditorTextOverlay(
                        id = UUID.randomUUID().toString().take(8),
                        text = caption,
                        color = brushColor
                    )
                    history = history.commit(state.copy(textOverlays = state.textOverlays + item))
                    selectedTextId = item.id
                }
                showTextDialog = false
                editingTextId = null
            },
            onDismiss = {
                showTextDialog = false
                editingTextId = null
            }
        )
    }
}

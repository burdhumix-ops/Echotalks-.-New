package co.znxdnd.echotalk.ui.screens.editor

import android.graphics.Bitmap
import android.view.SurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import co.znxdnd.echotalk.data.editor.DrawPoint
import co.znxdnd.echotalk.data.editor.DrawStroke
import co.znxdnd.echotalk.data.editor.EditDocument
import co.znxdnd.echotalk.data.editor.EditorAspectRatio
import co.znxdnd.echotalk.data.editor.EditorMediaKind
import co.znxdnd.echotalk.data.editor.FilterPresets
import co.znxdnd.echotalk.data.editor.StickerLayer
import co.znxdnd.echotalk.data.editor.TextLayer
import co.znxdnd.echotalk.data.media.compat.FallbackMediaPlayer
import java.util.UUID

/**
 * Unified preview stage for photos, videos, and audio clips.
 * Supports aspect ratio frames, live color matrix preview, long-press Before/After,
 * pinch-zoom, freehand drawing, and draggable text/sticker overlays.
 */
@Composable
fun EditorPreviewStage(
    doc: EditDocument,
    previewBitmap: Bitmap?,
    mediaPlayer: FallbackMediaPlayer?,
    playbackError: String?,
    isDrawMode: Boolean,
    brushColorArgb: Long,
    brushWidth: Float,
    isEraser: Boolean,
    onRetryPlayback: () -> Unit,
    onAddStroke: (DrawStroke) -> Unit,
    onUpdateTextLayer: (TextLayer) -> Unit,
    onUpdateStickerLayer: (StickerLayer) -> Unit,
    modifier: Modifier = Modifier
) {
    var showOriginal by remember { mutableStateOf(false) }
    var stageZoom by remember { mutableFloatStateOf(1f) }
    val activeStrokePts = remember { mutableStateListOf<DrawPoint>() }

    val colorFilter = remember(doc.filterId, doc.filterIntensity, doc.adjustments, showOriginal) {
        if (showOriginal) null
        else ColorFilter.colorMatrix(ColorMatrix(FilterPresets.buildColorMatrix(doc.filterId, doc.filterIntensity, doc.adjustments)))
    }
    val chosenRatio = remember(doc.aspectRatioId) { EditorAspectRatio.fromId(doc.aspectRatioId).ratio }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .pointerInput(isDrawMode) {
                if (!isDrawMode) {
                    detectTapGestures(onPress = { showOriginal = true; tryAwaitRelease(); showOriginal = false })
                }
            }
            .testTag("editor_preview_stage"),
        contentAlignment = Alignment.Center
    ) {
        if (playbackError != null && doc.mediaKind != EditorMediaKind.PHOTO) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.padding(24.dp).testTag("editor_playback_error_card")
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(playbackError, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onRetryPlayback, modifier = Modifier.padding(top = 12.dp)) { Text("Try again") }
                }
            }
            return@BoxWithConstraints
        }

        val frameModifier = if (chosenRatio != null) Modifier.aspectRatio(chosenRatio).padding(8.dp)
        else Modifier.fillMaxSize().padding(8.dp)

        Box(
            modifier = frameModifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .graphicsLayer {
                    scaleX = stageZoom * (if (doc.flipHorizontal) -1f else 1f)
                    scaleY = stageZoom * (if (doc.flipVertical) -1f else 1f)
                    rotationZ = doc.rotationDeg.toFloat()
                }
                .pointerInput(isDrawMode) {
                    if (!isDrawMode) {
                        detectTransformGestures { _, _, zoom, _ -> stageZoom = (stageZoom * zoom).coerceIn(1f, 3f) }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when (doc.mediaKind) {
                EditorMediaKind.PHOTO -> {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "Edited photo preview",
                            contentScale = ContentScale.Fit,
                            colorFilter = colorFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text("Choose a photo to edit", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                EditorMediaKind.VIDEO -> mediaPlayer?.let { mp ->
                    AndroidView(
                        factory = { ctx -> SurfaceView(ctx).also { mp.player.setVideoSurfaceView(it) } },
                        update = { mp.player.setVideoSurfaceView(it) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                EditorMediaKind.AUDIO -> Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Audio clip preview",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(32.dp).size(64.dp)
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isDrawMode, brushColorArgb, brushWidth, isEraser) {
                        if (!isDrawMode) return@pointerInput
                        detectDragGestures(
                            onDragStart = { offset ->
                                activeStrokePts.clear()
                                activeStrokePts.add(DrawPoint(offset.x / size.width, offset.y / size.height))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activeStrokePts.add(
                                    DrawPoint((change.position.x / size.width).coerceIn(0f, 1f), (change.position.y / size.height).coerceIn(0f, 1f))
                                )
                            },
                            onDragEnd = {
                                if (activeStrokePts.size >= 2) {
                                    onAddStroke(DrawStroke(UUID.randomUUID().toString(), activeStrokePts.toList(), if (isEraser) 0L else brushColorArgb, brushWidth, isEraser))
                                }
                                activeStrokePts.clear()
                            }
                        )
                    }
            ) {
                fun drawPts(pts: List<DrawPoint>, color: Color, width: Float) {
                    if (pts.size < 2) return
                    val path = Path().apply {
                        moveTo(pts.first().x * size.width, pts.first().y * size.height)
                        pts.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                    }
                    drawPath(path, color = color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                doc.drawingStrokes.filterNot { it.isEraser }.forEach { s -> drawPts(s.points, Color(s.colorArgb.toInt()), s.widthPx) }
                if (activeStrokePts.size >= 2 && !isEraser) drawPts(activeStrokePts, Color(brushColorArgb.toInt()), brushWidth)
            }

            EditorOverlayStageLayer(doc, onUpdateTextLayer, onUpdateStickerLayer)

            if (showOriginal) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.8f),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                ) {
                    Text(
                        text = "Original",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

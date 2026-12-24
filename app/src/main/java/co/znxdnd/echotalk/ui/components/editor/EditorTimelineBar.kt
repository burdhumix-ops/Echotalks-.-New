package co.znxdnd.echotalk.ui.components.editor

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.editor.EditDocument
import co.znxdnd.echotalk.data.editor.EditRules
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics
import kotlin.math.abs
import kotlin.math.sin

/**
 * Calm, theme-token timeline bar for video and audio clips:
 * waveform bars, dual trim handles with haptic snap, playhead, split/delete, and cover frame marker.
 */
@Composable
fun EditorTimelineBar(
    doc: EditDocument,
    playheadMs: Long,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onTrimChange: (Long, Long) -> Unit,
    onSplit: () -> Unit,
    onDeleteSelected: () -> Unit,
    onSetCoverFrame: (Long) -> Unit,
    showCoverButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticManager = remember(context) { EchoHapticManager.getInstance(context) }
    val duration = doc.sourceDurationMs.coerceAtLeast(1L)
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val primary = MaterialTheme.colorScheme.primary
    val surfaceVar = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val errorCol = MaterialTheme.colorScheme.error
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    val startFrac = (doc.trimStartMs.toFloat() / duration).coerceIn(0f, 1f)
    val endFrac = (doc.effectiveEndMs.toFloat() / duration).coerceIn(startFrac, 1f)
    val playFrac = (playheadMs.toFloat() / duration).coerceIn(0f, 1f)
    val coverFrac = (doc.coverFrameTimeMs.toFloat() / duration).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("editor_timeline_bar"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("editor_play_pause_btn")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(surfaceVar)
                    .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(duration, doc.trimStartMs, doc.effectiveEndMs) {
                        var draggingStart = false
                        var draggingEnd = false
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val xFrac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                                draggingStart = abs(xFrac - startFrac) < 0.08f
                                draggingEnd = !draggingStart && abs(xFrac - endFrac) < 0.08f
                                if (!draggingStart && !draggingEnd) {
                                    onSeek((xFrac * duration).toLong())
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val xFrac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                                val targetMs = (xFrac * duration).toLong()
                                when {
                                    draggingStart -> {
                                        val nextStart = targetMs.coerceIn(0L, (doc.effectiveEndMs - EditRules.MIN_TRIM_DURATION_MS).coerceAtLeast(0L))
                                        if (nextStart == 0L || abs(nextStart - playheadMs) < 120L) {
                                            EchoHaptics.tick(view, hapticManager.isVibrationEnabled)
                                        }
                                        onTrimChange(nextStart, doc.effectiveEndMs)
                                    }
                                    draggingEnd -> {
                                        val nextEnd = targetMs.coerceIn((doc.trimStartMs + EditRules.MIN_TRIM_DURATION_MS).coerceAtMost(duration), duration)
                                        if (nextEnd == duration || abs(nextEnd - playheadMs) < 120L) {
                                            EchoHaptics.tick(view, hapticManager.isVibrationEnabled)
                                        }
                                        onTrimChange(doc.trimStartMs, nextEnd)
                                    }
                                    else -> onSeek(targetMs)
                                }
                            }
                        )
                    }
                    .semantics { contentDescription = "Timeline from ${formatMs(doc.trimStartMs)} to ${formatMs(doc.effectiveEndMs)}" }
                    .testTag("editor_trim_track")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bars = 40
                    val step = size.width / bars
                    for (i in 0 until bars) {
                        val frac = i.toFloat() / bars
                        val active = frac in startFrac..endFrac
                        val hFrac = (0.28f + 0.52f * abs(sin(i * 0.72f))).coerceIn(0.2f, 0.85f)
                        val barH = size.height * hFrac
                        drawRoundRect(
                            color = if (active) primary.copy(alpha = 0.5f) else onSurfaceVar.copy(alpha = 0.25f),
                            topLeft = Offset(i * step + 2f, (size.height - barH) / 2f),
                            size = Size((step - 4f).coerceAtLeast(2f), barH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                    // Selected trim handles
                    val handleW = 10f
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset((startFrac * size.width - handleW / 2f).coerceIn(0f, size.width - handleW), 0f),
                        size = Size(handleW, size.height),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset((endFrac * size.width - handleW / 2f).coerceIn(0f, size.width - handleW), 0f),
                        size = Size(handleW, size.height),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    // Cover marker
                    if (showCoverButton && doc.coverFrameTimeMs > 0L) {
                        val cx = coverFrac * size.width
                        drawCircle(color = onPrimary, radius = 6f, center = Offset(cx, 10f))
                    }
                    // Playhead line
                    val px = playFrac * size.width
                    drawLine(
                        color = errorCol,
                        start = Offset(px, 0f),
                        end = Offset(px, size.height),
                        strokeWidth = 3f
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${formatMs(doc.trimStartMs)} – ${formatMs(doc.effectiveEndMs)} (${formatMs(doc.playbackDurationMs)})",
                style = MaterialTheme.typography.labelMedium,
                color = onSurfaceVar,
                fontWeight = FontWeight.Medium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onSplit,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_split_btn")
                ) {
                    Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Split", style = MaterialTheme.typography.labelMedium)
                }
                if (doc.segments.size > 1) {
                    IconButton(
                        onClick = onDeleteSelected,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_delete_segment_btn")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete selected segment", tint = errorCol)
                    }
                }
                if (showCoverButton) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(surfaceVar)
                            .clickable { onSetCoverFrame(playheadMs) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("editor_set_cover_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Image, contentDescription = "Use current frame as cover", modifier = Modifier.size(16.dp))
                            Text("Cover", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}

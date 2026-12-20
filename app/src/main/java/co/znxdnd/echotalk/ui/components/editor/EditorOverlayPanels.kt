package co.znxdnd.echotalk.ui.components.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.editor.EditorTextAlign
import co.znxdnd.echotalk.data.editor.EditorTextFontStyle
import co.znxdnd.echotalk.data.editor.StickerLayer
import co.znxdnd.echotalk.data.editor.TextLayer
import java.util.UUID

private val EDITOR_SWATCHES = listOf(
    0xFFFFFFFFL, 0xFF141218L, 0xFFFF5A5FL, 0xFFFFC857L, 0xFF3DDC97L, 0xFF4DA6FFL, 0xFFC77DFFL
)

private val QUICK_EMOJIS = listOf("😊", "🔥", "❤️", "✨", "🎉", "😂", "👏", "🌟", "🎵", "💯", "🙌", "💫")

@Composable
fun EditorTextPanel(
    onAddTextLayer: (TextLayer) -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    var colorArgb by remember { mutableStateOf(0xFFFFFFFFL) }
    var fontStyle by remember { mutableStateOf(EditorTextFontStyle.MODERN) }
    var align by remember { mutableStateOf(EditorTextAlign.CENTER) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("editor_text_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(120) },
                placeholder = { Text("Add text…") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("editor_text_input")
            )
            Button(
                onClick = {
                    if (draft.isNotBlank()) {
                        onAddTextLayer(
                            TextLayer(
                                id = UUID.randomUUID().toString(),
                                text = draft.trim(),
                                colorArgb = colorArgb,
                                fontStyle = fontStyle,
                                align = align
                            )
                        )
                        draft = ""
                    }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_add_text_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("Add")
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(EditorTextFontStyle.entries, key = { it.id }) { style ->
                FilterChip(
                    selected = fontStyle == style,
                    onClick = { fontStyle = style },
                    label = { Text(style.label) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
            items(EditorTextAlign.entries, key = { it.id }) { a ->
                FilterChip(
                    selected = align == a,
                    onClick = { align = a },
                    label = { Text(a.label) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }
        ColorSwatchRow(selected = colorArgb, onSelect = { colorArgb = it })
    }
}

@Composable
fun EditorStickerPanel(
    onAddSticker: (StickerLayer) -> Unit,
    onOpenStickerDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("editor_sticker_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap an emoji or browse sticker packs",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (onOpenStickerDrawer != null) {
                Button(
                    onClick = onOpenStickerDrawer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .padding(start = 8.dp)
                        .testTag("editor_open_sticker_drawer_btn")
                ) {
                    Text("Browse Packs")
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(QUICK_EMOJIS) { emoji ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(52.dp)
                        .clip(CircleShape)
                        .clickable {
                            onAddSticker(
                                StickerLayer(
                                    id = UUID.randomUUID().toString(),
                                    stickerRef = emoji,
                                    label = emoji,
                                    isEmoji = true
                                )
                            )
                        }
                        .testTag("editor_sticker_$emoji")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(emoji, fontSize = 26.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun EditorDrawPanel(
    selectedColorArgb: Long,
    brushWidth: Float,
    isEraser: Boolean,
    onColorChange: (Long) -> Unit,
    onWidthChange: (Float) -> Unit,
    onToggleEraser: () -> Unit,
    onUndoStroke: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("editor_draw_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isEraser,
                    onClick = { if (isEraser) onToggleEraser() },
                    label = { Text("Pen") },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_draw_pen_btn")
                )
                FilterChip(
                    selected = isEraser,
                    onClick = { if (!isEraser) onToggleEraser() },
                    label = { Text("Eraser") },
                    leadingIcon = { Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_draw_eraser_btn")
                )
            }
            IconButton(
                onClick = onUndoStroke,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_draw_undo_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo last stroke")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Size", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = brushWidth,
                onValueChange = onWidthChange,
                valueRange = 3f..28f,
                modifier = Modifier.weight(1f).testTag("editor_draw_width_slider")
            )
        }
        ColorSwatchRow(selected = selectedColorArgb, onSelect = onColorChange)
    }
}

@Composable
private fun ColorSwatchRow(selected: Long, onSelect: (Long) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(EDITOR_SWATCHES) { argb ->
            val isSel = argb == selected
            Surface(
                shape = CircleShape,
                color = Color(argb.toInt()),
                border = if (isSel) BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(Color(argb.toInt()).toArgb().toLong() and 0xFFFFFFFFL) }
            ) {}
        }
    }
}

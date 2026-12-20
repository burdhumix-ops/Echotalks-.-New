package co.znxdnd.echotalk.ui.components.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.editor.EditDocument
import co.znxdnd.echotalk.data.editor.EditRules
import co.znxdnd.echotalk.data.editor.EditorMediaKind
import co.znxdnd.echotalk.data.editor.ExportPreset
import co.znxdnd.echotalk.data.editor.ExportVersionRecord
import java.text.DateFormat
import java.util.Date

@Composable
fun EditorSaveOptionsDialog(
    doc: EditDocument,
    customPresets: List<ExportPreset>,
    exportVersions: List<ExportVersionRecord>,
    onSelectPreset: (String) -> Unit,
    onSaveCustomPreset: (name: String, maxShortSide: Int?, bitrateMbps: Int?) -> Unit,
    onSaveDraft: () -> Unit,
    onSaveToGallery: () -> Unit,
    onUseAsStory: () -> Unit,
    onUseAsPost: () -> Unit,
    onExportBeforeAfter: (caption: String) -> Unit,
    onOpenDrafts: () -> Unit,
    onDismiss: () -> Unit
) {
    val allPresets = remember(customPresets) { EditRules.BUILT_IN_EXPORT_PRESETS + customPresets }
    var presetName by remember { mutableStateOf("") }
    var shareCaption by remember { mutableStateOf("") }
    var showNewPreset by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save & Export") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Quality preset", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                allPresets.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { preset ->
                            FilterChip(
                                selected = doc.exportPresetId == preset.id,
                                onClick = { onSelectPreset(preset.id) },
                                label = { Text(preset.name, maxLines = 1) },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("editor_preset_${preset.id}")
                            )
                        }
                    }
                }
                if (EditRules.canAddCustomPreset(customPresets)) {
                    if (!showNewPreset) {
                        TextButton(
                            onClick = { showNewPreset = true },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { Text("+ Save custom preset (up to 5)") }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = presetName,
                                onValueChange = { presetName = it.take(24) },
                                label = { Text("Preset name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                if (presetName.isNotBlank()) {
                                    onSaveCustomPreset(presetName.trim(), 1080, 6)
                                    presetName = ""
                                    showNewPreset = false
                                }
                            }) { Text("Save") }
                        }
                    }
                }

                HorizontalDivider()

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSaveDraft, modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("editor_save_draft_action")) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Text(" Draft")
                    }
                    OutlinedButton(onClick = onSaveToGallery, modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("editor_save_gallery_action")) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Text(" Gallery")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onUseAsStory, modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("editor_use_story_btn")) {
                        Text("Use as Story")
                    }
                    Button(onClick = onUseAsPost, modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("editor_use_post_btn")) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Text(" Post")
                    }
                }

                if (doc.mediaKind == EditorMediaKind.PHOTO) {
                    OutlinedTextField(
                        value = shareCaption,
                        onValueChange = { shareCaption = it.take(64) },
                        label = { Text("Before/after caption (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onExportBeforeAfter(shareCaption) },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("editor_before_after_btn")
                    ) {
                        Icon(Icons.Default.Compare, contentDescription = null)
                        Text(" Share Before / After Card")
                    }
                }

                TextButton(
                    onClick = onOpenDrafts,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_open_drafts_btn")
                ) { Text("View saved drafts") }

                if (exportVersions.isNotEmpty()) {
                    Text("Recent versions (${exportVersions.size}/5)", style = MaterialTheme.typography.labelMedium)
                    exportVersions.take(5).forEach { v ->
                        Text(
                            text = "${v.presetName} · ${v.sizeBytes / 1024} KB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun EditorDraftsDialog(
    drafts: List<EditDocument>,
    recentlyDeletedDraft: EditDocument?,
    onOpenDraft: (EditDocument) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onUndoDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saved Drafts") },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recentlyDeletedDraft != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.inverseSurface,
                        modifier = Modifier.fillMaxWidth().testTag("editor_draft_undo_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Draft deleted", color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = onUndoDelete, modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_draft_undo_btn")) {
                                Text("Undo", color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (drafts.isEmpty()) {
                    Text(
                        text = "No drafts yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("editor_drafts_empty")
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(drafts, key = { it.id }) { draft ->
                            val dateStr = remember(draft.updatedAtMs) {
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(draft.updatedAtMs))
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenDraft(draft) }
                                    .testTag("editor_draft_item_${draft.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${draft.mediaKind.name.lowercase().replaceFirstChar { it.uppercase() }} edit", fontWeight = FontWeight.SemiBold)
                                        Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(
                                        onClick = { onDeleteDraft(draft.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_delete_draft_${draft.id}")
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete draft", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun EditorTipBanner(
    tipKey: String,
    onGotIt: () -> Unit
) {
    val msg = when {
        tipKey.contains("video") -> "Tip: Drag the timeline handles to trim, tap Split at the playhead, or hold the preview for Before/After."
        tipKey.contains("audio") -> "Tip: Drag handles to trim your clip and adjust volume before saving."
        else -> "Tip: Hold the preview to compare Before/After, or tap AI Ideas for caption and filter suggestions."
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).testTag("editor_tip_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = msg,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onGotIt, modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_tip_got_it_btn")) {
                Text("Got it")
            }
        }
    }
}

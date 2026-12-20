package co.znxdnd.echotalk.ui.components.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.editor.CaptionCue
import java.util.UUID

@Composable
fun EditorCaptionsPanel(
    captions: List<CaptionCue>,
    playheadMs: Long,
    onUpdateCaptions: (List<CaptionCue>) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("editor_captions_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(100) },
                placeholder = { Text("Caption text at current time…") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("editor_caption_input")
            )
            OutlinedButton(
                onClick = {
                    if (text.isNotBlank()) {
                        val cue = CaptionCue(
                            id = UUID.randomUUID().toString(),
                            text = text.trim(),
                            startMs = playheadMs,
                            endMs = playheadMs + 3_000L
                        )
                        onUpdateCaptions((captions + cue).sortedBy { it.startMs })
                        text = ""
                    }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_add_caption_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Add")
            }
        }
        if (captions.isEmpty()) {
            Text(
                text = "No captions yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(92.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(captions, key = { it.id }) { cue ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${cue.startMs / 1000L}s–${cue.endMs / 1000L}s: ${cue.text}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onUpdateCaptions(captions.filterNot { it.id == cue.id }) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete caption")
                        }
                    }
                }
            }
        }
    }
}

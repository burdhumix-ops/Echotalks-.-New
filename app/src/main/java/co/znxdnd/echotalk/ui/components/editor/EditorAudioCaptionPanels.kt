package co.znxdnd.echotalk.ui.components.editor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.audio.VoiceNoteRecorder
import co.znxdnd.echotalk.data.editor.MusicClipDoc
import co.znxdnd.echotalk.data.editor.VoiceOverClipDoc
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun EditorMusicPanel(
    musicClip: MusicClipDoc?,
    onOpenMusicPicker: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onRemoveMusic: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("editor_music_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (musicClip == null) {
            Text(
                text = "No music yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onOpenMusicPicker,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_pick_music_btn")
            ) {
                Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" Add music")
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(musicClip.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    if (musicClip.artist.isNotBlank()) {
                        Text(musicClip.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(
                    onClick = onOpenMusicPicker,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_change_music_btn")
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = "Change music")
                }
                IconButton(
                    onClick = onRemoveMusic,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_remove_music_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Remove music")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Volume", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = musicClip.volume.toFloat(),
                    onValueChange = { onVolumeChange(it.toInt()) },
                    valueRange = 0f..200f,
                    modifier = Modifier.weight(1f).testTag("editor_music_vol_slider")
                )
                Text("${musicClip.volume}%", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun EditorVoiceOverPanel(
    voiceOvers: List<VoiceOverClipDoc>,
    playheadMs: Long,
    onAddVoiceOver: (VoiceOverClipDoc) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember(context) { VoiceNoteRecorder(context) }
    val liveLevel by recorder.liveLevel.collectAsState()
    var isRecording by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(0) }
    var permissionError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(recorder) {
        onDispose { recorder.cancelRecording() }
    }

    fun startWithCountdown() {
        permissionError = null
        scope.launch {
            for (c in 3 downTo 1) {
                countdown = c
                delay(650L)
            }
            countdown = 0
            val started = recorder.startRecording()
            if (started) isRecording = true else permissionError = "Microphone isn't available right now."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startWithCountdown() else permissionError = "Microphone permission is needed to record voice-over."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("editor_voice_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isRecording) {
                Button(
                    onClick = {
                        scope.launch {
                            val note = recorder.stopAndSave()
                            isRecording = false
                            if (note != null) {
                                onAddVoiceOver(
                                    VoiceOverClipDoc(
                                        id = UUID.randomUUID().toString(),
                                        filePath = note.filePath,
                                        timelineStartMs = playheadMs,
                                        durationMs = note.durationSeconds * 1000L
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_voice_stop_btn")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Text(" Stop")
                }
                LinearProgressIndicator(
                    progress = { liveLevel.coerceIn(0f, 1f) },
                    modifier = Modifier.weight(1f).height(8.dp)
                )
            } else {
                Button(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) startWithCountdown() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    enabled = countdown == 0,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_voice_record_btn")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Text(if (countdown > 0) " Starting in $countdown…" else " Record voice-over")
                }
            }
        }
        permissionError?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        if (voiceOvers.isEmpty()) {
            Text("No voice-over clips yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            voiceOvers.forEachIndexed { idx, clip ->
                Text(
                    text = "Voice clip ${idx + 1} · ${clip.durationMs / 1000L}s",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

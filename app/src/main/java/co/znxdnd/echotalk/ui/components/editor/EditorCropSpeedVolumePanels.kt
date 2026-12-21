package co.znxdnd.echotalk.ui.components.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.editor.EditRules
import co.znxdnd.echotalk.data.editor.EditorAspectRatio

@Composable
fun EditorCropPanel(
    selectedRatioId: String,
    rotationDeg: Int,
    onSelectRatio: (EditorAspectRatio) -> Unit,
    onRotate90: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onResetCrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("editor_crop_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EditorAspectRatio.entries, key = { it.id }) { ratio ->
                FilterChip(
                    selected = ratio.id == selectedRatioId,
                    onClick = { onSelectRatio(ratio) },
                    label = { Text(ratio.label) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_aspect_${ratio.id}")
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRotate90,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("editor_rotate_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null)
                Text(" ${rotationDeg}°")
            }
            OutlinedButton(
                onClick = onFlipH,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("editor_flip_h_btn")
            ) {
                Icon(Icons.Default.Flip, contentDescription = null)
                Text(" Flip H")
            }
            OutlinedButton(
                onClick = onFlipV,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_flip_v_btn")
            ) {
                Text("Flip V")
            }
            OutlinedButton(
                onClick = onResetCrop,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_crop_reset_btn")
            ) {
                Text("Reset")
            }
        }
    }
}

@Composable
fun EditorSpeedPanel(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("editor_speed_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EditRules.SPEED_PRESETS.forEach { preset ->
                val active = kotlin.math.abs(speed - preset) < 0.01f
                FilterChip(
                    selected = active,
                    onClick = { onSpeedChange(preset) },
                    label = { Text("${preset}x") },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_speed_${preset}")
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Speed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            Slider(
                value = speed,
                onValueChange = { onSpeedChange((it * 20).toInt() / 20f) },
                valueRange = EditRules.MIN_SPEED..EditRules.MAX_SPEED,
                modifier = Modifier.weight(1f).testTag("editor_speed_slider")
            )
            Text(
                text = "${"%.2f".format(speed)}x",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(46.dp)
            )
        }
    }
}

@Composable
fun EditorVolumePanel(
    videoVolume: Int,
    musicVolume: Int?,
    voiceVolume: Int?,
    onVideoVolumeChange: (Int) -> Unit,
    onMusicVolumeChange: (Int) -> Unit,
    onVoiceVolumeChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("editor_volume_panel"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        VolumeRow("Original", videoVolume, onVideoVolumeChange)
        if (musicVolume != null) VolumeRow("Music", musicVolume, onMusicVolumeChange)
        if (voiceVolume != null) VolumeRow("Voice", voiceVolume, onVoiceVolumeChange)
    }
}

@Composable
private fun VolumeRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(72.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = EditRules.MIN_VOLUME.toFloat()..EditRules.MAX_VOLUME.toFloat(),
            modifier = Modifier.weight(1f).testTag("editor_vol_${label.lowercase()}")
        )
        Text(
            text = "$value%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(42.dp)
        )
    }
}

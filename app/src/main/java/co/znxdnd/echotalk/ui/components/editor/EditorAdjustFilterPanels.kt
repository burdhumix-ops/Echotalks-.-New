package co.znxdnd.echotalk.ui.components.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.editor.ColorAdjustmentsDoc
import co.znxdnd.echotalk.data.editor.FilterPresets
import co.znxdnd.echotalk.data.editor.FilterRecipe

@Composable
fun EditorFiltersPanel(
    selectedFilterId: String,
    intensity: Int,
    previewBitmap: Bitmap?,
    recipes: List<FilterRecipe>,
    onSelectFilter: (String) -> Unit,
    onIntensityChange: (Int) -> Unit,
    onApplyRecipe: (FilterRecipe) -> Unit,
    onSaveRecipe: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSaveRecipeDialog by remember { mutableStateOf(false) }
    var recipeName by remember { mutableStateOf("") }
    val thumbBmp = remember(previewBitmap) { previewBitmap?.asImageBitmap() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("editor_filters_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(FilterPresets.ALL, key = { it.id }) { preset ->
                val selected = preset.id == selectedFilterId
                val matrix = remember(preset.id) {
                    ColorMatrix(FilterPresets.buildColorMatrix(preset.id, 100, ColorAdjustmentsDoc()))
                }
                Column(
                    modifier = Modifier
                        .width(72.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectFilter(preset.id) }
                        .padding(4.dp)
                        .testTag("editor_filter_${preset.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(56.dp)
                    ) {
                        if (thumbBmp != null) {
                            Image(
                                bitmap = thumbBmp,
                                contentDescription = preset.name,
                                contentScale = ContentScale.Crop,
                                colorFilter = ColorFilter.colorMatrix(matrix),
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(preset.name.take(2), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (selectedFilterId != "original") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Intensity", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                Slider(
                    value = intensity.toFloat(),
                    onValueChange = { onIntensityChange(it.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f).testTag("editor_filter_intensity_slider")
                )
                Text("$intensity%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { showSaveRecipeDialog = true },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_save_recipe_btn")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Save recipe", style = MaterialTheme.typography.labelMedium)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(recipes, key = { it.id }) { recipe ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onApplyRecipe(recipe) }
                    ) {
                        Text(
                            text = recipe.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }

    if (showSaveRecipeDialog) {
        AlertDialog(
            onDismissRequest = { showSaveRecipeDialog = false },
            title = { Text("Save Filter Recipe") },
            text = {
                OutlinedTextField(
                    value = recipeName,
                    onValueChange = { recipeName = it.take(24) },
                    label = { Text("Recipe name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_recipe_name_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (recipeName.isNotBlank()) {
                            onSaveRecipe(recipeName.trim())
                            recipeName = ""
                            showSaveRecipeDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveRecipeDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun EditorAdjustPanel(
    adjustments: ColorAdjustmentsDoc,
    onChange: (ColorAdjustmentsDoc) -> Unit,
    onAutoEnhance: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("editor_adjust_panel"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onAutoEnhance,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_auto_enhance_btn")
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Auto-enhance", style = MaterialTheme.typography.labelMedium)
            }
            TextButton(
                onClick = onReset,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_adjust_reset_btn")
            ) {
                Text("Reset")
            }
        }
        AdjustSliderRow("Brightness", adjustments.brightness) { onChange(adjustments.copy(brightness = it)) }
        AdjustSliderRow("Contrast", adjustments.contrast) { onChange(adjustments.copy(contrast = it)) }
        AdjustSliderRow("Saturation", adjustments.saturation) { onChange(adjustments.copy(saturation = it)) }
        AdjustSliderRow("Warmth", adjustments.warmth) { onChange(adjustments.copy(warmth = it)) }
    }
}

@Composable
private fun AdjustSliderRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(80.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = -100f..100f,
            modifier = Modifier.weight(1f).testTag("editor_slider_${label.lowercase()}")
        )
        Text(
            text = if (value > 0) "+$value" else "$value",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(34.dp)
        )
    }
}

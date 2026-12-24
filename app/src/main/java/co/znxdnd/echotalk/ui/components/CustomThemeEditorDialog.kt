package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import co.znxdnd.echotalk.data.personalization.CustomTheme
import co.znxdnd.echotalk.data.personalization.CustomThemeContrastRules
import co.znxdnd.echotalk.data.personalization.SemanticColorRoles
import co.znxdnd.echotalk.data.personalization.SemanticColorRoles.Companion.toHex
import java.util.Locale

@Composable
fun CustomThemeEditorDialog(
    theme: CustomTheme,
    onDismiss: () -> Unit,
    onSave: (CustomTheme) -> Unit
) {
    var name by remember(theme.id) { mutableStateOf(theme.name) }
    var roles by remember(theme.id) { mutableStateOf(theme.colors) }
    var isDark by remember(theme.id) { mutableStateOf(theme.isDark) }
    var showAdvancedRoles by remember { mutableStateOf(false) }

    val validation = remember(roles) { CustomThemeContrastRules.validateWcagAa(roles) }
    val onPrimary = remember(roles.primary) { CustomThemeContrastRules.bestOnColor(roles.primary) }
    val onBubble = remember(roles.personalDmBubble) { CustomThemeContrastRules.bestOnColor(roles.personalDmBubble) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Custom Theme Editor", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "WCAG AA (>= 4.5:1) enforced before saving",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Theme Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_theme_name_input")
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = roles.mainBackground,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = name.ifBlank { "Preview" },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = roles.primaryText
                            )
                            val badgeColor = if (validation.isPassing) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                            val badgeTextColor = if (validation.isPassing) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onError
                            }
                            Surface(shape = RoundedCornerShape(6.dp), color = badgeColor) {
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Min %.1f:1 %s",
                                        validation.minRatio,
                                        if (validation.isPassing) "AA PASS" else "LOW CONTRAST"
                                    ),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeTextColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = roles.cardSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Card Surface • Secondary preview text", fontSize = 10.5.sp, color = roles.secondaryText)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = roles.personalDmBubble) {
                                        Text(
                                            text = "DM Bubble",
                                            fontSize = 10.sp,
                                            color = onBubble,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(8.dp), color = roles.primary) {
                                        Text(
                                            text = "Primary Button",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!validation.isPassing) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth().testTag("contrast_error_banner")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Text("Failing WCAG AA (>= 4.5:1):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                                TextButton(
                                    onClick = { roles = CustomThemeContrastRules.autoFixForWcagAa(roles) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Auto-fix", fontSize = 11.sp)
                                }
                            }
                            validation.failures.forEach { failure ->
                                Text("• ${failure.formatSummary()}", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                val coreRoles = listOf(
                    "Primary Accent" to roles.primary to { c: Color -> roles = roles.copy(primary = c) },
                    "Main Background" to roles.mainBackground to { c: Color ->
                        roles = roles.copy(mainBackground = c)
                        isDark = CustomThemeContrastRules.bestOnColor(c) == Color.White
                    },
                    "Card / Surface" to roles.cardSurface to { c: Color -> roles = roles.copy(cardSurface = c) },
                    "Primary Text" to roles.primaryText to { c: Color -> roles = roles.copy(primaryText = c) },
                    "Outgoing DM Bubble" to roles.personalDmBubble to { c: Color -> roles = roles.copy(personalDmBubble = c) }
                )
                val extraRoles = listOf(
                    "Secondary Text" to roles.secondaryText to { c: Color -> roles = roles.copy(secondaryText = c) },
                    "Secondary Color" to roles.secondary to { c: Color -> roles = roles.copy(secondary = c) },
                    "Vibrant Accent" to roles.accent to { c: Color -> roles = roles.copy(accent = c) },
                    "Secondary Background" to roles.secondaryBackground to { c: Color -> roles = roles.copy(secondaryBackground = c) },
                    "Borders / Dividers" to roles.bordersDividers to { c: Color -> roles = roles.copy(bordersDividers = c) },
                    "Selection Highlight" to roles.selectionHighlight to { c: Color -> roles = roles.copy(selectionHighlight = c) },
                    "Public Room Accent" to roles.publicRoomAccent to { c: Color -> roles = roles.copy(publicRoomAccent = c) }
                )

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    coreRoles.forEach { (pair, setter) ->
                        item(key = pair.first) {
                            EditorColorRoleRow(roleName = pair.first, currentColor = pair.second, onColorSelected = setter)
                        }
                    }
                    item(key = "toggle_advanced_roles") {
                        TextButton(
                            onClick = { showAdvancedRoles = !showAdvancedRoles },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(if (showAdvancedRoles) "Hide Extended Roles" else "Customize All 12 Roles (+7)")
                        }
                    }
                    if (showAdvancedRoles) {
                        extraRoles.forEach { (pair, setter) ->
                            item(key = pair.first) {
                                EditorColorRoleRow(roleName = pair.first, currentColor = pair.second, onColorSelected = setter)
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onSave(
                            theme.copy(
                                name = name.trim().ifBlank { "Custom Theme" },
                                colors = roles,
                                isDark = isDark
                            )
                        )
                    },
                    enabled = validation.isPassing,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("save_custom_theme_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (validation.isPassing) "Save Custom Theme" else "Fix Contrast Before Saving",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorColorRoleRow(
    roleName: String,
    currentColor: Color,
    onColorSelected: (Color) -> Unit
) {
    val swatches = remember {
        listOf(
            Color(0xFF4F46E5), Color(0xFF0284C7), Color(0xFF059669), Color(0xFFDB2777), Color(0xFFD97706),
            Color(0xFF7C3AED), Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFFF8FAFC), Color(0xFFE2E8F0)
        )
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = roleName, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(currentColor).border(0.5.dp, Color.Gray, CircleShape))
                    Text(text = with(SemanticColorRoles) { currentColor.toHex() }, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                swatches.forEach { color ->
                    val isSelected = currentColor == color
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(if (isSelected) 2.dp else 0.5.dp, if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f), CircleShape)
                            .clickable { onColorSelected(color) }
                    )
                }
            }
        }
    }
}

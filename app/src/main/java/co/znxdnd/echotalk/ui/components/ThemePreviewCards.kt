package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.personalization.CustomTheme
import co.znxdnd.echotalk.data.personalization.CustomThemeContrastRules
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.themeCredit
import co.znxdnd.echotalk.ui.screens.settings.SettingsCardShape
import co.znxdnd.echotalk.ui.theme.LiveThemeGalleryPreview
import co.znxdnd.echotalk.ui.theme.LiveThemePalettes
import co.znxdnd.echotalk.ui.theme.ThemeCustomColors
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.getColorSchemeForTheme

@Composable
fun BuiltInThemePreviewCard(
    theme: AppTheme,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    val customColors: ThemeCustomColors = remember(theme) { ThemeManager.getCustomColors(theme) }
    val scheme = remember(theme) { getColorSchemeForTheme(theme) }
    val shape = SettingsCardShape
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onSelect)
            .testTag("builtin_theme_${theme.name}"),
        shape = shape,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 0.75.dp,
            color = if (isSelected) scheme.primary else customColors.borderStroke.copy(alpha = 0.55f)
        ),
        color = scheme.background
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            val livePalette = remember(theme) { LiveThemePalettes.forTheme(theme) }
            if (livePalette != null) {
                LiveThemeGalleryPreview(
                    palette = livePalette,
                    isVisible = true,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                customColors.bgGradient?.let { brush ->
                    Box(modifier = Modifier.matchParentSize().background(brush))
                }
            }
            customColors.artworkResId?.let { resId ->
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = "${theme.displayName} artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().alpha(0.32f)
                )
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = theme.displayName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = theme.description,
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        theme.themeCredit()?.let { credit ->
                            Text(
                                text = credit,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.primary
                            )
                        }
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Selected theme",
                            tint = scheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                ThemePreviewMiniScene(
                    surfaceColor = scheme.surface,
                    onSurfaceColor = scheme.onSurface,
                    primaryColor = scheme.primary,
                    onPrimaryColor = scheme.onPrimary,
                    secondaryColor = customColors.secondaryAccent
                )
            }
        }
    }
}

@Composable
fun CustomThemePreviewCard(
    customTheme: CustomTheme,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onRename: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val validation = remember(customTheme.colors) {
        CustomThemeContrastRules.validateWcagAa(customTheme.colors)
    }
    val roles = customTheme.colors
    val onPrimary = remember(roles.primary) { CustomThemeContrastRules.bestOnColor(roles.primary) }
    val shape = SettingsCardShape
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onSelect)
            .testTag("custom_theme_${customTheme.id}"),
        shape = shape,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 0.75.dp,
            color = if (isSelected) roles.primary else roles.bordersDividers
        ),
        color = roles.mainBackground
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = customTheme.name,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = roles.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isSelected) {
                        Surface(shape = RoundedCornerShape(6.dp), color = roles.primary) {
                            Text(
                                text = "ACTIVE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                val passColor = if (validation.isPassing) Color(0xFF10B981) else Color(0xFFF59E0B)
                Surface(shape = RoundedCornerShape(6.dp), color = passColor.copy(alpha = 0.18f)) {
                    Text(
                        text = if (validation.isPassing) "AA PASS" else "CHECK AA",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = passColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            ThemePreviewMiniScene(
                surfaceColor = roles.cardSurface,
                onSurfaceColor = roles.primaryText,
                primaryColor = roles.personalDmBubble,
                onPrimaryColor = CustomThemeContrastRules.bestOnColor(roles.personalDmBubble),
                secondaryColor = roles.publicRoomAccent
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_custom_theme_${customTheme.id}")) {
                    Icon(Icons.Default.Palette, contentDescription = "Edit Palette", tint = roles.primaryText, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.testTag("duplicate_custom_theme_${customTheme.id}")) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = roles.primaryText, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRename, modifier = Modifier.testTag("rename_custom_theme_${customTheme.id}")) {
                    Icon(Icons.Default.Edit, contentDescription = "Rename", tint = roles.primaryText, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRequestDelete, modifier = Modifier.testTag("delete_custom_theme_${customTheme.id}")) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFF43F5E), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewMiniScene(
    surfaceColor: Color,
    onSurfaceColor: Color,
    primaryColor: Color,
    onPrimaryColor: Color,
    secondaryColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = surfaceColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(secondaryColor))
                Text("Hey! Ready?", fontSize = 11.sp, color = onSurfaceColor)
            }
            Surface(shape = RoundedCornerShape(8.dp), color = primaryColor) {
                Text(
                    text = "Always!",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = onPrimaryColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

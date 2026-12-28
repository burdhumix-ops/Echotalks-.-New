package co.znxdnd.echotalk.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor

val SettingsCardRadius = 22.dp
val SettingsCardShape = RoundedCornerShape(SettingsCardRadius)

@Composable
fun settingsGroupSurfaceColor(tint: AuroraGlassTint = AuroraGlassTint.CYAN): Color {
    val colors = ThemeManager.colors
    val special = activeSpecialPalette()
    return when {
        colors.isAuroraPulse || colors.isMintGlowLive || special != null -> {
            echoAdaptiveSurfaceColor(tint, MaterialTheme.colorScheme.surface)
        }
        MaterialTheme.colorScheme.surface != MaterialTheme.colorScheme.background -> {
            MaterialTheme.colorScheme.surface
        }
        else -> {
            MaterialTheme.colorScheme.surfaceVariant
                .copy(alpha = 0.65f)
                .compositeOver(MaterialTheme.colorScheme.surface)
        }
    }
}

@Composable
fun settingsGroupBorder(tint: AuroraGlassTint = AuroraGlassTint.CYAN): BorderStroke? {
    val colors = ThemeManager.colors
    if (activeSpecialPalette() != null) return null
    if (colors.isAuroraPulse) return auroraGlassBorder(0.75f, tint)
    val outline = MaterialTheme.colorScheme.outlineVariant
        .takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outline
    return BorderStroke(0.5.dp, outline.copy(alpha = 0.28f))
}

@Composable
fun settingsDividerColor(): Color {
    val palette = activeSpecialPalette()
    return if (palette != null) {
        palette.textSecondary.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
            .takeIf { it != Color.Transparent }
            ?.copy(alpha = 0.42f)
            ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    }
}

@Composable
fun SettingsSectionTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.15.sp,
        color = activeSpecialTextSecondary(),
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp)
    )
}

@Composable
fun SettingsSectionCaption(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = activeSpecialTextSecondary(),
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp)
    )
}

@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    tint: AuroraGlassTint = AuroraGlassTint.CYAN,
    containerColor: Color = settingsGroupSurfaceColor(tint),
    border: BorderStroke? = settingsGroupBorder(tint),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SettingsCardShape,
        color = containerColor,
        border = border
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

@Composable
fun SettingsRowDivider(
    hasLeadingIcon: Boolean = true,
    modifier: Modifier = Modifier
) {
    HorizontalDivider(
        modifier = modifier.padding(
            start = if (hasLeadingIcon) 52.dp else 16.dp,
            end = 16.dp
        ),
        thickness = 0.5.dp,
        color = settingsDividerColor()
    )
}

@Composable
fun SettingsGroupedNavRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = activeSpecialTextSecondary(),
    subtitle: String? = null,
    badge: String? = null,
    trailingValue: String? = null,
    trailingValueColor: Color = activeSpecialTextSecondary(),
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    rowTestTag: String? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val primaryInk = if (isDestructive) MaterialTheme.colorScheme.error else activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    val effectiveIconTint = if (isDestructive) MaterialTheme.colorScheme.error else iconTint

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (rowTestTag != null) Modifier.testTag(rowTestTag) else Modifier)
            .defaultMinSize(minHeight = 52.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 16.dp, vertical = if (subtitle.isNullOrBlank()) 13.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = effectiveIconTint,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = primaryInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!badge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    color = secondaryInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (trailingContent != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = trailingContent
            )
        } else {
            if (!trailingValue.isNullOrBlank()) {
                Text(
                    text = trailingValue,
                    fontSize = 13.5.sp,
                    color = trailingValueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = secondaryInk.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun SettingsGroupedSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = activeSpecialTextSecondary(),
    subtitle: String? = null,
    enabled: Boolean = true,
    rowTestTag: String? = null,
    switchTestTag: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (rowTestTag != null) Modifier.testTag(rowTestTag) else Modifier)
            .defaultMinSize(minHeight = 52.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 16.dp, vertical = if (subtitle.isNullOrBlank()) 10.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = activeSpecialTextPrimary()
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    color = activeSpecialTextSecondary()
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

@Composable
fun SettingsGroupedActionCard(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    testTagName: String? = null,
    tint: AuroraGlassTint = AuroraGlassTint.CYAN
) {
    val actionColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    SettingsGroupCard(
        modifier = modifier,
        tint = tint
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTagName != null) Modifier.testTag(testTagName) else Modifier)
                .defaultMinSize(minHeight = 52.dp)
                .clip(SettingsCardShape)
                .clickable(enabled = enabled, onClick = onClick)
                .alpha(if (enabled) 1f else 0.5f)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = actionColor,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = actionColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsCenteredTopAppBar(
    title: String,
    onNavigateBack: () -> Unit,
    backContentDescription: String = "Back",
    backButtonTestTag: String? = null,
    navigationIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val titleColor = activeSpecialTextPrimary()
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics {}
            )
        },
        navigationIcon = {
            IconButton(
                onClick = onNavigateBack,
                modifier = if (backButtonTestTag != null) Modifier.testTag(backButtonTestTag) else Modifier
            ) {
                Icon(
                    imageVector = navigationIcon,
                    contentDescription = backContentDescription,
                    tint = titleColor
                )
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = echoScaffoldContainerColor(),
            scrolledContainerColor = echoScaffoldContainerColor()
        )
    )
}

@Composable
fun SettingsActionBadgePill(
    label: String,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val base = modifier.clip(RoundedCornerShape(12.dp))
    val interactive = if (onClick != null) {
        base.defaultMinSize(minHeight = 48.dp).clickable(onClick = onClick)
    } else {
        base
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = interactive
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

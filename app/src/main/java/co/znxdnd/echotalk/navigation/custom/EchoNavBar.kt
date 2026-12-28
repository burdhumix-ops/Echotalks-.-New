package co.znxdnd.echotalk.navigation.custom

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.ThreeSlotSnapRow
import co.znxdnd.echotalk.ui.motion.EchoMotion
import co.znxdnd.echotalk.ui.motion.echoPressScale
import co.znxdnd.echotalk.ui.theme.EchoSpacing

@Composable
fun EchoNavBar(
    layout: NavLayoutPref,
    specs: Map<String, NavTabSpec>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val size = layout.navSize()
    val barStyle = layout.navBarStyle()
    val animatedHeight by animateDpAsState(
        targetValue = size.barHeight,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
        label = "navHeight"
    )
    val visible = layout.items.filter { it.visible && specs.containsKey(it.id) }
    val hasHidden = layout.items.any { !it.visible && specs.containsKey(it.id) }
    val slots: List<NavItemPref?> = remember(visible, hasHidden) {
        if (hasHidden) visible + listOf<NavItemPref?>(null) else visible
    }
    val selectedIndex = visible.indexOfFirst { it.id == selectedId }
    val outerPadding = when (barStyle) {
        NavBarStyle.FLOATING -> Modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
        NavBarStyle.DOCKED, NavBarStyle.OUTLINED -> Modifier
    }
    val barShape = when (barStyle) {
        NavBarStyle.FLOATING -> RoundedCornerShape(28.dp)
        NavBarStyle.DOCKED, NavBarStyle.OUTLINED -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    }
    val barBorder = when (barStyle) {
        NavBarStyle.OUTLINED -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        NavBarStyle.FLOATING -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        NavBarStyle.DOCKED -> null
    }
    val barColor = when (barStyle) {
        NavBarStyle.OUTLINED -> MaterialTheme.colorScheme.surface
        NavBarStyle.FLOATING -> MaterialTheme.colorScheme.surfaceContainerHigh
        NavBarStyle.DOCKED -> MaterialTheme.colorScheme.surfaceContainer
    }
    val barElevation = when (barStyle) {
        NavBarStyle.FLOATING -> 6.dp
        NavBarStyle.DOCKED -> 3.dp
        NavBarStyle.OUTLINED -> 0.dp
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(outerPadding)
            .testTag("echo_nav_bar"),
        tonalElevation = barElevation,
        shadowElevation = if (barStyle == NavBarStyle.FLOATING) 4.dp else 0.dp,
        shape = barShape,
        border = barBorder,
        color = barColor
    ) {
        ThreeSlotSnapRow(
            items = slots,
            selectedIndex = selectedIndex,
            key = { item -> item?.id ?: "__more__" },
            modifier = Modifier
                .then(
                    if (barStyle == NavBarStyle.FLOATING) Modifier else Modifier.navigationBarsPadding()
                )
                .height(animatedHeight)
                .fillMaxWidth()
        ) { item, slotWidth ->
            if (item != null) {
                val isSelected = selectedId == item.id
                NavItemButton(
                    spec = specs.getValue(item.id),
                    iconKey = item.iconKey,
                    selected = isSelected,
                    size = size,
                    showLabel = layout.shouldShowLabel(isSelected),
                    modifier = Modifier.width(slotWidth),
                    onClick = { onSelect(item.id) }
                )
            } else {
                NavMoreButton(
                    size = size,
                    showLabel = layout.shouldShowLabel(false),
                    modifier = Modifier.width(slotWidth),
                    onClick = onMore
                )
            }
        }
    }
}

@Composable
fun NavItemButton(
    spec: NavTabSpec,
    iconKey: String,
    selected: Boolean,
    size: NavSize,
    modifier: Modifier = Modifier,
    showLabel: Boolean = size.showLabel,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pillAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(EchoMotion.BASE_MS, easing = EchoMotion.Standard),
        label = "navPill"
    )
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .echoPressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics {
                contentDescription = if (selected) "${spec.label}, selected" else spec.label
            }
            .testTag("nav_item_${spec.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = pillAlpha))
                .padding(horizontal = 16.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = spec.iconFor(iconKey, selected),
                contentDescription = null,
                modifier = Modifier.size(size.iconSize),
                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (showLabel) {
            Text(
                text = spec.label,
                fontSize = size.labelSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (selected) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun NavMoreButton(
    size: NavSize,
    modifier: Modifier = Modifier,
    showLabel: Boolean = size.showLabel,
    onClick: () -> Unit
) {
    NavItemButton(
        spec = NavTabSpec(
            id = "more",
            label = "More",
            variants = listOf(NavIconVariant("more", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz))
        ),
        iconKey = "more",
        selected = false,
        size = size,
        showLabel = showLabel,
        modifier = modifier.testTag("nav_more_button"),
        onClick = onClick
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavMoreSheet(
    hiddenItems: List<NavItemPref>,
    specs: Map<String, NavTabSpec>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("nav_more_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EchoSpacing.lg, vertical = EchoSpacing.sm)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
        ) {
            Text(
                text = "More destinations",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = EchoSpacing.sm)
            )
            hiddenItems.forEach { item ->
                val spec = specs[item.id] ?: return@forEach
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onSelect(item.id)
                            onDismiss()
                        }
                        .padding(horizontal = EchoSpacing.md)
                        .testTag("nav_more_item_${item.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = spec.iconFor(item.iconKey, selected = false),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(EchoSpacing.md))
                    Text(spec.label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

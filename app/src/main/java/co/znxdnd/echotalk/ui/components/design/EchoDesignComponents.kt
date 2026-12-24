package co.znxdnd.echotalk.ui.components.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.theme.EchoElevation
import co.znxdnd.echotalk.ui.theme.EchoMotion
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.utils.EchoHapticManager

/**
 * Shared tonal card container with 20dp corners.
 * Borderless on standard themes; subtle glass border only on special artwork themes (Aiko / Ichiro).
 * Scales uniformly to 0.98f only when [onClick] is provided and reduce-motion is off.
 */
@Composable
fun ECardSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentPadding: PaddingValues = PaddingValues(EchoSpacing.space16),
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = activeSpecialPalette()
    val border = palette?.let { BorderStroke(0.85.dp, it.accent.copy(alpha = 0.28f)) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed && !EchoAnimations.isMotionReduced()) {
            EchoMotion.pressedCardScale
        } else {
            1f
        },
        animationSpec = tween(
            durationMillis = EchoAnimations.scaledDuration(EchoMotion.pressDurationMs),
            easing = EchoMotion.standardEasing
        ),
        label = "ecard_press_scale"
    )

    val clickModifier = if (onClick != null) {
        val context = LocalContext.current
        val view = LocalView.current
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = {
                    EchoHapticManager.getInstance(context).performPixelClick(view)
                    onClick()
                }
            )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier.then(clickModifier),
        shape = EchoRadius.cardShape,
        color = palette?.card ?: containerColor,
        tonalElevation = if (palette != null) EchoElevation.none else EchoElevation.subtle,
        border = border
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun EPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    Button(
        onClick = {
            EchoHapticManager.getInstance(context).performPixelClick(view)
            onClick()
        },
        enabled = enabled && !isLoading,
        shape = EchoRadius.buttonShape,
        modifier = modifier.defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
        contentPadding = PaddingValues(horizontal = EchoSpacing.space16, vertical = EchoSpacing.space12)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(modifier = Modifier.width(EchoSpacing.space8))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(EchoSpacing.space8))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ESecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    FilledTonalButton(
        onClick = {
            EchoHapticManager.getInstance(context).performPixelClick(view)
            onClick()
        },
        enabled = enabled,
        shape = EchoRadius.buttonShape,
        modifier = modifier.defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
        contentPadding = PaddingValues(horizontal = EchoSpacing.space16, vertical = EchoSpacing.space12)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(EchoSpacing.space8))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Error-styled button reserved exclusively for destructive account actions at the bottom of Settings.
 */
@Composable
fun EDestructiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    Button(
        onClick = {
            EchoHapticManager.getInstance(context).performPixelReject(view)
            onClick()
        },
        enabled = enabled,
        shape = EchoRadius.buttonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
        ),
        modifier = modifier.defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
        contentPadding = PaddingValues(horizontal = EchoSpacing.space16, vertical = EchoSpacing.space12)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(EchoSpacing.space8))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    FilterChip(
        selected = selected,
        onClick = {
            EchoHapticManager.getInstance(context).performPixelTick(view)
            onClick()
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = if (leadingIcon != null) {
            {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else null,
        shape = EchoRadius.chipShape,
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    )
}

@Composable
fun ESectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = EchoSpacing.space16, bottom = EchoSpacing.space8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .testTag("section_header_${title.lowercase().replace(' ', '_')}")
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                modifier = Modifier.defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

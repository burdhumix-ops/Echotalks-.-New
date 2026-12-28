package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Pill/chip text shape that never fixes width or height, stays on one line,
 * uses 8dp horizontal padding, and grows smoothly with font scaling.
 */
@Composable
fun EchoPill(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    leadingIcon: ImageVector? = null,
    style: TextStyle = MaterialTheme.typography.labelSmall
) {
    Surface(
        modifier = modifier.wrapContentWidth(),
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = style.copy(letterSpacing = style.letterSpacing.takeIf { it.isSp && it.value >= 0f } ?: style.letterSpacing),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Single-line title/name with ellipsis and an optional long-press sheet/dialog
 * revealing the full text cleanly at any font scale.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EchoSingleLineTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight? = null,
    dialogTitle: String = "Full text",
    enableFullTextOnLongPress: Boolean = true,
    onLongPressOverride: (() -> Unit)? = null
) {
    var showFullTextDialog by remember(text) { mutableStateOf(false) }
    val resolvedModifier = if (enableFullTextOnLongPress) {
        modifier.combinedClickable(
            onClick = {},
            onLongClick = {
                if (onLongPressOverride != null) {
                    onLongPressOverride()
                } else {
                    showFullTextDialog = true
                }
            }
        )
    } else {
        modifier
    }

    Text(
        text = text,
        style = if (fontWeight != null) style.copy(fontWeight = fontWeight) else style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = resolvedModifier.semantics {
            contentDescription = text
        }
    )

    if (showFullTextDialog) {
        AlertDialog(
            onDismissRequest = { showFullTextDialog = false },
            title = {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                EchoBodyText(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showFullTextDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

/**
 * Multi-line body text wrapper that always wraps freely and never compresses
 * letter spacing to squeeze into a container.
 */
@Composable
fun EchoBodyText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = style,
            color = color,
            softWrap = true
        )
    }
}

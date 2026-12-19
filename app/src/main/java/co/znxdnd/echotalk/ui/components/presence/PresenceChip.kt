package co.znxdnd.echotalk.ui.components.presence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.presence.PresenceRules
import co.znxdnd.echotalk.data.presence.PresenceState

private val PresenceGreen = Color(0xFF22C55E)
private val PresenceAmber = Color(0xFFF59E0B)
private val PresenceRed = Color(0xFFEF4444)
private val PresenceGrey = Color(0xFF9CA3AF)

@Composable
fun PresenceChip(
    state: PresenceState?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    if (!PresenceRules.shouldShowChip(state) || state == null) return

    val statusText = PresenceRules.statusLabel(state.status, state.online)
    val customText = state.text.trim()
    val fullLabel = if (customText.isNotEmpty()) "$statusText \u00B7 $customText" else statusText

    val dotColor = when (state.status) {
        "available" -> PresenceGreen
        "away" -> PresenceAmber
        "busy" -> PresenceRed
        "do_not_disturb" -> PresenceGrey
        else -> PresenceGreen
    }

    val surfaceModifier = modifier
        .then(if (onClick != null) Modifier.defaultMinSize(minHeight = 48.dp) else Modifier)
        .clip(RoundedCornerShape(50))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .semantics { contentDescription = fullLabel }

    Surface(
        modifier = surfaceModifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (state.status == "do_not_disturb") {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(PresenceGrey.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(11.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = fullLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

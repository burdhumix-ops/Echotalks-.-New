package co.znxdnd.echotalk.ui.components.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.ui.components.presence.PresenceChip
import java.time.LocalTime

@Composable
fun HomeHeroCard(
    firstName: String,
    presence: PresenceState?,
    onPresenceClick: () -> Unit,
    modifier: Modifier = Modifier,
    hourOfDay: Int = LocalTime.now().hour
) {
    val cleanFirst = firstName.trim().substringBefore(" ").ifBlank { "there" }
    val (greeting, subline) = when (hourOfDay) {
        in 5..11 -> "Good morning, $cleanFirst" to "A quiet start to your day."
        in 12..16 -> "Good afternoon, $cleanFirst" to "Take your time catching up."
        else -> "Good evening, $cleanFirst" to "Wind down at your own pace."
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                PresenceChip(
                    state = presence,
                    onClick = onPresenceClick
                )
            }
            Text(
                text = subline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

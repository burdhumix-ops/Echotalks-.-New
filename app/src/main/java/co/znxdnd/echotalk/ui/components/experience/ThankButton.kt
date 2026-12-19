package co.znxdnd.echotalk.ui.components.experience

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceToggleKeys
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.specialCardTint
import kotlinx.coroutines.launch

/**
 * Quiet Thank-you control for forum replies, letters, and moments.
 * - For someone else's item: shows a 48 dp "Thank" button; becomes disabled "Thanked" after success.
 * - For the author's own item: checks thanked_for_me and shows a gentle "Thanked" badge with no counts, names, or times.
 */
@Composable
fun ThankButton(
    kind: String,
    refId: String,
    isAuthor: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settingsRepo = remember(context) { ExperienceSettingsRepository.getInstance(context) }
    val toggles by settingsRepo.toggles.collectAsState()
    val thanksEnabled = ExperienceFeatureRules.isEnabled(toggles, ExperienceToggleKeys.THANKS_RECEIVED)

    val featuresRepo = remember { ExperienceFeaturesRepository.getInstance() }
    val scope = rememberCoroutineScope()

    var thanked by remember(kind, refId) { mutableStateOf(false) }
    var isSending by remember(kind, refId) { mutableStateOf(false) }
    var disabledByRecipientMessage by remember(kind, refId) { mutableStateOf<String?>(null) }

    LaunchedEffect(kind, refId, isAuthor, thanksEnabled) {
        if (isAuthor && thanksEnabled && refId.isNotBlank()) {
            thanked = featuresRepo.thankedForMe(kind, refId).getOrDefault(false)
        }
    }

    if (isAuthor) {
        if (thanksEnabled && thanked) {
            val bg = if (activeSpecialPalette() != null) specialCardTint() else MaterialTheme.colorScheme.secondaryContainer
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bg,
                modifier = modifier.testTag("thanked_author_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Thanked",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Thanked",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = activeSpecialTextPrimary()
                    )
                }
            }
        }
        return
    }

    if (disabledByRecipientMessage != null) {
        Text(
            text = disabledByRecipientMessage ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = activeSpecialTextSecondary(),
            modifier = modifier
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("thank_disabled_message")
        )
        return
    }

    TextButton(
        onClick = {
            if (!ExperienceFeatureRules.canSendThank(isAuthor = false, alreadyThanked = thanked) || isSending) return@TextButton
            isSending = true
            scope.launch {
                val res = featuresRepo.sendThank(kind, refId)
                isSending = false
                res.onSuccess {
                    thanked = true
                }.onFailure { err ->
                    val msg = err.message.orEmpty().lowercase()
                    if (msg.contains("turn") || msg.contains("off") || msg.contains("disabled") || msg.contains("refuse")) {
                        disabledByRecipientMessage = "They've turned off thank-you notes."
                    }
                }
            }
        },
        enabled = !thanked && !isSending,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .testTag("thank_button_${kind}")
    ) {
        Icon(
            imageVector = if (thanked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = if (thanked) "Thanked" else "Thank",
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = if (thanked) "Thanked" else "Thank",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

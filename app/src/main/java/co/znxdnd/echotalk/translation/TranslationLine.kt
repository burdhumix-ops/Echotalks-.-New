package co.znxdnd.echotalk.translation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.premium.AiQuotaDto
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.motion.EchoMotion

@Composable
fun TranslationLine(
    translation: String?,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val slidePx = with(density) { 6.dp.toPx() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 20.dp)
            .testTag("translation_line_container")
    ) {
        AnimatedContent(
            targetState = translation,
            transitionSpec = {
                (fadeIn(tween(EchoMotion.BASE_MS, easing = EchoMotion.Standard)) +
                    slideInVertically(tween(EchoMotion.BASE_MS, easing = EchoMotion.Standard)) {
                        slidePx.toInt()
                    })
                    .togetherWith(fadeOut(tween(EchoMotion.FAST_MS)))
            },
            label = "translationLine"
        ) { value ->
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("translation_line_text")
                )
            }
        }
    }
}

@Composable
fun TranslationQuotaBar(
    quota: AiQuotaDto,
    modifier: Modifier = Modifier
) {
    val safeCap = quota.cap.coerceAtLeast(1)
    val used = quota.used.coerceIn(0, safeCap)
    val remaining = (safeCap - used).coerceAtLeast(0)
    val progress = used.toFloat() / safeCap.toFloat()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("translation_quota_bar")
            .semantics {
                contentDescription = "AI translations used today: $used of $safeCap"
            },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Daily AI translations",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$remaining left of $safeCap",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("translation_quota_label")
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    }
}

@Composable
fun AiQuotaExhaustedDialog(
    onSeePremium: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily limit reached") },
        text = { Text(AI_QUOTA_EXHAUSTED_MESSAGE) },
        confirmButton = {
            EPrimaryButton(
                text = "See Premium",
                onClick = onSeePremium,
                modifier = Modifier.testTag("ai_quota_see_premium_button")
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("ai_quota_not_now_button")
            ) {
                Text("Not now")
            }
        }
    )
}

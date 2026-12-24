package co.znxdnd.echotalk.ui.components.part2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.auth.AuthConstants
import co.znxdnd.echotalk.ui.design.EPrimaryButton
import co.znxdnd.echotalk.ui.design.Spacing
import co.znxdnd.echotalk.ui.design.TouchTarget

object PasswordRule {
    const val MIN_LENGTH = AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH

    fun allRequirements(): List<String> = listOf(
        "at least $MIN_LENGTH characters",
        "a letter",
        "a number"
    )

    fun missingRequirements(password: String): List<String> = buildList {
        if (password.length < MIN_LENGTH) add("at least $MIN_LENGTH characters")
        if (password.none { it.isLetter() }) add("a letter")
        if (password.none { it.isDigit() }) add("a number")
    }

    fun isSatisfied(password: String): Boolean = missingRequirements(password).isEmpty()

    fun firstError(password: String): String? =
        missingRequirements(password).firstOrNull()?.let { "Include $it" }
}

@Composable
fun PasswordChecklist(password: String) {
    val missing = PasswordRule.missingRequirements(password)
    val rules = PasswordRule.allRequirements()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        rules.forEach { rule ->
            val met = rule !in missing
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (met) Icons.Default.Check else Icons.Default.Close,
                    contentDescription = if (met) "Met" else "Not met",
                    tint = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(Spacing.s))
                Text(rule, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

data class OnboardingProgressState(
    val stepCount: Int,
    val current: Int,
    val skipped: Boolean = false,
    val pausedForLater: Boolean = false
) {
    fun next(): OnboardingProgressState =
        copy(current = (current + 1).coerceAtMost((stepCount - 1).coerceAtLeast(0)))

    fun back(): OnboardingProgressState =
        copy(current = (current - 1).coerceAtLeast(0))

    fun skipForNow(): OnboardingProgressState = copy(skipped = true)

    fun finishLater(): OnboardingProgressState = copy(pausedForLater = true)

    val canEnterApp: Boolean
        get() = skipped || pausedForLater || current >= stepCount - 1
}

@Composable
fun OnboardingSteps(
    stepCount: Int,
    current: Int,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkipForNow: () -> Unit,
    onFinishLater: () -> Unit,
    content: @Composable (Int) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(Spacing.l)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                repeat(stepCount) { index ->
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == current) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }
            if (current > 0) {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.heightIn(min = TouchTarget.min)
                ) {
                    Text("Back")
                }
            }
        }
        Spacer(Modifier.height(Spacing.l))
        Box(Modifier.weight(1f)) { content(current) }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onFinishLater,
                modifier = Modifier.heightIn(min = TouchTarget.min)
            ) {
                Text("Finish later")
            }
            TextButton(
                onClick = onSkipForNow,
                modifier = Modifier.heightIn(min = TouchTarget.min)
            ) {
                Text("Skip for now")
            }
            EPrimaryButton(
                text = if (current == stepCount - 1) "Done" else "Next",
                onClick = onNext
            )
        }
    }
}

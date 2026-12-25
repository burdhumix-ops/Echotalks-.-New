package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor

/**
 * Shared Material 3 permission rationale modal shown before asking the system permission dialog.
 * Guarantees plain-language explanation and >= 48dp Continue / Not now actions.
 */
@Composable
fun PermissionRationaleDialog(
    title: String,
    body: String,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
    continueLabel: String = stringResource(R.string.permission_continue),
    dismissLabel: String = stringResource(R.string.permission_not_now),
    dialogTestTag: String = "permission_rationale_dialog",
    continueTestTag: String = "permission_rationale_continue",
    dismissTestTag: String = "permission_rationale_not_now"
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        modifier = Modifier.testTag(dialogTestTag),
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(continueTestTag)
            ) {
                Text(continueLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(dismissTestTag)
            ) {
                Text(dismissLabel)
            }
        }
    )
}

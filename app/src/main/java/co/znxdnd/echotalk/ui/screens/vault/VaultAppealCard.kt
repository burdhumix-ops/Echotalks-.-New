package co.znxdnd.echotalk.ui.screens.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.R

/**
 * Reviewer card for a pending moderation appeal linked to a Safety Vault case.
 */
@Composable
fun VaultAppealCard(
    appeal: VaultAppealItem,
    isSubmitting: Boolean,
    onAccept: (note: String) -> Unit,
    onReject: (note: String) -> Unit,
    onOpenCase: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var pendingDecision by remember(appeal.id) { mutableStateOf<String?>(null) }
    var noteText by remember(appeal.id) { mutableStateOf("") }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vault_appeal_card_${appeal.id}"),
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceVariant.copy(alpha = 0.65f),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "@${appeal.username}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = cs.secondaryContainer
                ) {
                    Text(
                        text = VaultFormatters.formatAccountStateLabel(appeal.accountState),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${VaultReasonCodes.labelFor(appeal.reasonCode)} · ${VaultFormatters.formatRelativeAge(appeal.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )

            Text(
                text = appeal.message,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { pendingDecision = "accepted" },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("vault_appeal_accept_${appeal.id}")
                ) {
                    Text(
                        text = stringResource(R.string.vault_appeal_accept),
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { pendingDecision = "rejected" },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("vault_appeal_reject_${appeal.id}")
                ) {
                    Text(
                        text = stringResource(R.string.vault_appeal_reject),
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }

            TextButton(
                onClick = onOpenCase,
                modifier = Modifier
                    .align(Alignment.End)
                    .minimumInteractiveComponentSize()
                    .testTag("vault_appeal_open_case_${appeal.id}")
            ) {
                Text(text = "View linked case", fontSize = 12.sp)
            }
        }
    }

    pendingDecision?.let { decision ->
        val isAccept = decision == "accepted"
        AlertDialog(
            onDismissRequest = { pendingDecision = null },
            title = {
                Text(
                    text = if (isAccept) stringResource(R.string.vault_appeal_accept)
                    else stringResource(R.string.vault_appeal_reject)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isAccept) {
                            "This dismisses the case and restores @${appeal.username} to active."
                        } else {
                            "The restriction remains active and this note is recorded in the audit log."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { if (it.length <= 500) noteText = it },
                        label = { Text("Decision note (required)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_appeal_note_input"),
                        minLines = 2,
                        maxLines = 4
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = noteText.trim()
                        if (trimmed.isNotEmpty()) {
                            pendingDecision = null
                            if (isAccept) onAccept(trimmed) else onReject(trimmed)
                            noteText = ""
                        }
                    },
                    enabled = noteText.trim().isNotEmpty() && !isSubmitting,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vault_appeal_confirm_button")
                ) {
                    Text(if (isAccept) "Confirm Restore" else "Confirm Reject")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDecision = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

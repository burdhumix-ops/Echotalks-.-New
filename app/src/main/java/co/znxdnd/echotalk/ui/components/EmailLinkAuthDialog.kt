package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.auth.EmailLinkMode
import co.znxdnd.echotalk.auth.EmailLinkPromptState

/**
 * Dialog allowing users to request a Firebase passwordless Email Link for sign-in.
 */
@Composable
fun EmailLinkSendDialog(
    initialEmail: String,
    isSending: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onSendLink: (email: String) -> Unit,
    onDismiss: () -> Unit
) {
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.MailOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Sign in with email link",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "We will send a one-time link to your email. Opening it signs you in without a password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email address") },
                    singleLine = true,
                    enabled = !isSending,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_link_send_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Your email stays on this device only and is never placed inside the link URL.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("email_link_send_status")
                    )
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("email_link_send_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendLink(email) },
                enabled = !isSending && email.isNotBlank(),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("email_link_send_button")
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Sending...")
                } else {
                    Text("Send link")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Close")
            }
        }
    )
}

/**
 * Dialog displayed when an incoming Firebase Email Link intent is captured in MainActivity.
 * Supports Sign In, Link Account, and Re-authenticate modes and enforces explicit email
 * confirmation when opened on a different device or after expiry.
 */
@Composable
fun EmailLinkCompleteDialog(
    promptState: EmailLinkPromptState,
    isBusy: Boolean,
    errorMessage: String?,
    onConfirm: (email: String, emailLink: String, mode: EmailLinkMode) -> Unit,
    onDismiss: () -> Unit
) {
    val emailLink: String
    val prefill: String
    val helperMessage: String
    val showModePicker: Boolean
    when (promptState) {
        is EmailLinkPromptState.ReadyToComplete -> {
            emailLink = promptState.emailLink
            prefill = promptState.prefilledEmail
            helperMessage = "Complete verification for your account."
            showModePicker = promptState.isSignedInForLinkOrReauth
        }
        is EmailLinkPromptState.NeedsEmailConfirmation -> {
            emailLink = promptState.emailLink
            prefill = ""
            helperMessage = promptState.reason
            showModePicker = promptState.isSignedInForLinkOrReauth
        }
        EmailLinkPromptState.Idle -> return
    }

    var email by rememberSaveable(emailLink, prefill) { mutableStateOf(prefill) }
    var selectedMode by rememberSaveable(emailLink) { mutableStateOf(EmailLinkMode.SIGN_IN) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Link,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Finish email link verification",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = helperMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Confirm email address") },
                    singleLine = true,
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_link_confirm_input")
                )

                if (showModePicker) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Action",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedMode == EmailLinkMode.SIGN_IN,
                                onClick = { selectedMode = EmailLinkMode.SIGN_IN },
                                label = { Text("Sign in") },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("email_link_mode_sign_in")
                            )
                            FilterChip(
                                selected = selectedMode == EmailLinkMode.LINK_ACCOUNT,
                                onClick = { selectedMode = EmailLinkMode.LINK_ACCOUNT },
                                label = { Text("Link") },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("email_link_mode_link")
                            )
                            FilterChip(
                                selected = selectedMode == EmailLinkMode.REAUTHENTICATE,
                                onClick = { selectedMode = EmailLinkMode.REAUTHENTICATE },
                                label = { Text("Verify") },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("email_link_mode_reauth")
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("email_link_complete_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(email, emailLink, selectedMode) },
                enabled = !isBusy && email.isNotBlank(),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("email_link_complete_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Verifying...")
                } else {
                    Text(
                        when (selectedMode) {
                            EmailLinkMode.SIGN_IN -> "Complete sign in"
                            EmailLinkMode.LINK_ACCOUNT -> "Link email"
                            EmailLinkMode.REAUTHENTICATE -> "Re-authenticate"
                        }
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

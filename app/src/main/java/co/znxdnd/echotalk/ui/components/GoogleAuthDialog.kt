package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.auth.GoogleAuthMode
import co.znxdnd.echotalk.auth.GoogleAuthState

/**
 * Material 3 dialog for Google Sign-In, Account Linking, and Re-authentication via
 * Jetpack Credential Manager, matching EmailLinkAuthDialog and PhoneAuthDialog.
 */
@Composable
fun GoogleAuthDialog(
    state: GoogleAuthState,
    isSignedInForLinkOrReauth: Boolean,
    initialMode: GoogleAuthMode = if (isSignedInForLinkOrReauth) GoogleAuthMode.LINK_ACCOUNT else GoogleAuthMode.SIGN_IN,
    onContinueWithGoogle: (mode: GoogleAuthMode) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    val isBusy = state is GoogleAuthState.Authenticating
    val errorMessage = (state as? GoogleAuthState.Error)?.message

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.AccountCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = when (selectedMode) {
                    GoogleAuthMode.SIGN_IN -> "Sign in with Google"
                    GoogleAuthMode.LINK_ACCOUNT -> "Link Google account"
                    GoogleAuthMode.REAUTHENTICATE -> "Verify with Google"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = when (selectedMode) {
                        GoogleAuthMode.SIGN_IN -> "Choose your Google account to sign in securely without a password."
                        GoogleAuthMode.LINK_ACCOUNT -> "Connect a Google account so you can sign in faster on any device."
                        GoogleAuthMode.REAUTHENTICATE -> "Confirm your identity with your linked Google account."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isSignedInForLinkOrReauth) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Action",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedMode == GoogleAuthMode.SIGN_IN,
                                onClick = { selectedMode = GoogleAuthMode.SIGN_IN },
                                label = { Text("Sign in") },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("google_auth_mode_sign_in")
                            )
                            FilterChip(
                                selected = selectedMode == GoogleAuthMode.LINK_ACCOUNT,
                                onClick = { selectedMode = GoogleAuthMode.LINK_ACCOUNT },
                                label = { Text("Link") },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("google_auth_mode_link")
                            )
                            FilterChip(
                                selected = selectedMode == GoogleAuthMode.REAUTHENTICATE,
                                onClick = { selectedMode = GoogleAuthMode.REAUTHENTICATE },
                                label = { Text("Verify") },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("google_auth_mode_reauth")
                            )
                        }
                    }
                }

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
                        text = "Uses Android Credential Manager. Google ID tokens are never logged.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("google_auth_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onContinueWithGoogle(selectedMode) },
                enabled = !isBusy,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("google_auth_action_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Connecting...")
                } else {
                    Text(
                        when (selectedMode) {
                            GoogleAuthMode.SIGN_IN -> "Continue with Google"
                            GoogleAuthMode.LINK_ACCOUNT -> "Link Google"
                            GoogleAuthMode.REAUTHENTICATE -> "Re-authenticate"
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
                Text("Close")
            }
        }
    )
}

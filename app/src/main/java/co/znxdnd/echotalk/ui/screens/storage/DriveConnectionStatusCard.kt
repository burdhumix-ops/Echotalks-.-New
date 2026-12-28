package co.znxdnd.echotalk.ui.screens.storage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary

@Composable
fun DriveConnectionStatusCard(
    isConnected: Boolean,
    driveEmail: String?,
    signedInGoogleEmail: String?,
    backupStatus: String,
    onManageOrConnect: () -> Unit,
    onSwitchAccount: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    needsAttention: Boolean = false,
    onDisconnect: (() -> Unit)? = null,
    onChangeEmail: (() -> Unit)? = null
) {
    var confirmDisconnect by remember { mutableStateOf(false) }
    val hasMismatch = isConnected && DriveAccountAndErrorHelper.accountsMismatch(
        signedInEmail = signedInGoogleEmail,
        driveEmail = driveEmail
    )
    val badgeBg = when {
        needsAttention -> MaterialTheme.colorScheme.errorContainer
        isConnected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeFg = when {
        needsAttention -> MaterialTheme.colorScheme.onErrorContainer
        isConnected -> MaterialTheme.colorScheme.primary
        else -> activeSpecialTextSecondary()
    }
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    SettingsGroupCard(
        modifier = modifier.testTag("settings_drive_status_card"),
        tint = AuroraGlassTint.BLUE
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Google Drive",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = primaryInk
                        )
                        Text(
                            text = when {
                                isConnected && !driveEmail.isNullOrBlank() -> driveEmail
                                isConnected -> "Connected for EchoTalks Stories & backups"
                                else -> "Not connected"
                            },
                            fontSize = 12.sp,
                            color = secondaryInk
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when {
                            needsAttention -> "Needs attention"
                            isConnected -> "Connected"
                            else -> "Disconnected"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        modifier = Modifier.testTag("settings_drive_status_badge")
                    )
                }
            }

            if (backupStatus.isNotBlank()) {
                Text(
                    text = backupStatus,
                    fontSize = 12.sp,
                    color = secondaryInk
                )
            }

            if (hasMismatch) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drive_account_mismatch_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Drive is linked to $driveEmail instead of your signed-in Google account ($signedInGoogleEmail).",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        if (onSwitchAccount != null) {
                            OutlinedButton(
                                onClick = onSwitchAccount,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("drive_switch_account_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Switch to $signedInGoogleEmail", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (onChangeEmail != null) {
                            TextButton(
                                onClick = onChangeEmail,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("drive_change_email_button")
                            ) {
                                Text("Change email", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onManageOrConnect,
                colors = ButtonDefaults.buttonColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("settings_drive_action_button")
            ) {
                Text(
                    text = if (isConnected) "Manage Google Drive Storage" else "Connect Google Drive",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (isConnected && onDisconnect != null) {
                OutlinedButton(
                    onClick = { confirmDisconnect = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("settings_drive_disconnect_button")
                ) {
                    Text("Disconnect Google Drive", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (confirmDisconnect && onDisconnect != null) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect Google Drive?", fontWeight = FontWeight.Bold) },
            text = { Text("This removes the saved Drive connection on this device. Existing files in your Drive stay untouched.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDisconnect = false
                        onDisconnect()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("settings_drive_disconnect_confirm")
                ) { Text("Disconnect") }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDisconnect = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

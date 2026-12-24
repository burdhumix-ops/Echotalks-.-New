package co.znxdnd.echotalk.ui.screens.settings

import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.auth.FirebaseAuthManager
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.SemanticColorTokens
import co.znxdnd.echotalk.ui.theme.SemanticInteractionColors
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.launch

@Composable
internal fun SettingsLogoutConfirmDialog(
    isLoggingOut: Boolean,
    onLoggingOutChange: (Boolean) -> Unit,
    authManager: FirebaseAuthManager,
    onDismissDialog: () -> Unit,
    onExitSettings: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!isLoggingOut) onDismissDialog() },
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Log out of EchoTalks?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "Your active session and local cache on this device will be cleanly purged. You will be instantly redirected to the sign-in screen.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                enabled = !isLoggingOut,
                onClick = {
                    if (isLoggingOut) return@Button
                    onLoggingOutChange(true)
                    EchoHapticManager.getInstance(context).performPixelClick(view)
                    coroutineScope.launch {
                        try {
                            runCatching {
                                authManager.performFullLogout(targetContext = context, clearUserLocalData = true)
                            }
                        } finally {
                            onLoggingOutChange(false)
                            onDismissDialog()
                            Handler(Looper.getMainLooper()).post {
                                runCatching {
                                    Toast.makeText(context, "Logged out of EchoTalks", Toast.LENGTH_SHORT).show()
                                }
                            }
                            onExitSettings()
                        }
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_logout_button")
            ) {
                if (isLoggingOut) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Log out", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                enabled = !isLoggingOut,
                onClick = onDismissDialog,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun SettingsDeactivateConfirmDialog(
    isDeactivating: Boolean,
    errorMessage: String?,
    onDeactivatingChange: (Boolean) -> Unit,
    onErrorChange: (String?) -> Unit,
    authManager: FirebaseAuthManager,
    semanticTokens: SemanticColorTokens,
    onDismissDialog: () -> Unit,
    onExitSettings: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!isDeactivating) onDismissDialog() },
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        icon = { Icon(Icons.Default.PauseCircleOutline, contentDescription = null, tint = semanticTokens.warning) },
        title = { Text("Deactivate Account?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Your profile is hidden from everyone. Your data is kept. Sign in again any time to come back.")
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = semanticTokens.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isDeactivating,
                onClick = {
                    if (isDeactivating) return@Button
                    onDeactivatingChange(true)
                    onErrorChange(null)
                    EchoHapticManager.getInstance(context).performPixelClick(view)
                    coroutineScope.launch {
                        val res = authManager.deactivateAccountSuspend(targetContext = context)
                        onDeactivatingChange(false)
                        res.fold(
                            onSuccess = {
                                onDismissDialog()
                                Toast.makeText(context, "Account deactivated.", Toast.LENGTH_SHORT).show()
                                onExitSettings()
                            },
                            onFailure = { err ->
                                onErrorChange(
                                    err.message ?: "Could not deactivate account. Check your connection and try again."
                                )
                            }
                        )
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_deactivate_button")
            ) {
                if (isDeactivating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Deactivate", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                enabled = !isDeactivating,
                onClick = onDismissDialog,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun SettingsDeleteAccountDialog(
    step: Int,
    onStepChange: (Int) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onPasswordVisibleChange: (Boolean) -> Unit,
    confirmText: String,
    onConfirmTextChange: (String) -> Unit,
    errorMessage: String?,
    onErrorChange: (String?) -> Unit,
    isDeleting: Boolean,
    onDeletingChange: (Boolean) -> Unit,
    isGoogleSignedIn: Boolean,
    authManager: FirebaseAuthManager,
    semanticTokens: SemanticColorTokens,
    semanticColors: SemanticInteractionColors,
    onSwitchToDeactivate: () -> Unit,
    onDismissDialog: () -> Unit,
    onExitSettings: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val isGoogleOnly = remember(isGoogleSignedIn) {
        authManager.isGoogleAccountSession()
    }
    AlertDialog(
        onDismissRequest = {
            if (!isDeleting) {
                onPasswordChange("")
                onConfirmTextChange("")
                onErrorChange(null)
                onDismissDialog()
            }
        },
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = semanticTokens.error) },
        title = {
            Text(
                text = if (step == 1) "Delete Account Permanently?" else "Confirm Permanent Deletion",
                fontWeight = FontWeight.Bold,
                color = semanticTokens.error
            )
        },
        text = {
            if (step == 1) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This action cannot be undone. All of the following will be permanently deleted:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            "Your profile, bio, and @username",
                            "Direct messages, room messages, and conversations",
                            "Friends, likes, blocks, and arcade match history",
                            "Uploaded profile photos and all local device data"
                        ).forEach { line ->
                            Text(
                                text = "• $line",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onPasswordChange("")
                            onConfirmTextChange("")
                            onSwitchToDeactivate()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("delete_step1_deactivate_instead_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Deactivate instead", fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isGoogleOnly) {
                        Text(
                            text = "You will verify with Google Sign-In before your account is permanently deleted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                onPasswordChange(it)
                                onErrorChange(null)
                            },
                            label = { Text("Enter your password") },
                            singleLine = true,
                            enabled = !isDeleting,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(
                                    onClick = { onPasswordVisibleChange(!passwordVisible) },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delete_password_input")
                        )
                    }

                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = {
                            onConfirmTextChange(it)
                            onErrorChange(null)
                        },
                        label = { Text("Type DELETE to confirm") },
                        placeholder = { Text("DELETE") },
                        singleLine = true,
                        enabled = !isDeleting,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_phrase_input")
                    )

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = semanticTokens.error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (step == 1) {
                Button(
                    onClick = { onStepChange(2) },
                    colors = ButtonDefaults.buttonColors(containerColor = semanticColors.redDestructive),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_step1_continue_button")
                ) {
                    Text("Continue", color = Color.White, fontWeight = FontWeight.Bold)
                }
            } else {
                val canSubmitDelete = !isDeleting &&
                    confirmText.trim() == "DELETE" &&
                    (isGoogleOnly || password.isNotEmpty())
                Button(
                    enabled = canSubmitDelete,
                    onClick = {
                        if (isDeleting) return@Button
                        onDeletingChange(true)
                        onErrorChange(null)
                        EchoHapticManager.getInstance(context)
                            .performViewHaptic(view, HapticFeedbackConstants.LONG_PRESS)
                        coroutineScope.launch {
                            val passwordArg = if (isGoogleOnly) null else password
                            val res = authManager.deleteAccountPermanentlySuspend(
                                targetContext = context,
                                password = passwordArg,
                                activity = context.settingsFindActivity()
                            )
                            onDeletingChange(false)
                            res.fold(
                                onSuccess = {
                                    onPasswordChange("")
                                    onConfirmTextChange("")
                                    onErrorChange(null)
                                    onDismissDialog()
                                    Toast.makeText(context, "Account permanently deleted.", Toast.LENGTH_LONG).show()
                                    onExitSettings()
                                },
                                onFailure = { err ->
                                    onErrorChange(
                                        err.message ?: "Could not delete account right now. Your data was kept."
                                    )
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semanticColors.redDestructive),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_permanently_button")
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text("Delete Permanently", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                enabled = !isDeleting,
                onClick = {
                    if (step == 2) {
                        onStepChange(1)
                        onErrorChange(null)
                    } else {
                        onPasswordChange("")
                        onConfirmTextChange("")
                        onErrorChange(null)
                        onDismissDialog()
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (step == 2) "Back" else "Cancel")
            }
        }
    )
}

@Composable
internal fun SettingsBlockedUsersDialog(
    blockedUserIds: List<String>,
    users: List<User>,
    repository: EchoTalkRepository,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var hiddenPendingUnblock by remember { mutableStateOf(setOf<String>()) }
    val dialogSnackbarHost = remember { SnackbarHostState() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        title = { Text("Blocked Users", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val blocked = remember(blockedUserIds, hiddenPendingUnblock) {
                    blockedUserIds.filterNot { it in hiddenPendingUnblock }
                }
                if (blocked.isEmpty()) {
                    Text("You have no blocked users.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 240.dp)
                    ) {
                        items(blocked, key = { it }) { blockedId ->
                            val user = users.find { it.id == blockedId }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user?.name ?: blockedId, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        user?.handle ?: "@$blockedId",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val display = user?.name ?: "account"
                                        hiddenPendingUnblock = hiddenPendingUnblock + blockedId
                                        coroutineScope.launch {
                                            showUndoWithCommit(
                                                hostState = dialogSnackbarHost,
                                                message = "Unblocked $display",
                                                onRestore = {
                                                    hiddenPendingUnblock = hiddenPendingUnblock - blockedId
                                                },
                                                onCommit = {
                                                    repository.unblockUser(blockedId)
                                                    hiddenPendingUnblock = hiddenPendingUnblock - blockedId
                                                }
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Unblock", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                SnackbarHost(hostState = dialogSnackbarHost)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    hiddenPendingUnblock.forEach { repository.unblockUser(it) }
                    hiddenPendingUnblock = emptySet()
                    onDismiss()
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Done")
            }
        }
    )
}

package co.znxdnd.echotalk.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.SemanticInteractionColors
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.ResilienceGuardian
import kotlinx.coroutines.launch

@Composable
internal fun SettingsReportUserDialog(
    repository: EchoTalkRepository,
    semanticColors: SemanticInteractionColors,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
    onOpenSafetyCenter: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var targetUser by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var selectedReasonCode by remember { mutableStateOf(VaultReasonCodes.USER_REPORT_OPTIONS.first().code) }
    var isSubmittingReport by remember { mutableStateOf(false) }
    var reportError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmittingReport) onDismiss() },
        modifier = Modifier.imePadding(),
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        title = { Text("Report User", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Submit safety concerns to our review team:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VaultReasonCodes.USER_REPORT_OPTIONS.forEach { rc ->
                        FilterChip(
                            selected = selectedReasonCode == rc.code,
                            onClick = { selectedReasonCode = rc.code },
                            label = { Text(rc.label, fontSize = 11.sp) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                OutlinedTextField(
                    value = targetUser,
                    onValueChange = { targetUser = it },
                    label = { Text("User handle or ID") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 300) reason = it },
                    label = { Text("Note (optional)") },
                    supportingText = { Text("${reason.length}/300") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                val activeReportError = reportError
                if (!activeReportError.isNullOrBlank()) {
                    Text(
                        text = activeReportError,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSubmittingReport = true
                    reportError = null
                    coroutineScope.launch {
                        val result = repository.submitSafetyVaultReport(
                            subjectUserId = null,
                            subjectIdentifier = targetUser,
                            reasonCode = selectedReasonCode,
                            itemKind = "text",
                            itemRef = "profile:${targetUser.trim()}",
                            itemText = reason.trim().take(300).ifBlank { "Safety report from Settings for ${targetUser.trim()}" },
                            contextKind = "profile"
                        )
                        isSubmittingReport = false
                        result.onSuccess {
                            onDismiss()
                            coroutineScope.launch {
                                val snackRes = snackbarHostState.showSnackbar(
                                    message = VaultReasonCodes.REPORT_CONFIRMATION_MESSAGE,
                                    actionLabel = "See your reports",
                                    duration = SnackbarDuration.Long
                                )
                                if (snackRes == SnackbarResult.ActionPerformed) {
                                    onOpenSafetyCenter()
                                }
                            }
                        }.onFailure { err ->
                            reportError = err.message ?: "Could not submit report."
                        }
                    }
                },
                enabled = !isSubmittingReport && targetUser.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = semanticColors.redRejected),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isSubmittingReport) "Submitting..." else "Submit Report", color = Color.White)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSubmittingReport,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun SettingsHelpFaqDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        title = { Text("Help & FAQ", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 300.dp)
            ) {
                item {
                    SettingsFaqItem(
                        q = "How do voice notes and calls work?",
                        a = "Send quick voice notes in any chat, or place 1-to-1 voice and video calls with accepted friends using low-latency encrypted audio."
                    )
                }
                item {
                    SettingsFaqItem(
                        q = "What is the 3-Message Request limit?",
                        a = "When contacting someone who hasn't accepted your connection, you can send up to 3 messages until they approve to prevent unwanted spam."
                    )
                }
                item {
                    SettingsFaqItem(
                        q = "How is my chat history stored?",
                        a = "Chat history stays on your device in an account-scoped Room database and is cleared automatically when you log out or delete your account."
                    )
                }
                item {
                    SettingsFaqItem(
                        q = "How do 1v1 Chess challenges work?",
                        a = "Tap the game controller in any conversation to launch a live interactive Chess challenge directly inside the chat with Minimax AI."
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
internal fun SettingsReportProblemDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var problemDesc by remember { mutableStateOf("") }
    var includeDiagnostics by remember { mutableStateOf(false) }
    val crashBundleSummary = remember { co.znxdnd.echotalk.core.debug.LocalCrashLog.buildSanitizedBundleSummary(context) }
    val diagnosticSummary = remember(crashBundleSummary) {
        "${ResilienceGuardian.buildDiagnosticSummary(context)}\n$crashBundleSummary"
    }
    val hasLastCrash = remember {
        ResilienceGuardian.getLastCrashSummary(context) != null ||
            co.znxdnd.echotalk.core.debug.LocalCrashLog.listLogs(context).isNotEmpty()
    }
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        title = { Text("Report a Problem", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Describe any audio, rendering, or connectivity bug you encountered:", fontSize = 11.sp)
                OutlinedTextField(
                    value = problemDesc,
                    onValueChange = { problemDesc = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.diagnostics_include_label),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (hasLastCrash) {
                                androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.diagnostics_recent_crash)
                            } else {
                                androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.diagnostics_none_recorded)
                            },
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = includeDiagnostics,
                        onCheckedChange = { includeDiagnostics = it },
                        modifier = Modifier.testTag("settings_diagnostics_opt_in_switch")
                    )
                }
                if (includeDiagnostics) {
                    OutlinedButton(
                        onClick = {
                            val payload = if (problemDesc.isNotBlank()) {
                                "${problemDesc.trim()}\n\n$diagnosticSummary"
                            } else {
                                diagnosticSummary
                            }
                            clipboard.setText(AnnotatedString(payload))
                            Toast.makeText(context, "Diagnostics copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("copy_diagnostics_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Diagnostics Summary", fontSize = 11.5.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (includeDiagnostics) {
                        ResilienceGuardian.clearLastCrashSummary(context)
                    }
                    onDismiss()
                    Toast.makeText(
                        context,
                        "Diagnostic bug report captured! Thank you for helping EchoTalk.",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Submit")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun SettingsLegalInfoDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = body,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(confirmLabel)
            }
        }
    )
}

@Composable
internal fun SettingsTurnOffDiscoverDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Turn Discover off for everyone?", fontWeight = FontWeight.Bold)
        },
        text = {
            Text("Turn Discover off for everyone? People won't see Discover until you turn it on again. Friends and messages are not affected.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_turn_off_confirm_btn")
            ) {
                Text("Turn off")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_turn_off_cancel_btn")
            ) {
                Text("Cancel")
            }
        },
        modifier = Modifier.testTag("admin_turn_off_confirm_dialog")
    )
}

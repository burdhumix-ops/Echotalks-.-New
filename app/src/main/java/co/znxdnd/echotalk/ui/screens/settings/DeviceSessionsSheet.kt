package co.znxdnd.echotalk.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.remote.SignedInDeviceSession
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DeviceSessionsSheet(
    onDismiss: () -> Unit,
    sessionsOverride: List<SignedInDeviceSession>? = null,
    onFetchSessions: (suspend () -> Result<List<SignedInDeviceSession>>)? = null,
    onSignOutOthers: (suspend () -> Result<Unit>)? = null,
    onEndSession: (suspend (String) -> Result<Unit>)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authService = remember(context) { SupabaseAuthService.getInstance(context) }

    var sessions by remember(sessionsOverride) {
        mutableStateOf(sessionsOverride ?: emptyList())
    }
    var isLoading by remember { mutableStateOf(sessionsOverride == null) }
    var isSigningOutOthers by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    fun loadSessions() {
        if (sessionsOverride != null) {
            sessions = sessionsOverride
            isLoading = false
            return
        }
        scope.launch {
            isLoading = true
            errorMessage = null
            val res = onFetchSessions?.invoke() ?: authService.fetchSignedInDevices()
            isLoading = false
            res.fold(
                onSuccess = { loaded -> sessions = loaded },
                onFailure = { err ->
                    errorMessage = err.message?.takeIf { it.isNotBlank() }
                        ?: "Could not load active sessions. Please try again."
                }
            )
        }
    }

    LaunchedEffect(sessionsOverride) {
        if (sessionsOverride == null) {
            loadSessions()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG, AlertDialogDefaults.containerColor),
        icon = {
            Icon(
                imageVector = Icons.Default.Devices,
                contentDescription = "Devices",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Signed-in sessions",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("devices_dialog_title")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("devices_dialog_body"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Only session timestamps and a badge for this device are shown for privacy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp))
                        }
                    }
                    errorMessage != null -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.testTag("devices_error_text")
                                )
                                OutlinedButton(
                                    onClick = { loadSessions() },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("devices_retry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Retry",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((sessions.size.coerceAtLeast(1).coerceAtMost(4) * 76).dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(sessions, key = { it.sessionId }) { session ->
                                DeviceSessionRow(
                                    session = session,
                                    enabled = !isSigningOutOthers,
                                    onEndClick = {
                                        if (session.isThisDevice || isSigningOutOthers) return@DeviceSessionRow
                                        isSigningOutOthers = true
                                        errorMessage = null
                                        statusNotice = null
                                        scope.launch {
                                            val res = onEndSession?.invoke(session.sessionId)
                                                ?: authService.endMySession(session.sessionId)
                                            isSigningOutOthers = false
                                            res.fold(
                                                onSuccess = {
                                                    sessions = sessions.filterNot { it.sessionId == session.sessionId }
                                                    statusNotice = "Session ended."
                                                },
                                                onFailure = { err ->
                                                    errorMessage = err.message?.takeIf { it.isNotBlank() }
                                                        ?: "Couldn't end that session right now."
                                                }
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                val activeNotice = statusNotice
                if (!activeNotice.isNullOrBlank()) {
                    Text(
                        text = activeNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("devices_status_notice")
                    )
                }

                val hasOtherSessions = sessions.any { !it.isThisDevice }
                if (!isLoading && errorMessage == null && hasOtherSessions) {
                    Button(
                        enabled = !isSigningOutOthers,
                        onClick = {
                            if (isSigningOutOthers) return@Button
                            isSigningOutOthers = true
                            errorMessage = null
                            statusNotice = null
                            scope.launch {
                                val res = onSignOutOthers?.invoke() ?: authService.signOutOtherDevices()
                                isSigningOutOthers = false
                                res.fold(
                                    onSuccess = {
                                        sessions = sessions.filter { it.isThisDevice }
                                        statusNotice = "Signed out of all other sessions."
                                    },
                                    onFailure = { err ->
                                        errorMessage = err.message?.takeIf { it.isNotBlank() }
                                            ?: "Couldn't sign out other sessions right now."
                                    }
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("devices_sign_out_others_button")
                    ) {
                        if (isSigningOutOthers) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onError
                            )
                        } else {
                            Text("Sign out other devices", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("devices_close_button")
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun DeviceSessionRow(
    session: SignedInDeviceSession,
    enabled: Boolean = true,
    onEndClick: () -> Unit = {}
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_session_row_${session.sessionId}"),
        shape = RoundedCornerShape(16.dp),
        color = settingsGroupSurfaceColor(AuroraGlassTint.CYAN),
        border = settingsGroupBorder(AuroraGlassTint.CYAN)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (session.isThisDevice) "Current session" else "Active session",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val timeLabel = formatSessionTimestamp(session.updatedAtIso ?: session.signedInAtIso)
                Text(
                    text = "Signed in: $timeLabel",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (session.isThisDevice) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "This device",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("device_session_this_device_badge")
                    )
                }
            } else {
                OutlinedButton(
                    enabled = enabled,
                    onClick = onEndClick,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("device_session_end_${session.sessionId}")
                ) {
                    Text("End", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun formatSessionTimestamp(iso: String?): String {
    if (iso.isNullOrBlank()) return "Recent"
    return runCatching {
        val instant = Instant.parse(iso)
        val formatter = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())
            .withZone(ZoneId.systemDefault())
        formatter.format(instant)
    }.getOrElse { "Recent" }
}

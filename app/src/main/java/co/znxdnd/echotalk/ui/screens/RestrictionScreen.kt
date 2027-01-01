package co.znxdnd.echotalk.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import co.znxdnd.echotalk.data.remote.ActiveRestrictionInfo
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.ui.components.SUPPORT_EMAIL
import co.znxdnd.echotalk.ui.screens.vault.VaultFormatters
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import kotlinx.coroutines.launch

private const val APPEAL_MIN_CHARS = 10
private const val APPEAL_MAX_CHARS = 1000
private const val APPEAL_CONFIRMATION_MESSAGE = "Your appeal was sent. We will contact you in the app."

@Composable
fun RestrictionScreen(
    accountState: String,
    onRefreshState: suspend () -> Unit,
    onContinueAfterWarning: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val socialRepo = remember { SupabaseSocialRepository.getInstance() }

    var restriction by remember { mutableStateOf<ActiveRestrictionInfo?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var appealMessage by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var submitConfirmation by remember { mutableStateOf<String?>(null) }

    suspend fun loadRestrictionDetails() {
        isLoading = true
        loadError = null
        socialRepo.fetchMyActiveRestriction()
            .onSuccess { info ->
                restriction = info
                isLoading = false
            }
            .onFailure { err ->
                loadError = err.message ?: "Could not load account status details."
                isLoading = false
            }
    }

    LaunchedEffect(accountState) {
        loadRestrictionDetails()
    }

    val effectiveState = restriction?.accountState?.takeIf { it.isNotBlank() } ?: accountState
    val isWarning = effectiveState == "warned"
    val isPermanent = effectiveState == "permanently_blocked"

    val titleText = when (effectiveState) {
        "warned" -> "Account warning"
        "permanently_blocked" -> "Account permanently blocked"
        else -> "Account disabled under review"
    }
    val subtitleText = when (effectiveState) {
        "warned" -> "Your account received a safety warning. You can submit an appeal or continue to EchoTalks."
        "permanently_blocked" -> "Your account has been permanently blocked for violating community rules."
        else -> "Your account is temporarily disabled while our team reviews a recent report."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .echoScreenBackground()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .testTag("restriction_screen_card"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isPermanent -> Icons.Default.Block
                            isWarning -> Icons.Default.WarningAmber
                            else -> Icons.Default.GppMaybe
                        },
                        contentDescription = titleText,
                        tint = if (isWarning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                } else {
                    val currentLoadError = loadError
                    if (!currentLoadError.isNullOrBlank()) {
                        Text(
                            text = currentLoadError,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    val info = restriction
                    if (info != null && !info.reasonCode.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Reason: ${VaultReasonCodes.labelFor(info.reasonCode)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!info.decidedAt.isNullOrBlank()) {
                                    Text(
                                        text = "Updated ${VaultFormatters.formatRelativeAge(info.decidedAt)}",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!info.latestAppealStatus.isNullOrBlank()) {
                                    val statusText = when (info.latestAppealStatus.lowercase()) {
                                        "pending" -> "Appeal status: Pending review"
                                        "accepted" -> "Appeal status: Accepted"
                                        "rejected" -> "Appeal status: Rejected"
                                        else -> "Appeal status: ${info.latestAppealStatus}"
                                    }
                                    Text(
                                        text = statusText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("restriction_appeal_status")
                                    )
                                }
                            }
                        }
                    }

                    val confirmationText = submitConfirmation
                    if (!confirmationText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("restriction_appeal_confirmation")
                        ) {
                            Text(
                                text = confirmationText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    val caseId = info?.caseId
                    if (info?.canAppeal == true && !caseId.isNullOrBlank()) {
                        HorizontalDivider()
                        Text(
                            text = "Appeal this decision",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val trimmedLen = appealMessage.trim().length
                        OutlinedTextField(
                            value = appealMessage,
                            onValueChange = { if (it.length <= APPEAL_MAX_CHARS) appealMessage = it },
                            label = { Text("Explain why this should be reviewed") },
                            supportingText = {
                                val hint = if (trimmedLen < APPEAL_MIN_CHARS) {
                                    "Minimum $APPEAL_MIN_CHARS characters ($trimmedLen/$APPEAL_MAX_CHARS)"
                                } else {
                                    "$trimmedLen/$APPEAL_MAX_CHARS"
                                }
                                Text(hint)
                            },
                            minLines = 3,
                            maxLines = 6,
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("restriction_appeal_input")
                        )
                        val currentSubmitError = submitError
                        if (!currentSubmitError.isNullOrBlank()) {
                            Text(
                                text = currentSubmitError,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Button(
                            onClick = {
                                val clean = appealMessage.trim()
                                if (clean.length !in APPEAL_MIN_CHARS..APPEAL_MAX_CHARS) {
                                    submitError = "Please enter between $APPEAL_MIN_CHARS and $APPEAL_MAX_CHARS characters."
                                    return@Button
                                }
                                isSubmitting = true
                                submitError = null
                                scope.launch {
                                    socialRepo.submitAppeal(caseId = caseId, message = clean)
                                        .onSuccess {
                                            appealMessage = ""
                                            submitConfirmation = APPEAL_CONFIRMATION_MESSAGE
                                            isSubmitting = false
                                            loadRestrictionDetails()
                                        }
                                        .onFailure { err ->
                                            isSubmitting = false
                                            submitError = err.message ?: "Could not send appeal."
                                        }
                                }
                            },
                            enabled = !isSubmitting && trimmedLen in APPEAL_MIN_CHARS..APPEAL_MAX_CHARS,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("restriction_submit_appeal_button")
                        ) {
                            Text(if (isSubmitting) "Sending appeal..." else "Submit appeal")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (isWarning) {
                    Button(
                        onClick = onContinueAfterWarning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("restriction_continue_warning_button")
                    ) {
                        Text("Continue to EchoTalks")
                    }
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            onRefreshState()
                            loadRestrictionDetails()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("restriction_refresh_button")
                ) {
                    Text("Refresh status")
                }

                if (SUPPORT_EMAIL.isNotBlank()) {
                    TextButton(
                        onClick = {
                            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:$SUPPORT_EMAIL")
                            }
                            runCatching { context.startActivity(mailIntent) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("restriction_contact_support_button")
                    ) {
                        Text("Contact support")
                    }
                }

                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("restriction_signout_button")
                ) {
                    Text("Sign out", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

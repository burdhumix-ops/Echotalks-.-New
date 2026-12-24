package co.znxdnd.echotalk.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.auth.FirebaseAuthManager
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal object EmailChangeRules {
    const val CONFIRMATION_SENT_MESSAGE = "Check your new email to confirm the change"
    const val RESEND_COOLDOWN_SECONDS = 60

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validate(newEmail: String, currentEmail: String?): String? {
        val trimmed = newEmail.trim()
        if (trimmed.isEmpty()) return "Enter your new email address."
        if (!EMAIL_REGEX.matches(trimmed)) {
            return "Enter a valid email address (for example, name@example.com)."
        }
        val cur = currentEmail?.trim().orEmpty()
        if (cur.isNotEmpty() && cur.equals(trimmed, ignoreCase = true)) {
            return "New email must be different from your current email."
        }
        return null
    }
}

@Composable
fun ChangeEmailDialog(
    currentEmail: String?,
    onDismiss: () -> Unit,
    onSubmitEmailChange: (suspend (newEmail: String) -> Result<String>)? = null,
    onResendConfirmation: (suspend (newEmail: String) -> Result<Unit>)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val authManager = remember(context) { FirebaseAuthManager.getInstance(context) }

    var newEmail by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var confirmationMessage by remember { mutableStateOf<String?>(null) }
    var resendCooldownSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(resendCooldownSec) {
        if (resendCooldownSec > 0) {
            delay(1000L)
            resendCooldownSec -= 1
        }
    }

    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val semanticTokens = remember { ThemeManager.getSemanticTokens() }
    val surfaceColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG)
    val accentColor = if (isAuroraPulse) AuroraPulseViolet else MaterialTheme.colorScheme.primary
    val titleColor = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onSurface
    val subtitleColor = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant
    val primaryBtnColor = if (isAuroraPulse) AuroraPulseRoyalBlue else MaterialTheme.colorScheme.primary
    val primaryBtnContent = if (isAuroraPulse) Color.White else MaterialTheme.colorScheme.onPrimary

    fun submit() {
        if (isSubmitting) return
        val err = EmailChangeRules.validate(newEmail, currentEmail)
        if (err != null) {
            errorMessage = err
            co.znxdnd.echotalk.utils.EchoHaptics.reject(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
            return
        }
        isSubmitting = true
        errorMessage = null
        coroutineScope.launch {
            val res = onSubmitEmailChange?.invoke(newEmail.trim())
                ?: authManager.requestEmailChange(newEmail.trim())
            isSubmitting = false
            res.onSuccess { msg ->
                co.znxdnd.echotalk.utils.EchoHaptics.confirm(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
                confirmationMessage = msg.ifBlank { EmailChangeRules.CONFIRMATION_SENT_MESSAGE }
                resendCooldownSec = EmailChangeRules.RESEND_COOLDOWN_SECONDS
            }.onFailure { throwable ->
                co.znxdnd.echotalk.utils.EchoHaptics.reject(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
                errorMessage = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Couldn't update your email right now. Please try again."
            }
        }
    }

    fun resend() {
        if (isSubmitting || resendCooldownSec > 0) return
        isSubmitting = true
        errorMessage = null
        coroutineScope.launch {
            val res = onResendConfirmation?.invoke(newEmail.trim())
                ?: authManager.resendEmailChangeConfirmation(newEmail.trim())
            isSubmitting = false
            res.onSuccess {
                co.znxdnd.echotalk.utils.EchoHaptics.confirm(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
                resendCooldownSec = EmailChangeRules.RESEND_COOLDOWN_SECONDS
                Toast.makeText(context, EmailChangeRules.CONFIRMATION_SENT_MESSAGE, Toast.LENGTH_SHORT).show()
            }.onFailure { throwable ->
                errorMessage = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Couldn't resend the confirmation email right now."
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 380.dp)
                .wrapContentHeight()
                .imePadding()
                .testTag("change_email_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = surfaceColor,
            border = if (isAuroraPulse) {
                auroraGlassBorder(1f, AuroraGlassTint.DIALOG)
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            },
            tonalElevation = if (isAuroraPulse) 0.dp else 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Change Email",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = titleColor
                            )
                            Text(
                                text = "Account Security",
                                fontSize = 11.sp,
                                color = subtitleColor
                            )
                        }
                    }

                    IconButton(
                        enabled = !isSubmitting,
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("change_email_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = subtitleColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (!currentEmail.isNullOrBlank()) {
                    Text(
                        text = "Current email: $currentEmail",
                        fontSize = 12.sp,
                        color = subtitleColor
                    )
                }

                if (confirmationMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = semanticTokens.success.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = semanticTokens.success,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = confirmationMessage.orEmpty(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = titleColor,
                                modifier = Modifier.testTag("change_email_confirmation_text")
                            )
                        }
                    }

                    OutlinedButton(
                        enabled = !isSubmitting && resendCooldownSec == 0,
                        onClick = { resend() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("change_email_resend_button")
                    ) {
                        Text(
                            text = if (resendCooldownSec > 0) {
                                "Resend available in ${resendCooldownSec}s"
                            } else {
                                "Resend Confirmation"
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryBtnColor,
                            contentColor = primaryBtnContent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("change_email_done_button")
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                } else {
                    Text(
                        text = "Enter the new email address for your account. We will send a confirmation link before the change takes effect.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = subtitleColor
                    )

                    OutlinedTextField(
                        value = newEmail,
                        onValueChange = {
                            newEmail = it
                            errorMessage = null
                        },
                        enabled = !isSubmitting,
                        label = { Text("New Email Address") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                submit()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("change_email_input")
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = errorMessage.orEmpty(),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.testTag("change_email_error_text")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            enabled = !isSubmitting,
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("change_email_cancel_button")
                        ) {
                            Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        Button(
                            enabled = !isSubmitting,
                            onClick = { submit() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryBtnColor,
                                contentColor = primaryBtnContent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("change_email_submit_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = primaryBtnContent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Send Confirmation", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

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
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.auth.PhoneAuthManager
import co.znxdnd.echotalk.auth.PhoneAuthMode
import co.znxdnd.echotalk.auth.PhoneAuthState
import kotlinx.coroutines.delay

/**
 * Two-step Material 3 dialog for Firebase Phone Number verification (sign-in, link, re-authenticate).
 */
@Composable
fun PhoneAuthDialog(
    state: PhoneAuthState,
    isSignedInForLinkOrReauth: Boolean,
    initialMode: PhoneAuthMode = if (isSignedInForLinkOrReauth) PhoneAuthMode.LINK_ACCOUNT else PhoneAuthMode.SIGN_IN,
    initialPhoneNumber: String = "",
    onSendCode: (phoneNumber: String, mode: PhoneAuthMode, isResend: Boolean) -> Unit,
    onVerifyCode: (smsCode: String, verificationId: String, mode: PhoneAuthMode) -> Unit,
    onChangeNumber: () -> Unit,
    onDismiss: () -> Unit
) {
    var phoneNumber by rememberSaveable(initialPhoneNumber) { mutableStateOf(initialPhoneNumber) }
    var selectedCountryIso by rememberSaveable { mutableStateOf(CountryDialCodes.DEFAULT.iso) }
    var showCountryPicker by rememberSaveable { mutableStateOf(false) }
    val selectedCountry = remember(selectedCountryIso) {
        CountryDialCodes.ALL.firstOrNull { it.iso == selectedCountryIso } ?: CountryDialCodes.DEFAULT
    }
    var smsCode by rememberSaveable { mutableStateOf("") }
    var selectedMode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var resendAvailableAtMs by remember { mutableLongStateOf(0L) }
    var remainingCooldownSec by remember { mutableLongStateOf(0L) }
    var rememberedVerificationId by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state) {
        if (state is PhoneAuthState.CodeSent) {
            resendAvailableAtMs = state.resendAvailableAtMs
            rememberedVerificationId = state.verificationId
            if (state.phoneNumber.isNotBlank()) phoneNumber = state.phoneNumber
        } else if (state is PhoneAuthState.Error && !state.verificationId.isNullOrBlank()) {
            rememberedVerificationId = state.verificationId
        } else if (state is PhoneAuthState.Idle) {
            smsCode = ""
            resendAvailableAtMs = 0L
            remainingCooldownSec = 0L
            rememberedVerificationId = ""
        }
    }

    LaunchedEffect(resendAvailableAtMs) {
        if (resendAvailableAtMs <= 0L) {
            remainingCooldownSec = 0L
            return@LaunchedEffect
        }
        while (true) {
            val leftMs = resendAvailableAtMs - System.currentTimeMillis()
            if (leftMs <= 0L) {
                remainingCooldownSec = 0L
                break
            }
            remainingCooldownSec = ((leftMs + 999L) / 1000L)
            delay(1_000L)
        }
    }

    val isSending = state is PhoneAuthState.SendingCode
    val isVerifying = state is PhoneAuthState.Verifying
    val isCodeStep = state is PhoneAuthState.CodeSent ||
        state is PhoneAuthState.Verifying ||
        (state is PhoneAuthState.Error && state.canRetryCode && rememberedVerificationId.isNotBlank())
    val activeError = (state as? PhoneAuthState.Error)?.message
    val maskedPhone = when (state) {
        is PhoneAuthState.CodeSent -> state.maskedPhoneNumber
        is PhoneAuthState.Verifying -> state.maskedPhoneNumber
        else -> PhoneAuthManager.maskPhoneNumber(phoneNumber)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (isCodeStep) Icons.Default.Sms else Icons.Default.Phone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (isCodeStep) "Enter verification code" else "Verify with phone",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isCodeStep) {
                    Text(
                        text = "Enter your phone number with country code (for example, +15551234567). We'll send a one-time SMS code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CountryCodeSelectorButton(
                            selectedCountry = selectedCountry,
                            enabled = !isSending,
                            onClick = { showCountryPicker = true }
                        )
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text("Phone number") },
                            placeholder = { Text("5551234567") },
                            singleLine = true,
                            enabled = !isSending,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("phone_auth_number_input")
                        )
                    }

                    if (isSignedInForLinkOrReauth) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Action",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedMode == PhoneAuthMode.SIGN_IN,
                                    onClick = { selectedMode = PhoneAuthMode.SIGN_IN },
                                    label = { Text("Sign in") },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("phone_auth_mode_sign_in")
                                )
                                FilterChip(
                                    selected = selectedMode == PhoneAuthMode.LINK_ACCOUNT,
                                    onClick = { selectedMode = PhoneAuthMode.LINK_ACCOUNT },
                                    label = { Text("Link") },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("phone_auth_mode_link")
                                )
                                FilterChip(
                                    selected = selectedMode == PhoneAuthMode.REAUTHENTICATE,
                                    onClick = { selectedMode = PhoneAuthMode.REAUTHENTICATE },
                                    label = { Text("Verify") },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("phone_auth_mode_reauth")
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
                            text = "Protected by Play Integrity / reCAPTCHA. Numbers and codes are never logged.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = "Enter the SMS verification code sent to $maskedPhone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = smsCode,
                        onValueChange = { input -> smsCode = input.filter { it.isDigit() }.take(8) },
                        label = { Text("SMS code") },
                        placeholder = { Text("123456") },
                        singleLine = true,
                        enabled = !isVerifying,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("phone_auth_code_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onChangeNumber,
                            enabled = !isVerifying,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("phone_auth_change_number_button")
                        ) {
                            Text("Change number")
                        }

                        TextButton(
                            onClick = { onSendCode(phoneNumber, selectedMode, true) },
                            enabled = !isVerifying && remainingCooldownSec <= 0L,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("phone_auth_resend_button")
                        ) {
                            Text(
                                if (remainingCooldownSec > 0L) "Resend in ${remainingCooldownSec}s"
                                else "Resend code"
                            )
                        }
                    }
                }

                if (!activeError.isNullOrBlank()) {
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("phone_auth_error")
                    )
                }
            }
        },
        confirmButton = {
            if (!isCodeStep) {
                Button(
                    onClick = {
                        val e164 = CountryDialCodes.combineToE164(selectedCountry, phoneNumber)
                        onSendCode(e164, selectedMode, false)
                    },
                    enabled = !isSending && phoneNumber.isNotBlank(),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("phone_auth_send_button")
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
                        Text("Send code")
                    }
                }
            } else {
                Button(
                    onClick = {
                        onVerifyCode(smsCode, rememberedVerificationId, selectedMode)
                    },
                    enabled = !isVerifying && smsCode.length >= 4 && rememberedVerificationId.isNotBlank(),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("phone_auth_verify_button")
                ) {
                    if (isVerifying) {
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
                                PhoneAuthMode.SIGN_IN -> "Complete sign in"
                                PhoneAuthMode.LINK_ACCOUNT -> "Link phone"
                                PhoneAuthMode.REAUTHENTICATE -> "Re-authenticate"
                            }
                        )
                    }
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

    if (showCountryPicker) {
        CountryCodePickerDialog(
            selectedCountry = selectedCountry,
            onSelect = { chosen ->
                selectedCountryIso = chosen.iso
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

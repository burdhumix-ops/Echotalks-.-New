package co.znxdnd.echotalk.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.ThemeManager
import kotlinx.coroutines.delay

object EmailCodeResendTimer {
    const val COOLDOWN_SECONDS = 60

    fun tickDown(secondsRemaining: Int): Int = (secondsRemaining - 1).coerceAtLeast(0)

    fun isResendEnabled(secondsRemaining: Int, isBusy: Boolean): Boolean =
        secondsRemaining <= 0 && !isBusy

    fun formatResendLabel(secondsRemaining: Int): String =
        if (secondsRemaining > 0) "Resend in ${secondsRemaining}s" else "Resend code"
}

object EmailCodeHelpers {
    const val CODE_LENGTH = 6

    fun extractDigits(raw: String): String = raw.filter { it.isDigit() }

    fun sanitizeInput(raw: String): String = extractDigits(raw).take(CODE_LENGTH)

    fun isCompleteCode(raw: String): Boolean = extractDigits(raw).length == CODE_LENGTH

    fun validateForSubmitOrBlur(raw: String): String? =
        if (isCompleteCode(raw)) null else "Enter the 6-digit code."
}

@Composable
fun EmailCodeStep(
    email: String,
    isVerifying: Boolean,
    isResending: Boolean = false,
    externalError: String? = null,
    resendNotice: String? = null,
    resendSuccessNonce: Int = 0,
    resendCooldownNonce: Int = 0,
    initialCooldownSeconds: Int = EmailCodeResendTimer.COOLDOWN_SECONDS,
    onClearExternalError: () -> Unit = {},
    onVerifyCode: (String) -> Unit,
    onResendCode: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeManager.tokens
    val reducedMotion = EchoAnimations.isMotionReduced()
    val focusRequester = remember { FocusRequester() }

    var code by rememberSaveable(email) { mutableStateOf("") }
    var hadFocus by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var resendSecondsRemaining by rememberSaveable(email) {
        mutableIntStateOf(initialCooldownSeconds.coerceAtLeast(0))
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(resendSuccessNonce, resendCooldownNonce) {
        if (resendSuccessNonce > 0 || resendCooldownNonce > 0) {
            resendSecondsRemaining = EmailCodeResendTimer.COOLDOWN_SECONDS
        }
    }

    LaunchedEffect(resendSecondsRemaining) {
        if (resendSecondsRemaining > 0) {
            delay(1000L)
            resendSecondsRemaining = EmailCodeResendTimer.tickDown(resendSecondsRemaining)
        }
    }

    val displayedError = externalError ?: localError
    val canVerify = EmailCodeHelpers.isCompleteCode(code) && !isVerifying && !isResending
    val canResend = EmailCodeResendTimer.isResendEnabled(
        secondsRemaining = resendSecondsRemaining,
        isBusy = isVerifying || isResending
    )

    val attemptVerify: () -> Unit = {
        if (!isVerifying && !isResending) {
            val validationError = EmailCodeHelpers.validateForSubmitOrBlur(code)
            if (validationError != null) {
                localError = validationError
            } else {
                localError = null
                onVerifyCode(EmailCodeHelpers.extractDigits(code))
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                enabled = !isVerifying,
                modifier = Modifier
                    .defaultMinSize(minWidth = EchoSpacing.minTouchTarget, minHeight = EchoSpacing.minTouchTarget)
                    .testTag("email_code_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        Spacer(modifier = Modifier.height(EchoSpacing.md))

        Text(
            text = "Check your email",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("email_code_title")
        )

        Spacer(modifier = Modifier.height(EchoSpacing.sm))

        Text(
            text = "We sent a 6-digit code to $email.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("email_code_body")
        )

        Spacer(modifier = Modifier.height(EchoSpacing.xxl))

        OutlinedTextField(
            value = code,
            onValueChange = { raw ->
                val sanitized = EmailCodeHelpers.sanitizeInput(raw)
                if (sanitized != code) {
                    code = sanitized
                }
                if (localError != null) {
                    localError = null
                }
                if (externalError != null) {
                    onClearExternalError()
                }
            },
            label = { Text("6-digit code", fontSize = 15.sp) },
            placeholder = {
                Text(
                    text = "000000",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    letterSpacing = 8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            },
            isError = displayedError != null,
            enabled = !isVerifying,
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(
                letterSpacing = 10.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { attemptVerify() }),
            shape = RoundedCornerShape(EchoRadius.lg),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 60.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        hadFocus = true
                    } else if (hadFocus) {
                        localError = EmailCodeHelpers.validateForSubmitOrBlur(code)
                    }
                }
                .testTag("email_code_input")
        )

        if (displayedError != null) {
            Spacer(modifier = Modifier.height(EchoSpacing.xs))
            Text(
                text = displayedError,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = EchoSpacing.xs)
                    .testTag("email_code_error")
            )
        }

        if (resendNotice != null && displayedError == null) {
            if (reducedMotion) {
                Spacer(modifier = Modifier.height(EchoSpacing.xs))
                Text(
                    text = resendNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EchoSpacing.xs)
                        .testTag("email_code_resend_notice")
                )
            } else {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Text(
                        text = resendNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = EchoSpacing.xs, start = EchoSpacing.xs, end = EchoSpacing.xs)
                            .testTag("email_code_resend_notice")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(EchoSpacing.xxl))

        val verifyInteraction = remember { MutableInteractionSource() }
        val isPressed by verifyInteraction.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (canVerify && isPressed && !reducedMotion) 0.97f else 1f,
            animationSpec = EchoAnimations.buttonPressSpec,
            label = "email_code_verify_scale"
        )

        Button(
            onClick = attemptVerify,
            enabled = canVerify,
            interactionSource = verifyInteraction,
            shape = RoundedCornerShape(EchoRadius.lg),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .testTag("email_code_verify_button")
        ) {
            if (isVerifying) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(22.dp)
                        .testTag("email_code_verify_spinner"),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp
                )
            } else {
                Text(
                    text = "Verify",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(EchoSpacing.md))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
        ) {
            TextButton(
                onClick = {
                    if (canResend) {
                        onResendCode()
                    }
                },
                enabled = canResend,
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .testTag("email_code_resend_button")
            ) {
                if (isResending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = EmailCodeResendTimer.formatResendLabel(resendSecondsRemaining),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (canResend) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            TextButton(
                onClick = onBack,
                enabled = !isVerifying,
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .testTag("email_code_change_email_button")
            ) {
                Text(
                    text = "Use a different email",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

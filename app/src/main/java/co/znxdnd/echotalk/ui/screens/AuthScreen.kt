package co.znxdnd.echotalk.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.auth.AuthConstants
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.ui.components.AdaptiveContainer
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.PreSignInGatewayDialog
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.launch

private fun Modifier.pressScale(
    interactionSource: InteractionSource,
    enabled: Boolean
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetScale = if (enabled && isPressed && !EchoAnimations.isMotionReduced()) 0.97f else 1f
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = targetScale,
        animationSpec = EchoAnimations.buttonPressSpec,
        label = "auth_button_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.echoAutofill(
    autofillTypes: List<AutofillType>,
    onFill: (String) -> Unit
): Modifier = composed {
    val autofill = LocalAutofill.current
    val autofillTree = LocalAutofillTree.current
    val autofillNode = remember(autofillTypes) {
        AutofillNode(
            autofillTypes = autofillTypes,
            onFill = onFill
        )
    }
    DisposableEffect(autofillTree, autofillNode) {
        autofillTree += autofillNode
        onDispose { }
    }
    this
        .onGloballyPositioned { coordinates ->
            autofillNode.boundingBox = coordinates.boundsInWindow()
        }
        .onFocusChanged { focusState ->
            autofill?.let { manager ->
                if (focusState.isFocused) {
                    manager.requestAutofillForNode(autofillNode)
                } else {
                    manager.cancelAutofillForNode(autofillNode)
                }
            }
        }
}

/**
 * AuthScreen: Sign-In (single username/email field + password + autofill + cooldown + Google Sign-In)
 * and 3-step Create Account flow (Email/Password + strength meter -> Username + optional photo -> Onboarding).
 */
@Composable
fun AuthScreen(
    onAuthSuccess: (userId: String) -> Unit,
    onPreSignInPreviewSuccess: (userId: String) -> Unit = onAuthSuccess,
    authViewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val haptics = remember { EchoHapticManager.getInstance(context) }

    val uiState by authViewModel.uiState.collectAsState()
    val authManager = remember(context) { AuthManager.getInstance(context) }
    val pendingEmailVerification by authManager.pendingEmailVerification.collectAsState()
    val isCodeStepActive = uiState.mode == AuthScreenMode.CREATE_ACCOUNT &&
        pendingEmailVerification?.codeRequired == true
    val isFirebaseLinkStepActive = pendingEmailVerification?.isFirebaseLink == true
    val reducedMotion = EchoAnimations.isMotionReduced()

    var isVerifyingCode by remember { mutableStateOf(false) }
    var isResendingCode by remember { mutableStateOf(false) }
    var codeStepError by remember { mutableStateOf<String?>(null) }
    var resendNotice by remember { mutableStateOf<String?>(null) }
    var resendSuccessNonce by rememberSaveable { mutableIntStateOf(0) }
    var resendCooldownNonce by rememberSaveable { mutableIntStateOf(0) }

    var showForgotPasswordDialog by rememberSaveable { mutableStateOf(false) }
    var forgotPasswordIdentifier by rememberSaveable { mutableStateOf("") }

    var showEmailLinkDialog by rememberSaveable { mutableStateOf(false) }
    var emailLinkStatus by remember { mutableStateOf<String?>(null) }
    var emailLinkError by remember { mutableStateOf<String?>(null) }
    val emailLinkManager = remember(context) {
        co.znxdnd.echotalk.auth.EmailLinkAuthManager.getInstance(context)
    }
    val isSendingEmailLink by emailLinkManager.isBusy.collectAsState()

    var showPhoneAuthDialog by rememberSaveable { mutableStateOf(false) }
    val phoneAuthManager = remember(context) {
        co.znxdnd.echotalk.auth.PhoneAuthManager.getInstance(context)
    }
    val phoneAuthState by phoneAuthManager.state.collectAsState()

    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val logoBrush = remember(primaryColor, surfaceVariantColor) {
        Brush.radialGradient(
            colors = listOf(
                primaryColor.copy(alpha = 0.25f),
                surfaceVariantColor
            )
        )
    }
    val fieldShape = remember { RoundedCornerShape(16.dp) }
    val buttonShape = remember { RoundedCornerShape(16.dp) }
    val fieldTextStyle = remember { TextStyle(fontSize = 16.sp) }

    // Scroll top error banner into view whenever a new sign-in error arrives (e.g. after Google account selection)
    LaunchedEffect(uiState.bannerError) {
        if (!uiState.bannerError.isNullOrBlank() && uiState.mode == AuthScreenMode.SIGN_IN) {
            scrollState.animateScrollTo(0)
        }
    }

    // Back gesture returns cleanly within 3-step create-account flow or email verification steps
    BackHandler(
        enabled = (isFirebaseLinkStepActive || uiState.mode == AuthScreenMode.CREATE_ACCOUNT) &&
            !uiState.isLoading && !isVerifyingCode
    ) {
        if (isCodeStepActive || isFirebaseLinkStepActive) {
            codeStepError = null
            resendNotice = null
            authManager.clearPendingEmailVerification()
            if (uiState.mode == AuthScreenMode.CREATE_ACCOUNT && uiState.signUpStep > 1) {
                authViewModel.stepBackInSignUp()
            }
        } else {
            authViewModel.stepBackInSignUp()
        }
    }

    AdaptiveContainer(maxWidth = 480.dp) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .echoScreenBackground()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isFirebaseLinkStepActive) {
                val verifyEmail = pendingEmailVerification?.email?.takeIf { it.isNotBlank() }
                    ?: uiState.signUpEmail.trim().ifBlank { uiState.identifier.trim() }
                FirebaseEmailVerificationStep(
                    email = verifyEmail,
                    isVerifying = isVerifyingCode,
                    isResending = isResendingCode,
                    statusMessage = resendNotice,
                    errorMessage = codeStepError,
                    onVerifiedClick = {
                        if (isVerifyingCode || isResendingCode) return@FirebaseEmailVerificationStep
                        focusManager.clearFocus()
                        haptics.performPixelClick(view)
                        isVerifyingCode = true
                        codeStepError = null
                        resendNotice = null
                        scope.launch {
                            val res = authManager.verifyFirebaseEmailVerifiedAndSync()
                            isVerifyingCode = false
                            res.fold(
                                onSuccess = { verifiedUid ->
                                    if (uiState.mode == AuthScreenMode.CREATE_ACCOUNT) {
                                        authViewModel.onEmailVerificationComplete(verifiedUid)
                                    } else {
                                        onAuthSuccess(verifiedUid)
                                    }
                                },
                                onFailure = { err ->
                                    val msg = err.message ?: "Email isn't verified yet."
                                    codeStepError = msg
                                    if (msg.contains("sign in with your password", ignoreCase = true)) {
                                        authViewModel.onIdentifierChanged(verifyEmail)
                                        authViewModel.switchMode(AuthScreenMode.SIGN_IN)
                                    }
                                }
                            )
                        }
                    },
                    onResendClick = {
                        if (isVerifyingCode || isResendingCode) return@FirebaseEmailVerificationStep
                        haptics.performPixelClick(view)
                        isResendingCode = true
                        codeStepError = null
                        resendNotice = null
                        scope.launch {
                            val res = authManager.resendFirebaseVerificationEmail()
                            isResendingCode = false
                            res.fold(
                                onSuccess = {
                                    resendNotice = "We sent another verification email to $verifyEmail."
                                },
                                onFailure = { err ->
                                    codeStepError = err.message ?: AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE
                                }
                            )
                        }
                    },
                    onBack = {
                        if (!isVerifyingCode) {
                            haptics.performPixelClick(view)
                            codeStepError = null
                            resendNotice = null
                            authManager.clearPendingEmailVerification()
                        }
                    }
                )
            } else if (uiState.mode == AuthScreenMode.SIGN_IN) {
                Spacer(modifier = Modifier.height(12.dp))

                // Animated Companion Mascot Greeting Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(logoBrush)
                            .border(2.dp, primaryColor.copy(alpha = 0.5f), CircleShape)
                            .then(
                                Modifier.testTag("auth_logo_gateway_trigger")
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Forum,
                            contentDescription = "EchoTalks Mascot",
                            tint = primaryColor,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Hey there!",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(text = "👋", fontSize = 20.sp)
                        }
                        Text(
                            text = "Your secure local & cloud chat hub",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Unified Tabbed Switcher (Sign In vs Create Account)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val isSignIn = uiState.mode == AuthScreenMode.SIGN_IN
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    haptics.performPixelClick(view)
                                    authManager.clearPendingEmailVerification()
                                    authViewModel.switchMode(AuthScreenMode.SIGN_IN)
                                },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSignIn) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Sign In",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = if (isSignIn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    haptics.performPixelClick(view)
                                    authViewModel.switchMode(AuthScreenMode.CREATE_ACCOUNT)
                                },
                            shape = RoundedCornerShape(20.dp),
                            color = if (!isSignIn) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Create Account",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = if (!isSignIn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!SupabaseConfig.isConfigured) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Add SUPABASE_URL & SUPABASE_PUBLISHABLE_KEY in Secrets to enable live cloud sign-in.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = uiState.bannerError != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .testTag("auth_error_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uiState.bannerError.orEmpty(),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            if (uiState.showSignInRetry) {
                                TextButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        haptics.performPixelClick(view)
                                        authViewModel.retrySignIn(onAuthSuccess, context.findActivity() ?: context)
                                    },
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("auth_retry_button")
                                ) {
                                    Text(
                                        text = "Retry",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                SignInForm(
                    uiState = uiState,
                    fieldShape = fieldShape,
                    buttonShape = buttonShape,
                    fieldTextStyle = fieldTextStyle,
                    reducedMotion = reducedMotion,
                    onIdentifierChange = authViewModel::onIdentifierChanged,
                    onIdentifierFocusLost = authViewModel::onIdentifierFocusLost,
                    onPasswordChange = authViewModel::onPasswordChanged,
                    onPasswordFocusLost = authViewModel::onPasswordFocusLost,
                    onTogglePasswordVisibility = authViewModel::togglePasswordVisibility,
                    onSubmitSignIn = {
                        focusManager.clearFocus()
                        haptics.performPixelClick(view)
                        authViewModel.submitSignIn(onAuthSuccess, context.findActivity() ?: context)
                    },
                    onMoveFocusNext = { focusManager.moveFocus(FocusDirection.Down) },
                    onForgotPassword = {
                        forgotPasswordIdentifier = uiState.identifier
                        authViewModel.clearForgotPasswordStatus()
                        showForgotPasswordDialog = true
                    },
                    onOpenEmailLinkDialog = {
                        emailLinkStatus = null
                        emailLinkError = null
                        showEmailLinkDialog = true
                    },
                    onOpenPhoneAuthDialog = {
                        phoneAuthManager.reset()
                        showPhoneAuthDialog = true
                    },
                    onContinueWithGoogle = {
                        haptics.performPixelClick(view)
                        authViewModel.signInWithGoogle(context.findActivity() ?: context, onAuthSuccess)
                    },
                    onSwitchToCreateAccount = {
                        haptics.performPixelClick(view)
                        authViewModel.switchMode(AuthScreenMode.CREATE_ACCOUNT)
                    }
                )
            } else if (isCodeStepActive) {
                val verifyEmail = pendingEmailVerification?.email?.takeIf { it.isNotBlank() }
                    ?: uiState.signUpEmail.trim()
                EmailCodeStep(
                    email = verifyEmail,
                    isVerifying = isVerifyingCode,
                    isResending = isResendingCode,
                    externalError = codeStepError,
                    resendNotice = resendNotice,
                    resendSuccessNonce = resendSuccessNonce,
                    resendCooldownNonce = resendCooldownNonce,
                    onClearExternalError = { codeStepError = null },
                    onVerifyCode = { code ->
                        if (isVerifyingCode || isResendingCode) return@EmailCodeStep
                        focusManager.clearFocus()
                        haptics.performPixelClick(view)
                        isVerifyingCode = true
                        codeStepError = null
                        resendNotice = null
                        scope.launch {
                            val res = authManager.verifySignUpEmailCode(verifyEmail, code)
                            isVerifyingCode = false
                            res.fold(
                                onSuccess = { verifiedUid ->
                                    authViewModel.onEmailVerificationComplete(verifiedUid)
                                },
                                onFailure = { err ->
                                    codeStepError = err.message ?: "Couldn't verify the code. Please try again."
                                }
                            )
                        }
                    },
                    onResendCode = {
                        if (isResendingCode || isVerifyingCode) return@EmailCodeStep
                        haptics.performPixelClick(view)
                        isResendingCode = true
                        codeStepError = null
                        resendNotice = null
                        scope.launch {
                            val res = authManager.resendSignUpEmailCode(verifyEmail)
                            isResendingCode = false
                            res.fold(
                                onSuccess = {
                                    resendSuccessNonce += 1
                                    resendNotice = "We sent a new code to $verifyEmail."
                                },
                                onFailure = { err ->
                                    resendCooldownNonce += 1
                                    codeStepError = err.message ?: co.znxdnd.echotalk.auth.AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE
                                }
                            )
                        }
                    },
                    onBack = {
                        if (!isVerifyingCode) {
                            haptics.performPixelClick(view)
                            codeStepError = null
                            resendNotice = null
                            authManager.clearPendingEmailVerification()
                            if (uiState.signUpStep > 1) {
                                authViewModel.stepBackInSignUp()
                            }
                        }
                    }
                )
            } else {
                CreateAccountFlow(
                    uiState = uiState,
                    fieldShape = fieldShape,
                    buttonShape = buttonShape,
                    fieldTextStyle = fieldTextStyle,
                    onBack = {
                        haptics.performPixelClick(view)
                        authViewModel.stepBackInSignUp()
                    },
                    onEmailChange = authViewModel::onSignUpEmailChanged,
                    onEmailFocusLost = authViewModel::onSignUpEmailFocusLost,
                    onPasswordChange = authViewModel::onSignUpPasswordChanged,
                    onPasswordFocusLost = authViewModel::onSignUpPasswordFocusLost,
                    onTogglePasswordVisibility = authViewModel::toggleSignUpPasswordVisibility,
                    onSubmitStep1 = {
                        focusManager.clearFocus()
                        haptics.performPixelClick(view)
                        authViewModel.submitCreateAccountStep1(onExistingAccountSignedIn = onAuthSuccess)
                    },
                    onUsernameChange = authViewModel::onSignUpUsernameChanged,
                    onUsernameFocusLost = authViewModel::onSignUpUsernameFocusLost,
                    onSelectSuggestion = { suggestion ->
                        haptics.performPixelClick(view)
                        authViewModel.selectSuggestedUsername(suggestion)
                    },
                    onPhotoPicked = authViewModel::onPhotoSelected,
                    onClearPhoto = authViewModel::clearSelectedPhoto,
                    onSubmitStep2 = { skipPhoto ->
                        focusManager.clearFocus()
                        haptics.performPixelClick(view)
                        authViewModel.submitCreateAccountStep2(skipPhoto, onAuthSuccess)
                    },
                    onMoveFocusNext = { focusManager.moveFocus(FocusDirection.Down) },
                    onSwitchToSignIn = {
                        haptics.performPixelClick(view)
                        authManager.clearPendingEmailVerification()
                        authViewModel.switchMode(AuthScreenMode.SIGN_IN)
                    }
                )
            }
        }
    }

    if (showForgotPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showForgotPasswordDialog = false },
            title = { Text("Reset Password", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your username or email and we will send reset instructions if an account matches.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = forgotPasswordIdentifier,
                        onValueChange = { forgotPasswordIdentifier = it },
                        label = { Text("Username or Email") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forgot_password_identifier_input")
                    )
                    uiState.forgotPasswordStatusMessage?.let { statusMsg ->
                        Text(
                            text = statusMsg,
                            color = if (uiState.forgotPasswordIsError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("forgot_password_status_text")
                        )
                        if (!uiState.forgotPasswordIsError) {
                            Text(
                                text = "Once you reset it, come back here and sign in with your new password.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!uiState.forgotPasswordUsedAlternate) {
                                TextButton(
                                    onClick = {
                                        authViewModel.sendPasswordResetAlternate(forgotPasswordIdentifier)
                                    },
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("forgot_password_send_another_way_button")
                                ) {
                                    Text("Didn't get it? Send another way")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (uiState.forgotPasswordStatusMessage != null && !uiState.forgotPasswordIsError) {
                    Button(
                        onClick = { showForgotPasswordDialog = false },
                        modifier = Modifier.testTag("forgot_password_done_button")
                    ) {
                        Text("Done")
                    }
                } else {
                    Button(
                        onClick = { authViewModel.requestPasswordReset(forgotPasswordIdentifier) },
                        enabled = !uiState.isLoading && uiState.forgotPasswordCooldownSeconds <= 0,
                        modifier = Modifier.testTag("forgot_password_send_button")
                    ) {
                        Text(
                            when {
                                uiState.isLoading -> "Sending..."
                                uiState.forgotPasswordCooldownSeconds > 0 -> "Retry in ${uiState.forgotPasswordCooldownSeconds}s"
                                else -> "Send Reset"
                            }
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotPasswordDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showEmailLinkDialog) {
        co.znxdnd.echotalk.ui.components.EmailLinkSendDialog(
            initialEmail = uiState.identifier.takeIf { it.contains("@") }.orEmpty(),
            isSending = isSendingEmailLink,
            statusMessage = emailLinkStatus,
            errorMessage = emailLinkError,
            onSendLink = { targetEmail ->
                emailLinkStatus = null
                emailLinkError = null
                scope.launch {
                    val res = emailLinkManager.sendSignInLink(targetEmail)
                    res.onSuccess {
                        emailLinkStatus = "Check your inbox and tap the sign-in link on this device."
                    }.onFailure { err ->
                        emailLinkError = err.message ?: "Could not send sign-in link."
                    }
                }
            },
            onDismiss = {
                showEmailLinkDialog = false
                emailLinkStatus = null
                emailLinkError = null
            }
        )
    }

    if (showPhoneAuthDialog) {
        LaunchedEffect(phoneAuthState) {
            val verified = phoneAuthState as? co.znxdnd.echotalk.auth.PhoneAuthState.Verified ?: return@LaunchedEffect
            showPhoneAuthDialog = false
            when (verified.mode) {
                co.znxdnd.echotalk.auth.PhoneAuthMode.SIGN_IN -> {
                    scope.launch {
                        co.znxdnd.echotalk.auth.FirebaseProviderSync
                            .getInstance(context)
                            .syncAuthenticatedProvider(
                                firebaseUid = verified.user.uid,
                                provider = "phone",
                                displayHint = co.znxdnd.echotalk.auth.AuthDiagnostics.maskPhone(verified.user.phoneNumber)
                            )
                    }
                    onAuthSuccess(verified.user.uid)
                }
                co.znxdnd.echotalk.auth.PhoneAuthMode.LINK_ACCOUNT -> {
                    scope.launch {
                        co.znxdnd.echotalk.auth.FirebaseProviderSync
                            .getInstance(context)
                            .syncAuthenticatedProvider(
                                firebaseUid = verified.user.uid,
                                provider = "phone",
                                displayHint = co.znxdnd.echotalk.auth.AuthDiagnostics.maskPhone(verified.user.phoneNumber)
                            )
                    }
                    android.widget.Toast.makeText(
                        context,
                        "Phone number linked to your account.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                co.znxdnd.echotalk.auth.PhoneAuthMode.REAUTHENTICATE -> {
                    android.widget.Toast.makeText(
                        context,
                        "Account verified with phone number.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
            phoneAuthManager.reset()
        }

        co.znxdnd.echotalk.ui.components.PhoneAuthDialog(
            state = phoneAuthState,
            isSignedInForLinkOrReauth = phoneAuthManager.hasCurrentUser(),
            initialMode = co.znxdnd.echotalk.auth.PhoneAuthMode.SIGN_IN,
            onSendCode = { number, mode, isResend ->
                val activity = context.findActivity()
                if (activity == null) {
                    android.widget.Toast.makeText(
                        context,
                        "Unable to open phone verification from this context.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                } else {
                    phoneAuthManager.sendVerificationCode(
                        rawPhoneNumber = number,
                        activity = activity,
                        mode = mode,
                        isResend = isResend
                    )
                }
            },
            onVerifyCode = { code, verificationId, mode ->
                scope.launch {
                    phoneAuthManager.verifyCode(
                        rawSmsCode = code,
                        verificationIdOverride = verificationId,
                        modeOverride = mode
                    )
                }
            },
            onChangeNumber = { phoneAuthManager.changePhoneNumber() },
            onDismiss = {
                showPhoneAuthDialog = false
                phoneAuthManager.reset()
            }
        )
    }
}

@Composable
private fun FirebaseEmailVerificationStep(
    email: String,
    isVerifying: Boolean,
    isResending: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onVerifiedClick: () -> Unit,
    onResendClick: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("email_link_verification_step"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                enabled = !isVerifying && !isResending,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("email_link_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Check your email",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Email,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(30.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "We sent a verification email to $email. Tap the link in that email, then tap I've verified.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .padding(12.dp)
                        .testTag("email_link_status_text")
                )
            }
        } else if (!statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = statusMessage,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .padding(12.dp)
                        .testTag("email_link_status_text")
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = onVerifiedClick,
            enabled = !isVerifying && !isResending,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("email_link_verified_button")
        ) {
            if (isVerifying) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp
                )
            } else {
                Text("I've verified", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onResendClick,
            enabled = !isVerifying && !isResending,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("email_link_resend_button")
        ) {
            if (isResending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text("Resend", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun SignInForm(
    uiState: AuthUiState,
    fieldShape: RoundedCornerShape,
    buttonShape: RoundedCornerShape,
    fieldTextStyle: TextStyle,
    reducedMotion: Boolean,
    onIdentifierChange: (String) -> Unit,
    onIdentifierFocusLost: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordFocusLost: () -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSubmitSignIn: () -> Unit,
    onMoveFocusNext: () -> Unit,
    onForgotPassword: () -> Unit,
    onOpenEmailLinkDialog: () -> Unit = {},
    onOpenPhoneAuthDialog: () -> Unit = {},
    onContinueWithGoogle: () -> Unit,
    onSwitchToCreateAccount: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val identifierBringIntoView = remember { BringIntoViewRequester() }
    val passwordBringIntoView = remember { BringIntoViewRequester() }
    val submitBringIntoView = remember { BringIntoViewRequester() }

    var identifierHadFocus by remember { mutableStateOf(false) }
    var passwordHadFocus by remember { mutableStateOf(false) }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(uiState.passwordShakeNonce) {
        if (uiState.passwordShakeNonce > 0 && !reducedMotion) {
            shakeOffset.snapTo(0f)
            val offsets = listOf(-14f, 14f, -10f, 10f, -5f, 0f)
            for (target in offsets) {
                shakeOffset.animateTo(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessHigh
                    )
                )
            }
        } else {
            shakeOffset.snapTo(0f)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Single "Username or email" field
        OutlinedTextField(
            value = uiState.identifier,
            onValueChange = onIdentifierChange,
            label = { Text("Username or email", fontSize = 15.sp) },
            placeholder = { Text("@username or you@example.com", fontSize = 15.sp) },
            leadingIcon = {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            isError = uiState.identifierError != null,
            supportingText = uiState.identifierError?.let { err ->
                { Text(err, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
            },
            enabled = !uiState.isLoading,
            singleLine = true,
            textStyle = fieldTextStyle,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(onNext = { onMoveFocusNext() }),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .bringIntoViewRequester(identifierBringIntoView)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        identifierHadFocus = true
                        scope.launch { identifierBringIntoView.bringIntoView() }
                    } else if (identifierHadFocus) {
                        onIdentifierFocusLost()
                    }
                }
                .echoAutofill(
                    autofillTypes = listOf(AutofillType.Username, AutofillType.EmailAddress),
                    onFill = onIdentifierChange
                )
                .testTag("auth_identifier_input"),
            shape = fieldShape
        )

        if (!uiState.isGoogleOnlyAccount) {
            Spacer(modifier = Modifier.height(14.dp))

            // Password field with Show/Hide toggle and spring shake on failure
            OutlinedTextField(
                value = uiState.password,
                onValueChange = onPasswordChange,
                label = { Text("Password", fontSize = 15.sp) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = onTogglePasswordVisibility,
                        enabled = !uiState.isLoading,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("auth_password_visibility_toggle")
                    ) {
                        Icon(
                            imageVector = if (uiState.passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (uiState.passwordVisible) "Hide password" else "Show password"
                        )
                    }
                },
                isError = uiState.passwordError != null,
                supportingText = uiState.passwordError?.let { err ->
                    { Text(err, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
                },
                enabled = !uiState.isLoading,
                visualTransformation = if (uiState.passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                textStyle = fieldTextStyle,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        scope.launch { submitBringIntoView.bringIntoView() }
                        onSubmitSignIn()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .graphicsLayer { translationX = shakeOffset.value }
                    .bringIntoViewRequester(passwordBringIntoView)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            passwordHadFocus = true
                            scope.launch { passwordBringIntoView.bringIntoView() }
                        } else if (passwordHadFocus) {
                            onPasswordFocusLost()
                        }
                    }
                    .echoAutofill(
                        autofillTypes = listOf(AutofillType.Password),
                        onFill = onPasswordChange
                    )
                    .testTag("auth_password_input"),
                shape = fieldShape
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onOpenEmailLinkDialog,
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("auth_email_link_button")
                ) {
                    Text(
                        text = "Email link",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
                TextButton(
                    onClick = onForgotPassword,
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("auth_forgot_password_button")
                ) {
                    Text(
                        text = "Forgot password?",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val inCooldown = uiState.cooldownRemainingSeconds > 0
            val signInInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onSubmitSignIn,
                enabled = !uiState.isLoading && !inCooldown,
                interactionSource = signInInteraction,
                shape = buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .bringIntoViewRequester(submitBringIntoView)
                    .pressScale(signInInteraction, enabled = !uiState.isLoading && !inCooldown)
                    .testTag("auth_submit_button")
            ) {
                if (uiState.isLoading && !uiState.isGoogleSignInInProgress) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                } else if (inCooldown) {
                    Text(
                        text = "Try again in ${uiState.cooldownRemainingSeconds}s",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = "Sign in",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                Text(
                    text = "  OR  ",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
        } else {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "This account uses Google Sign-In. Continue below with no password needed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .testTag("auth_google_only_notice")
            )
        }

        val googleInteraction = remember { MutableInteractionSource() }
        FilledTonalButton(
            onClick = onContinueWithGoogle,
            enabled = !uiState.isLoading,
            interactionSource = googleInteraction,
            shape = buttonShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .pressScale(googleInteraction, enabled = !uiState.isLoading)
                .testTag("auth_google_button")
        ) {
            if (uiState.isGoogleSignInInProgress) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.5.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Signing in...",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Icon(
                    Icons.Default.AccountCircle,
                    contentDescription = "Google",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Continue with Google",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val phoneInteraction = remember { MutableInteractionSource() }
        androidx.compose.material3.OutlinedButton(
            onClick = onOpenPhoneAuthDialog,
            enabled = !uiState.isLoading,
            interactionSource = phoneInteraction,
            shape = buttonShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .pressScale(phoneInteraction, enabled = !uiState.isLoading)
                .testTag("auth_phone_button")
        ) {
            Icon(
                Icons.Default.Phone,
                contentDescription = "Phone",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Continue with phone",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        AnimatedVisibility(visible = !uiState.googleErrorMessage.isNullOrBlank()) {
            Text(
                text = uiState.googleErrorMessage.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .testTag("auth_google_error_text")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "New to EchoTalks?",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onSwitchToCreateAccount,
                enabled = !uiState.isLoading,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("auth_create_account_link")
            ) {
                Text(
                    text = "Create account",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun CreateAccountFlow(
    uiState: AuthUiState,
    fieldShape: RoundedCornerShape,
    buttonShape: RoundedCornerShape,
    fieldTextStyle: TextStyle,
    onBack: () -> Unit,
    onEmailChange: (String) -> Unit,
    onEmailFocusLost: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordFocusLost: () -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSubmitStep1: () -> Unit,
    onUsernameChange: (String) -> Unit,
    onUsernameFocusLost: () -> Unit,
    onSelectSuggestion: (String) -> Unit,
    onPhotoPicked: (android.net.Uri?) -> Unit,
    onClearPhoto: () -> Unit,
    onSubmitStep2: (skipPhoto: Boolean) -> Unit,
    onMoveFocusNext: () -> Unit,
    onSwitchToSignIn: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val emailBringIntoView = remember { BringIntoViewRequester() }
    val passBringIntoView = remember { BringIntoViewRequester() }
    val usernameBringIntoView = remember { BringIntoViewRequester() }

    var emailHadFocus by remember { mutableStateOf(false) }
    var passHadFocus by remember { mutableStateOf(false) }
    var usernameHadFocus by remember { mutableStateOf(false) }

    var showAvatarEditor by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        onPhotoPicked(uri)
    }

    if (showAvatarEditor && uiState.selectedPhotoUri != null) {
        co.znxdnd.echotalk.ui.screens.editor.EditorScreenDialog(
            initialUri = uiState.selectedPhotoUri,
            mediaKind = co.znxdnd.echotalk.data.editor.EditorMediaKind.PHOTO,
            purpose = "profile",
            primaryActionLabel = "Use Photo",
            onExportComplete = { renderedPath, _, _ ->
                showAvatarEditor = false
                onPhotoPicked(android.net.Uri.fromFile(java.io.File(renderedPath)))
            },
            onDismiss = { showAvatarEditor = false }
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Top Step Header & Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                enabled = !uiState.isLoading,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("signup_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Step ${uiState.signUpStep} of 3",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { uiState.signUpStep / 3f },
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Spacer(modifier = Modifier.size(48.dp))
        }

        Spacer(modifier = Modifier.height(18.dp))

        AnimatedVisibility(visible = uiState.bannerError != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = uiState.bannerError.orEmpty(),
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        AnimatedContent(
            targetState = uiState.signUpStep,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "CreateAccountSteps"
        ) { step ->
            when (step) {
                1 -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Create your account",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Start with your email and a strong password.",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        OutlinedTextField(
                            value = uiState.signUpEmail,
                            onValueChange = onEmailChange,
                            label = { Text("Email address", fontSize = 15.sp) },
                            placeholder = { Text("you@example.com", fontSize = 15.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            isError = uiState.signUpEmailError != null,
                            supportingText = uiState.signUpEmailError?.let { err ->
                                { Text(err, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
                            },
                            enabled = !uiState.isLoading,
                            singleLine = true,
                            textStyle = fieldTextStyle,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(onNext = { onMoveFocusNext() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .bringIntoViewRequester(emailBringIntoView)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        emailHadFocus = true
                                        scope.launch { emailBringIntoView.bringIntoView() }
                                    } else if (emailHadFocus) {
                                        onEmailFocusLost()
                                    }
                                }
                                .echoAutofill(listOf(AutofillType.EmailAddress), onEmailChange)
                                .testTag("signup_email_input"),
                            shape = fieldShape
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = uiState.signUpPassword,
                            onValueChange = onPasswordChange,
                            label = { Text("Password", fontSize = 15.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = onTogglePasswordVisibility,
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (uiState.signUpPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (uiState.signUpPasswordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            isError = uiState.signUpPasswordError != null,
                            supportingText = uiState.signUpPasswordError?.let { err ->
                                { Text(err, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
                            },
                            enabled = !uiState.isLoading,
                            visualTransformation = if (uiState.signUpPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            textStyle = fieldTextStyle,
                            keyboardOptions = KeyboardOptions(
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSubmitStep1() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .bringIntoViewRequester(passBringIntoView)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        passHadFocus = true
                                        scope.launch { passBringIntoView.bringIntoView() }
                                    } else if (passHadFocus) {
                                        onPasswordFocusLost()
                                    }
                                }
                                .echoAutofill(listOf(AutofillType.NewPassword), onPasswordChange)
                                .testTag("signup_password_input"),
                            shape = fieldShape
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Live 4-segment Password Strength Meter
                        PasswordStrengthMeter(
                            strength = uiState.passwordStrength,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        val step1Interaction = remember { MutableInteractionSource() }
                        val canContinueStep1 = !uiState.isLoading && uiState.emailRetryCooldownSeconds <= 0
                        Button(
                            onClick = onSubmitStep1,
                            enabled = canContinueStep1,
                            interactionSource = step1Interaction,
                            shape = buttonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .pressScale(step1Interaction, enabled = canContinueStep1)
                                .testTag("signup_step1_next_button")
                        ) {
                            when {
                                uiState.isLoading -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp
                                    )
                                }
                                uiState.emailRetryCooldownSeconds > 0 -> {
                                    Text(
                                        text = "Retry in ${uiState.emailRetryCooldownSeconds}s",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                else -> {
                                    Text("Continue", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Already have an account?",
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onSwitchToSignIn,
                                enabled = !uiState.isLoading,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    text = "Sign in",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                else -> {
                    // Step 2: Username + Optional Photo with Skip (then Step 3 hands off to Onboarding)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Pick your handle & photo",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Choose a unique username so friends can find and mention you.",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        // Optional Profile Photo Picker with Skip option
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
                                    .clickable(enabled = !uiState.isLoading) {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (uiState.selectedPhotoUri != null) {
                                    AsyncImage(
                                        model = co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest(
                                            data = uiState.selectedPhotoUri,
                                            width = 96.dp
                                        ),
                                        contentDescription = "Selected profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.AddPhotoAlternate,
                                        contentDescription = "Add profile photo",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Profile photo (optional)",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        enabled = !uiState.isLoading,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(
                                            text = if (uiState.selectedPhotoUri == null) "Choose photo" else "Change",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (uiState.selectedPhotoUri != null) {
                                        TextButton(
                                            onClick = { showAvatarEditor = true },
                                            enabled = !uiState.isLoading,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text("Edit", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        TextButton(
                                            onClick = onClearPhoto,
                                            enabled = !uiState.isLoading,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text("Remove", fontSize = 15.sp)
                                        }
                                    } else {
                                        TextButton(
                                            onClick = { onSubmitStep2(true) },
                                            enabled = !uiState.isLoading,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("signup_skip_photo_button")
                                        ) {
                                            Text("Skip", fontSize = 15.sp)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        OutlinedTextField(
                            value = uiState.signUpUsername,
                            onValueChange = onUsernameChange,
                            label = { Text("Username", fontSize = 15.sp) },
                            placeholder = { Text("alex.echo", fontSize = 15.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.AlternateEmail, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingIcon = {
                                when {
                                    uiState.isCheckingUsername -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                    uiState.isUsernameAvailable == true && uiState.signUpUsernameError == null -> {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Username available",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            isError = uiState.signUpUsernameError != null,
                            supportingText = {
                                val helper = when {
                                    uiState.signUpUsernameError != null -> uiState.signUpUsernameError
                                    uiState.isCheckingUsername -> "Checking availability..."
                                    uiState.isUsernameAvailable == true -> "Username is available"
                                    else -> "3-20 characters: letters, numbers, dots, underscores"
                                }
                                Text(
                                    text = helper.orEmpty(),
                                    fontSize = 13.sp,
                                    color = when {
                                        uiState.signUpUsernameError != null -> MaterialTheme.colorScheme.error
                                        uiState.isUsernameAvailable == true -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            },
                            enabled = !uiState.isLoading,
                            singleLine = true,
                            textStyle = fieldTextStyle,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSubmitStep2(false) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .bringIntoViewRequester(usernameBringIntoView)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        usernameHadFocus = true
                                        scope.launch { usernameBringIntoView.bringIntoView() }
                                    } else if (usernameHadFocus) {
                                        onUsernameFocusLost()
                                    }
                                }
                                .echoAutofill(listOf(AutofillType.NewUsername), onUsernameChange)
                                .testTag("signup_username_input"),
                            shape = fieldShape
                        )

                        if (uiState.usernameSuggestions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Try one of these available handles:",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                uiState.usernameSuggestions.forEach { suggestion ->
                                    AssistChip(
                                        onClick = { onSelectSuggestion(suggestion) },
                                        label = { Text("@$suggestion", fontSize = 14.sp) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        val step2Interaction = remember { MutableInteractionSource() }
                        Button(
                            onClick = { onSubmitStep2(false) },
                            enabled = !uiState.isLoading,
                            interactionSource = step2Interaction,
                            shape = buttonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .pressScale(step2Interaction, enabled = !uiState.isLoading)
                                .testTag("signup_step2_continue_button")
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Text("Continue", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordStrengthMeter(
    strength: co.znxdnd.echotalk.auth.PasswordStrengthResult,
    modifier: Modifier = Modifier
) {
    val activeColor = when (strength.segments) {
        0 -> MaterialTheme.colorScheme.surfaceVariant
        1 -> MaterialTheme.colorScheme.error
        2 -> MaterialTheme.colorScheme.tertiary
        3 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }
    val inactiveTrack = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (index in 1..4) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (index <= strength.segments) activeColor else inactiveTrack)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strength.hint,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (strength.label.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strength.label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = activeColor
                )
            }
        }
    }
}

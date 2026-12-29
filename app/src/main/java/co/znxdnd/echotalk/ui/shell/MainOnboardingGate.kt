package co.znxdnd.echotalk.ui.shell

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.OnboardingManager
import co.znxdnd.echotalk.auth.OnboardingState
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SessionMode
import co.znxdnd.echotalk.ui.screens.AuthScreen
import co.znxdnd.echotalk.ui.screens.OnboardingScreen
import co.znxdnd.echotalk.ui.screens.OnboardingViewModel
import co.znxdnd.echotalk.ui.screens.ProfileSetupScreen
import co.znxdnd.echotalk.ui.screens.RestrictionScreen
import co.znxdnd.echotalk.ui.screens.guide.GuideHubScreen
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

@Composable
fun MainOnboardingGateContent(
    context: Context,
    onboardingState: OnboardingState,
    accountState: String,
    currentUser: User,
    shellState: MainShellUiState,
    repository: EchoTalkRepository,
    onboardingManager: OnboardingManager,
    authManager: AuthManager
) {
    when {
        shellState.showUserGuideScreen -> {
            GuideHubScreen(
                onBack = { shellState.showUserGuideScreen = false },
                onOpenSupport = { shellState.showSupportScreen = true }
            )
        }
        onboardingState is OnboardingState.AuthenticationRequired -> {
            AuthScreen(
                onAuthSuccess = { uid ->
                    val sbUser = SupabaseAuthService.getInstance(context).currentUser.value
                    val fbUser = try { FirebaseAuth.getInstance().currentUser } catch (_: Throwable) { null }
                    val activeManagerUid = authManager.resolveActiveUserId()
                    val resolvedUid = sbUser?.id
                        ?: activeManagerUid?.takeIf { it.isNotBlank() }
                        ?: fbUser?.uid
                        ?: uid
                    val alreadyActivated =
                        resolvedUid.isNotBlank() &&
                            repository.resolveCanonicalAccountId() == resolvedUid &&
                            repository.sessionMode.value == SessionMode.AUTHENTICATED
                    if (!alreadyActivated) {
                        when {
                            sbUser != null -> {
                                repository.activateAuthenticatedSession(
                                    canonicalUid = sbUser.id,
                                    initialUser = User(
                                        id = sbUser.id,
                                        name = sbUser.displayName?.ifBlank { "EchoTalker" } ?: "EchoTalker",
                                        role = "member"
                                    ),
                                    firebaseUid = fbUser?.uid
                                )
                                repository.hydrateFromSupabase()
                            }
                            fbUser != null -> {
                                repository.activateAuthenticatedSession(
                                    canonicalUid = resolvedUid,
                                    initialUser = User(
                                        id = resolvedUid,
                                        name = fbUser.displayName?.ifBlank { "EchoTalker" } ?: "EchoTalker",
                                        role = "member"
                                    ),
                                    firebaseUid = fbUser.uid
                                )
                            }
                            uid.isNotBlank() -> {
                                repository.activateAuthenticatedSession(canonicalUid = uid)
                            }
                        }
                    } else if (sbUser != null) {
                        repository.hydrateFromSupabase()
                    }
                    onboardingManager.evaluateOnboarding(resolvedUid)
                },
                onPreSignInPreviewSuccess = { uid ->
                    if (BuildConfig.DEBUG) {
                        onboardingManager.enterPreSignInPreview(uid)
                    }
                }
            )
        }
        onboardingState is OnboardingState.CheckingAccount ||
        onboardingState is OnboardingState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .echoScreenBackground(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Connecting to EchoTalks...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        accountState in setOf("disabled_under_review", "permanently_blocked") ||
            (accountState == "warned" && shellState.acknowledgedWarningUid != currentUser.id) -> {
            val restrictScope = rememberCoroutineScope()
            RestrictionScreen(
                accountState = accountState,
                onRefreshState = {
                    onboardingManager.refreshAccountState()
                },
                onContinueAfterWarning = {
                    shellState.acknowledgedWarningUid = currentUser.id
                },
                onSignOut = {
                    restrictScope.launch {
                        authManager.signOutSuspend()
                    }
                }
            )
        }
        onboardingState is OnboardingState.ProfileSetup ||
        onboardingState is OnboardingState.NeedsProfileSetup -> {
            val targetUid = when (onboardingState) {
                is OnboardingState.ProfileSetup -> onboardingState.userId
                is OnboardingState.NeedsProfileSetup -> onboardingState.userId
                else -> currentUser.id
            }
            ProfileSetupScreen(
                repository = repository,
                onComplete = {
                    onboardingManager.setLocalProfileCompleted(targetUid, true)
                    onboardingManager.evaluateOnboarding(targetUid)
                }
            )
        }
        onboardingState is OnboardingState.Guide ||
        onboardingState is OnboardingState.InProgress -> {
            val targetUid = when (onboardingState) {
                is OnboardingState.Guide -> onboardingState.userId
                is OnboardingState.InProgress -> onboardingState.userId
                else -> currentUser.id
            }
            val onboardingViewModel: OnboardingViewModel = viewModel()
            OnboardingScreen(
                viewModel = onboardingViewModel,
                onFinish = {
                    onboardingManager.evaluateOnboarding(targetUid)
                }
            )
        }
        onboardingState is OnboardingState.Completing -> {
            val targetUid = onboardingState.userId
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .echoScreenBackground(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Finalizing your setup...",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (BuildConfig.DEBUG) {
                        Spacer(modifier = Modifier.height(20.dp))
                        TextButton(
                            onClick = { onboardingManager.emergencyEnterApp(targetUid) }
                        ) {
                            Text(
                                text = "Taking too long? Enter EchoTalks",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
        onboardingState is OnboardingState.RecoverableError -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .echoScreenBackground(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .padding(16.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Setup Notice",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = onboardingState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { onboardingManager.recoverFromStuckState(onboardingState.userId) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Resume Setup")
                        }
                        if (BuildConfig.DEBUG && onboardingState.canContinueToApp) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onboardingManager.emergencyEnterApp(onboardingState.userId) },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Enter EchoTalks")
                            }
                        }
                    }
                }
            }
        }
    }
}

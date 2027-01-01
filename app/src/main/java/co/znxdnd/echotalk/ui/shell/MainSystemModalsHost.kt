package co.znxdnd.echotalk.ui.shell

import android.Manifest
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.auth.AuthDiagnostics
import co.znxdnd.echotalk.auth.EmailLinkAuthManager
import co.znxdnd.echotalk.auth.EmailLinkMode
import co.znxdnd.echotalk.auth.EmailLinkPromptState
import co.znxdnd.echotalk.auth.FirebaseProviderSync
import co.znxdnd.echotalk.auth.OnboardingManager
import co.znxdnd.echotalk.auth.OnboardingState
import co.znxdnd.echotalk.auth.TourState
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallUiState
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.ui.CompanionStudioDialog
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationPermission
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.OwnerPreviewSession
import co.znxdnd.echotalk.security.AppLockManager
import co.znxdnd.echotalk.ui.components.AppLockScreenOverlay
import co.znxdnd.echotalk.ui.components.CallModalDialog
import co.znxdnd.echotalk.ui.components.EditProfileDialog
import co.znxdnd.echotalk.ui.components.EmailLinkCompleteDialog
import co.znxdnd.echotalk.ui.components.FirstTimeTourOverlay
import co.znxdnd.echotalk.ui.components.FullBleedProfileDialog
import co.znxdnd.echotalk.ui.components.IncomingCallOverlay
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.PermissionRationaleDialog
import co.znxdnd.echotalk.ui.layout.AdaptiveLayoutState
import co.znxdnd.echotalk.ui.screens.experience.QuietRoomScreen
import co.znxdnd.echotalk.ui.screens.vault.VaultCaseScreen
import co.znxdnd.echotalk.ui.screens.vault.VaultQueueScreen
import co.znxdnd.echotalk.ui.screens.vault.VaultViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import io.livekit.android.room.track.VideoTrack

@Composable
fun MainSystemModalsHost(
    context: Context,
    shellState: MainShellUiState,
    repository: EchoTalkRepository,
    notifPermHelper: NotificationPermission,
    companionController: LivingCompanionController,
    callController: CallController,
    appLockManager: AppLockManager,
    onboardingManager: OnboardingManager,
    safetyVaultViewModel: VaultViewModel,
    currentUser: User,
    ownerPreviewSession: OwnerPreviewSession?,
    safetyReviewerRole: String?,
    isRoleGatewayUnlocked: Boolean,
    showNotifRationale: Boolean,
    isAppLocked: Boolean,
    isImmersive: Boolean,
    onboardingState: OnboardingState,
    tourState: TourState,
    callUiState: CallUiState,
    callRemoteTrack: VideoTrack?,
    callLocalTrack: VideoTrack?,
    adaptiveLayout: AdaptiveLayoutState,
    notificationPermLauncher: ActivityResultLauncher<String>,
    coroutineScope: CoroutineScope
) {
    if (showNotifRationale) {
        PermissionRationaleDialog(
            title = stringResource(R.string.permission_notif_title),
            body = stringResource(R.string.permission_notif_body),
            continueTestTag = "notif_rationale_allow_button",
            dismissTestTag = "notif_rationale_not_now_button",
            onContinue = {
                notifPermHelper.recordAskAndDismissRationale()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { notifPermHelper.recordRefusalOnDismiss() }
        )
    }

    if (shellState.showEditProfileDialog) {
        EditProfileDialog(
            currentUser = currentUser,
            repository = repository,
            onDismiss = { shellState.showEditProfileDialog = false }
        )
    }

    shellState.selectedProfileUser?.let { profileUser ->
        FullBleedProfileDialog(
            user = profileUser,
            onStartDM = { user ->
                repository.setActivePartner(user.id)
                shellState.currentTab = NavTab.DMS
            },
            onDismiss = { shellState.selectedProfileUser = null },
            onLaunchGameChallenge = { gameId, oppName ->
                shellState.challengeGameId = gameId
                shellState.challengeOpponent = oppName
                shellState.currentTab = NavTab.ARCADE
            },
            onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true },
            onOpenMoments = { highlightId ->
                shellState.selectedProfileUser = null
                shellState.momentsHighlightedId = highlightId
                shellState.showMomentsOverlay = true
            }
        )
    }

    shellState.activeQuietSession?.let { session ->
        Dialog(
            onDismissRequest = { shellState.activeQuietSession = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            QuietRoomScreen(
                session = session,
                onClose = { shellState.activeQuietSession = null }
            )
        }
    }

    if (shellState.showCompanionStudio) {
        CompanionStudioDialog(
            controller = companionController,
            onDismiss = { shellState.showCompanionStudio = false }
        )
    }

    val canAccessSafetyVault = ownerPreviewSession == null &&
        (!safetyReviewerRole.isNullOrBlank() ||
            currentUser.isOfficialOwner ||
            (isRoleGatewayUnlocked && currentUser.role == "owner"))
    if (shellState.showSafetyVaultScreen && canAccessSafetyVault) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        ) {
            val openCaseId = shellState.activeSafetyCaseId
            if (adaptiveLayout.isTwoPaneSplit) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(0.42f).fillMaxHeight()) {
                        VaultQueueScreen(
                            onOpenCase = { caseId -> shellState.activeSafetyCaseId = caseId },
                            onClose = {
                                shellState.activeSafetyCaseId = null
                                shellState.showSafetyVaultScreen = false
                            },
                            vaultViewModel = safetyVaultViewModel
                        )
                    }
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                    Box(
                        modifier = Modifier.weight(0.58f).fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (openCaseId != null) {
                            VaultCaseScreen(
                                caseId = openCaseId,
                                currentUserId = currentUser.id,
                                onBack = { shellState.activeSafetyCaseId = null },
                                vaultViewModel = safetyVaultViewModel
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp).testTag("vault_split_empty_detail")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Select a flagged case to review",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Audit trail logs every view and action.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else if (openCaseId != null) {
                VaultCaseScreen(
                    caseId = openCaseId,
                    currentUserId = currentUser.id,
                    onBack = { shellState.activeSafetyCaseId = null },
                    vaultViewModel = safetyVaultViewModel
                )
            } else {
                VaultQueueScreen(
                    onOpenCase = { caseId -> shellState.activeSafetyCaseId = caseId },
                    onClose = { shellState.showSafetyVaultScreen = false },
                    vaultViewModel = safetyVaultViewModel
                )
            }
        }
    }

    val incomingInvite = callUiState.incomingInvite
    if (callUiState.isIncomingVisible && incomingInvite != null) {
        IncomingCallOverlay(
            invite = incomingInvite,
            onAccept = { callController.acceptIncomingCall() },
            onReject = { callController.rejectIncomingCall() }
        )
    }

    if (callUiState.isModalVisible) {
        CallModalDialog(
            uiState = callUiState,
            remoteVideoTrack = callRemoteTrack,
            localVideoTrack = callLocalTrack,
            onInitRenderer = { renderer -> callController.initVideoRenderer(renderer) },
            onToggleMute = { callController.toggleMute() },
            onToggleCamera = { callController.toggleCamera() },
            onFlipCamera = { callController.flipCamera() },
            onSelectAudioRoute = { route -> callController.selectAudioRoute(route) },
            onRetryPermission = { callController.retryPendingPermissions() },
            onDismissPermissionRationale = { callController.dismissPermissionRationale() },
            onEndCall = { callController.endCall() },
            onDismissTerminal = { callController.dismissModal() }
        )
    }

    if (isAppLocked &&
        onboardingState is OnboardingState.Completed &&
        !callUiState.isIncomingVisible &&
        !callUiState.isModalVisible
    ) {
        AppLockScreenOverlay(
            appLockManager = appLockManager,
            userName = currentUser.name
        )
    }

    val canShowFirstTimeTour = onboardingState is OnboardingState.Completed &&
        tourState.isVisible &&
        !isImmersive &&
        !isAppLocked &&
        !shellState.hasBlockingOverlay(callUiState.isIncomingVisible, callUiState.isModalVisible) &&
        !shellState.showUserGuideScreen

    if (canShowFirstTimeTour) {
        FirstTimeTourOverlay(
            tourState = tourState,
            tabBounds = shellState.tourTabBounds,
            onNext = { onboardingManager.advanceTourStep() },
            onBack = { onboardingManager.prevTourStep() },
            onSkip = { onboardingManager.skipOrDismissTour() },
            onFinishCelebration = { onboardingManager.skipOrDismissTour() }
        )
    }

    val emailLinkManager = remember { EmailLinkAuthManager.getInstance(context) }
    val emailLinkPrompt by emailLinkManager.promptState.collectAsState()
    val emailLinkBusy by emailLinkManager.isBusy.collectAsState()
    var emailLinkError by remember { mutableStateOf<String?>(null) }

    if (emailLinkPrompt !is EmailLinkPromptState.Idle) {
        EmailLinkCompleteDialog(
            promptState = emailLinkPrompt,
            isBusy = emailLinkBusy,
            errorMessage = emailLinkError,
            onConfirm = { email, link, mode ->
                emailLinkError = null
                coroutineScope.launch {
                    val res = emailLinkManager.completeEmailLinkAction(
                        rawEmail = email,
                        emailLink = link,
                        mode = mode
                    )
                    res.onSuccess { snapshot ->
                        when (mode) {
                            EmailLinkMode.SIGN_IN -> {
                                repository.activateAuthenticatedSession(
                                    canonicalUid = snapshot.uid,
                                    initialUser = User(
                                        id = snapshot.uid,
                                        name = snapshot.email?.substringBefore("@")
                                            ?.takeIf { it.isNotBlank() } ?: "Member",
                                        role = "member"
                                    ),
                                    firebaseUid = snapshot.uid
                                )
                                coroutineScope.launch {
                                    FirebaseProviderSync.getInstance(context)
                                        .syncAuthenticatedProvider(
                                            firebaseUid = snapshot.uid,
                                            provider = "email_link",
                                            displayHint = AuthDiagnostics.maskEmail(snapshot.email)
                                        )
                                }
                                Toast.makeText(context, "Signed in with email link.", Toast.LENGTH_SHORT).show()
                            }
                            EmailLinkMode.LINK_ACCOUNT -> {
                                coroutineScope.launch {
                                    FirebaseProviderSync.getInstance(context)
                                        .syncAuthenticatedProvider(
                                            firebaseUid = snapshot.uid,
                                            provider = "email_link",
                                            displayHint = AuthDiagnostics.maskEmail(snapshot.email)
                                        )
                                }
                                Toast.makeText(context, "Email linked to your account.", Toast.LENGTH_SHORT).show()
                            }
                            EmailLinkMode.REAUTHENTICATE -> {
                                Toast.makeText(context, "Account verified with email link.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }.onFailure { err ->
                        emailLinkError = err.message ?: "Could not verify email link."
                    }
                }
            },
            onDismiss = {
                emailLinkError = null
                emailLinkManager.dismissPrompt()
            }
        )
    }
}

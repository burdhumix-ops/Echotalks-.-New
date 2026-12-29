package co.znxdnd.echotalk.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.OnboardingManager
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.data.model.AdminVaultEntry
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.PasscodeDialog
import co.znxdnd.echotalk.ui.components.QuickExploreActions
import co.znxdnd.echotalk.ui.components.QuickExploreSheet
import co.znxdnd.echotalk.ui.components.SecretVaultDialog
import co.znxdnd.echotalk.ui.components.SoundscapeDialog
import co.znxdnd.echotalk.ui.components.SoundscapePlayer
import co.znxdnd.echotalk.ui.screens.RestrictionScreen
import co.znxdnd.echotalk.ui.screens.SettingsScreen
import co.znxdnd.echotalk.ui.screens.collections.CollectionDetailScreen
import co.znxdnd.echotalk.ui.screens.collections.CollectionsScreen
import co.znxdnd.echotalk.ui.screens.communities.CommunitiesScreen
import co.znxdnd.echotalk.ui.screens.drafts.DraftsScreen
import co.znxdnd.echotalk.ui.screens.forums.ForumScreen
import co.znxdnd.echotalk.ui.screens.languages.LanguagePartnersScreen
import co.znxdnd.echotalk.ui.screens.languages.LanguageSettingsScreen
import co.znxdnd.echotalk.ui.screens.letters.LettersInboxScreen
import co.znxdnd.echotalk.ui.screens.moments.MomentsScreen
import co.znxdnd.echotalk.ui.screens.notifications.NotificationCenterScreen
import co.znxdnd.echotalk.ui.screens.notifications.NotificationSettingsScreen
import co.znxdnd.echotalk.ui.screens.privacy.PrivacyDataScreen
import co.znxdnd.echotalk.ui.screens.safety.SafetyCenterScreen
import co.znxdnd.echotalk.ui.screens.search.SearchScreen
import co.znxdnd.echotalk.ui.screens.support.SupportScreen
import co.znxdnd.echotalk.ui.screens.verification.BlueTickVerificationScreen
import co.znxdnd.echotalk.ui.screens.verification.VerificationReviewScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun MainFeatureOverlaysHost(
    shellState: MainShellUiState,
    repository: EchoTalkRepository,
    soundscapePlayer: SoundscapePlayer,
    notificationRepo: NotificationRepository,
    callController: CallController,
    onboardingManager: OnboardingManager,
    authManager: AuthManager,
    currentUser: User,
    users: List<User>,
    vaultEntries: List<AdminVaultEntry>,
    isRoleGatewayUnlocked: Boolean,
    accountState: String,
    onHandleNotificationTarget: (NotificationRow) -> Unit,
    coroutineScope: CoroutineScope
) {
    if (BuildConfig.DEBUG && shellState.showPasscodeDialog) {
        PasscodeDialog(
            onDismiss = { shellState.showPasscodeDialog = false },
            onRoleGranted = { _ -> },
            repository = repository,
            isCurrentlyUnlocked = isRoleGatewayUnlocked,
            serverRole = currentUser.role
        )
    }

    if (shellState.showVaultDialog && isRoleGatewayUnlocked && (currentUser.role == "owner" || currentUser.role == "admin")) {
        SecretVaultDialog(
            vaultEntries = vaultEntries,
            onDeleteEntry = { id -> repository.deleteVaultEntry(id) },
            onClearAll = { repository.clearVault() },
            onDismiss = { shellState.showVaultDialog = false }
        )
    }

    if (shellState.showQuickExploreSheet) {
        QuickExploreSheet(
            actions = QuickExploreActions(
                onOpenCommunities = { shellState.showCommunitiesOverlay = true },
                onOpenForums = { shellState.showForumsOverlay = true },
                onOpenMoments = { shellState.showMomentsOverlay = true },
                onOpenLetters = { shellState.showLettersOverlay = true },
                onOpenCollections = { shellState.showCollectionsOverlay = true },
                onOpenLanguagePartners = { shellState.showLanguagePartnersOverlay = true },
                onOpenDrafts = { shellState.showDraftsOverlay = true },
                onOpenSoundscapes = { shellState.showSoundscapeDialog = true },
                onOpenCompanionStudio = { shellState.showCompanionStudio = true },
                onOpenLanguageSettings = { shellState.showLanguageSettingsOverlay = true },
                onOpenUserGuide = { shellState.showUserGuideScreen = true },
                onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true },
                onOpenPrivacyData = { shellState.showPrivacyDataScreen = true },
                onOpenSupport = { shellState.showSupportScreen = true }
            ),
            onDismiss = { shellState.showQuickExploreSheet = false }
        )
    }

    if (shellState.showSoundscapeDialog) {
        SoundscapeDialog(
            player = soundscapePlayer,
            onDismiss = { shellState.showSoundscapeDialog = false }
        )
    }

    if (shellState.showSettingsDialog) {
        CompositionLocalProvider(LocalFloatingBottomBarClearance provides 0.dp) {
            SettingsScreen(
                repository = repository,
                onTriggerBackdoor = { shellState.openDebugBackdoorIfEnabled() },
                onOpenVault = { shellState.showVaultDialog = true },
                onOpenSafetyVault = { shellState.showSafetyVaultScreen = true },
                onDismiss = {
                    shellState.showSettingsDialog = false
                    shellState.settingsInitialCategory = null
                },
                onOpenEditProfile = { shellState.showEditProfileDialog = true },
                onReplayOnboarding = {
                    onboardingManager.replayOnboarding(currentUser.id)
                },
                onOpenUserGuide = { shellState.showUserGuideScreen = true },
                onOpenBlueTickVerification = { shellState.showBlueTickVerification = true },
                onOpenVerificationReview = { shellState.showVerificationReview = true },
                onOpenNotificationSettings = { shellState.showNotificationSettings = true },
                onOpenCollections = { shellState.showCollectionsOverlay = true },
                onOpenLanguages = { shellState.showLanguageSettingsOverlay = true },
                onOpenDrafts = { shellState.showDraftsOverlay = true },
                onOpenSupport = { shellState.showSupportScreen = true },
                onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true },
                onOpenPrivacyData = { shellState.showPrivacyDataScreen = true },
                requestDeleteAccountKey = shellState.settingsDeleteRequestKey,
                initialCategory = shellState.settingsInitialCategory
            )
        }
    }

    if (shellState.showNotificationCenter) {
        NotificationCenterScreen(
            onBack = { shellState.showNotificationCenter = false },
            onOpenTarget = onHandleNotificationTarget,
            onOpenSettings = { shellState.showNotificationSettings = true },
            onAcceptRequest = { row ->
                val act = (row.actorId?.takeIf { it.isNotBlank() } ?: row.targetId).orEmpty()
                if (act.isNotBlank()) {
                    repository.acceptRequestSuspend(act)
                } else {
                    Result.failure(IllegalStateException("Invalid friend request."))
                }
            },
            onDeclineRequest = { row ->
                val act = (row.actorId?.takeIf { it.isNotBlank() } ?: row.targetId).orEmpty()
                if (act.isNotBlank()) {
                    repository.declineRequestSuspend(act)
                } else {
                    Result.failure(IllegalStateException("Invalid friend request."))
                }
            },
            onCallBack = { row ->
                val act = (row.actorId?.takeIf { it.isNotBlank() } ?: row.targetId).orEmpty()
                if (act.isNotBlank()) {
                    val partnerUser = users.firstOrNull { it.id == act } ?: User(
                        id = act,
                        name = row.actorName?.takeIf { it.isNotBlank() } ?: "EchoTalk Member"
                    )
                    callController.startOutgoingCall(partnerUser, CallType.AUDIO)
                }
            },
            onDismissCall = { row ->
                coroutineScope.launch { notificationRepo.markRead(row.id) }
            }
        )
    }

    if (shellState.showNotificationSettings) {
        NotificationSettingsScreen(onBack = { shellState.showNotificationSettings = false })
    }
    if (shellState.showBlueTickVerification) {
        BlueTickVerificationScreen(onBack = { shellState.showBlueTickVerification = false })
    }
    if (shellState.showVerificationReview) {
        VerificationReviewScreen(onBack = { shellState.showVerificationReview = false })
    }
    if (shellState.showForumsOverlay) {
        ForumScreen(
            currentUserId = currentUser.id,
            initialTopicId = shellState.forumInitialTopicId,
            onBack = {
                shellState.showForumsOverlay = false
                shellState.forumInitialTopicId = null
            },
            onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true }
        )
    }
    if (shellState.showLettersOverlay) {
        LettersInboxScreen(
            currentUserId = currentUser.id,
            friends = users.filter { it.isFriend },
            initialPartnerId = shellState.letterInitialPartnerId,
            onBack = {
                shellState.showLettersOverlay = false
                shellState.letterInitialPartnerId = null
            },
            onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true }
        )
    }
    if (shellState.showCommunitiesOverlay) {
        CommunitiesScreen(
            currentUserId = currentUser.id,
            initialCommunityId = shellState.communityInitialId,
            onBack = {
                shellState.showCommunitiesOverlay = false
                shellState.communityInitialId = null
            },
            onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true }
        )
    }
    if (shellState.showMomentsOverlay) {
        MomentsScreen(
            onBack = {
                shellState.showMomentsOverlay = false
                shellState.momentsHighlightedId = null
            },
            highlightedMomentId = shellState.momentsHighlightedId,
            onNavigateToSafetyCenter = { shellState.showSafetyCenterScreen = true },
            aidenOverlayVisible = false
        )
    }
    if (shellState.showCollectionsOverlay) {
        val activeCollection = shellState.selectedCollection
        if (activeCollection != null) {
            CollectionDetailScreen(
                collection = activeCollection,
                onBack = { shellState.selectedCollection = null },
                onOpenItem = { item ->
                    shellState.selectedCollection = null
                    shellState.showCollectionsOverlay = false
                    when (item.kind) {
                        "profile" -> {
                            shellState.selectedProfileUser = users.firstOrNull { it.id == item.refId }
                                ?: User(id = item.refId, name = item.title.ifBlank { "Member" })
                        }
                        "forum_topic" -> {
                            shellState.forumInitialTopicId = item.refId
                            shellState.showForumsOverlay = true
                        }
                        "community" -> {
                            shellState.communityInitialId = item.refId
                            shellState.showCommunitiesOverlay = true
                        }
                        "event" -> shellState.showCommunitiesOverlay = true
                        "letter" -> {
                            shellState.letterInitialPartnerId = item.refId
                            shellState.showLettersOverlay = true
                        }
                        "moment" -> {
                            shellState.momentsHighlightedId = item.refId
                            shellState.showMomentsOverlay = true
                        }
                        "room" -> {
                            repository.setActivePartner(null)
                            repository.setActiveRoom(item.refId)
                            shellState.currentTab = NavTab.ROOMS
                        }
                    }
                }
            )
        } else {
            CollectionsScreen(
                onBack = { shellState.showCollectionsOverlay = false },
                onOpenCollection = { shellState.selectedCollection = it }
            )
        }
    }
    if (shellState.showLanguageSettingsOverlay) {
        LanguageSettingsScreen(
            onBack = { shellState.showLanguageSettingsOverlay = false },
            onOpenPartners = {
                shellState.showLanguageSettingsOverlay = false
                shellState.showLanguagePartnersOverlay = true
            }
        )
    }
    if (shellState.showLanguagePartnersOverlay) {
        LanguagePartnersScreen(
            onBack = { shellState.showLanguagePartnersOverlay = false },
            onMessagePartner = { partner ->
                repository.setActiveRoom(null)
                repository.setActivePartner(partner.userId)
                shellState.currentTab = NavTab.DMS
                shellState.showLanguagePartnersOverlay = false
            },
            onOpenLanguageSettings = {
                shellState.showLanguagePartnersOverlay = false
                shellState.showLanguageSettingsOverlay = true
            }
        )
    }
    if (shellState.showDraftsOverlay) {
        DraftsScreen(onBack = { shellState.showDraftsOverlay = false })
    }
    if (shellState.showSearchOverlay) {
        SearchScreen(
            onDismiss = { shellState.showSearchOverlay = false },
            onOpenResult = { result ->
                shellState.showSearchOverlay = false
                when (result.kind) {
                    "person" -> {
                        shellState.selectedProfileUser = users.firstOrNull { it.id == result.ref }
                            ?: User(id = result.ref, name = result.title.ifBlank { "Member" })
                    }
                    "topic" -> {
                        shellState.forumInitialTopicId = result.ref
                        shellState.showForumsOverlay = true
                    }
                    "community" -> {
                        shellState.communityInitialId = result.ref
                        shellState.showCommunitiesOverlay = true
                    }
                    "room" -> {
                        repository.setActivePartner(null)
                        repository.setActiveRoom(result.ref)
                        shellState.currentTab = NavTab.ROOMS
                    }
                    "game", "arcade" -> {
                        if (result.ref == "soundscapes") {
                            shellState.showSoundscapeDialog = true
                        } else {
                            shellState.currentTab = NavTab.ARCADE
                        }
                    }
                    "moment" -> {
                        shellState.momentsHighlightedId = result.ref
                        shellState.showMomentsOverlay = true
                    }
                }
            }
        )
    }
    if (shellState.showSupportScreen) {
        SupportScreen(
            onBack = { shellState.showSupportScreen = false },
            onOpenGuideHub = {
                shellState.showSupportScreen = false
                shellState.showUserGuideScreen = true
            }
        )
    }
    if (shellState.showPrivacyDataScreen) {
        PrivacyDataScreen(
            userId = currentUser.id,
            displayName = currentUser.name,
            avatarUrl = currentUser.avatarUrl,
            onBack = { shellState.showPrivacyDataScreen = false },
            onRequestDeleteAccount = {
                shellState.showPrivacyDataScreen = false
                shellState.settingsDeleteRequestKey += 1
                shellState.showSettingsDialog = true
            }
        )
    }
    if (shellState.showSafetyCenterScreen) {
        SafetyCenterScreen(
            onBack = { shellState.showSafetyCenterScreen = false },
            onOpenAppeal = { restriction ->
                shellState.restrictionAppealAccountState = restriction.accountState.ifBlank {
                    accountState.ifBlank { "warned" }
                }
                shellState.showRestrictionAppeal = true
            }
        )
    }
    if (shellState.showRestrictionAppeal) {
        RestrictionScreen(
            accountState = shellState.restrictionAppealAccountState,
            onRefreshState = {
                onboardingManager.refreshAccountState()
                shellState.showRestrictionAppeal = false
            },
            onContinueAfterWarning = { shellState.showRestrictionAppeal = false },
            onSignOut = { coroutineScope.launch { authManager.signOutSuspend() } }
        )
    }
}

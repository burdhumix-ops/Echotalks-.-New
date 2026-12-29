package co.znxdnd.echotalk.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.calling.CallController
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.core.navigation.DeepLinkDestination
import co.znxdnd.echotalk.core.navigation.NotificationDeepLinkRouter
import co.znxdnd.echotalk.data.collections.CollectionSummary
import co.znxdnd.echotalk.data.experience.QuietRoomSession
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.personalization.PersonalizationConfig
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.NavTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Stable
class MainShellUiState(
    currentTabState: androidx.compose.runtime.MutableState<NavTab>
) {
    var currentTab by currentTabState
    var appliedLaunchSettingsTab by mutableStateOf(false)

    var showSettingsDialog by mutableStateOf(false)
    var settingsInitialCategory by mutableStateOf<String?>(null)
    var showSoundscapeDialog by mutableStateOf(false)
    var showVaultDialog by mutableStateOf(false)
    var showSafetyVaultScreen by mutableStateOf(false)
    var activeSafetyCaseId by mutableStateOf<String?>(null)
    var showPasscodeDialog by mutableStateOf(false)
    var showEditProfileDialog by mutableStateOf(false)
    var showCompanionStudio by mutableStateOf(false)
    var selectedProfileUser by mutableStateOf<User?>(null)
    var showNotificationCenter by mutableStateOf(false)
    var showNotificationSettings by mutableStateOf(false)
    var showBlueTickVerification by mutableStateOf(false)
    var showVerificationReview by mutableStateOf(false)
    var showForumsOverlay by mutableStateOf(false)
    var forumInitialTopicId by mutableStateOf<String?>(null)
    var showLettersOverlay by mutableStateOf(false)
    var letterInitialPartnerId by mutableStateOf<String?>(null)
    var showCommunitiesOverlay by mutableStateOf(false)
    var communityInitialId by mutableStateOf<String?>(null)
    var showSearchOverlay by mutableStateOf(false)
    var showMomentsOverlay by mutableStateOf(false)
    var momentsHighlightedId by mutableStateOf<String?>(null)
    var showCollectionsOverlay by mutableStateOf(false)
    var selectedCollection by mutableStateOf<CollectionSummary?>(null)
    var showLanguageSettingsOverlay by mutableStateOf(false)
    var showLanguagePartnersOverlay by mutableStateOf(false)
    var showDraftsOverlay by mutableStateOf(false)
    var showSupportScreen by mutableStateOf(false)
    var showSafetyCenterScreen by mutableStateOf(false)
    var showRestrictionAppeal by mutableStateOf(false)
    var restrictionAppealAccountState by mutableStateOf("warned")
    var showPrivacyDataScreen by mutableStateOf(false)
    var showQuickExploreSheet by mutableStateOf(false)
    var settingsDeleteRequestKey by mutableIntStateOf(0)

    var challengeGameId by mutableStateOf<String?>(null)
    var challengeOpponent by mutableStateOf<String?>(null)
    var acknowledgedWarningUid by mutableStateOf<String?>(null)
    var showUserGuideScreen by mutableStateOf(false)
    val tourTabBounds = mutableStateMapOf<NavTab, Rect>()

    var openedTimeCapsuleCount by mutableIntStateOf(0)
    var pendingQuietInvite by mutableStateOf<QuietRoomSession?>(null)
    var activeQuietSession by mutableStateOf<QuietRoomSession?>(null)

    val hasRootOverlay: Boolean
        get() = showUserGuideScreen ||
            showCompanionStudio ||
            selectedProfileUser != null ||
            showEditProfileDialog ||
            showSoundscapeDialog ||
            showSafetyVaultScreen ||
            showVaultDialog ||
            showPasscodeDialog ||
            showNotificationCenter ||
            showNotificationSettings ||
            showBlueTickVerification ||
            showVerificationReview ||
            showForumsOverlay ||
            showLettersOverlay ||
            showCommunitiesOverlay ||
            showSearchOverlay ||
            showMomentsOverlay ||
            showCollectionsOverlay ||
            showLanguageSettingsOverlay ||
            showLanguagePartnersOverlay ||
            showDraftsOverlay ||
            showSupportScreen ||
            showSafetyCenterScreen ||
            showRestrictionAppeal ||
            showPrivacyDataScreen ||
            showQuickExploreSheet

    fun hasBlockingOverlay(isCallIncoming: Boolean, isCallModal: Boolean): Boolean =
        showSettingsDialog ||
            showSoundscapeDialog ||
            showSafetyVaultScreen ||
            showVaultDialog ||
            showPasscodeDialog ||
            showEditProfileDialog ||
            showCompanionStudio ||
            showNotificationCenter ||
            showNotificationSettings ||
            showBlueTickVerification ||
            showVerificationReview ||
            showForumsOverlay ||
            showLettersOverlay ||
            showCommunitiesOverlay ||
            showSearchOverlay ||
            showMomentsOverlay ||
            showCollectionsOverlay ||
            showLanguageSettingsOverlay ||
            showLanguagePartnersOverlay ||
            showDraftsOverlay ||
            showSupportScreen ||
            showSafetyCenterScreen ||
            showRestrictionAppeal ||
            showPrivacyDataScreen ||
            showQuickExploreSheet ||
            selectedProfileUser != null ||
            isCallIncoming ||
            isCallModal

    fun resetOnSignOut() {
        currentTab = NavTab.DISCOVER
        showSettingsDialog = false
        showSoundscapeDialog = false
        showVaultDialog = false
        showSafetyVaultScreen = false
        activeSafetyCaseId = null
        showPasscodeDialog = false
        showEditProfileDialog = false
        showCompanionStudio = false
        selectedProfileUser = null
        challengeGameId = null
        challengeOpponent = null
        showUserGuideScreen = false
        acknowledgedWarningUid = null
        showNotificationCenter = false
        showNotificationSettings = false
        showBlueTickVerification = false
        showVerificationReview = false
        showForumsOverlay = false
        showLettersOverlay = false
        showCommunitiesOverlay = false
        showSearchOverlay = false
        showMomentsOverlay = false
        momentsHighlightedId = null
        showCollectionsOverlay = false
        selectedCollection = null
        showLanguageSettingsOverlay = false
        showLanguagePartnersOverlay = false
        showDraftsOverlay = false
        showSupportScreen = false
        showSafetyCenterScreen = false
        showRestrictionAppeal = false
        showPrivacyDataScreen = false
    }

    fun handleBack(isImmersive: Boolean) {
        when {
            showQuickExploreSheet -> showQuickExploreSheet = false
            showRestrictionAppeal -> showRestrictionAppeal = false
            showSafetyCenterScreen -> showSafetyCenterScreen = false
            showPrivacyDataScreen -> showPrivacyDataScreen = false
            showSupportScreen -> showSupportScreen = false
            showDraftsOverlay -> showDraftsOverlay = false
            showLanguagePartnersOverlay -> showLanguagePartnersOverlay = false
            showLanguageSettingsOverlay -> showLanguageSettingsOverlay = false
            selectedCollection != null -> selectedCollection = null
            showCollectionsOverlay -> showCollectionsOverlay = false
            showMomentsOverlay -> {
                showMomentsOverlay = false
                momentsHighlightedId = null
            }
            showSearchOverlay -> showSearchOverlay = false
            showNotificationSettings -> showNotificationSettings = false
            showNotificationCenter -> showNotificationCenter = false
            showBlueTickVerification -> showBlueTickVerification = false
            showVerificationReview -> showVerificationReview = false
            showForumsOverlay -> {
                showForumsOverlay = false
                forumInitialTopicId = null
            }
            showLettersOverlay -> {
                showLettersOverlay = false
                letterInitialPartnerId = null
            }
            showCommunitiesOverlay -> {
                showCommunitiesOverlay = false
                communityInitialId = null
            }
            activeSafetyCaseId != null -> activeSafetyCaseId = null
            showSafetyVaultScreen -> showSafetyVaultScreen = false
            showUserGuideScreen -> showUserGuideScreen = false
            showCompanionStudio -> showCompanionStudio = false
            selectedProfileUser != null -> selectedProfileUser = null
            showEditProfileDialog -> showEditProfileDialog = false
            showSoundscapeDialog -> showSoundscapeDialog = false
            showVaultDialog -> showVaultDialog = false
            showPasscodeDialog -> showPasscodeDialog = false
            !isImmersive && !showSettingsDialog && currentTab != NavTab.DISCOVER -> {
                currentTab = NavTab.DISCOVER
                challengeGameId = null
            }
        }
    }
}

@Composable
fun rememberMainShellUiState(
    openSettingsOnLaunch: Boolean,
    personalizationConfig: PersonalizationConfig
): MainShellUiState {
    val initialTab = remember(openSettingsOnLaunch, personalizationConfig) {
        if (openSettingsOnLaunch) {
            NavTab.SETTINGS
        } else if (personalizationConfig.personalizationEnabled) {
            NavTab.entries.find { it.id == personalizationConfig.lastSelectedTabId } ?: NavTab.DISCOVER
        } else {
            NavTab.DISCOVER
        }
    }
    val saver = remember {
        Saver<NavTab, String>(
            save = { it.name },
            restore = { savedName ->
                NavTab.entries.find { it.name == savedName } ?: NavTab.DISCOVER
            }
        )
    }
    val savedTabState = rememberSaveable(stateSaver = saver) { mutableStateOf(initialTab) }
    return remember { MainShellUiState(savedTabState) }
}

fun handleShellNotificationTarget(
    row: NotificationRow,
    shellState: MainShellUiState,
    repository: EchoTalkRepository,
    notificationRepo: NotificationRepository,
    callController: CallController,
    users: List<User>,
    coroutineScope: CoroutineScope
) {
    coroutineScope.launch {
        notificationRepo.markRead(row.id)
    }
    when (val dest = NotificationDeepLinkRouter.fromNotificationRow(row)) {
        is DeepLinkDestination.DirectMessage -> {
            repository.setActiveRoom(null)
            repository.setActivePartner(dest.partnerId)
            shellState.currentTab = NavTab.DMS
            shellState.showNotificationCenter = false
        }
        is DeepLinkDestination.FriendRequest -> {
            repository.setActiveRoom(null)
            if (!dest.userId.isNullOrBlank()) {
                repository.setActivePartner(dest.userId)
            } else {
                repository.setActivePartner(null)
            }
            shellState.currentTab = NavTab.DMS
            shellState.showNotificationCenter = false
        }
        is DeepLinkDestination.LiveRoom -> {
            repository.setActivePartner(null)
            repository.setActiveRoom(dest.roomId)
            shellState.currentTab = NavTab.ROOMS
            shellState.showNotificationCenter = false
        }
        is DeepLinkDestination.UserProfile -> {
            shellState.selectedProfileUser = users.firstOrNull { it.id == dest.userId }
                ?: User(id = dest.userId, name = row.actorName?.takeIf { it.isNotBlank() } ?: "Member")
            shellState.showNotificationCenter = false
        }
        is DeepLinkDestination.IncomingOrActiveCall -> {
            val callerId = dest.callerId.orEmpty()
            if (callerId.isNotBlank()) {
                val partnerUser = users.firstOrNull { it.id == callerId } ?: User(
                    id = callerId,
                    name = dest.callerName?.takeIf { it.isNotBlank() } ?: "EchoTalk Member"
                )
                callController.startOutgoingCall(partnerUser, CallType.AUDIO)
            }
            shellState.showNotificationCenter = false
        }
        DeepLinkDestination.Verification -> {
            shellState.showBlueTickVerification = true
            shellState.showNotificationCenter = false
        }
        is DeepLinkDestination.ForumTopic -> {
            shellState.forumInitialTopicId = dest.topicId
            shellState.showForumsOverlay = true
            shellState.showNotificationCenter = false
        }
        is DeepLinkDestination.Letters -> {
            shellState.letterInitialPartnerId = dest.partnerId
            shellState.showLettersOverlay = true
            shellState.showNotificationCenter = false
        }
        is DeepLinkDestination.Community -> {
            shellState.communityInitialId = dest.communityId
            shellState.showCommunitiesOverlay = true
            shellState.showNotificationCenter = false
        }
        else -> {
            shellState.showNotificationCenter = false
        }
    }
}

fun MainShellUiState.openDebugBackdoorIfEnabled() {
    if (BuildConfig.DEBUG) showPasscodeDialog = true
}

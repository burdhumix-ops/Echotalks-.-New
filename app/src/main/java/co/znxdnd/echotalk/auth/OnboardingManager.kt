package co.znxdnd.echotalk.auth

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SessionMode
import co.znxdnd.echotalk.di.DatabaseModule
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicBoolean

/**
 * OnboardingStep defines the 7 sequential stages of the EchoTalk onboarding experience.
 */
enum class OnboardingStep(val stepIndex: Int, val title: String) {
    WELCOME(0, "Welcome to EchoTalks"),
    USERNAME(1, "Choose Username"),
    PROFILE_PICTURE(2, "Profile Picture"),
    BASIC_PROFILE(3, "Personal Details"),
    PRIVACY_DISCOVERABILITY(4, "Privacy & Discovery"),
    INTRO_DISCOVER_DMS(5, "Explore EchoTalks"),
    COMPLETED(6, "All Set!");

    companion object {
        fun fromIndex(index: Int): OnboardingStep {
            return entries.find { it.stepIndex == index } ?: WELCOME
        }
    }
}

/**
 * Deterministic Onboarding State Machine with explicit operational states.
 */
sealed class OnboardingState {
    object CheckingAccount : OnboardingState()
    object AuthenticationRequired : OnboardingState()
    data class ProfileSetup(val userId: String) : OnboardingState()
    data class Guide(val currentStep: OnboardingStep, val userId: String) : OnboardingState()
    data class Completing(val userId: String) : OnboardingState()
    data class Completed(val userId: String) : OnboardingState()
    data class RecoverableError(
        val message: String,
        val userId: String,
        val lastValidState: OnboardingState,
        val canContinueToApp: Boolean = true
    ) : OnboardingState()

    // Backward-compatibility aliases for existing callers
    data class InProgress(val currentStep: OnboardingStep, val userId: String) : OnboardingState()
    data class NeedsProfileSetup(val userId: String) : OnboardingState()
    object Idle : OnboardingState()
    object Loading : OnboardingState()
}

data class TourState(
    val isVisible: Boolean = false,
    val userId: String = "",
    val stepIndex: Int = 0,
    val showCelebration: Boolean = false
)

/**
 * OnboardingManager: Coordinates first-time user detection, persistent onboarding progress,
 * first-time product tour state, and profile readiness using Supabase Free backend and local fast preferences.
 */
class OnboardingManager private constructor(private val context: Context) {

    companion object {
        private const val TAG = "OnboardingManager"
        private const val PREFS_NAME = "echotalk_onboarding_prefs"
        private const val KEY_PROFILE_DONE_PREFIX = "profile_done_"
        private const val KEY_GUIDE_DONE_PREFIX = "guide_done_"
        private const val KEY_LAST_STEP_PREFIX = "last_step_"
        private const val KEY_RECOVERY_ATTEMPTS = "recovery_attempts_"
        private const val KEY_TOUR_DONE_PREFIX = "tour_done_"
        private const val KEY_TOUR_PENDING_PREFIX = "tour_pending_"
        private const val KEY_TOUR_STEP_PREFIX = "tour_step_"
        const val TOUR_TOTAL_STEPS = 5
        const val NEW_ACCOUNT_ONBOARDING_WINDOW_MS = 10L * 60L * 1000L

        fun isNewAccountForOnboarding(
            createdAtMillis: Long?,
            onboardingCompleted: Boolean,
            nowMillis: Long = System.currentTimeMillis()
        ): Boolean {
            if (onboardingCompleted) return false
            if (createdAtMillis == null || createdAtMillis <= 0L) return false
            val elapsedMs = nowMillis - createdAtMillis
            return elapsedMs >= -60_000L && elapsedMs <= NEW_ACCOUNT_ONBOARDING_WINDOW_MS
        }

        @Volatile
        private var instance: OnboardingManager? = null

        fun getInstance(context: Context): OnboardingManager {
            return instance ?: synchronized(this) {
                instance ?: OnboardingManager(context.applicationContext).also { instance = it }
            }
        }

        fun resetForTesting() {
            synchronized(this) {
                instance?.evaluateJob?.cancel()
                instance?.evaluateJob = null
                instance?.scope?.coroutineContext?.get(Job)?.cancelChildren()
                instance?.isCompletingGuard?.set(false)
                instance = null
            }
        }
    }

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(
        SupervisorJob() + ResilienceGuardian.safeScopeExceptionHandler(TAG)
    )
    private val isCompletingGuard = AtomicBoolean(false)
    private var evaluateJob: Job? = null

    private val _state = MutableStateFlow<OnboardingState>(OnboardingState.CheckingAccount)
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    private val _currentStep = MutableStateFlow(OnboardingStep.WELCOME)
    val currentStep: StateFlow<OnboardingStep> = _currentStep.asStateFlow()

    private val _tourState = MutableStateFlow(TourState())
    val tourState: StateFlow<TourState> = _tourState.asStateFlow()

    private val _accountState = MutableStateFlow("active")
    val accountState: StateFlow<String> = _accountState.asStateFlow()

    suspend fun refreshAccountState(): String {
        if (!SupabaseConfig.isConfigured || "robolectric".equals(android.os.Build.FINGERPRINT, ignoreCase = true)) {
            _accountState.value = "active"
            return "active"
        }
        val state = runCatching {
            SupabaseSocialRepository.getInstance().checkMyAccountState().getOrDefault("active")
        }.getOrDefault("active")
        _accountState.value = state
        return state
    }

    fun resetToAuthenticationRequired() {
        evaluateJob?.cancel()
        evaluateJob = null
        isCompletingGuard.set(false)
        _currentStep.value = OnboardingStep.WELCOME
        _tourState.value = TourState()
        _accountState.value = "active"
        _state.value = OnboardingState.AuthenticationRequired
    }

    /**
     * Inspects current authentication state and evaluates onboarding status deterministically.
     */
    fun evaluateOnboarding(userId: String? = null) {
        val repo = EchoTalkRepository.getInstance()
        if (BuildConfig.DEBUG &&
            repo.isPreSignInPreviewSession.value &&
            repo.sessionMode.value == SessionMode.DEBUG_DEMO_PREVIEW
        ) {
            _state.value = OnboardingState.Completed(repo.currentUser.value.id)
            return
        }
        val authManager = AuthManager.getInstance(context)
        val degradedUid = if (authManager.isDegradedReconnecting.value) {
            authManager.resolveActiveUserId()
        } else null
        val explicitNonPlaceholderUid = userId?.takeIf {
            !authManager.isSyntheticOrPlaceholderUid(it)
        }
        val syncTargetUid = explicitNonPlaceholderUid
            ?: SupabaseAuthService.getInstance(context).getCurrentUserIdOrNull()
                ?.takeIf { !authManager.isSyntheticOrPlaceholderUid(it) }
            ?: degradedUid

        val isRobolectric = "robolectric".equals(android.os.Build.FINGERPRINT, ignoreCase = true) && SupabaseClientProvider.httpEngineFactoryForTesting == null
        if ((!SupabaseConfig.isConfigured || isRobolectric) && syncTargetUid.isNullOrBlank()) {
            evaluateJob?.cancel()
            _state.value = OnboardingState.AuthenticationRequired
            return
        }

        evaluateJob?.cancel()
        evaluateJob = scope.launch(AppDispatchers.io) {
            _state.value = OnboardingState.CheckingAccount

            val restoredSupaUser = if (SupabaseConfig.isConfigured && !isRobolectric) {
                SupabaseAuthService.getInstance(context).restoreSession()
            } else null

            val targetUid = explicitNonPlaceholderUid
                ?: restoredSupaUser?.id
                ?: SupabaseAuthService.getInstance(context).getCurrentUserIdOrNull()
                ?: degradedUid

            if (targetUid.isNullOrBlank()) {
                _accountState.value = "active"
                _state.value = OnboardingState.AuthenticationRequired
                return@launch
            }
            runCatching {
                SessionIsolationCoordinator.prepareForAccountSession(context, targetUid)
            }
            if (restoredSupaUser != null) {
                ResilienceGuardian.resetSchemaCircuitBreaker()
            }
            refreshAccountState()

            // 1. Check local fast-path state
            val localProfileDone = prefs.getBoolean(KEY_PROFILE_DONE_PREFIX + targetUid, false)
            val localGuideDone = prefs.getBoolean(KEY_GUIDE_DONE_PREFIX + targetUid, false)
            val savedStepIndex = prefs.getInt(KEY_LAST_STEP_PREFIX + targetUid, 0)

            if (localProfileDone && localGuideDone) {
                syncTourStateForCompletedUser(targetUid)
                _state.value = OnboardingState.Completed(targetUid)
                return@launch
            }

            // 2. Check Supabase profile and creation timestamp for returning vs new account gating
            var cloudProfileDone = false
            var cloudGuideDone = false
            var cloudCreatedAtMillis: Long? = null
            var hasRemoteProfile = false
            val activeSupaId = restoredSupaUser?.id ?: SupabaseAuthService.getInstance(context).getCurrentUserIdOrNull()
            if (SupabaseConfig.isConfigured && activeSupaId != null) {
                try {
                    val profile = SupabaseSocialRepository.getInstance().fetchCurrentProfile().getOrNull()
                    if (profile != null) {
                        hasRemoteProfile = true
                        cloudProfileDone = profile.profileCompleted
                        cloudGuideDone = profile.onboardingCompleted
                        cloudCreatedAtMillis = profile.createdAt
                        EchoTalkRepository.getInstance().setAuthoritativeCurrentUser(profile)
                        val isNewAccount = isNewAccountForOnboarding(
                            createdAtMillis = profile.createdAt,
                            onboardingCompleted = profile.onboardingCompleted
                        )
                        if (cloudGuideDone || !isNewAccount) {
                            setLocalProfileCompleted(targetUid, true)
                            setLocalGuideCompleted(targetUid, true)
                            syncTourStateForCompletedUser(targetUid)
                            _state.value = OnboardingState.Completed(targetUid)
                            return@launch
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.w(TAG, "Supabase onboarding fetch warning: ${e.message}")
                }
            } else if (!isRobolectric) {
                // Legacy Firestore fallback if present
                try {
                    val firestore = DatabaseModule.getInstanceOrNull()
                    if (firestore != null) {
                        val userDoc = firestore.collection("users").document(targetUid).get().await()
                        if (userDoc != null && userDoc.exists()) {
                            hasRemoteProfile = true
                            cloudProfileDone = userDoc.getBoolean("profileCompleted") ?: false
                            cloudGuideDone = userDoc.getBoolean("onboardingCompleted") ?: false
                            cloudCreatedAtMillis = userDoc.getLong("createdAt")
                            if (cloudGuideDone || (cloudCreatedAtMillis != null && !isNewAccountForOnboarding(cloudCreatedAtMillis, false))) {
                                setLocalProfileCompleted(targetUid, true)
                                setLocalGuideCompleted(targetUid, true)
                                syncTourStateForCompletedUser(targetUid)
                                _state.value = OnboardingState.Completed(targetUid)
                                return@launch
                            }
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Onboarding profile fetch warning: ${t.message}")
                }
            }

            if (!hasRemoteProfile) {
                val fallbackCreatedAt = EchoTalkRepository.getInstance().currentUser.value
                    .takeIf { it.id == targetUid }?.createdAt
                val isKnownNewAccount = fallbackCreatedAt != null &&
                    isNewAccountForOnboarding(fallbackCreatedAt, localGuideDone)
                if (!isKnownNewAccount) {
                    setLocalProfileCompleted(targetUid, true)
                    setLocalGuideCompleted(targetUid, true)
                    syncTourStateForCompletedUser(targetUid)
                    _state.value = OnboardingState.Completed(targetUid)
                    return@launch
                }
            }

            // 3. Resolve deterministic onboarding step for genuinely new accounts
            val isProfileComplete = localProfileDone || cloudProfileDone
            if (!isProfileComplete) {
                _state.value = OnboardingState.ProfileSetup(targetUid)
            } else {
                val step = OnboardingStep.fromIndex(savedStepIndex)
                _currentStep.value = step
                _state.value = OnboardingState.Guide(step, targetUid)
            }
        }
    }

    fun saveProgress(userId: String, step: OnboardingStep) {
        _currentStep.value = step
        prefs.edit().putInt(KEY_LAST_STEP_PREFIX + userId, step.stepIndex).apply()
        _state.value = OnboardingState.Guide(step, userId)
    }

    suspend fun completeStepAndAdvance(userId: String, current: OnboardingStep) {
        val nextIndex = current.stepIndex + 1
        if (nextIndex >= OnboardingStep.COMPLETED.stepIndex) {
            completeOnboarding(userId)
        } else {
            val nextStep = OnboardingStep.fromIndex(nextIndex)
            saveProgress(userId, nextStep)
        }
    }

    /**
     * Completion Watchdog: Enforces bounded timeout (7s), persists profile completion to Supabase,
     * and guards against duplicate execution or infinite spinners.
     */
    suspend fun completeOnboarding(
        userId: String,
        additionalData: Map<String, Any> = emptyMap()
    ): Result<Unit> = withContext(AppDispatchers.io) {
        if (!isCompletingGuard.compareAndSet(false, true)) {
            Log.w(TAG, "Completion already in progress. Suppressing duplicate call.")
            return@withContext Result.success(Unit)
        }

        _state.value = OnboardingState.Completing(userId)

        try {
            val completionResult = withTimeoutOrNull(7000L) {
                setLocalProfileCompleted(userId, true)
                setLocalGuideCompleted(userId, true)

                val supaUid = if (SupabaseConfig.isConfigured) {
                    SupabaseAuthService.getInstance(context).getCurrentUserIdOrNull()
                } else null
                if (supaUid != null) {
                    val repo = EchoTalkRepository.getInstance()
                    val user = repo.currentUser.value.copy(
                        id = supaUid,
                        profileCompleted = true,
                        onboardingCompleted = true
                    )
                    SupabaseSocialRepository.getInstance().upsertProfile(user, repo.settings.value)
                    SupabaseSocialRepository.getInstance().syncPreferences(repo.settings.value)
                }
                true
            }

            if (completionResult == true) {
                if (prefs.getBoolean(KEY_TOUR_DONE_PREFIX + userId, false).not()) {
                    startTourForUser(userId)
                }
                _state.value = OnboardingState.Completed(userId)
                Result.success(Unit)
            } else {
                Log.w(TAG, "Completion watchdog timeout triggered. Applying safe fallback.")
                if (isProfileCompleted(userId)) {
                    if (prefs.getBoolean(KEY_TOUR_DONE_PREFIX + userId, false).not()) {
                        startTourForUser(userId)
                    }
                    _state.value = OnboardingState.Completed(userId)
                    Result.success(Unit)
                } else {
                    _state.value = OnboardingState.RecoverableError(
                        message = "Account setup took longer than expected.",
                        userId = userId,
                        lastValidState = OnboardingState.ProfileSetup(userId),
                        canContinueToApp = BuildConfig.DEBUG
                    )
                    Result.failure(java.util.concurrent.TimeoutException("Completion timed out"))
                }
            }
        } finally {
            isCompletingGuard.set(false)
        }
    }

    /**
     * Emergency exit from the guide directly into the main application (DEBUG builds only).
     */
    fun emergencyEnterApp(userId: String) {
        if (!BuildConfig.DEBUG) {
            Log.w(TAG, "emergencyEnterApp blocked in non-debug build.")
            return
        }
        setLocalProfileCompleted(userId, true)
        setLocalGuideCompleted(userId, true)
        _state.value = OnboardingState.Completed(userId)
        Log.i(TAG, "Emergency enter app triggered")
    }

    /**
     * Direct local preview entry available exclusively in DEBUG builds.
     * Bypasses login and onboarding cleanly in memory with zero cloud DB writes.
     */
    fun enterPreSignInPreview(userId: String = "u-debug-preview") {
        val repo = EchoTalkRepository.getInstance()
        if (BuildConfig.DEBUG && repo.isPreSignInPreviewSession.value) {
            _state.value = OnboardingState.Completed(userId)
        } else {
            _state.value = OnboardingState.AuthenticationRequired
        }
    }

    /**
     * Automatic stuck-state recovery on launch or foreground return.
     */
    fun recoverFromStuckState(userId: String) {
        val attempts = prefs.getInt(KEY_RECOVERY_ATTEMPTS + userId, 0)
        prefs.edit().putInt(KEY_RECOVERY_ATTEMPTS + userId, attempts + 1).apply()

        if (attempts > 3 && BuildConfig.DEBUG) {
            Log.w(TAG, "Multiple stuck-state recoveries detected in DEBUG build. Applying emergency unlock.")
            emergencyEnterApp(userId)
            return
        }

        val hasProfile = isProfileCompleted(userId)
        if (hasProfile) {
            syncTourStateForCompletedUser(userId)
            _state.value = OnboardingState.Completed(userId)
        } else {
            _state.value = OnboardingState.ProfileSetup(userId)
        }
    }

    fun replayOnboarding(userId: String) {
        setLocalGuideCompleted(userId, false)
        prefs.edit()
            .putInt(KEY_LAST_STEP_PREFIX + userId, 0)
            .putBoolean(KEY_TOUR_DONE_PREFIX + userId, false)
            .putBoolean(KEY_TOUR_PENDING_PREFIX + userId, true)
            .putInt(KEY_TOUR_STEP_PREFIX + userId, 0)
            .apply()
        _tourState.value = TourState()
        _currentStep.value = OnboardingStep.WELCOME
        _state.value = OnboardingState.Guide(OnboardingStep.WELCOME, userId)
    }

    fun openProfilePreferencesSetup(userId: String) {
        if (userId.isBlank()) return
        _state.value = OnboardingState.ProfileSetup(userId)
    }

    fun syncTourStateForCompletedUser(userId: String) {
        if (userId.isBlank()) return
        val pending = prefs.getBoolean(KEY_TOUR_PENDING_PREFIX + userId, false)
        val done = prefs.getBoolean(KEY_TOUR_DONE_PREFIX + userId, false)
        if (pending && !done) {
            val savedStep = prefs.getInt(KEY_TOUR_STEP_PREFIX + userId, 0)
                .coerceIn(0, TOUR_TOTAL_STEPS - 1)
            _tourState.value = TourState(
                isVisible = true,
                userId = userId,
                stepIndex = savedStep,
                showCelebration = false
            )
        }
    }

    fun startTourForUser(userId: String) {
        if (userId.isBlank()) return
        prefs.edit()
            .putBoolean(KEY_TOUR_PENDING_PREFIX + userId, true)
            .putBoolean(KEY_TOUR_DONE_PREFIX + userId, false)
            .putInt(KEY_TOUR_STEP_PREFIX + userId, 0)
            .apply()
        _tourState.value = TourState(
            isVisible = true,
            userId = userId,
            stepIndex = 0,
            showCelebration = false
        )
    }

    fun advanceTourStep() {
        val current = _tourState.value
        if (!current.isVisible || current.showCelebration) return
        val nextStep = current.stepIndex + 1
        if (nextStep < TOUR_TOTAL_STEPS) {
            if (current.userId.isNotBlank()) {
                prefs.edit().putInt(KEY_TOUR_STEP_PREFIX + current.userId, nextStep).apply()
            }
            _tourState.value = current.copy(stepIndex = nextStep)
        } else {
            if (current.userId.isNotBlank()) {
                prefs.edit()
                    .putBoolean(KEY_TOUR_DONE_PREFIX + current.userId, true)
                    .putBoolean(KEY_TOUR_PENDING_PREFIX + current.userId, false)
                    .putInt(KEY_TOUR_STEP_PREFIX + current.userId, 0)
                    .apply()
            }
            _tourState.value = current.copy(showCelebration = true)
        }
    }

    fun prevTourStep() {
        val current = _tourState.value
        if (!current.isVisible || current.showCelebration) return
        val prev = (current.stepIndex - 1).coerceAtLeast(0)
        if (current.userId.isNotBlank()) {
            prefs.edit().putInt(KEY_TOUR_STEP_PREFIX + current.userId, prev).apply()
        }
        _tourState.value = current.copy(stepIndex = prev)
    }

    fun skipOrDismissTour() {
        val current = _tourState.value
        if (current.userId.isNotBlank()) {
            prefs.edit()
                .putBoolean(KEY_TOUR_DONE_PREFIX + current.userId, true)
                .putBoolean(KEY_TOUR_PENDING_PREFIX + current.userId, false)
                .putInt(KEY_TOUR_STEP_PREFIX + current.userId, 0)
                .apply()
        }
        _tourState.value = TourState()
    }

    fun isTourDoneForUser(userId: String): Boolean =
        prefs.getBoolean(KEY_TOUR_DONE_PREFIX + userId, false)

    fun isTourPendingForUser(userId: String): Boolean =
        prefs.getBoolean(KEY_TOUR_PENDING_PREFIX + userId, false)

    fun setLocalProfileCompleted(userId: String, completed: Boolean) {
        prefs.edit().putBoolean(KEY_PROFILE_DONE_PREFIX + userId, completed).apply()
    }

    fun setLocalGuideCompleted(userId: String, completed: Boolean) {
        prefs.edit().putBoolean(KEY_GUIDE_DONE_PREFIX + userId, completed).apply()
    }

    fun isProfileCompleted(userId: String): Boolean {
        return prefs.getBoolean(KEY_PROFILE_DONE_PREFIX + userId, false)
    }

    fun isGuideCompleted(userId: String): Boolean {
        return prefs.getBoolean(KEY_GUIDE_DONE_PREFIX + userId, false)
    }

    fun setLocalOnboardingCompleted(userId: String, completed: Boolean) {
        setLocalProfileCompleted(userId, completed)
        setLocalGuideCompleted(userId, completed)
    }

    fun isLocalOnboardingCompleted(userId: String): Boolean {
        return isProfileCompleted(userId) && isGuideCompleted(userId)
    }

    fun clearAllForAccountDeletion() {
        prefs.edit().clear().apply()
        _tourState.value = TourState()
        resetToAuthenticationRequired()
    }
}

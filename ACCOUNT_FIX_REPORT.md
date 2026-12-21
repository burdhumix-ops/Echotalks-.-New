# Account, Session, Sign-In, Sign-Out & Onboarding Fix Report

## 1. File & Local Store Inventory

### A. Files Inspected & Scoped for Changes
- `app/src/main/java/co/znxdnd/echotalk/auth/FirebaseAuthManager.kt` — Auth orchestrator, Google Sign-In, session restore, password changes, sign-out & deletion cleanup.
- `app/src/main/java/co/znxdnd/echotalk/auth/AuthValidation.kt` — `AuthConstants`, `PasswordStrengthEvaluator`, `UsernameValidator`, `AuthCooldownCalculator`.
- `app/src/main/java/co/znxdnd/echotalk/auth/OnboardingManager.kt` — Onboarding gate, replay state, local completion cache & tour tracking.
- `app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseAuthService.kt` — Supabase Auth SDK wrapper (email, username, OTP, Google ID token, password updates, error mapping).
- `app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseSocialRepository.kt` — Profile fetch/upsert, friendships, blocks, avatar upload to `profile-images`, realtime channels.
- `app/src/main/java/co/znxdnd/echotalk/data/repository/EchoTalkRepository.kt` — Session activation/teardown, Room messages & queue, crew/friends state, requests accept/decline, settings sync.
- `app/src/main/java/co/znxdnd/echotalk/data/discover/DiscoverRepository.kt` — Daily discover deck fetch & session reset.
- `app/src/main/java/co/znxdnd/echotalk/data/notifications/NotificationRepository.kt` & `NotificationLocalSettings.kt` — Notification feed, unread counts, category snoozes & realtime teardown.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/AuthScreen.kt` & `AuthViewModel.kt` — Sign-in, 3-step sign-up, Google Sign-In trigger, inline validation & loading state.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt` & `ui/components/TopBar.kt` — Main Settings entry, direct Sign Out card/dialog, error resilience.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/ChangePasswordDialog.kt` — Password policy messaging & dialog updates.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/ProfileSetupScreen.kt`, `OnboardingScreen.kt`, `OnboardingViewModel.kt`, `ui/components/EditProfileDialog.kt` — Profile completion, avatar upload handling, and `onboarding_completed` persistence.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/DiscoverScreen.kt`, `DMsScreen.kt`, `ProfileScreen.kt`, `NotificationCenterScreen.kt`, `MainActivity.kt` — Loading/Error+Retry/Empty UI states and non-optimistic request handling.
- Local user-state stores refactored for `userId` isolation / full logout clear: `PersonalizationManager.kt`, `SavedExperiencesRepository.kt`, `ExperienceStore.kt`, `ExperienceSettingsRepository.kt`, `LanguageRepository.kt`, `ChatAppearanceStore.kt`, `SearchRepository.kt`, `ScheduledMessageStore.kt`, `QuickRepliesStore.kt`, `ThemeScheduleStore.kt`, `NotificationPreferenceRepository.kt`, `StoriesRepository.kt`, `AppLockManager.kt`, `SyncManager.kt`, `LivingCompanionController.kt`, `BehaviourContext.kt`, `PlayBehaviourSystem.kt`, `PresenceRepository.kt`, `MusicPlaybackManager.kt`, `SettingsDataStore.kt`, `OfflineQueueManager.kt`.

### B. Local Stores, Databases & Caches Inventory

| Store / Cache | Storage Type | Data Stored | Keyed by `userId`? | Action Taken |
| --- | --- | --- | --- | --- |
| `AppRoomDatabase` (`echotalk_room.db`) | Room SQLite | DMs, room messages (`chat_messages`), offline write queue (`pending_queue`), story archive | **Yes** (`ownerAccountId`) | Audited & verified per-UID delete + stale-owner row purge on session switch |
| `SettingsDataStore` (`echotalk_settings`) | DataStore | Device theme, chat wallpaper/text size, `blocked_users`, `dm_safety_note_dismissed_ids`, notification/privacy/milestone toggles | **No** (mixed device + user) | Cleared user-scoped keys (`blocked_users`, privacy, dismissed safety IDs, milestones) on logout/switch; preserved device theme |
| `ChatAppearanceStore` (`echotalk_chat_appearance`) | DataStore | Per-partner bubble theme & wallpaper JSON | **No** | Cleared on logout & account switch + reset in-memory flow |
| `SearchRepository` (`echotalk_recent_searches`) | DataStore | Recent search queries JSON | **No** | Cleared on logout & account switch |
| `ScheduledMessageStore` (`echotalk_scheduled_messages`) | DataStore + WorkManager | Scheduled DMs JSON + queued workers | **No** | Cleared DataStore + cancelled scheduled workers on logout/switch |
| `QuickRepliesStore` (`echotalk_quick_replies`) | DataStore | Custom quick reply presets JSON | **No** | Cleared on logout & account switch |
| `LanguageRepository` (`echotalk_languages`) | DataStore + memory | Selected speaking/learning languages + candidates | **No** | Cleared DataStore & in-memory StateFlows on logout/switch |
| `ThemeScheduleStore` (`echotalk_theme_schedule`) | DataStore | Scheduled theme windows & manual suppression date | **No** | Reset user suppression/schedule on logout/switch |
| `OnboardingManager` (`echotalk_onboarding_prefs`) | SharedPreferences | Profile/guide/tour/step flags, recovery state | **Mostly** (keyed prefixes) | Reset in-memory state/flows & stopped active evaluation on logout/switch |
| `PersonalizationManager` (`echotalk_personalization_prefs`) | SharedPreferences + memory | DM drafts, discover filters/queries, interests, custom themes, bubble presets | **No** | Cleared all user drafts, interests, discover state, custom themes, and `_config` StateFlow on logout/switch |
| `ExperienceStore` & `PersonalizationRepository` (`echotalk_experience_prefs`) | SharedPreferences + memory | Interests, profile question answers, cooldowns, recent targets | **No** | Cleared prefs & reset StateFlow on logout/switch without syncing stale state |
| `ExperienceSettingsRepository` (`echotalk_little_things_prefs`) | SharedPreferences + memory | Optional calm feature toggles | **No** | Cleared prefs & reset in-memory toggles on logout/switch |
| `SavedExperiencesRepository` (`echotalk_saved_moments_prefs`) | SharedPreferences + memory | Saved message moments & personal notes JSON | **No** | Invoked `clearAllMoments()` on logout/switch |
| `NotificationPreferenceRepository` (`echotalk_notification_prefs`) | SharedPreferences + memory | Quiet hours & notification mute preferences | **No** | Cleared prefs & reset `_quietHours` flow on logout/switch |
| `NotificationLocalSettings` (`echotalk_notification_local_settings`) | SharedPreferences + memory | Per-category toggles & snoozed conversations | **No** | Cleared prefs & reset in-memory flows on logout/switch |
| `NotificationRepository` & `NotificationRealtime` | Singleton StateFlows + Realtime | Notification list, unread count, mute expiry, WebSocket channel | **No** | Unsubscribed realtime + called `clearSessionState()` on logout/switch |
| `StoriesRepository`, `StoryCleanup`, `StoryUploader` | SharedPreferences + memory | Story groups cache, cleanup tracker, pending upload queue | **No** | Cleared queues/trackers & reset `_storyGroups` / `_state` on logout/switch |
| `DriveService` (`drive_settings`) | SharedPreferences + OAuth | Drive backup connected flag & consent state | **No** | Cleared token, flags, & disconnected Drive state on logout/switch |
| `AppLockManager` (`echotalk_applock_prefs`) | SharedPreferences + memory | Privacy PIN hash/salt, lock-on-background flag, lockout counter | **No** | Reset/cleared PIN state on logout/account switch |
| `SyncManager` (`echotalk_sync_prefs`) | SharedPreferences + memory | Last sync timestamp & sync state flow | **No** | Reset timestamp prefs & `_syncState` on logout/switch |
| `LivingCompanionController`, `BehaviourContext`, `PlayBehaviourSystem` | SharedPreferences + in-memory memory system | Short-term/spatial/experience companion memory, emotion, personality, play count | **No** | Cleared all companion memory systems, prefs, and reloaded fresh defaults on logout/switch |
| `DiscoverRepository` & `PresenceRepository` | Singleton memory + SharedPreferences | Cached daily discover deck (`cachedDeck`), online presence map | **No** | Cleared cached deck and `_myPresence`/`_presenceMap` on logout/switch |
| `MusicPlaybackManager` & `CallController` | Runtime singletons | Active ExoPlayer audio, Listen Together room state, active/incoming calls | **No** | Stopped audio/playback, released player session state, ended calls on logout/switch |
| `SessionOwnerStore` (`echotalk_session_owner`) *(new)* | SharedPreferences | Persisted `active_owner_uid` for cold-start mismatch wipe | **Single-owner tracker** | Added to detect cross-account session changes on app start before UI renders |

---

## 2. Root Causes & Fixes

- **Goal A (One Account Per Session & Full Wipe):**
  - *Root Cause:* User-owned stores (drafts, recents, personalization, notification preferences, music playback, companion memory, stories, presence, discover deck, app lock, Drive session) were shared or unkeyed, and `FirebaseAuthManager` / `OnboardingManager` did not reliably detect cross-account switches on warm or cold launches.
  - *Fix:* Added `SessionOwnerStore` and `SessionIsolationCoordinator` (`prepareForAccountSession`, `wipePreviousAccountStateSuspend`, `clearSyncUserStores`), wired into sign-in, session restoration, onboarding evaluation, and full logout. Switching to or signing out of an account clears all Room owner rows, DataStores, SharedPreferences, realtime channels, music playback, drafts, notifications, and companion memory.
- **Goal B (Settings & Sign Out Always Available):**
  - *Root Cause:* `SettingsScreen` called `discoverRepo.appSettings()` directly without exception protection, Sign Out was nested inside the Account sub-page and risked getting stuck if logout cleanup threw before `onDismiss()`, and TopBar Settings lacked a dedicated test tag.
  - *Fix:* Added `top_bar_settings_button` tag on `TopBar`, guarded `discoverRepo.appSettings()` with `runCatching`, added a direct visible `Sign Out` card on the main Settings page (`settings_main_sign_out_button`) alongside `settings_account_sign_out_button`, and wrapped `confirm_logout_button` in `try { runCatching { performFullLogout(...) } } finally { ... onDismiss() }`.
- **Goal C (Sign-Up Unstuck & Honest Password Errors):**
  - *Root Cause:* `signUpAccountStep1` could fabricate `"user_${hashCode()}"` fallback IDs or mask server `weak_password` rules, while `AuthViewModel` could leave `isLoading = true` or retain stale `SavedStateHandle` step state after OTP verification or completion.
  - *Fix:* Added `PasswordRuleErrorMapper.mapServerWeakPasswordError(...)` so `SupabaseAuthService` and `FirebaseAuthManager` surface exact server character-class and length rules; removed synthetic UID fallbacks; wrapped loading transitions in `try/finally`; added `onEmailVerificationComplete(...)` and clean `SavedStateHandle` reset in `AuthViewModel`.
- **Goal D (Unified Google Sign-In on Supabase):**
  - *Root Cause:* `FirebaseAuthManager` contained a hardcoded fallback Google web client ID and allowed Firebase-only or synthetic `"google-..."` UID fallback if Supabase ID token exchange failed.
  - *Fix:* Removed hardcoded client ID fallback (`resolveServerClientId` requires valid `default_web_client_id` resource) and enforced Supabase `signInWithGoogleIdToken` as the sole non-Robolectric backend account path; removed synthetic UID fallbacks in `AuthViewModel` and `AuthScreen`.
- **Goal E (New-Account Onboarding Gate):**
  - *Root Cause:* Returning accounts whose local onboarding SharedPreferences were cleared or incomplete were routed back through `ProfileSetup` / `Guide`.
  - *Fix:* Added `OnboardingManager.isNewAccountForOnboarding(createdAtMillis, onboardingCompleted, nowMillis)` requiring `!onboardingCompleted` and account age within 10 minutes (`NEW_ACCOUNT_ONBOARDING_WINDOW_MS`). Returning or unknown-age accounts route straight to `OnboardingState.Completed` and mark local completion flags; `ProfileSetupScreen` persists `onboardingCompleted = true` and `profileCompleted = true`.
- **Goal F (Profile Photo Overwrite & Failure Safety):**
  - *Root Cause:* Avatar uploads used unique timestamped object paths (preventing clean overwrite) and upload failures could leave partial/cleared UI state or spinner lock.
  - *Fix:* Updated `SupabaseSocialRepository.uploadCompressedProfileImage` so `folderTag == "avatar"` overwrites `"$uid/avatar.${compressed.extension}"` with `upsert = true` and cache-busting `?v=...` URLs; updated `ProfileSetupScreen` and `EditProfileDialog` to keep the previous photo, clear loading in `try/finally`, and show explicit error messages on failure.
- **Goal G (Discover Error & Retry):**
  - *Root Cause:* `DiscoverRepository.getDeck()` masked errors by falling back to `cachedDeck`, and `DiscoverScreen` ignored `.onFailure`, displaying empty-filter or caught-up copy.
  - *Fix:* Removed stale `cachedDeck` fallback in `getDeck()` and added `deckError` state + an explicit Error & Retry card (`discover_error_retry_button`) in `DiscoverScreen`.
- **Goal H (Server-Confirmed Friend Requests, Notifications & Inbox States):**
  - *Root Cause:* `acceptRequestSuspend`, `declineRequest`, and `NotificationRepository.markRead`/`archive` mutated local state optimistically (and enqueued friendship writes offline) before server confirmation, while `DMsScreen` showed `"No pending message requests"` on crew fetch failures.
  - *Fix:* Updated `SupabaseSocialRepository.respondToFriendship` to validate existing pending rows (blocking self-accept and fabricated rows) and verify persisted status; updated `EchoTalkRepository` with `CrewLoadState` (`IDLE`, `LOADING`, `LOADED`, `ERROR`), `refreshCrewSuspend`/`refreshCrew`, and server-confirmed `acceptRequestSuspend`/`declineRequestSuspend`; updated `NotificationRepository`, `NotificationCenterScreen`, `MainActivity`, and `DMsScreen` to await server confirmation and show Loading or Error+Retry (`dm_crew_error_retry_button`) states.

## 3. Password & Google Sign-In Policy Alignment
- **Password Policy:** Client minimum length (`AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH = 8`) aligns with backend 8-character policy; strong 8+ character passwords pass client validation cleanly. Any stricter server `weak_password` rules (uppercase, lowercase, digit, symbol, or higher length) are parsed directly from the server error by `PasswordRuleErrorMapper` and shown verbatim as actionable guidance.
- **Google Sign-In:** `res/values/strings.xml` supplies `default_web_client_id` for `GetSignInWithGoogleOption` via Jetpack `CredentialManager`. Only real Google ID tokens exchanged with `SupabaseAuthService.signInWithGoogleIdToken` establish an authenticated session (no synthetic IDs, no hardcoded client ID, no unlinked Firebase-only session fallback).

## 4. Verification Summary (Static Code Inspection Only)
Builds and tests were not executed per workspace rules. Verified all modified production files and 5 new JVM unit/Robolectric test files by reading the source:
- Checked package declarations, imports, Composable signatures, suspend/non-suspend call sites, and `testTag` identifiers across `MainActivity`, `SettingsScreen`, `AuthViewModel`, `AuthScreen`, `DiscoverScreen`, `DMsScreen`, `NotificationCenterScreen`, `ProfileSetupScreen`, and `EditProfileDialog`.
- Verified all 5 test files compile structurally against current repository/manager APIs, use zero `Thread.sleep`, remain under 300 lines each, and isolate singleton state via `RobolectricTestCleanup`.

## 5. Changed Files & Tests
- **Auth & Session Isolation:** `app/src/main/java/co/znxdnd/echotalk/auth/SessionIsolationCoordinator.kt` *(new)*, `FirebaseAuthManager.kt`, `AuthValidation.kt`, `OnboardingManager.kt`, `ui/screens/AuthViewModel.kt`, `ui/screens/AuthScreen.kt`, `ui/screens/ProfileSetupScreen.kt`
- **Remote & Repositories:** `data/remote/SupabaseAuthService.kt`, `data/remote/SupabaseSocialRepository.kt`, `data/repository/EchoTalkRepository.kt`, `data/discover/DiscoverRepository.kt`, `data/notifications/NotificationRepository.kt`, `data/notifications/NotificationLocalSettings.kt`, `data/local/SettingsDataStore.kt`, `data/personalization/PersonalizationManager.kt`, `data/experience/ExperienceStore.kt`, `data/experience/ExperienceSettingsRepository.kt`, `data/chat/ChatAppearanceStore.kt`, `data/languages/LanguageRepository.kt`, `data/quickreplies/QuickRepliesStore.kt`, `data/scheduling/ScheduledMessageStore.kt`, `data/theme/ThemeScheduleStore.kt`, `data/stories/StoryUploader.kt`, `data/repository/StoriesRepository.kt`, `data/presence/PresenceRepository.kt`, `data/local/SyncManager.kt`, `fcm/NotificationPreferenceRepository.kt`, `security/AppLockManager.kt`, `media/MusicPlaybackManager.kt`, `companion/controller/LivingCompanionController.kt`
- **UI Screens & Components:** `MainActivity.kt`, `ui/components/TopBar.kt`, `ui/components/EditProfileDialog.kt`, `ui/screens/SettingsScreen.kt`, `ui/screens/DiscoverScreen.kt`, `ui/screens/DMsScreen.kt`, `ui/screens/notifications/NotificationCenterScreen.kt`
- **JVM Tests (Offline, Zero `Thread.sleep`):** `app/src/test/java/co/znxdnd/echotalk/SessionIsolationTest.kt`, `PasswordRuleTest.kt`, `SignOutTest.kt`, `OnboardingGateTest.kt`, `FriendStateTest.kt`


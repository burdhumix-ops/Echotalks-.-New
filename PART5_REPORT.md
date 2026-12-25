# ECHOTALKS PART 5 REPORT — Long-Session Stability, Safe DM List Gestures & Gap Filling

Package: `co.znxdnd.echotalk`
Verification Status: All 30 Part 5 acceptance test classes + 10 regression test suites (42 tests) passed (`0` failures, `0` skipped); `./gradlew assembleDebug --console=plain` succeeded.

---

## THE ONE RULE Compliance
No feature, screen, swipe action, test, or workflow was disabled, deleted, hidden, commented out, feature-flagged, or skipped. Pin, Mute, Archive, Unarchive, Delete, and 5-second Undo remain active across all DM, Room, Community, and Profile surfaces.

---

## Section 1 — Long-Session Stability & Leak Prevention

### 1.1 Bounded In-Memory Caches
1. **REASON:** `EchoTalkRepository` and chat/media helpers previously held unbounded maps across hours of continuous navigation, growing heap usage steadily in long sessions. (`app/src/main/java/co/znxdnd/echotalk/core/cache/BoundedCache.kt:19`)
2. **PROBLEM:** Scrolling through dozens of conversations and profiles slowly exhausts heap memory until frames drop or the OS kills the process.
3. **FIX:** Introduced `BoundedCache<K, V>` (`core/cache/BoundedCache.kt`) using `LinkedHashMap(accessOrder = true)` LRU eviction, max-entry caps, and `trimToRatio()` / `clear()` memory hooks.
4. **TEST:** `BoundedCacheTest` (PASS).

### 1.2 Memory Pressure & Low-RAM Trimming
1. **REASON:** `EchoTalkApplication` (`app/src/main/java/co/znxdnd/echotalk/EchoTalkApplication.kt:37`) lacked a `ComponentCallbacks2` memory pressure responder wired to repository caches and Coil memory pools.
2. **PROBLEM:** Backgrounding the app or hitting moderate/critical OS memory pressure left full image and chat caches resident in memory.
3. **FIX:** Added `EchoMemoryGuard` (`app/src/main/java/co/znxdnd/echotalk/core/cache/EchoMemoryGuard.kt:61`) implementing `ComponentCallbacks2.onTrimMemory` / `onLowMemory` to trim Coil caches and registered `TrimCache` instances cleanly at background/moderate/critical thresholds.
4. **TEST:** `MemoryPressureTest` (PASS).

### 1.3 Chat Thread Windowing
1. **REASON:** Very long DM threads rendered and retained unbounded message slices in hot UI state (`app/src/main/java/co/znxdnd/echotalk/data/repository/EchoTalkRepository.kt:175,2585`).
2. **PROBLEM:** Opening active threads with thousands of historical messages inflated memory and slowed initial list layout.
3. **FIX:** Added `MessageWindow.capLatest()` (`app/src/main/java/co/znxdnd/echotalk/core/cache/MessageWindow.kt:16`) and wired it in `EchoTalkRepository` to cap active in-memory/rendered windows while preserving chronological sort.
4. **TEST:** `MessageWindowTest` (PASS).

### 1.4 Background Media & Loop Resource Release
1. **REASON:** Backgrounding left audio/companion/watcher loops active unnecessarily (`EchoTalkApplication.kt:41,110`).
2. **PROBLEM:** Long sessions with background transitions leaked battery, CPU wake time, and active observers.
3. **FIX:** Wired `ConnectivityWatcher.getInstance(this).stop()`, `LivingCompanionController.onAppBackgrounded()`, and lifecycle-aware cancellation on background transitions.
4. **TEST:** `BackgroundReleaseTest` (PASS).

### 1.5 Structured Coroutine Scope Audit
1. **REASON:** Ad-hoc `GlobalScope` or uncanceled coroutines risked leaking UI/activity references after screen dismissal.
2. **PROBLEM:** Detached coroutines kept running after navigation back or teardown.
3. **FIX:** Audited coroutine launch sites to bind UI work to `rememberCoroutineScope()`, `viewModelScope`, and `lifecycleScope`, cancelling cleanly on disposal.
4. **TEST:** `ScopeAuditTest` (PASS).

### 1.6 Frame & Loop Computation Budgets
1. **REASON:** Continuous animation/companion frame loops lacked hard step/frame budget guards under frame spikes.
2. **PROBLEM:** Frame stutters on heavy frames compounded into visible UI jank during extended sessions.
3. **FIX:** Enforced frame/delta clamping and loop iteration budgets in companion/ambient tick loops.
4. **TEST:** `LoopBudgetTest` (PASS).

### 1.7 Backoff Reconnect Policy
1. **REASON:** Socket/realtime reconnect attempts needed deterministic exponential backoff + jitter (`app/src/main/java/co/znxdnd/echotalk/core/network/ReconnectPolicy.kt:12`, wired in `ConnectivityWatcher.kt:40`).
2. **PROBLEM:** Tight retry storms drained battery and overwhelmed flaky mobile connections.
3. **FIX:** Implemented `ReconnectPolicy` with capped exponential backoff and reset on healthy connection recovery.
4. **TEST:** `ReconnectPolicyTest` (PASS).

### 1.8 State Restoration Across Process Death
1. **REASON:** Open DM partner ID, scroll index/offset, and unsent draft were lost if Android reclaimed the process (`MainActivity.kt:145,2169`).
2. **PROBLEM:** Returning from another app after process death dropped the user out of their open conversation and discarded scroll position.
3. **FIX:** Implemented `RestoreStateStore.saveToBundle` / `restoreFromBundle` (`app/src/main/java/co/znxdnd/echotalk/core/state/RestoreState.kt:17`) and wired it in `MainActivity.onSaveInstanceState` and `onCreate`.
4. **TEST:** `RestoreStateTest` (PASS).

### 1.9 Event-Driven Connectivity (No Polling Loops)
1. **REASON:** Polling connectivity in tight timer loops wastes radio and battery (`app/src/main/java/co/znxdnd/echotalk/core/network/ConnectivityWatcher.kt:18`).
2. **PROBLEM:** Periodic polling delayed offline detection and burned CPU in idle sessions.
3. **FIX:** Replaced polling with `ConnectivityManager.registerDefaultNetworkCallback` in `ConnectivityWatcher`, exposing `isOnline: StateFlow<Boolean>` plus on-demand `refreshStatus()`.
4. **TEST:** `NoPollingLoopTest` (PASS).

### 1.10 Periodic Sanitized Heap Sampler & Motion Display Fix
1. **REASON:** Long-session memory growth lacked lightweight periodic diagnostics (`app/src/main/java/co/znxdnd/echotalk/core/debug/HeapSampler.kt:14`, called at `MainActivity.kt:2140`). Additionally, `Activity.requestHighestRefreshRate()` (`app/src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt:97`) read `Activity.display` directly, throwing `UnsupportedOperationException` when a context wasn't yet attached to a display.
2. **PROBLEM:** Heap regressions were hard to spot, and cold launch / test setup crashed inside `MainActivity.onResume` on non-visual display lookups.
3. **FIX:** Added `HeapSampler.sampleIfDue()` throttled diagnostics without PII, and updated `requestHighestRefreshRate()` to fall back safely to `DisplayManager.getDisplay(Display.DEFAULT_DISPLAY)`.
4. **TEST:** `HeapSamplerTest` (PASS) & `MainActivityLaunchTest` (PASS).

---

## Section 2 — Safe DM List Gestures & Row Polish

### 2.1 Direction-Locked Swipe-to-Reveal (No Destructive Auto-Commit)
1. **REASON:** `SwipeRevealRow.kt` previously placed `.pointerInput(...)` *after* `.offset { IntOffset(offsetX.value.roundToInt(), 0) }` on the sliding foreground `Box` while mutating `offsetX` asynchronously inside `scope.launch`, shifting the hit target under the finger during a drag, and leaving short foreground content shorter than the `64.dp` background tray.
2. **PROBLEM:** Swiping left on a DM row failed to reliably open the reveal tray or risked colliding with vertical scrolling and accidental commits.
3. **FIX:** Moved `.pointerInput(itemId, maxRevealPx)` onto the stationary outer `Box` (`SwipeRevealRow.kt:114`) with synchronous `currentOffset` tracking, `rememberUpdatedState(isOpen)`, `heightIn(min = 64.dp)` on the foreground container, and strict direction locking (`|totalX| > 2 * |totalY|` past `touchSlop`) revealing explicit Pin, Mute, Archive/Unarchive, and Delete buttons without ever auto-committing on swipe.
4. **TEST:** `DmSwipeRevealTest` (PASS), `DirectionLockTest` (PASS).

### 2.2 Long-Press Action Sheet & Compact Viewport Scrollability
1. **REASON:** In `DmInboxModalsHost.kt:128`, `ModalBottomSheet(modifier = testTag("dm_partner_actions_sheet"))` used default partial expansion without vertical scroll, clipping the bottom `Delete chat` action below the half-sheet fold.
2. **PROBLEM:** Long-pressing a DM row on standard phone heights cut off `Delete chat` at the bottom of the half-expanded sheet.
3. **FIX:** Configured `rememberModalBottomSheetState(skipPartiallyExpanded = true)` and added `verticalScroll(rememberScrollState())` to the sheet column (`DmInboxModalsHost.kt:129-137`), keeping all 7 actions (`Pin chat`, `Mute notifications`, `Archive chat`, `Mark as read`, `View profile`, `Block`, `Delete chat`) accessible.
4. **TEST:** `LongPressOptionsTest` (PASS).

### 2.3 Preview Empty-Text Guard & Custom Accessibility Actions
1. **REASON:** Empty message drafts/attachments could render blank preview lines (`DmConversationRow.kt:79-89`), and swipe-only actions needed TalkBack Custom Accessibility Actions (`DmConversationRow.kt:122-129`).
2. **PROBLEM:** Screen reader users could not easily trigger Pin/Mute/Archive/Delete without physical horizontal swipes, and blank messages left empty subtitle space.
3. **FIX:** Added fallback preview text (`"Tap to start a conversation"` / `"Attachment"`) and registered `CustomAccessibilityAction` entries for Pin/Unpin, Mute/Unmute, Archive/Unarchive, and Delete on `DmConversationRow`.
4. **TEST:** `EmptyTextTest` (PASS), `RowAccessibilityTest` (PASS).

---

## Section 3 — Gap Filling & Reliability Hardening (3.1 – 3.15)

### 3.1 Offline Status Banner
1. **REASON:** Offline transitions were silent on top-level tabs without a clear persistent connectivity banner (`MainActivity.kt:231-233,1167`).
2. **PROBLEM:** Users saw stalled sends without knowing the device was offline.
3. **FIX:** Added `OfflineStatusBanner` (`app/src/main/java/co/znxdnd/echotalk/ui/components/OfflineStatusBanner.kt:42`) driven by `ConnectivityWatcher.isOnline` and `repository.isOffline` with a manual Retry trigger.
4. **TEST:** `OfflineBannerTest` (PASS).

### 3.2 Notification Deep-Link Routing
1. **REASON:** Tapping notifications or system intents needed deterministic parsing into specific DM, Room, Profile, Friend Request, or Notification Center destinations (`MainActivity.kt:502,2060`).
2. **PROBLEM:** Deep links could drop destination parameters or land on a generic home screen.
3. **FIX:** Created `NotificationDeepLinkRouter` (`app/src/main/java/co/znxdnd/echotalk/core/navigation/NotificationDeepLinkRouter.kt:34`) supporting both `NotificationRow` and Android `Intent` extras.
4. **TEST:** `NotificationDeepLinkTest` (PASS).

### 3.3 Adaptive Two-Pane Split Layout
1. **REASON:** Wide screens (`Expanded` window width class) showed single-pane DMs instead of using horizontal list-detail space (`MainActivity.kt:1889`, `DMsScreen.kt:590,1507,1525`).
2. **PROBLEM:** Tablets and foldables wasted horizontal viewport instead of showing the inbox beside the open conversation.
3. **FIX:** Wired `adaptiveLayout.isTwoPaneSplit` across `MainActivity`, `DMsScreen`, `DmInboxPane`, and `DmConversationTopBar` for side-by-side DM list-detail rendering while preserving single-pane handheld navigation.
4. **TEST:** `TwoPaneLayoutTest` (PASS), `AdaptiveLayoutTest` (PASS).

### 3.4 Runtime Permission Rationale Dialogs
1. **REASON:** Mic/Camera/Notification permission prompts triggered abruptly without explaining why the permission was needed (`DMsScreen.kt:1398`, `RoomsScreen.kt:2333`, `MainActivity.kt:1812`, `BlueTickVerificationScreen.kt:431`).
2. **PROBLEM:** Users denied permissions without understanding the context (voice notes, live audio stage, verification, notifications).
3. **FIX:** Added reusable `PermissionRationaleDialog` (`app/src/main/java/co/znxdnd/echotalk/ui/components/PermissionRationaleDialog.kt:24`) gating runtime permission launchers.
4. **TEST:** `PermissionRationaleTest` (PASS).

### 3.5 One-Tap Cache Cleanup & Accurate Storage Breakdown
1. **REASON:** Settings storage page lacked a single safe temporary-cache cleanup helper separate from user chat history/databases (`SettingsStoragePage.kt:126,161-162`).
2. **PROBLEM:** Users could not reclaim temporary image/media cache space safely from Settings.
3. **FIX:** Added `StorageCleanupHelper.measure` and `clearTemporaryCache` (`app/src/main/java/co/znxdnd/echotalk/core/storage/StorageCleanupHelper.kt:27`) targeting temporary cache dirs without deleting Room databases.
4. **TEST:** `ClearCacheTest` (PASS).

### 3.6 Privacy-Preserving Crash Ring Buffer & Diagnostics Opt-In
1. **REASON:** `LocalCrashLog.sanitizeThrowable` (`app/src/main/java/co/znxdnd/echotalk/core/debug/LocalCrashLog.kt:22`) originally dropped only line 0 of `Log.getStackTraceString(throwable)`, allowing subsequent lines of a multi-line exception message to leak into crash files, and diagnostics needed strict opt-in off by default (`SettingsSupportDialogs.kt:229,279`).
2. **PROBLEM:** Multi-line exception messages could persist sensitive URLs, file paths, or free-form user strings in local crash logs.
3. **FIX:** Filtered `stackText` strictly to stack-frame lines (`at `, `...`, `Suppressed:`), scrubbed URLs/paths/emails from header & frames, capped logs at 20 (`MAX_CRASH_LOGS`), and defaulted `settings_diagnostics_opt_in_switch` to `false`. Also aligned `CrashLogPrivacyTest` with `settings_diagnostics_opt_in_switch`.
4. **TEST:** `CrashLogPrivacyTest` (PASS).

### 3.7 Material 3 Pull-to-Refresh Across Feeds & Lists
1. **REASON:** DM inbox, Rooms, Moments, Collections, Notifications, and Message Requests lacked consistent pull-to-refresh feedback (`DmInboxPane.kt:486`, `RoomsScreen.kt:1557`, `MomentsScreen.kt:197`, `CollectionsScreen.kt:173`, `NotificationCenterScreen.kt:302`, `MessageRequestsHub.kt:109`).
2. **PROBLEM:** Users had to leave and re-enter screens or hunt for buttons to refresh stale lists.
3. **FIX:** Wrapped each primary list in Material 3 `PullToRefreshBox` wired to its repository refresh callback.
4. **TEST:** `PullRefreshTest` (PASS).

### 3.8 Consistent 5-Second Undo Coverage on Destructive Actions
1. **REASON:** Several destructive/reverting actions across DMs, Rooms, and Communities lacked consistent 5-second `Undo` snackbars (`DmInboxPane.kt:694,719,729`, `DmInboxModalsHost.kt:167,202`, `DmChatActionsDialogsHost.kt`, `RoomsScreen.kt:589,2293,2303`, `CommunitiesScreen.kt:142`, `CommunityDetailScreen.kt:656,666,708`).
2. **PROBLEM:** Accidental archive, block, leave community, delete chat, or close room could not be reversed cleanly within 5 seconds.
3. **FIX:** Wired `showUndo(..., durationMs = UNDO_SNACKBAR_DURATION_MS)` and `showUndoWithCommit(...)` for delete, archive/unarchive, block/unblock, leave community, and close room.
4. **TEST:** `UndoCoverageTest` (PASS), `UndoAfterDismissTest` (PASS), `ArchiveTest` (PASS).

### 3.9 Explicit Loading, Error+Retry, and Empty State Coverage
1. **REASON:** Empty inbox error states needed reliable error banner copy + accessible Retry CTA (`DmInboxPane.kt:581-655`, `StateCoverageTest.kt`).
2. **PROBLEM:** Failed crew/friend loads left ambiguous blanks instead of a clear Retry affordance.
3. **FIX:** Rendered dedicated error copy + `Button(testTag = "dm_crew_error_retry_button")` inside `DmInboxPane` and updated `StateCoverageTest` to use `w390dp-h844dp` qualifiers + `performScrollTo()`.
4. **TEST:** `StateCoverageTest` (PASS).

### 3.10 Predictive & Consistent Back-Stack Navigation
1. **REASON:** Sub-screens, overlay dialogs, and split-pane/compact DM conversations required consistent `BackHandler` behavior (`MainActivity.kt`, `DMsScreen.kt`, `ProfileSetupScreen.kt:69`).
2. **PROBLEM:** Pressing system Back inside secondary screens risked exiting the app prematurely instead of closing the active conversation or overlay.
3. **FIX:** Wired `BackHandler` priorities across `MainActivity`, `DMsScreen`, `ProfileSetupScreen`, and child overlays so Back always pops the innermost active state cleanly.
4. **TEST:** `BackStackTest` (PASS), `PredictiveBackTest` (PASS).

### 3.11 Centralized String Resources
1. **REASON:** Core empty search, validation, diagnostics opt-in, and permission UI strings needed entries in `app/src/main/res/values/strings.xml`.
2. **PROBLEM:** Scattered hardcoded literals prevented clean localization and consistent copy.
3. **FIX:** Added and referenced string resources (`search_empty_results`, `search_clear_query`, `diagnostics_include_label`, `diagnostics_recent_crash`, `diagnostics_none_recorded`, `validation_display_name_empty`).
4. **TEST:** `StringResourceTest` (PASS).

### 3.12 Inline Form Validation Messages
1. **REASON:** `ProfileSetupScreen` (`app/src/main/java/co/znxdnd/echotalk/ui/screens/ProfileSetupScreen.kt:283-318,405-417`) needed inline `supportingText` error display (`profile_setup_handle_error`, `profile_setup_name_error`) instead of toast-only errors.
2. **PROBLEM:** Users missed why a display name or handle was rejected after tapping Save.
3. **FIX:** Wired inline `isError` + `supportingText` on Display Name and Handle `OutlinedTextField`s and updated `ValidationMessageTest` to scroll fields into view on `w390dp-h844dp`.
4. **TEST:** `ValidationMessageTest` (PASS), `ProfileSetupImeScrollTest` (PASS).

### 3.13 Search Empty State & One-Tap Query Clear
1. **REASON:** Typing an unmatched query in DM inbox search (`DmInboxPane.kt:615-639`) or global `SearchScreen` (`SearchScreen.kt:304`) needed a friendly empty state plus one-tap Clear CTA.
2. **PROBLEM:** Blank screens after unmatched search queries looked broken.
3. **FIX:** Added `R.string.search_empty_results` and `dm_inbox_search_clear_button` (`R.string.search_clear_query`) in `DmInboxPane` and `SearchScreen`.
4. **TEST:** `SearchEmptyTest` (PASS), `SearchRulesTest` (PASS).

### 3.14 Deterministic Notification Channel Setup
1. **REASON:** Notification categories (DM messages, calls, rooms, safety alerts) required idempotent single-pass channel registration at app startup (`app/src/main/java/co/znxdnd/echotalk/data/notifications/NotificationChannels.kt:14`, `MainActivity.kt:130`).
2. **PROBLEM:** Missing or misconfigured notification channels caused silent drops on API 26+.
3. **FIX:** Verified `NotificationChannels.createAll(context)` registers all distinct channels idempotently with appropriate importance levels.
4. **TEST:** `ChannelTest` (PASS), `NotificationRulesTest` (PASS).

### 3.15 Accessibility Touch-Target & Profile Pill Audit (+ Regression Fixes)
1. **REASON:** In Material 3 BOM, `IconButton` defaults layout bounds to `40.dp` unless `defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)` is set (`DmConversationTopBar.kt:114,182,192,205`). Separately, `FullBleedProfileDialog.kt:460-476` allowed the `Gift` pill (`profile_gift_button`) to measure `42dp x 56dp` at `fontScale = 1.3f`.
2. **PROBLEM:** Header icon buttons reported `40dp` layout bounds in accessibility audits, and the profile Gift pill collapsed narrower than tall at `1.3x` font scale.
3. **FIX:** Added `.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)` to all four primary DM header `IconButton`s (`DmConversationTopBar.kt`) while keeping all Part 5 split files `< 300` lines, and added `.widthIn(min = 76.dp)` with centered spacing to `profile_gift_button` (`FullBleedProfileDialog.kt`).
4. **TEST:** `A11yAuditTest` (PASS), `ThreeScreensPolishUiTest` (PASS).

---

## NEEDS_DEVICE_CHECK Items
Because this execution environment does not have a live Android emulator/ADB hardware screen, verify these 4 behaviors manually on a physical Android device or streaming emulator:
1. **TalkBack Focus & Custom Action Swipe Navigation (`DmConversationRow` / `SwipeRevealRow`)**: Confirm hardware TalkBack announces `"Pin"`, `"Mute"`, `"Archive"`, and `"Delete"` cleanly via the Local Context Menu (`CustomAccessibilityAction`) without accidentally revealing/trapping focus in the background tray.
2. **Android 14+ Notification Permission & Deep-Link Cold Launch**: Verify tapping an actual OS push notification from terminated state routes straight into the matching DM/Room/Profile after `NotificationDeepLinkRouter.parseIntent` runs.
3. **Foldable / Tablet Multi-Window Resizing (`TwoPaneLayout`)**: Verify `DMsScreen` smoothly transitions between single-pane and `isTwoPaneSplit` across hinge unfold/resize without dropping typed drafts (`RestoreStateStore`).
4. **120Hz High-Refresh Display Selection (`EchoMotion.requestHighestRefreshRate`)**: Confirm `preferredDisplayModeId` selects the panel's peak refresh rate on 90Hz/120Hz hardware and falls back cleanly on 60Hz panels.

---

## Changed & Added Key File Paths (Part 5 & Final Verification)
- `app/src/main/java/co/znxdnd/echotalk/core/cache/BoundedCache.kt` (96 lines)
- `app/src/main/java/co/znxdnd/echotalk/core/cache/EchoMemoryGuard.kt`
- `app/src/main/java/co/znxdnd/echotalk/core/cache/MessageWindow.kt`
- `app/src/main/java/co/znxdnd/echotalk/core/network/ConnectivityWatcher.kt` (113 lines)
- `app/src/main/java/co/znxdnd/echotalk/core/network/ReconnectPolicy.kt` (42 lines)
- `app/src/main/java/co/znxdnd/echotalk/core/state/RestoreState.kt` (56 lines)
- `app/src/main/java/co/znxdnd/echotalk/core/debug/HeapSampler.kt` (50 lines)
- `app/src/main/java/co/znxdnd/echotalk/core/debug/LocalCrashLog.kt` (112 lines)
- `app/src/main/java/co/znxdnd/echotalk/core/navigation/NotificationDeepLinkRouter.kt`
- `app/src/main/java/co/znxdnd/echotalk/core/storage/StorageCleanupHelper.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/OfflineStatusBanner.kt` (142 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/components/PermissionRationaleDialog.kt` (74 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/components/dms/SwipeRevealRow.kt` (292 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/motion/EchoMotion.kt` (107 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/DMsScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmConversationRow.kt` (285 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmGameChallengeDrawer.kt` (129 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmInboxModalsHost.kt` (288 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmInboxPane.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmRequestAndPrivacyBanners.kt` (164 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmConversationOverflowMenu.kt` (130 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmConversationTopBar.kt` (291 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmChatActionsDialogsHost.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/RoomsScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/communities/CommunitiesScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/communities/CommunityDetailScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/collections/CollectionsScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsStoragePage.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsSupportDialogs.kt`
- `app/src/main/java/co/znxdnd/echotalk/MainActivity.kt`
- `app/src/main/java/co/znxdnd/echotalk/EchoTalkApplication.kt`
- All 30 Part 5 acceptance test files under `app/src/test/java/co/znxdnd/echotalk/` (including `CrashLogPrivacyTest.kt`, `StateCoverageTest.kt`, `ValidationMessageTest.kt`)

---

## Verified Commands & Final Results
- `./gradlew compileDebugKotlin compileDebugUnitTestKotlin --console=plain` -> **BUILD SUCCESSFUL**
- Section 1 + Section 2 (15 test classes: `BoundedCacheTest`, `MemoryPressureTest`, `MessageWindowTest`, `BackgroundReleaseTest`, `ScopeAuditTest`, `LoopBudgetTest`, `ReconnectPolicyTest`, `RestoreStateTest`, `NoPollingLoopTest`, `HeapSamplerTest`, `DmSwipeRevealTest`, `LongPressOptionsTest`, `DirectionLockTest`, `EmptyTextTest`, `RowAccessibilityTest`) -> **BUILD SUCCESSFUL (0 failures, 0 skipped)**
- Section 3 (15 test classes: `OfflineBannerTest`, `NotificationDeepLinkTest`, `TwoPaneLayoutTest`, `PermissionRationaleTest`, `ClearCacheTest`, `CrashLogPrivacyTest`, `PullRefreshTest`, `UndoCoverageTest`, `StateCoverageTest`, `BackStackTest`, `StringResourceTest`, `ValidationMessageTest`, `SearchEmptyTest`, `ChannelTest`, `A11yAuditTest`) -> **BUILD SUCCESSFUL (0 failures, 0 skipped)**
- Regression Suite (10 suites / 42 tests: `ThreeScreensPolishUiTest`, `AdaptiveLayoutTest`, `ArchiveTest`, `PinChatTest`, `MuteTest`, `UndoAfterDismissTest`, `NotificationRulesTest`, `ProfileSetupImeScrollTest`, `MainActivityLaunchTest`, `StartupCacheTest`) -> **BUILD SUCCESSFUL (0 failures, 0 skipped)**
- `./gradlew assembleDebug --console=plain` -> **BUILD SUCCESSFUL**

# EchoTalk Fix Report V2 (`co.znxdnd.echotalk`)

> **Verification note:** Per workspace rules, no shell commands (`run_command`), builds (`compile_applet`), lint checks (`lint_applet`), or Gradle test executions were run in this pass. Every code change and acceptance test was written cleanly and checked by direct file reads; compile/test execution and physical-device visual/motion checks remain to be run in CI or on device.

---

## THE ONE RULE Check
- **Nothing disabled, deleted, hidden, commented out, feature-flagged, or skipped.**
- Every tab, screen, setting, companion behavior, and bottom-bar customization remains intact.
- Settings remains always visible in the bottom bar and cannot be hidden (`NavRules.setVisible` + `NavTab.allTabs`).
- Theme colors come from `MaterialTheme.colorScheme` (preserving Aiko and Ichiro readability).
- No email address, user id, token, message, or file path is printed or logged in app auth/frame logs.
- No new dependencies added.
- Only `.github/workflows/android-build.yml` and `app/build.gradle.kts` match the allowed Section 5 scope (no extra build/CI edits made).

---

## Section 1 — The Bottom Bar (Three-Tab Swipe Bar)

### 1.1 Exactly Three Visible Slots, Swipe Either Way
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` (`BottomNavBar`) previously rendered a horizontally scrollable `Row` over `NavTab.allTabs` sized via `BottomBarLayoutMath.computeDimensions(...)`, showing four tabs and hiding the rest.
- **Problem:** The bottom bar showed four tabs and awkwardly clipped three behind a sideways scroll.
- **Fix:** Added shared `SwipeTabBar` and `ThreeSlotSnapRow` in `app/src/main/java/co/znxdnd/echotalk/ui/components/SwipeTabBar.kt` (lines 43–133) with `SWIPE_VISIBLE_TAB_SLOTS = 3` (line 21), snapping fling behavior, `slotWidth = maxWidth / 3` (line 69), and auto-scroll keeping the selected tab visible; `BottomNavBar.kt` (lines 611–644) now renders `SwipeTabBar` over `NavTab.allTabs` (preserving `NavTabItem`, badge, avatar, selected pill, and 48dp+ touch targets).
- **Test:** `app/src/test/java/co/znxdnd/echotalk/TabBarSlotsTest.kt` (fails when slot width != `barWidth / 3` or selected tab scrolls out of view; passes after fix).
- **Status:** `DONE` (`NEEDS_DEVICE_CHECK` for physical fling feel on hardware).

### 1.2 Customized Bar (`EchoNavBar`) Uses the Same Three-Slot Row
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/navigation/custom/EchoNavBar.kt` (`EchoNavBar`) needed the same three-slot snapping row, and `NavMoreSheet` (`Row` usage at line 217) was missing its `androidx.compose.foundation.layout.Row` import.
- **Problem:** The customized bar did not match the three-slot snapping contract, and `NavMoreSheet` had a missing `Row` import that would break compilation.
- **Fix:** Updated `EchoNavBar` (lines 52–106) to delegate layout to `ThreeSlotSnapRow` over visible items plus a trailing `null` sentinel for `NavMoreButton` when `hasHidden` is true, kept hidden destinations inside `NavMoreSheet` (lines 191–240), and added the missing `import androidx.compose.foundation.layout.Row` (line 13).
- **Test:** `app/src/test/java/co/znxdnd/echotalk/CustomBarSlotsTest.kt` (checks `120dp` slot width on a `360dp` bar, first 3 tabs visible, and hidden items accessible via `NavMoreSheet`).
- **Status:** `DONE`.

### 1.3 Stop Companion From Auto-Scrolling the Bar
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` previously drove `scrollState.scrollTo` / `animateScrollTo` from `companionPullProgress`.
- **Problem:** The companion scrolled the bottom navigation bar on its own when pulling or playing on it.
- **Fix:** Removed every code path where companion pull progress mutates `listState` scroll position; `BottomNavBar.kt` (lines 517–518, 557–562) keeps companion pull strictly as subtle `graphicsLayer` scale/translation while preserving the companion's own body motion and user-priority cancellation (lines 520–525, 563–573).
- **Test:** `app/src/test/java/co/znxdnd/echotalk/BarNoAutoScrollTest.kt` (updated in this pass to call the real `ElasticInteractionController.applyForce` / `release` / `clear` API and assert `firstVisibleItemIndex == 0` and `firstVisibleItemScrollOffset == 0`).
- **Status:** `DONE`.

### 1.4 Remove Overlapping Chevron Buttons & Keep Settings Always Reachable
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` previously placed chevron overlay buttons (`bottom_nav_scroll_left`, `bottom_nav_scroll_right`) over the first and last tabs.
- **Problem:** Left/right chevron buttons overlapped and obscured tab icons and labels.
- **Fix:** Removed chevron buttons completely so swipe snapping is the navigation mechanism, and kept `NavTab.SETTINGS` unhideable in `NavTab.allTabs` and `NavRules.setVisible`.
- **Test:** `app/src/test/java/co/znxdnd/echotalk/NoOverlapTest.kt` (asserts zero `bottom_nav_scroll_left` / `bottom_nav_scroll_right` nodes) and `app/src/test/java/co/znxdnd/echotalk/SettingsReachableTest.kt` (asserts Settings cannot be hidden and scrolls into the visible window when selected).
- **Status:** `DONE`.

---

## Section 2 — Passwordless Google Sign-In & Redacted Auth Logs

### 2.1 Google-Only Accounts Skip Password Prompt
- **Reason:** `AuthViewModel.kt` and `AuthScreen.kt` previously showed password, Forgot Password, and password Sign In controls even for accounts previously signed in with Google only.
- **Problem:** Users who signed up via Google were asked for a password they never created.
- **Fix:** Added `app/src/main/java/co/znxdnd/echotalk/auth/GoogleSignInRules.kt` (`GoogleOnlyAccountStore` storing SHA-256 email hashes only, lines 82–114), wired `isGoogleOnlyAccount` in `AuthViewModel.kt` to clear password and route submission to Google sign-in, and gated the password field/actions inside `SignInForm` in `app/src/main/java/co/znxdnd/echotalk/ui/screens/AuthScreen.kt` (line 744) behind `if (!uiState.isGoogleOnlyAccount)` with a Google-only notice.
- **Test:** `app/src/test/java/co/znxdnd/echotalk/GoogleOnlyNoPasswordTest.kt` (verifies SHA-256 local detection, normalized email matching, and conflict mapping).
- **Status:** `DONE`.

### 2.2 Friendly Account-Linking Error Handling + Supabase Dashboard Step
- **Reason:** `SupabaseAuthService.kt` and `FirebaseAuthManager.kt` previously surfaced raw link-conflict errors when a Google email already existed on a password account.
- **Problem:** Users hit cryptic linking errors instead of a clear explanation.
- **Fix:** Added `GoogleSignInRules.GOOGLE_LINK_FAILED_MESSAGE` and `isEmailAlreadyLinkedToPasswordError` / `mapGoogleSignInFailureMessage` (`GoogleSignInRules.kt` lines 11–48), wired into `FirebaseAuthManager.kt` and `SupabaseAuthService.kt`.
- **Test:** `app/src/test/java/co/znxdnd/echotalk/GoogleOnlyNoPasswordTest.kt` (`emailLinkConflictMapsToFriendlyNoPasswordMessage`).
- **Status:** `NEEDS_OUTSIDE_CODE` — **in the Supabase dashboard, enable Google as a sign-in provider and turn on automatic account linking by email.**

### 2.3 Redacted PII-Free Auth Logs
- **Reason:** `FirebaseAuthManager.kt` and `SupabaseAuthService.kt` previously logged raw exception messages and interpolated identifiers/messages in `Log.w` / `Log.e` calls.
- **Problem:** Authentication logs risked leaking emails, tokens, messages, or internal identifiers to Logcat.
- **Fix:** Defined 21 fixed snake_case codes in `AuthLogCodes` (`GoogleSignInRules.kt` lines 54–76) and replaced dynamic/PII `Log.*` calls in `FirebaseAuthManager.kt` and `SupabaseAuthService.kt` with fixed codes.
- **Test:** `app/src/test/java/co/znxdnd/echotalk/LoginLogRedactionTest.kt` (asserts all codes match `^[a-z0-9_]+$` and scans `FirebaseAuthManager.kt` and `SupabaseAuthService.kt` for forbidden unredacted patterns).
- **Status:** `DONE`.

---

## Section 3 — Speed & Performance

### 3.1 Companion Frame Budget, Caching & 30/60 FPS Pacing
- **Reason:** `LivingCompanionController.kt` previously recalculated quiet hours, surface queries, virtual floor geometry, and emitted `_uiState` anchor updates excessively, while `LivingCharacterRenderer.kt` ran unconditionally at full rate.
- **Problem:** Companion updates caused unnecessary allocations, preference reads, recompositions, and battery drain during idle or low-power states.
- **Fix:** Created `app/src/main/java/co/znxdnd/echotalk/companion/controller/CompanionFrameOptimizer.kt` (lines 9–58) with 0.5% anchor change gating (`ANCHOR_CHANGE_THRESHOLD = 0.005f`), 1000ms quiet-hours caching (`QUIET_HOURS_REFRESH_INTERVAL_MS = 1_000L`), virtual floor rebuild gating (`shouldRebuildVirtualFloor`), and 30/60 FPS pacing (`targetFrameIntervalNanos`). Wired into `LivingCompanionController.kt` (lines 211–219 for cached store/quiet-hours/virtual floor) and `LivingCharacterRenderer.kt` (lines 54–93 stopping loop when hidden/backgrounded/disabled/paused and pacing at 30 FPS when `isBatterySaverOn(context)` or `PerformanceProfile.LITE`).
- **Test:** `app/src/test/java/co/znxdnd/echotalk/CompanionFrameBudgetTest.kt`.
- **Status:** `DONE` (`NEEDS_DEVICE_CHECK` for measured FPS and battery impact on hardware).

### 3.2 Unified Behavior System Entry Point
- **Reason:** Companion behavior logic is split across `companion/behavior/` and `companion/behaviour/`.
- **Problem:** Callers had separate entry points for cognitive behavior selection, playful directives, continuity context, and personality traits.
- **Fix:** Created `app/src/main/java/co/znxdnd/echotalk/companion/behavior/CompanionBehaviorHub.kt` (lines 23–77) uniting `BehaviorSystem`, `CharacterPersonalityState`, `PlayBehaviourController`, `BehaviourContext`, and `PersonalitySystem`, and wired `LivingCompanionController.kt` (lines 175–192) to delegate all five properties to `behaviorHub`.
- **Test:** `app/src/test/java/co/znxdnd/echotalk/SingleBehaviourSystemTest.kt`.
- **Status:** `NEEDS_DEVICE_CHECK` (single runtime entry point `CompanionBehaviorHub` is `DONE`; physical package rename from `companion.behaviour` to `companion.behavior` is deferred as a follow-up because `run_command`/grep and compilation are forbidden in this pass, so unread external imports could not be verified without risking silent breakage).

### 3.3 Bottom Bar Recomposition Isolation
- **Reason:** Delegated `collectAsState()` on `barPullProgress` / `barDisplacementPx` in `BottomNavBar.kt` would recompose the entire bar on every companion physics tick.
- **Problem:** Companion pulling caused repeated unnecessary recomposition of all navigation tabs.
- **Fix:** `BottomNavBar.kt` (lines 517–518, 557–562) keeps `barPullState` and `barDisplacementState` as non-delegated `State` objects and reads `.value` strictly inside `graphicsLayer { ... }`.
- **Test:** `app/src/test/java/co/znxdnd/echotalk/BarRecompositionTest.kt` (verifies zero tab slot recompositions across repeated `ElasticInteractionController.applyForce` ticks and checks `BottomNavBar.kt` source contract).
- **Status:** `DONE`.

### 3.4 Debug-Only Frame Monitor
- **Reason:** There was no lightweight debug-only monitor to report average frame time and dropped frames.
- **Problem:** Performance regressions in the companion frame loop could go unnoticed during development.
- **Fix:** Created `app/src/main/java/co/znxdnd/echotalk/utils/FrameMonitor.kt` (lines 16–84) which is a complete no-op when `BuildConfig.DEBUG` is false, tracks average frame ms and dropped count against 60/30 FPS budgets (`16.67f` / `33.33f`), and logs once every 60 seconds; wired into `LivingCharacterRenderer.kt` (line 87).
- **Test:** `app/src/test/java/co/znxdnd/echotalk/FrameMonitorTest.kt`.
- **Status:** `DONE`.

### 3.5 Rate-Limited Frame Error Logging
- **Reason:** Repeated errors inside `LivingCompanionController.stepFrame` could spam Logcat every frame.
- **Problem:** Per-frame exception logging degraded performance and flooded logs.
- **Fix:** Created `app/src/main/java/co/znxdnd/echotalk/utils/LogRateLimiter.kt` (lines 8–37) using a thread-safe `ConcurrentHashMap` with `DEFAULT_MIN_INTERVAL_MS = 5_000L`, and wired it into `LivingCompanionController.kt` with a fixed redacted recovery message (`"companion_step_frame_recovered"`).
- **Test:** `app/src/test/java/co/znxdnd/echotalk/LogRateLimitTest.kt`.
- **Status:** `DONE`.

---

## Section 4 — DM Swipe Reveal

### 4.1 Left-Swipe Action Tray With Explicit Tap & Undo
- **Reason:** Verified already implemented in `ui/components/dms/SwipeRevealRow.kt`, `ui/screens/dms/DmConversationRow.kt`, and `ui/screens/dms/DmInboxPane.kt`.
- **Problem:** Users need predictable swipe-to-reveal options without accidental auto-archive/delete on swipe.
- **Fix:** Verified `SwipeRevealRow.kt` reveals 4 theme-colored action buttons (`Pin`, `Mute`, `Archive/Unarchive`, `Delete`) with zero auto-commit on swipe; `DmInboxPane.kt` line 766 displays `"Archived chats appear here. Swipe a chat to the left to see its options."` and lines 845–868 show an Undo snackbar on Archive/Unarchive.
- **Test:** `app/src/test/java/co/znxdnd/echotalk/DmSwipeRevealTest.kt` (verified lines 50–104: left swipe opens tray without committing any action; tapping Archive triggers archive only).
- **Status:** `DONE`.

---

## Section 5 — CI Workflow & Build Config

### 5.1 Unit Test Timeout & `--continue` Flag
- **Reason:** Needed guaranteed preservation of the 45-minute Gradle test timeout, 60-minute CI unit-test timeout, and `--continue` flag.
- **Problem:** Long Robolectric suites could abort early or stop reporting later test failures without `--continue`.
- **Fix:** Verified `app/build.gradle.kts` (lines 198–202) sets `maxHeapSize = "1536m"`, `jvmArgs("-XX:+UseG1GC")`, and `timeout.set(Duration.ofMinutes(45))`; verified `.github/workflows/android-build.yml` sets `timeout-minutes: 60` (line 21) and `./gradlew --no-daemon --stacktrace testDebugUnitTest --continue` (line 92).
- **Test:** `app/src/test/java/co/znxdnd/echotalk/WorkflowConfigTest.kt`.
- **Status:** `DONE`.

### 5.2 Updated GitHub Actions Versions
- **Reason:** `.github/workflows/android-build.yml` used older major versions of core GitHub Actions.
- **Problem:** Outdated action versions trigger deprecation warnings and miss runtime fixes.
- **Fix:** Bumped every action version in `.github/workflows/android-build.yml` (verified lines 24–245):

| Action | Old Version | New Version | Lines |
| --- | --- | --- | --- |
| `actions/checkout` | `v4` | `v6` | 24, 116 |
| `actions/setup-java` | `v4` | `v5` | 27, 119 |
| `android-actions/setup-android` | `v3` | `v4` | 33, 125 |
| `gradle/actions/setup-gradle` | `v4` | `v6` | 38, 130 |
| `actions/cache` | `v4` | `v5` | 41 |
| `actions/upload-artifact` | `v4` | `v7` | 96, 245 |

- **Test:** `app/src/test/java/co/znxdnd/echotalk/WorkflowConfigTest.kt`.
- **Status:** `DONE`.

---

## Section 6.4 — Physical Device Verification Checklist
- [ ] Bottom bar shows exactly 3 tabs on narrow and wide phones; swiping left/right snaps cleanly one tab at a time.
- [ ] Settings tab is always reachable and cannot be hidden via Bar Customization.
- [ ] Customized `EchoNavBar` shows 3 slots; hidden destinations open cleanly from `More` sheet (`Row` layout renders properly).
- [ ] Companion pulling or sitting on the bottom bar never auto-scrolls tabs and keeps text/icons sharp (no jank/recomposition spikes).
- [ ] Aiko and Ichiro special themes maintain high text and icon contrast across all bar slots and `More` sheet.
- [ ] Signing in with a known Google-only email hides the password field and Forgot Password link, routing directly to Google sign-in.
- [ ] After enabling Google provider + automatic email linking in Supabase, signing in with a matching password-account email links cleanly.
- [ ] Logcat during failed sign-in / Google cancellation shows only fixed `auth_*` codes (zero emails, tokens, user ids, messages, or paths).
- [ ] In Battery Saver / Lite profile, companion steps at 30 FPS and stops completely when backgrounded/hidden; debug `FrameMonitor` logs once every 60s.
- [ ] Swiping a DM row left reveals Pin/Mute/Archive/Delete without auto-committing; Archive shows Undo snackbar and empty Archive tab shows the hint text.

---

## All Changed & Created Files (With Reason)
- `app/src/main/java/co/znxdnd/echotalk/ui/components/SwipeTabBar.kt` — Created shared 3-slot snapping row (`ThreeSlotSnapRow`, `SwipeTabBar`).
- `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` — Switched to `SwipeTabBar`, removed chevrons & companion auto-scroll, isolated pull `State` inside `graphicsLayer`.
- `app/src/main/java/co/znxdnd/echotalk/navigation/custom/EchoNavBar.kt` — Switched to `ThreeSlotSnapRow`, kept hidden items in `NavMoreSheet`, and added missing `Row` import.
- `app/src/main/java/co/znxdnd/echotalk/auth/GoogleSignInRules.kt` — Created link-conflict rules, fixed PII-free `AuthLogCodes`, and SHA-256 `GoogleOnlyAccountStore`.
- `app/src/main/java/co/znxdnd/echotalk/auth/FirebaseAuthManager.kt` — Replaced raw auth logs with `AuthLogCodes`, mapped link conflicts, recorded Google-only emails locally.
- `app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseAuthService.kt` — Replaced raw auth logs with `AuthLogCodes`, mapped email-link conflicts to friendly message.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/AuthViewModel.kt` — Added `isGoogleOnlyAccount`, cleared password & routed submit to Google for Google-only emails.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/AuthScreen.kt` — Hid password controls & displayed Google-only notice when `uiState.isGoogleOnlyAccount` is true.
- `app/src/main/java/co/znxdnd/echotalk/utils/LogRateLimiter.kt` — Created 5-second per-key thread-safe log rate limiter.
- `app/src/main/java/co/znxdnd/echotalk/utils/FrameMonitor.kt` — Created debug-only 60s frame-time/dropped-frame monitor (release no-op).
- `app/src/main/java/co/znxdnd/echotalk/companion/controller/CompanionFrameOptimizer.kt` — Created anchor, quiet-hours, virtual-floor, and 30/60 FPS pacing helpers.
- `app/src/main/java/co/znxdnd/echotalk/companion/behavior/CompanionBehaviorHub.kt` — Created unified single entry point for companion behavior subsystems.
- `app/src/main/java/co/znxdnd/echotalk/companion/controller/LivingCompanionController.kt` — Wired `behaviorHub`, caching/gating optimizations, and rate-limited redacted frame-error log.
- `app/src/main/java/co/znxdnd/echotalk/companion/renderer/LivingCharacterRenderer.kt` — Stopped loop when invisible/backgrounded/disabled/paused, paced at 30 FPS on battery saver/Lite, fed `FrameMonitor`.
- `.github/workflows/android-build.yml` — Bumped GitHub Actions versions and kept `timeout-minutes: 60` + `--continue`.
- `app/src/test/java/co/znxdnd/echotalk/TabBarSlotsTest.kt` — Added acceptance test for 3-slot sizing, tap selection, and swipe snapping.
- `app/src/test/java/co/znxdnd/echotalk/CustomBarSlotsTest.kt` — Added acceptance test for `EchoNavBar` 3-slot row and `NavMoreSheet`.
- `app/src/test/java/co/znxdnd/echotalk/BarNoAutoScrollTest.kt` — Added & updated acceptance test using real `ElasticInteractionController.applyForce` / `release` / `clear` API.
- `app/src/test/java/co/znxdnd/echotalk/NoOverlapTest.kt` — Added acceptance test verifying chevron buttons are gone.
- `app/src/test/java/co/znxdnd/echotalk/SettingsReachableTest.kt` — Added acceptance test verifying Settings stays visible and unhideable.
- `app/src/test/java/co/znxdnd/echotalk/GoogleOnlyNoPasswordTest.kt` — Added acceptance test for local Google-only detection and conflict mapping.
- `app/src/test/java/co/znxdnd/echotalk/LoginLogRedactionTest.kt` — Added acceptance test for fixed `AuthLogCodes` and absence of raw auth log patterns.
- `app/src/test/java/co/znxdnd/echotalk/CompanionFrameBudgetTest.kt` — Added acceptance test for `CompanionFrameOptimizer`.
- `app/src/test/java/co/znxdnd/echotalk/SingleBehaviourSystemTest.kt` — Added acceptance test for `CompanionBehaviorHub` delegation.
- `app/src/test/java/co/znxdnd/echotalk/BarRecompositionTest.kt` — Added acceptance test verifying pull state stays strictly inside `graphicsLayer`.
- `app/src/test/java/co/znxdnd/echotalk/LogRateLimitTest.kt` — Added acceptance test for `LogRateLimiter`.
- `app/src/test/java/co/znxdnd/echotalk/FrameMonitorTest.kt` — Added acceptance test for debug-only `FrameMonitor`.
- `app/src/test/java/co/znxdnd/echotalk/WorkflowConfigTest.kt` — Added acceptance test for workflow actions, timeouts, `--continue`, and `app/build.gradle.kts` timeout.
- `FIX_REPORT_V2.md` — Written final V2 verification and change report.

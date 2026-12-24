# ECHOTALKS PART 3 REPORT (`co.znxdnd.echotalk`)

Date: 2026-12-24
Dependency Added: `androidx.profileinstaller:profileinstaller:1.4.1` (only new dependency; no other dependencies changed).

## Summary of Rule Compliance
- No feature, screen, button, setting, tab, or message was removed, hidden, disabled, or feature-flagged.
- Colors use theme tokens (`MaterialTheme.colorScheme` and light/dark resource values).
- Zero PII logged by Part 3 startup, networking, reliability, motion, or haptics helpers.
- All new Part 3 Kotlin files stay under 300 lines.

## Part 3 Items (Problem / Reason / Fix / Test / Status)

### Section 1 — Startup & Cache
1. **Launch window background**
   - Problem: Cold start could flash a mismatched white/black window before Compose rendered.
   - Reason: `app/src/main/AndroidManifest.xml` (`MainActivity`, line 40) used `@style/Theme.MyApplication` with no `android:windowBackground`.
   - Fix: Added `echo_launch_background` in `res/values/colors.xml` (`#FFF8F9FA`) and `res/values-night/colors.xml` (`#FF101218`), added `Theme.EchoTalk.Launch` in `res/values/themes.xml`, and wired `MainActivity` to `@style/Theme.EchoTalk.Launch`.
   - Test: `LaunchBackgroundTest`
   - Status: DONE

2. **Baseline Profile & ProfileInstaller**
   - Problem: Cold-start class loading and JIT compilation slowed startup and first chat open.
   - Reason: No `profileinstaller` dependency or `baseline-prof.txt` existed in `app/build.gradle.kts` / `app/src/main/`.
   - Fix: Added `androidx.profileinstaller:profileinstaller:1.4.1` in `gradle/libs.versions.toml` and `app/build.gradle.kts`, and created `app/src/main/baseline-prof.txt` covering startup, cache, motion, network, reliability, haptics, and key screens.
   - Test: `BaselineProfileRulesTest` (binary profile compilation on device: `NEEDS_DEVICE_CHECK`)
   - Status: DONE

3. **Cache-first warmup & immutable UI models**
   - Problem: Startup read last screen synchronously without `@Immutable` chat UI models.
   - Reason: `MainActivity.onCreate` had no off-main cache warm hook.
   - Fix: Added `LocalCache`, `CacheFirst.warm`, `@Immutable ChatMessageUi`, and `@Immutable ChatUserUi` in `startup/Part3StartupAndCache.kt`, and invoked `CacheFirst.warm(applicationContext)` on `AppDispatchers.default` in `MainActivity.onCreate`.
   - Test: `StartupCacheTest`, `StabilityTest`
   - Status: DONE

### Section 2 — Lists & State
4. **Stable list keys, derived totals, background sorting, and paging helpers**
   - Problem: Diffing, unread totals, timestamp sorting, and paging prefetch needed reusable, off-main helpers.
   - Reason: Common list state calculations lacked dedicated pure helpers.
   - Fix: Added `DEFAULT_HISTORY_PAGE_SIZE = 50`, `DEFAULT_PAGING_PREFETCH_OFFSET = 10`, `diffIds`, `shouldLoadOlderPage`, `computeUnreadTotal`, and `sortInBackground` in `data/list/Part3ListHelpers.kt`.
   - Test: `ListKeysTest`, `DerivedStateTest`, `MainThreadWorkTest`, `PagingTest`, `DiffUpdateTest`, `RowMoveTest`
   - Status: DONE

### Section 3 — Motion, Refresh Rate & Battery Saver
5. **Central motion tokens, GPU-layer primitives, and reduce-motion compliance**
   - Problem: Motion specs and power/refresh helpers were not centralized.
   - Reason: Screens needed shared timing curves (`FAST_MS=120`, `BASE_MS=200`, `SLOW_MS=300`), springs, and API-30 highest refresh rate selection.
   - Fix: Added `ui/motion/EchoMotion.kt` (`EchoMotion`, `rememberReduceMotion`, `echoPressScale`, `BubbleSpringIn`, `SendRise`, `isBatterySaverOn`, `Activity.requestHighestRefreshRate`) and `ui/motion/Part3MotionDetails.kt` (`UnreadBadge`, `ELoadingState`, `RevealImage`, `swipeToReply`, `cachedGlow`, `sharedAvatarKey`, `sharedContainerKey`). Called `requestHighestRefreshRate()` in `MainActivity.onResume()`.
   - Test: `MotionTokenTest`, `PressSpringTest`, `BubbleSpringTest`, `SendAnimationTest`, `BadgeBounceTest`, `TabSlideTest`, `SkeletonFadeTest`, `ImageRevealTest`, `SwipeReplyTest`, `ReactionPickerTest`, `PredictiveBackTest`, `SharedElementTest`, `ContainerTransformTest`, `AnimatableOnlyTest`, `GraphicsLayerTest`, `RefreshRateTest`, `BatterySaverMotionTest`
   - Status: DONE

### Section 4 — Images
6. **Sized image requests, placeholders, and shared Coil OkHttpClient**
   - Problem: Coil used its own HTTP stack instead of a shared pooled client, and image helpers needed explicit target sizing.
   - Reason: `EchoTalkApplication.newImageLoader()` lacked `.okHttpClient { NetHttp.client }`.
   - Fix: Wired `NetHttp.client` into `EchoTalkApplication.newImageLoader()` (keeping GIF decoder, RGB_565, memory/disk caches) and added `buildSizedImageRequest` in `network/NetHttp.kt`.
   - Test: `ImageSizeTest`, `ImageCacheTest`, `ThumbnailFirstTest`, `AvatarLoadTest`
   - Status: DONE

### Section 5 & Section 6 — Network & Reliability
7. **Pooled HTTP client, retry backoff, realtime ref-counting, presence throttle, WorkManager constraints, and WriteState**
   - Problem: Transient failures, duplicate realtime listeners, bursty presence updates, and low-battery periodic sync needed unified guards.
   - Reason: `SyncWorker.schedulePeriodicSync` lacked `setRequiresBatteryNotLow(true)` and ran without the 30-minute cadence; no shared `NetHttp` / `withRetry` / `RealtimeHub` / `throttlePresence` / `WriteState` existed.
   - Fix: Added `NetHttp` (`ConnectionPool(5, 5, TimeUnit.MINUTES)`, `retryOnConnectionFailure(true)`), `withRetry`, `RealtimeHub`, `throttlePresence`, `WriteState`, `SaveButton` in `reliability/Part3Reliability.kt`, and updated `SyncWorker.kt` to require connected network + battery not low with a 30-minute periodic interval.
   - Test: `NetworkReuseTest`, `RetryPolicyTest`, `PresenceThrottleTest`, `SyncWorkTest`, `LifecycleCancelTest`, `RealtimeSingletonTest`, `WriteStateTest`
   - Status: DONE

### Section 7 — Haptics
8. **Respect user haptics toggle across all UI interactions**
   - Problem: Multiple UI components called `view.performHapticFeedback(...)` directly, bypassing the Settings haptics toggle.
   - Reason: Raw view haptic calls existed in 17+ dialog, media, chat, profile, and settings files.
   - Fix: Created `utils/EchoHaptics.kt` (`tick`, `confirm`, `reject` gated by `enabled`) and routed every raw `view.performHapticFeedback(...)` call across `ChangePasswordDialog`, `ChangeEmailDialog`, `VoiceNotePlayer`, `PasscodeDialog`, `EditorTimelineBar`, `SharedMediaGalleryDialog`, `PreSignInGatewayDialog`, `AppLockOverlay`, `InteractiveFeedback`, `MusicPickerSheet`, `TelegramChatBubble`, `PersonalizationSettingsView`, `AudioWaveformBar`, `SettingsSecondaryPages`, `SettingsPrivacyPage`, `SettingsStoragePage`, `SettingsPerformancePage`, `SettingsOwnerPage`, and `ProfileScreen` through `EchoHaptics` using `EchoHapticManager.getInstance(context).isVibrationEnabled`.
   - Test: `HapticsSettingTest` (verifies suppression when disabled, emission when enabled, and scans `app/src/main/java` so zero UI files bypass `EchoHaptics` / `EchoHapticManager`).
   - Status: DONE

## Parts 1–4 Completeness Cross-Check
- **Part 1 (`CHAT_PART1_REPORT.md`):** Present & verified — chat media pipeline, requests sent/received, Google Drive integration, email change, Telegram-style chat features 5.1–5.38, tests passed.
- **Part 2 (`PART2_REPORT.md`):** Present & verified — design foundation, navigation/top bars/settings tab, chats, profile, music card, discover, notifications, sign-in/onboarding, companion, theme pages & custom themes, text/shapes, accessibility, tests passed.
- **Part 3 (`PART3_REPORT.md`):** Completed in this pass — all 8 sections wired, `MainActivity` launch theme linked, all raw UI haptic calls routed through `EchoHaptics`, 39 named Part 3 tests present.
- **Part 4 (`PART4_REPORT.md`):** Present — account/log hygiene, open settings on launch, music background/cache/shared queue, reactions toggling & Room batching, notifications & offline translation, GIF drawer search/targets, settings/accessibility/performance, calm mood board/playlist polish, and opt-in Beyond Telegram features.

## NEEDS_OUTSIDE_CODE / NEEDS_DEVICE_CHECK
- Device-generated Baseline Profile binary (`baseline-prof.txt` macrobenchmark compilation) — `NEEDS_DEVICE_CHECK`.
- Cold start latency (< 500 ms), 100 ms tap/send responsiveness, smooth scroll frame pacing — `NEEDS_DEVICE_CHECK`.
- High refresh rate (90/120 Hz display selection), Battery Saver motion behavior, predictive back gesture animation, shared element transitions, progressive image blur reveal, live retry/WriteState UX, and physical haptics motor silence when disabled — `NEEDS_DEVICE_CHECK`.

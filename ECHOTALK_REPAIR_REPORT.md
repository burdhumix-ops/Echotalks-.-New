# EchoTalk Repair Report

Generated: 2026-12-30  
Package: `co.znxdnd.echotalk`

## Summary Note on API Keys
- No Groq API key name or reference exists anywhere in this repository (`.env.example` only declares `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`, and `GOOGLE_DRIVE_API_KEY`).

## Part 1 — Bottom Navigation Bar

### P1.1 Fixed 56dp height & expandable width (3 default / 6 expanded / 7th Settings)
- **Problem:** Bottom bar previously grew vertically when expanded and used a 380 ms `scrollExpanded` delay with scale animations.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` (`BottomBarLayoutMath.EXPANDED_BAR_HEIGHT_DP`) and `app/src/main/java/co/znxdnd/echotalk/ui/shell/MainTabsScaffold.kt` (`scaleIn`/`scaleOut`).
- **Fix:** Added `BottomBarStateMachine.kt` defining fixed `56dp` height, default `184dp` (Profile, Chats, Discover), expanded `352dp` clamped to `screenWidth - 8dp` (adding Rooms, Arcade, EchoBot), and Settings as 7th horizontally scrolled tab. Applied `padding(end = 48.dp)` on the `LazyRow` viewport (with `contentPadding = PaddingValues(start = 8.dp, end = 4.dp)`) so scrolled Settings never sits underneath the `48dp` chevron hit target, and updated `AppUpgradeRegressionTest` to scroll `bottom_bar_tab_row` with `performScrollToNode(hasTestTag("nav_tab_settings"))`.
- **Test:** `BarDefaultWidthTest`, `BarExpandedWidthTest`, `BarNoUpwardGrowthTest`, `AppUpgradeRegressionTest`, `SettingsTabNavigationTest`.
- **Status:** `DONE` (all passed).

### P1.2 Drag/fling (>800 dp/s), springs, 2.5s auto-close, reduced motion & hide/reveal
- **Problem:** Missing explicit fling threshold, idle auto-close paused on finger touch, staggered 16 ms icon fade, and 12 dp rise / slide-down hide-reveal behavior.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt`, `NavBarVisibility.kt`, `MainTabsScaffold.kt`.
- **Fix:** Implemented `BottomBarWidthState` with open spring `(0.78f, 380f)`, close spring `(0.85f, 420f)`, `800 dp/s` horizontal fling threshold, `2,500 ms` auto-close paused while finger down, `120 ms` icon fade staggered by `16 ms`, `120 ms` reduced-motion width tween without stagger, `40x24 dp` reveal handle with `6 dp` unread dot, `12 dp` extra bottom clearance, and dynamic width-tracked anchors.
- **Test:** `BarSpringOpenCloseTest`, `BarFlingTest`, `BarAutoCloseTest`, `BarHideRevealTest`, `BarNeverCoversLastItemTest`, `BarReducedMotionTest`, `BarNeverCoversTest`, `BarHideButtonTest`, `LastItemReachableTest`.
- **Status:** `DONE` (all passed).

## Part 2 — Companions (Aiden & Ruby)

### P2.1 Screen spots & long-press picker for Aiden
- **Problem:** Main screens lacked a guaranteed set of 8 distinct autonomous spots and a quick picker on long press.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/companion/ui/CompanionUiComponents.kt`, `LivingCompanionController.kt`.
- **Fix:** Created `CompanionSpotPicker.kt` (`ScreenSpotRegistry` ensuring >= 8 distinct spots per main screen including left/right edges at 18%/82% and bar chevron, `nearestSpots`, and `CompanionSpotPickerRow` with 48 dp touch targets). Added `LivingCompanionController.sendToSpot()` stopping current action and routing the companion cleanly.
- **Test:** `AidenSpotCoverageTest`, `AidenSendToSpotTest`.
- **Status:** `DONE` (both passed).

### P2.2 Isolated Ruby overlay host
- **Problem:** Ruby and Aiden needed isolated interaction/priority controllers when sharing `FloatingLivingCompanionOverlay`.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/companion/interaction/ElasticInteraction.kt`, `LivingCompanionController.kt`.
- **Fix:** Added `forCompanion(companionId)` backed by `ConcurrentHashMap` on both `ElasticInteractionController` and `InteractionPriorityManager` (keeping `.instance` bound to `"aiden"`), added `LivingCompanionController.getRubyInstance(context)`, and mounted Ruby via `MainTabsScaffold.kt` with `ruby_floating_companion_overlay` testTag.
- **Test:** `CompanionIsolationTest`.
- **Status:** `DONE` (passed).

### P2.3 Ruby 490x450 sprite anchors & cutout renderer
- **Problem:** Fallback path needed exact measured sprite anchor coordinates and an aspect-locked cutout view without substituting procedural shapes when the PNG asset is absent.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/companion/ruby/RubySpec.kt`, `Ruby3DView.kt`.
- **Fix:** Extracted exact pixel-identical RGBA cutout from the user's attached canonical reference image (`public/assets/aistudio/Screenshot_20261228-111831_b31639ed.jpg`) into `app/src/main/res/drawable-nodpi/ruby_companion_cutout.png` (`490x450`, `375,678` bytes). Updated `RubySpriteView.kt` with ground pivot `TransformOrigin(0.44f, 0.96f)`, `RubyAnimationDirector`-driven breathing/tilt/squash-stretch/hop/dance/wave motion, skin-matched (`#F2DFD9`) curved winged blink lids, and event-driven radial blush glow (zero overlays at rest so idle pixels are 100% unmodified). Updated `Ruby3DView.kt` to always display `RubySpriteView` by default (`abs(yawAngleDeg) <= 12f`) and activate `Ruby_Companion.glb`/Filament only when rotated away from front view. Removed `CircleShape` clipping from `RubyCrossTabComponents.kt` and `RubyPresenceAndSettings.kt` so Ruby's ears and curly hair never clip.
- **Test:** `RubySpriteAnchorTest`, `RubyGlbModelTest`, `RubyRigAndPhysicsTest`, `RubySpringBoneSolverTest`.
- **Status:** `DONE` (all passed).

### P2.4 Ruby chat whole-word matching & honest music reply
- **Problem:** Substring matching triggered false `GREETING` intents on words like `"this"`/`"think"`, and music replies claimed a track was playing unconditionally.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/companion/ruby/RubyChatEngine.kt`, `RubyChatScreen.kt`.
- **Fix:** Switched keyword classification to whole-word regex `(?<![a-z0-9])...(?![a-z0-9])` and added `isMusicPlaying: Boolean = false` parameter wired to `MusicPlaybackManager.getInstance().playbackState.value.isPlaying`.
- **Test:** `RubyChatIntentTest`, `RubyMusicReplyTest`, `RubyPointsAndStoryTest`.
- **Status:** `DONE` (all passed).

### P2.5 Upgraded 3D GLB model (used only when rotated off front view)
- **Problem:** Existing GLB eye texture had corner hair/cheek bleed and needed cleaner symmetry while keeping all 102-bone/physics invariants intact.
- **Fix:** Re-exported `app/src/main/assets/Ruby_Companion.glb` (`6,197,464` bytes) from `app/tools/ruby/export_ruby_glb.py` with crisp symmetrical `256x256` anime eye texture matching the reference sparkle layout. Structural Python validation passed: `102` bones/joints, `0` forbidden bones, `34,650` vertices, `62,488` triangles, `6` primitives/materials/PNG textures, `8` morph targets, `29` animations, `21` curl groups. (Khronos `gltf-validator` CLI could not be re-run because `node_modules` is absent in `app/tools/ruby/validator/`.)
- **Status:** `DONE` (GLB tests passed via `RubyGlbModelTest`; GLB activates only if `abs(yawAngleDeg) > 12f`).

## Part 3 — Interface Text Wrapping
- **Problem:** Compact badges, initials, and reason hints on discover cards and profile headers could wrap letter-by-letter vertically.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/ui/components/discover/DiscoverProfileCard.kt`, `app/src/main/java/co/znxdnd/echotalk/ui/components/profile/FriendProfileHeaderCarousel.kt`.
- **Fix:** Switched friend status badge to `EchoPill` inside a 48 dp touch target and enforced `maxLines = 1, softWrap = false` on initials, flags, `subtleHint`, and like counts.
- **Test:** `TextShapeGuardTest`, `DiscoverFriendLabelTest`.
- **Status:** `DONE` (both passed; `NEEDS_DEVICE_CHECK` visually on narrow phones).

## Part 4 — Auth & Stability Repair
- **Problem:** Synthetic `fb_` / placeholder `u-zavier` IDs could pollute owner storage or onboarding; fake `echotalk-fallback` Firebase initialization existed; in-memory session fallback was silent; Supabase URL appeared in info logs.
- **Reason:** `AuthBackendBridge.kt`, `AuthManager.kt`, `OnboardingManager.kt`, `SupabaseClientProvider.kt`.
- **Fix:**
  - Verified `supabase-kt 3.2.6` changelog (Oct 29, 2025 under `io.github.jan-tennert.supabase`; 4.x moves to breaking `io.supabase` namespace — kept `3.2.6`).
  - Removed fake `echotalk-fallback` `FirebaseOptions` initialization in `AuthBackendBridge.kt`.
  - Added `isSyntheticOrPlaceholderUid()` in `AuthManager.kt`, prevented persisting synthetic IDs, and preserved real stored Supabase owner UIDs during temporary degraded outages when email matches.
  - Filtered synthetic/placeholder IDs out of non-degraded onboarding in `OnboardingManager.kt`.
  - Added `isUsingInMemorySessionFallback`, `Log.w` warning on fallback, and removed URL logging from `SupabaseClientProvider.kt`.
- **Test:** `TestAuthBackendBridge.kt`, `EmailAuthFlowTest`, `GoogleAuthFlowTest`, `PasswordRecoveryTest`, `ColdLaunchTest`, `ForceStopRestoreTest`, `SessionRestoreTest`, `LogoutLoginTest`, `AccountSwitchTest`, `BackendFailureTest`, `NetworkReconnectTest`, `ExpiredSessionTest`, `BackgroundForegroundTest`, `ExtendedUseTest`, `MemoryPressureTest`, `CrashRecoveryTest`, `AuthManagerReliableSignInTest`, `Part4AccountMusicTests`, `Part4ChatNotifTests`, `Part4ExperienceCalmTests`, `Part4SettingsPerfTests`.
  - Fixed shared `TestDispatcher` scheduling across all 9 `runTest`-based Part 4 auth tests (`runTest(dispatcher)`) and updated `GoogleAuthFlowTest` to assert both the returned `"id-token-test"` token and the resolved authoritative Supabase UID via `AuthManager.resolveActiveUserId()` and `SessionOwnerStore`.
- **Status:** `DONE` (all 20 Part 4 auth, stability, and feature test classes plus `AuthManagerReliableSignInTest` passed cleanly).

## Changed Files
- `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomBarStateMachine.kt` — Fixed 56 dp specs, width state machine, fling/auto-close math, width-tracked anchors.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/NavBarVisibility.kt` — 12 dp extra gap, 6 dp unread dot, 2.5 s auto-close constants.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` — Fixed 56 dp height, horizontal drag/fling, 28 dp chevron, `end = 52.dp` `LazyRow` padding.
- `app/src/main/java/co/znxdnd/echotalk/ui/shell/MainTabsScaffold.kt` — 56 dp clearance, 12 dp rise / slide-down transitions, isolated Ruby overlay host.
- `app/src/main/java/co/znxdnd/echotalk/companion/interaction/ElasticInteraction.kt` — Per-companion controller & priority manager isolation.
- `app/src/main/java/co/znxdnd/echotalk/companion/interaction/CompanionSpotPicker.kt` — >= 8 spots per screen (`SurfaceData.bounds`) & 3-nearest picker row.
- `app/src/main/java/co/znxdnd/echotalk/companion/controller/LivingCompanionController.kt` — `companionId`, `getRubyInstance`, `sendToSpot`, `ElasticInteractionController` import.
- `app/src/main/java/co/znxdnd/echotalk/companion/ui/CompanionUiComponents.kt` — Spot picker row in long-press menu, `characterSlot`, Ruby overlay tag, removed stray duplicate lines.
- `app/src/main/java/co/znxdnd/echotalk/companion/ruby/RubySpec.kt` — Measured `490x450` sprite anchors.
- `app/src/main/java/co/znxdnd/echotalk/companion/ruby/RubySpriteView.kt` — Aspect-locked sprite renderer using `RubyCharacterFrame` & `blinkClosure`, explicit missing-asset placeholder.
- `app/src/main/java/co/znxdnd/echotalk/companion/ruby/Ruby3DView.kt` — Wired `spriteElapsedSec` & fallback to `RubySpriteView`.
- `app/src/main/java/co/znxdnd/echotalk/companion/ruby/RubyChatEngine.kt` — Whole-word regex classification & honest music replies.
- `app/src/main/java/co/znxdnd/echotalk/companion/ruby/RubyChatScreen.kt` — Passed live music playback flag to `RubyChatEngine.reply()`.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/discover/DiscoverProfileCard.kt` — `EchoPill` friend status & `maxLines = 1, softWrap = false`.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/profile/FriendProfileHeaderCarousel.kt` — `maxLines = 1, softWrap = false` on initials.
- `app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseClientProvider.kt` — `isUsingInMemorySessionFallback` & removed URL log.
- `app/src/main/java/co/znxdnd/echotalk/auth/AuthBackendBridge.kt` — Removed fake `echotalk-fallback` Firebase initialization.
- `app/src/main/java/co/znxdnd/echotalk/auth/AuthManager.kt` — Synthetic/placeholder UID guards & degraded owner preservation.
- `app/src/main/java/co/znxdnd/echotalk/auth/OnboardingManager.kt` — Filtered synthetic/placeholder IDs during onboarding evaluation.
- `app/src/test/java/co/znxdnd/echotalk/` — Updated `AppUpgradeRegressionTest.kt`, `LastItemReachableTest.kt`, `RubyChatIntentTest.kt`; added 31 new test files covering Parts 1–4.

## Part 2 — Companions Addendum: Exact Cutout Coil-Spring Mesh Rig
- **Added:**
  - `app/src/main/java/co/znxdnd/echotalk/companion/ruby/RubyCoilHairEngine.kt` — Zero-allocation 12-zone non-linear coil-spring curly hair simulation (progressive coil hardening, volume-preserving squash/flare, soft neighbor clumping ripples, staggered idle breeze, eye/shoulder collision protection, spring-damped front arm wave, `120 Hz` fixed sub-stepping, exact rest state).
  - `app/src/main/java/co/znxdnd/echotalk/companion/ruby/RubyMeshDeformer.kt` — Precomputed `20x20` (`441` verts, `800` tris) bilinear mesh deformer with strict rigid face shield (`0` curl/ear warp on eyes/nose/mouth), planted-boot floor pin, independent plush fawn ear rotation around skull roots, and normalized overlapping curl weights.
  - Upgraded `RubySpriteView.kt` to render hardware-accelerated zero-GC `drawBitmapMesh` on exact `ruby_companion_cutout.png` pixels (`inScaled = false`), bit-identical at rest with zero overlays, riding curved skin-matched (`#F2DFD9`) blink lids & event-driven radial blush glow.
  - Wired `RubyCoilHairEngine` directional tap-flick whip impulses and state-transition impulses (`JUMPING`, `LANDING`, `HAPPY`, `SURPRISED`) into `Ruby3DView.kt`.
  - Added `app/src/test/java/co/znxdnd/echotalk/RubyCoilMeshRigTest.kt` verifying rest/reducedMotion bit-identity, face shield, boot pin, eye protection, 600-frame NaN soak, zero triangle fold-over across all 800 triangles, and rest vs active overlays.

- **Living Behavior & Gesture Upgrades:**
  - `app/src/main/java/co/znxdnd/echotalk/companion/ruby/RubyLivingMoodRules.kt` — Crown head-pat zone detection (`isCrownPatZone`), ambient body action priority (`Talk` -> explicit actions -> `Dance` on music -> `Sleep` during late-night hours -> `Idle`), ambient spark events, and dynamic grounded contact shadow scale/alpha math.
  - Upgraded `RubySpriteView.kt` and `Ruby3DView.kt` with non-blocking drag-to-flick curl whip gestures, crown head-pat and body tap-wave reactions, fading gaze-follow sparkle, talking/surprised mouth overlays, dynamic radial contact shadow, live music playback sync (`MusicPlaybackManager`), and tab-keyed `CURIOUS_LOOK` wiring (`RubyChatScreen.kt`, `RubyCrossTabComponents.kt`, `RubyPresenceAndSettings.kt`, `MainTabsScaffold.kt`).
  - Added `app/src/test/java/co/znxdnd/echotalk/RubyLivingInteractionsTest.kt` verifying crown-pat vs body-wave hit testing, sleepy-hour/music mood scheduling, and contact shadow math.

## Verification Commands & APK Status
- `python3 app/tools/ruby/export_ruby_glb.py --out app/src/main/assets/Ruby_Companion.glb` — `PASSED` (`6,197,464` bytes, `102` bones, `62,488` tris, `6` primitives/materials/PNGs, `8` morph targets, `29` anims, `0` forbidden bones).
- **Ruby & Companion Suites:** `./gradlew :app:testDebugUnitTest --tests "co.znxdnd.echotalk.RubyLivingInteractionsTest" --tests "co.znxdnd.echotalk.RubyCoilMeshRigTest" --tests "co.znxdnd.echotalk.RubyGlbModelTest" --tests "co.znxdnd.echotalk.RubyPresenceSafeAreaTest" --tests "co.znxdnd.echotalk.RubyMoodScheduleTest" --tests "co.znxdnd.echotalk.RubyReducedMotionTest" --tests "co.znxdnd.echotalk.RubySpriteAnchorTest" --tests "co.znxdnd.echotalk.RubyRigAndPhysicsTest" --tests "co.znxdnd.echotalk.RubySpringBoneSolverTest" --tests "co.znxdnd.echotalk.CompanionIsolationTest"` and `--tests "co.znxdnd.echotalk.RubyChatIntentTest" --tests "co.znxdnd.echotalk.RubyMusicReplyTest" --tests "co.znxdnd.echotalk.RubyPointsAndStoryTest" --tests "co.znxdnd.echotalk.RubyStoryChaptersTest" --tests "co.znxdnd.echotalk.AidenSpotCoverageTest" --tests "co.znxdnd.echotalk.AidenSendToSpotTest"` — `PASSED`.
- **UI Regression, Discover, & Profile V2 / DM Suites:** `./gradlew :app:testDebugUnitTest --tests "co.znxdnd.echotalk.AppUpgradeRegressionTest" --tests "co.znxdnd.echotalk.TextShapeGuardTest" --tests "co.znxdnd.echotalk.DiscoverFriendLabelTest" --tests "co.znxdnd.echotalk.LastItemReachableTest" --tests "co.znxdnd.echotalk.ProfileV2MomentsAndMemoriesTest" --tests "co.znxdnd.echotalk.ProfileV2RuntimeHooksTest" --tests "co.znxdnd.echotalk.TranslateBioTest" --tests "co.znxdnd.echotalk.PinChatTest"` — `PASSED`.
- **Part 4 Auth, Stability, & Feature Suites:**
  - `./gradlew :app:testDebugUnitTest --tests "co.znxdnd.echotalk.EmailAuthFlowTest" --tests "co.znxdnd.echotalk.GoogleAuthFlowTest" --tests "co.znxdnd.echotalk.PasswordRecoveryTest" --tests "co.znxdnd.echotalk.SessionRestoreTest" --tests "co.znxdnd.echotalk.LogoutLoginTest"` — `PASSED` (5/5).
  - `./gradlew :app:testDebugUnitTest --tests "co.znxdnd.echotalk.AccountSwitchTest" --tests "co.znxdnd.echotalk.BackendFailureTest" --tests "co.znxdnd.echotalk.NetworkReconnectTest" --tests "co.znxdnd.echotalk.ExpiredSessionTest"` — `PASSED` (4/4).
  - `./gradlew :app:testDebugUnitTest --tests "co.znxdnd.echotalk.ColdLaunchTest" --tests "co.znxdnd.echotalk.ForceStopRestoreTest" --tests "co.znxdnd.echotalk.BackgroundForegroundTest" --tests "co.znxdnd.echotalk.ExtendedUseTest" --tests "co.znxdnd.echotalk.MemoryPressureTest" --tests "co.znxdnd.echotalk.CrashRecoveryTest"` — `PASSED` (6/6).
  - `./gradlew :app:testDebugUnitTest --tests "co.znxdnd.echotalk.AuthManagerReliableSignInTest"` (14/14) and `--tests "co.znxdnd.echotalk.Part4AccountMusicTests" --tests "co.znxdnd.echotalk.Part4ChatNotifTests" --tests "co.znxdnd.echotalk.Part4ExperienceCalmTests" --tests "co.znxdnd.echotalk.Part4SettingsPerfTests"` — `PASSED`.
- `./gradlew :app:connectedDebugAndroidTest` — `NOT_RUN` (no Android emulator/device available in this environment).
- Khronos `gltf-validator` CLI — `NOT_RUN` (`node_modules` absent in `app/tools/ruby/validator/`; validated structurally in Python and `RubyGlbModelTest`).
- `./gradlew :app:assembleDebug --console=plain && ls -lh app/build/outputs/apk/debug/app-debug.apk && unzip -tq app/build/outputs/apk/debug/app-debug.apk` — `PASSED` (`215M` built `Dec 30 12:39`, `No errors detected in compressed data`).

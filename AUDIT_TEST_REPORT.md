# EchoTalks Audit & CI Determinism Test Report

**Status:**
- **Android Unit & Robolectric Suite:** **VERIFIED PASSING — 90 classes, 556 tests, 0 failures, 0 errors, 0 skipped (52s in a single shared JVM)** via `./gradlew :app:testDebugUnitTest --continue`.
- **Supabase Migration & Edge Config:** Local files reconciled and scrubbed (`0023_schema_reconciliation_and_appeals.sql`, scrubbed `link_zavier_owner.sql`, synced `supabase/config.toml` and `docs/SUPABASE_SETUP.md`). Live remote push/apply remains **`NEEDS_REMOTE_VERIFY`** (see `/MIGRATION_AUDIT.md`).

**Verification Commands:**
```bash
./gradlew :app:testDebugUnitTest --continue
./gradlew --no-daemon assembleDebug
```

---

## 1. Root Cause of `AppNotIdleException` (Cross-Test Compose Leak)

1. **Stuck `AndroidUiDispatcher` / `GlobalSnapshotManager` Static State (`forkEvery = 0`):**
   - In Robolectric `4.16.1` with Compose BOM `2024.09.00` (Compose UI `1.7.0`), `RobolectricIdlingStrategy.runUntilIdle()` spun ~2.15M times for 60s and threw `AppNotIdleException` with `hadSnapshotChanges = true` while `hadRecomposerChanges`, `hadAwaitersOnMainClock`, `hadPendingSetContent`, and `hadPendingMeasureLayout` were all `false`.
   - Cause: resetting the Looper `MessageQueue` between tests dropped `AndroidUiDispatcher.dispatchCallback`, leaving `AndroidUiDispatcher.scheduledTrampolineDispatch = true` and `GlobalSnapshotManager.sent = true`. Subsequent `mutableStateOf` / `mutableStateListOf` writes never triggered `Snapshot.sendApplyNotifications()`, stalling `ComposeIdlingResource.isIdleNow()` indefinitely—even on tests that never called `composeRule.setContent`.
2. **Background Thread Compose State Mutation in `MainActivity.onCreate()`:**
   - The deferred startup coroutine on `AppDispatchers.default` invoked `applyFeedbackSettings(...)` (which mutates `EchoAnimations` snapshot state) off the main dispatcher.
3. **Uncontrolled Dispatchers, Motion Loops & Singletons:**
   - Infinite Compose animations, frame loops, and global registries/singletons leaked across tests before `AppDispatchers`, `MotionTestHooks`, and `RobolectricTestCleanup` were wired.

---

## 2. Fixes Applied & Verified

- **Test Harness (`app/src/test/java/co/znxdnd/echotalk/RobolectricTestCleanup.kt`):**
  - Added `repairComposeSnapshotPipeline()`, which drains queued trampoline work on `AndroidUiDispatcher.Main`, clears stuck `scheduledTrampolineDispatch`, `scheduledFrameDispatch`, and `GlobalSnapshotManager.sent` flags, and flushes `Snapshot.sendApplyNotifications()` in `setUpDeterministicTest()`, `tearDownDeterministicTest()`, and `settleComposeAndCoroutines()`.
  - Resets `MotionTestHooks`, `EchoAnimations` flags, theme, physics/interaction registries, auth singletons, and `EchoTalkRepository` deterministically while keeping `Dispatchers.Main` on Android's real Main Looper.
- **Production Main-Thread Safety (`app/src/main/java/co/znxdnd/echotalk/MainActivity.kt`):**
  - Wrapped the deferred `applyFeedbackSettings(...)` call inside `withContext(AppDispatchers.main)`.
- **Navigation, Vault Appeals & PhotoEditor Guardrails:**
  - `QuickExploreSheet.kt`, `AdaptiveNavigationRail.kt`, `BottomNavBar.kt`, `TopBar.kt`, `MainActivity.kt`: unified tab ordering, scroll hint chevrons, Quick Explore Hub, `48.dp` touch targets, and M3 semantic badge colors.
  - `VaultReasonCodes.kt`, `SupabaseSocialRepository.kt`, `VaultViewModel.kt`, `VaultAppealCard.kt`, `VaultQueueScreen.kt`: end-to-end Vault Appeals queue and decision flow.
  - `PhotoEditorDialog.kt`: skips infinite `CircularProgressIndicator` when `EchoAnimations.isMotionReduced()`.
  - `ExperienceSettingsRepository.kt`: routes background I/O through `AppDispatchers.io`.
- **Supabase Reconciliation & Docs (`NEEDS_REMOTE_VERIFY` for remote push):**
  - Created `supabase/migrations/0023_schema_reconciliation_and_appeals.sql` (reconciling `0013`–`0018`, `0021` discovery column grants, `search_path` hardening, and `vault_list_appeals` / `vault_decide_appeal` RPCs).
  - Scrubbed literal password, personal emails, and static UUID from `supabase/scripts/link_zavier_owner.sql`.
  - Synced all 19 Edge Functions in `supabase/config.toml` and updated `docs/SUPABASE_SETUP.md` and `MIGRATION_AUDIT.md`.

---

## 3. Verified Full Unit Test Results

Single shared JVM run (`./gradlew :app:testDebugUnitTest --continue`):

| Metric | Result |
|---|---|
| Test classes executed | **90** |
| Total tests executed | **556** |
| Failures | **0** |
| Errors | **0** |
| Skipped | **0** |
| Wall-clock time | **52s** |

Previously failing classes (all passing with 0 failures / 0 skipped):
- `EchoTalkUpgradeVerificationTest` (10/10)
- `LivingCharacterEmotionInteractionTest` (7/7)
- `LivingCompanionSystemTest` (10/10)
- `MainActivityLaunchTest` (10/10)
- `PhotoEditorAndViewOnceUiTest` (3/3)
- `PhysicalWorldCompanionTest` (12/12)
- `SafetyVaultTest` (9/9)
- `SupabaseBackendTest` (32/32)
- `ExampleRobolectricTest` (81/81)
- `ThreeScreensPolishUiTest` (3/3)

Temporary diagnostic test (`ZDiagIdleTest.kt`) was deleted after isolating the root cause.

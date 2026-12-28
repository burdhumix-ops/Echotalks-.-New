# Aiden 3D Character Implementation Report

Execution order followed: **A → B → D → E → C**. Existing 2D companion code and behavior remain intact and active by default. No shell commands, Blender runs, builds, or test executions were claimed.

## Dependency Added

- `io.github.sceneview:sceneview:2.3.0` (`gradle/libs.versions.toml` and `app/build.gradle.kts`).
- **Rationale:** Project pins Kotlin `2.2.10`, AGP `9.1.1`, `compileSdk 36.1`, and `minSdk 24`. SceneView `4.x` requires Kotlin `2.3+` and `compileSdk 37`; `2.3.0` matches Kotlin `2.2.10` and `minSdk 24` without altering the project toolchain group.
- **Note (NEEDS_DEVICE_CHECK):** SceneView `2.3.0` bundles Filament native libraries built for 4 KB page alignment. Validate target device/Play Store 16 KB alignment requirements before release, or plan a separate Kotlin `2.3` + `compileSdk 37` + SceneView `4.x` upgrade later.

## Model Renames

- `Aiden_Chubby` → `Aiden_Kid` (~1.15 m, ordinary clothed child form, non-sexual).
- `Aiden_Slim` → `Aiden_Adult` (~1.75 m, ordinary clothed age-25 adult form, non-sexual).
- Prior attached prototype scripts (`build_aiden_kid.py` / `build_aiden_adult.py`) were not reused because they relied on primitive spheres, rigid single-bone eyes, 53-bone non-matching rigs, and an unrequested muscular anatomy layer.

## Stage Summary (Method: Reason → Problem → Fix → Test)

### Stage A — Blender 4.x Pipeline (`build_aiden.py`)
- **REASON:** No Blender 4.x `bpy` generator existed for sculpted glTF/GLB assets on a unified 50-bone rig.
- **PROBLEM:** Old prototype scripts produced primitive, unblended geometry with rigid eye/mouth parts and mismatched bones.
- **FIX:** Added `build_aiden.py` generating `Aiden_Kid.glb` and `Aiden_Adult.glb` with 50-bone `AidenRig`, sculpted `subdivisions=5` icosphere head, radial iris shader mapped across X/Z, 3D eyelids/brows/lips, Bezier helical red-auburn curls, normalized ≤4-weight auto-skinning, isolated per-finger weights, 6 shape keys, NLA animations (`Idle`, `Wave`, `Dance`, `Climb`, `GrowthScene`, finger poses), and self-checks.
- **TEST:** `KidFingerTest`, `AdultFingerTest`, plus Blender `--preview` (**NEEDS_DEVICE_CHECK**).

### Stage B — SceneView Integration & Character Settings
- **REASON:** App had only the 2D procedural `LivingCharacterCanvas` and no optional GLB viewer or 3D switches.
- **PROBLEM:** Users could not opt into 3D Aiden or pause story growth before it occurred.
- **FIX:** Added `sceneview:2.3.0`, persisted `use3DAiden`/`keepKidAiden`/`aidenStoryStartedAtMillis`/`aidenGrownAlready` in `SettingsDataStore.kt`, created `AidenFaceController.kt`, `Aiden3DView.kt` (shared camera framing, 60 fps morph cap, lifecycle release, safe 2D fallback), `Aiden3DSettingsCard.kt` (switches off by default), and wired them into `CustomizationCenter.kt` and `CompanionStudioDialog` in `CompanionUiComponents.kt`.
- **TEST:** Runtime verification (**NEEDS_DEVICE_CHECK**).

### Stage D — Story-Driven Growth Clock
- **REASON:** Growth timing lacked a pure clock isolated from chat or social interactions.
- **PROBLEM:** Stage transitions could not be deterministically evaluated or persisted across local DataStore and account preferences.
- **FIX:** Added pure-Kotlin `AidenStory.kt` (`KID` and `ADULT` only, 60-day clock, no Android imports, no chat/friend/gift inputs) and `AidenStoryStore.kt` syncing with `SettingsDataStore` and `/users/{uid}/preferences/aiden_story`.
- **TEST:** `AidenStoryTest`, `AidenStageInputTest`.

### Stage E — Verification Tests
- **REASON:** New story, finger isolation, and character safety constraints required automated checks.
- **PROBLEM:** No unit tests checked day 59/60 growth, signature purity, finger bone isolation, or blocked terms.
- **FIX:** Added `AidenStoryTest.kt`, `AidenStageInputTest.kt`, `KidFingerTest.kt`, `AdultFingerTest.kt`, and `AgeSafetyTest.kt`.
- **TEST:** Run `./gradlew :app:testDebugUnitTest` (**NEEDS_DEVICE_CHECK**).

### Stage C — Reports
- Added `SAMPLE_CHECKS.md` and `AIDEN_3D_REPORT.md`.

## Changed & Created Files

- `build_aiden.py` — Blender 4.x procedural pipeline exporting `Aiden_Kid.glb` and `Aiden_Adult.glb`.
- `gradle/libs.versions.toml` — Added `sceneview = "2.3.0"` version and library alias.
- `app/build.gradle.kts` — Added `implementation(libs.sceneview)`.
- `app/src/main/java/co/znxdnd/echotalk/data/local/SettingsDataStore.kt` — Added 3D and story preference keys/setters.
- `app/src/main/java/co/znxdnd/echotalk/companion/ui/AidenFaceController.kt` — Blink/smile morph-weight controller.
- `app/src/main/java/co/znxdnd/echotalk/companion/ui/Aiden3DView.kt` — SceneView 2.3.0 composable with 2D fallback.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part6/Aiden3DSettingsCard.kt` — `"Use 3D Aiden"` and `"Keep Kid Aiden"` switches.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part6/CustomizationCenter.kt` — Mounted `Aiden3DSettingsCard` on Character settings page.
- `app/src/main/java/co/znxdnd/echotalk/companion/ui/CompanionUiComponents.kt` — Wired optional `Aiden3DView` inside `CompanionStudioDialog` (2D stays default).
- `app/src/main/java/co/znxdnd/echotalk/companion/story/AidenStory.kt` — Pure Kotlin 60-day `KID`/`ADULT` story clock.
- `app/src/main/java/co/znxdnd/echotalk/companion/story/AidenStoryStore.kt` — DataStore + Firestore account preference sync.
- `app/src/test/java/co/znxdnd/echotalk/AidenStoryTest.kt` — Unit tests for day 59/60, keepKid, grownAlready, and GrowthScene.
- `app/src/test/java/co/znxdnd/echotalk/AidenStageInputTest.kt` — Reflection check proving zero social/action parameters on `stageFor`.
- `app/src/test/java/co/znxdnd/echotalk/KidFingerTest.kt` — Checks 15 finger bones/hand and isolated weights for `Aiden_Kid`.
- `app/src/test/java/co/znxdnd/echotalk/AdultFingerTest.kt` — Checks 15 finger bones/hand, height cap, and isolated weights for `Aiden_Adult`.
- `app/src/test/java/co/znxdnd/echotalk/AgeSafetyTest.kt` — Checks only KID/ADULT exist and no blocked or gender terms appear.
- `SAMPLE_CHECKS.md` — Expected Blender outputs and device verification checklist.
- `AIDEN_3D_REPORT.md` — This implementation report.

## NEEDS_DEVICE_CHECK Summary

- Execute `build_aiden.py` in Blender 4.x with `--preview` and place generated GLBs in `app/src/main/assets/models/`.
- Inspect `aiden_kid_preview.png` and `aiden_adult_preview.png` visually for sculpt quality, curl clearance, and clothing fit.
- Run `./gradlew :app:compileDebugKotlin` and the 5 new unit tests in Android Studio / local terminal.
- Confirm SceneView `2.3.0` rendering, morph weight order, lifecycle release, 60 fps cap, shared camera framing, and 16 KB page alignment on a real device/emulator.
- Confirm `"Full name: Nurmi Aiden"` appears only on Character settings and nowhere else.

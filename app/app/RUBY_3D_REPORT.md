# Ruby 3D Companion — Production GLB & Android Integration Report

**Package:** `co.znxdnd.echotalk`
**Companion:** Ruby (`Companion`, age 24, strictly local — zero server/Firestore writes, zero network calls, zero private-message inspection; Aiden and all existing companions remain intact).

---

## 1. Root Cause of Prior Incomplete Integration & Resolution

1. **Missing Binary GLB Asset:** `blender` is not installed in the container, so `app/tools/ruby/build_ruby_3d.py` could not run here, leaving `app/src/main/assets/Ruby_Companion.glb` ungenerated and forcing `Ruby3DView.kt` into fallback rendering.
   - **Resolution:** Added zero-dependency glTF 2.0 / `.glb` exporter `app/tools/ruby/export_ruby_glb.py` and executed it offline to produce the production asset `app/src/main/assets/Ruby_Companion.glb` (`6,096,204` bytes).
2. **Skeletal Transform Write-Back Gap in `Ruby3DView.kt`:** Previously `Ruby3DView` only pushed morph weights and called `animator.updateBoneMatrices()` without writing `RubyAnimationDirector`'s live 102-bone body, eye/lid/brow/jaw, 3-bone plush fawn ear, or 21 curly hair chain rotations into Filament's `TransformManager`. Also Robolectric tests would crash with `UnsatisfiedLinkError` on `rememberEngine()` once the `.glb` asset existed.
   - **Resolution:** Added `RubyFilamentRigBinder.kt` (zero per-frame allocations inside `Scene.onFrame`), wired it in `Ruby3DView.kt`, and added `canUseFilamentRuntime()` so Robolectric falls back cleanly without crashing while Android hardware loads and renders `Ruby_Companion.glb` via SceneView `2.3.0` + Filament `1.56.0`.

---

## 2. Geometry, Rig & Khronos glTF 2.0 Validation Results

- **Tooling:** Official Khronos `gltf-validator` (`2.0.0-dev.3.10`, Apache-2.0) via `app/tools/ruby/validator/validate_ruby_glb.mjs` -> report stored at `app/tools/ruby/ruby_gltf_validation_report.json`.
- **Validation Output:** `numErrors: 0`, `numWarnings: 0`, `numInfos: 0`, `numHints: 0`, `issues: []`.
- **Asset Metrics (`app/src/main/assets/Ruby_Companion.glb`):**
  - File Size: `6,096,204` bytes
  - Geometry: `34,650` vertices, `62,488` triangles (within `RubySpec.MIN_TRIANGLES..MAX_TRIANGLES` = `40,000..70,000`)
  - Hair Curls: `120` sculpted corkscrew curls across crown (`12`), front fringe + temple spirals (`14`), sides (`30`), and complete rear/back (`64`)
  - Ears: Soft plush horizontal warm-brown fawn/animal ears (`#966941` outer, golden-tan concave inner fur, rounded tips, lower tuft — **not** elf ears) rigged with `LeftEarRoot/Middle/Tip` & `RightEarRoot/Middle/Tip`
  - Adult Outfit: Charcoal V-neck tunic + 3-fold grey skirt + white sleeve cuff on right arm + cream mitten hands + black boots (`RubySpec.isAdultNonUniformOutfit() == true`)
  - Skeleton (`Ruby_Rig`): Exact `102` bones (`24` simplified body matching `RUBY_ROOT -> CHARACTER_ROOT -> PELVIS/...` with zero finger/toe/wrist/UpperChest bones + `7` facial bones + `6` ear bones + `Ruby_Hair_Root` + `Scalp_Base` + `21 x 3` hair chain bones)
  - Materials & Textures: `6` PBR materials + `6` embedded RGBA PNG textures (`Hair`, `Skin`, `FawnEar`, `Eyes`, `Outfit`, `FaceAccents`)
  - Facial Blendshapes: `8` morph targets (`Blink`, `SmileOpen`, `BrowRaise`, `BrowFrown`, `Squint`, `MouthO`, `MouthTalk`, `Blush`)
  - Named glTF Animation Clips: `29` clips including all `21` coordinated `RubyAnimState` cycles plus `Wave`, `Hop`, `Dance`, `Stretch`, `Read`, `EarTwitch`, `EarPerk`, `EarDroop`, `EarFlutter`

---

## 3. Android Runtime Architecture & Animation Coverage

- `RubySkeletonRig.kt`: Canonical `102`-bone hierarchy & `21` hair curl groups (`9` back-hair groups).
- `RubyAnimationDirector.kt`: Single coordinated state machine driving all `21` states (`IDLE`, `WALKING`, `RUNNING`, `SITTING`, `SLEEPING`, `CRAWLING`, `CLIMBING`, `LOOKING_AROUND`, `LISTENING`, `CURIOUS`, `BLINKING`, `TALKING`, `HAPPY`, `SHY`, `WAKING`, `SURPRISED`, `INTERACTING`, `JUMPING`, `FALLING`, `LANDING`, `RECOVERY`), including `JUMPING -> FALLING -> LANDING -> IDLE` sequencing.
- `RubyHairAndEarPhysics.kt` & `RubySpringBoneSolver.kt`: Fixed-timestep (`1/60s`) critically damped spring + Verlet collider solver across all 21 curl chains and 3-bone ear chains.
- `RubyFaceAndBlush.kt`: 8-morph facial rig + event-driven feathered cheek blush (`RubyBlushController`) that never blushes idly.
- `RubyPhysicsRecovery.kt`: NaN/Infinity sanitization, joint clamp bounds, collision clamping, stuck-state recovery, and pause/reactivation rest reset.
- `RubyFilamentRigBinder.kt`: Binds all `102` GLB bone entities from `FilamentInstance.asset` via `TransformManager` (`openLocalTransformTransaction` / `commitLocalTransformTransaction`), drives morph weights, and calls `animator.updateBoneMatrices()`.
- `Ruby3DView.kt`: SceneView `2.3.0` integration with foreground/visibility pausing, per-surface FPS budgeting (`60 / 30 / 15`), reduced-motion support, clean disposal, and `canUseFilamentRuntime()` Robolectric guard.

---

## 4. Verification Summary

- **GLB Export & Khronos Validation:**
  - `python3 app/tools/ruby/export_ruby_glb.py --out app/src/main/assets/Ruby_Companion.glb` -> exit `0`
  - `node app/tools/ruby/validator/validate_ruby_glb.mjs app/src/main/assets/Ruby_Companion.glb app/tools/ruby/ruby_gltf_validation_report.json` -> exit `0` (`0` errors, `0` warnings, `0` infos, `0` hints)
- **Unit & Robolectric Tests:**
  - `./gradlew :app:testDebugUnitTest --tests "co.znxdnd.echotalk.Ruby*"` -> `BUILD SUCCESSFUL` (all 16 Ruby test suites passed including `RubyGlbModelTest` and `RubyRigAndPhysicsTest`)
  - `./gradlew :app:testDebugUnitTest --tests "co.znxdnd.echotalk.TwoPaneLayoutTest" --tests "co.znxdnd.echotalk.SearchEmptyTest" --tests "co.znxdnd.echotalk.LongPressOptionsTest" --tests "co.znxdnd.echotalk.BackStackTest" --tests "co.znxdnd.echotalk.TabItemActionsTest"` -> `BUILD SUCCESSFUL`
- **APK Build & Packaging Check:**
  - `./gradlew :app:assembleDebug` -> `BUILD SUCCESSFUL`
  - `unzip -l app/build/outputs/apk/debug/app-debug.apk | grep Ruby_Companion.glb` -> `6096204  assets/Ruby_Companion.glb` confirmed inside APK
  - `unzip -tq app/build/outputs/apk/debug/app-debug.apk` -> `No errors detected`
- **NEEDS_DEVICE_CHECK (Not Run in Cloud Container):**
  - Live visual rendering, shader lighting, touch-to-wave framing, and 60fps spring-bone motion on physical Android GPU / Android Emulator (container has no ADB/emulator access).
  - Re-exporting from `app/tools/ruby/build_ruby_3d.py` in Blender 4.x (Blender binary is not installed in container).

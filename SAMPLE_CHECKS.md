# Aiden 3D Pipeline — Sample Checks

All checks below are marked **NEEDS_DEVICE_CHECK** because Blender and the Android runtime cannot be executed inside this workspace.

## 1. Run the Blender 4.x Pipeline

```bash
blender --background --python build_aiden.py -- --preview --out ./app/src/main/assets/models
```

Expected console output (approximate triangle counts and byte sizes — **NEEDS_DEVICE_CHECK**):

```text
[CHECK OK] Aiden_Kid: bones=50 keys=6 tris=~45000-68000 bytes=<15728640
[CHECK OK] Aiden_Adult: bones=50 keys=6 tris=~45000-68000 bytes=<15728640
```

Outputs created when the user runs the script:
- `app/src/main/assets/models/Aiden_Kid.glb` (~1.15 m standing height)
- `app/src/main/assets/models/Aiden_Adult.glb` (~1.75 m standing height)
- `aiden_kid_preview.png` and `aiden_adult_preview.png` (when `--preview` is passed)

## 2. Geometry & Rig Checklist (NEEDS_DEVICE_CHECK)

- `AidenRig` contains exactly **50 bones**: 20 core (`Root` through `Foot_R`) + 30 finger bones (15 per hand: `Thumb`, `Index`, `Middle`, `Ring`, `Pinky`, segments `1..3`, sides `L`/`R`).
- Head mesh uses an icosphere (`subdivisions=5`) sculpted with Gaussian offsets (brow ridge, recessed sockets, cheeks, nose bridge/tip/nostrils, upper/lower lips, chin, jaw, ears) plus `Subsurf` level 1 and smooth shading.
- Eyeballs use radial iris/pupil/sclera material with cornea roughness `0.05`.
- Hair uses 48 (`Aiden_Kid`) / 58 (`Aiden_Adult`) Bezier helical red-auburn curls converted to mesh (bevel `0.006`, resolution `4`, roughness `0.6`), kept clear of the face.
- Skin material uses `Principled BSDF` (`Roughness = 0.5`, `Subsurface Weight = 0.05`, subtle procedural tone variation).
- Shape keys present on `Aiden_Head`: `Basis`, `Blink`, `Smile`, `Open`, `BrowRaise`, `BrowFrown`.
- Skin weights normalized to sum `1.0`, maximum 4 bone influences per vertex; face accessories bound `1.0` to `Head`; finger segments bound exclusively to their matching finger bone.
- Animations exported as NLA tracks: `Idle`, `Wave`, `Dance` (8 bars @ 120 BPM = 384 frames @ 24 fps), `Climb`, `GrowthScene` (3s = 72 frames @ 24 fps), `Fingers_Open`, `Fingers_Fist`, `Fingers_Point`, `Fingers_Wave`.
- Both models are non-sexual and wear ordinary clothing. No intermediate age form exists.

## 3. Android Unit & Runtime Checks (NEEDS_DEVICE_CHECK)

1. Verify tests compile and pass locally:
   `./gradlew :app:testDebugUnitTest --tests "co.znxdnd.echotalk.AidenStoryTest" --tests "co.znxdnd.echotalk.AidenStageInputTest" --tests "co.znxdnd.echotalk.KidFingerTest" --tests "co.znxdnd.echotalk.AdultFingerTest" --tests "co.znxdnd.echotalk.AgeSafetyTest"`
2. Confirm `"Use 3D Aiden"` and `"Keep Kid Aiden"` default to OFF on Character settings, and `"Full name: Nurmi Aiden"` appears only on Character settings.
3. With GLBs absent, enable `"Use 3D Aiden"` and confirm `Aiden3DView` safely falls back to the 2D `LivingCharacterCanvas`.
4. With exported GLBs placed in `app/src/main/assets/models/`, confirm:
   - Single camera frames both `1.15 m` Kid and `1.75 m` Adult cleanly.
   - Only one model is loaded at a time and memory releases when backgrounded.
   - Blink/smile morph weights animate smoothly (capped at 60 fps).
   - Switching apps pauses rendering cleanly.
   - Day 60 plays `GrowthScene` once and persists `aidenGrownAlready = true`.

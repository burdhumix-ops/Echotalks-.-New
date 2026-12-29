# Third-Party Notices — EchoTalk Ruby 3D Pipeline

The EchoTalk offline Ruby 3D export and validation pipeline uses the following external open-source packages and technical specifications:

1. **KhronosGroup `gltf-validator` (`2.0.0-dev.3.10`)**
   - Source: https://github.com/KhronosGroup/glTF-Validator (npm package `gltf-validator`)
   - License: Apache License 2.0 (`app/tools/ruby/validator/node_modules/gltf-validator/LICENSE`)
   - Usage: Development-time schema, accessor, skinning, morph target, animation, and binary buffer validation of `app/src/main/assets/Ruby_Companion.glb` (not bundled inside the Android APK).

2. **VRM Consortium `VRMC_springBone-1.0` & VRM 1.0 Spring Bone Spec (Reference Mechanics)**
   - Source: https://github.com/vrm-c/vrm-specification
   - License: MIT License (technical algorithm & collider math reference)
   - Usage: Conceptual model for Verlet inertia, sphere/capsule collider deflection (`RubySpringBoneSolver.kt`), and stiffness/drag calibration on Ruby's 21 curly hair chains and 3-bone plush fawn ears.

3. **Khronos glTF 2.0 Specification & Blender glTF 2.0 Exporter Documentation**
   - Source: https://registry.khronos.org/glTF/specs/2.0/glTF-2.0.html & https://docs.blender.org/manual/en/latest/addons/scene_gltf2.html
   - Usage: Binary `.glb` chunk layout, column-major `inverseBindMatrices`, normalized `JOINTS_0`/`WEIGHTS_0` skinning, morph targets, and TRS quaternion animation channels.

4. **Critically Damped `SmoothDamp` Spring Integration (Game Programming Gems 4)**
   - Reference: Thomas Lowe / Ryan Juckett analytical spring damping formulation
   - Usage: Frame-rate independent hair/ear spring-damper integration in `DampedSpring1D.kt`.

5. **Android Runtime Dependencies (Unchanged in `gradle/libs.versions.toml`)**
   - `io.github.sceneview:sceneview:2.3.0` (Apache-2.0) wrapping Google `Filament` `1.56.0` (Apache-2.0) for Android glTF/GLB PBR rendering, skinning, morph targets, and skeletal transform matrix updates.

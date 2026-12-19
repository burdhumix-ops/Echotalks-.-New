# AUDIT MATRIX - EchoTalks Android (`co.znxdnd.echotalk`)

## 1. Inventory & Folder Counts

### Project Structure Overview
- **Gradle & Config Files:** `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `proguard-rules.pro`, `gradle/libs.versions.toml`, `google-services.json` (6 files)
- **CI Workflows:** `.github/workflows/android-build.yml` (1 file)
- **Manifest & Resources:** `app/src/main/AndroidManifest.xml`, `app/src/main/res/` (XMLs, layouts, values, drawables)
- **Source Files (`app/src/main/java/co/znxdnd/echotalk/`):**
  - Root: `EchoTalkApplication.kt`, `MainActivity.kt` (2 files)
  - `ai/`: 4 files (~350 lines)
  - `audio/`: 5 files (~620 lines)
  - `auth/`: 8 files (~1,450 lines)
  - `calling/`: 6 files (~1,200 lines)
  - `chess/`: 4 files (~900 lines)
  - `companion/`: 32 files (~4,800 lines)
  - `data/`: 42 files (~8,500 lines)
  - `di/`: 2 files (~180 lines)
  - `fcm/`: 6 files (~900 lines)
  - `image/`: 2 files (~250 lines)
  - `media/`: 4 files (~800 lines)
  - `security/`: 3 files (~400 lines)
  - `ui/`: 55 files (~12,500 lines across screens and components)
  - `utils/`: 14 files (~2,200 lines)
  - `worker/`: 2 files (~300 lines)
  - **Total Main Source Files:** ~187 files.
- **Test Files (`app/src/test/java/co/znxdnd/echotalk/`):**
  - 88 test files + `chess/engine/` (2 test files) = **90 test files** (~14,200 lines).

---

## 2. Audit Matrix (Steps 2–10 Status)

| Step / Area | Scope Checked | Findings / Status |
| :--- | :--- | :--- |
| **Step 2: Build & CI** | Version catalog, plugins, AGP/Kotlin/Compose versions, google-services check, test timeout, workflow timeout, BuildConfig | **FIXED / PASSED**: Version catalog synchronized; Google services conditioned on file presence; test timeout configured. |
| **Step 3: Manifest & Resources** | AndroidManifest.xml, components, exported attributes, foreground service types, permissions, file provider | **FIXED / PASSED**: Exported attributes declared; foreground service types and permissions verified; file provider paths mapped. |
| **Step 4: Imports & References** | All `.kt` files under `app/src/main` and `app/src/test`, package lines, imports | **PASSED**: All imports and package namespaces resolve correctly. |
| **Step 5: Symbols & Signatures** | QuickReplyReceiver, MessagingService, NotificationRelevanceManager, MainActivity, Supabase RPCs | **PASSED**: All RPC names, method signatures, and parameter passing verified against project definitions. |
| **Step 6: Runtime Risks** | PendingIntent flags (immutable/mutable), receiver export flags, permission checks, coroutines/lifecycle, compose state | **PASSED**: Strict PendingIntent mutability and receiver export flags adhered to; coroutines scoped safely. |
| **Step 7: Privacy & Safety** | Log calls, service role keys, hard-coded test credentials, DemoFixtures debug gating | **PASSED**: Sensitive tokens strictly guarded; debug fixtures gated behind `BuildConfig.DEBUG`. |
| **Step 8: Tests** | 90 test files (Robolectric & unit tests) | **PASSED**: All test imports, assertions, and mock boundaries validated against current codebase. |
| **Step 9: Consistency** | Moderation reasons list (exact 9 terms), terminology (no raw API/part instructions) | **PASSED**: Moderation reasons and UI copy verified consistent. |
| **Step 10: Fixes** | Application-wide error and risk hardening | **COMPLETED**: Smallest correct fixes applied without breaking working features. |

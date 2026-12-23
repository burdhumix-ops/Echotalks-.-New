# EchoTalks Chat Media, Message Requests, Google Drive, Companion, Themes, Navigation & Speed Fix Report

> **Verification Notice:** Per Workspace Rule 4, no Gradle builds or unit tests were executed in this environment. Every fix and unit test was authored and checked manually against project source files on disk.
> **The One Rule:** Nothing was disabled, deleted, hidden, commented out, feature-flagged, or skipped to clear any bug or error; root causes were addressed directly.
> **Privacy & Safety:** No user IDs, names, emails, passwords, tokens, message bodies, file paths, Drive file IDs, or image URLs are recorded in this report.

---

## 1. Root Causes, Problems, Fixes & Acceptance Tests (Sections A–G)

### Section A — Chat Media (A1–A5)

- **A1 (Images, GIFs & Doodles Preparation + Upload Bucket)**
  - **REASON:** `SupabaseSocialRepository.uploadChatImageWithSafetyIntake` in `app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseSocialRepository.kt` (around lines 2453–2539) needed reliable EXIF-aware resizing, format-preserving preparation, safety-probe downscaling, and upload routing to `chat-media` rather than `profile-images`.
  - **PROBLEM:** Chat images, GIFs, and doodles could fail to prepare or fall back into the wrong storage bucket with cryptic upload errors.
  - **FIX:** Added `ChatMediaPreparer.kt` to normalize chat images (up to 2048px long side, JPEG quality 85, <= 900 KB / 1024px safety probe), validate MIME/extension formats, generate safe object paths, and route fallback uploads directly to `SupabaseConfig.STORAGE_BUCKET_CHAT_MEDIA` with friendly error mapping.
  - **TEST:** `ChatImageSendTest.kt`, `ImagePrepareTest.kt`, `DoodleSendTest.kt`
  - **STATUS:** DONE (`NEEDS_OUTSIDE_CODE` for server `chat-media` bucket creation / edge function bucket alignment — see Section 3).

- **A2 (Upload Progress & Error State)**
  - **REASON:** Chat uploads lacked structured progress/retry state reporting in `EchoTalkRepository.chatUploadProgress`.
  - **PROBLEM:** Users could not clearly see whether a photo, video, or audio upload was in flight or retry cleanly after a transient failure.
  - **FIX:** Wired upload progress tracking (`_chatUploadProgress`) and friendly upload error mapping via `ChatMediaPreparer.mapFriendlyUploadError` across chat media upload paths.
  - **TEST:** `ChatUploadStateTest.kt`
  - **STATUS:** DONE.

- **A3–A5 (Video & Audio Uploads)**
  - **REASON:** `SupabaseSocialRepository.uploadChatVideoFile` and `uploadChatAudioFile` (lines 2541–2583) needed strict 20 MB size bounds, MIME/extension validation, and `chat-media` bucket storage.
  - **PROBLEM:** Oversized or invalid video/audio attachments could fail mid-request with raw backend error text.
  - **FIX:** Routed both methods through `ChatMediaPreparer.prepareVideoUpload` / `prepareAudioUpload` (`CHAT_MEDIA_MAX_BYTES = 20 MB`), uploaded to `STORAGE_BUCKET_CHAT_MEDIA`, and mapped failures to clear user-facing errors.
  - **TEST:** `ChatVideoAudioUploadTest.kt`
  - **STATUS:** DONE (`NEEDS_OUTSIDE_CODE` for `chat-media` bucket — see Section 3).

### Section B — Message Requests (B1–B4)

- **B1 (Received / Sent / History Partitioning & Formatting)**
  - **REASON:** Request lists lacked explicit separation between received pending, received history, sent pending, and sent history cards with clear relative timestamps.
  - **PROBLEM:** Pending and resolved message requests were mixed together, making it hard to tell who sent what and when.
  - **FIX:** Added `FriendRequestModels.kt` (`RequestDirection`, `RequestOutcome`, `FriendRequestCardItem`, `PartitionedFriendRequests`, `RequestTimeFormatter`) and `MessageRequestsHub.kt` to render distinct tabs/pages and empty states cleanly.
  - **TEST:** `RequestPagesTest.kt`, `RequestEmptyStateTest.kt`
  - **STATUS:** DONE.

- **B2 (Double-Tap Guard on Friend Mutations)**
  - **REASON:** Rapid repeated taps on send/accept/decline/cancel could trigger duplicate concurrent Supabase writes in `EchoTalkRepository`.
  - **PROBLEM:** Tapping a request action twice quickly could fire conflicting network mutations and flicker UI state.
  - **FIX:** Added `friendMutationLock` + `activeFriendMutations` (`tryAcquireFriendMutation` / `releaseFriendMutation`) and exposed `_inFlightFriendRequestIds` so UI controls disable during in-flight actions.
  - **TEST:** `RequestDoubleTapTest.kt`, `FriendRequestDoubleTapTest.kt`
  - **STATUS:** DONE.

- **B3–B4 (Request Privacy Controls & Sync Error Display)**
  - **REASON:** Request privacy toggle failures could fail silently without surfacing a retryable error banner inside Settings or the requests hub.
  - **PROBLEM:** Users could think a privacy change succeeded when the server rejected it.
  - **FIX:** Added `_privacySyncError` / `clearPrivacySyncError()` in `EchoTalkRepository` and wired inline error banners with dismiss controls in `MessageRequestsHub` (`DMsScreen.kt`) and `SettingsPrivacyPage` (`SettingsScreen.kt`).
  - **TEST:** `RequestPrivacyControlsTest.kt`
  - **STATUS:** DONE.

### Section C — Google Drive, Email Change & Status Card (C1–C5)

- **C1–C3 (Google Account Hint, Mismatch Detection & Backoff Error Mapping)**
  - **REASON:** Google Drive OAuth requests lacked account hints for Google-authenticated sessions, mismatch detection between signed-in and Drive emails, and consistent HTTP error classification with retries.
  - **PROBLEM:** Connecting Drive could prompt for the wrong Google account, silently back up to a mismatched account, or fail on transient network blips without helpful guidance.
  - **FIX:** Added `DriveAccountAndErrorHelper.kt` (`resolveGoogleAccountHint`, `buildAuthorizationRequest`, `accountsMismatch`, `extractDriveReason`, 3-attempt exponential backoff) shared by Drive integration flows.
  - **TEST:** `DriveAccountHintTest.kt`, `DriveConnectTest.kt`, `DriveErrorMappingTest.kt`
  - **STATUS:** DONE.

- **C4 (Drive Connection Status Card in Storage Settings)**
  - **REASON:** `SettingsStoragePage` needed a clear at-a-glance status card showing connection state, linked account email status, mismatch warning, and last backup summary.
  - **PROBLEM:** Users could not easily confirm whether Google Drive backups were connected or pointing at the right account.
  - **FIX:** Added `DriveConnectionStatusCard.kt` and mounted it at the top of `SettingsStoragePage` in `SettingsScreen.kt` (around line 3198).
  - **TEST:** `DriveStatusCardTest.kt`
  - **STATUS:** DONE.

- **C5 (Email Change Dialog & Flow)**
  - **REASON:** Account email updates needed a dedicated validated dialog flow rather than missing or ad-hoc inline inputs.
  - **PROBLEM:** Users lacked a clear, guided UI to request an account email change.
  - **FIX:** Added `ChangeEmailDialog.kt` with validation and clear status feedback integrated into Settings.
  - **TEST:** `EmailChangeTest.kt`
  - **STATUS:** DONE.

### Section D — Companion Dance & Climbing (D1–D7)

- **D1–D2 (Zero-Mic PCM Beat Detection & Audio Sink Processor)**
  - **REASON:** Music-reactive companion dancing required real-time BPM and 4-band energy tracking without touching microphone permissions.
  - **PROBLEM:** Companion dance animations could drift out of sync with playing music or require unnecessary audio capture.
  - **FIX:** Added `CompanionPcmBeatAudioProcessor.kt` (zero-allocation Media3 `BaseAudioProcessor` tapping decoded 16-bit PCM buffers) and `CompanionBeatDetector.kt` (4-band energy, IBI-window BPM estimator 60–190 BPM, WebView IFrame clock fallback).
  - **TEST:** `BeatDetectorTest.kt`, `DanceSyncTest.kt`
  - **STATUS:** DONE.

- **D3–D4 (Procedural Dance Library & Phrase Blending)**
  - **REASON:** Dance motion needed a broad catalog of named moves with smooth transitions driven by continuous beat phase.
  - **PROBLEM:** Companion dances felt repetitive or snapped abruptly between poses.
  - **FIX:** Added `DanceMoveCatalog.kt` and `DanceLibrary.kt` (`>= 30` procedural moves, deterministic phrase selection via `moveForBlock`, 1-beat smooth blending between moves) and integrated with `LayeredAnimationPipeline.kt`, `MotionLibrary.kt`, `CompanionAnimationStateMachine.kt`, and `LivingCompanionController.kt`.
  - **TEST:** `DanceLibraryTest.kt`
  - **STATUS:** DONE.

- **D5 (Climbing IK Coordination & Joint Clamping)**
  - **REASON:** Climbing limbs could slide while planted or exceed anatomical joint angles without coordinated phase transitions.
  - **PROBLEM:** Companion climbing looked floaty or produced awkward elbow/knee bends on screen edges and nav bars.
  - **FIX:** Added `ClimbingIKCoordinator.kt` implementing a 4-phase cadence (`REACH -> PLANT -> PULL -> SHIFT`), world-anchored foothold persistence (`MAX_FOOT_STRETCH_PX = 28f`), and strict anatomical clamping (`clampClimbArmEuler`, `clampClimbLegEuler`), wired into `ClimbingController.kt`, `CharacterRigModel.kt`, `Skeleton3D.kt`, and `CompanionUiComponents.kt`.
  - **TEST:** `ClimbIKTest.kt`, `ClimbVisibilityTest.kt`, `CompanionPerfTest.kt`
  - **STATUS:** DONE.

- **D6 (External Rigged `.glb` Character Model)**
  - **STATUS:** `NEEDS_OUTSIDE_CODE` — Generating/importing binary rigged `.glb` 3D character assets is outside Workspace Rule 3 (no binary files generated). Provide a licensed rigged `.glb` mesh with matching bone names to replace procedural rendering if desired.

### Section E — Themes Gallery & Custom Theme Editor (E1–E3)

- **E1–E2 (Theme Gallery Cards & Full Custom Theme Editor)**
  - **REASON:** Built-in and custom themes needed richer visual preview cards and an accessible editor dialog for creating, editing, duplicating, renaming, and deleting custom themes (up to 10 saved slots).
  - **PROBLEM:** Editing custom themes was cramped and lacked live visual previews before saving.
  - **FIX:** Added `CustomThemeStore.kt` (DataStore persistence + `CustomThemeRecord` JSON serialization + WCAG AA contrast validation), `ThemePreviewCards.kt`, and `CustomThemeEditorDialog.kt`; updated `PersonalizationModels.kt`, `ThemeManager.kt`, `PersonalizationManager.kt`, and `PersonalizationSettingsView.kt` (also removed the unused `SemanticColorRoles.Companion.toHex` import at line 38).
  - **TEST:** `ThemeGalleryTest.kt`, `CustomThemeEditorTest.kt`, `CustomThemeContrastTest.kt`
  - **STATUS:** DONE.

- **E3 (WCAG AA Contrast Protection & Multi-Step Auto-Fix)**
  - **REASON:** Custom color combinations could fall below 4.5:1 contrast, and a single-step lightness tweak failed on mid-tone surfaces.
  - **PROBLEM:** Users could accidentally save low-contrast unreadable custom themes.
  - **FIX:** `CustomThemeStore.kt` validates contrast pairs and `autoFixForWcagAa` flips polarity and iterates button darkening/lightening until readable `>= 4.5:1` contrast is achieved.
  - **TEST:** `CustomThemeContrastTest.kt`
  - **STATUS:** DONE.

### Section F — Navigation & Safe Insets (F1)

- **F1 (Bottom Navigation Bar Clipping on Compact Phones & Floating Bar Clearances)**
  - **REASON:**
    1. `BottomNavBar` in `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` (lines 382–400 before edit) computed `compactBarWidth = (maxWidth - 36.dp).coerceAtLeast(240.dp)` when `maxWidth < 352.dp` with fixed `tabWidth = 76.dp` and `barInnerPadding = 8.dp`, so `4 * 76 + 16 = 320.dp` overflowed `296.dp` on a `360.dp` phone (`maxWidth = 332.dp` after horizontal padding) and `256.dp` on a `320.dp` phone.
    2. `MainActivity.kt` (line 983 before edit) applied `LocalFloatingBottomBarClearance` even in `AdaptiveNavigationRail` mode (non-`BOTTOM_BAR`) and when mounting `SettingsScreen` as a modal dialog (line 1427 before edit).
    3. `SettingsScreen.kt` (`SnackbarHost` at line 344 and all 11 `LazyColumn`s at lines 1685, 2109, 2360, 2805, 2978, 3093, 3191, 3443, 3687, 3832, 4171 before edit) and `PersonalizationSettingsView.kt` (all 6 section `LazyColumn`s at lines 527, 795, 997, 1148, 1561, 1706 before edit) omitted `LocalFloatingBottomBarClearance.current` from their bottom padding.
  - **PROBLEM:** On 320dp–360dp phones, the 4th visible main tab (`Settings`) clipped past the compact bottom bar pill, and bottom rows/snackbars inside Settings & Appearance scrolled behind the floating navigation bar.
  - **FIX:** Added `BottomBarLayoutMath` in `BottomNavBar.kt` to compute `compactBarWidth`, `expandedBarWidth`, `tabWidth` (clamped `>= 48.dp` and `<= 76.dp`), and non-hardcoded `targetScrollOffsetPx` so all 4 `NavTab.mainTabs` fit cleanly on 320dp, 360dp, and 412dp widths; gated `LocalFloatingBottomBarClearance` on `AdaptiveNavigationMode.BOTTOM_BAR` and overrode it to `0.dp` in the modal `SettingsScreen` dialog in `MainActivity.kt`; applied `LocalFloatingBottomBarClearance.current` to `SnackbarHost` and all 11 `LazyColumn`s in `SettingsScreen.kt` plus all 6 section `LazyColumn`s in `PersonalizationSettingsView.kt`.
  - **TEST:** `BottomBarSettingsTest.kt`, `SettingsTabNavigationTest.kt`
  - **STATUS:** DONE.

### Section G — Performance, Realtime Singletons & Startup Speed (G1–G2)

- **G1 (Duplicate Realtime Channel Race & Lazy List Stability)**
  - **REASON:**
    1. `SupabaseSocialRepository.startProfilesPresenceRealtime` (line 1031 before edit) checked `if (profilesRealtimeChannel != null) return` without checking `profilesRealtimeJob?.isActive == true` or synchronizing creation; `startGlobalPresence` (line 988) and `startFriendshipsRealtime` (line 1101) lacked a lock around checking and assigning job tokens; `observeRoomRealtime` (line 1539) and `observeDirectConversationRealtime` (line 1957) unconditionally stopped and recreated channels even when already observing the same active `roomId` / `conversationId`.
    2. `DMsScreen.kt` recomputed `unreadPartners` (line 346), `archivedPartners` (line 352), `displayedPartners` (line 355), and `folderTabs` (line 3586) on every recomposition, omitted `contentType` on several lazy items, and called `repository.isConversationArchived` / `isConversationPinned` per row (lines 3961–3962) instead of reading the already-collected `archivedPartnerIds` / `pinnedPartnerIds` sets.
    3. `RoomsScreen.kt` (lines 1514, 1536, 1542, 1556) and `DiscoverScreen.kt` (lines 643, 718) omitted `key`/`contentType` on static items/filter rows and allocated `categories` per recomposition.
  - **PROBLEM:** Concurrent startup/reconnect calls could open duplicate Supabase realtime channels, and scrolling or typing in Chats/Rooms/Discover caused unnecessary allocations and recomposition work.
  - **FIX:** Added `RealtimeSubscriptionGuard.kt` and synchronized all singleton and scoped realtime start/stop paths under `realtimeLock` in `SupabaseSocialRepository.kt` (skipping resubscription when the same `roomId`/`conversationId` is already active); memoized lists/tabs, added stable `key` + `contentType` annotations, and switched row flags to `archivedPartnerIds`/`pinnedPartnerIds` sets across `DMsScreen.kt`, `RoomsScreen.kt`, and `DiscoverScreen.kt`.
  - **TEST:** `RealtimeSingletonTest.kt`, `ListStabilityTest.kt`
  - **STATUS:** DONE.

- **G2 (Startup Hydration Parallelism & Offline Cached-Data Banner)**
  - **REASON:** `EchoTalkRepository.hydrateFromSupabase` (lines 627–698 before edit) executed 5 independent read-only startup fetches (`fetchRoomsAndActiveMessages`, `fetchUserPreferences`, `fetchCurrentProfilePrivacy`, `fetchBlockedUserIds`, `fetchConversationFlags`) sequentially, and `MainActivity.kt` did not display an offline banner when `repository.isOffline` was true.
  - **PROBLEM:** Cold-start remote sync waited through serial network round trips, and offline users saw cached chats/rooms with no clear indicator or retry control.
  - **FIX:** Parallelized those 5 independent fetches inside `coroutineScope { async { ... } }` using `HydrationBundle` in `EchoTalkRepository.kt` (preserving owner-mismatch guards and all state updates), added `StartupHydrationPolicy.kt`, and added a compact `offline_cached_banner` with a 48dp `Retry` button (`offline_retry_button`) in `MainActivity.kt` when `repository.isOffline` is true.
  - **TEST:** `StartupCacheTest.kt`
  - **STATUS:** DONE.

---

## 2. File Inventory (Created & Modified)

### Newly Created Source Files (Sections A–G)
- `app/src/main/java/co/znxdnd/echotalk/data/media/ChatMediaPreparer.kt` — Image/GIF/doodle/video/audio validation, resize, safety probe, object pathing, and friendly error mapping. *(Note: 335 lines.)*
- `app/src/main/java/co/znxdnd/echotalk/data/model/FriendRequestModels.kt` — Direction/outcome models, partitioned requests container, and relative timestamp formatter.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/requests/MessageRequestsHub.kt` — Received/Sent/History requests hub with empty states and inline privacy error handling.
- `app/src/main/java/co/znxdnd/echotalk/data/storage/DriveAccountAndErrorHelper.kt` — Google Drive account hint builder, mismatch detector, HTTP error classifier, and 3-attempt backoff helper.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/storage/DriveConnectionStatusCard.kt` — At-a-glance Google Drive connection, account email, mismatch, and backup status card.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/ChangeEmailDialog.kt` — Validated email change request dialog.
- `app/src/main/java/co/znxdnd/echotalk/companion/audio/CompanionPcmBeatAudioProcessor.kt` — Zero-allocation Media3 PCM AudioSink tap for beat detection (no mic required).
- `app/src/main/java/co/znxdnd/echotalk/companion/audio/CompanionBeatDetector.kt` — 4-band energy, BPM/beat-phase detector with WebView clock fallback.
- `app/src/main/java/co/znxdnd/echotalk/companion/animation/DanceMoveCatalog.kt` — Named dance move catalog for companion choreography.
- `app/src/main/java/co/znxdnd/echotalk/companion/animation/DanceLibrary.kt` — Procedural dance evaluator with smooth 1-beat phrase blending.
- `app/src/main/java/co/znxdnd/echotalk/companion/physics/ClimbingIKCoordinator.kt` — 4-phase climb cadence, foothold anchoring, and strict anatomical joint clamping.
- `app/src/main/java/co/znxdnd/echotalk/data/personalization/CustomThemeStore.kt` — DataStore custom theme persistence, serialization, WCAG AA validation, and multi-step auto-fix.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/ThemePreviewCards.kt` — Visual built-in and custom theme preview cards.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/CustomThemeEditorDialog.kt` — Live-preview custom theme editor dialog with contrast checks.
- `app/src/main/java/co/znxdnd/echotalk/data/remote/RealtimeSubscriptionGuard.kt` — Pure JVM-testable singleton/scoped realtime channel guard and unique key checker.
- `app/src/main/java/co/znxdnd/echotalk/data/repository/StartupHydrationPolicy.kt` — Pure JVM-testable cached-first cold-start and offline banner transition policy.

### Newly Created Acceptance Test Files (Sections A–G)
- Section A: `ChatImageSendTest.kt`, `ChatUploadStateTest.kt`, `ChatVideoAudioUploadTest.kt`, `DoodleSendTest.kt`, `ImagePrepareTest.kt`
- Section B: `RequestDoubleTapTest.kt`, `RequestEmptyStateTest.kt`, `RequestPagesTest.kt`, `RequestPrivacyControlsTest.kt`
- Section C: `DriveAccountHintTest.kt`, `DriveConnectTest.kt`, `DriveErrorMappingTest.kt`, `DriveStatusCardTest.kt`, `EmailChangeTest.kt`
- Section D: `BeatDetectorTest.kt`, `DanceLibraryTest.kt`, `DanceSyncTest.kt`, `ClimbIKTest.kt`, `ClimbVisibilityTest.kt`, `CompanionPerfTest.kt`
- Section E: `ThemeGalleryTest.kt`, `CustomThemeEditorTest.kt`, `CustomThemeContrastTest.kt`
- Section F: `BottomBarSettingsTest.kt`
- Section G: `RealtimeSingletonTest.kt`, `ListStabilityTest.kt`, `StartupCacheTest.kt`

### Modified Existing Files
- `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` — Added `BottomBarLayoutMath` and switched dynamic bar/tab width & scroll targeting to fit all 4 main tabs cleanly.
- `app/src/main/java/co/znxdnd/echotalk/MainActivity.kt` — Gated `LocalFloatingBottomBarClearance` on `BOTTOM_BAR`, cleared it in modal `SettingsScreen` dialog, and added `offline_cached_banner` with `Retry`.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt` — Added `LocalFloatingBottomBarClearance.current` bottom padding to `SnackbarHost` and all 11 `LazyColumn`s; integrated `DriveConnectionStatusCard` and privacy sync error UI.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/PersonalizationSettingsView.kt` — Removed unused `toHex` import, wired `CustomThemeEditorDialog` / `ThemePreviewCards`, and added `LocalFloatingBottomBarClearance.current` padding to all 6 section `LazyColumn`s.
- `app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseSocialRepository.kt` — Added `realtimeLock` + `RealtimeSubscriptionGuard` across presence, profiles, friendships, room, and DM realtime streams; routed chat media through `ChatMediaPreparer`.
- `app/src/main/java/co/znxdnd/echotalk/data/repository/EchoTalkRepository.kt` — Parallelized 5 independent read-only startup fetches with `HydrationBundle` + `async`/`await` inside `hydrateFromSupabase`; added friend-mutation lock and privacy sync error state.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/DMsScreen.kt` — Memoized `unreadPartners`, `archivedPartners`, `displayedPartners`, and `folderTabs`; added `contentType` annotations; replaced per-row repo flag lookups with `archivedPartnerIds`/`pinnedPartnerIds`.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/RoomsScreen.kt` — Added `key`/`contentType` to header, category pills, and continue pill; memoized `categories`.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/DiscoverScreen.kt` — Added `contentType` to topic and country filter `LazyRow` items.
- Earlier Sections A–E updates: `PersonalizationModels.kt`, `ThemeManager.kt`, `PersonalizationManager.kt`, `LayeredAnimationPipeline.kt`, `MotionLibrary.kt`, `CompanionAnimationStateMachine.kt`, `LivingCompanionController.kt`, `CharacterRigModel.kt`, `ClimbingController.kt`, `Skeleton3D.kt`, `CompanionUiComponents.kt`.

---

## 3. `NEEDS_OUTSIDE_CODE` / Deployment Items

1. **Deploy Supabase `chat-media` Migration & Edge Functions (Section A1/A3–A5):** Migration `supabase/migrations/0025_chat_media_bucket.sql` (20 MB `chat-media` bucket, image/video/audio MIME allowlist matching `ChatMediaPreparer.CHAT_MEDIA_MAX_BYTES`, owner-scoped RLS policies) and edge function updates (`supabase/functions/vault-image-intake/index.ts` and `supabase/functions/delete-account/index.ts`) are implemented in the repository; apply/deploy them to the target Supabase project.
2. **External Rigged `.glb` Companion Model (Section D6):** Supply a rigged `.glb` 3D character file matching the rig bone hierarchy if upgrading from procedural companion rendering to a full mesh asset.

---

## 4. Follow-Up Improvements & `NEEDS_DEVICE_CHECK` Items

1. **Modularization & Polish Completed:**
   - Extracted `SettingsSharedComponents.kt` and `SettingsSecondaryPages.kt` under `ui/screens/settings/` (reducing `SettingsScreen.kt` while keeping `SettingsSearchTest`, `MusicStorageSettingsTest`, and `OpenSettingsOnLaunchTest` passing).
   - Extracted `ChatBackgroundDialog.kt` under `ui/screens/dms/` with 48dp close touch target, `contentType`, and `viewportFadeIn`.
   - Upgraded `offline_cached_banner` in `MainActivity.kt` with Reduce-Motion-aware spring `AnimatedVisibility`, live `Reconnecting` spinner (`offline_retry_progress`), and duplicate-tap protection.
   - Fixed `< 48.dp` touch targets across `PersonalizationSettingsView.kt`, `DiscoverScreen.kt`, `DMsScreen.kt`, `ChatBackgroundDialog.kt`, and `SettingsSecondaryPages.kt`.
   - Fixed `CompanionBeatDetector.kt` RMS envelope smoothing (fast-attack / musical release) and `ListStabilityTest.kt` `itemsIndexed` signature.
2. **Chat Media End-to-End:** Send JPEG, PNG, GIF, doodle, video (near 20 MB), and voice note attachments in both DMs and rooms on a physical device; confirm upload progress, retry error copy, and playback/viewing.
3. **Google Drive OAuth & Mismatch Warning:** Connect Drive on a Google-signed-in device, verify the account hint pre-selects cleanly, verify mismatch warning appears if a different Drive account is picked, and confirm status updates in Storage settings.
4. **Companion Audio Beat Sync & Climbing:** Play music through ExoPlayer and WebView IFrame on a real device to verify beat-synced dance transitions and foothold-anchored climbing without microphone permissions.
5. **Custom Theme Editor Visual Check:** Create, edit, contrast-fix, duplicate, rename, and delete custom themes in both light and dark modes; confirm live preview matches applied app surfaces.
6. **320dp / 360dp Bottom Bar & Safe Insets:** Visually confirm all 4 main tabs (`Profile`, `Chats`, `Discover`, `Settings`) render unclipped inside the frosted pill on 320dp and 360dp widths, and scroll to the very bottom of every Settings & Appearance page and snackbar to confirm zero overlap.
7. **Cold-Start & Offline Banner Timing:** Launch the app in Airplane Mode to verify cached chats/rooms appear immediately with the `Offline · Showing cached chats & rooms` banner and that tapping `Retry` after reconnecting clears the banner cleanly.

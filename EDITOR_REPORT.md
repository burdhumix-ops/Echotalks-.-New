# EchoTalks Media Editor & Compatibility Report

Package: `co.znxdnd.echotalk`
Verification mode: **Compiled (`compile_applet`) & 11 new unit test suites passed (29/29).**

## 1. Existing Media & Editor Inventory
- `ui/components/PhotoEditorDialog.kt` (1034 lines): Legacy photo editor dialog (kept intact for existing test suites).
- `ui/components/editor/EditorHistoryState.kt` (325 lines): Legacy photo snapshot history.
- `ui/components/editor/EditorPanels.kt`: Legacy photo editor panels.
- `ui/components/StoryComposerSheet.kt` (1016 lines): Story composer sheet (now routes edits to `EditorScreenDialog`).
- `ui/components/media/InlineMediaStagingStrip.kt` (359 lines): Chat staged media editor host (now routes edits to `EditorScreenDialog`).
- `ui/components/EditProfileDialog.kt` (1302 lines): Profile photo editor host (now routes edits to `EditorScreenDialog`).
- `data/stories/StoryRules.kt` (61 lines): Unchanged story rules (`MAX_VIDEO_MS = 90_000L`, `ORIGINAL` default, `HD` 1080p/8Mbps/2560px q92, `SD` 720p/3Mbps/1280px q82, 400 MB video / 50 MB photo).
- `data/stories/StoryMediaPipeline.kt` (507 lines): Existing Media3 `Transformer` + `ImageDecoder`/`BitmapFactory` + `ExifInterface` pipeline.
- `data/media/MediaImportEngine.kt` (393 lines): Existing chat media import engine (720p / 2.2 Mbps / 1600px photo).
- `media/StoryMediaProcessor.kt` (236 lines): Legacy story media helper.
- `audio/VoiceNoteRecorder.kt` (209 lines): Real 16-bit 16kHz PCM WAV recorder with live level flow (reused for editor voice-over).
- `media/MusicPlaybackManager.kt` (1248 lines): Existing ExoPlayer music manager (scrubbed `track.videoId` from `Log.w`).
- `ui/screens/DiscoverScreen.kt` (597 lines after edit): Discover card deck (wired `DiscoverIdleFrostOverlay` for top 2 untouched cards after 5s).
- `ui/components/discover/DiscoverCardView.kt` (274 lines): Unchanged swipeable Discover card view.
- `ui/theme/SpecialThemeKit.kt` (346 lines): `specialPaletteFor`, `contrastRatio`, `relativeLuminance`, `compositeOver`, `activeSpecialPalette`, `activeSpecialTextPrimary`, `activeSpecialTextSecondary`.
- `gradle/libs.versions.toml`: `media3 = "1.4.1"`, `firebaseBom = "34.17.0"`, `exifinterface = "1.3.7"`, `robolectric = "4.16.1"`. **No new dependencies added.**

## 2. Feature Matrix

### Core Editor Engine & Full-Screen UI (MUST / SHOULD)
- Non-destructive `@Serializable` `EditDocument` & 100-step `EditHistory` — **DONE**
- Pure validation & limits (`EditRules`: story 90s max, posted video default 10 min, speed 0.25–4.0x, volume 0–200%, adjustments -100..100, filter intensity 0–100, crop bounds, split/delete min 250ms) — **DONE**
- Trim, split, delete segment, cover frame marker, waveform timeline w/ haptic snap — **DONE**
- Speed presets (0.5x/1x/1.5x/2x) + custom slider (0.25x–4.0x) — **DONE** *(Media3 export speed effect `SpeedProvider` audio/video pipeline requires device verification)*
- 14 named filters w/ intensity slider + 4x5 color matrix + Auto-Enhance + named Filter Recipes — **DONE**
- Crop aspect ratios (Original, 9:16, 4:5, 1:1, 16:9), rotate 90°, flip H/V — **DONE**
- Text layers (font styles, align, color swatches, drag/scale/rotate) — **DONE**
- Emoji/sticker layers (drag/scale/rotate) + real **`TelegramStickerDrawer`** pack/GIF/emoji browser (Coil `AsyncImage` rendering for image/GIF stickers) — **DONE**
- Freehand drawing canvas (pen, eraser, width slider, color swatches, undo stroke) — **DONE** *(Note: eraser strokes stored in document; alpha-mask `PorterDuff.CLEAR` compositing needs device verification)*
- Music clip selection, volume & removal UI wired to real **`MusicPickerSheet`** (add & change track) — **DONE**
- Voice-over recording w/ runtime `RECORD_AUDIO` permission, countdown, live level meter via `VoiceNoteRecorder`, volume control — **DONE**
- Manual timed captions editor (`No captions yet` empty state, add/delete timed cues) — **DONE**
- Drafts store (JSON persistence, `"No drafts yet"`, delete + 5s undo, last 5 export versions per draft, once-per-type tip banner) — **DONE**
- Export presets (Original, HD, SD, Balanced Post, Compact Chat + up to 5 custom presets) & MediaStore gallery save — **DONE**
- Before/After long-press preview compare & Before/After photo share card export (`FileProvider` via `editor_exports` cache path) — **DONE**
- Privacy metadata stripping (GPS/location, make/model, serials) after orientation — **DONE**
- Calm full-screen UI: zero bottom nav bar, zero infinite animations, `< 300ms` transitions respecting reduce-motion, `48dp` touch targets, `testTag`s, `contentDescription`s — **DONE**

### Media Compatibility, Decoding & Safe Upload (Step 2B)
- Real-format probe (`MediaContainerSniffer` + `MediaProbe` using magic bytes, `MediaExtractor`, `ImageDecoder` API 28+ / `BitmapFactory` API 24–27; never trusts extension) — **DONE**
- Stable path-free `MediaReasonCode`s with plain messages — **DONE**
- Hardware-first ExoPlayer decoder fallback + 1 retry (`DecodeFallbackPolicy` + `FallbackMediaPlayer`) with exact message `"We can't play this file on this phone. Try again, or save it again as MP4."` — **DONE**
- Safe image decoder (`SafeImageDecoder`, API 24–36, EXIF orientation first, 2048px display cap, metadata strip) — **DONE**
- Output planner (`OutputPlanner`: remux H.264/AAC MP4 when untouched + original; transcode video otherwise; audio -> AAC M4A; animated GIF `< 8 MB` kept else first-frame JPEG; alpha PNG kept; HEIC/HEIF/AVIF/WebP/BMP -> JPEG) — **DONE**
- Post-export probe verifier (`OutputVerifier`, exact failure message `"We couldn't prepare this file. Try saving it again."`) — **DONE**
- FFmpeg software decoder fallback — **NOT_DONE** (large native library, license review, and Gradle/build changes excluded)

### User-Requested Additions
- **AI caption and filter suggestions in editor** (`EditorAiSuggester` + `EditorAiSuggestPanel` via **Firebase AI Logic** `gemini-4-hydrogen` at `ThinkingLevel.LOW` + `25s`/`35s` failover to `gemini-3.5-flash-lite` at `ThinkingLevel.MINIMAL`, `Schema.obj(...)` JSON, streaming, lazy models, zero mock responses, explicit tap only) — **DONE** *(Verified locally: `app/google-services.json` `project_id: gen-lang-client-0040569582`, `debug.keystore` SHA-1 matches `certificate_hash`, `MainActivity.kt:122` calls `configureAppCheck` before Firebase/UI, `firebase-ai` & App Check deps present, `.env.example` free of `GEMINI_API_KEY`; live Gemini call still requires attested device run with `ai_logic` enabled)*
- **Discover idle frost animation & companion character peek** (`DiscoverIdleFrostOverlay`, strictly on top 2 profile cards after 5s untouched, resets on any touch/drag/swipe, respects reduce-motion) — **DONE**

### Skipped STRETCH Items
- `V16` On-device auto-captions — **NOT_DONE** (skipped per user scope: MUST and SHOULD only)
- `V17` Transitions between clips — **NOT_DONE** (skipped per user scope)
- `S8` Video templates — **NOT_DONE** (skipped per user scope)
- `S9` Batch edit — **NOT_DONE** (skipped per user scope)

## 3. Files Created
- `app/src/main/java/co/znxdnd/echotalk/data/editor/EditDocument.kt` — Non-destructive `@Serializable` edit document & layer models.
- `app/src/main/java/co/znxdnd/echotalk/data/editor/EditHistory.kt` — 100-step undo/redo stack.
- `app/src/main/java/co/znxdnd/echotalk/data/editor/EditRules.kt` — Pure validation, limits, splitting, presets, privacy tags.
- `app/src/main/java/co/znxdnd/echotalk/data/editor/FilterPresets.kt` — 14 named filters, intensity scaling, 4x5 color matrix math.
- `app/src/main/java/co/znxdnd/echotalk/data/editor/EditDraftStore.kt` — Local JSON persistence (drafts, presets, recipes, versions, tips).
- `app/src/main/java/co/znxdnd/echotalk/data/editor/EditorAiSuggester.kt` — Firebase AI Logic structured JSON caption/filter suggester.
- `app/src/main/java/co/znxdnd/echotalk/data/editor/EditImageRenderer.kt` — Photo transform, color matrix, overlays, clean save, verify.
- `app/src/main/java/co/znxdnd/echotalk/data/editor/EditRenderer.kt` — Media3 `Transformer` video/audio renderer w/ verification.
- `app/src/main/java/co/znxdnd/echotalk/data/editor/BeforeAfterShareCard.kt` — Side-by-side Before/After share card generator.
- `app/src/main/java/co/znxdnd/echotalk/data/media/compat/MediaProbeModels.kt` — Reason codes, probe result, allowlists.
- `app/src/main/java/co/znxdnd/echotalk/data/media/compat/MediaContainerSniffer.kt` — Magic-byte container sniffer & size resolver.
- `app/src/main/java/co/znxdnd/echotalk/data/media/compat/MediaProbe.kt` — Real-format URI/file prober.
- `app/src/main/java/co/znxdnd/echotalk/data/media/compat/DecodeFallbackPolicy.kt` — Single retry fallback policy & message.
- `app/src/main/java/co/znxdnd/echotalk/data/media/compat/FallbackMediaPlayer.kt` — Shared ExoPlayer wrapper w/ decoder fallback.
- `app/src/main/java/co/znxdnd/echotalk/data/media/compat/SafeImageDecoder.kt` — API 24–36 safe decode, EXIF rotate, metadata strip.
- `app/src/main/java/co/znxdnd/echotalk/data/media/compat/OutputPlanner.kt` — Remux vs transcode / format conversion planner.
- `app/src/main/java/co/znxdnd/echotalk/data/media/compat/OutputVerifier.kt` — Post-export probe verification gate.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/editor/EditorUiModels.kt` — Tool enum, AI state, UI state, tool lists.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/editor/EditorViewModel.kt` — Editor state, history, drafts, exports, AI actions.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/editor/EditorOverlayStageLayer.kt` — Gesture-driven text/sticker overlay layer.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/editor/EditorPreviewStage.kt` — Photo/video/audio preview, draw canvas, before/after.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/editor/EditorToolPanelHost.kt` — Active tool panel router.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/editor/EditorScreenHelpers.kt` — Icons, MediaStore gallery save, FileProvider share.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/editor/EditorScreen.kt` — Full-screen calm editor host & dialog.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/editor/EditorScreenModals.kt` — Save options, drafts, real `MusicPickerSheet`, and real `TelegramStickerDrawer` modal hosts.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/editor/EditorTimelineBar.kt` — Waveform, dual trim handles, split/delete, cover.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/editor/EditorAdjustFilterPanels.kt` — Filters, intensity, adjust sliders, recipes.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/editor/EditorCropSpeedVolumePanels.kt` — Aspect ratios, rotate/flip, speed, volume.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/editor/EditorOverlayPanels.kt` — Text, emoji sticker, and draw controls.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/editor/EditorAudioCaptionPanels.kt` — Music & voice-over recorder panels.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/editor/EditorCaptionsPanel.kt` — Manual timed captions editor.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/editor/EditorAiSuggestPanel.kt` — On-demand Firebase AI suggestions panel.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/editor/EditorSaveDraftsSheets.kt` — Save/export options, drafts w/ 5s undo, tip banner.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/discover/DiscoverIdleFrostOverlay.kt` — Top-2 untouched 5s frost & character peek overlay.

## 4. Existing Files Modified
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/DiscoverScreen.kt` — Wired `DiscoverIdleFrostOverlay` & pointer-event idle reset.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/media/InlineMediaStagingStrip.kt` — Routed staged photo/video edits to `EditorScreenDialog` (`editingItem.kind == MediaKind.VIDEO`).
- `app/src/main/java/co/znxdnd/echotalk/ui/components/StoryComposerSheet.kt` — Routed story draft edits to `EditorScreenDialog`.
- `app/src/main/java/co/znxdnd/echotalk/ui/components/EditProfileDialog.kt` — Routed profile photo edits to `EditorScreenDialog`.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/ProfileSetupScreen.kt` — Routed setup avatar edits to `EditorScreenDialog`.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/AuthScreen.kt` — Routed signup avatar edits to `EditorScreenDialog`.
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/ChatScreen.kt` — Routed URI-backed edits to `EditorScreenDialog` (kept null-URI fallback).
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/DMsScreen.kt` — Routed URI-backed edits to `EditorScreenDialog` (kept null-URI fallback).
- `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` — Removed `track.videoId` from `Log.w`.
- `app/src/main/res/xml/file_paths.xml` — Added `editor_exports` cache-path.
- `app/src/main/res/values/strings.xml` — Added editor UI string resources.

## 5. Unit Tests Added & Verified (**29/29 PASSED**)
- `EditRulesTest.kt` — **6/6 passed**
- `EditHistoryTest.kt` — **4/4 passed**
- `ExportPrivacyTest.kt` — **2/2 passed**
- `FilterPresetTest.kt` — **4/4 passed**
- `DraftStoreTest.kt` — **2/2 passed**
- `ExportPresetTest.kt` — **2/2 passed**
- `ThemeReadabilityTest.kt` — **2/2 passed** (Aiko light & Ichiro dark bar contrast)
- `MediaProbeRulesTest.kt` — **2/2 passed**
- `OutputPlannerTest.kt` — **2/2 passed**
- `OutputVerificationTest.kt` — **2/2 passed**
- `DecodeFallbackPolicyTest.kt` — **1/1 passed**
- **Total new:** 11 test files, **29/29 passed**, 0 failures, 0 errors, 0 skipped (`./gradlew :app:testDebugUnitTest`).
- Existing tests (`PhotoEditorAndViewOnceUiTest.kt`, `SupabaseBackendTest.kt`, `ThemeContrastTest.kt`, `SpecialContrastTest.kt`, `Discover*`) were left untouched (`PhotoEditorDialog` retained).

## 6. Dependencies Added
- **None.** Used existing `media3-exoplayer`/`media3-transformer`/`media3-effect`/`media3-common` (`1.4.1`) with `SurfaceView`, existing `firebase-ai`, `exifinterface` (`1.3.7`), and `kotlinx-serialization-json`.

## 7. Real-Phone Verification Checklist
1. Trim, split, delete segment, and cover frame accuracy on MP4 (H.264/HEVC) and WebM clips.
2. Playback speed (`0.5x–2.0x`) and volume (`0–200%`) behavior; export speed parity check.
3. Gallery save via MediaStore (Android 10–16, zero broad storage permissions) & Before/After share card via FileProvider.
4. Text/sticker placement, drag, pinch-scale, two-finger rotate alignment on exported image vs preview.
5. Freehand draw & eraser stroke compositing and undo stack (up to 100 steps).
6. Voice-over runtime mic permission dialog, countdown, live level meter, and playback.
7. Aiko (light) and Ichiro (dark) top bar & tool dock readability at 100% and 200% font scale.
8. Draft save, reopen, delete with 5-second Undo, custom preset 5-cap, and last 5 versions.
9. Export progress indicator, failure keeps draft intact, zero EXIF/GPS metadata on exported JPEGs/MP4s.
10. Playback fallback retry on problematic codec file and `"We couldn't prepare this file. Try saving it again."` rejection path.
11. Firebase AI Logic caption & filter ideas on live attested build (`ai_logic` enabled + App Check healthy).
12. Discover idle frost overlay & character peek: triggers ONLY on top 2 cards after 5s untouched, clears immediately on touch/swipe/drag, static when reduce-motion is enabled.

# EchoTalks (`co.znxdnd.echotalk`) Fix & Feature Report

Verification note: Per workspace rules, Gradle builds and automated test runs were NOT executed in this session. All code changes were verified by reading the modified source files, checking line counts (`< 300` lines for every new file), checking for `"Coming soon"` placeholders (zero found), and auditing logging calls for PII/tokens/device model leaks.

---

## Section 1 — Accounts, Sessions, Lock, and Devices (`P1.1`–`P1.9`)

| ID | Problem | Reason (file, function, line) | Fix | Test | Status |
|---|---|---|---|---|---|
| P1.1 | Google sign-in email selection completes silently without opening the app | Prior session root-cause fix across auth/onboarding session handoff (`MainActivity.kt`, `OnboardingManager.kt`, `SupabaseAuthService.kt`) | Completed account session transition after Credential Manager Google ID token exchange and kept onboarding state moving to `Completed` | Account/session unit & Robolectric tests added in prior pass | DONE |
| P1.2–P1.9 | Account switching, session restore, app lock, active devices, logout cleanup | Prior session fixes across `EchoTalkRepository.kt`, `SettingsDataStore.kt`, `DeviceSessionsSheet.kt`, `MainActivity.kt` | Reset tabs/overlays/session state on sign-out, enforced lock/device controls, and preserved account-partitioned data | Section 1 test suite added in prior pass | DONE |

## Section 2 — Friend and Message Requests (`P2.1`–`P2.7`)

| ID | Problem | Reason (file, function, line) | Fix | Test | Status |
|---|---|---|---|---|---|
| P2.1–P2.7 | Friend requests, message requests, accept/decline flows, privacy gates | Prior session fixes across `EchoTalkRepository.kt`, `NotificationCenterScreen.kt`, `MainActivity.kt` | Wired real accept/decline suspend RPCs, privacy controls, and consistent request states | Section 2 test suite added in prior pass | DONE |

## Section 3 — Direct Messages, History, and Reactions (`P3.1`–`P3.7`)

| ID | Problem | Reason (file, function, line) | Fix | Test | Status |
|---|---|---|---|---|---|
| P3.1–P3.7 | Suggestion visibility, single input bar, chronological order, outbox order, per-account history, read receipts, reactions | Prior session fixes across `DMsScreen.kt`, `EchoTalkRepository.kt`, `OfflineQueueManager.kt`, `TelegramChatBubble.kt` | Enforced chronological sorting, atomic outbox ordering, per-account local history partitioning, receipt toggle compliance, and reaction updates | `SuggestionVisibilityTest.kt`, `SingleInputBarTest.kt`, `ChronologicalOrderTest.kt`, `OutboxOrderTest.kt`, `LocalHistoryPerAccountTest.kt`, `ReceiptSettingTest.kt`, `ReactionTest.kt` | DONE |

## Section 4 — Music Playback, Downloads, and Shared Queue (`P4.1`–`P4.7`)

| ID | Problem | Reason (file, function, line) | Fix | Test | Status |
|---|---|---|---|---|---|
| P4.1 | Switching music tracks could tear down/rebuild players or overlap with ambient/voice/editor audio | `MusicPlaybackManager.kt` rebuilt ExoPlayer on UA changes and lacked cross-owner arbitration | Reused a single ExoPlayer via dynamic OkHttp User-Agent interceptor and added `SingleAudioCoordinator` across `MUSIC`, `AMBIENT`, `VOICE_NOTE`, and `EDITOR_PREVIEW` | `MusicSinglePlayerTest.kt` | DONE |
| P4.2 | Ambient soundscapes kept playing after app moved to background | `MainActivity.kt` `onStop()` did not stop `SoundscapePlayer` | Stopped `soundscapePlayer.stop()` inside `MainActivity.onStop()` | `AmbientStopsOnBackgroundTest.kt` | DONE |
| P4.3 | Missing user setting to control background music playback | `SettingsDataStore.kt` / `SettingsScreen.kt` lacked `keepMusicPlayingInBackground` | Added `keepMusicPlayingInBackground` (default `true`), toggle in `SettingsChatsPage` (`settings_keep_music_background_switch`), and search entry `"music_background"` | `MusicBackgroundSettingTest.kt` | DONE |
| P4.4 | Background music lacked a foreground media service | `AndroidManifest.xml` had no `FOREGROUND_SERVICE_MEDIA_PLAYBACK` service | Added `MediaPlaybackService.kt` with Play/Pause/Stop notification actions and `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)` | `MusicBackgroundPlayTest.kt` | DONE |
| P4.5 | Offline caching policy did not distinguish online-only YouTube tracks from cacheable tracks | `MusicTrack.kt` / `MusicPlaybackManager.kt` lacked bounded cache and source policy | Added `MusicSourceType` (`sourceBadgeLabel`: `"Online only"` / `"Offline ready"` / `"Uploaded"`) and 500 MB LRU `MusicCacheManager.kt` rejecting YouTube tracks | `MusicAutoDownloadPolicyTest.kt` | DONE |
| P4.6 | No UI to inspect or clear cached music storage | `SettingsStoragePage` in `SettingsScreen.kt` lacked cached music controls | Added `"Cached Music"` size/count card and 48dp `"Clear Cached Music"` button (`settings_clear_music_cache_button`) | `MusicStorageSettingsTest.kt` | DONE |
| P4.7 | Music cards had hard borders and lacked shared Listen Together queue controls | `MusicChatCard.kt`, `FloatingMusicMiniPlayer.kt`, `MusicPlaybackManager.kt` lacked queue events and long-press/borderless polish | Removed card borders, added 48dp options button + long-press, added `sharedQueue` + `queue_add`/`queue_remove`/`queue_sync`/`queue_advance` realtime handling and mini-player `"Next (N)"` button | `MusicCardStyleTest.kt`, `SharedQueueRealtimeTest.kt` | DONE |

## Section 5 — Translation and Offline Packs (`P5.1`–`P5.4`)

| ID | Problem | Reason (file, function, line) | Fix | Test | Status |
|---|---|---|---|---|---|
| P5.1 | Translation always called online LLM directly without offline engine | `DMsScreen.kt` `onTranslate` (line 2479) invoked `aiService.generateQuickReply(...)` directly | Added `OfflineTranslationManager.kt` (ML Kit on-device `com.google.mlkit:translate:17.0.3` first) and routed `DMsScreen.kt` header toggle, context menu, and bubble button through it | `OfflineTranslationTest.kt` | DONE |
| P5.2 | No graceful cloud fallback when offline pack is missing while connected | `DMsScreen.kt` lacked unified offline-then-online fallback logic | `OfflineTranslationManager.translate(...)` falls back to `onlineFallback` only when connected and offline returns null; otherwise returns an actionable offline message | `TranslationFallbackTest.kt` | DONE |
| P5.3 | No plain inline Translate/Show original toggle on incoming chat bubbles | `TelegramChatBubble.kt` lacked an inline toggle parameter/control | Added optional `isTranslated` and `onTranslateClick` to `TelegramChatBubble.kt` with a 48dp `"Translate"` / `"Show original"` control (zero AI branding, zero word highlights) | `NoWordHighlightsTest.kt` | DONE |
| P5.4 | No offline translation pack manager or mobile-data guard | `LanguageSettingsScreen.kt` and `SettingsDataStore.kt` lacked pack UI and Wi-Fi-only preference | Added `allowMobileDataTranslationPacks` (default `false`), sign-in Wi-Fi pack queuing in `MainActivity.kt`, pack list with Download/Delete 48dp buttons + mobile-data toggle in `LanguageSettingsScreen.kt`, and enriched `SettingsSearchIndex.kt` | `TranslationPackSettingsTest.kt` | DONE |

## Section 6 — UI Polish, GIFs, and Motion (`P6.1`–`P6.6`)

| ID | Problem | Reason (file, function, line) | Fix | Test | Status |
|---|---|---|---|---|---|
| P6.1 | Check for non-uniform scaling on text/cards/containers | Audited `ui/screens/` and `ui/components/` for `scaleX`/`scaleY`; removed transition/card enter scale distortion from `EchoAnimations.kt` (`smoothSwitchSpec` line 133, `viewportFadeIn` lines 178–179) | Removed unnecessary `scaleIn` / `scaleX` / `scaleY` from screen and viewport fade-in transitions; kept intentional chess piece squash and image flip transforms | `NoShapeClippingTest.kt` | DONE |
| P6.2 | Profile setup fields/button could be obscured when soft keyboard opens | `ProfileSetupScreen.kt` root `Column` (lines 120–126) had `statusBarsPadding()` and `navigationBarsPadding()` but no `imePadding()` | Added `.imePadding()` to `ProfileSetupScreen.kt` alongside existing `verticalScroll(rememberScrollState())` (verified `EditProfileDialog.kt` already uses `LazyColumn` + `imePadding()`) | `ProfileSetupImeScrollTest.kt` | DONE |
| P6.3 | Animated GIFs displayed only their static first frame | `EchoTalkApplication.kt` `newImageLoader()` (lines 51–72) registered no Coil GIF decoder | Registered `ImageDecoderDecoder.Factory()` on API 28+ and `GifDecoder.Factory()` on API < 28 using `io.coil-kt:coil-gif:2.7.0` | `GifPlaybackTest.kt` | DONE |
| P6.4 | Verify no negative corner radii clip cards | Scanned all `.kt` files under `ui/screens` and `ui/components` | Verified zero negative `RoundedCornerShape` radii and added regression test | `NoShapeClippingTest.kt` | DONE |
| P6.5 | Missing stable keys on lazy lists | `SearchScreen.kt` (line 228), `HelpCenterScreen.kt` (line 133), and `LetterThreadScreen.kt` (line 392) called `items(...)` without `key` | Added stable `key = { ... }` lambdas to all three lazy list declarations | Code audit | DONE |
| P6.6 | Viewport fade-in took 380ms instead of 200–300ms | `EchoAnimations.kt` `viewportFadeIn` (line 164) used `380` ms and `smoothSwitchSpec` (line 125) used `280` ms with `scaleIn` | Tightened both enter transitions to `260ms` and exit to `200ms` (fade+slide), keeping full `Reduce Motion` `0ms` bypass | `ReduceMotionSettingTest.kt`, `NoShapeClippingTest.kt` | DONE |

## Section 7 — Settings Tab and Search (`P7.1`–`P7.3`)

| ID | Problem | Reason (file, function, line) | Fix | Test | Status |
|---|---|---|---|---|---|
| P7.1 | No dedicated Settings tab in bottom bar or navigation rail | `BottomNavBar.kt` `NavTab` enum (lines 84–99) listed only Profile, Chats, Discover, Rooms, Arcade, EchoBot | Added `NavTab.SETTINGS("settings", "Settings", Icons.Default.Settings)` to `NavTab.scrollableTabs` and `NavTab.allTabs` (propagates to `AdaptiveNavigationRail` automatically, both >= 48dp targets) and rendered `SettingsScreen` in `MainActivity.kt` with zero `"Coming soon"` text | `SettingsTabNavigationTest.kt` | DONE |
| P7.2 | No preference to open directly on Settings at launch | `SettingsDataStore.kt`, `EchoTalkRepository.kt`, `SettingsScreen.kt`, and `MainActivity.kt` had no `openSettingsOnLaunch` setting | Added `openSettingsOnLaunch: Boolean = false` end-to-end, toggle `settings_open_on_launch_switch` in `SettingsChatsPage`, and startup tab selection (including async DataStore hydration via `appSettings`) in `MainActivity.kt` | `OpenSettingsOnLaunchTest.kt` | DONE |
| P7.3 | New settings needed complete search discoverability and routing | `SettingsSearchIndex.kt` and `SettingsScreen.kt` (line 527) lacked `"open_settings_on_launch"` and offline translation keywords | Added `"open_settings_on_launch"` routed to `"chats"`, enriched `"languages"` keywords for offline packs/mobile data, and verified every index entry routes to a real `SettingsScreen` branch | `SettingsSearchTest.kt` | DONE |

## Section 8 — Network Resilience and Integrity (`P8.1`–`P8.3`)

| ID | Problem | Reason (file, function, line) | Fix | Test | Status |
|---|---|---|---|---|---|
| P8.1 | Transient retry defaulted to 2 retries and swallowed `CancellationException` | `ResilienceGuardian.kt` `executeSupabaseCall` (line 204) defaulted `maxTransientRetries = 2`, and `ErrorRecoveryManager.kt` (lines 144, 168) caught `Throwable` without rethrowing `CancellationException` | Bumped default `maxTransientRetries` to `3` with bounded exponential backoff (`400ms` to `3200ms`), rethrew `CancellationException`, and preserved foreground/network realtime reconnects | `RetryBackoffTest.kt` | DONE |
| P8.2 | Draft saves lacked immediate crash-safe local backup | `DraftsRepository.kt` sent RPCs directly with zero retries and no synchronous crash buffer | Added `LocalDraftCrashBuffer.kt` (instant `SharedPreferences.commit()` + `flushPendingSync` invoked in `ResilienceGuardian` uncaught crash handler) and wired into `DraftsRepository.kt` with offline read fallback | `DraftCrashRecoveryTest.kt` | DONE |
| P8.3 | Crash summary and diagnostics could record raw exception messages and device model | `ResilienceGuardian.kt` (lines 113, 181, 184, 262, 398) logged `throwable.message` / `e.message` and `Build.MODEL` | Replaced raw messages with `javaClass.simpleName`, removed `Build.MODEL` from diagnostics, and kept silent `runStartupSelfRepair` repairing invariants, stuck tasks, and stale temp files | `StartupSelfCheckTest.kt` | DONE |

---

## Added Dependencies

1. `com.google.mlkit:translate:17.0.3` — On-device ML Kit translation engine (offline-first chat translation).
2. `io.coil-kt:coil-gif:2.7.0` — Animated GIF decoding in Coil (`ImageDecoderDecoder` / `GifDecoder`).

## Files Changed / Added in Sections 4–8 (Key Summary)

- `/gradle/libs.versions.toml` — Declared `coil-gif` (`2.7.0`) and `mlkit-translate` (`17.0.3`).
- `/app/build.gradle.kts` — Added `coil-gif` and `mlkit-translate` implementation dependencies.
- `/app/src/main/AndroidManifest.xml` — Added `FOREGROUND_SERVICE_MEDIA_PLAYBACK` permission and `MediaPlaybackService` declaration.
- `/app/src/main/java/co/znxdnd/echotalk/EchoTalkApplication.kt` — Registered Coil GIF decoders in `newImageLoader()`.
- `/app/src/main/java/co/znxdnd/echotalk/MainActivity.kt` — Wired `onAppBackgrounded`, `keepMusicPlayingInBackground`, sign-in offline translation pack queuing, `NavTab.SETTINGS`, and `openSettingsOnLaunch` via collected `appSettings`.
- `/app/src/main/java/co/znxdnd/echotalk/media/MediaPlaybackService.kt` — New foreground media service (<300 lines).
- `/app/src/main/java/co/znxdnd/echotalk/media/MusicCacheManager.kt` — New bounded 500 MB LRU disk cache rejecting YouTube tracks (<300 lines).
- `/app/src/main/java/co/znxdnd/echotalk/media/SingleAudioCoordinator.kt` — New audio focus/owner arbitration (<300 lines).
- `/app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` — Reused single ExoPlayer, coordinated audio owner, background service sync, caching policy, and shared queue events.
- `/app/src/main/java/co/znxdnd/echotalk/translation/OfflineTranslationManager.kt` — New offline-first ML Kit translation & pack manager (<300 lines).
- `/app/src/main/java/co/znxdnd/echotalk/data/drafts/LocalDraftCrashBuffer.kt` — New crash-safe synchronous draft snapshot buffer (<300 lines).
- `/app/src/main/java/co/znxdnd/echotalk/data/drafts/DraftsRepository.kt` — Wired `LocalDraftCrashBuffer` and 3x transient retries.
- `/app/src/main/java/co/znxdnd/echotalk/data/local/SettingsDataStore.kt` — Added `keepMusicPlayingInBackground`, `allowMobileDataTranslationPacks`, `openSettingsOnLaunch`.
- `/app/src/main/java/co/znxdnd/echotalk/data/repository/EchoTalkRepository.kt` — Added setters for the three new settings above.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` — Added `NavTab.SETTINGS` to `scrollableTabs` and `allTabs`.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/TelegramChatBubble.kt` — Added optional plain 48dp `"Translate"` / `"Show original"` control for incoming text messages.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/EchoAnimations.kt` — Tuned fade+slide transitions to 200–260ms without scaling distortion, honoring Reduce Motion.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/DMsScreen.kt` — Wired offline-first translation into header toggle, context menu, and inline bubble toggle.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/languages/LanguageSettingsScreen.kt` — Added offline translation pack manager UI and mobile data toggle (default off).
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/ProfileSetupScreen.kt` — Added `.imePadding()` for soft keyboard safety.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt` — Added background music switch, cached music storage cleanup card, open-Settings-on-launch switch, and search routing.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsSearchIndex.kt` — Added/updated entries for `music_background`, `languages` (offline packs), and `open_settings_on_launch`.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/search/SearchScreen.kt`, `/app/src/main/java/co/znxdnd/echotalk/ui/screens/guide/HelpCenterScreen.kt`, `/app/src/main/java/co/znxdnd/echotalk/ui/screens/letters/LetterThreadScreen.kt` — Added stable `key` lambdas to lazy lists.
- `/app/src/main/java/co/znxdnd/echotalk/utils/ErrorRecoveryManager.kt` — Rethrew `CancellationException` and sanitized retry log messages.
- `/app/src/main/java/co/znxdnd/echotalk/utils/ResilienceGuardian.kt` — Bumped default transient retries to 3, flushed drafts on uncaught crash, sanitized logs/diagnostics (removed raw exception messages and `Build.MODEL`).
- New Section 5–8 test files (`app/src/test/java/co/znxdnd/echotalk/`): `OfflineTranslationTest.kt`, `TranslationFallbackTest.kt`, `NoWordHighlightsTest.kt`, `TranslationPackSettingsTest.kt`, `ProfileSetupImeScrollTest.kt`, `GifPlaybackTest.kt`, `NoShapeClippingTest.kt`, `ReduceMotionSettingTest.kt`, `SettingsTabNavigationTest.kt`, `OpenSettingsOnLaunchTest.kt`, `SettingsSearchTest.kt`, `RetryBackoffTest.kt`, `DraftCrashRecoveryTest.kt`, `StartupSelfCheckTest.kt`.

## `NEEDS_OUTSIDE_CODE`

- **Android/Gradle Build & Full Test Verification**: Per workspace rules, Gradle compilation and unit/Robolectric tests were skipped in this environment; run `./gradlew assembleDebug testDebugUnitTest` locally or in CI to confirm compilation and test pass status.
- **ML Kit On-Device Language Model Downloads**: First-time Wi-Fi downloads of the 5 default language packs (`es`, `fr`, `de`, `hi`, `ja`) require Google Play Services / ML Kit model hosting reachability on the target device.
- **Backend/Realtime Infrastructure**: Shared music queue synchronization and Supabase Auth/PostgREST/Realtime require the project's live Supabase schema and credentials configured in the environment.

## Device Checks to Run Manually

1. **Google Sign-In**: Tap "Continue with Google", select an account, and confirm EchoTalk enters the home experience without stalling.
2. **Background Music & Audio Exclusivity**: Play a track, background the app with "Keep music playing in the background" enabled (verify notification controls), then play a voice note or ambient sound and confirm no overlap occurs; toggle the setting off and confirm music pauses on background.
3. **Offline Translation**: Open Settings → Languages → Offline translation packs, verify mobile data toggle defaults off, download a pack on Wi-Fi, enable Airplane Mode, and tap "Translate" / "Show original" on an incoming DM bubble (no AI branding, no word highlights).
4. **GIFs, IME & Motion**: Open a chat containing an animated GIF and verify animation plays smoothly; open Profile Setup with the keyboard raised and confirm fields and Save/Continue remain scrollable above the keyboard; toggle Reduce Motion and verify snappy transitions.
5. **Settings Tab & Launch Preference**: Open the Settings tab from the bottom bar and navigation rail (on tablet/landscape), toggle "Open Settings when I open the app", restart EchoTalk, and confirm it lands on Settings; search Settings for `"music"`, `"offline translation"`, and `"launch"`.
6. **Resilience**: Compose a draft, force-stop/kill the app, relaunch, and verify recovery; toggle Airplane Mode on/off and verify pending messages retry and realtime presence reconnects cleanly.

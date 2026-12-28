# Music & Weather Redesign Report

## Dependency Added
- `androidx.media3:media3-session:1.4.1` (matches `media3 = "1.4.1"` in `gradle/libs.versions.toml` and added to `app/build.gradle.kts`). No other dependencies were added.

## Section 1 — Music as Its Own Message Type
| Item | Problem | Reason | Fix | Test | Status |
| --- | --- | --- | --- | --- | --- |
| 1.1 Structured payload | Shared songs traveled as text/audio rows with embedded codec strings and title previews. | `RoomMessageDto` and `DirectMessageDto` lacked `music_data`; `sendDirectMessage` sent `message_type = "audio"` and `sendRoomMessage` dropped music fields. | Added `MusicDataDto` (7 fields: `title`, `artist`, `artwork`, `source`, `track_ref`, `duration_ms`, `offline_allowed`) with local path stripping; updated both DTOs, mappers, `sendDirectMessage`, `sendRoomMessage`, and `EchoTalkRepository`. | `LegacyMusicMessageTest` | DONE |
| 1.2 Legacy compatibility | Older codec/prefixed songs needed to render without rewriting stored messages. | `toDomain()` and `LocalChatMessageEntity` only read `stickerPackId` codec strings. | Added non-mutating `resolveMusicTrack` and `detectLegacyMusicTrack` helpers used by DTO mappers and Room hydration. | `LegacyMusicMessageTest` | DONE |
| 1.3 Push notification privacy | Music share notification preview included the track title. | `sendDirectMessage` formatted `"Shared a song: <title>"`. | Switched DM text and push preview to `"Shared a song with you"` via `resolveMessageNotificationPreview`. | `MusicShareNotificationTest` | DONE |
| 1.4 Long-press menu | Music messages showed Edit, Copy Text, and Translate actions. | `MessengerFloatingTray` used a single action list for all message types. | Added dedicated music action list: Play, Save to Saved messages, Forward, Reply, Reactions (top bar), Delete, and Report. | Code verified | DONE |
| 1.5 Room timeline rendering | Public room timelines did not render music messages. | `PublicGroupChatTimeline` had branches for audio and text only. | Added music message branch rendering `MusicChatCard` and wiring Play/Save menu callbacks. | Code verified | DONE |

## Section 2 — Borderless Music Message Card
| Item | Problem | Reason | Fix | Test | Status |
| --- | --- | --- | --- | --- | --- |
| 2.1 Card layout | Previous music card sat inside a second chat bubble with outer shadow and always-visible slider thumb. | `TelegramChatBubble` wrapped `MusicChatCard` in a bubble `Surface`, and `MusicChatCard` used custom sizes and a third-party link label. | Created borderless tonal `MusicMessageCard` (`surfaceContainerHigh`, 20dp corners, 14dp padding, 0dp elevation, no border, 64dp artwork with 12dp corners and soft shadow, `SourcePill`, 4dp track with touch-only 12dp thumb, tabular figures, 52dp Play/Pause, 48dp Next/Listen Together/More, `"Plays while EchoTalk is open."` note). Removed bubble double-wrap and delegated `MusicChatCard` to it. | `TextFitTest` | DONE |

## Section 3 — Text Shapes
| Item | Problem | Reason | Fix | Test | Status |
| --- | --- | --- | --- | --- | --- |
| 3.1 Safe pills, titles, and body | Small labels had tight padding and seen ticks used negative letter spacing. | `TelegramChatBubble` applied negative letter spacing on `"✓✓"`, and room `"YOU"` pill used 4dp padding. | Created `SafeTextShapes.kt` (`EchoPill` with 8dp horizontal pad & 1 line, `EchoSingleLineTitle` with ellipsis and full-text dialog on long press, `EchoBodyText` wrapping freely). Removed negative letter spacing and updated `"YOU"` badge to 8dp horizontal padding. | `TextFitTest` | DONE |

## Section 4 — Background Playback, Media3 Session, Mini & Full Player
| Item | Problem | Reason | Fix | Test | Status |
| --- | --- | --- | --- | --- | --- |
| 4.1 Media3 session service | Playback lacked a `MediaSessionService` for lock-screen/system media controls. | `media3-session` dependency and `MediaSessionService` were missing. | Added `androidx.media3:media3-session:1.4.1`, created `EchoMediaService`, declared it in `AndroidManifest.xml` with `foregroundServiceType="mediaPlayback"`, and exposed `sharedPlayer()` with `MediaMetadata` on `MusicPlaybackManager`. Kept `MediaPlaybackService` and `MusicPlaybackActionReceiver` intact and aligned their stop/eligibility checks. | `MediaSessionTest`, `LockScreenMetadataTest` | DONE |
| 4.2 Audio focus & background rules | Transient focus gain auto-resumed playback, online-only tracks were not paused on background, and background setting defaulted to off. | `AUDIOFOCUS_GAIN` called `resume()`; `SettingsDataStore` and `MusicPlaybackManager` defaulted to `false`. | Defaulted `keepMusicPlayingInBackground` to `true`, removed auto-resume on `AUDIOFOCUS_GAIN`, paused online-only/embedded playback on background with `"ONLINE_ONLY_BACKGROUND"`, and neutralized user-facing error text. | `BackgroundPlaybackTest` | DONE |
| 4.3 Notifications & Settings | Needed rationale `"Show music controls when the screen is locked."` and graceful handling when denied. | No music-specific rationale or hidden-controls notice existed. | Added rationale dialog in `MainActivity` when licensed/uploaded playback begins without `POST_NOTIFICATIONS`, updated `SettingsChatsPage` subtitle to `"On by default"`, and added hidden-controls notice when denied. | `MediaNotificationPermissionTest` | DONE |
| 4.4 Mini & full player | Tapping the mini player jumped to chat instead of opening a full player. | No full player screen existed. | Created `FullMusicPlayerPage` (280dp artwork, 72dp Play/Pause, touch-only thumb with tabular timecodes, optional Shuffle/Repeat for queue, Listen Together) and wired `FloatingMusicMiniPlayer` to open it. | Code verified | DONE |

## Section 5 — Realistic Weather
| Item | Problem | Reason | Fix | Test | Status |
| --- | --- | --- | --- | --- | --- |
| 5.1 Runtime bitmap sprites & motion | Snow used plain circles, autumn/spring used single vector paths, and spawn lacked stratification. | `WeatherOverlay` drew flat circles and a single cached path per kind. | Added `WeatherSpriteAtlas` generating 8 six-arm snow crystals, 4 fluffy flakes, soft radial dust motes, 4 veined autumn leaves, and 5-petal notched spring blossoms into runtime bitmaps (zero binary files). Updated `WeatherOverlay` with 40/35/25 snow mix, 3 depth layers (35%/65%/90%), stratified horizontal spawn, gentle wind/sway/spin/tumble/circular drift, elliptical rain ripples, and summer light beams with upward glowing motes. Preserved 400ms fade, `FrameGovernor`, reduced motion, battery saver, and companion weather reactions. | `WeatherShapeTest`, `WeatherSpawnTest`, `WeatherPerfTest` | DONE |

## Section 6.2 — External / Outside Code
- Confirm the database `music_data` column and `"music"` value for `message_type` are live in both direct and room message tables (per prompt, server was not modified). Status: `NEEDS_OUTSIDE_CODE`.

## Section 6.3 — Device Checks Required
Per workspace rules, builds and tests were not executed in this turn. Run on device/emulator after building:
- `NEEDS_DEVICE_CHECK`: Send a licensed, uploaded, and online-only song in both a DM and a public room; verify borderless `MusicMessageCard`, `SourcePill`, touch-only thumb, and push notification reads `"Shared a song with you"` without the title.
- `NEEDS_DEVICE_CHECK`: Long-press a music message and confirm menu contains only Play, Save to Saved messages, Forward, Reply, Reactions, Delete, and Report.
- `NEEDS_DEVICE_CHECK`: Test system font scale at 200% on narrowest supported width across chat bubbles, pills, `MusicMessageCard`, and `FullMusicPlayerPage`.
- `NEEDS_DEVICE_CHECK`: Play a licensed/uploaded track, lock the screen, verify lock-screen artwork/title/artist controls via `EchoMediaService`, trigger a call/other audio app and confirm playback stays paused until Play is tapped.
- `NEEDS_DEVICE_CHECK`: Deny `POST_NOTIFICATIONS` on Android 13+ and confirm music still plays while Settings displays the hidden-controls notice.
- `NEEDS_DEVICE_CHECK`: Play an online-only track, background the app, and confirm playback pauses automatically.
- `NEEDS_DEVICE_CHECK`: Visually verify Snow, Autumn, Rain, Spring, and Summer overlays behind messages at 60fps, under Reduced Motion, Battery Saver, and with Aiko/Ichiro themes.

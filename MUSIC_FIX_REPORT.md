# Music Playback Fix Report

Package: `co.znxdnd.echotalk`

## 1. Original Pause & Stop Paths (Step 1 Audit)

Inspected in `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` prior to edits:

| Function | Original Line(s) | Trigger |
| --- | --- | --- |
| `ExoPlayerNativeAudioBackend.pause()` | 202–204 | Calls ExoPlayer `pause()` |
| `ExoPlayerNativeAudioBackend.stop()` | 211–214 | Calls ExoPlayer `stop()` and clears media items |
| `nativeCallbacks.onNativeReady` | 343 | Mirrors native `isPlaying` flag into playback state |
| `nativeCallbacks.onNativeIsPlayingChanged` | 362 | Native engine reports `isPlaying = false` |
| `nativeCallbacks.onNativeEnded` | 370 | Native stream reaches end (`isPlaying = false`, resets position to `0f`) |
| `focusChangeListener` | 381–390 | Calls `pause(fromSync = false)` on `AUDIOFOCUS_LOSS` and `AUDIOFOCUS_LOSS_TRANSIENT` |
| `resetForTests()` | 408 | Calls `stop(clearTrack = true)` |
| `toggleTrackPlayback(...)` | 472 | Calls `pause()` when tapping active playing track |
| `playTrack(...)` | 541–543, 552, 598 | Stops previous track/host, clears `isPlaying`, or calls `markFatalPlaybackError` |
| `startNativePlayback(...)` | 615, 620 | Calls `markFatalPlaybackError` or emits `PlayerHostCommand.Stop` |
| `startYouTubeIframePlayback(...)` | 645 | Calls `nativeBackend?.stop()` when switching engines |
| `handleNativePlaybackFailure(...)` | 679, 689 | Calls `markFatalPlaybackError` when refresh/fallback fails |
| `pause(fromSync)` | 693–715 | Pauses active engine and syncs Listen Together if not `fromSync` |
| `stop(clearTrack)` | 782–803 | Stops both engines, abandons focus, clears/stops playback state |
| `pausePreviewIfActive()` | 805–809 | Calls `stop(clearTrack = true)` |
| `resetForSessionEnd()` | 811–814 | Calls `stop(clearTrack = true)` |
| `onVoiceRecordingOrCallStarted()` | 816–820 | Calls `pause(fromSync = false)` |
| `onHostStateChanged(ytPlayerState)` | 861, 863 | YouTube state `2` (paused) and state `0` (ended) |
| `onHostError(errorCode)` | 940, 946 | Calls `markFatalPlaybackError` on unrecoverable YouTube host error |
| `markFatalPlaybackError(message)` | 960–971 | Stops playback and sets error message |
| `startOrJoinListenTogether(...)` | 1021 | Calls `pause(fromSync = true)` when joining paused session |
| `onIncomingSyncEvent(...)` | 1135 | Calls `pause(fromSync = true)` on incoming `"pause"` sync event |

## 2. Changes Made

| File | Function / Area | Change | Reason |
| --- | --- | --- | --- |
| `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` | Constants & `recordPauseReason` | Added `MAX_STREAM_RECOVERIES_PER_WINDOW = 3`, `STREAM_RECOVERY_WINDOW_MS = 60_000L`, `PREMATURE_END_THRESHOLD_SECONDS = 10f`, `STREAM_RECOVERY_FAILED_MESSAGE`, and always-on `Log.i("MusicPlaybackManager", "pause reason=$reason")`. | Standardized, PII-free pause/stop diagnostics across all stop paths. |
| `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` | Debug log hygiene | Removed raw error/URL logging; kept only `Log.i` pause reason and `BuildConfig.DEBUG`-guarded `Log.w(TAG, "YouTube host error $errorCode")`. | Prevent leaking URLs, track metadata, IDs, or tokens into logcat. |
| `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` | Audio focus lifecycle | Added `focusHeld`, `pausedByFocus`, and single reused `AudioFocusRequest` (`setWillPauseWhenDucked(false)`, `setAcceptsDelayedFocusGain(true)`). Skip redundant requests when `focusHeld == true`; abandon sets `focusHeld = false`. | Prevent premature ~1s stop from repeated/conflicting focus requests and ducking. |
| `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` | `focusChangeListener` | Ignores focus events while nothing is playing (except `AUDIOFOCUS_GAIN` when `pausedByFocus`); handles permanent loss (no auto-resume), transient loss (auto-resume on gain), and duckable loss (no-op). | Only pause/resume for real focus interruptions while playback is active. |
| `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` | Stream break recovery | Tracked `hasStartedPlayingForCurrentTrack`, rolling 60s `streamRecoveryTimestamps`, and injectable `clockMsProvider`. Mid-playback error or premature end (>10s before duration) refreshes and resumes at saved position; 3rd error within 60s pauses with `STREAM_RECOVERY_FAILED`, preserves position, sets `STREAM_RECOVERY_FAILED_MESSAGE`, enables external fallback, and abandons focus. Keeps YouTube embed as last fallback when refresh returns `null`. | Recover transparently from transient stream drops without resetting or stopping after ~1s; matches Step 7e (3rd error in 60s stops with recovery message). |
| `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` | `toggleTrackPlayback` | Resumes from `current.currentPositionSeconds` instead of `0f` when re-tapping the same track after `errorMessage != null`. | Allow users to continue from the exact stopped position after recovery failure. |
| `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` | `pause` / `pauseInternal` / `onVoiceRecordingOrCallStarted` / `stop` / `onIncomingSyncEvent` / `markFatalPlaybackError` | Kept public `pause(fromSync: Boolean = false)` signature unchanged; routed through `pauseInternal(fromSync, reason)`. Added `expectingNativePauseCallback` to avoid duplicate native pause logs. `onVoiceRecordingOrCallStarted()` uses `VOICE_OR_CALL` (no auto-resume). Sync `"pause"` uses `SYNC_PAUSE`; sync `"seek"` logs `SYNC_PAUSE` when paused and never resumes. `stop()` logs `STOPPED` when active media existed. | Ensure every stop path logs the exact reason and avoids unintended auto-resume. |
| `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt` | Test hooks | Added optional `clockMs` to `configureForTests` plus `...ForTests` helpers (`onAudioFocusChangeForTests`, `setAudioFocusHeldForTests`, `isFocusHeldForTests`, `isPausedByFocusForTests`, `onNativeErrorForTests`, `onNativeEndedForTests`, `onNativeIsPlayingChangedForTests`, `getPauseReasonsForTests`, `streamRecoveryCountForTests`). | Deterministic Robolectric unit testing with zero public signature renames. |
| `app/src/main/java/co/znxdnd/echotalk/ui/components/EmbeddedYouTubeAudioHost.kt` | `LaunchedEffect` `playerCommands.collect` | Guarded `LoadAndPlay` and `Play` to run `window.echoStop();` and `SeekTo` to return early when `activeEngine == PlaybackEngine.NATIVE_STREAM`. HTML/JS bridge left untouched. | Prevent hidden WebView embed from starting alongside or fighting native stream audio focus. |
| `app/src/test/java/co/znxdnd/echotalk/MusicPlaybackRecoveryTest.kt` | New unit test file | Added 9 Robolectric tests covering focus, recovery, premature end, resume from saved position, voice/call, and sync pause. | Verify recovery and pause-reason contracts without network, codecs, or `Thread.sleep`. |

Note: No public signatures were renamed. No UI cards, pickers, mini-player layouts, licensed catalogue entries, or track sources were modified.

## 3. Verification & Tests

Builds and tests were **not executed**, per workspace rules. Verification was performed by static code inspection only.

New test suite: `app/src/test/java/co/znxdnd/echotalk/MusicPlaybackRecoveryTest.kt` (**9 tests**):
1. `transient focus loss pauses and gain resumes from same position`
2. `permanent focus loss pauses and does not resume on its own`
3. `focus changes while nothing is playing do nothing`
4. `duckable transient focus loss keeps playback running`
5. `one stream error refreshes stream and resumes at saved position`
6. `three stream errors within sixty seconds stop with recovery message and keep position`
7. `premature stream end thirty seconds early recovers instead of logging track ended`
8. `tap on play after stream recovery stop resumes from saved position`
9. `voice call and sync pause log exact reasons and do not auto resume`

Existing test files checked statically for compatibility (unchanged):
- `app/src/test/java/co/znxdnd/echotalk/MusicPlaybackFallbackTest.kt`
- `app/src/test/java/co/znxdnd/echotalk/SessionIsolationTest.kt`

## 4. Expected Logcat Output

Every stop/pause path emits an `INFO` line under tag `MusicPlaybackManager`:

- `I/MusicPlaybackManager: pause reason=USER_PAUSE`
- `I/MusicPlaybackManager: pause reason=FOCUS_LOSS_PERMANENT`
- `I/MusicPlaybackManager: pause reason=FOCUS_LOSS_TRANSIENT`
- `I/MusicPlaybackManager: pause reason=VOICE_OR_CALL`
- `I/MusicPlaybackManager: pause reason=STREAM_ERROR`
- `I/MusicPlaybackManager: pause reason=STREAM_RECOVERY_FAILED`
- `I/MusicPlaybackManager: pause reason=TRACK_ENDED`
- `I/MusicPlaybackManager: pause reason=HOST_PAUSED`
- `I/MusicPlaybackManager: pause reason=SYNC_PAUSE`
- `I/MusicPlaybackManager: pause reason=STOPPED`

No user IDs, names, messages, track titles, video IDs, stream URLs, or tokens are written to logcat.

## 5. Real-Phone Check Status

Status: **`NEEDS_DEVICE_CHECK`**

Device verification steps:
1. Start a track and let it play continuously for 60 seconds without stopping after ~1 second.
2. Pause and resume playback; confirm playback continues from the same position.
3. Trigger an incoming call or start a voice note while playing; confirm playback pauses and does not unexpectedly restart on its own.
4. Capture logcat filtered to `MusicPlaybackManager` and confirm a `pause reason=<code>` line appears for every stop event.

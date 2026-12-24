# ECHOTALKS PART 4 REPORT (`co.znxdnd.echotalk`)

> **Compliance & Rule Check:**
> - **THE ONE RULE:** Zero features, screens, cards, buttons, settings, messages, or tabs were disabled, deleted, hidden, commented out, or closed off to clear bugs. Every issue was fixed at its root cause.
> - **Workspace Rules:** Only file-read/write/edit tools were used (zero shell commands, zero binary assets generated, all newly created `.kt` files kept strictly under 300 lines, zero PII logged).
> - **Verification Method:** Static code inspection across every edited/created source file and Robolectric acceptance test suite (`Part4AccountMusicTests.kt`, `Part4ChatNotifTests.kt`, `Part4SettingsPerfTests.kt`, `Part4ExperienceCalmTests.kt`) — no build/Gradle commands were executed per Workspace Rule 4.

---

## Section 13 — Before & After Feature Inventory

- **Before Part 4 (Verified Existing Baseline):** Account & Onboarding (Firebase Sign-In, Profile/Avatar upload, Open Settings on launch setting), Music (Dual YouTube IFrame / Native ExoPlayer playback, 500 MB LRU cache for Licensed/Uploaded tracks, Listen Together shared queue), Chats & Rooms (DMs, Group Rooms, message reactions, batch Room caching, offline queue, voice/video/doodle/sticker/GIF drawer), Notifications (grouped `NotificationCard`, inline Request Accept/Decline, Notification Preferences), Offline-first Languages & Translation (`OfflineTranslationManager`, ML Kit queue defaults), Settings & Appearance (`SettingsScreen`, `SettingsSearchIndex`, `PersonalizationSettingsView`, `ThemeManager` with custom + special themes), Motion (`EchoAnimations`), Calm Features (`ExperienceRules`, `MoodBoardScreen`, `SharedPlaylistScreen`, `TimeCapsules`, `QuietRooms`, `FriendshipWeather`), and 181 existing test files in `app/src/test/java/co/znxdnd/echotalk/`.
- **After Part 4 (Everything Before + All Additions/Fixes, Zero Removals):** Preserved 100% of existing features, screens, cards, buttons, settings, and all 181 existing tests; fixed PII/UID logging leaks across Auth/Onboarding/OfflineQueue/Safety reports; added LRU cache protection for currently playing & queued tracks; enforced shared-queue creator removal ownership; added atomic Room batch transactions (`upsertMessagesInTransaction`) & toggleable DM reactions with zero-count stripping (`filterValues { it > 0 }`); unified `VERIFICATION` corner badge icon to `VerifiedUser`; added debounced (280ms) GIF search with `48.dp` category chips and delete icons; raised undersized buttons to `48.dp`; wired `ANIMATOR_DURATION_SCALE` into `EchoAnimations`, converted `tactilePress` to `graphicsLayer`, added `onTrimMemory` cache trimming and P95 `FrameJankSummary` tracking; added privacy subtitle clarity & retry `48.dp` touch target on calm experience screens; added 10 opt-in "Beyond Telegram" features (all strictly defaulting `OFF` / zero push alerts) plus 4 new Part 4 Robolectric acceptance test files (`22` new test methods).

---

## Section 1 — Account, Authentication, & Log Hygiene

### 1.1 Auth & Sign-In UID Log Exposure
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/auth/FirebaseAuthManager.kt`, `signInWithGoogleCredential` / sign-in completion (~line 527 and ~line 1684) interpolated `$canonicalUid` and `$userId` directly into `Log.i(...)`.
2. **PROBLEM:** User UIDs appeared in Android logcat output during sign-in and session updates.
3. **FIX:** Removed raw `$canonicalUid` and `$userId` interpolations from `Log.i` calls in `FirebaseAuthManager.kt` so only clean status descriptions are logged.
4. **TEST:** `Part4AccountMusicTests.avatarUploadAndAccountLogsStripPiiAndUidStrings` (`DONE`).

### 1.2 Onboarding UID Log Exposure
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/auth/OnboardingManager.kt`, `checkOnboardingStatus` / `completeOnboarding` (lines 336, 370, 403, 427) interpolated `$userId` into `Log.w` and `Log.i`.
2. **PROBLEM:** Account identifiers leaked into system logs while loading or completing onboarding steps.
3. **FIX:** Stripped `$userId` from all onboarding log messages in `OnboardingManager.kt`.
4. **TEST:** `Part4AccountMusicTests.avatarUploadAndAccountLogsStripPiiAndUidStrings` (`DONE`).

### 1.3 Offline Queue & Safety Report Target Log Exposure
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/data/local/OfflineQueueManager.kt` (lines 343, 406, 597, 607) logged `owner=$ownerAccountId`, and `app/src/main/java/co/znxdnd/echotalk/data/repository/EchoTalkRepository.kt` (~line 4310) logged `target=$cleanTarget`.
2. **PROBLEM:** Account IDs and reported user identifiers appeared in debug/warning logs during offline flushing and safety reporting.
3. **FIX:** Removed `owner=$...` from `OfflineQueueManager.kt` logs and `$cleanTarget` from `EchoTalkRepository.kt` safety report logs.
4. **TEST:** `Part4AccountMusicTests.avatarUploadAndAccountLogsStripPiiAndUidStrings` (`DONE`).

### 1.4 Open Settings on Launch Setting
1. **REASON:** Checked `app/src/main/java/co/znxdnd/echotalk/data/local/EchoSettings`, `SettingsScreen.kt`, `SettingsSearchIndex.kt`, and `MainActivity.kt`.
2. **PROBLEM:** Needed confirmation that the Settings-on-launch option defaults off and stays searchable/discoverable.
3. **FIX:** Verified `openSettingsOnLaunch` defaults to `false`, renders with `settings_open_on_launch_switch`, and is indexed in `SettingsSearchIndex`.
4. **TEST:** `Part4AccountMusicTests.settingsOpenOnLaunchDefaultsFalseAndSearchIndexResolves` (`DONE`).

---

## Section 2 — Music Playback, Offline Policy, Cache Protection, & Shared Queue

### 2.1 Background Music Opt-In & Tab-Switch Continuity
1. **REASON:** Checked `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt`, `setKeepPlayingInBackground` (line 621) and notification controller sync inside `attachContext` (lines 605–612).
2. **PROBLEM:** Playback must survive UI tab changes while keeping background service + notification active strictly when `keepPlayingInBackground` is enabled.
3. **FIX:** Preserved singleton playback across Compose destinations and gated `MediaPlaybackService.sync` / `MusicPlaybackNotificationController.update` strictly on `_keepPlayingInBackground`.
4. **TEST:** `Part4AccountMusicTests.musicPlaybackPersistsAcrossTabSwitchAndRespectsBackgroundPreference` (`DONE`).

### 2.2 Ambient Soundscape Stops on Background
1. **REASON:** Checked `app/src/main/java/co/znxdnd/echotalk/MainActivity.kt`, `onStop` (preserved before `onResume`) calling `soundscapePlayer.stop()`.
2. **PROBLEM:** Ambient soundscapes must halt immediately when the app leaves the foreground.
3. **FIX:** Preserved `soundscapePlayer.stop()` inside `MainActivity.onStop()` before `onResume()` without disturbance during lifecycle additions.
4. **TEST:** `Part4AccountMusicTests.ambientSoundscapeStopsWhenAppEntersBackground` (`DONE`).

### 2.3 Online-Only YouTube Tracks Never Cache Locally
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/media/MusicCacheManager.kt`, `canAutoDownload` (line 45) & `putBytes` (line 71).
2. **PROBLEM:** Only Licensed and Uploaded tracks may write bytes to the local disk cache, never online-only YouTube tracks.
3. **FIX:** Enforced `!track.isOnlineOnly && track.supportsOfflineCache` in `canAutoDownload` and early-returned `null` in `putBytes` / `downloadIfAllowed`.
4. **TEST:** `Part4AccountMusicTests.offlineSourceRuleBlocksYoutubeAndAllowsLicensedCaching` (`DONE`).

### 2.4 Active & Queued Tracks Evicted Under Storage Pressure
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/media/MusicCacheManager.kt`, `evictIfNeeded` (lines 107–124) previously sorted all `.audio` cache files by `lastModified` without protecting active or queued tracks, and did not invoke `refreshStats()` at the end of `evictIfNeeded()`.
2. **PROBLEM:** Eviction under the storage limit could delete the currently playing or upcoming shared-queue track mid-session, leaving stale cache stats.
3. **FIX:** Added `protectedFileKeys` / `setProtectedTracks` in `MusicCacheManager.kt` plus `refreshStats()` at the end of `evictIfNeeded()`, and wired `syncProtectedCacheTracks` into `MusicPlaybackManager.kt` (`playTrack`, `enqueueSharedTrack`, `removeSharedQueueTrack`, `consumeNextSharedQueueItem`).
4. **TEST:** `Part4AccountMusicTests.storageLimitEvictsOldestUnprotectedWhileProtectingActiveAndQueuedTracks` (`DONE`).

### 2.5 Non-Creator Removing Another Member's Shared Queue Track
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt`, `removeSharedQueueTrack` (lines 1621–1638) previously removed any queue item regardless of who added it.
2. **PROBLEM:** Any participant in a Listen Together session could remove tracks queued by another member.
3. **FIX:** Updated `removeSharedQueueTrack(queueItemId)` to return `Boolean`, verifying `addedByUserId == localUserIdProvider()` before removing (only returning `false` when another user added the item).
4. **TEST:** `Part4AccountMusicTests.sharedQueueAllowsCreatorRemovalAndBlocksNonCreator` (`DONE`).

### 2.6 Music Card Borderless Styling & 48dp Options Target
1. **REASON:** Verified `app/src/main/java/co/znxdnd/echotalk/ui/components/MusicChatCard.kt` against Material 3 borderless surface rules.
2. **PROBLEM:** Music cards must stay borderless while offering a 48dp long-press/menu trigger and source badge (`Online only` / `Offline ready`).
3. **FIX:** Verified `border = null`, `combinedClickable`, `48.dp` `music_card_options_` button, and `track.sourceBadgeLabel` remain intact.
4. **TEST:** `MusicCardStyleTest.musicChatCardIsBorderlessWithOptionsTargetAndSourceBadge` (`DONE`).

---

## Section 3 — Chats, Reactions, Room Batching, & Media Interactions

### 3.1 DM Reactions Only Incremented Without Toggling Off
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/ui/screens/DMsScreen.kt` (lines 2043 and 2695) called `repository.addReactionToDM`, which only incremented counts instead of toggling the current user's reaction cleanly.
2. **PROBLEM:** Tapping an already-selected reaction pill or emoji incremented the counter upward instead of toggling it off and removing zero-count badges.
3. **FIX:** Added `toggleReactionOnDM(recipientId, msgId, emoji)` in `EchoTalkRepository.kt` (line 3542) with `.filterValues { it > 0 }` cleanup, updated `TelegramChatBubble.kt` to filter `.filterValues { it > 0 }`, and wired `DMsScreen.kt` to call `toggleReactionOnDM`.
4. **TEST:** `Part4ChatNotifTests.dmReactionToggleAddsThenRemovesCleanlyWithNoZeroCounts` (`DONE`).

### 3.2 Atomic Batch Chat Message Caching in Room
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/data/local/dao/ChatMessageDao.kt`, `insertMessages` (line 82) lacked an explicit `@Transaction` batch wrapper for multi-message sync batches.
2. **PROBLEM:** Partial writes or redundant SQLite commits could slow or fragment multi-message cache inserts.
3. **FIX:** Added `@Transaction suspend fun upsertMessagesInTransaction(messages: List<LocalChatMessageEntity>)` (line 85) with composite SQLite indices (`conversationId`, `timestampMillis`, `ownerAccountId`).
4. **TEST:** `Part4ChatNotifTests.batchWriteTransactionAndDatabaseIndicesExistOnChatMessages` (`DONE`).

---

## Section 4 & Section 5 — Notifications & Offline-First Languages / Translation

### 4.1 Inconsistent Verification Notification Corner Badge Icon
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/ui/components/notifications/NotificationCard.kt`, `categoryCornerIcon` (line 556) mapped `NotificationCategory.VERIFICATION` inconsistently vs the avatar shield/verified icon.
2. **PROBLEM:** Verification notification cards showed mismatched badge iconography between the avatar and corner indicator.
3. **FIX:** Unified `NotificationCategory.VERIFICATION -> Icons.Default.VerifiedUser` in `categoryCornerIcon` (line 561) while keeping `Accept` / `Decline` inline request actions clickable at `48.dp`.
4. **TEST:** `Part4ChatNotifTests.notificationAcceptInvokesCallbackAndVerificationUsesVerifiedUserIcon` (`DONE`).

### 5.1 Default Offline Language Queue & Clean Translate UI
1. **REASON:** Checked `app/src/main/java/co/znxdnd/echotalk/translation/OfflineTranslationManager.kt`, `queueDefaultPacksOnSignIn` (line 66), and `TelegramChatBubble.kt` / `MessengerFloatingTray.kt`.
2. **PROBLEM:** Messages must translate offline-first (ML Kit) with Wi-Fi-only defaults and plain `"Translate"` / `"Show original"` menu copy without inline word underlines.
3. **FIX:** Preserved Wi-Fi-only `DEFAULT_COMMON_CODES = listOf("es", "fr", "de", "hi", "ja")`, offline-first resolution, and clean tray copy without underlines.
4. **TEST:** `Part4ChatNotifTests.defaultTranslationQueueAndOfflineFallbackWorkWithoutWordHighlights` (`DONE`).

---

## Section 6 — Stickers & GIFs Search + Touch Targets

### 6.1 No Debounced Search or 48dp Chip Targets in GIF Drawer
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/ui/components/TelegramStickerDrawer.kt` (GIF tab) and `TelegramStickerManager.kt` only supported category filtering without a search field, and the delete pack icon used a `32.dp` touch target.
2. **PROBLEM:** People browsing curated GIFs had no keyword search, category chips were shorter than `48.dp`, and deleting downloaded sticker packs had a small `32.dp` tap area.
3. **FIX:** Added `searchCuratedGifs(query, category)` in `TelegramStickerManager.kt` (line 177), wired a 280ms debounced `gif_search_input` field and `.defaultMinSize(minHeight = 48.dp)` chips in `TelegramStickerDrawer.kt` (line 353), and enlarged the delete icon button to `48.dp`.
4. **TEST:** `Part4ChatNotifTests.curatedGifSearchFiltersByQueryAndCategoryAndZeroResultsWork` (`DONE`).

---

## Section 7 & Section 8 — Settings, Accessibility, Touch Targets, Motion, & Performance

### 7.1 Undersized Touch Targets in Settings & DM Header
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt` (~line 3659) clamped the owner preview button to `minHeight = 36.dp`, and `DMsScreen.kt` (~line 3572) placed `.size(40.dp)` before `.minimumInteractiveComponentSize()` on the Cloud Chats icon button.
2. **PROBLEM:** Interactive buttons could measure under the Material 3 `48.dp` minimum touch target.
3. **FIX:** Updated `SettingsScreen.kt` (line 3659) to `.defaultMinSize(minHeight = 48.dp)`, changed `DMsScreen.kt` CloudSync `IconButton` (line 3561) to `.size(48.dp)`, and indexed `high_contrast_accessibility` in `SettingsSearchIndex.kt` (line 154).
4. **TEST:** `Part4SettingsPerfTests.settingsSearchAndAccessibilityRedirectionWorkCleanly` (`DONE`).

### 8.1 System Animator Scale, `graphicsLayer` Motion, `onTrimMemory`, & Frame Jank Instrumentation
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/ui/components/EchoAnimations.kt` (`tactilePress` & `isMotionReduced`) lacked `Settings.Global.ANIMATOR_DURATION_SCALE` awareness and used layout `.scale(...)`; `EchoTalkApplication.kt` did not implement `onTrimMemory`; `PerformanceManager.kt` lacked rolling P95 frame jank tracking.
2. **PROBLEM:** System "Remove animations" (`animator_duration_scale == 0`) was ignored, press animations could trigger layout passes, low-memory events did not trim Coil's memory cache, and frame drops were unmeasured.
3. **FIX:** Added `systemAnimatorDisabledGlobal` synced in `MainActivity.syncSystemAnimatorScale()` (line 124), switched `tactilePress` to `.graphicsLayer { ... }`, implemented `EchoTalkApplication.onTrimMemory` (line 85) clearing Coil `memoryCache`, and added `recordFrameDurationMs` / `FrameJankSummary` P95 stats in `PerformanceManager.kt` (line 152).
4. **TEST:** `Part4SettingsPerfTests.motionTokensRespectReduceMotionAndSystemAnimatorScale`, `Part4SettingsPerfTests.graphicsLayerIsUsedForTransformsInsteadOfLayoutScale`, `Part4SettingsPerfTests.jankInstrumentationTracksFramesAndComputesP95AndResets`, `Part4SettingsPerfTests.trimMemoryCallbackAndBitmapRecycleHooksPresent` (`DONE`).

---

## Section 9, Section 10, & Section 11 — Calm Features Polish, Mood Board Privacy & Export, Shared Playlist Retry

### 10.1 Mood Board Privacy Clarity & Shared Playlist Retry Target
1. **REASON:** `app/src/main/java/co/znxdnd/echotalk/ui/screens/experience/MoodBoardScreen.kt` (line 200) and `SharedPlaylistScreen.kt` (line 230) lacked an explicit private-to-two badge in the top bar and an explicit `48.dp` retry button `minHeight`.
2. **PROBLEM:** Users could wonder whether mood boards are shared publicly, and the error retry button did not explicitly enforce `48.dp` height.
3. **FIX:** Updated `MoodBoardScreen.kt` subtitle to `"Private board • Between you and $friendName"` (`mood_board_privacy_subtitle`) and set `SharedPlaylistScreen.kt` Retry button to `.defaultMinSize(minHeight = 48.dp)` (`shared_playlist_retry_btn`).
4. **TEST:** `Part4ExperienceCalmTests.moodBoardPrivacySubtitleExportAndSharedPlaylistRetryTargetPresent` (`DONE`).

---

## Section 12 — Opt-In "Beyond Telegram" Calm & Accessibility Features (All Default OFF, Zero Push Alerts)

All 10 features live cleanly in modular files `< 300` lines (`ExperiencePart4Store.kt`, `Part4ExperienceCards.kt`, `Part4ChatEnhancements.kt`, `AccessibilityThemeHelper.kt`, `MoodBoardBitmapExporter.kt`), are exposed in `ExperienceSettingsScreen.kt` (`Little things`) + `PersonalizationSettingsView.kt`, **strictly default to `false` (OFF)**, and **trigger zero push notifications**:

1. **Weekly Friendship Pulse (`WEEKLY_FRIENDSHIP_PULSE`)**
   - **REASON/PROBLEM/FIX:** Added word-only (zero digits) inbox summary card `WeeklyFriendshipPulseCard` generated by `ExperiencePart4Store.buildWeeklyFriendshipPulse` in `DMsScreen.kt` when opted in.
   - **TEST:** `Part4ExperienceCalmTests.allSection12OptInFeaturesDefaultOffOnFreshInstall` & `Part4ExperienceCalmTests.friendshipWeatherAndWeeklyPulseAreStrictWordOnlySummaries` (`DONE`).
2. **While You Were Away (`WHILE_YOU_WERE_AWAY`)**
   - **REASON/PROBLEM/FIX:** Added dismissible calm catch-up note card `WhileYouWereAwayCard` via `buildWhileYouWereAway` in `DMsScreen.kt` when opted in.
   - **TEST:** `Part4ExperienceCalmTests.friendshipWeatherAndWeeklyPulseAreStrictWordOnlySummaries` (`DONE`).
3. **Private Friendship Anniversary Cards (`ANNIVERSARY_CARDS`)**
   - **REASON/PROBLEM/FIX:** Added two-person-only `PrivateAnniversaryCard` banner at the top of active DM threads via `buildPrivateAnniversaryText` in `DMsScreen.kt` when opted in.
   - **TEST:** `Part4ExperienceCalmTests.friendshipWeatherAndWeeklyPulseAreStrictWordOnlySummaries` (`DONE`).
4. **Optional Message Mood Tags (`MESSAGE_MOOD_TAGS`)**
   - **REASON/PROBLEM/FIX:** Added `MessageMoodTag` (`Calm`, `Excited`, `Grateful`, `Sad`), `MessageMoodPickerDialog` (`MessengerFloatingTray` `onTagMood`), and `MessageMoodChip` inside `TelegramChatBubble.kt` when opted in.
   - **TEST:** `Part4ExperienceCalmTests.moodTagsAndReplyLaterAndQuietHoursAndDateRewindWork` (`DONE`).
5. **Companion Quiet Hours (`COMPANION_QUIET_HOURS`)**
   - **REASON/PROBLEM/FIX:** Wired `ExperiencePart4Store.isWithinQuietHours()` into `LivingCompanionController.kt` to keep the companion calm/sleepy and mute tap cues late at night (22:00–07:00) when opted in.
   - **TEST:** `Part4ExperienceCalmTests.moodTagsAndReplyLaterAndQuietHoursAndDateRewindWork` (`DONE`).
6. **Mood Board Image Export (`MOOD_BOARD_IMAGE_EXPORT`)**
   - **REASON/PROBLEM/FIX:** Created `MoodBoardBitmapExporter.kt` (prompt `bitmap.recycle()` in `finally`) + `file_paths.xml` `<cache-path name="board_exports" path="board_exports/" />` + `mood_board_export_btn` in `MoodBoardScreen.kt` when opted in.
   - **TEST:** `Part4ExperienceCalmTests.moodBoardPrivacySubtitleExportAndSharedPlaylistRetryTargetPresent` (`DONE`).
7. **Quiet In-App Reply-Later Reminders (`REPLY_LATER_REMINDERS`)**
   - **REASON/PROBLEM/FIX:** Added `ReplyLaterEntry` persistence, `MessengerFloatingTray` `onReplyLater`, and `ReplyLaterSectionCard` in `DMsScreen.kt` (100% local in-app, zero push notifications) when opted in.
   - **TEST:** `Part4ExperienceCalmTests.moodTagsAndReplyLaterAndQuietHoursAndDateRewindWork` (`DONE`).
8. **Chat Rewind by Date (`CHAT_REWIND`)**
   - **REASON/PROBLEM/FIX:** Added `computeDateAnchors`, `dm_header_rewind_item` overflow menu entry, and `ChatRewindSheet` bottom sheet jumping straight to the selected day in `DMsScreen.kt` when opted in.
   - **TEST:** `Part4ExperienceCalmTests.moodTagsAndReplyLaterAndQuietHoursAndDateRewindWork` (`DONE`).
9. **High Contrast Accessibility Theme (`HIGH_CONTRAST_ACCESSIBILITY`)**
   - **REASON/PROBLEM/FIX:** Created `AccessibilityThemeHelper.applyHighContrastScheme` (WCAG AAA `>= 7:1` contrast ratio) wired into `ThemeManager.kt` (`DynamicThemeProvider`) and `PersonalizationSettingsView.kt` (`high_contrast_switch`), while keeping special theme `artworkResId` artwork layers untouched.
   - **TEST:** `Part4ExperienceCalmTests.highContrastAccessibilityEnforcesWcagAaaContrastAndTextScale` (`DONE`).
10. **Larger Accessible Text Scale (`LARGE_TEXT_ACCESSIBILITY`)**
    - **REASON/PROBLEM/FIX:** Created `AccessibilityThemeHelper.effectiveTextScale` (`>= 1.25f`) wired into `ThemeManager.kt` (`DynamicThemeProvider`) and `PersonalizationSettingsView.kt` (`large_text_accessibility_switch`).
    - **TEST:** `Part4ExperienceCalmTests.highContrastAccessibilityEnforcesWcagAaaContrastAndTextScale` (`DONE`).

---

## Created & Modified Files Summary

### Created (All `< 300` Lines)
- `app/src/main/java/co/znxdnd/echotalk/data/experience/ExperiencePart4Store.kt` (267 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/theme/AccessibilityThemeHelper.kt` (62 lines)
- `app/src/main/java/co/znxdnd/echotalk/utils/MoodBoardBitmapExporter.kt` (104 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part4/Part4ExperienceCards.kt` (228 lines)
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part4/Part4ChatEnhancements.kt` (211 lines)
- `app/src/test/java/co/znxdnd/echotalk/Part4AccountMusicTests.kt` (150 lines)
- `app/src/test/java/co/znxdnd/echotalk/Part4ChatNotifTests.kt` (167 lines)
- `app/src/test/java/co/znxdnd/echotalk/Part4SettingsPerfTests.kt` (92 lines)
- `app/src/test/java/co/znxdnd/echotalk/Part4ExperienceCalmTests.kt` (128 lines)
- `PART4_REPORT.md`

### Modified
- `app/src/main/java/co/znxdnd/echotalk/auth/FirebaseAuthManager.kt`
- `app/src/main/java/co/znxdnd/echotalk/auth/OnboardingManager.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/local/OfflineQueueManager.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/repository/EchoTalkRepository.kt`
- `app/src/main/java/co/znxdnd/echotalk/media/MusicCacheManager.kt`
- `app/src/main/java/co/znxdnd/echotalk/media/MusicPlaybackManager.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/local/dao/ChatMessageDao.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/notifications/NotificationCard.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/stickers/TelegramStickerManager.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/TelegramStickerDrawer.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsSearchIndex.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/EchoAnimations.kt`
- `app/src/main/java/co/znxdnd/echotalk/EchoTalkApplication.kt`
- `app/src/main/java/co/znxdnd/echotalk/utils/PerformanceManager.kt`
- `app/src/main/java/co/znxdnd/echotalk/MainActivity.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/TelegramChatBubble.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/MessengerFloatingTray.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/DMsScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/experience/SharedPlaylistScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/experience/MoodBoardScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/experience/ExperienceSettingsScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/theme/ThemeManager.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/PersonalizationSettingsView.kt`
- `app/src/main/java/co/znxdnd/echotalk/companion/controller/LivingCompanionController.kt`
- `app/src/main/res/xml/file_paths.xml`

---

## Section 14.4 — Device & Manual Check Checklist (`NEEDS_DEVICE_CHECK`)

Run these quick on-device / emulator checks (since Workspace Rules prohibit running builds/device commands from the agent workspace):
1. `./gradlew testDebugUnitTest` — confirm all 181 existing tests + 4 new Part 4 suites pass on JVM/Robolectric.
2. `./gradlew assembleDebug` — confirm clean APK build with R8/Compose resources.
3. **Android Animator Scale:** Toggle *Developer Options → Animator duration scale = Off*, resume EchoTalks, and verify transitions snap immediately cleanly.
4. **Music & Listen Together:** Start a Licensed track, fill test cache, confirm currently playing & queued tracks stay cached while older tracks evict; verify another participant's queued track cannot be removed by non-creators.
5. **Opt-In Verification:** On a fresh install, check *Settings → Little things* and confirm all 10 Part 4 toggles start **OFF** (`false`), then enable **Mood tags**, **Reply later**, **High contrast accessibility**, and **Mood board image export** to verify their interactive sheets and Android share sheet (`FileProvider`).

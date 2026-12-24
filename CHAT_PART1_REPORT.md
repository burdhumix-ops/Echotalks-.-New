# EchoTalks Part 1 Report

Package: `co.znxdnd.echotalk`
Verification mode: Code inspection and written unit/Robolectric tests only (no shell commands, builds, or test runs executed per workspace rules).

---

## Section 1: Chat Images, Doodles, Videos and Audio

### 1.1 Chat media pipeline (`vault-image-intake` + `chat-media`)
- **Problem:** Chat and room images needed one unified safety-intake and `chat-media` upload pipeline without sending `item_ref` or exceeding the 900 KB limit.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/data/media/ChatMediaPreparer.kt` previously started JPEG at quality 85, stepped down by 8 to 50, and allowed up to 20 MB; no dedicated `co.znxdnd.echotalk.chatmedia.ChatMediaPipeline` existed.
- **Fix:** Added `ChatMediaPipeline`, `SafetyIntake`, `ChatMediaKind`, `PreparedFile`, `IntakeResult`, and `SentMedia` enforcing `MAX_IMAGE_BYTES = 900 * 1024`, omitting `item_ref`, blocking with `"This file can't be sent."`, falling back to `chat-media` at `"$uid/${UUID.randomUUID()}.$ext"` on `"unconfigured"`, and updating `ChatMediaPreparer` to start at JPEG quality 90 stepping by 5 down to 10 with a 900 KB cap.
- **Test:** `SendWithMediaTest` (`app/src/test/java/co/znxdnd/echotalk/SendWithMediaTest.kt`)
- **Status:** DONE (server step below is `NEEDS_OUTSIDE_CODE`)

### 1.2–1.6 Image prep, doodles, video/audio, upload states, existing send paths
- **Problem:** Media preparation and send paths needed EXIF stripping, 900 KB cap, PNG-to-JPEG doodle fallback, real MIME types, Sending/Sent/Retry states, and reuse of existing DM/room send functions.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/data/media/ChatMediaPreparer.kt` (`CHAT_IMAGE_JPEG_QUALITY`, `compressJpegWithinLimit`) and `MediaBatchSender.kt`.
- **Fix:** Updated `ChatMediaPreparer` to JPEG 90 stepping by 5 with 900 KB cap and PNG fallback to JPEG when oversized; reused existing `sendDM` / `sendRoomMessage` media paths.
- **Test:** `ImagePrepareTest`, `DoodleSendTest`, `ChatVideoAudioUploadTest`, `ChatUploadStateTest`, `SendWithMediaTest`
- **Status:** DONE

---

## Section 2: Message Requests, Sent and Received

### 2.1–2.4 Two full pages, friend/message requests, double-tap protection
- **Problem:** Requests needed separate Received and Sent pages with Pending/Done groups, 48 dp actions, confirmation dialogs naming the person, double-tap guards, and privacy controls.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/ui/screens/requests/MessageRequestsHub.kt` already separated Received/Sent using `SingleChoiceSegmentedButtonRow` with Pending/Done, confirmation dialogs, and `inFlightIds` button disabling, while `RequestPrivacyQuickCard` lacked Ghost mode and Show online status switches and mapped "Stop receiving messages" to `"Nobody"` instead of `"Approved Connections"` (Friends only).
- **Fix:** Added `ghostMode` and `showOnlineStatus` switches (with 1-line explanations) to `RequestPrivacyQuickCard`, aligned `"Stop receiving messages"` to toggle between `"Approved Connections"` (Friends only) and `"Everyone"`, and wired both settings and callbacks through `DmInboxPane.kt` and `DMsScreen.kt`.
- **Test:** `RequestPagesTest`, `FriendRequestListTest`, `MessageRequestStateTest`, `RequestDoubleTapTest`, `RequestPrivacyControlsTest`, `RequestEmptyStateTest`
- **Status:** DONE

---

## Section 3: Google Drive Connected With Sign-In Email

### 3.1–3.5 OAuth `drive.file`, multipart/resumable upload, error mapping, status card, story limits
- **Problem:** Drive integration needed a clean `drive.file` `DriveAuthorizer`, shared `DriveHttp.client`, `DriveException.from(code, body)` messages, no PII/file-ID logging, theme-only status card colors, Needs attention state, Disconnect confirmation, and unchanged Story limits.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/data/storage/GoogleDriveVaultService.kt` line 95 logged `committed.driveFileId`; `app/src/main/java/co/znxdnd/echotalk/ui/screens/storage/DriveConnectionStatusCard.kt` lines 51–53 hardcoded `Color(0xFF10B981)` and lacked `Needs attention`, `Disconnect` confirmation, and `Change email` on mismatch; no `DriveUploadSupport.kt` existed.
- **Fix:** Removed `committed.driveFileId` from `Log.i`, added `DriveUploadSupport.kt` (`DRIVE_FILE_SCOPE`, `DriveAuthorizer`, `DriveHttp.client`, `DriveException`, `driveUploadSmall`, 256 KiB alignment), updated `DriveConnectionStatusCard.kt` to use `MaterialTheme.colorScheme` tokens plus Disconnect confirmation, Needs attention state, and Change email action, and wired `DriveService.setConnected(context, false)` + `driveManager.clearSessionToken()` in `SettingsStoragePage.kt`.
- **Test:** `DriveUploadTest`, `DriveErrorMappingTest`, `DriveStatusCardTest`, `StoryLimitsUnchangedTest`
- **Status:** DONE

---

## Section 4: Change Email

### 4.1 Settings Account Email + Drive mismatch link
- **Problem:** Settings → Account needed to show the current email alongside `Change email`, and Drive account mismatch needed a direct `Change email` option.
- **Reason:** `app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsAccountPage.kt` lines 183–192 did not display `currentEmail`, and `app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsStoragePage.kt` did not pass `onChangeEmail` to `DriveConnectionStatusCard`.
- **Fix:** Added `currentEmail` to `SettingsAccountPage` (displaying `"Current email: $currentEmail"` when available) and passed `onChangeEmail = { showChangeEmailDialog = true }` from `SettingsScreen` to `SettingsStoragePage` and `DriveConnectionStatusCard`.
- **Test:** `EmailChangeTest`
- **Status:** DONE (SMTP/Brevo check is `NEEDS_OUTSIDE_CODE`)

---

## Section 5: Telegram-Style Chat Features (5.1–5.38)

- **Problem:** Several Telegram-style chat rules, RPC wrappers, `ChatMessage` fields (`editedAt`, `isSilent`), `ScheduledSendWorker`, `PinnedMessageBar`, `InAppBrowser`, `TwoStepVerificationSetupDialog`, and `my_active_sessions` / `end_my_session` actions were missing or pointed to an older RPC name.
- **Reason:**
  - `app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseAuthService.kt` line 621 invoked `"list_my_auth_sessions"` instead of `"my_active_sessions"` and had no `endMySession` (`"end_my_session"`).
  - `app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/DeviceSessionsSheet.kt` lacked a per-row `End` action for non-current sessions.
  - `app/src/main/java/co/znxdnd/echotalk/data/model/Message.kt` lacked optional `editedAt` and `isSilent`.
  - No consolidated helpers existed for Part 1 Sections 5.1–5.37 (`TelegramChatRules.kt`, `ChatRpcService.kt`, `ChatExportHelper.kt`, `ScheduledSendWorker.kt`, `TelegramChatWidgets.kt`).
- **Fix:**
  - Added `editedAt` and `isSilent` optional fields to `ChatMessage`.
  - Created `TelegramChatRules.kt` (5.1–5.5, 5.7, 5.10–5.13, 5.15–5.16, 5.18–5.29, 5.31–5.32, 5.35–5.37).
  - Created `ChatRpcService.kt` using exact verified RPC/table names (`chat_set_pinned_message`, `chat_set_mute`, `chat_set_marked_unread`, `chat_set_disappearing`, `saved_messages_list`, `saved_messages`, `shared_queue_add`, `shared_queue_list`, `room_poll_create`, `room_poll_vote`, `room_poll_results`, `presence_set`, `my_active_sessions`, `end_my_session`, `avatar_visibility`, `call_permissions`).
  - Created `ChatExportHelper.kt` (single-chat JSON export via `FileProvider` + delete helper).
  - Created `ScheduledSendWorker.kt` (`KEY_ID`, 30s exponential backoff, `enqueue`).
  - Created `TelegramChatWidgets.kt` (`PinnedMessageBar`, `InAppBrowser`, `TwoStepVerificationSetupDialog`).
  - Updated `SupabaseAuthService.kt` to call `my_active_sessions` and added `endMySession(sessionId)` calling `end_my_session`.
  - Updated `DeviceSessionsSheet.kt` to expose per-row `End` for non-current sessions while keeping `"This device"` non-endable.
- **Tests (all written in `app/src/test/java/co/znxdnd/echotalk/`):**
  - `ChatFolderTest`, `PinChatTest`, `MuteTest`, `MarkUnreadTest`, `ArchiveTest`, `DisappearingTimerTest`, `SavedMessagesTest`, `SilentMessageTest`, `ScheduledSendTest`, `PinnedBarTest`, `EditLabelTest`, `ForwardTest`, `ReactionAnimationTest`, `WallpaperTest`, `ChatExportTest`, `StickerSetTest`, `StatusLineTest`, `QuickReplyTemplateTest`, `ChatSearchTest`, `ChatGalleryTest`, `VoiceSpeedTest`, `LinkPreviewSafetyTest`, `AutoDownloadTest`, `ChatStorageTest`, `DataSaverTest`, `NightThemeTest`, `BubbleStyleTest`, `RtlTest`, `SkinToneTest`, `ContactCardTest`, `InAppBrowserTest`, `RoomPollTest`, `SharedQueueTest`, `SessionListTest`, `TwoStepSetupTest`, `KeepOnDeviceRuleTest`, `LastSeenRuleTest`, `PrivacyRuleWriteTest`, `TranslateRegressionTest`.
- **Status:** DONE (items 5.34, 5.35, 5.37 include `NEEDS_OUTSIDE_CODE` steps below)

---

## NEEDS_OUTSIDE_CODE Steps

1. **Image classifier / `vault-image-intake` (REQUIRED before enabling classifier):** Update the `vault-image-intake` Edge Function server-side to upload accepted chat images/media to the `chat-media` bucket (25 MB, images/video/audio) instead of `profile-images` (1 MB, images only).
2. **Email delivery (Section 4.1):** If confirmation emails do not arrive after calling `auth.updateUser { email = ... }`, update the Brevo IP allowlist or refresh the SMTP API key in Supabase Auth SMTP settings.
3. **Sent-side message request table (Section 2.3):** Outgoing non-friend message requests currently derive direction from existing DM threads (`FriendRequestsPartitioner`). Server-side tracking for standalone outgoing message requests requires a backend table/RPC if desired beyond `friendships` and thread direction.
4. **Two-step verification / TOTP MFA (Section 5.34):** Enable TOTP multi-factor authentication in Supabase Auth project settings before enrolling users from `TwoStepVerificationSetupDialog`.
5. **Keep-on-device chats (Section 5.35):** Stated limit — messages must transit the server to be delivered before expiring after delivery; this is **not** end-to-end encryption.
6. **Profile photo & call privacy enforcement (Section 5.37):** The client writes `avatar_visibility` and `call_permissions` to `profiles`, but server-side enforcement requires updating the call initiation function and adding a restricted profile view/RLS policy on the backend.

---

## Changed and Created Files

### Modified
- `app/src/main/java/co/znxdnd/echotalk/data/media/ChatMediaPreparer.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/requests/MessageRequestsHub.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmInboxPane.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/DMsScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/storage/GoogleDriveVaultService.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/storage/DriveConnectionStatusCard.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsAccountPage.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsStoragePage.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseAuthService.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/DeviceSessionsSheet.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/model/Message.kt`
- `app/src/test/java/co/znxdnd/echotalk/RequestPrivacyControlsTest.kt`

### Created (Production)
- `app/src/main/java/co/znxdnd/echotalk/chatmedia/ChatMediaPipeline.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/storage/DriveUploadSupport.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/chat/TelegramChatRules.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/chat/ChatRpcService.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/chat/ChatExportHelper.kt`
- `app/src/main/java/co/znxdnd/echotalk/data/scheduling/ScheduledSendWorker.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/chat/TelegramChatWidgets.kt`

### Created (Tests)
- `SendWithMediaTest.kt`, `FriendRequestListTest.kt`, `MessageRequestStateTest.kt`, `DriveUploadTest.kt`, `StoryLimitsUnchangedTest.kt`
- `ChatFolderTest.kt`, `PinChatTest.kt`, `MuteTest.kt`, `MarkUnreadTest.kt`, `ArchiveTest.kt`, `DisappearingTimerTest.kt`, `SavedMessagesTest.kt`, `SilentMessageTest.kt`, `ScheduledSendTest.kt`, `PinnedBarTest.kt`
- `EditLabelTest.kt`, `ForwardTest.kt`, `ReactionAnimationTest.kt`, `WallpaperTest.kt`, `ChatExportTest.kt`, `StickerSetTest.kt`, `StatusLineTest.kt`, `QuickReplyTemplateTest.kt`, `ChatSearchTest.kt`, `ChatGalleryTest.kt`
- `VoiceSpeedTest.kt`, `LinkPreviewSafetyTest.kt`, `AutoDownloadTest.kt`, `ChatStorageTest.kt`, `DataSaverTest.kt`, `NightThemeTest.kt`, `BubbleStyleTest.kt`, `RtlTest.kt`, `SkinToneTest.kt`, `ContactCardTest.kt`
- `InAppBrowserTest.kt`, `RoomPollTest.kt`, `SharedQueueTest.kt`, `SessionListTest.kt`, `TwoStepSetupTest.kt`, `KeepOnDeviceRuleTest.kt`, `LastSeenRuleTest.kt`, `PrivacyRuleWriteTest.kt`, `TranslateRegressionTest.kt`

---

## Section 6.4 Device Checks (NEEDS_DEVICE_CHECK)

1. Send an image, a doodle, a video, and an audio note in a direct chat and in a room.
2. Verify Requests pages show Received and Sent separately.
3. Turn on "Stop receiving messages" and verify a stranger cannot start a message request.
4. Connect Google Drive and verify it launches with the sign-in email hint.
5. Trigger a full Drive error and verify the exact quota message appears.
6. Change email and verify the confirmation link arrives (depends on SMTP/Brevo).
7. Add a saved note and verify it appears in Saved messages.
8. Tap a pinned message bar and verify it scrolls to that message.
9. Mute a chat and verify no notification sound arrives.
10. Set a disappearing message timer and verify expiry works on the server.
11. Schedule a message and verify WorkManager sends it at the chosen time.
12. Verify a shared queue item can be removed only by the user who added it.
13. Create and vote in a room poll and verify live results refresh.
14. Open signed-in sessions and confirm another device's session can be ended while "This device" cannot.

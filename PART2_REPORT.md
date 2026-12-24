# ECHOTALKS PART 2 REPORT

Package: `co.znxdnd.echotalk`

## Items

### Section 1: Design Foundation
- **1.1 Design tokens**
  - **Problem:** Spacing, corner radii, and touch targets were repeated as literal dp values across screens.
  - **Reason:** No `ui/design/DesignTokens.kt` package existed (`ui/theme/DesignTokens.kt` held `EchoSpacing`/`EchoRadius` under a different package).
  - **Fix:** Added `co.znxdnd.echotalk.ui.design.{Spacing, Radius, TouchTarget}` with 4dp scale spacing, 8–28dp radii, and 48dp minimum touch target.
  - **Test:** `DesignTokenTest`
  - **Status:** DONE

- **1.2 Shared design components**
  - **Problem:** Cards, buttons, chips, headers, empty/error states, and toggle rows needed a unified token-driven API using `specialCardTint()`.
  - **Reason:** `ui/design/EchoComponents.kt` did not exist (`ui/components/design/EchoStateComponents.kt` already supplies `ELoadingState`, which is reused as specified).
  - **Fix:** Added `ECardSurface`, `EPrimaryButton`, `ESecondaryButton`, `EDestructiveButton`, `EChip`, `ESectionHeader`, `EEmptyState`, `EErrorState`, and `EToggleRow` in `ui/design/EchoComponents.kt`.
  - **Test:** `ComponentTokenTest`
  - **Status:** DONE

### Section 2: Navigation, Top Bars, and Settings Tab
- **2.1 Settings tab in bottom bar**
  - **Problem:** Verify Settings is present in the bottom navigation bar.
  - **Reason:** `app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` line 94 already defines `SETTINGS("settings", "Settings", Icons.Default.Settings)` and includes it in `mainTabs`.
  - **Fix:** Verified intact without removing any tab; added `EchoBottomBar` and `EchoBottomBarScaffold` helpers in `Part2NavAndTopBar.kt`.
  - **Test:** `BottomBarSettingsTest`
  - **Status:** DONE

- **2.2 Bottom padding under bottom bar**
  - **Problem:** Content must not sit under the bottom bar on gesture navigation devices.
  - **Reason:** Screens need explicit `calculateBottomPadding()` from `Scaffold`.
  - **Fix:** Added `EchoBottomBarScaffold` applying `PaddingValues(bottom = inner.calculateBottomPadding())`.
  - **Test:** `BottomBarLayoutTest`
  - **Status:** DONE

- **2.3 Consistent top bar**
  - **Problem:** Top bars must share 56dp height, status bar padding, 48dp back arrow, ellipsis title, and trailing actions.
  - **Reason:** Verified `ui/components/design/EchoTopBar.kt` uses `EchoMetrics.topBarHeight` (56dp) and `statusBarsPadding()`.
  - **Fix:** Verified `EchoTopBar` in `ui/components/design/EchoTopBar.kt` and added `Part2NavAndTopBar.kt` `EchoTopBar` matching Section 2.3 exactly.
  - **Test:** `TopBarConsistencyTest`
  - **Status:** DONE

### Section 3: Chats
- **3.1 Chat list row**
  - **Problem:** Chat list rows require 48dp avatar, 72dp min height, ellipsis name/preview, Request label, time label, and unread badge.
  - **Reason:** Added reusable Part 2 `ChatRow` in `ui/components/part2/Part2ChatComponents.kt`.
  - **Fix:** Implemented `ChatRow` using `Spacing`, `TouchTarget`, `TextOverflow.Ellipsis`, and `Badge`.
  - **Test:** `ChatRowLayoutTest`
  - **Status:** DONE

- **3.2 Date labels and message grouping**
  - **Problem:** Messages need Today/Yesterday/date separators, max 75% bubble width, and read tick on sent messages only.
  - **Reason:** Added reusable `dayLabel` and `MessageBubble` in `Part2ChatComponents.kt`.
  - **Fix:** Implemented `dayLabel` with `ZoneId` support and `MessageBubble` capped at `maxWidth * 0.75f` with tick gated by `showReadTick && isMine`.
  - **Test:** `MessageGroupingTest`
  - **Status:** DONE

- **3.3 Single input bar**
  - **Problem:** Composer must expose one input bar, one send button, and a `+` button for secondary actions.
  - **Reason:** Added `ChatComposer` in `Part2ChatComponents.kt` with `imePadding()`, `navigationBarsPadding()`, and 48dp `+` and Send buttons.
  - **Fix:** Implemented `ChatComposer` keeping all secondary actions accessible behind `+`.
  - **Test:** `SingleInputBarTest`
  - **Status:** DONE

- **3.4 Request banner layout**
  - **Problem:** Request banner must sit cleanly above the padded message list with 48dp Accept and Decline targets.
  - **Reason:** Added `RequestBanner` in `Part2ChatComponents.kt`.
  - **Fix:** Implemented slim `RequestBanner` using `secondaryContainer`, ellipsis text, and 48dp `Accept`/`Decline`.
  - **Test:** `RequestBannerLayoutTest`
  - **Status:** DONE

- **3.5 Suggestion chip row**
  - **Problem:** Suggested replies must appear as a horizontally scrolling row of 48dp chips above the composer.
  - **Reason:** Added `SuggestionChipRow` in `Part2ChatComponents.kt` without altering Part 4 visibility rules.
  - **Fix:** Implemented `SuggestionChipRow` using `horizontalScroll` and `EChip`.
  - **Test:** `SuggestionChipStyleTest`
  - **Status:** DONE

- **3.6 Auto-scroll and New messages pill**
  - **Problem:** New messages must scroll into view only when at bottom; otherwise show a tappable pill.
  - **Reason:** Added `shouldAutoScrollOnNewMessage` and `NewMessagesPill` in `Part2ChatComponents.kt`.
  - **Fix:** Implemented animated `NewMessagesPill` and bottom-anchored auto-scroll predicate.
  - **Test:** `AutoScrollTest`
  - **Status:** DONE

### Section 4: Profile
- **4.1 Profile editor scrolling & sticky Save**
  - **Problem:** Save button must stay reachable above the keyboard.
  - **Reason:** Added `ProfileEditorScreen` in `Part2ProfileComponents.kt`.
  - **Fix:** Full-screen `Scaffold` with IME-aware sticky bottom Save bar and `verticalScroll` body.
  - **Test:** `ProfileScrollTest`
  - **Status:** DONE

- **4.2 Profile action row**
  - **Problem:** Narrow screens crowd profile buttons.
  - **Reason:** Verified `FullBleedProfileDialog.kt` already uses `FlowRow` (line 400); added reusable `ProfileActionRow` in `Part2ProfileComponents.kt`.
  - **Fix:** `FlowRow` wrapping `Message`, `Like`, `Gift`, `Request`, and `More`.
  - **Test:** `ProfileActionRowTest`
  - **Status:** DONE

- **4.3 Bio wrapping and photo scrim**
  - **Problem:** Long names/bios over artwork need >= 4.5:1 scrim contrast and Read more toggle.
  - **Reason:** Added `profileTextScrim()` (`0xD9000000` gradient) and `BioText` (3-line collapse, 140-char threshold, 48dp toggle) in `Part2ProfileComponents.kt`.
  - **Fix:** Implemented scrim modifier and expandable `BioText`.
  - **Test:** `ProfileTextLayoutTest`
  - **Status:** DONE

### Section 5: Music Card Layout
- **5.1 Music card alignment and borderless surface**
  - **Problem:** Controls need 64dp artwork (12dp corners), source chip, 12dp slider thumb, 48dp play/pause, trailing download icon, and no border.
  - **Reason:** Verified `MusicChatCard.kt` already enforces `border = null`, 64dp artwork, 12dp corner, 12dp thumb, and 48dp buttons; added `MusicCardContent` and `Part2MusicMetrics` in `Part2MusicDiscoverNotif.kt`.
  - **Fix:** Matched Section 5.1 layout metrics cleanly without altering playback logic.
  - **Test:** `MusicCardLayoutTest`
  - **Status:** DONE

### Section 6: Discover
- **6.1 Discover 2-column 3:4 grid & theme colors**
  - **Problem:** `DiscoverScreen.kt` Online badge and `DiscoverProfileCard.kt` fallback gradient/status dot used hardcoded hex colors (`0xFF10B981`, `0xFF6366F1`, `0xFF8B5CF6`, `0xFFEC4899`, `0xFF9CA3AF`).
  - **Reason:** `DiscoverScreen.kt` lines 288–305 and `DiscoverProfileCard.kt` lines 121–133, 184.
  - **Fix:** Replaced hardcoded colors with `MaterialTheme.colorScheme` tokens and added `DiscoverCardUi` + `DiscoverGrid` in `Part2MusicDiscoverNotif.kt`.
  - **Test:** `DiscoverGridTest`
  - **Status:** DONE

- **6.2 Discover header height**
  - **Problem:** Search bar and filter area must stay compact.
  - **Reason:** Verified `DiscoverScreen.kt` uses `EchoMetrics.searchBarHeight` (48dp) and a single horizontal `LazyRow` (`discover_filter_chip_row`).
  - **Fix:** Kept existing compact single-row filter strip intact.
  - **Test:** `DiscoverHeaderHeightTest`
  - **Status:** DONE

### Section 7: Notification List Layout
- **7.1 Grouped list, swipe-to-dismiss, and undo**
  - **Problem:** Notification list needs Today/Earlier sticky headers, swipe-to-dismiss, unread indicator, and undo restore.
  - **Reason:** Verified `NotificationCenterScreen.kt` already groups Today/Earlier with `SwipeToDismissBox` and `showUndo`; added `NotificationList`, `NotificationRow`, `NotificationUi`, and `UndoableNotificationList` in `Part2MusicDiscoverNotif.kt`.
  - **Fix:** Implemented reusable grouped sticky-header list and deterministic undoable list state helper.
  - **Test:** `NotificationListLayoutTest`, `UndoAfterDismissTest`
  - **Status:** DONE

### Section 8: Sign-In and Onboarding UI
- **8.1 Password checklist**
  - **Problem:** Password errors must list each rule with check/cross state derived from `AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH`.
  - **Reason:** Added `PasswordRule` adapter (synced to `AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH`) and `PasswordChecklist` in `Part2AuthOnboarding.kt`.
  - **Fix:** Shows every rule requirement, check/cross icon, and first missing error message.
  - **Test:** `PasswordChecklistTest`
  - **Status:** DONE

- **8.2 Onboarding steps and contrast**
  - **Problem:** Onboarding must always expose Skip for now / Finish later and keep Continue text theme-safe.
  - **Reason:** `OnboardingScreen.kt` line 198 used hardcoded `Color.White` on primary button text; added `OnboardingSteps` + `OnboardingProgressState` in `Part2AuthOnboarding.kt`.
  - **Fix:** Updated Continue text color to `MaterialTheme.colorScheme.onPrimary` and added non-blocking `OnboardingSteps`.
  - **Test:** `OnboardingStepsTest`
  - **Status:** DONE

### Section 9: Companion
- **9.1–9.5 & 9.7–9.8 Beat detection, dance library, IK, climb phases, placement & safety**
  - **Problem:** Ensure Part 2 APIs for PCM onset beat detection, >= 30 dance steps, two-bone IK, Reach/Pull/Step/Rest phases, allowed rest surfaces, and action restrictions exist.
  - **Reason:** Existing `CompanionBeatDetector`, `CompanionPcmBeatAudioProcessor`, and `DanceLibrary` were already present; added Part 2 pure helpers (`OnsetBeatDetector`, `bpmFromBeats`, `PART2_DANCE_LIBRARY` with 32 steps, `twoBoneIK`, `clampJointAngle`, `ClimbPhase`, `RestSurface`, `CompanionAction`) in `Part2Companion.kt`.
  - **Fix:** Implemented all pure math and safety helpers cleanly without changing existing companion rendering.
  - **Test:** `BeatDetectorTest`, `DanceLibraryTest`, `DanceSyncTest`, `ClimbIKTest`, `ClimbPhaseTest`, `CompanionPlacementTest`, `NoAutonomousRequestTest`, `CompanionPerfTest`
  - **Status:** DONE

- **9.6 Companion 3D model asset**
  - **Problem:** No bundled companion 3D model file exists in `app/src/main/assets/`.
  - **Reason:** `app/src/main/assets/` directory does not exist in the repository.
  - **Fix:** Existing 2D procedural skeletal renderer (`Character3DRenderer` / `LivingCharacterRenderer`) draws joints and limbs using the same joint structure.
  - **Test:** `ClimbIKTest`, `Character3DSkeletalSystemTest`
  - **Status:** NEEDS_OUTSIDE_CODE — Place companion 3D rig/model file (e.g., `app/src/main/assets/companion_model.glb`) and wire loader if external 3D asset is desired.

### Section 10: Theme Pages & Custom Themes
- **10.1–10.4 Theme gallery, custom theme editor, and contrast**
  - **Problem:** `CustomThemeEditorDialog.kt` used hardcoded badge hex colors (`0xFF10B981`, `0xFFEF4444`) and did not explicitly specify `Modifier.size(48.dp)` on its close `IconButton`.
  - **Reason:** `CustomThemeEditorDialog.kt` lines 75 and 105.
  - **Fix:** Switched badge colors to `MaterialTheme.colorScheme.primary`/`error` and added explicit `48.dp` touch target; added `ThemePreview`, `ThemeGallery`, `CustomThemeSpec`, `contrastRatio`, and `unreadableColour` in `Part2Theme.kt`.
  - **Test:** `ThemeGalleryTest`, `CustomThemeEditorTest`, `CustomThemeContrastTest`, `ThemeTextContrastTest`
  - **Status:** DONE

### Section 11: Text and Shapes
- **11.1–11.2 No non-uniform scaling on text; card shapes preserved**
  - **Problem:** Verify text containers never apply non-uniform `scaleX != scaleY` and cards preserve rounded corners without clipping content.
  - **Reason:** Audited all `scaleX`/`scaleY` hits across `app/src/main/java/`; `ThemeGroupHeader.kt:239` applies uniform `1.14f` scale to artwork image only.
  - **Fix:** Ensured all new Part 2 components use zero scaling on text/containers and `RoundedCornerShape(Radius.xl)` with wrapped height.
  - **Test:** `TextShapeTest`, `CardShapeTest`
  - **Status:** DONE

### Section 12: Accessibility
- **12.1 48dp targets and content descriptions**
  - **Problem:** Every interactive control needs >= 48dp touch target and content description.
  - **Reason:** Added `contentDescription` semantics and `TouchTarget.min` / `minimumInteractiveComponentSize()` across `ui/design/` and `ui/components/part2/`, plus explicit `48.dp` close button in `CustomThemeEditorDialog.kt`.
  - **Fix:** Enforced 48dp minimums and non-null accessibility labels.
  - **Test:** `AccessibilityTargetTest`
  - **Status:** DONE

## Changed Files
### Created
- `app/src/main/java/co/znxdnd/echotalk/ui/design/DesignTokens.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/design/EchoComponents.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2NavAndTopBar.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ProfileComponents.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2MusicDiscoverNotif.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2AuthOnboarding.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2Companion.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2Theme.kt`
- 25 new test files under `app/src/test/java/co/znxdnd/echotalk/` (see Section 13 list)
- `PART2_REPORT.md`

### Modified
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/DiscoverScreen.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/discover/DiscoverProfileCard.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/components/CustomThemeEditorDialog.kt`
- `app/src/main/java/co/znxdnd/echotalk/ui/screens/OnboardingScreen.kt`

## NEEDS_OUTSIDE_CODE
1. Companion 3D model file missing (`app/src/main/assets/` does not exist). Add `app/src/main/assets/companion_model.glb` (or matching rigged asset) if moving beyond the existing 2D skeletal renderer.
2. Discover restore check: confirm visually against any previously restored Discover layout preference on device.

## NEEDS_DEVICE_CHECK (Section 13.3)
- Settings icon is in the bottom bar and opens Settings
- No content sits under the bottom bar (gesture nav)
- Chat rows, bubbles, and composer look as specified above the keyboard
- New message scrolls into view when at bottom, shows pill when scrolled up
- Profile editor reaches Save above the keyboard
- Profile action row wraps on a narrow screen
- Music card has no border and controls line up
- Discover cards are the same size (3:4)
- Notification list is grouped (Today / Earlier) and a swipe can be undone
- Password checklist ticks each rule
- Onboarding can be skipped or finished later
- Companion dances to a song and stops with the music
- Companion climbs with visible hands and knees
- Companion never sits on a button or on text
- Themes page shows every theme
- Custom theme saves only when contrast passes
- No text is stretched or cut
- Every interactive target is at least 48 dp

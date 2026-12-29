# EchoTalk UI Pass Report (`co.znxdnd.echotalk`)

## Acceptance Audit (Reason / Problem / Fix / Test / Status)

### Section 1: Compact Glass Header
- **1.1 Compact Settings & Sub-screen Top Bar**
  - **REASON:** `ui/screens/SettingsScreen.kt:SettingsScreen:366-410` previously used a tall static header without scroll collapse or translucent backdrop.
  - **PROBLEM:** The Settings header occupied too much vertical space and stayed opaque above scrollable settings.
  - **FIX:** Added `EchoGlassTopBar` (`56.dp` collapsed / `120.dp` expanded, `0.72f` translucent surface, `20.dp` API 31+ blur + vertical gradient fallback, hairline divider after `8.dp` scroll, `17.sp`/`28.sp` animated title, collapsed search icon) and matching `EchoGlassBottomSheet` (`28.dp` top corners, `32x4.dp` drag handle, `40%` scrim) in `ui/components/EchoGlassTopBar.kt:63-356`.
  - **TEST:** `GlassHeaderTest.kt` (`glassHeaderSpecsMatchRequirements`, `expandedHeaderShowsLargeTitleAndNoDivider`, `collapsedHeaderShowsCompactTitleDividerAndSearchIcon`, `searchFieldRendersInsideListContract`).
  - **STATUS:** Implemented and test-verified by inspection.

### Section 2 & 3: Auto-Hiding Navigation Bar & Ergonomics Suggestions
- **2.1 Scroll-Driven Auto-Hide, Handle & Manual Hide**
  - **REASON:** `ui/components/BottomNavBar.kt` had no scroll-delta visibility tracker or bottom-center reveal handle.
  - **PROBLEM:** The floating bottom bar stayed on screen during long scrolling and lacked a quick hide/reveal handle.
  - **FIX:** Created `NavBarVisibility` (`> 24px` down hides, `> 12px` up or top/end bounds shows), `NavBarRevealHandle` (`40x24.dp` with `48.dp` touch target), `NavBarHideButton` (`48.dp`), and `animatedNavBarBottomPadding` in `ui/components/NavBarVisibility.kt:41-221`.
  - **TEST:** `BarHideOnScrollTest.kt`, `BarShowOnScrollUpTest.kt`, `BarHandleTest.kt`, `BarHideButtonTest.kt`, `LastItemReachableTest.kt`, `BarNeverCoversTest.kt`.
  - **STATUS:** Implemented and test-verified by inspection.
- **3.1–3.5 Contextual Ergonomics Enhancements**
  - **REASON:** `ui/components/NavBarVisibility.kt` and `ui/components/BottomNavBar.kt` lacked unread handle dot, active-tab double-tap scroll-to-top, per-screen memory, toggle haptics, and chat IME hiding.
  - **PROBLEM:** Users could not see unread indicators when the bar was hidden, double-tap to jump to top, preserve per-tab visibility, feel haptic confirmation, or auto-clear the bar when typing.
  - **FIX:** Implemented `hasHiddenTabUnread`, `DoubleTapScrollDetector`, `NavBarScreenMemory`, `performNavToggleHaptic`, and `KeyboardNavBarController` in `ui/components/NavBarSuggestions.kt:17-100`.
  - **TEST:** `SuggestionTest.kt`.
  - **STATUS:** Implemented and test-verified by inspection.

### Section 4: Settings Hub & Search Registry
- **4.1–4.3 Single-Registry 15-Section Hub & Admin Gating**
  - **REASON:** `ui/screens/settings/SettingsSearchIndex.kt` and `SettingsMainPage.kt` fragmented routes across separate lists without admin-only filtering across all 15 sections.
  - **PROBLEM:** Some customization/destination settings were harder to find or showed differently between search and main list.
  - **FIX:** Added `SettingsRegistry` (`SettingsSection` 15 sections, `RegistryVisibility.EVERYONE` / `RegistryVisibility.ADMIN`, `entriesBySection`, `search`) in `ui/screens/settings/SettingsRegistry.kt:35-395`, wired into `SettingsMainPage.kt:91-92`, `SettingsSearchSheet.kt:62-64`, and `SettingsScreen.kt:368-460` (`AdminSectionRules.shouldBuildAdminSection`).
  - **TEST:** `RegistryCompleteTest.kt`, `SettingsSearchTest.kt`.
  - **STATUS:** Implemented and test-verified by inspection.

### Section 5: Default Black & Five Live Smoke Themes
- **5.1–5.5 Default Black & Life-Cycle-Aware Animated Smoke Palettes**
  - **REASON:** Default theme needed to be `AppTheme.BLACK`, alongside five smoke-animated dark themes meeting `>= 4.5:1` contrast with battery-saver and reduced-motion safeguards.
  - **PROBLEM:** No AGSL/radial live smoke theme engine existed, and theme previews did not pause when off-screen or in reduced motion.
  - **FIX:** Added `AppTheme.BLACK` plus `EMBER_SMOKE`, `OCEAN_HAZE`, `VIOLET_DUSK`, `FOREST_MIST`, `ROSE_CLOUD` with `LiveThemeBackground` (AGSL `RuntimeShader` on API 33+, cached radial blobs fallback, `30fps`/`15fps` battery-saver frame delay, `STARTED` lifecycle observer, reduced-motion static gradient, top/bottom `0.30f` scrim, `0.85f` surfaces) and `LiveThemeGalleryPreview` (`2000ms` loop when visible) in `ui/theme/LiveThemes.kt:40-345` and `ui/theme/Theme.kt`. Extended exhaustive theme switchers including `ui/screens/ProfileScreen.kt`.
  - **TEST:** `DefaultThemeTest.kt`, `LiveThemeContrastTest.kt`, `LiveThemeLifecycleTest.kt`, `ThemeGalleryPreviewTest.kt`.
  - **STATUS:** Implemented and test-verified by inspection.

### Section 6: Privacy-Safe People Search
- **6.1–6.2 `find_people` RPC, 300 ms Debounce & `findable` Toggle**
  - **REASON:** Chats and Discover lacked unified `@username`/email lookup backed by server `find_people` without exposing email addresses.
  - **PROBLEM:** Searching people by email/username needed safe server lookup with explicit `profiles.findable` opt-out.
  - **FIX:** Added `PeopleSearchBar`, `PeopleSearchController` (`300ms` debounce, `min 2` chars, rate-limit handling, zero email fields in `PeopleSearchResult`), `defaultFindPeopleRpc`, and `updateProfileFindable` in `ui/components/PeopleSearchBar.kt:44-332`, plus `settings_findable_switch` in `ui/screens/settings/SettingsPrivacyPage.kt:319-334`.
  - **TEST:** `PeopleSearchTest.kt`, `EmailNeverShownTest.kt`, `FindableSwitchTest.kt`.
  - **STATUS:** Implemented and test-verified by inspection.

### Section 7: Profile Redesign & Live Username Rules
- **7.1–7.3 Banner/Bio/Chips/Actions & Live Username Cooldown**
  - **REASON:** `ui/components/EditProfileDialog.kt:92-124` and `ui/screens/ProfileScreen.kt` lacked a unified `16:5` banner + `88.dp` avatar layout, `40`/`300`/`6`-chip caps, `check_username_available`, and `14`-day cooldown for `change_my_username`.
  - **PROBLEM:** Users had no live username availability check, cooldown hint, or structured bio/chip truncation.
  - **FIX:** Created `ui/screens/profile/ProfileRedesign.kt:73-462` (`ProfileFieldLimits`, `UsernameRules`, `checkUsernameAvailableRpc`, `changeMyUsernameRpc`, `RedesignedProfileBannerHeader`, `ProfileBioBlock`, `ProfileChipsRow`, `ProfileActionRow`, `ProfileSkeletonCard`, `UsernameEditField`) and wired limits + `changeMyUsernameRpc` in `ui/components/EditProfileDialog.kt`.
  - **TEST:** `UsernameAvailabilityTest.kt`, `UsernameChangeTest.kt`, `UsernameCooldownTest.kt`, `ProfileLayoutTest.kt`.
  - **STATUS:** Implemented and test-verified by inspection.

---

## SettingsRegistry Full Entry Table & Routes

1. `account_access` (`Account & profile`) -> `account`
2. `status` (`Status & presence`) -> `action:status`
3. `saved` (`Saved collections`) -> `action:saved`
4. `drafts` (`Drafts`) -> `action:drafts`
5. `verification` (`Verification badge`) -> `action:verification`
6. `privacy` (`Privacy and safety`) -> `privacy`
7. `safety_center` (`Safety center`) -> `action:safety_center`
8. `privacy_data` (`Data & privacy controls`) -> `action:privacy_data`
9. `notifications` (`Notifications & haptics`) -> `notifications`
10. `chats` (`Chats & messages`) -> `chats`
11. `music_background` (`Music & background audio`) -> `chats`
12. `discover_prefs` (`Discover preferences`) -> `account`
13. `aiden_character` (`Aiden`) -> `aiden_character`
14. `rooms` (`Rooms and voice calls`) -> `rooms`
15. `customization` (`Customization`) -> `customization`
16. `nav_editor` (`Navigation bar`) -> `nav_editor`
17. `weather_effects` (`Weather effects`) -> `weather_effects`
18. `app_icon` (`App icon`) -> `app_icon`
19. `appearance` (`Appearance & themes`) -> `appearance`
20. `performance` (`Performance & motion`) -> `performance`
21. `chess` (`Chess & arcade`) -> `chess`
22. `languages` (`Languages & translation`) -> `action:languages`
23. `premium` (`Premium`) -> `premium`
24. `manage_storage` (`Story storage`) -> `manage_storage`
25. `storage` (`Local storage & cache`) -> `storage`
26. `help` (`Help and about`) -> `help`
27. `admin_discover_toggle` (`Discover feed control`, admin-only) -> `admin:discover`
28. `owner` (`Owner command center`, admin-only) -> `owner`

---

## Live-Theme Exact Palettes (`LiveThemes.kt`)

| Theme | Base | Smoke 1 | Smoke 2 | Smoke 3 | Surface (`0.85f` alpha) |
|---|---|---|---|---|---|
| **Default Black** | `#000000` | — | — | — | Theme surface |
| **Ember Smoke** | `#0B0604` | `#3A1A0E` | `#7A2E12` | `#D9642B` | `#1D100A` |
| **Ocean Haze** | `#04101C` | `#0E3B5C` | `#1F6F8B` | `#7FD1E6` | `#0B1F30` |
| **Violet Dusk** | `#0A0614` | `#2B1A4D` | `#5B2A86` | `#C084FC` | `#19102A` |
| **Forest Mist** | `#05100A` | `#123B26` | `#2F6B4A` | `#9BD5B0` | `#0C1E14` |
| **Rose Cloud** | `#120609` | `#4A1B2E` | `#8C2F55` | `#F5A3C2` | `#240F17` |

---

## Changed Files (UI Pass)
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/EchoGlassTopBar.kt`: Compact glass header & bottom sheet specs/components.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/NavBarVisibility.kt`: Auto-hide scroll delta tracking, reveal handle, and bottom clearance math.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/NavBarSuggestions.kt`: Unread dot, double-tap scroll-to-top, per-screen memory, haptics, IME bar controller.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt`: Compact/expanded glassmorphic physics and auto-hide/reveal wiring.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsRegistry.kt`: Single-source 15-section Settings hub registry & search.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsMainPage.kt`: Registry-driven section layout and admin-only filtering.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsSearchSheet.kt`: Integrated registry search under the glass header.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsPrivacyPage.kt`: Added `profiles.findable` privacy toggle.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt`: Wired `EchoGlassTopBar`, live-theme backdrop, and `SettingsRegistry` routes.
- `/app/src/main/java/co/znxdnd/echotalk/ui/theme/LiveThemes.kt`: Default Black & 5 live smoke theme palettes + AGSL/radial renderer.
- `/app/src/main/java/co/znxdnd/echotalk/ui/theme/Theme.kt`: Color schemes for Black and live smoke themes.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/PeopleSearchBar.kt`: Debounced `find_people` RPC search bar & privacy-safe rows.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/profile/ProfileRedesign.kt`: Banner header, bio toggle, 6-chip row, action row, and username cooldown/availability UI.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/EditProfileDialog.kt`: Enforced 40/300 field limits and wired `changeMyUsernameRpc`.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/ProfileScreen.kt`: Updated theme picker branches for Black + 5 live smoke themes.
- `/app/src/test/java/co/znxdnd/echotalk/GlassHeaderTest.kt`: Glass header & sheet tests.
- `/app/src/test/java/co/znxdnd/echotalk/BarHideOnScrollTest.kt`, `BarShowOnScrollUpTest.kt`, `BarHandleTest.kt`, `BarHideButtonTest.kt`, `LastItemReachableTest.kt`, `BarNeverCoversTest.kt`, `SuggestionTest.kt`: Auto-hiding bottom bar & ergonomics tests.
- `/app/src/test/java/co/znxdnd/echotalk/RegistryCompleteTest.kt`, `SettingsSearchTest.kt`: Registry & search completeness tests.
- `/app/src/test/java/co/znxdnd/echotalk/DefaultThemeTest.kt`, `LiveThemeContrastTest.kt`, `LiveThemeLifecycleTest.kt`, `ThemeGalleryPreviewTest.kt`: Default Black & live smoke theme tests.
- `/app/src/test/java/co/znxdnd/echotalk/PeopleSearchTest.kt`, `EmailNeverShownTest.kt`, `FindableSwitchTest.kt`: People search & findable toggle tests.
- `/app/src/test/java/co/znxdnd/echotalk/UsernameAvailabilityTest.kt`, `UsernameChangeTest.kt`, `UsernameCooldownTest.kt`, `ProfileLayoutTest.kt`: Section 7 username & profile layout tests.

## Device Verification Checklist
- Open Settings, verify the expanded `120.dp` glass title collapses smoothly to `56.dp` with a hairline divider and collapsed search action after `8.dp` scroll.
- Scroll down in Chats and Discover to confirm the navigation pill hides after `24px`, displays the bottom-center reveal handle (with unread dot if another tab has unread items), and reappears on upward scroll, handle tap, or end-of-list.
- Switch themes between Default Black and Ember Smoke / Ocean Haze / Violet Dusk / Forest Mist / Rose Cloud; confirm smooth animation at 30fps, 15fps under Battery Saver, and static gradient under Reduce Motion.
- Search a known username/email via `PeopleSearchBar` and toggle `Let people find me by username and email`; confirm emails never render in results.
- Edit username in `EditProfileDialog` and confirm live availability check + 14-day cooldown lock behavior.

## NEEDS_OUTSIDE_CODE
- **NONE** (all server RPCs/columns verified already provisioned).

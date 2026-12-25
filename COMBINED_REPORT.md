# EchoTalk Combined Report — Premium, Weather Effects, Aiden, Navigation Bar & Customization Center

> **Rule & Verification Status:** Nothing was disabled, deleted, hidden, commented out, feature-flagged, or skipped. Per **Workspace Rule #4**, Gradle builds and unit/UI tests were **NOT executed** (`compile_applet` / `lint_applet` / `run_command` were not run). Code was verified by reading all modified/created files and writing all 50 named unit/UI test files. Device checks and Play Console / Supabase deployment steps remain pending outside this workspace.

---

## 1. Dependency Added
- **Single dependency added:** `com.android.billingclient:billing-ktx:7.1.1`
  - `/gradle/libs.versions.toml` (`billing = "7.1.1"`, `play-billing-ktx`)
  - `/app/build.gradle.kts` (`implementation(libs.play.billing.ktx)`)

---

## 2. Outside Steps Required (`NEEDS_OUTSIDE_CODE`)
1. **Google Play Console subscriptions:** Create `echotalk_premium_monthly` and `echotalk_premium_yearly` with the active base plans matching what the app queries and displays.
2. **Play Developer API service account:** Create a Google Cloud service account linked to Play Console with financial/order read permissions and store its JSON key as Supabase secret `PLAY_SERVICE_ACCOUNT_JSON`.
3. **Deploy Supabase Edge Function:** Deploy `premium-verify-purchase` after `PLAY_SERVICE_ACCOUNT_JSON` is configured. Until deployed, HTTP 503 (`not_configured`) is handled cleanly by `PurchaseMessages`.
4. **Privacy policy disclosure:** Add a line stating that when online translation is used, translated text is sent to Google's AI service and the on-device translation model is not used.
5. **Launcher icon behavior note:** Switching activity aliases (`.IconDefault` / `.IconGold` / `.IconNight`) may cause some Android launchers to briefly close the app or move the shortcut to the end of the home screen.

---

## 3. `MISSING_DEPENDENCY` & Project-Mapping Notes
- **`Spacing` / `Radius` / `TouchTarget`:** Project already provides `EchoSpacing`, `EchoRadius`, and `EchoSpacing.minTouchTarget` in `co.znxdnd.echotalk.ui.theme.DesignTokens.kt`. Reused existing design tokens directly.
- **`AppDispatchers` package:** Located at `co.znxdnd.echotalk.utils.AppDispatchers` (not `core.AppDispatchers`). Includes `setForTesting()` / `resetForTesting()`, used by `PersistenceTest`.
- **Theme enum:** Located at `co.znxdnd.echotalk.data.repository.AppTheme` (not `ThemeType`). Fixed `BadgeSwitchTest.kt` to use `AppTheme.OBSIDIAN`.
- **`NavTab.DMS` id:** Actual destination id is `"dms"` (label `"Chats"`). `NavIconCatalog` covers `"profile"`, `"dms"`, `"chats"` (alias matching `"dms"`), `"discover"`, `"rooms"`, `"arcade"`, `"ai"`, and `"settings"`.
- **`LivingCompanionController` API:** `requestState(...)` accepts `lookTarget: LookTarget` directly (no separate `lookAt()` method). `LivingCompanionCueAdapter` passes `lookTarget` into `requestState` and maps `CompanionCue.Blink` to `triggerBlink()`.
- **Battery-saver decision (B6.5):** When system battery saver is active, particle budgets are halved (`0.5f` factor in `ParticleBudget`), Aiden routes squash/stretch/hop/jump cues (`SmallJump`, `SoftLand`, `ProudBounce`, `Stretch`, `Hop`) to `CharacterState.STANDING_UP` via `LivingCompanionCueAdapter.batterySaver`, and the weather overlay pauses completely while `"Pause in battery saver"` stays turned on.
- **Reduced-motion particle count (B6.4):** `ParticleBudget.REDUCE_MOTION_STATIC_COUNT = 12` (renders a single deterministic static frame when reduced motion is enabled).

### `NavIconCatalog` IDs and Icon Keys
| Destination ID | Keys (3 per destination) |
|---|---|
| `profile` | `filled`, `account`, `badge` |
| `dms` / `chats` | `filled`, `chat`, `bubble` |
| `discover` | `filled`, `groups`, `person` |
| `rooms` | `filled`, `headphones`, `wave` |
| `arcade` | `filled`, `gamepad`, `puzzle` |
| `ai` | `filled`, `bot`, `brain` |
| `settings` | `filled`, `tune`, `more` |

---

## 4. Aiden Identity Changes
- **Constant source:** `/app/src/main/java/co/znxdnd/echotalk/companion/identity/CompanionIdentity.kt` (`DISPLAY_NAME = "Aiden"`, `FULL_NAME = "Nurmi Aiden"`).
- **Visible strings using `"Aiden"`:**
  - `CompanionUiComponents.kt`: `"Aiden Studio 3D"`, `"Close Aiden Studio"`, `"Aiden is Turned Off"`, `"wake Aiden"`.
  - `WeatherSettingsPage.kt`: `"Aiden reacts to weather"`.
  - `CustomizationCenter.kt`: `"Emoji effects and Aiden's reactions"`, category title `"Aiden"`, `"Open Aiden Studio"`.
  - `SettingsScreen.kt`: Top bar title `"Aiden"` for the `"aiden_character"` route.
- **Single controlled place where `"Nurmi Aiden"` appears:** `AidenCharacterSettingsPage` in `CustomizationCenter.kt` (`"Full name"` / `"Nurmi Aiden"` row, `testTag = "aiden_full_name_value"`). No gender words/headings appear in visible copy.
- **Weather reactions built in this pass:** Aiden's 5 weather reaction plans (`snowPlan`, `autumnPlan`, `rainPlan`, `springPlan`, `summerPlan`), `ReactionPlayer`, `LivingCompanionCueAdapter` sink, `pickReachTarget`, and `varyPlan` (deterministic +/-15% hold variation capped at 7s) were all built and wired into `DMsScreen.kt`.

---

## 5. Item-by-Item Status Summary

### Part A — Premium, Translation, Badge & Billing
| ID | Summary | Reason / Location | Fix | Test | Status |
|---|---|---|---|---|---|
| A1.1–A1.3 | Entitlements model, offline grace, 6h refresh | `PremiumEntitlements.kt` | `PremiumStatusDto`, `Entitlements.effective(nowMs)`, `PremiumRepository` with 6h throttle | `EntitlementsTest`, `OfflineGraceTest`, `StatusFallbackTest` | DONE |
| A1.4 | Persistent cache | `DataStorePremiumCache.kt` | DataStore JSON cache with non-blocking snapshot | `OfflineGraceTest` | DONE |
| A2.1–A2.2 | Premium limits & reached dialog | `PremiumLimits.kt` | `LimitKey`, `limitReachedMessage`, `LimitReachedDialog` (free limits preserved) | `LimitMessageTest`, `PremiumGateTest` | DONE |
| A3.1–A3.6 | Live translation routing, AI quota, LRU cache, preview & incoming line | `LiveTranslationEngine.kt`, `TranslationLine.kt`, `GeminiChatService.kt`, `DMsScreen.kt`, `DmChatActionsDialogsHost.kt` | `chooseRoute`, `consumeAiTranslation`, 2000-entry LRU cache, `debounce(700L)` + `distinctUntilChanged` + `mapLatest`, `translateText` (returns `null` on failure), `TranslationLine` below incoming bubbles (original stays visible), free-user toggle gate | `AiQuotaTest`, `TranslationCacheTest`, `LivePreviewTest`, `TranslationLineLayoutTest`, `TranslationQuotaUiTest` | DONE |
| A4.1–A4.3 | Premium badge & privacy switch | `PremiumBadge.kt`, `ProfileScreen.kt`, `SupabaseModels.kt`, `SettingsPrivacyPage.kt` | Single-shot spring star, 10-min TTL `BadgeCache`, `LazyPremiumBadge` beside `BlueTickBadge` on profile card, `profiles.premium_badge_visible`, `"Premium badge"` switch | `PremiumBadgeTest`, `BadgeSwitchTest` | DONE |
| A5.1–A5.4 | Premium page, hero & unloaded price guard | `PremiumPage.kt`, `SettingsMainPage.kt`, `SettingsScreen.kt` | 1200ms sweep-gradient ring, `PlanCard`, `isPriceLoaded` disables subscribe until Play loads price, always-visible Restore/Manage, single close button, zero countdowns | `PremiumHeroTest`, `PlanCardTest`, `RestoreButtonTest`, `PremiumSheetCloseTest` | DONE |
| A6.1–A6.4 | Play Billing 7.1.1 & verifier | `PremiumBilling.kt`, `SettingsScreen.kt` | `PendingPurchasesParams`, connected on open, real Play prices, `buy`/`restore`/`openManageSubscriptions`, acknowledge only on HTTP 200, 409/503 messages | `PurchaseFlowTest`, `RestoreFlowTest`, `PurchaseMessagesTest` | NEEDS_OUTSIDE_CODE |
| A7.1–A7.4 | App icons, reactions, sticker packs, themes | `PremiumExtras.kt`, `AndroidManifest.xml`, `ic_app_icon_*.xml` | Activity aliases (`.IconDefault`, `.IconGold`, `.IconNight`), 6 free + 14 extra reactions, bundled packs, theme filter | `AppIconTest`, `ReactionLimitTest`, `StickerPackLimitTest`, `ThemeLimitTest` | DONE |
| A8.1–A8.3 | Preserved deep link, direct Premium jump & Settings entry | `AndroidManifest.xml`, `MainActivity.kt`, `SettingsMainPage.kt`, `SettingsScreen.kt` | Kept `echotalk://chess` on `.MainActivity`; single `"Premium"` row on main Settings; `initialCategory = "premium"` from DMs quota/toggle CTA | `PremiumGateTest` | DONE |

### Part B — Weather Effects, Aiden, Navigation Bar & Customization Center
| ID | Summary | Reason / Location | Fix | Test | Status |
|---|---|---|---|---|---|
| B1.1–B1.2 | Aiden identity | `CompanionIdentity.kt`, `CompanionUiComponents.kt` | Centralized `"Aiden"` / `"Nurmi Aiden"` constants; updated visible UI strings | `CompanionNameTest` | DONE |
| B2.1–B2.2 | Weather emoji trigger detection | `WeatherTriggers.kt` | Strips `\uFE0F`, first match wins across 5 `WeatherKind` values with exact B7.3 descriptions | `WeatherTriggerTest` | DONE |
| B3.1–B3.4 | Queue, cooldowns & history filter | `WeatherEffectController.kt` | 1 active + 1 queued (newer replaces), 1.5s global / 8s type cooldown, 7s effect / 400ms fade, history ignored, `cancel()` | `WeatherQueueTest` | DONE |
| B4.1–B4.3 | Weather overlay, particles, shapes & palette | `WeatherOverlay.kt` | Deterministic `ParticleField`, cached `ShapeCache` paths, theme-derived translucent palette, non-touch-blocking `Canvas`, rain ripples | `WeatherPaletteTest`, `ShapeTest`, `ReadabilityTest`, `TouchPassThroughTest` | DONE |
| B5.1–B5.6 | Aiden weather reactions, variation & safe reach targets | `AidenWeatherReactions.kt`, `LivingCompanionCueAdapter.kt`, `DMsScreen.kt` | 5 reaction plans, `ReactionPlayer`, `varyPlan` (+/-15% capped at 7s), `pickReachTarget` with real `onSizeChanged` dimensions, passive `PointerEventPass.Initial` interrupt (no `consume()`), battery-saver cue routing | `ReactionPlanTest`, `ReactionPlayerTest`, `SafeTargetTest` | DONE |
| B6.1–B6.7 | Tier budget, governor, lifecycle & reduce motion | `WeatherPerformance.kt`, `DMsScreen.kt` | `ParticleBudget` (`REDUCE_MOTION_STATIC_COUNT = 12`), 60-frame `FrameGovernor`, `repeatOnLifecycle(STARTED)`, reduced-motion static frame, battery saver handling | `PerformanceBudgetTest`, `FrameGovernorTest`, `LifecycleStopTest`, `ReduceMotionWeatherTest` | DONE |
| B7.1–B7.3 | Weather settings page | `WeatherSettingsPage.kt`, `SettingsScreen.kt` | 160dp crossfading live preview (20 particles), intensity `stateDescription` + 2dp ring, 5 emoji switches, `"Aiden reacts to weather"`, `"Pause in battery saver"`, `WeatherEditorState` Reset/Apply sticky bar, `DiscardWeatherChangesDialog` | `WeatherPageTest` | DONE |
| B8.1–B8.3 | Nav model, rules & icon catalog | `NavCustomizationModel.kt`, `NavIconCatalog.kt` | `NavSize` (56/64/80dp), `NavRules` (Settings never hidden, min 3 visible), 3 variants per real `NavTab` | `NavRulesTest`, `NavIconCatalogTest`, `NavSizeHeightTest`, `NavSettingsAlwaysVisibleTest` | DONE |
| B9.1–B9.4 | EchoNavBar & More sheet | `EchoNavBar.kt`, `BottomNavBar.kt`, `MainActivity.kt` | Spring height, `echoPressScale`, 200ms pill fade, `NavMoreButton`, `NavMoreSheet`, dynamic `floatingBarClearance`, legacy `BottomNavBar` preserved | `NavBarRenderTest`, `NavMoreSheetTest`, `BarPaddingTest` | DONE |
| B10.1–B10.5 | Navigation editor | `NavEditorScreen.kt` | Live preview, size control, drag handle + 48dp arrows, icon picker with 2dp ring + check, draft/Reset/Apply, discard dialog | `NavEditorStateTest` | DONE |
| B11.1–B11.4 | Customization Center dashboard | `CustomizationCenter.kt`, `SettingsMainPage.kt`, `SettingsScreen.kt` | Single Settings row, dynamic `availableCategories(AppFeatures)`, 300ms slide transitions, single `"Full name"` row | `CustomizationCategoriesTest`, `CustomizationLinkTest` | DONE |
| B12.1–B12.3 | Local-first debounced persistence | `CustomizationStore.kt`, `CustomizationStateHolder.kt` | Immediate local write, 600ms debounced merge-only Supabase sync, retry on failure | `PersistenceTest` | DONE |
| B13.1–B13.6 | Preservation & reachability | Across nav/settings/companion | Every `NavTab` reachable in bar or More; original controls linked, not duplicated | `DestinationReachabilityTest` | DONE |

---

## 6. Changed & Created Files
### Build & Manifest
- `/gradle/libs.versions.toml` — Added Play Billing KTX 7.1.1.
- `/app/build.gradle.kts` — Added `implementation(libs.play.billing.ktx)`.
- `/app/src/main/AndroidManifest.xml` — Preserved `echotalk://chess` deep link; added `.IconDefault`, `.IconGold`, `.IconNight` launcher aliases.
- `/app/src/main/res/drawable/ic_app_icon_default.xml`, `ic_app_icon_gold.xml`, `ic_app_icon_night.xml` — Vector launcher icon drawables.

### Part A Production Files
- `/app/src/main/java/co/znxdnd/echotalk/premium/PremiumEntitlements.kt` — Entitlements DTOs, offline grace, repository.
- `/app/src/main/java/co/znxdnd/echotalk/premium/DataStorePremiumCache.kt` — DataStore cache for entitlements.
- `/app/src/main/java/co/znxdnd/echotalk/premium/PremiumLimits.kt` — Limit keys, messages, and dialog.
- `/app/src/main/java/co/znxdnd/echotalk/premium/PremiumBadge.kt` — Animated star badge, TTL cache, visibility repo.
- `/app/src/main/java/co/znxdnd/echotalk/premium/PremiumPage.kt` — Premium hero, plan cards, comparison rows, restore/manage.
- `/app/src/main/java/co/znxdnd/echotalk/premium/PremiumBilling.kt` — Play Billing 7.1.1 wrapper, purchase processor, verifier.
- `/app/src/main/java/co/znxdnd/echotalk/premium/PremiumExtras.kt` — App icon switcher, feature flags, reactions/stickers/themes catalog.
- `/app/src/main/java/co/znxdnd/echotalk/translation/LiveTranslationEngine.kt` — Routing, AI quota, LRU cache, debounced live preview.
- `/app/src/main/java/co/znxdnd/echotalk/translation/TranslationLine.kt` — Jump-free translation line, quota bar, exhausted dialog.
- `/app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseModels.kt` — Added `premiumBadgeVisible` to `ProfileDto`.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsPrivacyPage.kt` — Added `"Premium badge"` visibility switch.

### Part B Production Files
- `/app/src/main/java/co/znxdnd/echotalk/companion/identity/CompanionIdentity.kt` — `"Aiden"` / `"Nurmi Aiden"` constants.
- `/app/src/main/java/co/znxdnd/echotalk/companion/ui/CompanionUiComponents.kt` — Updated visible labels to `"Aiden"`.
- `/app/src/main/java/co/znxdnd/echotalk/weather/WeatherTriggers.kt` — Emoji trigger parser across 5 kinds.
- `/app/src/main/java/co/znxdnd/echotalk/weather/WeatherEffectController.kt` — Single-active queue, cooldowns, history guard.
- `/app/src/main/java/co/znxdnd/echotalk/weather/WeatherPerformance.kt` — Intensity, device tier, particle budget, frame governor.
- `/app/src/main/java/co/znxdnd/echotalk/weather/WeatherOverlay.kt` — Theme-colored particle field & Canvas overlay.
- `/app/src/main/java/co/znxdnd/echotalk/companion/weather/AidenWeatherReactions.kt` — Reaction plans, player, safe reach target picker.
- `/app/src/main/java/co/znxdnd/echotalk/companion/weather/LivingCompanionCueAdapter.kt` — Adapter connecting cues to `LivingCompanionController`.
- `/app/src/main/java/co/znxdnd/echotalk/weather/WeatherSettingsPage.kt` — Weather preview, intensity, and toggles.
- `/app/src/main/java/co/znxdnd/echotalk/navigation/custom/NavCustomizationModel.kt` — `NavSize`, `NavItemPref`, `NavLayoutPref`, `NavRules`.
- `/app/src/main/java/co/znxdnd/echotalk/navigation/custom/NavIconCatalog.kt` — 3 icon variants per real `NavTab`.
- `/app/src/main/java/co/znxdnd/echotalk/navigation/custom/EchoNavBar.kt` — Animated bar, More button, More sheet.
- `/app/src/main/java/co/znxdnd/echotalk/navigation/custom/NavEditorScreen.kt` — Nav editor, rows, drag/arrow reorder, discard dialog.
- `/app/src/main/java/co/znxdnd/echotalk/navigation/custom/CustomizationStateHolder.kt` — Shared `StateFlow` backing live bar and chats.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/part6/CustomizationStore.kt` — Local-first store with 600ms debounced merge sync.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/part6/CustomizationCenter.kt` — Settings row, dashboard, Aiden character settings page.
- `/app/src/main/java/co/znxdnd/echotalk/ui/components/BottomNavBar.kt` — Routes `BottomNavBar` through `EchoNavBar` + `NavMoreSheet`.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/settings/SettingsMainPage.kt` — Added single Premium row and single Customization row.
- `/app/src/main/java/co/znxdnd/echotalk/ai/GeminiChatService.kt` — Added `translateText()` returning `null` on failure instead of `"Got it!"`.
- `/app/src/main/java/co/znxdnd/echotalk/MainActivity.kt` — Hydrated customization/premium, computed `floatingBarClearance` from `navSize()`, wired `onOpenPremium` -> `SettingsScreen(initialCategory = "premium")`.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/ProfileScreen.kt` — Rendered `LazyPremiumBadge` beside `BlueTickBadge`.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt` — Added `initialCategory`, wired `PremiumBilling`, `WeatherEditorState`, and discard dialogs.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/dms/DmChatActionsDialogsHost.kt` — Switched single-message translate fallback to `translateText()`.
- `/app/src/main/java/co/znxdnd/echotalk/ui/screens/DMsScreen.kt` — Mounted lifecycle-aware `WeatherOverlay`, wired `ReactionPlayer` + `LivingCompanionCueAdapter` + `varyPlan` + `onSizeChanged` + passive `PointerEventPass.Initial` interrupt, gated live translation toggle/loop on Premium + quota + cache, kept original incoming text visible with `TranslationLine` below, wired `AiQuotaExhaustedDialog` `onOpenPremium`.

---

## 7. Test Inventory (50 Files — ALL `WRITTEN`, 0 Run per Workspace Rule #4)
- **Part A (23 files, status: `WRITTEN`):** `EntitlementsTest.kt`, `OfflineGraceTest.kt`, `LimitMessageTest.kt`, `AiQuotaTest.kt`, `TranslationCacheTest.kt`, `LivePreviewTest.kt`, `TranslationLineLayoutTest.kt`, `TranslationQuotaUiTest.kt`, `PremiumBadgeTest.kt`, `BadgeSwitchTest.kt` *(fixed to `AppTheme.OBSIDIAN`)*, `PremiumHeroTest.kt`, `PlanCardTest.kt`, `RestoreButtonTest.kt`, `PurchaseFlowTest.kt`, `RestoreFlowTest.kt`, `AppIconTest.kt`, `ReactionLimitTest.kt`, `StickerPackLimitTest.kt`, `ThemeLimitTest.kt`, `PremiumGateTest.kt`, `PurchaseMessagesTest.kt`, `StatusFallbackTest.kt`, `PremiumSheetCloseTest.kt`.
- **Part B (27 files, status: `WRITTEN`):** `CompanionNameTest.kt`, `WeatherTriggerTest.kt`, `WeatherQueueTest.kt`, `WeatherPaletteTest.kt`, `ShapeTest.kt`, `ReactionPlanTest.kt`, `ReactionPlayerTest.kt`, `SafeTargetTest.kt`, `PerformanceBudgetTest.kt`, `FrameGovernorTest.kt`, `LifecycleStopTest.kt`, `ReduceMotionWeatherTest.kt` *(asserts `REDUCE_MOTION_STATIC_COUNT == 12`)*, `ReadabilityTest.kt`, `TouchPassThroughTest.kt`, `WeatherPageTest.kt` *(expanded for `stateDescription`, `Reset`/`Apply`, `WeatherEditorState.isDirty`, and `DiscardWeatherChangesDialog`)*, `NavRulesTest.kt`, `NavIconCatalogTest.kt`, `NavBarRenderTest.kt`, `NavSizeHeightTest.kt`, `NavMoreSheetTest.kt`, `NavSettingsAlwaysVisibleTest.kt`, `BarPaddingTest.kt`, `NavEditorStateTest.kt`, `CustomizationCategoriesTest.kt`, `CustomizationLinkTest.kt`, `PersistenceTest.kt`, `DestinationReachabilityTest.kt`.
- **Passed / Failed:** Not executed per Workspace Rule #4 (every test file is **`WRITTEN`**, NOT `PASSED`).

---

## 8. Device Checklists (`NEEDS_DEVICE_CHECK`)

### Part A (9 items)
- [ ] Buy the monthly plan. Premium turns on, and the badge shows for others.
- [ ] Restore on a second phone. Premium returns.
- [ ] Hide the badge. Others no longer see it.
- [ ] Use live translation in a chat, and see the translation under a new message without any layout jump.
- [ ] Type in the composer, and see the live preview after a pause.
- [ ] Use up the free AI translations, and see the message with its two options.
- [ ] Reach a limit, and see the Premium message. Free limits are unchanged for a free account.
- [ ] Change the app icon, and confirm the app still opens from the launcher.
- [ ] Turn off the network, and confirm Premium still works until its end date.

### Part B (22 items)
- [ ] Send each of the five emoji in a chat. Each plays its own effect, and Aiden reacts in his own way.
- [ ] Send two emoji quickly. Only one plays, and the second waits.
- [ ] Open history. No effect plays.
- [ ] Tap a message while an effect runs. It opens normally.
- [ ] Tap while Aiden is reacting. He settles at once.
- [ ] Aiden reaches only into empty space, and never over text or buttons.
- [ ] Aiden's reaction finishes within the weather window, and he returns to his idle pose without getting stuck.
- [ ] Turn on reduce motion. The weather shows as a still frame, and Aiden holds still.
- [ ] Turn on battery saver. The effect uses fewer particles, and Aiden's reactions are shorter.
- [ ] Use each navigation size. The preview and the real bar match.
- [ ] Hide an item. It appears in More and still opens its screen.
- [ ] Try to hide Settings. Nothing changes.
- [ ] Try to hide a third item when only three are visible. The message appears.
- [ ] Reorder items by dragging and by the arrows.
- [ ] Change an icon. The bar shows it.
- [ ] Restore the default layout. The bar returns to its default.
- [ ] Restart the app. The layout and the weather choices stay.
- [ ] Sign in on a second device. The same layout appears.
- [ ] Leave the editor with unsaved changes. The sheet appears.
- [ ] Open Customization. Only the existing categories appear, and each one opens its page.
- [ ] Open the Aiden category. The full name appears once, in its single line, and nowhere else.
- [ ] Leave the app running for an hour. Memory and battery stay steady.

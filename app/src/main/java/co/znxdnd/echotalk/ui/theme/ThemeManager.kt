package co.znxdnd.echotalk.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceToggleKeys
import co.znxdnd.echotalk.data.experience.SeasonKind
import co.znxdnd.echotalk.data.personalization.CustomTheme
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.experience.SeasonalAccent
import kotlinx.coroutines.flow.StateFlow

/**
 * Reusable semantic colour tokens as required by Section 3:
 * "primary", "onPrimary", "background", "surface", "surfaceVariant", "onSurface",
 * "outline", "selected", "success", "error", "warning", "info".
 */
@Stable
data class SemanticColorTokens(
    val primary: Color,
    val onPrimary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurface: Color,
    val outline: Color,
    val selected: Color,
    val success: Color,
    val error: Color,
    val warning: Color,
    val info: Color
)

/**
 * ThemeCustomColors: Extended dynamic colors injected into Compose UI components
 * beyond standard Material 3 colorScheme (e.g. ambient glows, gradient brushes, unread dots).
 */
@Stable
data class ThemeCustomColors(
    val theme: AppTheme,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val gradientBrush: Brush,
    val bgGradient: Brush? = null,
    val cardBackground: Color,
    val surfaceTranslucent: Color,
    val ambientGlowColor: Color,
    val unreadBadgeColor: Color,
    val borderStroke: Color,
    val isDark: Boolean,
    val isAuroraPulse: Boolean = false,
    val isMintGlowLive: Boolean = false,
    val isLiveSmoke: Boolean = false,
    val artworkResId: Int? = null,
    val artworkVeilTop: Color = Color.Transparent,
    val artworkVeilBottom: Color = Color.Transparent
) {
    val isGlassyAtmospheric: Boolean
        get() = isAuroraPulse || isMintGlowLive || isLiveSmoke
}

/**
 * SemanticInteractionColors: Centralized theme-aware semantic color tokens (Section 5).
 * Communicates meaning consistently across all app themes:
 * - Accepted / Confirmed: Blue (#3478F6 Light / #75A7FF Dark)
 * - Rejected / Declined: Red (#E5484D Light / #FF777D Dark)
 * - Deleted / Destructive: Deep Red (#D92D3A Light / #FF626C Dark)
 * - Success: Green (#239B69 Light / #55D6A0 Dark)
 * - Warning: Yellow (#E6A23C Light / #F2C16D Dark)
 * - Info: Blue (#3478F6 Light / #75A7FF Dark)
 * - Selected: Pink / Accent (#E85D9E)
 * - Inactive: Gray / Neutral (#B8A5AF Light / #A8B0C2 Dark)
 */
@Stable
data class SemanticInteractionColors(
    val blueConfirm: Color,
    val blueConfirmContainer: Color,
    val onBlueConfirm: Color,

    val redDestructive: Color,
    val redDestructiveContainer: Color,
    val onRedDestructive: Color,

    val redRejected: Color,

    val greenSuccess: Color,
    val greenSuccessContainer: Color,
    val onGreenSuccess: Color,

    val warning: Color,
    val warningContainer: Color,
    val onWarning: Color,

    val info: Color,

    val pinkHighlight: Color,
    val pinkHighlightContainer: Color,
    val onPinkHighlight: Color,

    val neutralInactive: Color,
    val neutralInactiveContainer: Color,
    val onNeutralInactive: Color,

    val selectedBorder: Color,
    val selectedGlow: Color
)

val LocalThemeManager = staticCompositionLocalOf<ThemeManager> {
    ThemeManager
}

val LocalThemeCustomColors = staticCompositionLocalOf {
    ThemeManager.getCustomColors(AppTheme.BLACK)
}

val LocalSemanticInteractionColors = staticCompositionLocalOf {
    ThemeManager.getSemanticColors(AppTheme.BLACK)
}

val LocalSemanticColorTokens = staticCompositionLocalOf {
    ThemeManager.getSemanticTokens(AppTheme.BLACK)
}

/**
 * ThemeManager: Centralized manager handling application color presets,
 * providing full theme-aware support for all themes including Classic, iOS Glass,
 * Warm Sand, Midnight Emerald, Obsidian, Velvet Rose Gold, Midnight Slate,
 * and the redesigned Pink Blush & Rose theme, alongside semantic interaction colors.
 */
object ThemeManager {

    private val repository by lazy { EchoTalkRepository.getInstance() }

    val currentTheme: StateFlow<AppTheme>
        get() = repository.theme

    /**
     * Updates the application theme and triggers dynamic recomposition.
     */
    fun setTheme(theme: AppTheme) {
        repository.setTheme(theme)
    }

    /**
     * Resolves the full M3 ColorScheme for any theme preset.
     */
    fun getColorScheme(theme: AppTheme = currentTheme.value): ColorScheme {
        return getColorSchemeForTheme(theme)
    }

    /**
     * Returns whether the given theme is a dark theme.
     * Note: IOS_GLASS, PINK_BLUSH, CLASSIC, WARM_SAND, AURORA_BLOOM, AURORA_PULSE, and SPECIAL_AIKO are light themes.
     */
    fun isDark(theme: AppTheme = currentTheme.value): Boolean {
        return theme != AppTheme.CLASSIC &&
            theme != AppTheme.IOS_GLASS &&
            theme != AppTheme.WARM_SAND &&
            theme != AppTheme.PINK_BLUSH &&
            theme != AppTheme.AURORA_BLOOM &&
            theme != AppTheme.AURORA_PULSE &&
            theme != AppTheme.SPECIAL_AIKO
    }

    /**
     * Centralized semantic colour tokens as required by Section 3.
     */
    fun getSemanticTokens(theme: AppTheme = currentTheme.value): SemanticColorTokens {
        val cs = getColorScheme(theme)
        val semantic = getSemanticColors(theme)
        return SemanticColorTokens(
            primary = cs.primary,
            onPrimary = cs.onPrimary,
            background = cs.background,
            surface = cs.surface,
            surfaceVariant = cs.surfaceVariant,
            onSurface = cs.onSurface,
            outline = cs.outline,
            selected = semantic.pinkHighlight,
            success = semantic.greenSuccess,
            error = semantic.redDestructive,
            warning = semantic.warning,
            info = semantic.info
        )
    }

    /**
     * Returns theme-aware semantic interaction colors that adapt automatically to the active theme (Section 5).
     */
    fun getSemanticColors(theme: AppTheme = currentTheme.value): SemanticInteractionColors {
        val isDarkTheme = isDark(theme)

        return if (!isDarkTheme) {
            // Light / Bright Theme Semantic Palette (Section 5)
            SemanticInteractionColors(
                blueConfirm = if (theme == AppTheme.AURORA_PULSE) AuroraPulseElectricBlue else Color(0xFF3478F6),
                blueConfirmContainer = if (theme == AppTheme.AURORA_PULSE) AuroraPulseSurfaceBlueGlass else Color(0xFFEFF6FF),
                onBlueConfirm = Color.White,

                redDestructive = if (theme == AppTheme.AURORA_PULSE) Color(0xFFD91E5A) else Color(0xFFD92D3A),
                redDestructiveContainer = if (theme == AppTheme.AURORA_PULSE) Color(0xD9FFE0EE) else Color(0xFFFFE4E6),
                onRedDestructive = Color.White,

                redRejected = Color(0xFFE5484D),            // Rejected / Declined

                greenSuccess = if (theme == AppTheme.AURORA_PULSE) Color(0xFF009E7A) else Color(0xFF239B69),
                greenSuccessContainer = if (theme == AppTheme.AURORA_PULSE) Color(0xD9D4FFF4) else Color(0xFFECFDF5),
                onGreenSuccess = Color.White,

                warning = Color(0xFFE6A23C),                // Warning
                warningContainer = if (theme == AppTheme.AURORA_PULSE) Color(0xE0FFF4D6) else Color(0xFFFFFBEB),
                onWarning = Color(0xFF78350F),

                info = if (theme == AppTheme.AURORA_PULSE) AuroraPulseCyan else Color(0xFF3478F6),

                pinkHighlight = when (theme) {
                    AppTheme.AURORA_PULSE -> AuroraPulseViolet
                    AppTheme.AURORA_BLOOM -> AuroraLightPrimary
                    AppTheme.IOS_GLASS -> IosGlassAccent
                    AppTheme.WARM_SAND -> WarmSandAccent
                    AppTheme.PINK_BLUSH -> PinkBlushPrimary
                    else -> Color(0xFF4568E8)
                },
                pinkHighlightContainer = when (theme) {
                    AppTheme.AURORA_PULSE -> Color(0x3D8245F5)
                    AppTheme.AURORA_BLOOM -> AuroraLightSelectedSurface
                    AppTheme.IOS_GLASS -> IosGlassAccent.copy(alpha = 0.14f)
                    AppTheme.WARM_SAND -> WarmSandAccent.copy(alpha = 0.14f)
                    AppTheme.PINK_BLUSH -> PinkBlushSelectedBg
                    else -> Color(0xFFE9EDFF)
                },
                onPinkHighlight = Color.White,

                neutralInactive = when (theme) {
                    AppTheme.AURORA_PULSE -> Color(0xFF7B8FD1)
                    AppTheme.IOS_GLASS -> IosGlassTextMuted
                    AppTheme.WARM_SAND -> WarmSandTextMuted
                    AppTheme.PINK_BLUSH -> PinkBlushTextDisabled
                    else -> Color(0xFFB8A5AF)
                },
                neutralInactiveContainer = if (theme == AppTheme.AURORA_PULSE) Color(0xC2DCE8FF) else Color(0xFFF3F4F6),
                onNeutralInactive = when (theme) {
                    AppTheme.AURORA_PULSE -> AuroraPulseInkPrimary
                    AppTheme.IOS_GLASS -> IosGlassText
                    AppTheme.WARM_SAND -> WarmSandText
                    AppTheme.PINK_BLUSH -> PinkBlushText
                    else -> ClassicText
                },

                selectedBorder = when (theme) {
                    AppTheme.AURORA_PULSE -> AuroraPulseCyan
                    AppTheme.AURORA_BLOOM -> AuroraLightBorder
                    AppTheme.IOS_GLASS -> IosGlassBorder
                    AppTheme.WARM_SAND -> WarmSandBorder
                    AppTheme.PINK_BLUSH -> PinkBlushBorder
                    else -> Color(0xFFE2E6F0)
                },
                selectedGlow = when (theme) {
                    AppTheme.AURORA_PULSE -> Color(0x4D8245F5)
                    AppTheme.AURORA_BLOOM -> Color(0x337867D8)
                    AppTheme.IOS_GLASS -> IosGlassAccent.copy(alpha = 0.22f)
                    AppTheme.WARM_SAND -> WarmSandAccent.copy(alpha = 0.22f)
                    AppTheme.PINK_BLUSH -> PinkBlushPrimary.copy(alpha = 0.20f)
                    else -> Color(0x334568E8)
                }
            )
        } else {
            // Dark Theme Semantic Palette (Section 5)
            val darkHighlight = when (theme) {
                AppTheme.MIDNIGHT_EMERALD -> EmeraldAccent
                AppTheme.OBSIDIAN -> ObsidianAccent
                AppTheme.VELVET_ROSE_GOLD -> VelvetRoseGoldPrimary
                AppTheme.MINT_GLOW, AppTheme.MINT_GLOW_LIVE -> MintGlowPrimary
                AppTheme.MIDNIGHT_SLATE -> MidnightSlatePrimary
                AppTheme.BLACK -> Color.White
                AppTheme.EMBER_SMOKE -> LiveThemePalettes.EmberSmoke.smoke3
                AppTheme.OCEAN_HAZE -> LiveThemePalettes.OceanHaze.smoke3
                AppTheme.VIOLET_DUSK -> LiveThemePalettes.VioletDusk.smoke3
                AppTheme.FOREST_MIST -> LiveThemePalettes.ForestMist.smoke3
                AppTheme.ROSE_CLOUD -> LiveThemePalettes.RoseCloud.smoke3
                else -> Color(0xFFE85D9E)
            }
            val darkBorder = when (theme) {
                AppTheme.MIDNIGHT_EMERALD -> EmeraldBorder
                AppTheme.OBSIDIAN -> ObsidianBorder
                AppTheme.VELVET_ROSE_GOLD -> VelvetBorder
                AppTheme.MINT_GLOW, AppTheme.MINT_GLOW_LIVE -> MintGlowBorder
                AppTheme.MIDNIGHT_SLATE -> MidnightSlateBorder
                AppTheme.BLACK -> Color(0xFF2C2C33)
                AppTheme.EMBER_SMOKE -> LiveThemePalettes.EmberSmoke.smoke2
                AppTheme.OCEAN_HAZE -> LiveThemePalettes.OceanHaze.smoke2
                AppTheme.VIOLET_DUSK -> LiveThemePalettes.VioletDusk.smoke2
                AppTheme.FOREST_MIST -> LiveThemePalettes.ForestMist.smoke2
                AppTheme.ROSE_CLOUD -> LiveThemePalettes.RoseCloud.smoke2
                else -> Color(0x66E85D9E)
            }
            val onDarkHighlight = when (theme) {
                AppTheme.MIDNIGHT_EMERALD -> Color(0xFF04130D)
                AppTheme.OBSIDIAN -> Color(0xFF111111)
                AppTheme.VELVET_ROSE_GOLD -> Color(0xFF2B1220)
                AppTheme.MINT_GLOW, AppTheme.MINT_GLOW_LIVE -> MintGlowOnPrimary
                AppTheme.BLACK -> Color.Black
                else -> Color.White
            }
            SemanticInteractionColors(
                blueConfirm = Color(0xFF75A7FF),            // Accepted / Confirmed (Dark)
                blueConfirmContainer = Color(0xFF1E3A8A),
                onBlueConfirm = Color.White,

                redDestructive = Color(0xFFFF626C),         // Deleted / Destructive (Dark)
                redDestructiveContainer = Color(0xFF4C0519),
                onRedDestructive = Color.White,

                redRejected = Color(0xFFFF777D),            // Rejected / Declined (Dark)

                greenSuccess = Color(0xFF55D6A0),           // Success (Dark)
                greenSuccessContainer = Color(0xFF064E3B),
                onGreenSuccess = Color.Black,

                warning = Color(0xFFF2C16D),                // Warning (Dark)
                warningContainer = Color(0xFF451A03),
                onWarning = Color.Black,

                info = Color(0xFF75A7FF),                   // Information (Dark)

                pinkHighlight = darkHighlight,
                pinkHighlightContainer = darkHighlight.copy(alpha = 0.20f),
                onPinkHighlight = onDarkHighlight,

                neutralInactive = Color(0xFFA8B0C2),
                neutralInactiveContainer = Color(0xFF1E293B),
                onNeutralInactive = Color(0xFFF2F4FA),

                selectedBorder = darkBorder,
                selectedGlow = darkHighlight.copy(alpha = 0.25f)
            )
        }
    }

    /**
     * Returns rich extended theme colors for dynamic injection into components.
     */
    fun getCustomColors(theme: AppTheme = currentTheme.value): ThemeCustomColors {
        return when (theme) {
            AppTheme.PINK_BLUSH -> ThemeCustomColors(
                theme = theme,
                primaryAccent = PinkBlushPrimary,
                secondaryAccent = PinkBlushDeepRose,
                gradientBrush = PinkBlushMainGradient,
                bgGradient = PinkBlushSoftBgGradient,
                cardBackground = PinkBlushCard,
                surfaceTranslucent = PinkBlushSurface.copy(alpha = 0.95f),
                ambientGlowColor = PinkBlushPrimary.copy(alpha = 0.20f),
                unreadBadgeColor = PinkBlushPrimary,
                borderStroke = PinkBlushBorder,
                isDark = false
            )
            AppTheme.VELVET_ROSE_GOLD -> ThemeCustomColors(
                theme = theme,
                primaryAccent = VelvetRoseGoldPrimary,
                secondaryAccent = VelvetRoseGoldSecondary,
                gradientBrush = Brush.horizontalGradient(
                    listOf(VelvetRoseGoldPrimary, VelvetRoseGoldSecondary, VelvetGoldAccent)
                ),
                bgGradient = Brush.verticalGradient(listOf(VelvetMidnightSlateBg, VelvetCharcoalSurface)),
                cardBackground = VelvetCharcoalCard,
                surfaceTranslucent = VelvetCharcoalSurface.copy(alpha = 0.90f),
                ambientGlowColor = VelvetRoseGoldPrimary.copy(alpha = 0.20f),
                unreadBadgeColor = VelvetRoseGoldPrimary,
                borderStroke = VelvetBorder,
                isDark = true
            )
            AppTheme.MIDNIGHT_SLATE -> ThemeCustomColors(
                theme = theme,
                primaryAccent = MidnightSlatePrimary,
                secondaryAccent = MidnightSlateSecondary,
                gradientBrush = Brush.horizontalGradient(
                    listOf(MidnightSlatePrimary, MidnightSlateSecondary)
                ),
                cardBackground = MidnightSlateCard,
                surfaceTranslucent = MidnightSlateSurface.copy(alpha = 0.85f),
                ambientGlowColor = Color(0x3338BDF8),
                unreadBadgeColor = MidnightSlatePrimary,
                borderStroke = MidnightSlateBorder,
                isDark = true
            )
            AppTheme.IOS_GLASS -> ThemeCustomColors(
                theme = theme,
                primaryAccent = IosGlassAccent,
                secondaryAccent = IosGlassAccent,
                gradientBrush = Brush.horizontalGradient(
                    listOf(IosGlassAccent, IosGlassAccent.copy(alpha = 0.85f))
                ),
                bgGradient = Brush.verticalGradient(listOf(IosGlassBg, IosGlassSurface)),
                cardBackground = IosGlassCard,
                surfaceTranslucent = IosGlassSurface.copy(alpha = 0.88f),
                ambientGlowColor = IosGlassAccent.copy(alpha = 0.16f),
                unreadBadgeColor = IosGlassAccent,
                borderStroke = IosGlassBorder,
                isDark = false
            )
            AppTheme.CLASSIC -> ThemeCustomColors(
                theme = theme,
                primaryAccent = ClassicPrimary,
                secondaryAccent = ClassicSecondary,
                gradientBrush = Brush.horizontalGradient(
                    listOf(ClassicPrimary, Color(0xFF60A5FA))
                ),
                cardBackground = ClassicCard,
                surfaceTranslucent = ClassicSurface.copy(alpha = 0.95f),
                ambientGlowColor = Color(0x1A4568E8),
                unreadBadgeColor = ClassicPrimary,
                borderStroke = ClassicBorder,
                isDark = false
            )
            AppTheme.WARM_SAND -> ThemeCustomColors(
                theme = theme,
                primaryAccent = WarmSandAccent,
                secondaryAccent = WarmSandAccent,
                gradientBrush = Brush.horizontalGradient(
                    listOf(WarmSandAccent, WarmSandTextMuted)
                ),
                bgGradient = Brush.verticalGradient(listOf(WarmSandBg, WarmSandSurface)),
                cardBackground = WarmSandCard,
                surfaceTranslucent = WarmSandSurface.copy(alpha = 0.95f),
                ambientGlowColor = WarmSandAccent.copy(alpha = 0.16f),
                unreadBadgeColor = WarmSandAccent,
                borderStroke = WarmSandBorder,
                isDark = false
            )
            AppTheme.MIDNIGHT_EMERALD -> ThemeCustomColors(
                theme = theme,
                primaryAccent = EmeraldAccent,
                secondaryAccent = EmeraldAccent,
                gradientBrush = Brush.horizontalGradient(
                    listOf(EmeraldAccent, EmeraldCard)
                ),
                bgGradient = Brush.verticalGradient(listOf(EmeraldBg, EmeraldSurface)),
                cardBackground = EmeraldCard,
                surfaceTranslucent = EmeraldSurface.copy(alpha = 0.90f),
                ambientGlowColor = EmeraldAccent.copy(alpha = 0.20f),
                unreadBadgeColor = EmeraldAccent,
                borderStroke = EmeraldBorder,
                isDark = true
            )
            AppTheme.OBSIDIAN -> ThemeCustomColors(
                theme = theme,
                primaryAccent = ObsidianAccent,
                secondaryAccent = ObsidianAccent,
                gradientBrush = Brush.horizontalGradient(
                    listOf(ObsidianAccent, ObsidianAccent.copy(alpha = 0.80f))
                ),
                bgGradient = Brush.verticalGradient(listOf(ObsidianBg, ObsidianSurface)),
                cardBackground = ObsidianCard,
                surfaceTranslucent = ObsidianSurface.copy(alpha = 0.90f),
                ambientGlowColor = ObsidianAccent.copy(alpha = 0.20f),
                unreadBadgeColor = ObsidianAccent,
                borderStroke = ObsidianBorder,
                isDark = true
            )
            AppTheme.MINT_GLOW -> ThemeCustomColors(
                theme = theme,
                primaryAccent = MintGlowPrimary,
                secondaryAccent = MintGlowSecondary,
                gradientBrush = MintGlowMainGradient,
                bgGradient = MintGlowBgGradient,
                cardBackground = MintGlowCard,
                surfaceTranslucent = MintGlowSurface.copy(alpha = 0.90f),
                ambientGlowColor = MintGlowPrimary.copy(alpha = 0.24f),
                unreadBadgeColor = MintGlowPrimary,
                borderStroke = MintGlowBorder,
                isDark = true
            )
            AppTheme.MINT_GLOW_LIVE -> ThemeCustomColors(
                theme = theme,
                primaryAccent = MintGlowPrimary,
                secondaryAccent = MintGlowSecondary,
                gradientBrush = MintGlowMainGradient,
                bgGradient = MintGlowLiveGradient,
                cardBackground = MintGlowLiveCard,
                surfaceTranslucent = MintGlowLiveSurface,
                ambientGlowColor = MintGlowPrimary.copy(alpha = 0.30f),
                unreadBadgeColor = MintGlowPrimary,
                borderStroke = MintGlowBorder,
                isDark = true,
                isMintGlowLive = true
            )
            AppTheme.AURORA_BLOOM -> ThemeCustomColors(
                theme = theme,
                primaryAccent = AuroraLightPrimary,
                secondaryAccent = AuroraLightAquaAccent,
                gradientBrush = AuroraMainGradient,
                bgGradient = AuroraSoftBgGradient,
                cardBackground = AuroraLightMainSurface,
                surfaceTranslucent = AuroraLightMainSurface.copy(alpha = 0.95f),
                ambientGlowColor = Color(0x337867D8),
                unreadBadgeColor = AuroraLightPrimary,
                borderStroke = AuroraLightBorder,
                isDark = false
            )
            AppTheme.SPECIAL_AIKO -> ThemeCustomColors(
                theme = theme,
                primaryAccent = Color(0xFFD9607F),
                secondaryAccent = Color(0xFF8E8CC9),
                gradientBrush = Brush.horizontalGradient(listOf(Color(0xFFF4A7BC), Color(0xFFD9607F))),
                bgGradient = Brush.verticalGradient(listOf(Color(0xFFFBF4F6), Color(0xFFF3E4EC))),
                cardBackground = Color(0xFFFFFFFF),
                surfaceTranslucent = Color(0xF2FFFFFF),
                ambientGlowColor = Color(0x33D9607F),
                unreadBadgeColor = Color(0xFFD9607F),
                borderStroke = Color(0xFFE7C6D2),
                isDark = false,
                artworkResId = R.drawable.theme_special_aiko,
                artworkVeilTop = Color(0xD9FBF4F6),
                artworkVeilBottom = Color(0xC7FBF4F6)
            )
            AppTheme.SPECIAL_WEB -> ThemeCustomColors(
                theme = theme,
                primaryAccent = Color(0xFFC9A7EB),
                secondaryAccent = Color(0xFFB58AD9),
                gradientBrush = Brush.horizontalGradient(listOf(Color(0xFFC9A7EB), Color(0xFFE88AC0))),
                bgGradient = Brush.verticalGradient(listOf(Color(0xFF0E0814), Color(0xFF1A1024))),
                cardBackground = Color(0xFF1A1024),
                surfaceTranslucent = Color(0xD91A1024),
                ambientGlowColor = Color(0x33C9A7EB),
                unreadBadgeColor = Color(0xFFE88AC0),
                borderStroke = Color(0xFF4A3366),
                isDark = true,
                artworkResId = R.drawable.theme_special_web,
                artworkVeilTop = Color(0x99080410),
                artworkVeilBottom = Color(0xD9080410)
            )
            AppTheme.AURORA_PULSE -> ThemeCustomColors(
                theme = theme,
                primaryAccent = AuroraPulseElectricBlue,
                secondaryAccent = AuroraPulseViolet,
                gradientBrush = AuroraPulseMainGradient,
                bgGradient = AuroraPulseLivingSpectrumGradient,
                cardBackground = AuroraPulseSurfaceCyanGlass,
                surfaceTranslucent = AuroraPulseSurfaceBlueGlass,
                ambientGlowColor = Color(0x4D00C8F4),
                unreadBadgeColor = AuroraPulseMagenta,
                borderStroke = AuroraPulseBorderGlow,
                isDark = false,
                isAuroraPulse = true
            )
            AppTheme.BLACK -> ThemeCustomColors(
                theme = theme,
                primaryAccent = Color.White,
                secondaryAccent = Color(0xFFB8BDC7),
                gradientBrush = Brush.horizontalGradient(listOf(Color(0xFF1C1C21), Color(0xFF0F0F12))),
                bgGradient = Brush.verticalGradient(listOf(Color.Black, Color.Black)),
                cardBackground = Color(0xFF121216),
                surfaceTranslucent = Color(0xD90F0F12),
                ambientGlowColor = Color.White.copy(alpha = 0.08f),
                unreadBadgeColor = Color.White,
                borderStroke = Color(0xFF2C2C33),
                isDark = true
            )
            AppTheme.EMBER_SMOKE -> liveCustomColors(LiveThemePalettes.EmberSmoke)
            AppTheme.OCEAN_HAZE -> liveCustomColors(LiveThemePalettes.OceanHaze)
            AppTheme.VIOLET_DUSK -> liveCustomColors(LiveThemePalettes.VioletDusk)
            AppTheme.FOREST_MIST -> liveCustomColors(LiveThemePalettes.ForestMist)
            AppTheme.ROSE_CLOUD -> liveCustomColors(LiveThemePalettes.RoseCloud)
        }
    }

    private fun liveCustomColors(palette: LiveThemePalette): ThemeCustomColors = ThemeCustomColors(
        theme = palette.theme,
        primaryAccent = palette.smoke3,
        secondaryAccent = palette.smoke2,
        gradientBrush = Brush.horizontalGradient(listOf(palette.smoke1, palette.smoke2, palette.smoke3)),
        bgGradient = Brush.verticalGradient(listOf(palette.base, palette.smoke1, palette.base)),
        cardBackground = palette.surface.copy(alpha = 0.66f),
        surfaceTranslucent = palette.surface.copy(alpha = 0.56f),
        ambientGlowColor = palette.smoke3.copy(alpha = 0.36f),
        unreadBadgeColor = palette.smoke3,
        borderStroke = Color.White.copy(alpha = 0.22f),
        isDark = true,
        isLiveSmoke = true
    )

    /**
     * Accessor for currently injected theme custom colors in any Composable.
     */
    val colors: ThemeCustomColors
        @Composable
        @ReadOnlyComposable
        get() = LocalThemeCustomColors.current

    /**
     * Accessor for currently injected semantic interaction colors in any Composable.
     */
    val semanticColors: SemanticInteractionColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSemanticInteractionColors.current

    /**
     * Accessor for currently injected semantic color tokens (Section 3) in any Composable.
     */
    val tokens: SemanticColorTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSemanticColorTokens.current

    /**
     * Resolves ColorScheme for a user-created Custom Theme with guaranteed WCAG contrast on buttons and containers.
     */
    fun getColorSchemeForCustomTheme(customTheme: CustomTheme): ColorScheme {
        val colors = customTheme.colors
        val resolvedOnPrimary = readableTextOn(colors.primary, Color.White)
        val resolvedOnPrimaryContainer = readableTextOn(colors.secondaryBackground, colors.primary)
        val resolvedOnSecondary = readableTextOn(colors.secondary, Color.White)
        val resolvedOnSecondaryContainer = readableTextOn(colors.cardSurface, colors.secondary)
        return if (customTheme.isDark) {
            darkColorScheme(
                primary = colors.primary,
                onPrimary = resolvedOnPrimary,
                primaryContainer = colors.secondaryBackground,
                onPrimaryContainer = resolvedOnPrimaryContainer,
                secondary = colors.secondary,
                onSecondary = resolvedOnSecondary,
                secondaryContainer = colors.cardSurface,
                onSecondaryContainer = resolvedOnSecondaryContainer,
                tertiary = colors.accent,
                background = colors.mainBackground,
                onBackground = colors.primaryText,
                surface = colors.cardSurface,
                onSurface = colors.primaryText,
                surfaceVariant = colors.secondaryBackground,
                onSurfaceVariant = colors.secondaryText,
                outline = colors.bordersDividers,
                outlineVariant = colors.bordersDividers.copy(alpha = 0.5f)
            )
        } else {
            lightColorScheme(
                primary = colors.primary,
                onPrimary = resolvedOnPrimary,
                primaryContainer = colors.secondaryBackground,
                onPrimaryContainer = resolvedOnPrimaryContainer,
                secondary = colors.secondary,
                onSecondary = resolvedOnSecondary,
                secondaryContainer = colors.cardSurface,
                onSecondaryContainer = resolvedOnSecondaryContainer,
                tertiary = colors.accent,
                background = colors.mainBackground,
                onBackground = colors.primaryText,
                surface = colors.cardSurface,
                onSurface = colors.primaryText,
                surfaceVariant = colors.secondaryBackground,
                onSurfaceVariant = colors.secondaryText,
                outline = colors.bordersDividers,
                outlineVariant = colors.bordersDividers.copy(alpha = 0.5f)
            )
        }
    }

    /**
     * Resolves ThemeCustomColors for a user-created Custom Theme.
     */
    fun getCustomColorsForCustomTheme(customTheme: CustomTheme): ThemeCustomColors {
        val colors = customTheme.colors
        return ThemeCustomColors(
            theme = AppTheme.IOS_GLASS,
            primaryAccent = colors.primary,
            secondaryAccent = colors.secondary,
            gradientBrush = Brush.horizontalGradient(listOf(colors.primary, colors.secondary)),
            bgGradient = Brush.verticalGradient(listOf(colors.mainBackground, colors.secondaryBackground)),
            cardBackground = colors.cardSurface,
            surfaceTranslucent = colors.cardSurface.copy(alpha = 0.90f),
            ambientGlowColor = colors.accent.copy(alpha = 0.25f),
            unreadBadgeColor = colors.primary,
            borderStroke = colors.bordersDividers,
            isDark = customTheme.isDark
        )
    }

    /**
     * Resolves SemanticInteractionColors for a user-created Custom Theme.
     */
    fun getSemanticColorsForCustomTheme(customTheme: CustomTheme): SemanticInteractionColors {
        val base = getSemanticColors(if (customTheme.isDark) AppTheme.OBSIDIAN else AppTheme.CLASSIC)
        return base.copy(
            pinkHighlight = customTheme.colors.selectionHighlight,
            pinkHighlightContainer = customTheme.colors.selectionHighlight.copy(alpha = 0.2f),
            selectedBorder = customTheme.colors.selectionHighlight.copy(alpha = 0.6f),
            selectedGlow = customTheme.colors.selectionHighlight.copy(alpha = 0.3f)
        )
    }

    /**
     * Resolves SemanticColorTokens for a user-created Custom Theme.
     */
    fun getSemanticTokensForCustomTheme(customTheme: CustomTheme): SemanticColorTokens {
        val cs = getColorSchemeForCustomTheme(customTheme)
        val semantic = getSemanticColorsForCustomTheme(customTheme)
        return SemanticColorTokens(
            primary = cs.primary,
            onPrimary = cs.onPrimary,
            background = cs.background,
            surface = cs.surface,
            surfaceVariant = cs.surfaceVariant,
            onSurface = cs.onSurface,
            outline = cs.outline,
            selected = semantic.pinkHighlight,
            success = semantic.greenSuccess,
            error = semantic.redDestructive,
            warning = semantic.warning,
            info = semantic.info
        )
    }

    /**
     * Gently shifts primary accent toward the theme's secondary accent when seasonal look is enabled.
     * Artwork themes (Aiko and Ichiro) remain untouched, and contrast is preserved.
     */
    fun applySeasonalAccentShift(
        theme: AppTheme,
        scheme: ColorScheme,
        custom: ThemeCustomColors,
        enabled: Boolean,
        season: SeasonKind = SeasonalAccent.currentSeasonFromCalendar()
    ): Pair<ColorScheme, ThemeCustomColors> {
        val isArtworkTheme = theme == AppTheme.SPECIAL_AIKO || theme == AppTheme.SPECIAL_WEB
        val shiftedPrimary = SeasonalAccent.applyAccentShift(
            baseAccent = scheme.primary,
            secondaryAccent = custom.secondaryAccent,
            enabled = enabled,
            isArtworkTheme = isArtworkTheme,
            season = season
        )
        if (shiftedPrimary == scheme.primary) return scheme to custom
        val safeOnPrimary = if (contrastRatio(scheme.onPrimary, shiftedPrimary) >= 3.0f) {
            scheme.onPrimary
        } else {
            readableTextOn(shiftedPrimary, scheme.onPrimary)
        }
        return scheme.copy(primary = shiftedPrimary, onPrimary = safeOnPrimary) to
            custom.copy(primaryAccent = shiftedPrimary)
    }
}

/**
 * DynamicThemeProvider: Injects ThemeManager, dynamic ThemeCustomColors,
 * SemanticInteractionColors, SemanticColorTokens, and scaled curated typography into the Compose tree.
 * Seamlessly switches between the built-in themes and up to 10 user-saved custom themes.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DynamicThemeProvider(
    theme: AppTheme,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val personalizationManager = remember(context) { PersonalizationManager.getInstance(context) }
    val personalizationConfig by personalizationManager.config.collectAsState()
    val experienceSettingsRepo = remember(context) { ExperienceSettingsRepository.getInstance(context) }
    val experienceToggles by experienceSettingsRepo.toggles.collectAsState()
    val part4Store = remember(context) { co.znxdnd.echotalk.data.experience.ExperiencePart4Store.getInstance(context) }
    val part4Toggles by part4Store.toggleStates.collectAsState()
    val highContrastEnabled = part4Toggles[co.znxdnd.echotalk.data.experience.Part4ToggleKeys.HIGH_CONTRAST_ACCESSIBILITY] == true
    val largeTextEnabled = part4Toggles[co.znxdnd.echotalk.data.experience.Part4ToggleKeys.LARGE_TEXT_ACCESSIBILITY] == true
    val seasonalLookEnabled = ExperienceFeatureRules.isEnabled(
        experienceToggles,
        ExperienceToggleKeys.SEASONAL_LOOK
    )

    val activeCustomTheme = remember(personalizationConfig.activeCustomThemeId, personalizationConfig.customThemes) {
        personalizationConfig.customThemes.find { it.id == personalizationConfig.activeCustomThemeId }
    }

    val themePair = remember(theme, activeCustomTheme, seasonalLookEnabled, highContrastEnabled) {
        val baseCustomColors = if (activeCustomTheme != null) {
            ThemeManager.getCustomColorsForCustomTheme(activeCustomTheme)
        } else {
            ThemeManager.getCustomColors(theme)
        }
        val baseColorScheme = if (activeCustomTheme != null) {
            ThemeManager.getColorSchemeForCustomTheme(activeCustomTheme)
        } else {
            ThemeManager.getColorScheme(theme)
        }
        val adjustedPair = if (activeCustomTheme != null) {
            baseColorScheme to baseCustomColors
        } else {
            ThemeManager.applySeasonalAccentShift(
                theme = theme,
                scheme = baseColorScheme,
                custom = baseCustomColors,
                enabled = seasonalLookEnabled
            )
        }
        if (highContrastEnabled) {
            AccessibilityThemeHelper.applyHighContrastScheme(
                base = adjustedPair.first,
                isDark = adjustedPair.second.isDark
            ) to adjustedPair.second
        } else {
            adjustedPair
        }
    }
    val colorScheme = themePair.first
    val customColors = themePair.second

    val semanticColors = remember(theme, activeCustomTheme) {
        if (activeCustomTheme != null) {
            ThemeManager.getSemanticColorsForCustomTheme(activeCustomTheme)
        } else {
            ThemeManager.getSemanticColors(theme)
        }
    }

    val semanticTokens = remember(theme, activeCustomTheme, colorScheme.primary, colorScheme.onPrimary) {
        val baseSemanticTokens = if (activeCustomTheme != null) {
            ThemeManager.getSemanticTokensForCustomTheme(activeCustomTheme)
        } else {
            ThemeManager.getSemanticTokens(theme)
        }
        if (colorScheme.primary != baseSemanticTokens.primary) {
            baseSemanticTokens.copy(primary = colorScheme.primary, onPrimary = colorScheme.onPrimary)
        } else {
            baseSemanticTokens
        }
    }

    val effectiveScale = remember(personalizationConfig.interfaceTextScale, largeTextEnabled) {
        AccessibilityThemeHelper.effectiveTextScale(personalizationConfig.interfaceTextScale, largeTextEnabled)
    }
    val typography = remember(personalizationConfig.activeCuratedFont, effectiveScale) {
        getCustomTypography(
            fontFamily = personalizationConfig.activeCuratedFont.fontFamily,
            scale = effectiveScale
        )
    }

    val useCustomOverscroll = !co.znxdnd.echotalk.ui.components.EchoAnimations.isMotionReduced() &&
        !co.znxdnd.echotalk.ui.components.EchoAnimations.liteModeGlobal &&
        personalizationConfig.animationLevel != co.znxdnd.echotalk.data.personalization.AnimationLevel.OFF &&
        personalizationConfig.performanceMode != co.znxdnd.echotalk.data.personalization.PerformanceMode.BATTERY_SAVER
    @Suppress("DEPRECATION")
    val defaultOverscrollConfig = remember { androidx.compose.foundation.OverscrollConfiguration() }

    @Suppress("DEPRECATION")
    CompositionLocalProvider(
        LocalThemeManager provides ThemeManager,
        LocalThemeCustomColors provides customColors,
        LocalSemanticInteractionColors provides semanticColors,
        LocalSemanticColorTokens provides semanticTokens,
        androidx.compose.foundation.LocalOverscrollConfiguration provides if (useCustomOverscroll) {
            null
        } else {
            defaultOverscrollConfig
        }
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}

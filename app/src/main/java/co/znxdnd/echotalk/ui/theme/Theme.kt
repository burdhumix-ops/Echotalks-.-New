package co.znxdnd.echotalk.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.data.repository.AppTheme

fun getColorSchemeForTheme(theme: AppTheme): ColorScheme {
    return when (theme) {
        AppTheme.CLASSIC -> lightColorScheme(
            primary = ClassicPrimary,
            onPrimary = Color.White,
            secondary = ClassicSecondary,
            onSecondary = ClassicPrimary,
            background = ClassicBg,
            surface = ClassicSurface,
            surfaceVariant = Color(0xFFF1F5F9),
            onBackground = ClassicText,
            onSurface = ClassicText,
            onSurfaceVariant = ClassicTextMuted,
            outline = ClassicBorder,
            outlineVariant = Color(0x1AE2E6F0)
        )
        AppTheme.IOS_GLASS -> lightColorScheme(
            primary = IosGlassAccent,
            onPrimary = Color(0xFFFFFFFF),
            secondary = IosGlassAccent,
            onSecondary = Color(0xFFFFFFFF),
            background = IosGlassBg,
            surface = IosGlassSurface,
            surfaceVariant = IosGlassCard,
            onBackground = IosGlassText,
            onSurface = IosGlassText,
            onSurfaceVariant = IosGlassTextMuted,
            outline = IosGlassBorder,
            outlineVariant = IosGlassBorder
        )
        AppTheme.WARM_SAND -> lightColorScheme(
            primary = WarmSandAccent,
            onPrimary = Color(0xFFFFFFFF),
            secondary = WarmSandAccent,
            onSecondary = Color(0xFFFFFFFF),
            background = WarmSandBg,
            surface = WarmSandSurface,
            surfaceVariant = WarmSandCard,
            onBackground = WarmSandText,
            onSurface = WarmSandText,
            onSurfaceVariant = WarmSandTextMuted,
            outline = WarmSandBorder,
            outlineVariant = WarmSandBorder
        )
        AppTheme.MIDNIGHT_EMERALD -> darkColorScheme(
            primary = EmeraldAccent,
            onPrimary = Color(0xFF04130D),
            secondary = EmeraldAccent,
            onSecondary = Color(0xFF04130D),
            background = EmeraldBg,
            surface = EmeraldSurface,
            surfaceVariant = EmeraldCard,
            onBackground = EmeraldText,
            onSurface = EmeraldText,
            onSurfaceVariant = EmeraldTextMuted,
            outline = EmeraldBorder,
            outlineVariant = EmeraldBorder
        )
        AppTheme.OBSIDIAN -> darkColorScheme(
            primary = ObsidianAccent,
            onPrimary = Color(0xFF111111),
            secondary = ObsidianAccent,
            onSecondary = Color(0xFF111111),
            background = ObsidianBg,
            surface = ObsidianSurface,
            surfaceVariant = ObsidianCard,
            onBackground = ObsidianText,
            onSurface = ObsidianText,
            onSurfaceVariant = ObsidianTextMuted,
            outline = ObsidianBorder,
            outlineVariant = ObsidianBorder
        )
        AppTheme.VELVET_ROSE_GOLD -> darkColorScheme(
            primary = VelvetRoseGoldPrimary,
            onPrimary = Color(0xFF2B1220),
            secondary = VelvetRoseGoldSecondary,
            onSecondary = Color(0xFF2B1220),
            tertiary = VelvetGoldAccent,
            onTertiary = Color(0xFF2B1220),
            background = VelvetMidnightSlateBg,
            surface = VelvetCharcoalSurface,
            surfaceVariant = VelvetCharcoalCard,
            onBackground = VelvetChampagneText,
            onSurface = VelvetChampagneText,
            onSurfaceVariant = VelvetBlushTextMuted,
            outline = VelvetBorder,
            outlineVariant = VelvetBorder
        )
        AppTheme.MIDNIGHT_SLATE -> darkColorScheme(
            primary = MidnightSlatePrimary,
            onPrimary = MidnightSlateBg,
            secondary = MidnightSlateSecondary,
            tertiary = MidnightSlateAccent,
            background = MidnightSlateBg,
            surface = MidnightSlateSurface,
            surfaceVariant = MidnightSlateCard,
            onBackground = MidnightSlateText,
            onSurface = MidnightSlateText,
            onSurfaceVariant = MidnightSlateTextMuted,
            outline = MidnightSlateBorder,
            outlineVariant = Color(0x2638BDF8)
        )
        AppTheme.PINK_BLUSH -> lightColorScheme(
            primary = PinkBlushPrimary,
            onPrimary = Color(0xFFFFFFFF),
            secondary = PinkBlushDeepRose,
            onSecondary = Color(0xFFFFFFFF),
            tertiary = PinkBlushSoftRose,
            onTertiary = PinkBlushText,
            background = PinkBlushBg,
            surface = PinkBlushSurface,
            surfaceVariant = PinkBlushCard,
            onBackground = PinkBlushText,
            onSurface = PinkBlushText,
            onSurfaceVariant = PinkBlushTextMuted,
            outline = PinkBlushBorder,
            outlineVariant = PinkBlushSelectedBg
        )
        AppTheme.MINT_GLOW -> darkColorScheme(
            primary = MintGlowPrimary,
            onPrimary = MintGlowOnPrimary,
            secondary = MintGlowSecondary,
            onSecondary = MintGlowOnPrimary,
            tertiary = MintGlowSmokeBright,
            onTertiary = MintGlowOnPrimary,
            background = MintGlowBg,
            surface = MintGlowSurface,
            surfaceVariant = MintGlowCard,
            onBackground = MintGlowText,
            onSurface = MintGlowText,
            onSurfaceVariant = MintGlowTextMuted,
            outline = MintGlowBorder,
            outlineVariant = MintGlowBorder
        )
        AppTheme.MINT_GLOW_LIVE -> darkColorScheme(
            primary = MintGlowPrimary,
            onPrimary = MintGlowOnPrimary,
            secondary = MintGlowSecondary,
            onSecondary = MintGlowOnPrimary,
            tertiary = MintGlowSmokeBright,
            onTertiary = MintGlowOnPrimary,
            background = MintGlowBg,
            surface = Color(0xAB092827),
            surfaceVariant = Color(0x9E0E3533),
            surfaceContainerLowest = Color(0x8A051D1C),
            surfaceContainerLow = Color(0x9E082524),
            surfaceContainer = Color(0xAA0B2E2D),
            surfaceContainerHigh = Color(0xB8113B39),
            surfaceContainerHighest = Color(0xC2174B48),
            onBackground = MintGlowText,
            onSurface = MintGlowText,
            onSurfaceVariant = MintGlowTextMuted,
            outline = Color(0x4D5CFFE1),
            outlineVariant = Color(0x33FFFFFF)
        )
        AppTheme.AURORA_BLOOM -> lightColorScheme(
            primary = AuroraLightPrimary,
            onPrimary = Color.White,
            primaryContainer = AuroraLightSelectedSurface,
            onPrimaryContainer = AuroraLightPrimaryDark,
            secondary = AuroraLightAquaAccent,
            onSecondary = Color(0xFF0F3A32),
            secondaryContainer = AuroraLightAquaSurface,
            onSecondaryContainer = Color(0xFF0F3A32),
            tertiary = AuroraLightRoseAccent,
            onTertiary = Color.White,
            background = AuroraLightMainBackground,
            onBackground = AuroraLightMainText,
            surface = AuroraLightMainSurface,
            onSurface = AuroraLightMainText,
            surfaceVariant = AuroraLightSecondarySurface,
            onSurfaceVariant = AuroraLightSecondaryText,
            outline = AuroraLightBorder,
            outlineVariant = AuroraLightSelectedSurface
        )
        AppTheme.SPECIAL_AIKO -> lightColorScheme(
            primary = Color(0xFFD9607F),
            onPrimary = Color(0xFF210811),
            primaryContainer = Color(0xFFFFE3EA),
            onPrimaryContainer = Color(0xFF330F1B),
            secondary = Color(0xFF8E8CC9),
            onSecondary = Color(0xFF1B1933),
            secondaryContainer = Color(0xFFE6E4F7),
            onSecondaryContainer = Color(0xFF232042),
            tertiary = Color(0xFFE8736B),
            onTertiary = Color(0xFF260908),
            background = Color(0xFFFBF4F6),
            onBackground = Color(0xFF330F1B),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF330F1B),
            surfaceVariant = Color(0xFFF6E9EE),
            onSurfaceVariant = Color(0xFF562333),
            outline = Color(0xFFD9AEBE),
            outlineVariant = Color(0xFFF3DCE4)
        )
        AppTheme.SPECIAL_WEB -> darkColorScheme(
            primary = Color(0xFFC9A7EB),
            onPrimary = Color(0xFF1A0F26),
            primaryContainer = Color(0xFF3B2452),
            onPrimaryContainer = Color(0xFFEBDDFF),
            secondary = Color(0xFFB58AD9),
            onSecondary = Color(0xFF140A1E),
            secondaryContainer = Color(0xFF2A1A3C),
            onSecondaryContainer = Color(0xFFE3D4F5),
            tertiary = Color(0xFFF08BC2),
            onTertiary = Color(0xFF2A0B1E),
            background = Color(0xFF0E0814),
            onBackground = Color(0xFFFAF6FF),
            surface = Color(0xFF1A1024),
            onSurface = Color(0xFFFAF6FF),
            surfaceVariant = Color(0xFF261733),
            onSurfaceVariant = Color(0xFFD7C7EC),
            outline = Color(0xFF5F4382),
            outlineVariant = Color(0xFF33204A)
        )
        AppTheme.AURORA_PULSE -> lightColorScheme(
            primary = AuroraPulseRoyalBlue,
            onPrimary = Color.White,
            primaryContainer = AuroraPulseSurfaceVioletGlass,
            onPrimaryContainer = Color(0xFF1F165E),
            secondary = Color(0xFF0099C7),
            onSecondary = Color.White,
            secondaryContainer = AuroraPulseSurfaceCyanGlass,
            onSecondaryContainer = AuroraPulseInkPrimary,
            tertiary = AuroraPulseMagenta,
            onTertiary = Color.White,
            tertiaryContainer = AuroraPulseSurfacePinkGlass,
            onTertiaryContainer = Color(0xFF5A005E),
            background = AuroraPulseBgFallback,
            onBackground = AuroraPulseInkPrimary,
            surface = AuroraPulseSurfaceCyanGlass,
            onSurface = AuroraPulseInkPrimary,
            surfaceVariant = AuroraPulseSurfaceBlueGlass,
            onSurfaceVariant = AuroraPulseInkSecondary,
            surfaceBright = Color(0xECF4FDFF),
            surfaceDim = Color(0xD6DDECFF),
            surfaceContainerLowest = Color(0xF0FAFEFF),
            surfaceContainerLow = Color(0xE0EFFBFF),
            surfaceContainer = Color(0xD8E8F4FF),
            surfaceContainerHigh = Color(0xD4EBE3FF),
            surfaceContainerHighest = Color(0xD4DAD6FF),
            outline = Color(0x99394DFF),
            outlineVariant = AuroraPulseBorderGlow,
            error = Color(0xFFD91E5A),
            onError = Color.White,
            errorContainer = Color(0xE6FFE0EE),
            onErrorContainer = Color(0xFF6B002B)
        )
        AppTheme.BLACK -> darkColorScheme(
            primary = Color(0xFFFFFFFF),
            onPrimary = Color(0xFF000000),
            primaryContainer = Color(0xFF1F1F24),
            onPrimaryContainer = Color(0xFFFFFFFF),
            secondary = Color(0xFF9EA4B0),
            onSecondary = Color(0xFF000000),
            background = Color(0xFF000000),
            surface = Color(0xFF0F0F12),
            surfaceVariant = Color(0xFF1A1A1F),
            onBackground = Color(0xFFFFFFFF),
            onSurface = Color(0xFFFFFFFF),
            onSurfaceVariant = Color(0xFFB8BDC7),
            outline = Color(0xFF2C2C33),
            outlineVariant = Color(0xFF222228)
        )
        AppTheme.EMBER_SMOKE -> liveThemeColorScheme(LiveThemePalettes.EmberSmoke)
        AppTheme.OCEAN_HAZE -> liveThemeColorScheme(LiveThemePalettes.OceanHaze)
        AppTheme.VIOLET_DUSK -> liveThemeColorScheme(LiveThemePalettes.VioletDusk)
        AppTheme.FOREST_MIST -> liveThemeColorScheme(LiveThemePalettes.ForestMist)
        AppTheme.ROSE_CLOUD -> liveThemeColorScheme(LiveThemePalettes.RoseCloud)
    }
}

private fun liveThemeColorScheme(palette: LiveThemePalette): ColorScheme = darkColorScheme(
    primary = palette.smoke3,
    onPrimary = Color(0xFF0B0B0D),
    primaryContainer = palette.smoke2.copy(alpha = 0.72f),
    onPrimaryContainer = Color.White,
    secondary = palette.smoke2,
    onSecondary = Color.White,
    tertiary = palette.smoke3,
    onTertiary = Color(0xFF0B0B0D),
    background = palette.base,
    surface = palette.surface.copy(alpha = 0.64f),
    surfaceVariant = palette.smoke1.copy(alpha = 0.56f),
    surfaceContainerLowest = palette.base.copy(alpha = 0.52f),
    surfaceContainerLow = palette.surface.copy(alpha = 0.58f),
    surfaceContainer = palette.surface.copy(alpha = 0.64f),
    surfaceContainerHigh = palette.surface.copy(alpha = 0.72f),
    surfaceContainerHighest = palette.smoke1.copy(alpha = 0.74f),
    onBackground = palette.onBackground,
    onSurface = palette.onSurface,
    onSurfaceVariant = palette.onSurfaceVariant,
    outline = Color.White.copy(alpha = 0.24f),
    outlineVariant = Color.White.copy(alpha = 0.14f)
)

@Composable
fun EchoTalkTheme(
    theme: AppTheme = AppTheme.BLACK,
    content: @Composable () -> Unit
) {
    DynamicThemeProvider(theme = theme, content = content)
}

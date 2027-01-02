package co.znxdnd.echotalk.ui.screens.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.isVisibleInPicker
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseCyan
import co.znxdnd.echotalk.ui.theme.AuroraPulseElectricBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseMagenta
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseTurquoise
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.EmeraldAccent
import co.znxdnd.echotalk.ui.theme.EmeraldBg
import co.znxdnd.echotalk.ui.theme.EmeraldCard
import co.znxdnd.echotalk.ui.theme.IosGlassAccent
import co.znxdnd.echotalk.ui.theme.IosGlassBg
import co.znxdnd.echotalk.ui.theme.IosGlassSurface
import co.znxdnd.echotalk.ui.theme.LiveThemePalettes
import co.znxdnd.echotalk.ui.theme.MintGlowBg
import co.znxdnd.echotalk.ui.theme.MintGlowCard
import co.znxdnd.echotalk.ui.theme.MintGlowPrimary
import co.znxdnd.echotalk.ui.theme.MintGlowSmokeBright
import co.znxdnd.echotalk.ui.theme.MintGlowSmokeMist
import co.znxdnd.echotalk.ui.theme.ObsidianAccent
import co.znxdnd.echotalk.ui.theme.ObsidianBg
import co.znxdnd.echotalk.ui.theme.ObsidianCard
import co.znxdnd.echotalk.ui.theme.PinkBlushBg
import co.znxdnd.echotalk.ui.theme.PinkBlushPrimary
import co.znxdnd.echotalk.ui.theme.PinkBlushSoftRose
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.VelvetGoldAccent
import co.znxdnd.echotalk.ui.theme.VelvetMidnightSlateBg
import co.znxdnd.echotalk.ui.theme.VelvetRoseGoldPrimary
import co.znxdnd.echotalk.ui.theme.WarmSandAccent
import co.znxdnd.echotalk.ui.theme.WarmSandBg
import co.znxdnd.echotalk.ui.theme.WarmSandSurface
import co.znxdnd.echotalk.ui.theme.echoAdaptiveGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics

private enum class ThemeStudioFilter(val label: String) {
    ALL("All Styles"),
    LIVE_SMOKE_4D("Smoke + iOS Glass"),
    GLASS_AURORA("Aurora & Light Glass"),
    CLASSIC_DARK("Dark & Classic")
}

private fun AppTheme.is4DSmokeTheme(): Boolean = when (this) {
    AppTheme.EMBER_SMOKE,
    AppTheme.OCEAN_HAZE,
    AppTheme.VIOLET_DUSK,
    AppTheme.FOREST_MIST,
    AppTheme.ROSE_CLOUD,
    AppTheme.MINT_GLOW_LIVE -> true
    else -> false
}

private fun AppTheme.isGlassAuroraTheme(): Boolean = when (this) {
    AppTheme.AURORA_PULSE,
    AppTheme.AURORA_BLOOM,
    AppTheme.IOS_GLASS,
    AppTheme.MINT_GLOW,
    AppTheme.PINK_BLUSH -> true
    else -> false
}

/**
 * Dedicated Theme & 4D Smoked-Glass Studio sub-page connected cleanly from Profile.
 * Keeps the main Profile feed clean while offering interactive theme filtering and live glass preview.
 */
@Composable
fun ThemeStudioPage(
    activeTheme: AppTheme,
    onSelectTheme: (AppTheme) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val view = LocalView.current
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    var selectedFilter by remember { mutableStateOf(ThemeStudioFilter.ALL) }

    val allThemes = remember { AppTheme.entries.filter { it.isVisibleInPicker() } }
    val visibleThemes = remember(selectedFilter, allThemes) {
        when (selectedFilter) {
            ThemeStudioFilter.ALL -> allThemes
            ThemeStudioFilter.LIVE_SMOKE_4D -> allThemes.filter { it.is4DSmokeTheme() }
            ThemeStudioFilter.GLASS_AURORA -> allThemes.filter { it.isGlassAuroraTheme() }
            ThemeStudioFilter.CLASSIC_DARK -> allThemes.filter { !it.is4DSmokeTheme() && !it.isGlassAuroraTheme() }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("theme_studio_page"),
        color = echoScaffoldContainerColor()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG, MaterialTheme.colorScheme.surface),
                border = echoAdaptiveGlassBorder(AuroraGlassTint.VIOLET),
                tonalElevation = if (ThemeManager.colors.isGlassyAtmospheric) 0.dp else 2.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
                                onBack()
                            },
                            modifier = Modifier.testTag("theme_studio_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to profile")
                        }
                        Text(
                            text = "Themes & 4D Glass Studio",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(modifier = Modifier.size(48.dp))
                    }

                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ThemeStudioFilter.entries, key = { it.name }) { filter ->
                            val selected = selectedFilter == filter
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceVariant)
                                },
                                border = if (selected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                                } else {
                                    echoAdaptiveGlassBorder(AuroraGlassTint.CYAN, width = 0.7.dp)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        EchoHaptics.tick(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
                                        selectedFilter = filter
                                    }
                                    .testTag("theme_studio_filter_${filter.name}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = filter.label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .testTag("theme_studio_list"),
                contentPadding = PaddingValues(top = 14.dp, bottom = floatingBottomClearance + 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "theme_studio_preview") {
                    ThemeStudioLivePreviewCard(activeTheme = activeTheme)
                }

                items(visibleThemes, key = { it.name }) { themeItem ->
                    val isSelected = activeTheme == themeItem
                    val semanticColors = ThemeManager.semanticColors
                    val animatedBg by animateColorAsState(
                        targetValue = if (isSelected) {
                            ThemeManager.colors.primaryAccent.copy(alpha = 0.22f)
                        } else {
                            echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh)
                        },
                        label = "ThemeStudioRowBg"
                    )
                    val swatchColors = themeStudioSwatchColors(themeItem)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(context).isVibrationEnabled)
                                onSelectTheme(themeItem)
                            }
                            .testTag("theme_studio_item_${themeItem.name}"),
                        shape = RoundedCornerShape(18.dp),
                        color = animatedBg,
                        border = if (isSelected) {
                            BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            echoAdaptiveGlassBorder(AuroraGlassTint.BLUE)
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(swatchColors))
                                        .border(1.2.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = themeItem.displayName,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (themeItem.is4DSmokeTheme()) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = "4D GYRO",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = themeItem.description,
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Active theme",
                                    tint = if (ThemeManager.colors.isAuroraPulse) AuroraPulseRoyalBlue else semanticColors.selectedBorder
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeStudioLivePreviewCard(activeTheme: AppTheme) {
    val swatch = themeStudioSwatchColors(activeTheme)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.CYAN, width = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Active: ${activeTheme.displayName}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (activeTheme.is4DSmokeTheme()) {
                    Text(
                        text = "Tilt device for 4D parallax",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Sample message preview: frosted smoked iOS glass only when a smoke theme is active
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(swatch.map { it.copy(alpha = 0.55f) }))
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (activeTheme.is4DSmokeTheme()) {
                            echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surface)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = if (activeTheme.is4DSmokeTheme()) {
                            echoAdaptiveGlassBorder(AuroraGlassTint.CYAN)
                        } else null
                    ) {
                        Text(
                            text = if (activeTheme.is4DSmokeTheme()) {
                                "iOS smoked glass active — drifting 4D smoke shines softly through UI."
                            } else {
                                "Standard clean surface. Pick any Smoke theme to enable iOS smoked glass UI."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary.copy(
                            alpha = if (activeTheme.is4DSmokeTheme()) 0.86f else 1f
                        ),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            text = if (activeTheme.is4DSmokeTheme()) "4D Gyro + iOS Glass" else activeTheme.displayName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

internal fun themeStudioSwatchColors(t: AppTheme): List<Color> = when (t) {
    AppTheme.BLACK -> listOf(Color(0xFF000000), Color(0xFF141418), Color(0xFFFFFFFF))
    AppTheme.EMBER_SMOKE -> listOf(LiveThemePalettes.EmberSmoke.base, LiveThemePalettes.EmberSmoke.smoke2, LiveThemePalettes.EmberSmoke.smoke3)
    AppTheme.OCEAN_HAZE -> listOf(LiveThemePalettes.OceanHaze.base, LiveThemePalettes.OceanHaze.smoke2, LiveThemePalettes.OceanHaze.smoke3)
    AppTheme.VIOLET_DUSK -> listOf(LiveThemePalettes.VioletDusk.base, LiveThemePalettes.VioletDusk.smoke2, LiveThemePalettes.VioletDusk.smoke3)
    AppTheme.FOREST_MIST -> listOf(LiveThemePalettes.ForestMist.base, LiveThemePalettes.ForestMist.smoke2, LiveThemePalettes.ForestMist.smoke3)
    AppTheme.ROSE_CLOUD -> listOf(LiveThemePalettes.RoseCloud.base, LiveThemePalettes.RoseCloud.smoke2, LiveThemePalettes.RoseCloud.smoke3)
    AppTheme.AURORA_PULSE -> listOf(AuroraPulseTurquoise, AuroraPulseCyan, AuroraPulseElectricBlue, AuroraPulseViolet, AuroraPulseMagenta)
    AppTheme.AURORA_BLOOM -> listOf(Color(0xFF7BE4D5), Color(0xFF7FA3FF), Color(0xFFF39CC3))
    AppTheme.MINT_GLOW -> listOf(MintGlowPrimary, MintGlowBg, MintGlowCard)
    AppTheme.MINT_GLOW_LIVE -> listOf(MintGlowSmokeBright, MintGlowSmokeMist, MintGlowBg)
    AppTheme.PINK_BLUSH -> listOf(PinkBlushPrimary, PinkBlushSoftRose, PinkBlushBg)
    AppTheme.CLASSIC -> listOf(Color(0xFF2563EB), Color(0xFF60A5FA), Color(0xFFF1F5F9))
    AppTheme.IOS_GLASS -> listOf(IosGlassAccent, IosGlassBg, IosGlassSurface)
    AppTheme.WARM_SAND -> listOf(WarmSandAccent, WarmSandBg, WarmSandSurface)
    AppTheme.MIDNIGHT_EMERALD -> listOf(EmeraldAccent, EmeraldBg, EmeraldCard)
    AppTheme.OBSIDIAN -> listOf(ObsidianAccent, ObsidianBg, ObsidianCard)
    AppTheme.VELVET_ROSE_GOLD -> listOf(VelvetRoseGoldPrimary, VelvetMidnightSlateBg, VelvetGoldAccent)
    AppTheme.MIDNIGHT_SLATE -> listOf(Color(0xFF38BDF8), Color(0xFF0F172A), Color(0xFF818CF8))
    AppTheme.SPECIAL_AIKO -> listOf(Color(0xFFD9607F), Color(0xFFF4A7BC), Color(0xFF8E8CC9))
    AppTheme.SPECIAL_WEB -> listOf(Color(0xFFC9A7EB), Color(0xFF0E0814), Color(0xFFE88AC0))
}

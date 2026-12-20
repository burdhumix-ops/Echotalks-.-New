package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.R

/**
 * Callbacks for secondary overlays accessible from the unified EchoTalk Hub sheet.
 */
data class QuickExploreActions(
    val onOpenCommunities: () -> Unit,
    val onOpenForums: () -> Unit,
    val onOpenMoments: () -> Unit,
    val onOpenLetters: () -> Unit,
    val onOpenCollections: () -> Unit,
    val onOpenLanguagePartners: () -> Unit,
    val onOpenDrafts: () -> Unit,
    val onOpenSoundscapes: () -> Unit,
    val onOpenCompanionStudio: () -> Unit,
    val onOpenLanguageSettings: () -> Unit,
    val onOpenUserGuide: () -> Unit,
    val onOpenSafetyCenter: () -> Unit,
    val onOpenPrivacyData: () -> Unit,
    val onOpenSupport: () -> Unit
)

private data class HubTile(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

/**
 * Unified navigation sheet grouping EchoTalk's secondary community, tool, and safety overlays
 * so users have a single predictable entry point alongside the main tabs.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickExploreSheet(
    actions: QuickExploreActions,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cs = MaterialTheme.colorScheme

    val communityTiles = listOf(
        HubTile("communities", "Communities", Icons.Default.Groups, actions.onOpenCommunities),
        HubTile("forums", "Forums", Icons.Default.Forum, actions.onOpenForums),
        HubTile("moments", "Moments", Icons.Default.PhotoLibrary, actions.onOpenMoments),
        HubTile("letters", "Letters", Icons.Default.MailOutline, actions.onOpenLetters),
        HubTile("collections", "Collections", Icons.Default.BookmarkBorder, actions.onOpenCollections),
        HubTile("language_partners", "Partners", Icons.Default.Translate, actions.onOpenLanguagePartners)
    )

    val toolTiles = listOf(
        HubTile("drafts", "Drafts", Icons.Default.Drafts, actions.onOpenDrafts),
        HubTile("soundscapes", "Soundscapes", Icons.Default.Headphones, actions.onOpenSoundscapes),
        HubTile("companion", "Companion", Icons.Default.Pets, actions.onOpenCompanionStudio),
        HubTile("languages", "Languages", Icons.Default.Language, actions.onOpenLanguageSettings),
        HubTile("guide", "Guide", Icons.AutoMirrored.Filled.MenuBook, actions.onOpenUserGuide)
    )

    val safetyTiles = listOf(
        HubTile("safety", "Safety", Icons.Default.Shield, actions.onOpenSafetyCenter),
        HubTile("privacy", "Privacy", Icons.Default.PrivacyTip, actions.onOpenPrivacyData),
        HubTile("support", "Support", Icons.AutoMirrored.Filled.HelpOutline, actions.onOpenSupport)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surface,
        modifier = Modifier.testTag("quick_explore_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.nav_hub_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
                Text(
                    text = stringResource(R.string.nav_hub_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }

            HubSection(
                title = stringResource(R.string.nav_hub_section_community),
                tiles = communityTiles,
                onDismiss = onDismiss
            )

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

            HubSection(
                title = stringResource(R.string.nav_hub_section_tools),
                tiles = toolTiles,
                onDismiss = onDismiss
            )

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

            HubSection(
                title = stringResource(R.string.nav_hub_section_safety),
                tiles = safetyTiles,
                onDismiss = onDismiss
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HubSection(
    title: String,
    tiles: List<HubTile>,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = cs.primary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            tiles.forEach { tile ->
                Surface(
                    onClick = {
                        onDismiss()
                        tile.onClick()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surfaceVariant.copy(alpha = 0.65f),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("hub_tile_${tile.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = tile.icon,
                            contentDescription = tile.label,
                            tint = cs.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tile.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

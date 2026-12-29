package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import coil.compose.AsyncImage
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class ProfileTabKind(val key: String, val label: String) {
    MOMENTS("moments", "Moments"),
    PHOTOS("photos", "Photos"),
    MUSIC("music", "Music"),
    AUDIO("audio", "Audio"),
    LINKS("links", "Links"),
    GIFS("gifs", "GIFs");

    companion object {
        fun fromKey(raw: String?): ProfileTabKind =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: PHOTOS
    }
}

/** Mirrors verified `profiles.profile_tab_settings` jsonb object. */
@Serializable
data class ProfileTabSettings(
    @SerialName("main_tab") val mainTab: String = "photos",
    @SerialName("moments_visibility") val momentsVisibility: String = "everyone",
    @SerialName("photos_visibility") val photosVisibility: String = "everyone",
    @SerialName("music_visibility") val musicVisibility: String = "everyone"
)

@Serializable
data class SharedMediaItem(
    val id: String = "",
    val kind: String = "",
    val url: String = "",
    val title: String = "",
    @SerialName("created_at") val createdAt: String? = null
)

object ProfileTabSpecs {
    const val PAGE_SIZE = 30
    const val CACHE_TTL_MS = 5L * 60L * 1000L
}

/** Pure tab filtering and initial-tab selection rules (Section 3.2–3.4). */
object ProfileTabRules {
    fun visibleTabs(
        isOwnProfile: Boolean,
        countsByTab: Map<ProfileTabKind, Int>
    ): List<ProfileTabKind> = if (isOwnProfile) {
        // Own profile shows Photos, Moments, Music only; Audio/Links/GIFs require a partner.
        listOf(ProfileTabKind.PHOTOS, ProfileTabKind.MOMENTS, ProfileTabKind.MUSIC)
    } else {
        ProfileTabKind.entries.filter { (countsByTab[it] ?: 0) > 0 }
    }

    fun initialTab(
        preferredMainTab: ProfileTabKind,
        availableTabs: List<ProfileTabKind>,
        countsByTab: Map<ProfileTabKind, Int>
    ): ProfileTabKind? {
        if (availableTabs.isEmpty()) return null
        if (preferredMainTab in availableTabs && (countsByTab[preferredMainTab] ?: 0) > 0) {
            return preferredMainTab
        }
        return availableTabs.firstOrNull { (countsByTab[it] ?: 0) > 0 } ?: availableTabs.first()
    }

    fun shouldLoadNextPage(lastVisibleIndex: Int, totalLoaded: Int, prefetchDistance: Int = 5): Boolean =
        totalLoaded >= ProfileTabSpecs.PAGE_SIZE && lastVisibleIndex >= (totalLoaded - prefetchDistance)
}

/** Five-minute in-memory page cache per tab (Section 3.5). */
class TabPageCache<T>(
    private val ttlMs: Long = ProfileTabSpecs.CACHE_TTL_MS,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private data class Entry<V>(val items: List<V>, val savedAtMs: Long)
    private val entries = mutableMapOf<ProfileTabKind, Entry<T>>()

    fun put(tab: ProfileTabKind, items: List<T>) {
        entries[tab] = Entry(items = items, savedAtMs = clockMs())
    }

    fun getValid(tab: ProfileTabKind): List<T>? {
        val entry = entries[tab] ?: return null
        return if ((clockMs() - entry.savedAtMs) <= ttlMs) entry.items else null
    }

    fun invalidate(tab: ProfileTabKind? = null) {
        if (tab == null) entries.clear() else entries.remove(tab)
    }
}

sealed interface TabContentState {
    data object Idle : TabContentState
    data object Loading : TabContentState
    data object Empty : TabContentState
    data class Loaded(val items: List<SharedMediaItem>) : TabContentState
    data class Error(val message: String) : TabContentState
}

/** Calls verified RPC `shared_media_with(p_partner, p_kind, p_limit, p_before)`. */
suspend fun sharedMediaWithRpc(
    partnerId: String,
    kind: ProfileTabKind,
    limit: Int = ProfileTabSpecs.PAGE_SIZE,
    beforeIso: String? = null
): Result<List<SharedMediaItem>> = runCatching {
    if (partnerId.isBlank()) return@runCatching emptyList()
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to load shared media while offline.")
    val params = buildJsonObject {
        put("p_partner", partnerId)
        put("p_kind", kind.key)
        put("p_limit", limit)
        if (!beforeIso.isNullOrBlank()) put("p_before", beforeIso)
    }
    client.postgrest.rpc("shared_media_with", params).decodeList<SharedMediaItem>()
}

/** Scrollable + swipeable profile tabs bar and lazy pager with SharedMediaToolbar, long-press item menu, and Saved button on own profile. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ProfileTabsView(
    tabs: List<ProfileTabKind>,
    initialTab: ProfileTabKind?,
    isOwnProfile: Boolean,
    statesByTab: Map<ProfileTabKind, TabContentState>,
    onTabOpened: (ProfileTabKind) -> Unit,
    onRetryTab: (ProfileTabKind) -> Unit,
    onOpenPhoto: (SharedMediaItem) -> Unit,
    onOpenLink: (SharedMediaItem) -> Unit,
    onPlayAudio: (SharedMediaItem) -> Unit,
    onOpenMoment: ((SharedMediaItem) -> Unit)? = null,
    onOpenSavedMessages: (() -> Unit)? = null,
    onJumpToDate: ((ProfileTabKind, String) -> Unit)? = null,
    onSaveItem: ((SharedMediaItem) -> Unit)? = null,
    onForwardItem: ((SharedMediaItem) -> Unit)? = null,
    onOpenItemInChat: ((SharedMediaItem) -> Unit)? = null,
    onSetAsMainPhoto: ((SharedMediaItem) -> Unit)? = null,
    onDeleteItem: ((SharedMediaItem) -> Unit)? = null,
    showSharedMediaTools: Boolean = true,
    indicatorColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val initialIndex = remember(tabs, initialTab) { tabs.indexOf(initialTab).coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    val searchQueryState = remember { androidx.compose.runtime.mutableStateOf("") }
    val gridColumnsState = remember {
        androidx.compose.runtime.mutableIntStateOf(ProfileOptionalPreferences.getGridDensity(context))
    }

    LaunchedEffect(pagerState.currentPage, tabs) {
        tabs.getOrNull(pagerState.currentPage)?.let(onTabOpened)
    }

    Column(modifier = modifier.fillMaxWidth().testTag("profile_tabs_view")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScrollableTabRow(
                selectedTabIndex = pagerState.currentPage,
                edgePadding = 12.dp,
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentColor = indicatorColor,
                modifier = Modifier.weight(1f).profileGlassBarBackground(collapseFraction = 0.85f)
            ) {
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        text = { Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("profile_tab_${tab.key}")
                    )
                }
            }
            if (isOwnProfile && onOpenSavedMessages != null) {
                OutlinedButton(
                    onClick = onOpenSavedMessages,
                    modifier = Modifier.padding(end = 12.dp).heightIn(min = 48.dp).testTag("profile_tabs_saved_btn")
                ) {
                    Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Saved", fontSize = 12.sp)
                }
            }
        }

        val activeTab = tabs.getOrNull(pagerState.currentPage)
        if (showSharedMediaTools && activeTab != null) {
            val isGridTab = activeTab == ProfileTabKind.PHOTOS || activeTab == ProfileTabKind.GIFS
            SharedMediaToolbar(
                searchQuery = searchQueryState.value,
                onSearchQueryChange = { searchQueryState.value = it },
                gridColumns = gridColumnsState.intValue,
                onCycleGridColumns = {
                    val next = SharedMediaToolRules.nextDensity(gridColumnsState.intValue)
                    gridColumnsState.intValue = next
                    ProfileOptionalPreferences.setGridDensity(context, next)
                },
                onJumpToDateIso = { iso -> onJumpToDate?.invoke(activeTab, iso) },
                showDatePickerButton = onJumpToDate != null,
                showDensityToggle = isGridTab,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { page ->
            val tab = tabs[page]
            when (val state = statesByTab[tab] ?: TabContentState.Idle) {
                TabContentState.Idle, TabContentState.Loading -> ProfileSkeletonCard()
                TabContentState.Empty -> ProfileMediaEmptyState(
                    icon = if (tab == ProfileTabKind.LINKS) Icons.Default.Link else Icons.Default.MusicNote,
                    title = "Nothing in ${tab.label} yet.",
                    description = "New items shared here will appear automatically.",
                    modifier = Modifier.testTag("profile_tab_empty_${tab.key}")
                )
                is TabContentState.Error -> ProfileMediaErrorState(
                    icon = if (tab == ProfileTabKind.LINKS) Icons.Default.Link else Icons.Default.MusicNote,
                    title = "Couldn't load ${tab.label}",
                    message = state.message,
                    onRetry = { onRetryTab(tab) },
                    modifier = Modifier.testTag("profile_tab_error_${tab.key}")
                )
                is TabContentState.Loaded -> {
                    val visibleItems = remember(state.items, searchQueryState.value) {
                        SharedMediaToolRules.filterByQuery(state.items, searchQueryState.value)
                    }
                    if (visibleItems.isEmpty()) {
                        ProfileMediaEmptyState(
                            icon = if (tab == ProfileTabKind.LINKS) Icons.Default.Link else Icons.Default.MusicNote,
                            title = "No matching items",
                            description = "Try a different search term or clear the filter.",
                            modifier = Modifier.testTag("profile_tab_no_match_${tab.key}")
                        )
                    } else if (tab == ProfileTabKind.PHOTOS || tab == ProfileTabKind.GIFS) {
                        val cols = gridColumnsState.intValue.coerceIn(2, 4)
                        val minTileHeight = when (cols) {
                            2 -> 148.dp
                            4 -> 82.dp
                            else -> 104.dp
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = ProfileUiTokens.PageMargin),
                            verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.MediaGridGap)
                        ) {
                            visibleItems.chunked(cols).forEachIndexed { rowIdx, rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(ProfileUiTokens.MediaGridGap)
                                ) {
                                    rowItems.forEachIndexed { colIdx, item ->
                                        val menuExpanded = remember(item.id) { androidx.compose.runtime.mutableStateOf(false) }
                                        Box(modifier = Modifier.weight(1f)) {
                                            ProfileStaggerItem(index = rowIdx * cols + colIdx) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = minTileHeight)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .combinedClickable(
                                                            onClick = { onOpenPhoto(item) },
                                                            onLongClick = { menuExpanded.value = true }
                                                        )
                                                ) {
                                                    AsyncImage(
                                                        model = item.url,
                                                        contentDescription = item.title.ifBlank { tab.label },
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxWidth().heightIn(min = minTileHeight)
                                                    )
                                                    if (item.title.isNotBlank()) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.BottomStart)
                                                                .fillMaxWidth()
                                                                .background(
                                                                    androidx.compose.ui.graphics.Brush.verticalGradient(
                                                                        listOf(
                                                                            androidx.compose.ui.graphics.Color.Transparent,
                                                                            MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f)
                                                                        )
                                                                    )
                                                                )
                                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                                        ) {
                                                            Text(
                                                                text = item.title,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = androidx.compose.ui.graphics.Color.White,
                                                                maxLines = 1,
                                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (onSaveItem != null || onForwardItem != null || onOpenItemInChat != null || onSetAsMainPhoto != null || onDeleteItem != null) {
                                                SharedMediaItemMenu(
                                                    expanded = menuExpanded.value,
                                                    isOwnPhoto = isOwnProfile && tab == ProfileTabKind.PHOTOS,
                                                    onDismiss = { menuExpanded.value = false },
                                                    onSave = { onSaveItem?.invoke(item) },
                                                    onForward = { onForwardItem?.invoke(item) },
                                                    onOpenInChat = onOpenItemInChat?.let { cb -> { cb(item) } },
                                                    onSetAsMainPhoto = onSetAsMainPhoto?.let { cb -> { cb(item) } },
                                                    onDelete = onDeleteItem?.let { cb -> { cb(item) } }
                                                )
                                            }
                                        }
                                    }
                                    repeat(cols - rowItems.size) {
                                        Box(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = ProfileUiTokens.PageMargin),
                            verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8)
                        ) {
                            visibleItems.forEachIndexed { idx, item ->
                                val menuExpanded = remember(item.id) { androidx.compose.runtime.mutableStateOf(false) }
                                Box {
                                    ProfileStaggerItem(index = idx) {
                                        TabMediaRow(
                                            tab = tab,
                                            item = item,
                                            onClick = {
                                                when (tab) {
                                                    ProfileTabKind.PHOTOS, ProfileTabKind.GIFS -> onOpenPhoto(item)
                                                    ProfileTabKind.MOMENTS -> (onOpenMoment ?: onOpenPhoto).invoke(item)
                                                    ProfileTabKind.LINKS -> onOpenLink(item)
                                                    ProfileTabKind.AUDIO, ProfileTabKind.MUSIC -> onPlayAudio(item)
                                                }
                                            },
                                            onLongClick = {
                                                if (onSaveItem != null || onForwardItem != null || onOpenItemInChat != null || onDeleteItem != null) {
                                                    menuExpanded.value = true
                                                }
                                            }
                                        )
                                    }
                                    if (onSaveItem != null || onForwardItem != null || onOpenItemInChat != null || onDeleteItem != null) {
                                        SharedMediaItemMenu(
                                            expanded = menuExpanded.value,
                                            isOwnPhoto = false,
                                            onDismiss = { menuExpanded.value = false },
                                            onSave = { onSaveItem?.invoke(item) },
                                            onForward = { onForwardItem?.invoke(item) },
                                            onOpenInChat = onOpenItemInChat?.let { cb -> { cb(item) } },
                                            onDelete = onDeleteItem?.let { cb -> { cb(item) } }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TabMediaRow(
    tab: ProfileTabKind,
    item: SharedMediaItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = profileCardContainerColor(),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ProfileUiTokens.MediaRowHeight)
            .profilePressScale()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tab == ProfileTabKind.PHOTOS || tab == ProfileTabKind.GIFS || tab == ProfileTabKind.MOMENTS) {
                AsyncImage(
                    model = item.url,
                    contentDescription = item.title.ifBlank { tab.label },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(ProfileUiTokens.MediaLeadingCircle)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tab == ProfileTabKind.LINKS) Icons.Default.Link else Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Text(
                text = item.title.ifBlank { tab.label },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

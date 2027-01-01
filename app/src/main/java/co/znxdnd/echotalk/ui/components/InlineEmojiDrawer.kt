package co.znxdnd.echotalk.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.chat.EmojiCatalog
import co.znxdnd.echotalk.data.chat.EmojiCategory
import co.znxdnd.echotalk.data.chat.EmojiEntry
import co.znxdnd.echotalk.data.chat.GifProvider
import co.znxdnd.echotalk.data.chat.GifSearchItem
import co.znxdnd.echotalk.data.chat.GifSearchResult
import co.znxdnd.echotalk.data.chat.GifSearchService
import co.znxdnd.echotalk.data.local.EmojiDrawerPreferences
import co.znxdnd.echotalk.data.local.SavedGifEntry
import co.znxdnd.echotalk.data.stickers.TelegramStickerItem
import co.znxdnd.echotalk.data.stickers.TelegramStickerManager
import co.znxdnd.echotalk.data.stickers.TelegramStickerPack
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Inline IME-height-matched Emoji, GIFs, and Stickers drawer:
 * - Replaces keyboard height seamlessly so the chat list does not jump
 * - Drag up to expand full-screen; drag down or press Back to close
 * - 3 swipeable tabs (Emoji, GIFs, Stickers) remembering the last tab used
 * - Emoji tab: recent first, category bar follows scroll, keyword search, long-press skin tones
 *   (persisted), and built-in backspace button
 * - Stickers tab: Favourites, Recent, Packs, search, tap sends, long-press preview + favourite
 * - GIFs tab: Saved, Trending, search via KLIPY (primary) or GIPHY (fallback) with attribution,
 *   never mixing providers, zero Tenor, long-press preview + save/unsave
 */
@Composable
fun InlineEmojiDrawer(
    drawerHeight: Dp,
    onInsertEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
    onSendSticker: (TelegramStickerItem) -> Unit,
    onSendGif: (url: String, title: String, provider: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isExpandedFullScreen: Boolean = false,
    onExpandedFullScreenChange: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember(context) { EmojiDrawerPreferences.getInstance(context) }
    val prefsState by prefs.state.collectAsState()
    val stickerManager = remember(context) { TelegramStickerManager.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()

    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = onExpandedFullScreenChange?.let { isExpandedFullScreen } ?: internalExpanded
    fun setExpanded(next: Boolean) {
        if (onExpandedFullScreenChange != null) onExpandedFullScreenChange(next)
        else internalExpanded = next
    }

    val pagerState = rememberPagerState(
        initialPage = prefsState.lastTab.coerceIn(EmojiDrawerPreferences.TAB_EMOJI, EmojiDrawerPreferences.TAB_STICKERS),
        pageCount = { 3 }
    )
    LaunchedEffect(pagerState.currentPage) {
        prefs.setLastTab(pagerState.currentPage)
    }

    BackHandler {
        if (expanded) setExpanded(false) else onDismiss()
    }

    var accumulatedDrag by remember { mutableStateOf(0f) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(if (expanded) Modifier.fillMaxSize() else Modifier.height(drawerHeight.coerceAtLeast(240.dp)))
            .testTag("inline_emoji_drawer")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Drag handle: drag up to expand full-screen, drag down to collapse/close
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp)
                    .pointerInput(expanded) {
                        detectVerticalDragGestures(
                            onDragStart = { accumulatedDrag = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                accumulatedDrag += dragAmount
                            },
                            onDragEnd = {
                                when {
                                    accumulatedDrag < -72f && !expanded -> setExpanded(true)
                                    accumulatedDrag > 72f && expanded -> setExpanded(false)
                                    accumulatedDrag > 72f && !expanded -> onDismiss()
                                }
                                accumulatedDrag = 0f
                            },
                            onDragCancel = { accumulatedDrag = 0f }
                        )
                    }
                    .testTag("inline_emoji_drawer_handle"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("inline_emoji_drawer_pager")
            ) { page ->
                when (page) {
                    EmojiDrawerPreferences.TAB_EMOJI -> {
                        EmojiTabContent(
                            prefs = prefs,
                            recentEmojis = prefsState.recentEmojis,
                            skinTonesByBase = prefsState.skinTonesByBase,
                            onInsertEmoji = { emoji ->
                                prefs.recordRecentEmoji(emoji)
                                onInsertEmoji(emoji)
                            }
                        )
                    }
                    EmojiDrawerPreferences.TAB_GIFS -> {
                        GifsTabContent(
                            prefs = prefs,
                            savedGifs = prefsState.savedGifs,
                            onSendGif = { url, title, provider ->
                                onSendGif(url, title, provider)
                            }
                        )
                    }
                    else -> {
                        StickersTabContent(
                            stickerManager = stickerManager,
                            prefs = prefs,
                            favouriteIds = prefsState.favouriteStickerIds,
                            recentIds = prefsState.recentStickerIds,
                            onSendSticker = { sticker ->
                                prefs.recordRecentSticker(sticker.id)
                                onSendSticker(sticker)
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            // Bottom Tab Bar: Emoji | GIFs | Stickers | Backspace
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DrawerBottomTabButton(
                        icon = Icons.Rounded.Mood,
                        label = "Emoji",
                        selected = pagerState.currentPage == EmojiDrawerPreferences.TAB_EMOJI,
                        testTag = "emoji_drawer_tab_emoji",
                        onClick = {
                            EchoHapticManager.getInstance(context).performPixelClick(view)
                            coroutineScope.launch { pagerState.animateScrollToPage(EmojiDrawerPreferences.TAB_EMOJI) }
                        }
                    )
                    DrawerBottomTabButton(
                        icon = Icons.Rounded.GifBox,
                        label = "GIFs",
                        selected = pagerState.currentPage == EmojiDrawerPreferences.TAB_GIFS,
                        testTag = "emoji_drawer_tab_gifs",
                        onClick = {
                            EchoHapticManager.getInstance(context).performPixelClick(view)
                            coroutineScope.launch { pagerState.animateScrollToPage(EmojiDrawerPreferences.TAB_GIFS) }
                        }
                    )
                    DrawerBottomTabButton(
                        icon = Icons.AutoMirrored.Rounded.StickyNote2,
                        label = "Stickers",
                        selected = pagerState.currentPage == EmojiDrawerPreferences.TAB_STICKERS,
                        testTag = "emoji_drawer_tab_stickers",
                        onClick = {
                            EchoHapticManager.getInstance(context).performPixelClick(view)
                            coroutineScope.launch { pagerState.animateScrollToPage(EmojiDrawerPreferences.TAB_STICKERS) }
                        }
                    )
                }

                IconButton(
                    onClick = {
                        EchoHapticManager.getInstance(context).performPixelTick(view)
                        onBackspace()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("emoji_drawer_backspace")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerBottomTabButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else Color.Transparent,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { contentDescription = label }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = color,
                maxLines = 1
            )
        }
    }
}

private sealed interface EmojiGridItem {
    val key: String
    data class Header(val category: EmojiCategory) : EmojiGridItem {
        override val key: String = "header_${category.id}"
    }
    data class Cell(val entry: EmojiEntry, val sectionId: String) : EmojiGridItem {
        override val key: String = "cell_${sectionId}_${entry.emoji}"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmojiTabContent(
    prefs: EmojiDrawerPreferences,
    recentEmojis: List<String>,
    skinTonesByBase: Map<String, String>,
    onInsertEmoji: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var skinToneTarget by remember { mutableStateOf<EmojiEntry?>(null) }

    val gridItems = remember(recentEmojis, searchQuery) {
        if (searchQuery.isNotBlank()) {
            EmojiCatalog.search(searchQuery).map { EmojiGridItem.Cell(it, "search") }
        } else {
            buildList<EmojiGridItem> {
                if (recentEmojis.isNotEmpty()) {
                    add(EmojiGridItem.Header(EmojiCategory.RECENT))
                    recentEmojis.forEach { raw ->
                        val base = EmojiCatalog.stripSkinTone(raw)
                        val matched = EmojiCatalog.allEntries.firstOrNull { it.emoji == base }
                        add(
                            EmojiGridItem.Cell(
                                entry = EmojiEntry(
                                    emoji = raw,
                                    name = matched?.name ?: raw,
                                    keywords = matched?.keywords ?: emptyList(),
                                    category = EmojiCategory.RECENT.id,
                                    supportsSkinTone = matched?.supportsSkinTone == true
                                ),
                                sectionId = "recent"
                            )
                        )
                    }
                }
                EmojiCategory.entries.filterNot { it == EmojiCategory.RECENT }.forEach { cat ->
                    val entries = EmojiCatalog.entriesForCategory(cat)
                    if (entries.isNotEmpty()) {
                        add(EmojiGridItem.Header(cat))
                        entries.forEach { add(EmojiGridItem.Cell(it, cat.id)) }
                    }
                }
            }
        }
    }

    val categoryStartIndices = remember(gridItems) {
        buildMap {
            gridItems.forEachIndexed { idx, item ->
                if (item is EmojiGridItem.Header) {
                    put(item.category, idx)
                }
            }
        }
    }

    val gridState = rememberLazyGridState()
    val visibleCategory by remember(gridItems, categoryStartIndices) {
        derivedStateOf {
            val firstIdx = gridState.firstVisibleItemIndex
            var current = if (recentEmojis.isNotEmpty()) EmojiCategory.RECENT else EmojiCategory.SMILEYS
            for (cat in EmojiCategory.entries) {
                val start = categoryStartIndices[cat] ?: continue
                if (start <= firstIdx) current = cat else break
            }
            current
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search emoji (e.g. smile, heart)", fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search emoji", modifier = Modifier.size(18.dp)) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear emoji search", modifier = Modifier.size(16.dp))
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("emoji_search_input")
        )

        if (searchQuery.isBlank()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val cats = EmojiCategory.entries.filter { it != EmojiCategory.RECENT || recentEmojis.isNotEmpty() }
                items(cats, key = { it.id }) { cat ->
                    val isSelected = visibleCategory == cat
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .clickable {
                                categoryStartIndices[cat]?.let { targetIdx ->
                                    coroutineScope.launch { gridState.animateScrollToItem(targetIdx) }
                                }
                            }
                            .testTag("emoji_cat_${cat.id}")
                            .semantics { contentDescription = cat.label },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(cat.iconEmoji, fontSize = 18.sp)
                    }
                }
            }
        }

        if (gridItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No matching emoji",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(7),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = gridItems,
                    key = { it.key },
                    span = { item ->
                        if (item is EmojiGridItem.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1)
                    }
                ) { item ->
                    when (item) {
                        is EmojiGridItem.Header -> {
                            Text(
                                text = item.category.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                        }
                        is EmojiGridItem.Cell -> {
                            val base = EmojiCatalog.stripSkinTone(item.entry.emoji)
                            val displayEmoji = if (item.sectionId == "recent") {
                                item.entry.emoji
                            } else {
                                val mod = skinTonesByBase[base].orEmpty()
                                EmojiCatalog.applySkinTone(base, mod)
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .combinedClickable(
                                        onClick = {
                                            EchoHapticManager.getInstance(context).performPixelTick(view)
                                            onInsertEmoji(displayEmoji)
                                        },
                                        onLongClick = {
                                            if (EmojiCatalog.supportsSkinTone(base)) {
                                                EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                                skinToneTarget = item.entry.copy(emoji = base)
                                            } else {
                                                onInsertEmoji(displayEmoji)
                                            }
                                        }
                                    )
                                    .semantics { contentDescription = item.entry.name },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(displayEmoji, fontSize = 24.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    skinToneTarget?.let { target ->
        val variants = EmojiCatalog.skinToneVariants(target.emoji)
        Dialog(onDismissRequest = { skinToneTarget = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier.testTag("emoji_skin_tone_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Choose skin tone",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        variants.forEachIndexed { idx, variant ->
                            val modifierCode = EmojiCatalog.skinToneModifiers.getOrElse(idx) { "" }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        prefs.setSkinTone(target.emoji, modifierCode)
                                        onInsertEmoji(variant)
                                        skinToneTarget = null
                                    }
                                    .testTag("emoji_skin_tone_option_$idx")
                                    .semantics { contentDescription = EmojiCatalog.skinToneLabels.getOrElse(idx) { "Tone" } },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(variant, fontSize = 26.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GifsTabContent(
    prefs: EmojiDrawerPreferences,
    savedGifs: List<SavedGifEntry>,
    onSendGif: (url: String, title: String, provider: String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    var queryInput by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<GifSearchResult?>(null) }
    var previewTarget by remember { mutableStateOf<SavedGifEntry?>(null) }

    LaunchedEffect(queryInput) {
        delay(320L)
        debouncedQuery = queryInput.trim()
    }

    LaunchedEffect(debouncedQuery, retryNonce) {
        loading = true
        result = GifSearchService.searchOrTrending(debouncedQuery)
        loading = false
    }

    val filteredSaved = remember(savedGifs, debouncedQuery) {
        if (debouncedQuery.isBlank()) savedGifs
        else savedGifs.filter { it.title.contains(debouncedQuery, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = queryInput,
            onValueChange = { queryInput = it },
            placeholder = { Text("Search GIFs...", fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search GIFs", modifier = Modifier.size(18.dp)) },
            trailingIcon = if (queryInput.isNotEmpty()) {
                {
                    IconButton(onClick = { queryInput = "" }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear GIF search", modifier = Modifier.size(16.dp))
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("inline_gif_search_input")
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (filteredSaved.isNotEmpty()) {
                item(key = "saved_gifs_header", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Saved GIFs",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(filteredSaved, key = { "saved_${it.id}" }) { saved ->
                    GifGridTile(
                        title = saved.title,
                        previewUrl = saved.previewUrl,
                        isSaved = true,
                        onClick = {
                            EchoHapticManager.getInstance(context).performMessageSent(view)
                            onSendGif(saved.url, saved.title, saved.provider)
                        },
                        onLongClick = { previewTarget = saved }
                    )
                }
            }

            val currentResult = result
            val sectionTitle = when {
                debouncedQuery.isNotBlank() -> "Results"
                else -> "Trending"
            }
            item(key = "live_gifs_header", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (currentResult != null && currentResult.provider != GifProvider.NONE) {
                        Text(
                            text = currentResult.provider.attributionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("gif_provider_attribution")
                        )
                    }
                }
            }

            when {
                loading -> {
                    item(key = "gifs_loading", span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
                currentResult == null || currentResult.missingApiKey -> {
                    item(key = "gifs_missing_key", span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().testTag("gif_missing_key_notice")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Connect a GIF provider",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Add KLIPY_API_KEY (primary) or GIPHY_API_KEY (fallback) in the Secrets panel to enable live trending and search GIFs. Tenor is not used.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                currentResult.errorMessage != null -> {
                    item(key = "gifs_error", span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("gif_error_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = currentResult.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                OutlinedButton(
                                    onClick = { retryNonce++ },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("gif_retry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
                currentResult.items.isEmpty() -> {
                    item(key = "gifs_empty", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "No GIFs found for \"$debouncedQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                else -> {
                    items(currentResult.items, key = { it.id }) { item ->
                        val saved = savedGifs.any { it.url == item.url || it.id == item.id }
                        GifGridTile(
                            title = item.title,
                            previewUrl = item.previewUrl,
                            isSaved = saved,
                            onClick = {
                                EchoHapticManager.getInstance(context).performMessageSent(view)
                                onSendGif(item.url, item.title, item.provider.id)
                            },
                            onLongClick = {
                                previewTarget = SavedGifEntry(
                                    id = item.id,
                                    url = item.url,
                                    previewUrl = item.previewUrl,
                                    title = item.title,
                                    provider = item.provider.id,
                                    width = item.width,
                                    height = item.height
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    previewTarget?.let { target ->
        val isSaved = savedGifs.any { it.url == target.url || it.id == target.id }
        Dialog(onDismissRequest = { previewTarget = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AsyncImage(
                        model = target.url,
                        contentDescription = target.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Text(
                        text = target.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { prefs.toggleSavedGif(target) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSaved) "Saved" else "Save")
                        }
                        Button(
                            onClick = {
                                onSendGif(target.url, target.title, target.provider)
                                previewTarget = null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Send")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GifGridTile(
    title: String,
    previewUrl: String,
    isSaved: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(108.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { contentDescription = title }
    ) {
        AsyncImage(
            model = previewUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (isSaved) {
            Icon(
                imageVector = Icons.Rounded.Bookmark,
                contentDescription = "Saved GIF",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(16.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                .padding(6.dp)
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickersTabContent(
    stickerManager: TelegramStickerManager,
    prefs: EmojiDrawerPreferences,
    favouriteIds: List<String>,
    recentIds: List<String>,
    onSendSticker: (TelegramStickerItem) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val downloadedPacks by stickerManager.downloadedPackIds.collectAsState()
    val progressMap by stickerManager.downloadProgressMap.collectAsState()
    val allPacks = remember(downloadedPacks, progressMap) { stickerManager.getAllPacks() }
    val allStickers = remember(allPacks) { allPacks.flatMap { it.stickers } }
    val stickerById = remember(allStickers) { allStickers.associateBy { it.id } }

    var searchQuery by remember { mutableStateOf("") }
    var previewSticker by remember { mutableStateOf<TelegramStickerItem?>(null) }

    val matchingStickers = remember(allStickers, searchQuery) {
        val clean = searchQuery.trim().lowercase()
        if (clean.isEmpty()) emptyList()
        else allStickers.filter {
            it.label.lowercase().contains(clean) ||
                it.emoji.contains(clean) ||
                it.packId.lowercase().contains(clean)
        }
    }

    val favouriteStickers = remember(favouriteIds, stickerById) {
        favouriteIds.mapNotNull { stickerById[it] }
    }
    val recentStickers = remember(recentIds, stickerById) {
        recentIds.mapNotNull { stickerById[it] }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search stickers...", fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search stickers", modifier = Modifier.size(18.dp)) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear sticker search", modifier = Modifier.size(16.dp))
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("inline_sticker_search_input")
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (searchQuery.isNotBlank()) {
                if (matchingStickers.isEmpty()) {
                    item(key = "stickers_no_match", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "No stickers match \"$searchQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(24.dp)
                        )
                    }
                } else {
                    items(matchingStickers, key = { "search_${it.id}" }) { sticker ->
                        StickerGridTile(
                            sticker = sticker,
                            isFavourite = favouriteIds.contains(sticker.id),
                            onClick = {
                                EchoHapticManager.getInstance(context).performMessageSent(view)
                                onSendSticker(sticker)
                            },
                            onLongClick = { previewSticker = sticker }
                        )
                    }
                }
            } else {
                if (favouriteStickers.isNotEmpty()) {
                    item(key = "fav_stickers_header", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "Favourites",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(favouriteStickers, key = { "fav_${it.id}" }) { sticker ->
                        StickerGridTile(
                            sticker = sticker,
                            isFavourite = true,
                            onClick = {
                                EchoHapticManager.getInstance(context).performMessageSent(view)
                                onSendSticker(sticker)
                            },
                            onLongClick = { previewSticker = sticker }
                        )
                    }
                }

                if (recentStickers.isNotEmpty()) {
                    item(key = "recent_stickers_header", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "Recent",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(recentStickers, key = { "rec_${it.id}" }) { sticker ->
                        StickerGridTile(
                            sticker = sticker,
                            isFavourite = favouriteIds.contains(sticker.id),
                            onClick = {
                                EchoHapticManager.getInstance(context).performMessageSent(view)
                                onSendSticker(sticker)
                            },
                            onLongClick = { previewSticker = sticker }
                        )
                    }
                }

                allPacks.forEach { pack ->
                    item(key = "pack_header_${pack.id}", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${pack.iconEmoji} ${pack.name}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!pack.isDownloaded) {
                                val prog = progressMap[pack.id]
                                Text(
                                    text = if (prog != null) "${(prog * 100).toInt()}%" else "Add pack",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = prog == null) {
                                            coroutineScope.launch { stickerManager.downloadPack(pack.id) }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    items(pack.stickers, key = { "pack_${pack.id}_${it.id}" }) { sticker ->
                        StickerGridTile(
                            sticker = sticker,
                            isFavourite = favouriteIds.contains(sticker.id),
                            onClick = {
                                EchoHapticManager.getInstance(context).performMessageSent(view)
                                onSendSticker(sticker)
                            },
                            onLongClick = { previewSticker = sticker }
                        )
                    }
                }
            }
        }
    }

    previewSticker?.let { target ->
        val isFav = favouriteIds.contains(target.id)
        Dialog(onDismissRequest = { previewSticker = null }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier.testTag("sticker_preview_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (target.mediaUrl.startsWith("http")) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(target.mediaUrl, width = 160.dp, height = 160.dp),
                            contentDescription = target.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(160.dp).clip(RoundedCornerShape(16.dp))
                        )
                    } else {
                        Text(target.emoji, fontSize = 84.sp)
                    }
                    Text(
                        text = target.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { prefs.toggleFavouriteSticker(target.id) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isFav) "Favourited" else "Favourite")
                        }
                        Button(
                            onClick = {
                                onSendSticker(target)
                                previewSticker = null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Send")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickerGridTile(
    sticker: TelegramStickerItem,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { contentDescription = sticker.label },
        contentAlignment = Alignment.Center
    ) {
        if (sticker.mediaUrl.startsWith("http")) {
            AsyncImage(
                model = rememberBoundedImageRequest(sticker.mediaUrl, width = 56.dp, height = 56.dp),
                contentDescription = sticker.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
            )
        } else {
            Text(sticker.emoji, fontSize = 36.sp)
        }
        if (isFavourite) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = "Favourite sticker",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(14.dp)
            )
        }
    }
}

/**
 * Shown when tapping a received sticker in a chat so the user can inspect and add/remove its pack.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerPackPreviewSheet(
    packId: String,
    onDismiss: () -> Unit,
    onSendSticker: ((TelegramStickerItem) -> Unit)? = null
) {
    val context = LocalContext.current
    val stickerManager = remember(context) { TelegramStickerManager.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()
    val downloadedIds by stickerManager.downloadedPackIds.collectAsState()
    val progressMap by stickerManager.downloadProgressMap.collectAsState()
    val pack: TelegramStickerPack? = remember(packId, downloadedIds, progressMap) {
        stickerManager.getAllPacks().firstOrNull { it.id == packId }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("sticker_pack_preview_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pack == null) {
                Text(
                    text = "Sticker pack unavailable",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Close")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${pack.iconEmoji} ${pack.name}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "by ${pack.author} • ${pack.stickers.size} stickers",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val progress = progressMap[pack.id]
                    if (pack.isDownloaded) {
                        OutlinedButton(
                            enabled = pack.id != "duck_classics",
                            onClick = { stickerManager.deleteDownloadedPack(pack.id) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (pack.id == "duck_classics") "Installed" else "Remove")
                        }
                    } else {
                        Button(
                            enabled = progress == null,
                            onClick = { coroutineScope.launch { stickerManager.downloadPack(pack.id) } },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (progress != null) "Adding..." else "Add Pack")
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
                ) {
                    items(pack.stickers, key = { it.id }) { sticker ->
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                .clickable(enabled = onSendSticker != null) {
                                    onSendSticker?.invoke(sticker)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (sticker.mediaUrl.startsWith("http")) {
                                AsyncImage(
                                    model = rememberBoundedImageRequest(sticker.mediaUrl, width = 52.dp, height = 52.dp),
                                    contentDescription = sticker.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(52.dp)
                                )
                            } else {
                                Text(sticker.emoji, fontSize = 32.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

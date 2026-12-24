package co.znxdnd.echotalk.data.list

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val DEFAULT_HISTORY_PAGE_SIZE = 50
const val DEFAULT_PAGING_PREFETCH_OFFSET = 10

data class ListDiff(val added: List<String>, val removed: List<String>)

fun diffIds(old: List<String>, new: List<String>): ListDiff {
    val oldSet = old.toSet()
    val newSet = new.toSet()
    return ListDiff(
        added = new.filter { it !in oldSet },
        removed = old.filter { it !in newSet }
    )
}

fun shouldLoadOlderPage(
    lastVisibleIndex: Int,
    totalCount: Int,
    hasMore: Boolean,
    loadingOlder: Boolean,
    prefetchOffset: Int = DEFAULT_PAGING_PREFETCH_OFFSET
): Boolean = hasMore && !loadingOlder && totalCount > 0 && lastVisibleIndex >= totalCount - prefetchOffset

fun <T> computeUnreadTotal(items: List<T>, unreadSelector: (T) -> Int): Int =
    items.sumOf(unreadSelector).coerceAtLeast(0)

suspend fun <T> sortInBackground(
    items: List<T>,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    timestampSelector: (T) -> Long
): List<T> = withContext(dispatcher) {
    items.sortedBy(timestampSelector)
}

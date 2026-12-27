package com.novel.book.app.presentation.screens

import com.novel.book.app.engine.extensions.NovelBookBulkMode
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookRepoItem
import com.novel.book.app.engine.extensions.novelBookRepoBatchItemsFromMatches
import java.util.TreeMap

internal enum class CatalogFilterTab { ALL, MISSING, UPDATABLE, INSTALLED, ADDON, WEB_NOVEL }

/** Page-local, bounded memoization. Never holds snapshots outside the open catalog. */
internal class CatalogRepoCache(private val capacity: Int = 6) {
    private val repos = LinkedHashMap<String, CatalogRepoData>(capacity, 0.75f, true)

    fun get(repoUrl: String, items: List<NovelBookRepoItem>, installed: List<NovelBookExtension>): CatalogRepoData {
        val current = repos[repoUrl]
        if (current != null && current.rawItems == items && current.installed == installed) return current
        return CatalogRepoData(repoUrl, items, installed).also {
            repos[repoUrl] = it
            if (repos.size > capacity) repos.remove(repos.entries.first().key)
        }
    }
}

/** Candidate index only: the original policy still decides every match. */
internal class CatalogInstalledIndex(private val installed: List<NovelBookExtension>) {
    private val byPath = HashMap<String, MutableList<Int>>()
    private val byName = TreeMap<String, MutableList<Int>>(String.CASE_INSENSITIVE_ORDER)

    init {
        installed.forEachIndexed { index, extension ->
            val path = extension.sourceZipUrl.trim()
            if (path.isNotBlank()) byPath.getOrPut(path) { ArrayList() }.add(index)
            byName.getOrPut(extension.metadata.name) { ArrayList() }.add(index)
        }
    }

    fun matches(item: NovelBookRepoItem): List<NovelBookExtension> {
        // The policy accepts either exact nonblank archive URL or a name
        // match. Merge both buckets in original order, retaining ambiguity.
        val candidates = (byPath[item.path.trim()].orEmpty() + byName[item.name].orEmpty())
            .distinct().sorted()
        return candidates.map { installed[it] }.filter { NovelBookExtensionPolicy.matchesRepoItem(it, item) }
    }
}

internal class CatalogRepoData(
    private val repoUrl: String,
    val rawItems: List<NovelBookRepoItem>,
    val installed: List<NovelBookExtension>,
) {
    // Preserve the original identity policy, including multiple matches and duplicate
    // paths. Matching once per distinct row replaces the previous five full scans.
    private val matches = CatalogInstalledIndex(installed).let { index ->
        rawItems.distinct().associateWith(index::matches)
    }
    val installedByPath = rawItems.associate { it.path to matches.getValue(it).firstOrNull() }
    val installedCount = installedByPath.values.count { it != null }
    val addonCount = rawItems.count(::isAddonCatalogItem)
    private val versionOrdered = rawItems.sortedByDescending { it.version }
    private fun batch(mode: NovelBookBulkMode, failedPaths: Set<String> = emptySet()) =
        novelBookRepoBatchItemsFromMatches(versionOrdered, mode, failedPaths) { matches.getValue(it) }

    private val baseBatches = NovelBookBulkMode.entries
        .filter { it != NovelBookBulkMode.RETRY_FAILED }
        .associateWith { batch(it) }
    private val updatePaths = baseBatches.getValue(NovelBookBulkMode.UPDATE).mapTo(HashSet()) { it.path }
    private var lastFailedPaths: Set<String>? = null
    private var lastBatches = baseBatches

    // Error messages themselves don't affect eligibility. Retry only changes when
    // the failed-path set changes; the other three plans are unchanged.
    fun batches(failedPaths: Set<String>): Map<NovelBookBulkMode, List<NovelBookRepoItem>> {
        if (lastFailedPaths != failedPaths) {
            lastFailedPaths = failedPaths.toSet()
            lastBatches = baseBatches + (NovelBookBulkMode.RETRY_FAILED to batch(NovelBookBulkMode.RETRY_FAILED, failedPaths))
        }
        return lastBatches
    }

    private data class FilterKey(val tab: CatalogFilterTab, val query: String, val recentFirst: Boolean)
    private val filtered = LinkedHashMap<FilterKey, CatalogSelection>(8, 0.75f, true)

    fun select(tab: CatalogFilterTab, query: String, recentFirst: Boolean): CatalogSelection {
        val key = FilterKey(tab, query.trim().lowercase(), recentFirst)
        filtered[key]?.let { return it }
        val items = filterAndSortCatalogItems(rawItems, installedByPath, tab, key.query, recentFirst, updatePaths)
        val keys = catalogItemKeys(repoUrl, items)
        return CatalogSelection(items, keys).also {
            filtered[key] = it
            if (filtered.size > 8) filtered.remove(filtered.entries.first().key)
        }
    }
}

internal class CatalogSelection(val items: List<NovelBookRepoItem>, val keys: List<String>) {
    private val indexByKey = keys.withIndex().associate { it.value to it.index }

    /** Header-only viewport starts at row zero; otherwise fetch strictly after visible rows. */
    fun prefetchStart(lastVisibleKey: Any?): Int? =
        when (lastVisibleKey) {
            "catalog_controls" -> 0
            is String -> indexByKey[lastVisibleKey]?.plus(1)
            else -> null
        }

    fun upcoming(start: Int): List<NovelBookRepoItem> =
        items.subList(start.coerceIn(0, items.size), (start.coerceIn(0, items.size) + 8).coerceAtMost(items.size))
}

internal fun catalogItemKeys(repoPrefix: String, filteredItems: List<NovelBookRepoItem>): List<String> {
    val seenKeys = HashMap<String, Int>(filteredItems.size)
    val stableKeys = ArrayList<String>(filteredItems.size)
    for (item in filteredItems) {
        val base = "repo_item_${repoPrefix}_${item.path}"
        val dup = seenKeys[base] ?: 0
        seenKeys[base] = dup + 1
        stableKeys.add(if (dup == 0) base else "${base}_$dup")
    }
    return stableKeys
}

internal fun filterAndSortCatalogItems(
    rawItems: List<NovelBookRepoItem>,
    installedByPath: Map<String, NovelBookExtension?>,
    selectedTab: CatalogFilterTab,
    filterQuery: String,
    recentFirst: Boolean = false,
    eligibleUpdatePaths: Set<String>? = null,
): List<NovelBookRepoItem> {
    val k = filterQuery.trim().lowercase()
    return rawItems.withIndex().filter { (_, item) ->
        val installed = installedByPath[item.path]
        val tabMatch = when (selectedTab) {
            CatalogFilterTab.ALL -> true
            CatalogFilterTab.MISSING -> installed == null
            CatalogFilterTab.INSTALLED -> installed != null
            CatalogFilterTab.ADDON -> isAddonCatalogItem(item)
            CatalogFilterTab.WEB_NOVEL -> !isAddonCatalogItem(item)
            CatalogFilterTab.UPDATABLE -> eligibleUpdatePaths?.contains(item.path) ?:
                (installed != null && item.version > installed.metadata.version)
        }
        if (!tabMatch) return@filter false
        if (k.isBlank()) return@filter true
        item.name.lowercase().contains(k) ||
            item.author.lowercase().contains(k) ||
            item.source.lowercase().contains(k) ||
            item.description.lowercase().contains(k)
    }.let { matched ->
        when {
            recentFirst -> matched.sortedWith(
                compareByDescending<IndexedValue<NovelBookRepoItem>> { (_, item) -> item.updatedAt }
                    .thenBy { (idx, _) -> idx }
            )
            selectedTab == CatalogFilterTab.ALL -> matched.sortedWith(
                compareBy<IndexedValue<NovelBookRepoItem>> { (_, item) ->
                    val inst = installedByPath[item.path]
                    when {
                        (eligibleUpdatePaths?.contains(item.path) ?: (inst != null && item.version > inst.metadata.version)) -> 0
                        inst == null -> 1
                        else -> 2
                    }
                }.thenByDescending { (_, item) -> item.updatedAt }
                    .thenBy { (idx, _) -> idx }
            )
            else -> matched
        }
    }.map { it.value }
}

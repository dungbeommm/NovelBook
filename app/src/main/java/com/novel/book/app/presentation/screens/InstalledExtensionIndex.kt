package com.novel.book.app.presentation.screens

import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookMahoaCodec
import com.novel.book.app.engine.extensions.NovelBookRepoItem
import java.util.TreeMap

/** Index inputs: config overrides aren't needed for matching and are read live by each row. */
internal data class InstalledExtensionIndexInput(
    val installed: List<NovelBookExtension>,
    val repos: Map<String, List<NovelBookRepoItem>>,
    val videoUnlocked: Boolean,
    // The first matching repo/item in the original traversal determines classification.
    val repoOrder: List<String> = repos.keys.toList(),
)

internal data class InstalledExtensionIndex(
    val matches: Map<String, NovelBookRepoItem>,
    val updates: List<NovelBookRepoItem>,
    val groups: Map<InstalledExtensionCategory, List<NovelBookExtension>>,
)

/** One snapshot per PlayerViewModel, used on the main thread; no persistence or shared session state. */
internal class InstalledExtensionIndexCache {
    private var entry: Pair<InstalledExtensionIndexInput, InstalledExtensionIndex>? = null

    fun get(input: InstalledExtensionIndexInput): InstalledExtensionIndex? =
        entry?.takeIf { it.first == input }?.second

    fun put(input: InstalledExtensionIndexInput, index: InstalledExtensionIndex) {
        entry = input to index
    }
}

/** The original matchesRepoItem policy remains authoritative for every candidate. */
internal fun indexInstalledExtensions(input: InstalledExtensionIndexInput): InstalledExtensionIndex {
    val installed = input.installed.filter {
        input.videoUnlocked || !NovelBookExtensionPolicy.isVideoType(it.metadata.type)
    }
    val items = input.repoOrder.flatMap { repo ->
        if (!input.videoUnlocked && repo.equals(NovelBookMahoaCodec.VIDEO_CATALOG, ignoreCase = true)) emptyList()
        else input.repos[repo].orEmpty().filter {
            input.videoUnlocked || !NovelBookExtensionPolicy.isVideoType(it.type)
        }
    }
    val byPath = HashMap<String, MutableList<Int>>()
    val byName = TreeMap<String, MutableList<Int>>(String.CASE_INSENSITIVE_ORDER)
    items.forEachIndexed { order, item ->
        val path = item.path.trim()
        if (path.isNotBlank()) byPath.getOrPut(path) { ArrayList() }.add(order)
        byName.getOrPut(item.name) { ArrayList() }.add(order)
    }

    val matches = mutableMapOf<String, NovelBookRepoItem>()
    val updates = buildList {
        for (extension in installed) {
            // An eligible match must have either the exact nonblank archive path or
            // a case-insensitive name. Preserve every candidate and original order.
            val candidates = (byPath[extension.sourceZipUrl.trim()].orEmpty() +
                byName[extension.metadata.name].orEmpty()).distinct().sorted()
            for (order in candidates) {
                val item = items[order]
                if (!NovelBookExtensionPolicy.matchesRepoItem(extension, item)) continue
                matches.putIfAbsent(extension.id, item)
                if (item.version > extension.metadata.version) {
                    add(item)
                    break
                }
            }
        }
    }
    val groups = installed.sortedWith(
        compareByDescending<NovelBookExtension> { extension ->
            matches[extension.id]?.version?.let { it > extension.metadata.version } == true
        }.thenBy { it.metadata.name.lowercase() },
    ).groupBy { InstalledExtensionCategory.classify(it, matches[it.id]) }
    return InstalledExtensionIndex(matches, updates, groups)
}

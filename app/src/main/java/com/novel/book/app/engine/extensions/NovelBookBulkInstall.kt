package com.novel.book.app.engine.extensions

import java.util.Locale

/** Plan a catalog batch independently of search or sort UI. Never update an installed item. */
internal fun missingNovelBookRepoItems(
    items: List<NovelBookRepoItem>,
    installed: List<NovelBookExtension>,
): List<NovelBookRepoItem> {
    val chosenPaths = HashSet<String>()
    val chosenIds = HashSet<String>()
    return items.sortedByDescending { it.version }.filter { item ->
        val path = item.path.trim()
        val host = NovelBookExtensionPolicy.normalizeHost(item.source)
        val name = item.name.trim().lowercase(Locale.ROOT)
        // Match the installer's archive-path/host/name identity seed. Do not
        // merge unrelated extensions from one domain or author.
        val idSeed = listOf(host.ifBlank { name }, name, path.lowercase(Locale.ROOT)).joinToString("|")
        path.isNotBlank() && NovelBookExtensionPolicy.isSupportedType(item.type) &&
            installed.none { NovelBookExtensionPolicy.matchesRepoItem(it, item) } &&
            path !in chosenPaths && idSeed !in chosenIds &&
            chosenPaths.add(path) && chosenIds.add(idSeed)
    }
}

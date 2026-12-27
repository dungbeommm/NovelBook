package com.novel.book.app.engine.extensions

import java.util.Locale

enum class NovelBookBulkMode { MISSING, UPDATE, COMBINED, RETRY_FAILED }

/** Match the same installation identity policy as catalog rows and installer. */
internal fun NovelBookBulkMode.accepts(matches: List<NovelBookExtension>, version: Int): Boolean =
    when (this) {
        NovelBookBulkMode.MISSING -> matches.isEmpty()
        NovelBookBulkMode.UPDATE -> matches.size == 1 && version > matches.single().metadata.version
        NovelBookBulkMode.COMBINED, NovelBookBulkMode.RETRY_FAILED ->
            matches.isEmpty() || (matches.size == 1 && version > matches.single().metadata.version)
    }

/** Ignore cosmetic refresh fields; consent applies to the same archive, version and identity. */
internal fun NovelBookRepoItem.sameBatchArchive(other: NovelBookRepoItem): Boolean =
    path == other.path && repoUrl == other.repoUrl && version == other.version &&
        name == other.name && author == other.author && source == other.source && type == other.type &&
        mahoaMethod == other.mahoaMethod && mahoaPadBits == other.mahoaPadBits &&
        mahoaSha256.equals(other.mahoaSha256, ignoreCase = true)

/** Plan a catalog batch independent of search/sort. Never update equal/newer or ambiguous installs. */
internal fun novelBookRepoBatchItems(
    items: List<NovelBookRepoItem>,
    installed: List<NovelBookExtension>,
    mode: NovelBookBulkMode,
    failedPaths: Set<String> = emptySet(),
): List<NovelBookRepoItem> = novelBookRepoBatchItemsFromMatches(
    items.sortedByDescending { it.version }, mode, failedPaths,
) { item -> installed.filter { NovelBookExtensionPolicy.matchesRepoItem(it, item) } }

/**
 * Catalog presentation may already know every matching install. Reuse that immutable
 * snapshot and the version-ordered rows without changing the actual installer policy.
 */
internal fun novelBookRepoBatchItemsFromMatches(
    versionOrderedItems: List<NovelBookRepoItem>,
    mode: NovelBookBulkMode,
    failedPaths: Set<String> = emptySet(),
    matchingInstalls: (NovelBookRepoItem) -> List<NovelBookExtension>,
): List<NovelBookRepoItem> {
    val chosenPaths = HashSet<String>()
    val chosenIds = HashSet<String>()
    return versionOrderedItems.filter { item ->
        val path = item.path.trim()
        val host = NovelBookExtensionPolicy.normalizeHost(item.source)
        val name = item.name.trim().lowercase(Locale.ROOT)
        val matches = matchingInstalls(item)
        val idSeed = matches.singleOrNull()?.let { "installed:${it.id}" }
            ?: listOf(host.ifBlank { name }, name, path.lowercase(Locale.ROOT)).joinToString("|")
        path.isNotBlank() && NovelBookExtensionPolicy.isSupportedType(item.type) &&
            (mode != NovelBookBulkMode.RETRY_FAILED || item.path in failedPaths) &&
            mode.accepts(matches, item.version) &&
            path !in chosenPaths && idSeed !in chosenIds &&
            chosenPaths.add(path) && chosenIds.add(idSeed)
    }
}

internal fun missingNovelBookRepoItems(
    items: List<NovelBookRepoItem>,
    installed: List<NovelBookExtension>,
): List<NovelBookRepoItem> = novelBookRepoBatchItems(items, installed, NovelBookBulkMode.MISSING)

internal fun bulkArchiveVersionMatches(
    catalogVersion: Int,
    effectiveVersion: Int,
    declaredVersion: Int?,
    updating: Boolean,
    verifiedCatalogHash: Boolean,
): Boolean = effectiveVersion == catalogVersion &&
    (if (declaredVersion != null) declaredVersion == catalogVersion else !updating || verifiedCatalogHash)

internal data class NovelBookBulkConfirmation(
    val repoUrl: String,
    val item: NovelBookRepoItem,
    val mode: NovelBookBulkMode,
)

internal class NovelBookBulkItemSkipped : Exception()

/** Called within the installer's mutex before downloading and immediately before publishing. */
internal fun NovelBookBulkConfirmation.currentMatches(): List<NovelBookExtension> {
    val snapshot = NovelBookExtensionStore.snapshot()
    val current = snapshot.repoItems[repoUrl].orEmpty().firstOrNull { it.sameBatchArchive(item) }
    if (snapshot.repos.none { it.url == repoUrl } || current == null) {
        error("Gói tiện ích đã thay đổi. Hãy làm mới kho và chọn lại gói.")
    }
    val matches = snapshot.installed.filter { NovelBookExtensionPolicy.matchesRepoItem(it, current) }
    if (!mode.accepts(matches, current.version)) throw NovelBookBulkItemSkipped()
    return matches
}

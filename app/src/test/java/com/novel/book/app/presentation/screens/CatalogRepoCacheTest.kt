package com.novel.book.app.presentation.screens

import com.novel.book.app.engine.extensions.NovelBookBulkMode
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookManifestMetadata
import com.novel.book.app.engine.extensions.NovelBookRepoItem
import com.novel.book.app.engine.extensions.NovelBookScriptMap
import com.novel.book.app.engine.extensions.novelBookRepoBatchItems
import org.junit.Assert.*
import org.junit.Test

class CatalogRepoCacheTest {
    private fun row(name: String, path: String = "https://repo.example/$name.zip", version: Int = 2) =
        NovelBookRepoItem(name = name, path = path, version = version, source = "https://site.example", author = "Author")

    private fun installed(id: String, item: NovelBookRepoItem, version: Int = 1) =
        NovelBookExtension(
            id = id,
            metadata = NovelBookManifestMetadata(name = item.name, version = version, source = item.source, author = item.author),
            scripts = NovelBookScriptMap(),
            installDirPath = "/test/$id",
            sourceZipUrl = item.path,
        )

    @Test fun indexedMatchesEqualPolicyIncludingOrderAndAmbiguity() {
        val item = row("Reader")
        val rows = listOf(item, item.copy(name = "Other"), item.copy(path = ""), item.copy(path = "different.zip"),
            row("i"), row("İ"), row("ı"), row("READER", path = "different.zip"))
        val installs = listOf(
            installed("a", item.copy(path = "different.zip")),
            installed("b", item.copy(name = "Other")),
            installed("c", item.copy(path = "", author = "other")),
            installed("d", row("İ")),
            installed("e", item.copy(source = "")),
        )
        val index = CatalogInstalledIndex(installs)
        for (row in rows) {
            assertEquals(installs.filter { NovelBookExtensionPolicy.matchesRepoItem(it, row) }, index.matches(row))
        }
        assertEquals(listOf("a", "b", "c", "e"), index.matches(item).map { it.id })
    }

    @Test fun retainsVisitedReposAndInvalidatesExactData() {
        val cache = CatalogRepoCache(capacity = 2)
        val item = row("Reader")
        val installs = listOf(installed("reader", item))
        val a = cache.get("a", listOf(item), installs)
        val b = cache.get("b", listOf(row("Other")), installs)
        assertSame(a, cache.get("a", listOf(item), installs.toList()))
        assertSame(b, cache.get("b", listOf(row("Other")), installs))
        val refreshed = cache.get("a", listOf(item.copy(updatedAt = 10L)), installs)
        assertNotSame(a, refreshed)
        val updated = cache.get("a", refreshed.rawItems, listOf(installs[0].copy(metadata = installs[0].metadata.copy(version = 2))))
        assertNotSame(refreshed, updated)
        assertTrue(updated.batches(emptySet()).getValue(NovelBookBulkMode.UPDATE).isEmpty())
        cache.get("c", emptyList(), emptyList())
        assertNotSame(b, cache.get("b", b.rawItems, installs))
    }

    @Test fun batchPlansEqualExistingPolicyAndRetryInvalidates() {
        val old = row("Reader")
        val rows = listOf(old, old.copy(version = 3), row("New"), row("Blank", path = ""))
        val installs = listOf(installed("reader", old))
        val data = CatalogRepoCache().get("repo", rows, installs)
        for (failures in listOf(emptySet(), setOf(old.path), setOf(rows[2].path), emptySet())) {
            val plans = data.batches(failures)
            for (mode in NovelBookBulkMode.entries) {
                assertEquals(novelBookRepoBatchItems(rows, installs, mode, failures), plans.getValue(mode))
            }
            assertSame(plans, data.batches(failures.toSet()))
        }
    }

    @Test fun filterSortAndKeysAreCachedWithIndependentInvalidation() {
        val old = row("Reader")
        val rows = listOf(old, row("New").copy(updatedAt = 10), old.copy(version = 3))
        val data = CatalogRepoCache().get("repo", rows, listOf(installed("reader", old)))
        val all = data.select(CatalogFilterTab.ALL, "", false)
        assertEquals(listOf(rows[0], rows[2], rows[1]), all.items)
        assertSame(all, data.select(CatalogFilterTab.ALL, "  ", false))
        assertEquals(all.keys.size, all.keys.distinct().size)
        assertEquals(listOf(rows[1]), data.select(CatalogFilterTab.MISSING, "", false).items)
        assertEquals(listOf(rows[1], rows[0], rows[2]), data.select(CatalogFilterTab.ALL, "", true).items)
        val searched = data.select(CatalogFilterTab.ALL, "reader", false)
        assertSame(searched, data.select(CatalogFilterTab.ALL, " READER ", false))
        assertEquals(listOf(rows[0], rows[2]), searched.items)
        repeat(9) { data.select(CatalogFilterTab.ALL, "query-$it", false) }
        assertNotSame(all, data.select(CatalogFilterTab.ALL, "", false))
    }

    @Test fun prefetchIsBoundedAndSkipsCurrentVisibleRows() {
        val rows = List(100) { row("Reader $it") }
        val selection = CatalogSelection(rows, catalogItemKeys("repo", rows))
        assertEquals(0, selection.prefetchStart("catalog_controls"))
        assertEquals(8, selection.upcoming(0).size)
        assertEquals(11, selection.prefetchStart(selection.keys[10]))
        assertEquals(rows.subList(11, 19), selection.upcoming(11))
        assertEquals(1, selection.upcoming(99).size)
        assertTrue(selection.upcoming(100).isEmpty())
        assertNull(selection.prefetchStart("stale-key-from-other-repo"))
    }
}

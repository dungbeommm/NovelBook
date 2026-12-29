package com.novel.book.app.engine.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelBookBulkInstallTest {
    private fun repoItem(name: String, url: String, version: Int = 1, type: String = "novel") =
        NovelBookRepoItem(name = name, path = url, version = version, type = type, source = "https://site.example")

    @Test fun missingOnlyNeverUpdatesAndKeepsNewestDuplicate() {
        val installedRow = repoItem("Already installed", "https://repo.example/a.zip", 9)
        val installed = NovelBookExtension(
            id = "a",
            metadata = NovelBookManifestMetadata(name = installedRow.name, version = 1, source = installedRow.source),
            scripts = NovelBookScriptMap(),
            installDirPath = "/test/a",
            sourceZipUrl = installedRow.path,
        )
        val old = repoItem("New reader", "https://repo.example/b.zip", 1)
        val newest = old.copy(version = 2)
        val sameDomainDifferentExtension = repoItem("Other reader", "https://repo.example/c.zip")
        assertEquals(
            listOf(newest, sameDomainDifferentExtension),
            missingNovelBookRepoItems(listOf(installedRow, old, newest, sameDomainDifferentExtension), listOf(installed)),
        )
    }

    @Test fun ignoresUnsupportedAndBlankArchiveButPreservesDifferentReaders() {
        val first = repoItem("Reader A", "https://repo.example/a.zip")
        val second = repoItem("Reader B", "https://repo.example/b.zip")
        val duplicateIdentity = first.copy(path = "https://repo.example/A.zip")
        assertEquals(
            listOf(first, second),
            missingNovelBookRepoItems(
                listOf(first, duplicateIdentity, repoItem("Unsupported", "https://repo.example/x.zip", type = "unknown"),
                    repoItem("No archive", ""), second),
                emptyList(),
            ),
        )
    }
    @Test fun modesOnlyUpdateStrictlyLowerAndRetryEligibleFailures() {
        val missing = repoItem("Missing", "https://repo.example/m.zip", 3)
        val old = repoItem("Old", "https://repo.example/o.zip", 3)
        val equal = repoItem("Equal", "https://repo.example/e.zip", 3)
        val newer = repoItem("Newer", "https://repo.example/n.zip", 3)
        fun installed(item: NovelBookRepoItem, version: Int) = NovelBookExtension(
            id = item.name, metadata = NovelBookManifestMetadata(name = item.name, version = version, source = item.source),
            scripts = NovelBookScriptMap(), installDirPath = "/test/${item.name}", sourceZipUrl = item.path,
        )
        val installed = listOf(installed(old, 2), installed(equal, 3), installed(newer, 4))
        val catalog = listOf(missing, old, equal, newer, old.copy(version = 2))
        assertEquals(listOf(missing), novelBookRepoBatchItems(catalog, installed, NovelBookBulkMode.MISSING))
        assertEquals(listOf(old), novelBookRepoBatchItems(catalog, installed, NovelBookBulkMode.UPDATE))
        assertEquals(listOf(missing, old), novelBookRepoBatchItems(catalog, installed, NovelBookBulkMode.COMBINED))
        assertEquals(listOf(old), novelBookRepoBatchItems(catalog, installed, NovelBookBulkMode.RETRY_FAILED,
            setOf(old.path, newer.path, "https://other-repo.example/foreign.zip")))
    }

    @Test fun deduplicatesUpdatesToSameInstalledIdentityAndSkipsAmbiguousTargets() {
        val old = repoItem("Reader", "https://repo.example/old.zip", 3).copy(author = "Author")
        val new = old.copy(path = "https://repo.example/new.zip", version = 4)
        val installed = NovelBookExtension(
            id = "reader", metadata = NovelBookManifestMetadata(name = old.name, author = old.author, version = 1, source = old.source),
            scripts = NovelBookScriptMap(), installDirPath = "/test/reader", sourceZipUrl = old.path,
        )
        assertEquals(listOf(new), novelBookRepoBatchItems(listOf(old, new), listOf(installed), NovelBookBulkMode.UPDATE))
        assertEquals(emptyList<NovelBookRepoItem>(), novelBookRepoBatchItems(listOf(new),
            listOf(installed, installed.copy(id = "other")), NovelBookBulkMode.UPDATE))
    }

    @Test fun confirmationRejectsChangedArchivesButNotCosmeticRefresh() {
        val item = repoItem("Reader", "https://repo.example/a.zip", 3).copy(repoUrl = "https://repo.example/plugin.json")
        assertTrue(item.sameBatchArchive(item.copy(updatedAt = 5, icon = "new.png")))
        assertFalse(item.sameBatchArchive(item.copy(version = 4)))
        assertFalse(item.sameBatchArchive(item.copy(repoUrl = "https://other.example/plugin.json")))
        assertFalse(item.sameBatchArchive(item.copy(mahoaSha256 = "changed")))
    }

    @Test fun archiveVersionAllowsNormalMissingFallbackButRejectsDowngrade() {
        assertTrue(bulkArchiveVersionMatches(3, 3, null, updating = false, verifiedCatalogHash = false))
        assertTrue(bulkArchiveVersionMatches(3, 3, 3, updating = true, verifiedCatalogHash = false))
        assertTrue(bulkArchiveVersionMatches(3, 3, null, updating = true, verifiedCatalogHash = true))
        assertFalse(bulkArchiveVersionMatches(3, 3, null, updating = true, verifiedCatalogHash = false))
        assertFalse(bulkArchiveVersionMatches(3, 2, 2, updating = true, verifiedCatalogHash = true))
        assertFalse(bulkArchiveVersionMatches(3, 3, 2, updating = true, verifiedCatalogHash = true))
        assertFalse(bulkArchiveVersionMatches(3, 3, -1, updating = false, verifiedCatalogHash = false))
    }

}

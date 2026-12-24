package com.novel.book.app.engine.extensions

import org.junit.Assert.assertEquals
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
}

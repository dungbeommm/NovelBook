package com.novel.book.app.presentation.screens

import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookMahoaCodec
import com.novel.book.app.engine.extensions.NovelBookManifestMetadata
import com.novel.book.app.engine.extensions.NovelBookRepoItem
import com.novel.book.app.engine.extensions.NovelBookScriptMap
import org.junit.Assert.*
import org.junit.Test

class InstalledExtensionIndexTest {
    private fun row(name: String, path: String = "https://repo.example/$name.zip", version: Int = 2) =
        NovelBookRepoItem(name = name, path = path, version = version, author = "Author", source = "https://site.example")

    private fun installed(id: String, item: NovelBookRepoItem, version: Int = 1) =
        NovelBookExtension(
            id = id,
            metadata = NovelBookManifestMetadata(name = item.name, author = item.author,
                source = item.source, version = version, type = item.type),
            scripts = NovelBookScriptMap(),
            installDirPath = "/test/$id",
            sourceZipUrl = item.path,
        )

    @Test fun candidateIndexPreservesFirstMatchAndFirstUpdate() {
        val item = row("Reader")
        val items = listOf(item.copy(version = 1), item.copy(name = "other", version = 4),
            item.copy(path = "", version = 3), item.copy(version = 6), row("i"), row("İ"), row("ı"))
        val installs = listOf(installed("a", item), installed("b", item.copy(path = "different.zip")),
            installed("c", item.copy(path = "", author = "other")), installed("d", row("İ")))
        val input = InstalledExtensionIndexInput(installs, linkedMapOf("r1" to items.take(3), "r2" to items.drop(3)), true)
        val index = indexInstalledExtensions(input)
        for (ext in installs) {
            val matching = items.filter { NovelBookExtensionPolicy.matchesRepoItem(ext, it) }
            assertEquals(matching.firstOrNull(), index.matches[ext.id])
        }
        assertEquals(installs.mapNotNull { ext -> items.firstOrNull { row ->
            row.version > ext.metadata.version && NovelBookExtensionPolicy.matchesRepoItem(ext, row)
        } }, index.updates)
    }

    @Test fun cacheIsBoundedAndInvalidatedByAnyRelevantInput() {
        val item = row("Reader")
        val ext = installed("reader", item)
        val repos = linkedMapOf("a" to listOf(item), "b" to listOf(item.copy(version = 3)))
        val input = InstalledExtensionIndexInput(listOf(ext), repos, true)
        val cache = InstalledExtensionIndexCache()
        val first = indexInstalledExtensions(input)
        cache.put(input, first)
        assertSame(first, cache.get(input.copy(installed = input.installed.toList())))
        assertNull(cache.get(input.copy(videoUnlocked = false)))
        assertNull(cache.get(input.copy(installed = listOf(ext.copy(metadata = ext.metadata.copy(version = 3))))))
        assertNull(cache.get(input.copy(installed = listOf(ext.copy(enabled = false)))))
        assertNull(cache.get(input.copy(installed = emptyList())))
        assertNull(cache.get(InstalledExtensionIndexInput(input.installed, repos + ("a" to listOf(item.copy(version = 4))), true)))
        assertNull(cache.get(InstalledExtensionIndexInput(input.installed, linkedMapOf("b" to repos.getValue("b"), "a" to repos.getValue("a")), true)))
        val locked = input.copy(videoUnlocked = false)
        cache.put(locked, indexInstalledExtensions(locked))
        assertNull(cache.get(input))
    }

    @Test fun lockedVideoNeverAppearsInMatchesGroupsOrUpdates() {
        val title = row("Film").copy(type = "video")
        val reader = row("Reader")
        val input = InstalledExtensionIndexInput(
            listOf(installed("film", title), installed("reader", reader)),
            mapOf("mixed" to listOf(title, reader), NovelBookMahoaCodec.VIDEO_CATALOG to listOf(title)),
            false,
        )
        val locked = indexInstalledExtensions(input)
        assertFalse(locked.matches.containsKey("film"))
        assertFalse(locked.groups.containsKey(InstalledExtensionCategory.VIDEO))
        assertEquals(listOf(reader), locked.updates)
        assertTrue(indexInstalledExtensions(input.copy(videoUnlocked = true)).matches.containsKey("film"))
    }
}

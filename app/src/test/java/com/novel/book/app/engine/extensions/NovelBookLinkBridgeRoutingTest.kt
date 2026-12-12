package com.novel.book.app.engine.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class NovelBookLinkBridgeRoutingTest {

    @Test
    fun dedicatedExtensionTakesPriorityOverLinkBridge() {
        val dir = Files.createTempDirectory("nb_routing_test").toFile()
        try {
            NovelBookExtensionStore.initForDir(dir)
            val extRoot = File(dir, "installed").apply { mkdirs() }
            val dedicatedDir = File(extRoot, "truyenfull").apply { mkdirs() }
            val bridgeDir = File(extRoot, "link_bridge").apply { mkdirs() }

            val dedicated = NovelBookExtension(
                id = "truyenfull_dedicated",
                metadata = NovelBookManifestMetadata(
                    name = "TruyenFull Dedicated",
                    source = "https://truyenfull.vision",
                    regexp = "truyenfull\\.vision/[^/]+/?$",
                    type = "novel",
                ),
                scripts = NovelBookScriptMap(detail = "detail.js", toc = "toc.js", chap = "chap.js"),
                installDirPath = dedicatedDir.absolutePath,
                updatedAt = 1000L,
            )
            val bridge = NovelBookExtension(
                id = "novelbook_link_bridge",
                metadata = NovelBookManifestMetadata(
                    name = "NovelBook Link Bridge",
                    source = "https://ainovelreader.com",
                    regexp = "https?://(?:[\\w-]+\\.)?(?:truyenfull\\.vision|wikicv\\.org|royalroad\\.com)(?:/.*)?$",
                    tag = "link-bridge",
                    type = "novel",
                ),
                scripts = NovelBookScriptMap(detail = "detail.js", toc = "toc.js", chap = "chap.js"),
                installDirPath = bridgeDir.absolutePath,
                updatedAt = 9999L, // Newer than dedicated!
            )

            NovelBookExtensionStore.upsertExtension(dedicated)
            NovelBookExtensionStore.upsertExtension(bridge)

            assertFalse(dedicated.isMultiSiteBridge())
            assertTrue(bridge.isMultiSiteBridge())

            // Dedicated must win for truyenfull.vision even though bridge is newer
            val candidatesTf = NovelBookExtensionStore.findCandidatesForUrl("https://truyenfull.vision/kiem-lai/")
            assertEquals(listOf("truyenfull_dedicated", "novelbook_link_bridge"), candidatesTf.map { it.id })

            // Bridge must match sites with no dedicated extension
            val bestWiki = NovelBookExtensionStore.findForUrl("https://wikicv.org/truyen/test/chuong-1")
            assertEquals("novelbook_link_bridge", bestWiki?.id)

            // Bridge must also act as universal fallback for any unknown HTTP/HTTPS site not in regexp
            val bestUnknown = NovelBookExtensionStore.findForUrl("https://new-novel-site.example/truyen/abc/chuong-1")
            assertEquals("novelbook_link_bridge", bestUnknown?.id)
        } finally {
            dir.deleteRecursively()
        }
    }
}

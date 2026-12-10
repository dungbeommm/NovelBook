package com.novel.book.app.engine.extensions

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Regression test for 2026-11-27: the same lohi2 extension loaded
 * "Thập Nhật Chung Yên" in NovelBook but NovelBook found no adapter for
 * https://lohi2.com/truyen/thap-nhat-chung-yen.
 *
 * Two separate causes are covered here:
 * 1. The "lohi2" extension by B declares source https://truyen.lohi2.com,
 *    while users open https://lohi2.com/truyen/... -- matchesUrl must
 *    accept the parent domain when the extension lives on a subdomain.
 * 2. The "lohi2" extension by Alex declares source https://lohi2.com and
 *    must keep matching it (no regression from fix 1).
 *
 * The stale-Bearer 401 cause (api.lohi2.com returns 200 with no auth but
 * 401 for any expired/invalid Bearer token, and the old HostBridge retry
 * skipped explicit Authorization headers) is fixed in
 * NovelBookHostBridge.defaultHttpExecute and verified live with curl against
 * api.lohi2.com on 2026-11-27; it has no JVM unit test because that path
 * performs real OkHttp requests.
 */
class NovelBookLohi2MatchTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Before
    fun setUp() {
        NovelBookExtensionStore.initForDir(tempFolder.newFolder("novelbook_store"))
    }

    @Test
    fun datBiExtensionOnTruyenSubdomainMatchesLohi2ComStoryUrl() {
        val ext = installLohi2(
            name = "lohi2",
            author = "B",
            source = "https://truyen.lohi2.com",
            regexp = "truyen\\.lohi2\\.com/truyen/[^/?#]+/?$",
        )
        assertTrue(ext.matchesUrl("https://lohi2.com/truyen/thap-nhat-chung-yen"))
        assertNotNull(NovelBookExtensionStore.findForUrl("https://lohi2.com/truyen/thap-nhat-chung-yen"))
        assertNull(NovelBookExtensionStore.findForUrl("https://truyenfull.live/truyen/thap-nhat-chung-yen"))
    }

    @Test
    fun alexsonExtensionOnLohi2ComStillMatches() {
        val ext = installLohi2(
            name = "lohi2",
            author = "Alex",
            source = "https://lohi2.com",
            regexp = "https?://(?:www\\.)?lohi2\\.com/truyen/",
        )
        assertTrue(ext.matchesUrl("https://lohi2.com/truyen/thap-nhat-chung-yen"))
        assertNotNull(NovelBookExtensionStore.findForUrl("https://lohi2.com/truyen/thap-nhat-chung-yen"))
    }

    @Test
    fun resolveStoryUrlPreservesSlugForBroadRegexExtensionsLikeLohi2AndTruyenCv() {
        installLohi2(
            name = "lohi2",
            author = "Alex",
            source = "https://lohi2.com",
            regexp = "https?://(?:www\\.)?lohi2\\.com/truyen/",
        )
        installLohi2(
            name = "[APP] Truyện CV",
            author = "kychi",
            source = "https://truyencv.io",
            regexp = "(www\\.)?truyencv\\.io/.*",
        )
        org.junit.Assert.assertEquals(
            "https://lohi2.com/truyen/thieu-tong",
            com.novel.book.app.model.StoryIds.resolveStoryUrl("https://lohi2.com/truyen/thieu-tong"),
        )
        org.junit.Assert.assertEquals(
            "https://lohi2.com/truyen/thieu-tong",
            com.novel.book.app.model.StoryIds.resolveStoryUrl("https://lohi2.com/truyen/thieu-tong/chuong-1"),
        )
        org.junit.Assert.assertEquals(
            "https://truyencv.io/truyen/vo-dich-thien-menh",
            com.novel.book.app.model.StoryIds.resolveStoryUrl("https://truyencv.io/truyen/vo-dich-thien-menh/"),
        )
    }

    private fun installLohi2(name: String, author: String, source: String, regexp: String): NovelBookExtension {
        val zip = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                fun put(path: String, text: String) {
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(text.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
                put(
                    "plugin.json",
                    """
                    {
                      "metadata": {
                        "name": "$name",
                        "author": "$author",
                        "version": 2,
                        "source": "$source",
                        "regexp": ${JsonPrimitive(regexp)},
                        "type": "novel"
                      },
                      "script": {
                        "detail": "detail.js",
                        "toc": "toc.js",
                        "chap": "chap.js"
                      }
                    }
                    """.trimIndent(),
                )
                put("src/detail.js", "function execute(u) { return Response.success({name:'Thập Nhật Chung Yên'}); }")
                put("src/toc.js", "function execute(u) { return Response.success([]); }")
                put("src/chap.js", "function execute(u) { return Response.success('<p>Hi</p>'); }")
            }
            baos.toByteArray()
        }
        return NovelBookExtensionInstaller.installZipBytesInternal(
            bytes = zip,
            sourceZipUrl = "https://example.com/$author/plugin.zip",
        )
    }
}

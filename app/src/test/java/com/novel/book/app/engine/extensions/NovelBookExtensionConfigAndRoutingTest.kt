package com.novel.book.app.engine.extensions

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.novel.book.app.engine.sources.SiteRegistry
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Regression tests for:
 * 1. NovelBook 1.3.0 dynamic `script.config` (`config.js`) discovery, `hasConfigurableSettings()`,
 *    and `localConfig.getItem(...)` reading saved user settings.
 * 2. Pinned `extensionId` routing in `NovelBookExtensionStore.findForUrl` and
 *    `SiteRegistry.getAdapterForUrl` when multiple extensions share the same domain.
 */
class NovelBookExtensionConfigAndRoutingTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Before
    fun setUp() {
        NovelBookExtensionStore.initForDir(tempFolder.newFolder("novelbook_store"))
    }

    @Test
    fun dynamicConfigScriptIsParsedAndAccessibleViaLocalConfig() = runBlocking {
        val ext = installExtension(
            name = "[APP] Truyện CV",
            author = "Tester",
            source = "https://truyencv.io",
            regexp = "truyencv\\.io/truyen/[^/]+/?$",
            configScript = """
                function execute() {
                    return Response.success([
                        { key: "email", title: "Email", type: "input", description: "Tài khoản đăng nhập" },
                        { key: "password", title: "Mật khẩu", type: "password" },
                        { key: "server", title: "Máy chủ", type: "select", default: "sv1", options: [
                            { title: "Server 1", value: "sv1" },
                            { title: "Server 2", value: "sv2" }
                        ]}
                    ]);
                }
            """.trimIndent(),
            tocScript = """
                function execute(url) {
                    var email = localConfig.getItem("email");
                    var pass = localConfig.getItem("password");
                    if (!email || !pass) {
                        return Response.error("Thiếu email/mật khẩu trong cài đặt");
                    }
                    return Response.success([
                        { name: "Chương 1 (" + email + ")", url: url + "chuong-1/" }
                    ]);
                }
            """.trimIndent(),
            sourceZipUrl = "https://example.com/app-truyencv/plugin.zip",
        )

        assertEquals("config.js", ext.scripts.config)
        assertTrue(ext.hasConfigurableSettings())

        val fields = NovelBookJsEngine.configFields(ext)
        assertEquals(3, fields.size)
        assertEquals("email", fields[0].key)
        assertEquals("password", fields[1].format)
        assertEquals(2, fields[2].options.size)

        NovelBookExtensionStore.setConfigValues(ext.id, mapOf("email" to "user@test.com", "password" to "secret"))
        val chapters = NovelBookJsEngine.toc(ext, "https://truyencv.io/truyen/vo-dich-thien-menh/")
        assertEquals(1, chapters.size)
        assertTrue(chapters.first().name.contains("user@test.com"))
    }

    @Test
    fun pinnedExtensionIdPreventsDomainCollisionBetweenMultipleExtensions() {
        val extA = installExtension(
            name = "A - TruyenCV Web",
            author = "AuthorA",
            source = "https://truyencv.io",
            regexp = "truyencv\\.io/truyen/[^/]+/?$",
            sourceZipUrl = "https://example.com/truyencv-web/plugin.zip",
        )
        val extB = installExtension(
            name = "[APP] Truyện CV",
            author = "AuthorB",
            source = "https://truyencv.io",
            regexp = "truyencv\\.io/truyen/[^/]+/?$",
            sourceZipUrl = "https://example.com/truyencv-app/plugin.zip",
        )

        val storyUrl = "https://truyencv.io/truyen/vo-dich-thien-menh/"
        val resolvedA = NovelBookExtensionStore.findForUrl(storyUrl, preferredExtensionId = extA.id)
        val resolvedB = NovelBookExtensionStore.findForUrl(storyUrl, preferredExtensionId = extB.id)
        assertNotNull(resolvedA)
        assertNotNull(resolvedB)
        assertEquals(extA.id, resolvedA!!.id)
        assertEquals(extB.id, resolvedB!!.id)

        val adapterB = SiteRegistry.getAdapterForUrl(storyUrl, preferredExtensionId = extB.id) as? NovelBookSiteAdapter
        assertNotNull(adapterB)
        assertEquals(extB.id, adapterB!!.extension.id)
    }

    @Test
    fun opaquePageTokensArePassedVerbatimToTocScript() = runBlocking {
        val ext = installExtension(
            name = "OpaquePageExt",
            author = "Tester",
            source = "https://truyencv.io",
            regexp = "truyencv\\.io/truyen/[^/]+/?$",
            pageScript = """function execute(url) { return Response.success(["1", "2"]); }""",
            tocScript = """
                function execute(pageToken) {
                    if (pageToken === "1") {
                        return Response.success([{ name: "Chương 1", url: "https://truyencv.io/truyen/a/chuong-1/" }]);
                    }
                    if (pageToken === "2") {
                        return Response.success([{ name: "Chương 2", url: "https://truyencv.io/truyen/a/chuong-2/" }]);
                    }
                    return Response.error("Unexpected page token: " + pageToken);
                }
            """.trimIndent(),
            sourceZipUrl = "https://example.com/opaque-page/plugin.zip",
        )

        val chapters = NovelBookJsEngine.toc(ext, "https://truyencv.io/truyen/a/")
        assertEquals(2, chapters.size)
        assertEquals("Chương 1", chapters[0].name)
        assertEquals("Chương 2", chapters[1].name)
    }

    @Test
    fun externalHttpUrlIsAllowedForRuntimeFetchWhileLoopbackRemainsBlocked() {
        val safeHttp = NovelBookUrlNormalizer.assertSafeExternalUrl("http://api.example.com/v1/books", allowHttp = true)
        assertEquals("http://api.example.com/v1/books", safeHttp)
        val blocked = runCatching {
            NovelBookUrlNormalizer.assertSafeExternalUrl("http://127.0.0.1:8080/secret", allowHttp = true)
        }.isFailure
        assertTrue(blocked)
    }

    private fun installExtension(
        name: String,
        author: String,
        source: String,
        regexp: String,
        configScript: String? = null,
        pageScript: String? = null,
        tocScript: String = "function execute(u) { return Response.success([]); }",
        sourceZipUrl: String,
    ): NovelBookExtension {
        val configEntry = if (configScript != null) """"config": "config.js",""" else ""
        val pageEntry = if (pageScript != null) """"page": "page.js",""" else ""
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
                        "version": 1,
                        "source": "$source",
                        "regexp": ${JsonPrimitive(regexp)},
                        "type": "novel"
                      },
                      "script": {
                        $configEntry
                        $pageEntry
                        "detail": "detail.js",
                        "toc": "toc.js",
                        "chap": "chap.js"
                      }
                    }
                    """.trimIndent(),
                )
                if (configScript != null) put("src/config.js", configScript)
                if (pageScript != null) put("src/page.js", pageScript)
                put("src/detail.js", "function execute(u) { return Response.success({name:'Vô Địch Thiên Mệnh'}); }")
                put("src/toc.js", tocScript)
                put("src/chap.js", "function execute(u) { return Response.success('<p>Nội dung</p>'); }")
            }
            baos.toByteArray()
        }
        return NovelBookExtensionInstaller.installZipBytesInternal(
            bytes = zip,
            sourceZipUrl = sourceZipUrl,
        )
    }
}

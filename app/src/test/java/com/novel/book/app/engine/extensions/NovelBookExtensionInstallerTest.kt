package com.novel.book.app.engine.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class NovelBookExtensionInstallerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Before
    fun setUp() {
        NovelBookExtensionStore.initForDir(tempFolder.newFolder("novelbook_store"))
    }

    @Test
    fun parsesRepoJsonAndFiltersNonNovelExtensions() {
        val repoJson = """
            {
              "metadata": { "author": "NovelBook", "description": "Repo" },
              "data": [
                {
                  "name": "Bàn Long",
                  "author": "NovelBook",
                  "path": "https://github.com/novelbook-team/novelbook-extensions/blob/master/banlong/plugin.zip",
                  "version": 8,
                  "source": "https://blhvip.vn",
                  "type": "novel",
                  "locale": "vi_VN"
                },
                {
                  "name": "NetTruyen Comic",
                  "author": "NovelBook",
                  "path": "https://example.com/comic.zip",
                  "version": 3,
                  "source": "https://nettruyen.example",
                  "type": "comic"
                },
                {
                  "name": "Trung Văn",
                  "author": "NovelBook",
                  "path": "qidian/plugin.zip",
                  "version": 2,
                  "source": "https://www.qidian.com",
                  "type": "chinese_novel"
                }
              ]
            }
        """.trimIndent()

        val synced = NovelBookExtensionInstaller.syncRepoFromBytes(
            repoUrl = "https://raw.githubusercontent.com/novelbook-team/novelbook-extensions/master/plugin.json",
            bytes = repoJson.toByteArray(Charsets.UTF_8),
        )

        assertEquals(2, synced.items.size)
        assertEquals(1, synced.skippedNonNovelCount)
        assertEquals(
            "https://raw.githubusercontent.com/novelbook-team/novelbook-extensions/master/banlong/plugin.zip",
            synced.items[0].path,
        )
        assertEquals(
            "https://raw.githubusercontent.com/novelbook-team/novelbook-extensions/master/qidian/plugin.zip",
            synced.items[1].path,
        )
        assertEquals(1, NovelBookExtensionStore.snapshot().repos.size)
    }

    @Test
    fun installsValidZipAndMatchesUrlsAndConfigOverrides() {
        val zip = buildZip(
            "plugin.json" to """
                {
                  "metadata": {
                    "name": "Bàn Long",
                    "author": "NovelBook",
                    "version": 8,
                    "source": "https://blhvip.vn",
                    "regexp": "(https?://)?(www\\.)?(banlong\\.vip|blhvip\\.vn)/truyen/[0-9a-z-]+/?",
                    "type": "novel"
                  },
                  "script": {
                    "home": "home.js",
                    "search": "search.js",
                    "detail": "detail.js",
                    "toc": "toc.js",
                    "chap": "chap.js"
                  },
                  "config": {
                    "DOMAIN": { "title": "Domain", "default": "https://blhvip.vn", "mode": "input", "format": "text" }
                  }
                }
            """.trimIndent(),
            "src/config.js" to "let BASE_URL = 'https://blhvip.vn';",
            "src/home.js" to "function execute() { return Response.success([]); }",
            "src/search.js" to "function execute(k,p) { return Response.success([]); }",
            "src/detail.js" to "function execute(u) { return Response.success({name:'A'}); }",
            "src/toc.js" to "function execute(u) { return Response.success([]); }",
            "src/chap.js" to "function execute(u) { return Response.success('<p>Hi</p>'); }",
            "icon.png" to "png",
        )

        val ext = NovelBookExtensionInstaller.installZipBytesInternal(
            bytes = zip,
            sourceZipUrl = "https://raw.githubusercontent.com/novelbook-team/novelbook-extensions/master/banlong/plugin.zip",
        )

        assertTrue(ext.hasLocalIcon)
        assertEquals("blhvip.vn", ext.effectiveDomain())
        assertNotNull(NovelBookExtensionStore.findForUrl("https://blhvip.vn/truyen/ban-long"))
        assertNotNull(NovelBookExtensionStore.findForUrl("https://banlong.vip/truyen/ban-long/chuong-1"))

        NovelBookExtensionStore.setConfigValues(ext.id, mapOf("DOMAIN" to "https://mirror.blhvip.example"))
        assertNotNull(NovelBookExtensionStore.findForUrl("https://mirror.blhvip.example/truyen/test"))

        NovelBookExtensionStore.setEnabled(ext.id, false)
        assertNull(NovelBookExtensionStore.findForUrl("https://blhvip.vn/truyen/ban-long"))

        NovelBookExtensionStore.removeExtension(ext.id)
        assertFalse(File(ext.installDirPath).exists())
        assertTrue(NovelBookExtensionStore.allExtensions().isEmpty())
    }

    @Test
    fun rejectsZipSlipAndEncryptedAndNonNovelPackages() {
        val slipZip = buildZip(
            "../../evil.txt" to "pwned",
            "plugin.json" to "{}",
        )
        val slipErr = runCatching { NovelBookExtensionInstaller.installZipBytesInternal(slipZip) }
        assertTrue(slipErr.isFailure)

        val encryptedZip = buildZip(
            "plugin.json" to """
                {
                  "metadata": { "name": "Encrypted", "source": "https://a.example", "type": "novel", "encrypt": true },
                  "script": { "detail": "detail.js", "chap": "chap.js" }
                }
            """.trimIndent(),
            "src/detail.js" to "encrypted",
            "src/chap.js" to "encrypted",
        )
        val encErr = runCatching { NovelBookExtensionInstaller.installZipBytesInternal(encryptedZip) }
        assertTrue(encErr.isFailure)
        assertTrue(encErr.exceptionOrNull()?.message.orEmpty().contains("mã hoá"))

        val comicZip = buildZip(
            "plugin.json" to """
                {
                  "metadata": { "name": "Comic", "source": "https://a.example", "type": "comic" },
                  "script": { "detail": "detail.js", "chap": "chap.js" }
                }
            """.trimIndent(),
            "src/detail.js" to "function execute() {}",
            "src/chap.js" to "function execute() {}",
        )
        val comicErr = runCatching { NovelBookExtensionInstaller.installZipBytesInternal(comicZip) }
        assertTrue(comicErr.isFailure)
    }

    @Test
    fun setsDefaultRegistryUrlHandlesBareHostsAndRegexpMirrorChapters() {
        val customRegistry = """
            {
              "metadata": {
                "catalog_version": "aa910efc287dcd60",
                "name": "NovelBook_TruyenViet",
                "author": "user_3a554b",
                "version": 1,
                "totalItems": 2
              },
              "data": [
                {
                  "name": "Mộng Truyện",
                  "author": "NovelBook",
                  "path": "https://raw.githubusercontent.com/novelbook-team/novelbook-ext/main/MongTruyen/plugin.zip",
                  "version": 2,
                  "source": "mongtruyen.com",
                  "type": "novel",
                  "locale": "vi_VN"
                }
              ]
            }
        """.trimIndent()
        val synced = NovelBookExtensionInstaller.syncRepoFromBytes(
            "https://example.com/registry/novelbook.json",
            customRegistry.toByteArray(Charsets.UTF_8),
        )
        assertEquals("NovelBook_TruyenViet", synced.repo.name)
        assertEquals(1, synced.items.size)

        val bareZip = buildZip(
            "plugin.json" to """
                {
                  "metadata": {
                    "name": "Mộng Truyện",
                    "version": 2,
                    "source": "mongtruyen.com",
                    "regexp": "(www\\.)?(mongtruyen\\.com|mongtruyen\\.org)/[^/?#]+/?$",
                    "type": "novel"
                  },
                  "script": { "detail": "detail.js", "toc": "toc.js", "chap": "chap.js" }
                }
            """.trimIndent(),
            "src/detail.js" to "function execute(u){return Response.success({name:'Test'});}",
            "src/toc.js" to "function execute(u){return Response.success([]);}",
            "src/chap.js" to "function execute(u){return Response.success('<p>Hi</p>');}",
        )
        val ext = NovelBookExtensionInstaller.installZipBytesInternal(bareZip)
        assertEquals("https://mongtruyen.com", ext.effectiveSourceUrl())
        assertEquals("mongtruyen.com", ext.effectiveDomain())
        // Matches both bare source host AND chapter URLs on mirror domains listed in regexp
        assertNotNull(NovelBookExtensionStore.findForUrl("https://mongtruyen.com/truyen-test/chuong-1"))
        assertNotNull(NovelBookExtensionStore.findForUrl("https://mongtruyen.org/truyen-test/chuong-2"))
    }

    private fun buildZip(vararg files: Pair<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, content) in files) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}

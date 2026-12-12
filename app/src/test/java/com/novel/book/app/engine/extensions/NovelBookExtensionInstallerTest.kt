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
                  "name": "Unsupported Audio Book",
                  "author": "NovelBook",
                  "path": "https://example.com/comic.zip",
                  "version": 3,
                  "source": "https://nettruyen.example",
                  "type": "audiobook"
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
    fun encryptedTtsInstallUsesCurrentCatalogMetadataForReplacedZip() {
        val stale = NovelBookRepoItem(
            name = "TikTok TTS",
            path = "https://example.com/tts.mahoa.txt",
            type = "tts",
            mahoaMethod = "bytes",
            mahoaPadBits = 2,
            mahoaSha256 = "a".repeat(64),
        )
        val current = stale.copy(version = 2, mahoaPadBits = 4, mahoaSha256 = "b".repeat(64))
        val other = current.copy(path = "https://example.com/other.mahoa.txt")

        assertEquals(current, NovelBookExtensionInstaller.currentMahoaCatalogItem(stale.path, listOf(other, current)))
        assertTrue(runCatching {
            NovelBookExtensionInstaller.currentMahoaCatalogItem(stale.path, listOf(other))
        }.exceptionOrNull() is IllegalStateException)
        assertTrue(runCatching {
            NovelBookExtensionInstaller.currentMahoaCatalogItem(stale.path, listOf(current.copy(mahoaSha256 = "")))
        }.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun encryptedStoryInstallUsesUpdatedMetadataForTheSameArchive() {
        val path = "https://example.com/Truy%E1%BB%87nCV.zip.mahoa.txt"
        val repo = NovelBookMahoaCodec.TRUYEN_CHU_CATALOG_URL
        val fresh = NovelBookExtensionInstaller.parseRepoJson(repo, """
            {"encoded":true,"items":[
                {"name":"Truyện CV","type":"novel","download_link":"$path",
                 "method":"bytes","version":4,"pad_bits":1,"sha256":"${"a".repeat(64)}"}
            ]}
        """.trimIndent()).items
        val item = NovelBookExtensionInstaller.currentMahoaCatalogItem(path, fresh)

        assertEquals(4, item.version)
        assertEquals(1, item.mahoaPadBits)
        assertEquals("a".repeat(64), item.mahoaSha256)
        assertEquals(repo, item.repoUrl)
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
    fun rejectsZipSlipEncryptedAndUnsupportedPackages() {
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

        val unsupportedZip = buildZip(
            "plugin.json" to """
                {
                  "metadata": { "name": "Audiobook", "source": "https://a.example", "type": "audiobook" },
                  "script": { "detail": "detail.js", "chap": "chap.js" }
                }
            """.trimIndent(),
            "src/detail.js" to "function execute() {}",
            "src/chap.js" to "function execute() {}",
        )
        val unsupportedErr = runCatching { NovelBookExtensionInstaller.installZipBytesInternal(unsupportedZip) }
        assertTrue(unsupportedErr.isFailure)
    }

    @Test
    fun installsComicAndVoiceExtensionsWithTheirOwnScripts() {
        val comic = NovelBookExtensionInstaller.installZipBytesInternal(buildZip(
            "plugin.json" to """{"metadata":{"name":"Comic","source":"https://comic.example","type":"comic"},
                "script":{"detail":"detail.js","chap":"chap.js"}}""".trimIndent(),
            "src/detail.js" to "function execute() {}",
            "src/chap.js" to "function execute() {}",
        ))
        assertTrue(NovelBookExtensionPolicy.isComicType(comic.metadata.type))

        val voice = NovelBookExtensionInstaller.installZipBytesInternal(buildZip(
            "plugin.json" to """{"metadata":{"name":"Voice","source":"https://voice.example","type":"tts"},
                "script":{"voice":"voice.js","tts":"tts.js"},
                "config":{"preload_parallel":false,"max_length":120}}""".trimIndent(),
            "src/voice.js" to "function execute() {}",
            "src/tts.js" to "function execute() {}",
        ))
        assertTrue(NovelBookExtensionPolicy.isTtsType(voice.metadata.type))
        assertEquals(120, voice.ttsPolicy.maxLength)
        assertEquals(false, voice.ttsPolicy.preloadParallel)
        assertEquals(null, NovelBookExtensionStore.findForUrl("https://voice.example/chapter"))
    }

    @Test
    fun syncsAllFourBuiltInCategoriesAndSkipsOfflineModelsInExtensionList() {
        val codec = NovelBookMahoaCodec
        val fixtureItems = mapOf(
            codec.TRUYEN_CHU_CATALOG_URL to """{"type":"novel","file":"novel.mahoa.txt"}""",
            codec.TRUYEN_TRANH_CATALOG_URL to """{"type":"comic","file":"comic.mahoa.txt"}""",
            codec.ENGINE_TTS_CATALOG_URL to """
                {"type":"tts","file":"voice.mahoa.txt"},
                {"type":"tts-model","file":"offline.mahoa.txt"}
            """.trimIndent(),
            codec.MODULE_EXT_CATALOG_URL to "",
        )
        val synced = codec.BUILTIN_CATALOG_REPOS.map { repo ->
            val listing = """{"type":"extensions","encoded":true,"items":[${fixtureItems.getValue(repo.url)}]}"""
            NovelBookExtensionInstaller.syncRepoFromBytes(repo.url, listing.toByteArray())
        }
        assertEquals(listOf("Truyện Chữ", "Truyện Tranh", "Giọng Đọc", "Mở Rộng"), synced.map { it.repo.name })
        assertEquals(listOf("novel", "comic", "tts"), synced.flatMap { it.items }.map { it.type })
        assertTrue(synced.last().items.isEmpty())
        assertEquals(4, NovelBookExtensionStore.snapshot().repos.size)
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

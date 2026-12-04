package com.novel.book.app.engine.extensions

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelBookInstallerHardeningTest {

    private fun buildZip(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, data) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun newStoreDir(prefix: String): File =
        Files.createTempDirectory(prefix).toFile().apply { deleteOnExit() }

    @Test
    fun `allows missing optional scripts when chap and detail exist`() {
        val dir = newStoreDir("novelbook_opt_")
        NovelBookExtensionStore.initForDir(dir)

        val zip = buildZip(
            mapOf(
                "plugin.json" to """
                    {
                      "metadata": {
                        "name": "webtruyendich",
                        "author": "longvuu",
                        "version": 1,
                        "source": "https://webtruyendich.com/",
                        "type": "novel"
                      },
                      "script": {
                        "home": "home.js",
                        "search": "search.js",
                        "detail": "detail.js",
                        "toc": "toc.js",
                        "chap": "chap.js"
                      }
                    }
                """.trimIndent().toByteArray(Charsets.UTF_8),
                "src/detail.js" to "function execute(url){return Response.success({});}".toByteArray(),
                "src/toc.js" to "function execute(url){return Response.success([]);}".toByteArray(),
                "src/chap.js" to "function execute(url){return Response.success('ok');}".toByteArray(),
            ),
        )

        val ext = NovelBookExtensionInstaller.installZipBytesInternal(
            bytes = zip,
            sourceZipUrl = "https://raw.githubusercontent.com/novelbook-team/novelbook-extensions/master/webtruyendich/plugin.zip",
        )
        assertEquals("chap.js", ext.scripts.chap)
        assertEquals("detail.js", ext.scripts.detail)
        assertEquals("toc.js", ext.scripts.toc)
        assertNull(ext.scripts.search)
        assertNull(ext.scripts.home)
        assertTrue(NovelBookExtensionStore.searchableExtensions().none { it.id == ext.id })
    }

    @Test
    fun `supports utf8 bom, gen script, suggests typo, and macosx noise`() {
        val dir = newStoreDir("novelbook_bom_")
        NovelBookExtensionStore.initForDir(dir)

        val manifestWithBom = "\uFEFF" + """
            {
              "metadata": {
                "name": "Si Truyện CV",
                "author": "Klein",
                "version": 3,
                "source": "https://sitruyencv.com",
                "language": "javascript",
                "type": "novel"
              },
              "script": {
                "home": "home.js",
                "gen": "gen.js",
                "suggests": "suggest.js",
                "detail": "detail.js",
                "toc": "toc.js",
                "chap": "chap.js"
              }
            }
        """.trimIndent()

        val zip = buildZip(
            mapOf(
                "__MACOSX/._plugin.json" to byteArrayOf(0, 1, 2),
                "plugin.json" to manifestWithBom.toByteArray(Charsets.UTF_8),
                "src/home.js" to "function execute(){return Response.success([]);}".toByteArray(),
                "src/gen.js" to "function execute(url){return Response.success([]);}".toByteArray(),
                "src/suggest.js" to "function execute(q){return Response.success([]);}".toByteArray(),
                "src/detail.js" to "function execute(url){return Response.success({});}".toByteArray(),
                "src/toc.js" to "function execute(url){return Response.success([]);}".toByteArray(),
                "src/chap.js" to "function execute(url){return Response.success('ok');}".toByteArray(),
            ),
        )

        val ext = NovelBookExtensionInstaller.installZipBytesInternal(
            bytes = zip,
            sourceZipUrl = "https://raw.githubusercontent.com/novelbook-team/novelbook-ext-a/main/Sitruyen/plugin.zip",
        )
        assertEquals("Si Truyện CV", ext.metadata.name)
        assertEquals("suggest.js", ext.scripts.suggest)
        assertTrue(File(ext.installDirPath, "src/gen.js").isFile)
    }

    @Test
    fun `rejects encrypted package with clear encrypt=true message`() {
        val dir = newStoreDir("novelbook_enc_")
        NovelBookExtensionStore.initForDir(dir)

        val zip = buildZip(
            mapOf(
                "plugin.json" to """
                    {
                      "metadata": {
                        "name": "Tinh Linh",
                        "author": "Đường đen",
                        "version": 6,
                        "source": "https://tinhlinh.com",
                        "encrypt": true,
                        "type": "novel"
                      },
                      "script": { "detail": "detail.js", "toc": "toc.js", "chap": "chap.js" }
                    }
                """.trimIndent().toByteArray(Charsets.UTF_8),
                "src/chap.js" to "encrypted".toByteArray(),
            ),
        )

        val err = runCatching {
            NovelBookExtensionInstaller.installZipBytesInternal(zip)
        }.exceptionOrNull()
        assertTrue(err is IllegalStateException)
        assertTrue(err!!.message.orEmpty().contains("encrypt=true"))
    }

    @Test
    fun `same host different authors keep distinct ids and do not falsely match in catalog`() {
        val dir = newStoreDir("novelbook_dup_")
        NovelBookExtensionStore.initForDir(dir)

        fun simpleZip(name: String, author: String, ver: Int, source: String): ByteArray = buildZip(
            mapOf(
                "plugin.json" to """
                    {
                      "metadata": { "name": "$name", "author": "$author", "version": $ver, "source": "$source", "type": "novel" },
                      "script": { "detail": "detail.js", "toc": "toc.js", "chap": "chap.js" }
                    }
                """.trimIndent().toByteArray(Charsets.UTF_8),
                "src/detail.js" to "function execute(){return Response.success({});}".toByteArray(),
                "src/toc.js" to "function execute(){return Response.success([]);}".toByteArray(),
                "src/chap.js" to "function execute(){return Response.success('ok');}".toByteArray(),
            ),
        )

        val urlAiV2 = "https://raw.githubusercontent.com/novelbook-team/novelbook-ext-b/main/truyendichaitop/plugin.zip"
        val urlAiV3 = "https://raw.githubusercontent.com/novelbook-team/novelbook-ext-c/main/zip/truyendichai.com.zip"
        val urlComNguoiV6 = "https://raw.githubusercontent.com/novelbook-team/novelbook-ext-d/main/comnguoi/plugin.zip"
        val urlComNguoiV8 = "https://raw.githubusercontent.com/Ivan1hai/ext/main/comnguoi/plugin.zip"

        val extAiV2 = NovelBookExtensionInstaller.installZipBytesInternal(
            simpleZip("Truyện Dịch AI", "kychi", 2, "https://truyendichai.top"),
            sourceZipUrl = urlAiV2,
        )
        val extComNguoiV8 = NovelBookExtensionInstaller.installZipBytesInternal(
            simpleZip("Cơm Nguội Novel", "ivanzzz", 8, "https://comnguoinovel.com"),
            sourceZipUrl = urlComNguoiV8,
        )
        val extComNguoiFree = NovelBookExtensionInstaller.installZipBytesInternal(
            simpleZip("Truyện dịch miễn phí", "mizhm", 17, "https://comnguoinovel.com"),
            sourceZipUrl = "https://raw.githubusercontent.com/mizhm/ext/main/comnguoi/plugin.zip",
        )

        assertNotEquals(extComNguoiV8.id, extComNguoiFree.id)
        assertEquals(3, NovelBookExtensionStore.allExtensions().size)

        val repoAiV2 = NovelBookRepoItem(
            name = "Truyện Dịch AI",
            author = "kychi",
            version = 2,
            path = urlAiV2,
            source = "https://truyendichai.top",
        )
        val repoAiV3 = NovelBookRepoItem(
            name = "Truyện Dịch AI",
            author = "Will Sun",
            version = 3,
            path = urlAiV3,
            source = "https://truyendichai.com",
        )
        val repoComNguoiV6 = NovelBookRepoItem(
            name = "Cơm Nguội Novel",
            author = "Alex",
            version = 6,
            path = urlComNguoiV6,
            source = "https://comnguoinovel.com",
        )

        assertTrue(NovelBookExtensionPolicy.matchesRepoItem(extAiV2, repoAiV2))
        assertFalse(NovelBookExtensionPolicy.matchesRepoItem(extAiV2, repoAiV3))
        assertFalse(NovelBookExtensionPolicy.matchesRepoItem(extComNguoiV8, repoComNguoiV6))

        // Updating the same sourceZipUrl reuses the same extension id
        val extAiV2Updated = NovelBookExtensionInstaller.installZipBytesInternal(
            simpleZip("Truyện Dịch AI", "kychi", 3, "https://truyendichai.top"),
            sourceZipUrl = urlAiV2,
        )
        assertEquals(extAiV2.id, extAiV2Updated.id)
        assertEquals(3, extAiV2Updated.metadata.version)
    }
}

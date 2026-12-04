package com.novel.book.app.engine.extensions

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.novel.book.app.engine.ApiError
import com.novel.book.app.engine.Cleaner
import com.novel.book.app.engine.ReadingEngine
import com.novel.book.app.engine.sources.AutonomousSiteAdapter
import com.novel.book.app.engine.sources.SiteRegistry
import com.novel.book.app.model.StoryIds
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class NovelBookSiteAdapterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Before
    fun setUp() {
        ReadingEngine.clearStoryCaches()
        NovelBookExtensionStore.initForDir(tempFolder.newFolder("adapter_store"))
    }

    @After
    fun tearDown() {
        ReadingEngine.clearStoryCaches()
        NovelBookExtensionStore.initForDir(tempFolder.newFolder("clean_store"))
    }

    @Test
    fun siteRegistryRoutesMatchingUrlToNovelBookSiteAdapterAndExposesSearchKey() = runBlocking {
        val manifest = """
            {
              "metadata": {
                "name": "Bàn Long Test",
                "author": "NovelBook",
                "version": 8,
                "source": "https://banlong.example",
                "regexp": "(banlong\\.example)/truyen/[0-9a-z-]+/?",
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
        """.trimIndent()
        val zip = buildZip(
            "plugin.json" to manifest,
            "src/home.js" to "function execute(){return Response.success([]);}",
            "src/search.js" to "function execute(k,p){return Response.success([]);}",
            "src/detail.js" to "function execute(u){return Response.success({name:'Test'});}",
            "src/toc.js" to "function execute(u){return Response.success([]);}",
            "src/chap.js" to "function execute(u){return Response.success('<p>Hello</p>');}",
        )
        val ext = NovelBookExtensionInstaller.installZipBytesInternal(zip)

        val adapter = SiteRegistry.getAdapterForUrl("https://banlong.example/truyen/test-story")
        assertTrue(adapter is NovelBookSiteAdapter)
        assertTrue(adapter is AutonomousSiteAdapter)
        assertTrue(adapter!!.canHandle("banlong.example"))
        assertFalse(adapter.canHandle("notbanlong.example"))

        val searchKeys = ReadingEngine.searchSourceDomains()
        val expectedKey = NovelBookExtensionStore.searchKeyFor(ext)
        assertTrue(searchKeys.contains(expectedKey))
        assertEquals(ext.id, NovelBookExtensionStore.findBySearchKey(expectedKey)?.id)

        val parsed = adapter.getChapter(
            html = "<h1>Chương 1</h1><div class='ads'>Spam</div><p>Đoạn một.</p><p>Đoạn hai.</p>",
            url = "https://banlong.example/truyen/test-story/chuong-1",
        )
        assertTrue(parsed.content.contains("Đoạn một."))
        assertTrue(parsed.content.contains("Đoạn hai."))
        assertFalse(parsed.content.contains("Spam"))

        // Disabling removes from SiteRegistry & search keys immediately.
        NovelBookExtensionStore.setEnabled(ext.id, false)
        assertFalse(SiteRegistry.getAdapterForUrl("https://banlong.example/truyen/test-story") is NovelBookSiteAdapter)
        assertFalse(ReadingEngine.searchSourceDomains().contains(expectedKey))
    }

    @Test
    fun unknownUrlsReturnNullAdapterAndEngineRejectsWithoutMatchingExtension() = runBlocking {
        assertNull(SiteRegistry.getAdapterForUrl("https://unknown-legacy.example/truyen/test"))
        assertTrue(SiteRegistry.listSupportedSites().isEmpty())
        assertTrue(ReadingEngine.searchSourceDomains().isEmpty())

        val chapErr = try {
            ReadingEngine.chapter("https://unknown-legacy.example/truyen/test/chuong-1")
            null
        } catch (e: ApiError) {
            e
        }
        assertEquals(400, chapErr?.status)

        val tocErr = try {
            ReadingEngine.toc("https://unknown-legacy.example/truyen/test")
            null
        } catch (e: ApiError) {
            e
        }
        assertEquals(400, tocErr?.status)

        val searchErr = try {
            ReadingEngine.searchStream("ban long", null)
            null
        } catch (e: ApiError) {
            e
        }
        assertEquals(400, searchErr?.status)
    }

    @Test
    fun novelbookExtensionProvidesNextPrevChapterTitlesAndCoverAcrossFlow() = runBlocking {
        val manifest = """
            {
              "metadata": {
                "name": "Bàn Long Test",
                "author": "NovelBook",
                "version": 8,
                "source": "https://banlong.example",
                "regexp": "(banlong\\.example)/truyen/[0-9a-z-]+/?",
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
        """.trimIndent()
        val zip = buildZip(
            "plugin.json" to manifest,
            "src/home.js" to "function execute(){return Response.success([]);}",
            "src/search.js" to "function execute(k,p){return Response.success([]);}",
            "src/detail.js" to """
                function execute(url) {
                    return Response.success({
                        name: "Bàn Long",
                        author: "Ngã Cật Tây Hồng Thị",
                        cover: "/covers/banlong.jpg",
                        host: "https://banlong.example"
                    });
                }
            """.trimIndent(),
            "src/toc.js" to """
                function execute(url) {
                    return Response.success([
                        { name: "Chương 1: Khởi đầu", url: "/truyen/ban-long/chuong-1", host: "https://banlong.example" },
                        { name: "Chương 2: Luyện khí", url: "https://banlong.example/truyen/ban-long/chuong-2" },
                        { name: "Chương 3: Đột phá", url: "https://banlong.example/truyen/ban-long/chuong-3" }
                    ]);
                }
            """.trimIndent(),
            // Like truyenfull/chap.js: returns only chapter HTML, no next_url or chapter title.
            "src/chap.js" to """
                function execute(url) {
                    return Response.success("<p>Nội dung chương đầy đủ tại " + url + " để đọc TTS mượt mà.</p>");
                }
            """.trimIndent(),
        )
        NovelBookExtensionInstaller.installZipBytesInternal(zip)

        val storyUrl = "https://banlong.example/truyen/ban-long"
        val ch1 = "https://banlong.example/truyen/ban-long/chuong-1"
        val ch2 = "https://banlong.example/truyen/ban-long/chuong-2"
        val ch3 = "https://banlong.example/truyen/ban-long/chuong-3"

        // 1. Resolving story URL from chapter URL via extension regex
        assertEquals(storyUrl, StoryIds.resolveStoryUrl(ch2))
        assertEquals(storyUrl, ReadingEngine.resolveStoryUrl(ch2))

        // 2. Story metadata (cover_url) resolved even when starting from a chapter URL
        val metaObj = Json.parseToJsonElement(ReadingEngine.storyMeta(ch2)).jsonObject
        assertEquals("https://banlong.example/covers/banlong.jpg", metaObj["cover_url"]?.jsonPrimitive?.content)
        assertEquals("Bàn Long", metaObj["story_title"]?.jsonPrimitive?.content)
        assertEquals("Ngã Cật Tây Hồng Thị", metaObj["author"]?.jsonPrimitive?.content)

        // 3. firstChapter populates cover_url + first + next_chapter_url + caches TOC
        val firstObj = Json.parseToJsonElement(ReadingEngine.firstChapter(storyUrl)).jsonObject
        assertEquals(ch1, firstObj["first_chapter_url"]?.jsonPrimitive?.content)
        assertEquals(ch2, firstObj["next_chapter_url"]?.jsonPrimitive?.content)
        assertEquals("https://banlong.example/covers/banlong.jpg", firstObj["cover_url"]?.jsonPrimitive?.content)
        assertEquals(3, firstObj["total_chapters"]?.jsonPrimitive?.int)

        // 4. Chapter 1 & Chapter 2 get next_url, prev_url, TOC fallback chapter title, and cover_url
        val chap1Obj = Json.parseToJsonElement(ReadingEngine.chapter(ch1)).jsonObject
        assertEquals(ch2, chap1Obj["next_url"]?.jsonPrimitive?.content)
        assertEquals("", chap1Obj["prev_url"]?.jsonPrimitive?.content)
        assertEquals("Chương 1: Khởi đầu", chap1Obj["title"]?.jsonPrimitive?.content)
        assertEquals("https://banlong.example/covers/banlong.jpg", chap1Obj["cover_url"]?.jsonPrimitive?.content)
        assertEquals("Bàn Long", chap1Obj["story_title"]?.jsonPrimitive?.content)

        val chap2Obj = Json.parseToJsonElement(ReadingEngine.chapter(ch2)).jsonObject
        assertEquals(ch3, chap2Obj["next_url"]?.jsonPrimitive?.content)
        assertEquals(ch1, chap2Obj["prev_url"]?.jsonPrimitive?.content)
        assertEquals("Chương 2: Luyện khí", chap2Obj["title"]?.jsonPrimitive?.content)
        assertEquals("https://banlong.example/covers/banlong.jpg", chap2Obj["cover_url"]?.jsonPrimitive?.content)

        // 5. TOC response includes cover_url and 3 ordered chapters
        val tocObj = Json.parseToJsonElement(ReadingEngine.toc(ch2)).jsonObject
        assertEquals(3, tocObj["count"]?.jsonPrimitive?.int)
        assertEquals("https://banlong.example/covers/banlong.jpg", tocObj["cover_url"]?.jsonPrimitive?.content)
        assertEquals(3, tocObj["chapters"]?.jsonArray?.size)

        // 6. Query-parameter chapter keys stay distinct and ReadingEngine.storyDetail exposes rich metadata
        val chapKey1 = StoryIds.chapterKey("https://www.banlong.example/read.php?id=10&c=1/")
        val chapKey2 = StoryIds.chapterKey("https://banlong.example/read.php?id=10&c=2")
        assertTrue(chapKey1 != chapKey2)
        val detail = ReadingEngine.storyDetail(storyUrl)
        assertEquals("Bàn Long", detail.title)
        assertEquals("Bàn Long Test", detail.source)
    }

    @Test
    fun persistedDbTocLinkHydratesChapterLinksAcrossColdRestartCacheClear() = runBlocking {
        val dir = tempFolder.newFolder("db_toc_link_store")
        com.novel.book.app.engine.Config.init(dir)
        try {
            val manifest = """
                {
                  "metadata": {
                    "name": "QueryChapExt",
                    "author": "NovelBook",
                    "version": 1,
                    "source": "https://querychap.example",
                    "regexp": "(querychap\\.example)/book/[0-9]+/?",
                    "type": "novel"
                  },
                  "script": {
                    "detail": "detail.js",
                    "toc": "toc.js",
                    "chap": "chap.js"
                  }
                }
            """.trimIndent()
            val zip = buildZip(
                "plugin.json" to manifest,
                "src/detail.js" to "function execute(u){return Response.success({name:'Truyện Query',author:'Tác giả',ongoing:false,detail:'Cập nhật hôm nay',description:'Mô tả truyện'});}",
                "src/toc.js" to """
                    function execute(u) {
                        return Response.success([
                            { name: "Chương 1", url: "https://querychap.example/read.php?id=5&chap=1" },
                            { name: "Chương 2", url: "https://querychap.example/read.php?id=5&chap=2" },
                            { name: "Chương 3", url: "https://querychap.example/read.php?id=5&chap=3" }
                        ]);
                    }
                """.trimIndent(),
                "src/chap.js" to "function execute(u){return Response.success('<p>Nội dung đầy đủ cho TTS từ ' + u + '</p>');}",
            )
            NovelBookExtensionInstaller.installZipBytesInternal(zip)
            val storyUrl = "https://querychap.example/book/5"
            val ch1 = "https://querychap.example/read.php?id=5&chap=1"
            val ch2 = "https://querychap.example/read.php?id=5&chap=2"
            val ch3 = "https://querychap.example/read.php?id=5&chap=3"

            ReadingEngine.toc(storyUrl)
            // Simulate cold app restart clearing RAM caches while Store toc_links.json remains on disk.
            ReadingEngine.clearStoryCaches()

            val cachedJson = ReadingEngine.cachedTocJson(storyUrl)
            assertTrue(!cachedJson.isNullOrBlank())
            val chap2 = Json.parseToJsonElement(ReadingEngine.chapter(ch2)).jsonObject
            assertEquals(ch3, chap2["next_url"]?.jsonPrimitive?.content)
            assertEquals(ch1, chap2["prev_url"]?.jsonPrimitive?.content)
            assertEquals("Chương 2", chap2["title"]?.jsonPrimitive?.content)
            assertEquals(2, chap2["toc_index"]?.jsonPrimitive?.int)
            assertEquals(3, chap2["total_chapters"]?.jsonPrimitive?.int)
            val detail = ReadingEngine.storyDetail(storyUrl)
            assertFalse(detail.ongoing)
            assertEquals("Cập nhật hôm nay", detail.detail)
        } finally {
            ReadingEngine.clearStoryCaches()
        }
    }

    @Test
    fun cleanerCleanStoryTitleStripsSuffixesAndRejectsChapterHeaders() {
        assertEquals(
            "Bàn Long",
            Cleaner.cleanStoryTitle("Bàn Long Dịch AI Convert", "Chương 1: Khởi đầu"),
        )
        assertEquals(
            "",
            Cleaner.cleanStoryTitle("Chương 12: Bí mật", "Chương 12: Bí mật"),
        )
        assertEquals("", Cleaner.cleanStoryTitle("Trang chủ", "Chương 1"))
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

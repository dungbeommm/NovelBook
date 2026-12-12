package com.novel.book.app.engine.ebooks

import com.novel.book.app.engine.Config
import com.novel.book.app.engine.Store
import com.novel.book.app.presentation.splitIntoChunks
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubParserTest {
    private lateinit var directory: File

    @Before fun setup() {
        directory = Files.createTempDirectory("epub-parser").toFile()
        Config.init(directory)
    }

    @After fun cleanup() {
        directory.deleteRecursively()
    }

    private fun makeBook(firstPage: String, secondPage: String, coverInSpine: Boolean = false): File {
        val opf = """
            <package xmlns:dc="http://purl.org/dc/elements/1.1/">
              <metadata><dc:title>Sách thử</dc:title><dc:creator>Tác giả</dc:creator></metadata>
              <manifest>
                <item id="second" href="hai.xhtml" media-type="application/xhtml+xml"/>
                <item id="first" href="ch%C6%B0%C6%A1ng+1.xhtml#start" media-type="application/xhtml+xml"/>
                <item id="cover" href="cover.xhtml" media-type="application/xhtml+xml"/>
              </manifest>
              <spine>${if (coverInSpine) """<itemref idref="cover"/>""" else ""}
                <itemref idref="first"/><itemref idref="second"/>
              </spine>
            </package>
        """.trimIndent()
        val book = File(directory, "test.epub")
        ZipOutputStream(book.outputStream()).use { zip ->
            val entries = mapOf(
                "META-INF/container.xml" to """<container><rootfiles><rootfile full-path="book.opf"/></rootfiles></container>""".toByteArray(),
                "book.opf" to opf.toByteArray(),
                "chương+1.xhtml" to firstPage.toByteArray(Charsets.UTF_16),
                "hai.xhtml" to secondPage.toByteArray(),
                "cover.xhtml" to """<html><head><title>Bìa</title></head><body><img src="cover.jpg"/></body></html>""".toByteArray(),
            )
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            // An unused resource over the limit for text entries must not be inflated.
            zip.putNextEntry(ZipEntry("unused.mp4"))
            val block = ByteArray(1024 * 1024)
            repeat(17) { zip.write(block) }
            zip.closeEntry()
        }
        return book
    }

    @Test fun readsOnlyRequestedChapterInSpineOrderWithRealParagraphs() {
        val source = makeBook(
            "<html><head><title>Metadata</title></head><body><p>Trời vừa sáng.</p><p>Cô mở cửa &amp; bước ra.<br />Mưa đã tạnh.</p></body></html>",
            "<html><body><h1>Chương 2 — Gặp lại</h1><p>Cậu nhận ra cô.</p></body></html>",
        )
        val parsed = EpubParser.parse(source, "test.epub", includeFirstContent = false)
        val id = parsed.getValue("id").jsonPrimitive.content
        assertFalse("firstContent" in parsed)
        assertEquals(JsonNull, EpubParser.chapter(id, 0)["prev_url"])
        val first = EpubParser.chapter(id, 0)
        assertEquals("Trời vừa sáng.\n\nCô mở cửa & bước ra.\nMưa đã tạnh.", first["content"]?.jsonPrimitive?.content)
        assertEquals("epub://$id/1", first["next_url"]?.jsonPrimitive?.content)
        val second = EpubParser.chapter(id, 1)
        assertEquals("Chương 2 — Gặp lại", second["title"]?.jsonPrimitive?.content)
        assertEquals("Cậu nhận ra cô.", second["content"]?.jsonPrimitive?.content)
        assertEquals(JsonNull, second["next_url"])
        assertTrue(EpubParser.delete(id))
        assertFalse(File(directory, "epubs/$id.index-v2.json").exists())
    }

    @Test fun reconstructsIndexForPreviouslyImportedBookWithoutShiftingTitledCover() {
        val source = makeBook(
            "<html><body><p>Chương thứ nhất.</p></body></html>",
            "<html><body><p>Chương thứ hai.</p></body></html>",
            coverInSpine = true,
        )
        val digest = MessageDigest.getInstance("SHA-256").digest(source.readBytes())
        val id = "epub-" + digest.take(12).joinToString("") { "%02x".format(it) }
        val saved = File(directory, "epubs/$id.epub")
        saved.parentFile?.mkdirs()
        source.copyTo(saved)
        assertEquals("3", EpubParser.info(id)["totalChapters"]?.jsonPrimitive?.content)
        assertEquals("Chương thứ hai.", EpubParser.chapter(id, 2)["content"]?.jsonPrimitive?.content)
        assertTrue(EpubParser.delete(id))
    }

    @Test fun keepsSavedChapterUrlAndSentencePositionWhenReopeningOrReimportingLegacyBook() {
        val source = makeBook(
            "<html><body><p>Chương thứ nhất.</p></body></html>",
            """<html><body><h1>Chương 2 — Gặp lại</h1><header>Mời bạn đọc truyện.</header>
                <p>Cô nhận ra cậu ngay.</p><p>Cậu đứng bên cửa.</p></body></html>""",
            coverInSpine = true,
        )
        val digest = MessageDigest.getInstance("SHA-256").digest(source.readBytes())
        val id = "epub-" + digest.take(12).joinToString("") { "%02x".format(it) }
        val folder = File(directory, "epubs").apply { mkdirs() }
        source.copyTo(File(folder, "$id.epub"))
        val legacyIndex = File(folder, "$id.index-v1.json")
        val index = """
            {"title":"Sách thử","author":"Tác giả","chapters":[
                {"path":"cover.xhtml","title":"Bìa"},
                {"path":"chương+1.xhtml","title":"chương+1"},
                {"path":"hai.xhtml","title":"Chương 2 — Gặp lại","heading":"Chương 2 — Gặp lại"}
            ]}
        """.trimIndent()
        legacyIndex.writeText(index)
        val chapterUrl = "epub://$id/2"
        val oldText = "Mời bạn đọc truyện.\nCô nhận ra cậu ngay.\n\nCậu đứng bên cửa."
        val oldChunks = splitIntoChunks(oldText)
        val saved = Store.upsertProgress(id, buildJsonObject {
            put("chapterUrl", chapterUrl)
            put("chapterIndex", 3)
            put("sentenceIndex", 1)
            put("sentenceCount", oldChunks.size)
            put("positionMs", 4_500L)
        })

        val reimported = EpubParser.parse(source, "test.epub", includeFirstContent = false)
        assertEquals(id, reimported.getValue("id").jsonPrimitive.content)
        assertEquals("3", reimported.getValue("totalChapters").jsonPrimitive.content)
        assertFalse(File(folder, "$id.v2.epub").exists())
        assertFalse(File(folder, "$id.index-v2.json").exists())

        val progress = requireNotNull(Store.getProgress(id))
        assertEquals(saved, progress)
        val chapterNumber = progress.getValue("chapterUrl").jsonPrimitive.content.substringAfterLast('/').toInt()
        val chapter = EpubParser.chapter(id, chapterNumber)
        assertEquals(chapterUrl, chapter.getValue("chapter_url").jsonPrimitive.content)
        assertEquals("epub://$id/1", chapter.getValue("prev_url").jsonPrimitive.content)
        assertEquals(JsonNull, chapter["next_url"])
        assertEquals(oldText, chapter.getValue("content").jsonPrimitive.content)
        val chunks = splitIntoChunks(chapter.getValue("content").jsonPrimitive.content)
        val sentenceIndex = progress.getValue("sentenceIndex").jsonPrimitive.content.toInt()
        assertEquals(oldChunks.size, chunks.size)
        assertEquals(oldChunks[sentenceIndex], chunks[sentenceIndex])
        assertTrue(EpubParser.delete(id))
    }

    @Test fun addsBoilerplateCacheToExistingV2IndexWithoutMovingChapters() {
        val source = makeBook(
            "<html><body><p>Mưa vừa tạnh.</p></body></html>",
            "<html><body><h1>Chương 2 — Trở về</h1><p>Cô dừng trước cổng.</p><p>Đèn đã sáng.</p></body></html>",
        )
        val digest = MessageDigest.getInstance("SHA-256").digest(source.readBytes())
        val id = "epub-" + digest.take(12).joinToString("") { "%02x".format(it) }
        val folder = File(directory, "epubs").apply { mkdirs() }
        source.copyTo(File(folder, "$id.v2.epub"))
        val indexFile = File(folder, "$id.index-v2.json")
        indexFile.writeText("""
            {"v":2,"title":"Sách thử","author":"Tác giả","chapters":[
                {"path":"chương+1.xhtml","title":"Chương 1"},
                {"path":"hai.xhtml","title":"Chương 2 — Trở về","heading":"Chương 2 — Trở về"}
            ]}
        """.trimIndent())
        val originalIndex = Json.parseToJsonElement(indexFile.readText()).jsonObject

        val chapter = EpubParser.chapter(id, 1)
        assertEquals("epub://$id/1", chapter.getValue("chapter_url").jsonPrimitive.content)
        assertEquals("Cô dừng trước cổng.\n\nĐèn đã sáng.", chapter.getValue("content").jsonPrimitive.content)

        val cachedIndex = Json.parseToJsonElement(indexFile.readText()).jsonObject
        assertEquals(originalIndex, JsonObject(cachedIndex.filterKeys { it != "lead" && it != "trail" }))
        assertTrue(cachedIndex.getValue("lead").jsonArray.isEmpty())
        assertTrue(cachedIndex.getValue("trail").jsonArray.isEmpty())
        assertTrue(EpubParser.delete(id))
    }

    @Test fun stripsCalibreHeaderAuthorPartDuplicateHeadingAndSkipsTocPage() {
        val opf = """
            <package xmlns:dc="http://purl.org/dc/elements/1.1/">
              <metadata><dc:title>Phàm Nhân Tu Tiên</dc:title><dc:creator>Vong Ngữ</dc:creator></metadata>
              <manifest>
                <item id="mucluc" href="Text/mucluc.html" media-type="application/xhtml+xml"/>
                <item id="c1" href="Text/c1.xhtml" media-type="application/xhtml+xml"/>
                <item id="c2" href="Text/c2.xhtml" media-type="application/xhtml+xml"/>
              </manifest>
              <spine><itemref idref="mucluc"/><itemref idref="c1"/><itemref idref="c2"/></spine>
            </package>
        """.trimIndent()
        val mucluc = """
            <html><head><title>Mục lục</title></head><body class="calibre">
              <h4 class="calibre2">Mục lục</h4>
              <div class="lv"><a href="../Text/c1.xhtml">Chương 3: Thất Huyền Môn</a></div>
              <div class="lv"><a href="../Text/c2.xhtml">Chương 4: Luyện Cốt Nhai</a></div>
            </body></html>
        """.trimIndent()
        val c1 = """
            <html><head><title>Chương 3: Thất Huyền Môn</title></head><body class="calibre">
              <div class="header">Phàm Nhân Tu Tiên</div>
              <div class="author">Vong Ngữ</div>
              <div class="author">SACHMOI.NET</div>
              <div class="part">Quyển 1</div>
              <h4 id="C2" class="calibre2">Chương 3: Thất Huyền Môn</h4>
              <p class="calibre3">Không khí trong xe không được trong lành cho lắm.</p>
              <p class="calibre3">Hàn Lập tinh ranh chui vào một góc.</p>
            </body></html>
        """.trimIndent()
        val c2 = """
            <html><head><title>Chương 4: Luyện Cốt Nhai</title></head><body>
              <h1>Phàm Nhân Tu Tiên</h1>
              <p>Tác giả: Vong Ngữ</p>
              <p>Nguồn: sachmoi.net</p>
              <p>Quyển 1</p>
              <h3>Chương 4: Luyện Cốt Nhai</h3>
              <p>Nhạc đường chủ đứng trước mọi người.</p>
            </body></html>
        """.trimIndent()
        val book = File(directory, "pham-nhan.epub")
        ZipOutputStream(book.outputStream()).use { zip ->
            val entries = mapOf(
                "META-INF/container.xml" to """<container><rootfiles><rootfile full-path="book.opf"/></rootfiles></container>""".toByteArray(),
                "book.opf" to opf.toByteArray(),
                "Text/mucluc.html" to mucluc.toByteArray(),
                "Text/c1.xhtml" to c1.toByteArray(),
                "Text/c2.xhtml" to c2.toByteArray(),
            )
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val parsed = EpubParser.parse(book, "pham-nhan.epub", includeFirstContent = true)
        val id = parsed.getValue("id").jsonPrimitive.content
        assertEquals("2", parsed["totalChapters"]?.jsonPrimitive?.content)
        assertEquals(
            "Không khí trong xe không được trong lành cho lắm.\n\nHàn Lập tinh ranh chui vào một góc.",
            parsed["firstContent"]?.jsonPrimitive?.content,
        )
        val ch1 = EpubParser.chapter(id, 0)
        assertEquals("Chương 3: Thất Huyền Môn", ch1["title"]?.jsonPrimitive?.content)
        assertEquals(
            "Không khí trong xe không được trong lành cho lắm.\n\nHàn Lập tinh ranh chui vào một góc.",
            ch1["content"]?.jsonPrimitive?.content,
        )
        val ch2 = EpubParser.chapter(id, 1)
        assertEquals("Chương 4: Luyện Cốt Nhai", ch2["title"]?.jsonPrimitive?.content)
        assertEquals("Nhạc đường chủ đứng trước mọi người.", ch2["content"]?.jsonPrimitive?.content)
        assertTrue(EpubParser.delete(id))
    }

    @Test fun stripsRepeatingCrossChapterBoilerplateHiddenTextAndResolvesNcxTitles() {
        val opf = """
            <package xmlns:dc="http://purl.org/dc/elements/1.1/">
              <metadata><dc:title>Truyện Bất Kỳ</dc:title><dc:creator>Vô Danh</dc:creator></metadata>
              <manifest>
                <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                <item id="c1" href="part1.xhtml" media-type="application/xhtml+xml"/>
                <item id="c2" href="part2.xhtml" media-type="application/xhtml+xml"/>
                <item id="c3" href="part3.xhtml" media-type="application/xhtml+xml"/>
                <item id="c4" href="part4.xhtml" media-type="application/xhtml+xml"/>
              </manifest>
              <spine toc="ncx">
                <itemref idref="nav"/><itemref idref="c1"/><itemref idref="c2"/><itemref idref="c3"/><itemref idref="c4"/>
              </spine>
            </package>
        """.trimIndent()
        val ncx = """
            <ncx>
              <navMap>
                <navPoint id="n1"><navLabel><text>Chương 1: Khởi đầu</text></navLabel><content src="part1.xhtml"/></navPoint>
                <navPoint id="n2"><navLabel><text>Chương 2: Lên đường</text></navLabel><content src="part2.xhtml"/></navPoint>
                <navPoint id="n3"><navLabel><text>Chương 3: Gặp gỡ</text></navLabel><content src="part3.xhtml"/></navPoint>
                <navPoint id="n4"><navLabel><text>Chương 4: Kết thúc</text></navLabel><content src="part4.xhtml"/></navPoint>
              </navMap>
            </ncx>
        """.trimIndent()
        val nav = """
            <html><head><title>Contents</title></head><body>
              <nav epub:type="toc"><ol>
                <li><a href="part1.xhtml">Chương 1: Khởi đầu</a></li>
                <li><a href="part2.xhtml">Chương 2: Lên đường</a></li>
              </ol></nav>
            </body></html>
        """.trimIndent()
        fun page(bodyLine: String) = """
            <html><head><title>Truyện Bất Kỳ</title></head><body>
              <p>Tủ Sách Lạ Kỳ</p>
              <p>***</p>
              <p><span style="display:none">Watermark ẩn</span>$bodyLine</p>
              <p>…………o0o………..</p>
              <p>Cảm ơn bạn đã ủng hộ nhóm dịch ABC</p>
            </body></html>
        """.trimIndent()
        val book = File(directory, "universal.epub")
        ZipOutputStream(book.outputStream()).use { zip ->
            val entries = mapOf(
                "META-INF/container.xml" to """<container><rootfiles><rootfile full-path="book.opf"/></rootfiles></container>""".toByteArray(),
                "book.opf" to opf.toByteArray(),
                "toc.ncx" to ncx.toByteArray(),
                "nav.xhtml" to nav.toByteArray(),
                "part1.xhtml" to page("Đoạn mở đầu chương một.").toByteArray(),
                "part2.xhtml" to page("Đoạn mở đầu chương hai.").toByteArray(),
                "part3.xhtml" to page("Đoạn mở đầu chương ba.").toByteArray(),
                "part4.xhtml" to page("Đoạn mở đầu chương bốn.").toByteArray(),
            )
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val parsed = EpubParser.parse(book, "universal.epub", includeFirstContent = true)
        val id = parsed.getValue("id").jsonPrimitive.content
        assertEquals("4", parsed["totalChapters"]?.jsonPrimitive?.content)
        assertEquals("Đoạn mở đầu chương một.", parsed["firstContent"]?.jsonPrimitive?.content)
        val ch2 = EpubParser.chapter(id, 1)
        assertEquals("Chương 2: Lên đường", ch2["title"]?.jsonPrimitive?.content)
        assertEquals("Đoạn mở đầu chương hai.", ch2["content"]?.jsonPrimitive?.content)
        val indexFile = File(directory, "epubs/$id.index-v2.json")
        val cachedIndex = Json.parseToJsonElement(indexFile.readText()).jsonObject
        assertTrue(cachedIndex.getValue("lead").jsonArray.isNotEmpty())
        assertTrue(cachedIndex.getValue("trail").jsonArray.isNotEmpty())
        assertTrue(EpubParser.delete(id))
    }
}

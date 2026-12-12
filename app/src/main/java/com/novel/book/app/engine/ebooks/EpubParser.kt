package com.novel.book.app.engine.ebooks

import com.novel.book.app.engine.ApiError
import com.novel.book.app.engine.Cleaner
import com.novel.book.app.engine.Config
import kotlinx.serialization.json.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser
import org.jsoup.select.NodeTraversor
import org.jsoup.select.NodeVisitor
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** Stores a chapter index and reads chapter text from the original EPUB archive. */
object EpubParser {
    internal const val MAX_BOOK_BYTES = 200L * 1024 * 1024
    private const val MAX_ENTRY_BYTES = 16L * 1024 * 1024
    private const val MAX_ENTRIES = 10_000
    private const val MAX_INDEX_BYTES = 8L * 1024 * 1024
    private const val INDEX_VERSION = 2
    private const val COPY_BUFFER_BYTES = 64 * 1024
    private const val HEADING_SELECTOR = "h1,h2,h3,h4,h5,h6"
    private val colors = listOf("#8b5cf6", "#14b8a6", "#f43f5e", "#eab308", "#ec4899", "#3b82f6", "#10b981")
    private val bookId = Regex("epub-[a-f0-9]{24}")
    private val legacyChapterHeading = Regex("""^(chương|chuong|chapter|hồi|quyển)\s*\d+""", RegexOption.IGNORE_CASE)
    private val epubExtension = Regex("(?i)\\.epub$")
    private val filenameSeparators = Regex("[-_]+")
    private val chapterHeading = Regex(
        """^(?:(?:chương|chuong|chapter|chap|hồi|hoi|tiết|tiet|mục|muc|quyển|quyen|tập|tap|phần|phan)\s*(?:\d+|[ivxlcdm]+)|第\s*[0-9一二三四五六七八九十百千零〇两]+\s*[章回节節卷])""",
        RegexOption.IGNORE_CASE,
    )
    private val spaces = Regex("[\\p{Zs}\\s]+")
    private val blankLines = Regex("\\n{3,}")
    private val htmlExtensions = setOf("html", "xhtml", "htm")
    private const val IGNORED_TAGS = "script,style,noscript,rt,rp"
    private const val CHROME_TAGS = "header,footer,nav,[role=doc-pagebreak],[role=doc-pagelist],[role=navigation],[hidden],[aria-hidden=true]"
    private const val METADATA_SELECTORS =
        ".header,.footer,.author,.book-title,.booktitle,.part,.volume,.watermark,.source,.credit,.copyright,.nav,.navigation,.chapter-nav,.chapter-meta,.page-number,.pagenum,.running-header,.running-footer,.calibre_toc"
    private val headingTags = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val tocTypes = setOf("toc")
    private val epubIgnoredTypes = setOf("pagebreak", "header", "footer", "navigation", "toc")
    private val hiddenInlineStyle = Regex("""(?:display\s*:\s*none|visibility\s*:\s*hidden)""", RegexOption.IGNORE_CASE)
    private val labelSeparators = Regex("""[\s:：\-–—|·•]+""")
    private val bookTitlePrefix = Regex(
        """^(?:tên\s*truyện|ten\s*truyen|tác\s*phẩm|tac\s*pham|truyện|truyen|book|title)\s*[:：\-–—]\s*(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val authorLabelPattern = Regex("""^(?:tác\s*giả|tac\s*gia|author|by)\s*[:：\-–—]\s*.+$""", RegexOption.IGNORE_CASE)
    private val sourceCreditPattern = Regex(
        """^(?:nguồn|nguon|source|convert(?:er)?|dịch(?:\s*giả)?|dich(?:\s*gia)?|editor|biên\s*tập|bien\s*tap|ebook|tạo\s*ebook|tao\s*ebook|thực\s*hiện|thuc\s*hien|sưu\s*tầm|suu\s*tam|chia\s*sẻ|chia\s*se|bản\s*quyền|ban\s*quyen|copyright)\s*[:：\-–—].*$""",
        RegexOption.IGNORE_CASE,
    )
    private val volumeLabelPattern = Regex(
        """^(?:quyển|quyen|tập|tap|phần|phan|hồi|hoi|book|part|volume|vol\.?)\s*(?:\d+|[ivxlcdm]+)(?:\s*[:：\-–—.].*)?$""",
        RegexOption.IGNORE_CASE,
    )
    private val trailingNoisePattern = Regex(
        """^(?:(?:hết\s*(?:chương|tập|phần|quyển)|end\s+of\s+chapter)|(?:chương\s*trước|chương\s*sau|chương\s*tiếp|←\s*trước|sau\s*→)|(?:chúc\s+(?:các\s+)?bạn\s+đọc\s+truyện)|(?:đọc\s+truyện\s+.*tại)|(?:truyện\s+được\s+(?:lấy|sưu\s*tầm|đăng|chia\s*sẻ))|(?:báo\s+lỗi|đăng\s+ký\s+dịch|tám\s+về)\s+.*[:：]\s*$|(?:mời\s+(?:các\s+)?bạn\s+đọc\s+tiếp)|(?:quảng\s*cáo))$""",
        RegexOption.IGNORE_CASE,
    )
    private val tocTitlePattern = Regex(
        """^(?:mục\s*lục|muc\s*luc|mucluc|table\s+of\s+contents|contents|toc|danh\s*sách\s*chương|danh\s*sach\s*chuong|目录|目次)$""",
        RegexOption.IGNORE_CASE,
    )
    private val decorativeDividerPattern = Regex("""^[\s.\-–—_=*~•·…o0O|+/\\<>#]+$""")
    private val hasLetterOrDigit = Regex("""[\p{L}\p{N}]""")
    private val sentenceEndingPunctuation = setOf('.', '!', '?', '…', '"', '”', '\'', '’')
    private val headingSplitPattern = Regex("""\s*[:：\-–—]\s*""")
    private val externalScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    private val paragraphTags = setOf("p", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote")
    private val indices = LinkedHashMap<String, BookIndex>(8, 0.75f, true)
    private val boilerplates = LinkedHashMap<String, Boilerplate>(8, 0.75f, true)

    private data class Chapter(val path: String, val title: String, val heading: String?)
    private data class BookIndex(
        val title: String,
        val author: String,
        val chapters: List<Chapter>,
        val legacy: Boolean,
    )
    private data class Boilerplate(val leading: Set<String> = emptySet(), val trailing: Set<String> = emptySet())
    private data class ManifestItem(val id: String, val href: String, val type: String, val properties: Set<String>) {
        val isHtml get() = type.contains("html", true) || href.substringBefore('#').substringBefore('?')
            .substringAfterLast('.').lowercase() in htmlExtensions
    }
    private data class Package(
        val directory: String,
        val title: String,
        val author: String,
        val manifest: Map<String, ManifestItem>,
        val linear: List<String>,
        val spine: List<String>,
        val coverId: String,
        val tocPaths: Set<String> = emptySet(),
    )

    private fun epubDir() = File(Config.dataDir, "epubs").apply { mkdirs() }
    private fun coverDir() = File(Config.dataDir, "epub_covers").apply { mkdirs() }
    private fun file(id: String): File {
        if (!bookId.matches(id)) throw ApiError(404, "Không tìm thấy EPUB")
        val dir = epubDir()
        val legacy = File(dir, "$id.epub")
        // The archive name preserves the format even if its derived index is missing.
        return legacy.takeIf(File::isFile) ?: File(dir, "$id.v$INDEX_VERSION.epub")
    }

    private fun indexFile(id: String, legacy: Boolean): File {
        val version = if (legacy) 1 else INDEX_VERSION
        return File(epubDir(), "$id.index-v$version.json")
    }
    private fun cover(id: String) = coverDir().listFiles()?.firstOrNull {
        it.nameWithoutExtension == id
    }?.toURI()?.toString().orEmpty()

    private fun indexInMemory(id: String, index: BookIndex) = synchronized(indices) {
        indices[id] = index
        if (indices.size > 8) indices.remove(indices.keys.first())
    }

    private fun cacheBoilerplate(id: String, boilerplate: Boilerplate) = synchronized(boilerplates) {
        boilerplates[id] = boilerplate
        if (boilerplates.size > 8) boilerplates.remove(boilerplates.keys.first())
    }

    private fun localName(element: Element) = element.tagName().substringAfterLast(':')

    private fun normalizePath(path: String): String? {
        val segments = ArrayList<String>()
        for (segment in path.replace('\\', '/').split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (segments.isEmpty()) return null else segments.removeAt(segments.lastIndex)
                else -> segments.add(segment)
            }
        }
        return segments.joinToString("/")
    }

    private fun decodeHref(path: String): String = try {
        URLDecoder.decode(path.replace("+", "%2B"), "UTF-8")
    } catch (_: IllegalArgumentException) {
        path
    }

    private class Archive(private val zip: ZipFile) {
        init {
            if (zip.size() > MAX_ENTRIES) throw ApiError(400, "EPUB có quá nhiều tệp")
        }

        private val files: Map<String, ZipEntry> by lazy {
            val map = HashMap<String, ZipEntry>(zip.size())
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (!entry.isDirectory) {
                    normalizePath(entry.name)?.let { map[it] = entry }
                }
            }
            map
        }

        fun resolve(directory: String, href: String): ZipEntry? {
            val path = href.substringBefore('#').substringBefore('?')
            if (path.isBlank() || externalScheme.containsMatchIn(path) || path.startsWith("//")) return null
            val decoded = decodeHref(path)
            for (candidate in listOf(decoded, path)) {
                val joined = if (candidate.startsWith('/') || directory.isEmpty()) candidate else "$directory/$candidate"
                files[normalizePath(joined)]?.let { return it }
            }
            return files[normalizePath(decoded)] ?: files[normalizePath(path)]
        }

        fun packageData(): Package {
            val containerPath = files["META-INF/container.xml"]?.let { entry ->
                document(entry, Parser.xmlParser()).allElements
                    .firstOrNull { localName(it) == "rootfile" }
                    ?.attr("full-path")
            }
            val opf = containerPath?.let { resolve("", it) }
                ?: files.values.firstOrNull { it.name.endsWith(".opf", true) }
                ?: throw ApiError(400, "EPUB không hợp lệ (thiếu tệp .opf)")
            val elements = document(opf, Parser.xmlParser()).allElements
            val manifest = linkedMapOf<String, ManifestItem>()
            val linear = ArrayList<String>()
            val spine = ArrayList<String>()
            val tocHrefs = ArrayList<String>()
            var title = ""
            var author = ""
            var coverId = ""
            for (element in elements) {
                when (localName(element)) {
                    "title" -> if (title.isBlank()) title = element.text()
                    "creator" -> if (author.isBlank()) author = element.text()
                    "meta" -> if (element.attr("name").equals("cover", true)) coverId = element.attr("content")
                    "item" -> {
                        val id = element.attr("id")
                        val href = element.attr("href")
                        if (id.isNotBlank() && href.isNotBlank()) {
                            manifest[id] = ManifestItem(id, href, element.attr("media-type"), element.attr("properties").split(' ').toSet())
                        }
                    }
                    "itemref" -> {
                        val id = element.attr("idref")
                        if (id.isNotBlank()) {
                            spine += id
                            if (!element.attr("linear").equals("no", true)) linear += id
                        }
                    }
                    "reference" -> {
                        if (element.attr("type").equals("toc", true)) {
                            element.attr("href").takeIf { it.isNotBlank() }?.let { tocHrefs += it }
                        }
                    }
                }
            }
            val directory = opf.name.replace('\\', '/').substringBeforeLast('/', "")
            val tocPaths = tocHrefs.mapNotNull { resolve(directory, it)?.name }.toSet()
            return Package(directory, title, author.ifBlank { "Không rõ" }, manifest, linear, spine, coverId, tocPaths)
        }

        fun document(entry: ZipEntry, parser: Parser = Parser.htmlParser()) =
            read(entry) { Jsoup.parse(it, null, "", parser) }

        fun chapter(path: String): ZipEntry = zip.getEntry(path)
            ?: throw ApiError(400, "Không tìm thấy tệp nội dung chương trong EPUB")

        fun <T> read(entry: ZipEntry, consume: (InputStream) -> T): T {
            if (entry.size > MAX_ENTRY_BYTES) throw ApiError(400, "Tệp nội dung trong EPUB vượt giới hạn 16 MB")
            return zip.getInputStream(entry).use { raw ->
                consume(object : FilterInputStream(raw) {
                    private var count = 0L
                    private fun add(read: Int): Int {
                        if (read > 0 && run { count += read; count > MAX_ENTRY_BYTES }) {
                            throw ApiError(400, "Tệp nội dung trong EPUB vượt giới hạn 16 MB")
                        }
                        return read
                    }
                    override fun read(): Int = super.read().also { if (it >= 0) add(1) }
                    override fun read(bytes: ByteArray, off: Int, len: Int): Int = add(super.read(bytes, off, len))
                    override fun markSupported(): Boolean = false
                })
            }
        }
    }

    private fun tocTitles(archive: Archive, pkg: Package): Map<String, String> {
        val titles = HashMap<String, String>()
        runCatching {
            val navItem = pkg.manifest.values.firstOrNull { "nav" in it.properties }
            if (navItem != null) {
                val navEntry = archive.resolve(pkg.directory, navItem.href)
                if (navEntry != null) {
                    val navDir = navEntry.name.replace('\\', '/').substringBeforeLast('/', "")
                    val doc = archive.document(navEntry)
                    for (link in doc.select("nav a[href]")) {
                        val label = link.text().trim()
                        val target = archive.resolve(navDir, link.attr("href"))?.name
                        if (label.isNotBlank() && target != null) titles.putIfAbsent(target, label)
                    }
                }
            }
        }
        if (titles.isNotEmpty()) return titles
        runCatching {
            val ncxItem = pkg.manifest.values.firstOrNull {
                it.type.contains("ncx", true) || it.href.endsWith(".ncx", true)
            } ?: return@runCatching
            val ncxEntry = archive.resolve(pkg.directory, ncxItem.href) ?: return@runCatching
            val ncxDir = ncxEntry.name.replace('\\', '/').substringBeforeLast('/', "")
            val doc = archive.document(ncxEntry, Parser.xmlParser())
            for (point in doc.allElements) {
                if (localName(point) != "navPoint") continue
                val label = point.children().firstOrNull { localName(it) == "navLabel" }
                    ?.allElements?.firstOrNull { localName(it) == "text" }?.text()?.trim().orEmpty()
                val src = point.children().firstOrNull { localName(it) == "content" }?.attr("src").orEmpty()
                val target = archive.resolve(ncxDir, src)?.name
                if (label.isNotBlank() && target != null) titles.putIfAbsent(target, label)
            }
        }
        return titles
    }

    private fun hasEpubType(element: Element, expected: Set<String>): Boolean {
        if (element.attributesSize() == 0) return false
        for (attr in element.attributes()) {
            if (attr.key.substringAfterLast(':').equals("type", ignoreCase = true)) {
                for (token in attr.value.lowercase().split(' ')) {
                    if (token in expected) return true
                }
            }
        }
        return false
    }

    private fun isTocPage(
        entryPath: String,
        item: ManifestItem,
        pkg: Package,
        document: Document,
        body: Element,
    ): Boolean {
        if ("nav" in item.properties || entryPath in pkg.tocPaths) return true
        val links = body.select("a[href]")
        if (links.isEmpty()) return false
        var internalLinkCount = 0
        var linkTextLength = 0
        for (link in links) {
            val href = link.attr("href").trim()
            if (href.isNotEmpty() && !externalScheme.containsMatchIn(href) && !href.startsWith("//")) {
                internalLinkCount++
                linkTextLength += link.text().trim().length
            }
        }
        if (internalLinkCount == 0) return false
        val headings = body.select(HEADING_SELECTOR)
        // Preserve the TOC decision when rebuilding an index for an existing book.
        val nonHeadingText = if (headings.isEmpty()) body.text()
            else body.clone().apply { select(HEADING_SELECTOR).remove() }.text()
        val nonHeadingLength = nonHeadingText.trim().length.coerceAtLeast(1)
        val linkRatio = linkTextLength.toDouble() / nonHeadingLength.toDouble()
        if (internalLinkCount >= 5 && linkRatio >= 0.65) return true
        val hasTocSemantics = body.selectFirst("[role=doc-toc]") != null ||
            body.allElements.any { hasEpubType(it, tocTypes) }
        if (hasTocSemantics && (internalLinkCount >= 2 || linkRatio >= 0.5)) return true
        if (internalLinkCount < 2 || linkRatio < 0.5) return false
        val firstHeading = headings.firstOrNull()?.text()?.trim()
        val fileStem = decodeHref(entryPath.substringAfterLast('/').substringBeforeLast('.'))
        return listOfNotNull(firstHeading, document.title().trim(), fileStem, item.id)
            .any { tocTitlePattern.matches(normalizeLabel(it)) }
    }

    private fun firstChapterHeading(body: Element, pkg: Package): String? {
        for (el in body.select(HEADING_SELECTOR)) {
            val text = el.text().trim()
            if (text.isNotBlank() &&
                !sameNormalized(text, pkg.title) &&
                !isAuthorLine(text, pkg.author) &&
                !isVolumeLabel(text) &&
                !isSourceCreditLine(text)
            ) {
                return text
            }
        }
        return body.selectFirst("p")?.text()?.trim()?.takeIf { it.length <= 160 && chapterHeading.containsMatchIn(it) }
    }

    private fun buildIndex(archive: Archive, pkg: Package, filename: String, legacy: Boolean): BookIndex {
        val tocMap = if (legacy) emptyMap() else tocTitles(archive, pkg)
        fun chapters(order: Collection<String>, skipToc: Boolean = true): List<Chapter> {
            val result = ArrayList<Chapter>(order.size)
            for (id in order) {
                val item = pkg.manifest[id]?.takeIf { it.isHtml } ?: continue
                val entry = archive.resolve(pkg.directory, item.href) ?: continue
                val document = archive.document(entry)
                val body = document.body()
                body.select(IGNORED_TAGS).remove()
                if (!body.hasText() && (!legacy || document.title().isBlank())) continue
                if (legacy) {
                    // Keep the chapter URLs already used by the library and listening history.
                    val heading = body.selectFirst(HEADING_SELECTOR)?.text()
                        ?.takeIf { it.isNotBlank() && it != pkg.title }
                        ?: body.selectFirst("p")?.text()
                            ?.takeIf { it.length <= 160 && legacyChapterHeading.containsMatchIn(it) }
                    val title = heading ?: document.title().takeIf { it.isNotBlank() && it != pkg.title }
                        ?: decodeHref(entry.name.substringAfterLast('/').substringBeforeLast('.'))
                    result.add(Chapter(entry.name, title, heading))
                    continue
                }
                if (skipToc && isTocPage(entry.name, item, pkg, document, body)) continue
                val heading = firstChapterHeading(body, pkg)
                val tocTitle = tocMap[entry.name]?.takeIf { it.isNotBlank() && !sameNormalized(it, pkg.title) }
                val title = heading
                    ?: tocTitle
                    ?: document.title().takeIf { it.isNotBlank() && !sameNormalized(it, pkg.title) }
                    ?: decodeHref(entry.name.substringAfterLast('/').substringBeforeLast('.'))
                result.add(Chapter(entry.name, title, heading))
            }
            return result
        }
        val primaryOrder = pkg.linear.ifEmpty { pkg.spine }
        val items = chapters(primaryOrder, skipToc = true).ifEmpty {
            chapters(pkg.manifest.values.filter { "nav" !in it.properties }.map { it.id }, skipToc = true)
        }.ifEmpty {
            if (legacy) emptyList() else chapters(primaryOrder, skipToc = false)
        }
        if (items.isEmpty()) throw ApiError(400, "EPUB không có chương văn bản để đọc")
        val title = pkg.title.ifBlank {
            filename.replace(epubExtension, "").replace(filenameSeparators, " ").trim().ifBlank { "Truyện EPUB" }
        }
        return BookIndex(title, pkg.author, items, legacy)
    }

    private fun normalizeLabel(value: String?): String {
        val trimmed = value.orEmpty().trim()
        if (trimmed.isEmpty()) return ""
        return labelSeparators.replace(trimmed.lowercase(), " ").trim(' ', '.', ',', ';', '!', '?')
    }

    private fun sameNormalized(a: String?, b: String?): Boolean {
        val na = normalizeLabel(a)
        val nb = normalizeLabel(b)
        return na.length >= 2 && na == nb
    }

    private fun isBookTitleLine(line: String, bookTitle: String): Boolean {
        if (sameNormalized(line, bookTitle)) return true
        if (line.length > 160) return false
        val extracted = bookTitlePrefix.matchEntire(line)?.groupValues?.getOrNull(1) ?: return false
        return sameNormalized(extracted, bookTitle)
    }

    private fun isAuthorLine(line: String, bookAuthor: String): Boolean {
        if (line.length > 120) return false
        if (!bookAuthor.equals("Không rõ", ignoreCase = true) && sameNormalized(line, bookAuthor)) return true
        return authorLabelPattern.matches(line)
    }

    private fun isVolumeLabel(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.length > 80) return false
        if (trimmed.last() in sentenceEndingPunctuation) return false
        return volumeLabelPattern.matches(trimmed)
    }

    private fun isSourceCreditLine(line: String): Boolean =
        line.length <= 140 && sourceCreditPattern.matches(line)

    private fun isDecorativeDivider(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.length > 60) return false
        if (!hasLetterOrDigit.containsMatchIn(trimmed)) return true
        return decorativeDividerPattern.matches(trimmed)
    }

    private fun isStandaloneChapterHeading(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.length > 120) return false
        if (trimmed.last() in sentenceEndingPunctuation) return false
        return chapterHeading.containsMatchIn(trimmed)
    }

    private fun isChapterHeadingLine(line: String, chapter: Chapter): Boolean =
        (chapter.heading != null && sameNormalized(line, chapter.heading)) ||
            sameNormalized(line, chapter.title) ||
            isStandaloneChapterHeading(line)

    private fun isTrailingNoiseLine(line: String, boilerplate: Boilerplate): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || isDecorativeDivider(trimmed)) return true
        if (trimmed.length > 160) return false
        val norm = normalizeLabel(trimmed)
        if (norm.length >= 2 && norm in boilerplate.trailing) return true
        return isSourceCreditLine(trimmed) || trailingNoisePattern.matches(trimmed)
    }

    private fun splitHeadingParts(heading: String?): Pair<String, String>? {
        val raw = heading?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val match = headingSplitPattern.find(raw) ?: return null
        val left = raw.substring(0, match.range.first).trim()
        val right = raw.substring(match.range.last + 1).trim()
        return if (left.length >= 2 && right.length >= 2) left to right else null
    }

    private fun removeLeadingHeadingElements(body: Element) {
        val leadingHeadings = ArrayList<Element>()
        val children = body.children()
        for (child in children) {
            val tag = child.normalName()
            val text = child.text().trim()
            if (text.isEmpty() && child.selectFirst("img,svg") == null) continue
            if (tag in headingTags && text.length <= 160) {
                leadingHeadings.add(child)
                continue
            }
            break
        }
        if (leadingHeadings.isNotEmpty() && leadingHeadings.size < children.size) {
            for (heading in leadingHeadings) {
                if (heading.parent() != null) heading.remove()
            }
        }
    }

    private fun removeChromeElements(body: Element) {
        body.select(CHROME_TAGS).remove()
        for (el in body.select("[style]")) {
            if (el !== body && el.parent() != null && hiddenInlineStyle.containsMatchIn(el.attr("style"))) {
                el.remove()
            }
        }
        for (el in body.allElements) {
            if (el !== body && el.parent() != null && hasEpubType(el, epubIgnoredTypes)) {
                el.remove()
            }
        }
        for (el in body.select(METADATA_SELECTORS)) {
            if (el !== body && el.parent() != null && el.selectFirst("p") == null && el.text().trim().length <= 160) {
                el.remove()
            }
        }
        removeLeadingHeadingElements(body)
    }

    private fun extractPlainText(body: Element): String {
        val out = StringBuilder()
        var pendingBreak = 0
        NodeTraversor.traverse(object : NodeVisitor {
            override fun head(node: Node, depth: Int) {
                if (node is Element) {
                    if (node.normalName() == "br") pendingBreak = (pendingBreak + 1).coerceAtMost(2)
                    else if (node.tag().isBlock) pendingBreak = maxOf(pendingBreak, 1)
                }
                if (node is TextNode) {
                    val value = spaces.replace(node.wholeText, " ")
                    if (value.isBlank() && pendingBreak > 0) return
                    if (pendingBreak > 0) {
                        while (out.isNotEmpty() && out.last() == ' ') out.setLength(out.length - 1)
                        if (out.isNotEmpty()) repeat(pendingBreak) { out.append('\n') }
                        pendingBreak = 0
                    }
                    out.append(value)
                }
            }

            override fun tail(node: Node, depth: Int) {
                if (node is Element && node.tag().isBlock) {
                    pendingBreak = maxOf(pendingBreak, if (node.normalName() in paragraphTags) 2 else 1)
                }
            }
        }, body)
        return out.toString().trim()
    }

    /** Samples spread-out chapters once per book to detect repeating headers/footers in any EPUB. */
    private fun getBoilerplate(
        id: String,
        archive: Archive,
        book: BookIndex,
        persist: Boolean = false,
    ): Boilerplate {
        synchronized(boilerplates) { boilerplates[id] }?.let { return it }
        fun storeResult(result: Boilerplate): Boilerplate {
            if (persist) saveIndex(id, book, result) else cacheBoilerplate(id, result)
            return result
        }
        if (book.chapters.size < 4) return storeResult(Boilerplate())
        val start = 1
        val end = book.chapters.lastIndex
        val sampleCount = minOf(6, end - start + 1)
        val sampleIndices = LinkedHashSet<Int>(sampleCount)
        if (sampleCount == 1) {
            sampleIndices.add(start)
        } else {
            for (step in 0 until sampleCount) {
                sampleIndices.add(start + step * (end - start) / (sampleCount - 1))
            }
        }
        val leadingCounts = HashMap<String, Int>()
        val trailingCounts = HashMap<String, Int>()
        var sampled = 0
        for (idx in sampleIndices) {
            val chapter = book.chapters[idx]
            val text = runCatching {
                val doc = archive.document(archive.chapter(chapter.path))
                val body = doc.body()
                body.select(IGNORED_TAGS).remove()
                Cleaner.stripLinks(extractPlainText(body))
            }.getOrNull() ?: continue
            val nonBlank = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            if (nonBlank.size < 2) continue
            sampled++
            val seenLead = HashSet<String>()
            for (line in nonBlank.take(6)) {
                if (line.length > 140) break
                val norm = normalizeLabel(line)
                if (norm.length >= 2 && seenLead.add(norm)) {
                    leadingCounts[norm] = (leadingCounts[norm] ?: 0) + 1
                }
            }
            val seenTrail = HashSet<String>()
            for (line in nonBlank.takeLast(4)) {
                if (line.length > 140) continue
                val norm = normalizeLabel(line)
                if (norm.length >= 2 && seenTrail.add(norm)) {
                    trailingCounts[norm] = (trailingCounts[norm] ?: 0) + 1
                }
            }
        }
        val threshold = maxOf(3, (sampled + 1) / 2)
        val result = if (sampled < 3) {
            Boilerplate()
        } else {
            Boilerplate(
                leading = leadingCounts.filterValues { it >= threshold }.keys,
                trailing = trailingCounts.filterValues { it >= threshold }.keys,
            )
        }
        return storeResult(result)
    }

    private fun stripLeadingAndTrailingMetadata(
        text: String,
        book: BookIndex,
        chapter: Chapter,
        boilerplate: Boilerplate,
    ): String {
        val lines = text.split('\n')
        val splitCandidates = listOfNotNull(splitHeadingParts(chapter.heading), splitHeadingParts(chapter.title))
        var start = 0
        var strippedLead = 0
        while (start < lines.size && strippedLead < 10) {
            val raw = lines[start].trim()
            if (raw.isEmpty() || isDecorativeDivider(raw)) {
                start++
                continue
            }
            val splitMatched = splitCandidates.any { (left, right) ->
                if (!sameNormalized(raw, left)) return@any false
                var nextIdx = start + 1
                while (nextIdx < lines.size && lines[nextIdx].trim().isEmpty()) nextIdx++
                nextIdx < lines.size && sameNormalized(lines[nextIdx].trim(), right)
            }
            if (splitMatched) {
                var nextIdx = start + 1
                while (nextIdx < lines.size && lines[nextIdx].trim().isEmpty()) nextIdx++
                start = nextIdx + 1
                strippedLead += 2
                continue
            }
            val norm = normalizeLabel(raw)
            val isMetadata = (norm.length >= 2 && norm in boilerplate.leading) ||
                isChapterHeadingLine(raw, chapter) ||
                isBookTitleLine(raw, book.title) ||
                isAuthorLine(raw, book.author) ||
                isSourceCreditLine(raw) ||
                isVolumeLabel(raw)
            if (isMetadata) {
                start++
                strippedLead++
                continue
            }
            break
        }
        var end = lines.size
        var strippedTrail = 0
        while (end > start && strippedTrail < 6) {
            val raw = lines[end - 1].trim()
            if (raw.isEmpty()) {
                end--
                continue
            }
            if (isTrailingNoiseLine(raw, boilerplate)) {
                end--
                strippedTrail++
                continue
            }
            break
        }
        return lines.subList(start, end).joinToString("\n").trim()
    }

    private fun chapterText(
        id: String,
        archive: Archive,
        book: BookIndex,
        chapter: Chapter,
        persistBoilerplate: Boolean = false,
    ): String {
        val document = archive.document(archive.chapter(chapter.path))
        val body = document.body()
        body.select(IGNORED_TAGS).remove()
        if (book.legacy) {
            // Saved sentence positions refer to the original text, including its paragraph breaks.
            val full = extractPlainText(body).ifBlank { document.title() }
            val text = if (chapter.heading != null && full.substringBefore('\n').trim() == chapter.heading) {
                full.substringAfter('\n', "").trim().ifEmpty { full }
            } else full
            return Cleaner.stripLinks(text).lineSequence().joinToString("\n") { it.trim() }
                .replace(blankLines, "\n\n").trim().ifEmpty { full }
        }
        val pruned = body.clone().also(::removeChromeElements)
        val full = extractPlainText(pruned).ifBlank { extractPlainText(body) }.ifBlank { document.title() }
        val linkCleaned = Cleaner.stripLinks(full).lineSequence().joinToString("\n") { it.trim() }
            .replace(blankLines, "\n\n").trim().ifEmpty { full }
        val boilerplate = getBoilerplate(id, archive, book, persist = persistBoilerplate)
        val stripped = stripLeadingAndTrailingMetadata(linkCleaned, book, chapter, boilerplate)
        return stripped.replace(blankLines, "\n\n").trim().ifEmpty { linkCleaned }
    }

    private fun copyCover(archive: Archive, pkg: Package, id: String) {
        val image = pkg.manifest.values.firstOrNull { "cover-image" in it.properties && it.type.startsWith("image/", ignoreCase = true) }
            ?: pkg.manifest[pkg.coverId]?.takeIf { it.type.startsWith("image/", ignoreCase = true) }
            ?: pkg.manifest.values.firstOrNull {
                it.type.startsWith("image/") && (it.href.contains("cover", true) || it.id.contains("cover", true))
            }
            ?: return
        val entry = archive.resolve(pkg.directory, image.href) ?: return
        val extension = when (image.type.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/svg+xml" -> "svg"
            "image/gif" -> "gif"
            else -> "jpg"
        }
        runCatching {
            val target = File(coverDir(), "$id.$extension")
            writeAtomically(target) { tmp ->
                archive.read(entry) { input -> tmp.outputStream().use { input.copyTo(it, COPY_BUFFER_BYTES) } }
            }
        }
    }

    private fun writeAtomically(target: File, write: (File) -> Unit) {
        val temp = File.createTempFile("epub-", ".tmp", target.parentFile)
        try {
            write(temp)
            if (!temp.renameTo(target)) throw ApiError(500, "Không lưu được tệp EPUB")
        } finally {
            temp.delete()
        }
    }

    private fun saveIndex(id: String, index: BookIndex, boilerplate: Boilerplate? = null) {
        runCatching {
            val data = buildJsonObject {
                if (!index.legacy) put("v", INDEX_VERSION)
                put("title", index.title)
                put("author", index.author)
                if (boilerplate != null) {
                    put("lead", JsonArray(boilerplate.leading.map { JsonPrimitive(it) }))
                    put("trail", JsonArray(boilerplate.trailing.map { JsonPrimitive(it) }))
                }
                put("chapters", JsonArray(index.chapters.map { chapter ->
                    buildJsonObject {
                        put("path", chapter.path)
                        put("title", chapter.title)
                        chapter.heading?.let { put("heading", it) }
                    }
                }))
            }
            writeAtomically(indexFile(id, index.legacy)) { it.writeText(data.toString()) }
        }
        indexInMemory(id, index)
        if (boilerplate != null) cacheBoilerplate(id, boilerplate)
    }

    private fun readIndex(id: String, legacy: Boolean): BookIndex? {
        synchronized(indices) { indices[id] }?.let { return it }
        val indexPath = indexFile(id, legacy)
        if (indexPath.length() !in 1..MAX_INDEX_BYTES) return null
        return runCatching {
            val data = Json.parseToJsonElement(indexPath.readText()).jsonObject
            if (!legacy && data["v"]?.jsonPrimitive?.intOrNull != INDEX_VERSION) return null
            val items = data.getValue("chapters").jsonArray
            require(items.size in 1..MAX_ENTRIES)
            val index = BookIndex(data.getValue("title").jsonPrimitive.content,
                data.getValue("author").jsonPrimitive.content, items.map {
                    val item = it.jsonObject
                    Chapter(item.getValue("path").jsonPrimitive.content, item.getValue("title").jsonPrimitive.content,
                        item["heading"]?.jsonPrimitive?.contentOrNull)
                }, legacy)
            val leadArray = data["lead"] as? JsonArray
            val trailArray = data["trail"] as? JsonArray
            if (!legacy && leadArray != null && trailArray != null) {
                cacheBoilerplate(
                    id,
                    Boilerplate(
                        leading = leadArray.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.toSet(),
                        trailing = trailArray.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.toSet(),
                    ),
                )
            }
            indexInMemory(id, index)
            index
        }.getOrNull()
    }

    private fun checkedBook(id: String): File = file(id).also {
        if (!it.isFile) throw ApiError(404, "Không tìm thấy EPUB")
        if (it.length() > MAX_BOOK_BYTES) throw ApiError(400, "EPUB vượt giới hạn 200 MB")
    }

    private fun getIndex(id: String, book: File): BookIndex {
        val legacy = book.name == "$id.epub"
        readIndex(id, legacy)?.let { return it }
        return ZipFile(book).use { zip ->
            val archive = Archive(zip)
            val index = buildIndex(archive, archive.packageData(), "Truyện EPUB", legacy)
            val boilerplate = if (legacy) null else getBoilerplate(id, archive, index)
            saveIndex(id, index, boilerplate)
            index
        }
    }

    fun parse(raw: ByteArray, filename: String): JsonObject {
        if (raw.size.toLong() !in 1..MAX_BOOK_BYTES) throw ApiError(400, "EPUB rỗng hoặc vượt giới hạn 200 MB")
        val temp = File.createTempFile("epub-import-", ".epub", epubDir())
        try {
            temp.writeBytes(raw)
            return parse(temp, filename)
        } finally {
            temp.delete()
        }
    }

    fun parse(source: File, filename: String, includeFirstContent: Boolean = true): JsonObject {
        val size = source.length()
        if (!source.isFile || size !in 1..MAX_BOOK_BYTES) throw ApiError(400, "EPUB rỗng hoặc vượt giới hạn 200 MB")
        val digest = MessageDigest.getInstance("SHA-256")
        source.inputStream().buffered(COPY_BUFFER_BYTES).use { input ->
            val buffer = ByteArray(COPY_BUFFER_BYTES)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val id = "epub-" + digest.digest().take(12).joinToString("") { "%02x".format(it) }
        val target = file(id)
        val savedIndex = if (target.isFile) getIndex(id, target) else null
        val (index, firstText) = ZipFile(source).use { zip ->
            val archive = Archive(zip)
            val pkg = archive.packageData()
            val index = savedIndex ?: buildIndex(archive, pkg, filename, legacy = false)
            val firstText = chapterText(id, archive, index, index.chapters.first())
            val boilerplate = if (index.legacy) null else getBoilerplate(id, archive, index)
            if (firstText.isBlank()) throw ApiError(400, "Chương đầu của EPUB không có văn bản")
            if (savedIndex == null) writeAtomically(target) { source.copyTo(it, overwrite = true, bufferSize = COPY_BUFFER_BYTES) }
            copyCover(archive, pkg, id)
            saveIndex(id, index, boilerplate)
            index to firstText
        }
        return buildJsonObject {
            writeBookInfo(id, index)
            put("epubId", id)
            put("firstTitle", index.chapters.first().title)
            if (includeFirstContent) put("firstContent", firstText)
            put("fileName", filename)
            put("fileSizeBytes", size)
        }
    }

    private fun JsonObjectBuilder.writeBookInfo(id: String, index: BookIndex) {
        put("id", id)
        put("title", index.title)
        put("author", index.author)
        put("coverUrl", cover(id))
        put("color", colors[Math.floorMod(index.title.hashCode(), colors.size)])
        put("totalChapters", index.chapters.size)
        put("chapters", JsonArray(index.chapters.mapIndexed { number, chapter ->
            buildJsonObject {
                put("id", number.toString())
                put("title", chapter.title)
                put("url", "epub://$id/$number")
            }
        }))
    }

    fun info(id: String): JsonObject {
        val index = getIndex(id, checkedBook(id))
        return buildJsonObject { writeBookInfo(id, index) }
    }

    fun delete(id: String): Boolean {
        val book = file(id)
        synchronized(indices) { indices.remove(id) }
        synchronized(boilerplates) { boilerplates.remove(id) }
        val index = indexFile(id, legacy = book.name == "$id.epub")
        if (index.exists() && !index.delete()) return false
        coverDir().listFiles()?.filter { it.nameWithoutExtension == id }?.forEach {
            if (!it.delete()) return false
        }
        return !book.exists() || book.delete()
    }

    fun chapter(id: String, index: Int): JsonObject {
        val archive = checkedBook(id)
        val book = getIndex(id, archive)
        val chapter = book.chapters.getOrNull(index) ?: throw ApiError(404, "Chương không tồn tại")
        val text = ZipFile(archive).use { zip ->
            val reader = Archive(zip)
            chapterText(id, reader, book, chapter, persistBoilerplate = true)
        }
        if (text.isBlank()) throw ApiError(422, "Chương EPUB không có văn bản")
        return buildJsonObject {
            put("title", chapter.title)
            put("story_title", book.title)
            put("content", text)
            put("next_url", if (index + 1 < book.chapters.size) JsonPrimitive("epub://$id/${index + 1}") else JsonNull)
            put("prev_url", if (index > 0) JsonPrimitive("epub://$id/${index - 1}") else JsonNull)
            put("chapter_url", "epub://$id/$index")
            put("cover_url", cover(id))
            put("chapter_index", index)
            put("total_chapters", book.chapters.size)
        }
    }
}

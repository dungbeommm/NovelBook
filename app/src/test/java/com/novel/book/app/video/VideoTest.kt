package com.novel.book.app.video

import com.novel.book.app.engine.extensions.*
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import com.novel.book.app.model.ChapterFilter
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VideoTest {
    @get:Rule val folder = TemporaryFolder()
    private val policy = MediaPolicy(listOf("cdn.example.org"))

    @Test fun packageToQuickJsPlaybackAndSourceIsolation() = runBlocking {
        val store = NovelBookExtensionStore
        store.initForDir(folder.newFolder("store"))
        val fixture = listOf(File("src/test/resources/video_catalog"), File("app/src/test/resources/video_catalog"))
            .first { File(it, "plugin.json").isFile }
        val fixtureCatalog = File(fixture, "plugin.json").readBytes()
        val repo = NovelBookExtensionInstaller.syncRepoFromBytes(NovelBookMahoaCodec.LEGACY_VIDEO_CATALOG, fixtureCatalog)
        val item = repo.items.single()
        assertEquals(NovelBookMahoaCodec.VIDEO_PACKAGE, item.path)
        val bytes = File(fixture, "open-movies.zip").readBytes()
        val installed = NovelBookExtensionInstaller.installZipBytesInternal(bytes, item.path, repoItemFallback = item)
        val externalUrl = "https://catalog.example.org/video/plugin.json"
        val externalCatalog = fixtureCatalog.toString(Charsets.UTF_8)
            .replace(NovelBookMahoaCodec.VIDEO_PACKAGE, "https://catalog.example.org/video/extension.zip")
        NovelBookExtensionInstaller.syncRepoFromBytes(externalUrl, externalCatalog.toByteArray())
        NovelBookExtensionInstaller.syncRepoFromBytes(
            NovelBookMahoaCodec.VIDEO_CATALOG, externalCatalog.toByteArray(),
        )
        store.reload()
        // Old placeholder catalog cache disappears without deleting any installed
        // extension; the real bucket video catalog keeps its items.
        assertTrue(store.snapshot().repoItems[NovelBookMahoaCodec.LEGACY_VIDEO_CATALOG].orEmpty().isEmpty())
        assertFalse(store.snapshot().repos.any { it.url == NovelBookMahoaCodec.LEGACY_VIDEO_CATALOG })
        assertEquals(1, store.snapshot().repoItems[NovelBookMahoaCodec.VIDEO_CATALOG].orEmpty().size)
        assertEquals(1, store.snapshot().repos.single { it.url == NovelBookMahoaCodec.VIDEO_CATALOG }.itemCount)
        assertEquals(1, store.snapshot().repoItems[externalUrl].orEmpty().size)
        assertEquals(installed.id, store.videoExtensions().single().id)
        assertFalse(store.browsableExtensions().any { it.id == installed.id })
        assertNull(store.findForUrl(installed.metadata.source))
        assertNull(store.findBySearchKey(store.searchKeyFor(installed)))
        assertFalse(NovelBookExtensionPolicy.isTextNovelType("video"))
        listOf("novel", "comic", "tts", "addon").forEach { assertTrue(NovelBookExtensionPolicy.isSupportedType(it)) }
        // Search exposes video sources under video:<id> keys only.
        assertEquals(listOf("video:${installed.id}"), store.videoSearchKeys())
        assertEquals(installed.id, store.findByVideoSearchKey("video:${installed.id}")?.id)
        assertNull(store.findByVideoSearchKey(store.searchKeyFor(installed)))
        val hits = videoSearchHits(installed.id, "")
        assertEquals(3, hits.size)
        assertTrue(hits.all { it.videoFilmId != null && it.extensionId == installed.id })
        val source = VideoSource(installed.id)
        assertTrue(source.categories().isEmpty())
        assertEquals(3, source.browse("").size)
        assertTrue(source.browse("sintel").any { it.id == "sintel" })
        val film = source.detail("blender")
        assertEquals(listOf("bunny", "sintel"), film.episodes.map { it.id })
        val hls = source.resolve("blender", "bunny")
        assertEquals("hls", hls.streams.single().format)
        assertTrue(hls.captions.single().vtt!!.startsWith("WEBVTT"))
        val mp4 = source.resolve("blender", "sintel")
        assertEquals(3, mp4.streams.count { it.format == "mp4" })
        val declared = runCatching { source.resolve("blender", "missing") }.exceptionOrNull() as? VideoFailure
        assertEquals(VideoFailureKind.SCRIPT_REJECTED, declared?.kind)
        store.setEnabled(installed.id, false)
        assertTrue(runCatching { VideoSource(installed.id) }.isFailure)
    }

    @Test fun optionalGenresLoadFromExampleZipAndDoNotRestrictSearch() = runBlocking {
        val sample = listOf(File("../examples/open-movies"), File("examples/open-movies"))
            .first { File(it, "plugin.json").isFile }
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            sample.walkTopDown().filter { it.isFile }.forEach { file ->
                zip.putNextEntry(ZipEntry(file.relativeTo(sample).invariantSeparatorsPath))
                zip.write(file.readBytes())
                zip.closeEntry()
            }
        }
        val store = NovelBookExtensionStore
        store.initForDir(folder.newFolder("categories"))
        val installed = NovelBookExtensionInstaller.installZipBytesInternal(bytes.toByteArray())
        store.reload()
        val source = VideoSource(installed.id)
        assertEquals(listOf("comedy", "adventure", "collection"), source.categories().map { it.id })
        val hit = videoSearchHits(installed.id, "", "comedy").single()
        assertEquals("bunny", hit.videoFilmId)
        assertEquals(installed.id, hit.extensionId)
        assertEquals(listOf("sintel"), videoSearchHits(installed.id, "sintel", "comedy")
            .filter { it.videoFilmId == "sintel" }.map { it.videoFilmId })
        assertEquals("", filmPageForCopy(installed.id, "bunny", hit.url))
        val publicPage = "https://download.blender.org/film/bunny"
        assertEquals(publicPage, filmPageForCopy(installed.id, "bunny", publicPage))
        assertEquals("", filmPageForCopy(installed.id, "bunny", "$publicPage.mp4"))
        assertEquals(listOf("bunny"), source.browse("", "comedy").map { it.id })
        assertEquals(listOf("sintel"), source.browse("", "adventure").map { it.id })
        assertTrue(source.browse("sintel", "comedy").any { it.id == "sintel" })
        assertEquals(3, source.browse("").size)
    }

    @Test fun filmLabelsPreserveNamesAndHideTheVideoType() {
        assertEquals("Phim", filmSourceLabel("Video"))
        assertEquals("KKPhim", filmSourceLabel("KKPhim Video"))
        assertEquals("Demo Phim", filmSourceLabel("Demo Video"))
        assertEquals("VideoLab", filmSourceLabel("VideoLab"))
        assertEquals("Phim", NovelBookMahoaCodec.builtInCatalogForUrl(NovelBookMahoaCodec.VIDEO_CATALOG)?.label)
    }

    @Test fun quickPlayResumesOnlyTheSameSourceAndTitle() {
        val film = Film(Title("series", "Series"), listOf(Episode("one", "Tập 1"), Episode("two", "Tập 2")))
        val last = Watch("source", film.title, "two", "Tập 2", 9000, 20000, 123)
        fun index(vararg rows: Watch) = VideoState(source = "source",
            library = ShelfData(history = rows.toList())).quickPlayIndex(film)
        assertEquals(0, index())
        assertEquals(0, index(last.copy(source = "other"), last.copy(title = Title("other", "Series"))))
        assertEquals(0, index(last.copy(episode = "deleted")))
        assertEquals(1, index(last.copy(source = "other"), last))
    }

    @Test fun rejectDuplicateAndMalformedCategories() {
        val item = """{"id":"anime","name":"Hoạt hình"}"""
        for (raw in listOf("[$item,$item]", """[{"id":"../bad","name":"Mục"}]""",
            """[{"id":"id","name":" "}]""", List(101) { """{"id":"$it","name":"Tên"}""" }.joinToString(",", "[", "]"))) {
            assertTrue(runCatching { VideoContract.categories(Json.parseToJsonElement(raw)) }.isFailure)
        }
    }

    @Test fun savedFilmResumesWithinItsSourceAndEpisodeFiltersKeepOriginalIndices() {
        val title = Title("id", "Tên")
        val film = Film(title, listOf(Episode("a", "Mở đầu"), Episode("b", "Gặp lại"), Episode("c", "Kết")))
        val saved = Watch("source", title, "a", "Mở đầu", 0L, 0L, 0L)
        val latest = saved.copy(episode = "b", position = 25L, duration = 100L, updated = 2L)
        val history = listOf(latest.copy(source = "other", position = 100L), latest,
            saved.copy(position = 100L, duration = 100L, updated = 1L))
        assertEquals(latest, ShelfData(history = history).latestFor(saved))
        val rows = film.episodeRows("source", history, current = 2)
        assertEquals(.25f, rows[1].progress, .001f)
        assertEquals(listOf(2, 3), filterEpisodes(rows, ChapterFilter.LISTENING, "").map { it.index })
        assertEquals(1, filterEpisodes(rows, ChapterFilter.HEARD, "").single().index)
        assertEquals(3, filterEpisodes(rows, ChapterFilter.ALL, "tập 3").single().index)
        assertEquals(2, filterEpisodes(rows, ChapterFilter.ALL, "GẶP").single().index)
    }

    @Test fun videoCatalogIsRealBucketCatalog() {
        assertEquals(
            "https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/Extensions/video.json",
            NovelBookMahoaCodec.VIDEO_CATALOG,
        )
        assertNotNull(NovelBookMahoaCodec.builtInCatalogForUrl(NovelBookMahoaCodec.VIDEO_CATALOG))
        // MaHoa folder-catalog shape (Extensions/video.json) parses like the
        // other built-in catalogs, with type/category/version carried through.
        val catalog = NovelBookExtensionInstaller.parseRepoJson(
            NovelBookMahoaCodec.VIDEO_CATALOG,
            """{"bucket":"uri410/NovelBook_Extend_MaHoa","type":"extensions","category":"video",""" +
                """"folder":"Extensions/video","encoded":true,"encoding":"novelbook_mahoa","count":1,"items":[""" +
                """{"name":"KKPhim Video","website":"kkphim.com","website_url":"https://kkphim.com",""" +
                """"author":"uri410","version":2,"type":"video","category":"video",""" +
                """"description":"Xem phim","locale":"vi_VN",""" +
                """"file":"Extensions/video/kkphim.com/KKPhimVideo.zip.mahoa.txt",""" +
                """"download_link":"https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/Extensions/video/kkphim.com/KKPhimVideo.zip.mahoa.txt",""" +
                """"size":18270,"original_file":"Extensions/video/kkphim.com/KKPhimVideo.zip","original_size":5709,""" +
                """"sha256":"b45a2f785eda88735007bb66938bb5a87190d2bbe4c4aaaff075c1ed9dd61973",""" +
                """"method":"bytes","pad_bits":3,""" +
                """"icon":"https://huggingface.co/buckets/uri410/NovelBook_Extend_MaHoa/resolve/Extensions/video/kkphim.com/KKPhimVideo.icon.png"}]}""",
        )
        val item = catalog.items.single()
        assertEquals("KKPhim Video", item.name)
        assertEquals("video", item.type)
        assertEquals(2, item.version)
        assertTrue(item.path.endsWith("Extensions/video/kkphim.com/KKPhimVideo.zip.mahoa.txt"))
        assertEquals(1, catalog.repo.itemCount)
        val base = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        assertFalse(File(base, "video_catalog/plugin.json").exists())
    }

    @Test fun rejectsInvalidDataAndUnsafeRequests() {
        listOf("http://cdn.example.org/a", "https://user@cdn.example.org/a", "https://127.0.0.1/a",
            "https://other.example.org/a", "file:///a", "https://cdn.example.org:8443/a").forEach {
            assertTrue(runCatching { policy.url(it) }.isFailure)
        }
        listOf("127.0.0.1", "192.168.0.2", "metadata.google.internal").forEach {
            assertTrue(runCatching { MediaPolicy(listOf(it)) }.isFailure)
        }
        listOf("Cookie" to "x", "Authorization" to "x", "Referer" to "https://other.example.org/",
            "User-Agent" to "x\r\nX: 1").forEach {
            assertTrue(runCatching { policy.headers(mapOf(it)) }.isFailure)
        }
        assertEquals("video/*", policy.headers(mapOf("Accept" to "video/*"))["Accept"])
        assertTrue(runCatching { videoId("https://cdn.example.org/movie?token=x") }.isFailure)
        assertTrue(runCatching { VideoContract.media(Json.parseToJsonElement("""{"streams":[]}"""), policy) }.isFailure)
        assertTrue(runCatching { VideoContract.media(Json.parseToJsonElement(
            """{"streams":[{"format":"dash"}]}"""), policy) }.exceptionOrNull() is UnsupportedVideo)
        val row = """{"id":"x","name":"X"}"""
        assertTrue(runCatching { VideoContract.titles(Json.parseToJsonElement("[$row,$row]")) }.isFailure)
    }

    @Test fun videoErrorsUseBoundedFixedCategoriesWithoutExposingScriptPayloads() {
        val config = """{"code":1,"data":"Vào Cấu hình, nhập đúng slug phim có quyền phát, chọn CDN đã được xác nhận và bật xác nhận quyền phát."}"""
        val noStream = """{"code":1,"data":"API không trả luồng HTTPS trực tiếp từ CDN đã chọn, hoặc luồng không tương thích. Không mở máy chủ khác."}"""
        val secret = """{"code":1,"data":"https://private.example.org/movie?token=secret-not-for-ui"}"""
        assertEquals(VideoFailureKind.SCRIPT_CONFIGURATION, declaredVideoFailure(config))
        assertEquals(VideoFailureKind.NO_VERIFIED_STREAM, declaredVideoFailure(noStream))
        assertEquals(VideoFailureKind.SCRIPT_REJECTED, declaredVideoFailure(secret))
        assertEquals(VideoFailureKind.SCRIPT_REJECTED, declaredVideoFailure("x".repeat(5000)))
        assertFalse(videoLoadFailureNotice(VideoFailure(declaredVideoFailure(secret))).contains("secret-not-for-ui"))
        assertFalse(videoLoadFailureNotice(java.io.IOException("https://private.example.org/movie?token=secret-not-for-ui")).contains("private.example.org"))
        assertEquals("Nguồn trả HTTP 403.", videoLoadFailureNotice(SourceHttp(403)))

        fun kind(block: () -> Unit) = (runCatching(block).exceptionOrNull() as? VideoFailure)?.kind
        assertEquals(VideoFailureKind.ADDRESS, kind { policy.url("http://cdn.example.org/a") })
        assertEquals(VideoFailureKind.ADDRESS, kind { policy.url("https://other.example.org/a") })
        assertEquals(VideoFailureKind.HEADERS, kind { policy.headers(mapOf("Authorization" to "secret-not-for-ui")) })
        assertEquals(VideoFailureKind.REDIRECT, kind { policy.redirect(policy.url("https://cdn.example.org/a"), "https://other.example.org/a", 0) })
        // Redirect to another declared host is allowed (Invidious companion).
        val companionPolicy = MediaPolicy(listOf("yt.example.org", "*.example.org"))
        assertEquals("yt-comp1.example.org",
            companionPolicy.redirect(companionPolicy.url("https://yt.example.org/videoplayback"),
                "https://yt-comp1.example.org/videoplayback", 0).host)
        assertEquals(VideoFailureKind.MALFORMED, kind {
            checkedVideoMetadata { VideoContract.media(Json.parseToJsonElement("""{"notStreams":1}"""), policy) }
        })
        assertTrue(runCatching {
            checkedVideoMetadata { VideoContract.media(Json.parseToJsonElement("""{"streams":[]}"""), policy) }
        }.exceptionOrNull() is UnsupportedVideo)
    }

    @Test fun publicFilmPageLinksAreOptionalAndNeverStreamUris() {
        val detail = Json.parseToJsonElement("""{"id":"movie","name":"Movie","pageUrl":"https://cdn.example.org/film/movie"}""")
        val toc = Json.parseToJsonElement("""[{"id":"episode","name":"Episode","pageUrl":"https://cdn.example.org/film/movie/episode"}]""")
        val film = VideoContract.film("movie", detail, toc, policy)
        assertEquals("https://cdn.example.org/film/movie", film.title.pageUrl)
        assertEquals("https://cdn.example.org/film/movie/episode", film.episodes.single().pageUrl)
        fun title(raw: String) = VideoContract.title(Json.parseToJsonElement(raw).let {
            it as kotlinx.serialization.json.JsonObject
        }, policy)
        assertEquals("", title("""{"id":"movie","name":"Movie"}""").pageUrl)
        listOf("http://cdn.example.org/film", "https://other.example.org/film", "https://cdn.example.org/film?key=secret",
            "https://cdn.example.org/video.mp4", "https://cdn.example.org/a.m3u8", "https://cdn.example.org/a.jpg").forEach { raw ->
            assertEquals("", title("""{"id":"movie","name":"Movie","pageUrl":"$raw"}""").pageUrl)
        }
    }

    @Test fun validateRedirectsAndFailureHandling() {
        val origin = policy.url("https://cdn.example.org/a/b")
        assertEquals("/a/c", policy.redirect(origin, "c", 0).encodedPath)
        listOf(null, "", "//elsewhere.org/", "http://cdn.example.org/", "https://cdn.example.org:1234").forEach {
            assertTrue(runCatching { policy.redirect(origin, it, 0) }.isFailure)
        }
        // YouTube live segment chains (rr*.c.youtube.com -> rr*.c.youtube.com
        // -> ...) run longer than 3 hops from some regions; each hop is
        // still host-validated, so allow up to 8.
        assertEquals("/a/c", policy.redirect(origin, "c", 7).encodedPath)
        assertTrue(runCatching { policy.redirect(origin, "c", 8) }.isFailure)
        val client = policy.client().newBuilder().addInterceptor {
            throw java.net.UnknownHostException("offline")
        }.build()
        val request = okhttp3.Request.Builder().url(origin).build()
        assertTrue(runCatching { client.newCall(request).execute().close() }.exceptionOrNull() is java.net.UnknownHostException)
    }

    @Test fun wildcardMediaHostsAndAdaptiveAudioUrl() {
        val ytPolicy = MediaPolicy(listOf("yt.chocolatemoo53.com", "*.chocolatemoo53.com",
            "*.googlevideo.com", "*.youtube.com"))
        assertEquals("rr1---sn-x.googlevideo.com",
            ytPolicy.url("https://rr1---sn-x.googlevideo.com/videoplayback").host)
        assertEquals("yt-comp3.chocolatemoo53.com",
            ytPolicy.url("https://yt-comp3.chocolatemoo53.com/videoplayback").host)
        assertEquals("rr4---sn-x.c.youtube.com",
            ytPolicy.url("https://rr4---sn-x.c.youtube.com/seg.ts").host)
        assertTrue(runCatching { ytPolicy.url("https://evilgooglevideo.com/a") }.isFailure)
        assertTrue(runCatching { ytPolicy.url("https://googlevideo.com.evil.org/a") }.isFailure)
        listOf("*.com", "*.co.uk", "*.*.example.org", "*.example").forEach {
            assertTrue(runCatching { MediaPolicy(listOf(it)) }.isFailure)
        }
        val media = VideoContract.media(Json.parseToJsonElement(
            """{"streams":[{"label":"720p","format":"mp4","url":"https://yt.chocolatemoo53.com/videoplayback?v=1","audioUrl":"https://yt.chocolatemoo53.com/videoplayback?a=1"}]}"""),
            ytPolicy)
        assertEquals("https://yt.chocolatemoo53.com/videoplayback?a=1", media.streams.single().audioUrl)
        assertFalse(media.streams.single().live)
        val liveMedia = VideoContract.media(Json.parseToJsonElement(
            """{"streams":[{"label":"Trực tiếp 480p","format":"hls","live":true,"url":"https://www.youtube.com/api/manifest/hls_playlist/x","audioUrl":"https://www.youtube.com/api/manifest/hls_playlist/a"}]}"""),
            ytPolicy)
        assertTrue(liveMedia.streams.single().live)
        assertTrue(runCatching { VideoContract.media(Json.parseToJsonElement(
            """{"streams":[{"label":"720p","format":"mp4","url":"https://yt.chocolatemoo53.com/v","audioUrl":"https://other.example.org/a"}]}"""),
            ytPolicy) }.isFailure)
    }

    @Test fun videoExtensionPostJsonToDeclaredHostOnly() {
        val ytPolicy = MediaPolicy(listOf("*.youtube.com", "*.googlevideo.com"))
        fun spec(
            url: String = "https://www.youtube.com/youtubei/v1/player",
            method: String = "POST",
            headers: Map<String, String> = mapOf(
                "Content-Type" to "application/json",
                "User-Agent" to "com.google.android.apps.youtube.vr.oculus/1.65.10",
                "X-Goog-Api-Format-Version" to "2",
            ),
            body: String? = """{"videoId":"dQw4w9WgXcQ"}""",
            bodyType: String = "string",
            params: Map<String, String>? = null,
        ) = NovelBookHttpSpec(url, method, headers, emptyMap(), params, bodyType, body, null, 0)
        val post = videoHttpRequest(ytPolicy, spec())
        assertEquals("POST", post.method)
        assertEquals("www.youtube.com", post.url.host)
        assertTrue(post.body?.contentType()?.toString()?.startsWith("application/json") == true)
        assertEquals("2", post.header("X-Goog-Api-Format-Version"))
        assertNull(post.header("Content-Type")) // carried by the request body
        // Undeclared host, credential headers, non-JSON and oversized
        // bodies, form params and other methods all stay blocked.
        listOf(
            spec(url = "https://other.example.org/youtubei/v1/player"),
            spec(headers = mapOf("Content-Type" to "application/json", "Authorization" to "x")),
            spec(headers = mapOf("Content-Type" to "application/json", "Cookie" to "x")),
            spec(headers = mapOf("Content-Type" to "text/plain")),
            spec(headers = emptyMap()),
            spec(body = "x".repeat(65_537)),
            spec(body = null),
            spec(bodyType = "blob"),
            spec(params = mapOf("a" to "b")),
            spec(method = "PUT"),
            spec(method = "DELETE"),
        ).forEach { assertTrue(runCatching { videoHttpRequest(ytPolicy, it) }.isFailure) }
        // GET is unchanged: no body, POST-only headers still rejected.
        val get = videoHttpRequest(ytPolicy, spec(
            method = "GET", body = null, bodyType = "none",
            headers = mapOf("User-Agent" to "ua", "Accept" to "application/json")))
        assertEquals("GET", get.method)
        assertNull(get.body)
        assertTrue(runCatching {
            videoHttpRequest(ytPolicy, spec(method = "GET", body = null, bodyType = "none",
                headers = mapOf("X-Goog-Api-Format-Version" to "2")))
        }.isFailure)
    }

    @Test fun dockOwnershipIsIndependentOfPagesSheetsAndExpansion() {
        assertTrue(hasFilmDock(true, true, false, false))
        assertFalse(hasFilmDock(false, true, false, false))
        assertFalse(hasFilmDock(true, false, false, false))
        assertFalse(hasFilmDock(true, true, true, false))
        assertFalse(hasFilmDock(true, true, false, true))
    }

    @Test fun videoGlassRemainsStableUntilExitCompletes() {
        fun work(current: Boolean, target: Boolean, ready: Boolean = true,
                 modal: Boolean = false, pip: Boolean = false, error: Boolean = false,
                 glass: Boolean = true) =
            videoBackdropWork(glass, pip, current, target, modal, error, ready)
        assertEquals(VideoBackdropWork(true, false), work(false, true, ready = false))
        assertEquals(VideoBackdropWork(true, true), work(false, true))
        assertEquals(VideoBackdropWork(true, false), work(true, false))
        assertEquals(VideoBackdropWork(false, false), work(false, false))
        assertEquals(VideoBackdropWork(true, true), work(false, false, modal = true))
        assertEquals(VideoBackdropWork(true, false), work(false, false, error = true))
        assertEquals(VideoBackdropWork(false, false), work(true, true, pip = true))
        assertEquals(VideoBackdropWork(false, false), work(true, true, glass = false))
    }

    @Test fun optionalCoverAcceptsOnlyStableImageOnSourceHost() {
        fun title(extra: String = "", source: String = "video-source", p: MediaPolicy? = policy) =
            VideoContract.title(Json.parseToJsonElement("""{"id":"movie","name":"Movie"$extra}""").let {
                it as kotlinx.serialization.json.JsonObject
            }, p, source)
        assertEquals("", title().coverUrl)
        assertEquals("", title(",\"coverUrl\":null").coverUrl)
        assertEquals("", title(",\"coverUrl\":{}").coverUrl)
        val valid = title(",\"coverUrl\":\"https://cdn.example.org/posters/a.jpg\"")
        assertEquals("https://cdn.example.org/posters/a.jpg", valid.coverUrl)
        assertEquals("video-source", valid.coverSource)
        assertEquals("", title(",\"coverUrl\":\"https://cdn.example.org/a.jpg\"", p = null).coverUrl)
        assertEquals("", title(",\"coverUrl\":\"https://cdn.example.org/a.jpg\"", source = "").coverSource)
        listOf(
            "http://cdn.example.org/a.jpg",
            "https://other.example.org/a.jpg",
            "https://user:secret@cdn.example.org/a.jpg",
            "https://cdn.example.org/a.jpg?token=secret",
            "https://cdn.example.org/a.jpg#frag",
            "https://cdn.example.org/movie.mp4",
            "https://cdn.example.org/api/private",
            "https://cdn.example.org:8443/a.jpg",
            "data:image/png;base64,abc",
            "file:///a.jpg",
        ).forEach { url ->
            val row = title(",\"coverUrl\":\"$url\"")
            assertEquals("", row.coverUrl)
            assertEquals("", row.coverSource)
            assertEquals("Movie", row.name)
        }
        val list = VideoContract.titles(Json.parseToJsonElement(
            """[{"id":"movie","name":"Movie","coverUrl":"https://cdn.example.org/a.webp"}]"""
        ), policy, "video-source")
        assertEquals("https://cdn.example.org/a.webp", list.single().coverUrl)
        val film = VideoContract.film("movie", Json.parseToJsonElement(
            """{"id":"movie","name":"Movie","coverUrl":"https://cdn.example.org/a.png"}"""
        ), Json.parseToJsonElement("""[{"id":"full","name":"Full"}]"""), policy, "video-source")
        assertEquals("video-source", film.title.coverSource)
        assertEquals("https://cdn.example.org/a.png", film.title.coverUrl)
        // Same-origin image redirects retain the image-specific validation;
        // normal video URL handling remains unchanged.
        assertEquals("/b.jpg", policy.redirect(policy.coverUrl("https://cdn.example.org/a.jpg"), "/b.jpg", 0).encodedPath)
        assertTrue(runCatching { policy.coverUrl(policy.redirect(policy.coverUrl("https://cdn.example.org/a.jpg"), "/not-image", 0).toString()) }.isFailure)
        assertTrue(runCatching { policy.redirect(policy.coverUrl("https://cdn.example.org/a.jpg"), "https://other.example.org/b.jpg", 0) }.isFailure)
    }

    @Test fun playbackAndRecoveryRules() {
        assertFalse(mayPlay(false, false, true))
        assertFalse(mayPlay(true, false, false))
        assertTrue(mayPlay(true, true, false))
        assertTrue(mayPlay(true, false, true))
        for (code in listOf(401, 403, 410)) {
            assertTrue(refreshAllowed(code, 0))
            assertFalse(refreshAllowed(code, 1))
        }
        assertFalse(refreshAllowed(500, 0))
        assertFalse(refreshAllowed(null, 0))
        // 403 on the primary stream advances to the labelled fallback,
        // exhausting the list returns null (then one refresh, then popup).
        assertEquals(1, nextFallbackStream(403, 2004, 0, 3))
        assertEquals(2, nextFallbackStream(404, 2004, 1, 3))
        assertEquals(1, nextFallbackStream(null, 3001, 0, 2))
        assertNull(nextFallbackStream(403, 2004, 2, 3))
        assertNull(nextFallbackStream(null, 4001, 0, 3))
        assertNotEquals(playbackKey("a", "movie", "1"), playbackKey("b", "movie", "1"))
        assertNotEquals(playbackKey("a", "movie", "1"), playbackKey("a", "movie", "2"))
        assertEquals(0L, resumeMs(42, 42))
        assertEquals(12L, resumeMs(12, 42))
    }
}

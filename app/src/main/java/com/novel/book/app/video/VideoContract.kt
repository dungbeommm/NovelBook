package com.novel.book.app.video

import com.novel.book.app.engine.extensions.NovelBookUrlNormalizer
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import java.io.IOException
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.*
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

internal data class Title(
    val id: String,
    val name: String,
    val description: String = "",
    val author: String = "",
    // Optional public image only. Source is assigned by native code, never
    // by the extension response; images are revalidated before fetch/storage.
    val coverUrl: String = "",
    val coverSource: String = "",
    val pageUrl: String = "",
)
internal data class VideoCategory(val id: String, val name: String)
internal data class Episode(val id: String, val name: String, val pageUrl: String = "")
internal data class Film(val title: Title, val episodes: List<Episode>)
internal data class Caption(val label: String, val language: String, val url: String?, val vtt: String?)
internal data class Stream(val label: String, val url: String, val format: String, val headers: Map<String, String>, val audioUrl: String? = null, val live: Boolean = false)
internal data class Media(val streams: List<Stream>, val captions: List<Caption>, val policy: MediaPolicy)
internal class UnsupportedVideo : Exception()
internal class SourceHttp(val code: Int) : IOException()
internal enum class VideoShelf { HOME, SAVED, HISTORY }

internal fun videoId(value: String): String = value.also {
    require(it.matches(Regex("[a-zA-Z0-9_-][a-zA-Z0-9._-]{0,119}")))
}

internal fun playbackKey(source: String, film: String, episode: String) =
    listOf(source, videoId(film), videoId(episode)).joinToString("/") { "${it.length}:$it" }

internal fun resumeMs(position: Long, duration: Long): Long =
    if (duration > 0 && position >= duration) 0 else position.coerceAtLeast(0)

internal fun mayPlay(started: Boolean, resumed: Boolean, pip: Boolean) = started && (resumed || pip)

internal fun hasFilmDock(unlocked: Boolean, hasEpisode: Boolean, hidden: Boolean, pip: Boolean) =
    unlocked && hasEpisode && !hidden && !pip

internal data class VideoBackdropWork(val render: Boolean, val capture: Boolean)

internal fun videoBackdropWork(
    glass: Boolean, pip: Boolean, controlsCurrent: Boolean, controlsTarget: Boolean,
    settings: Boolean, error: Boolean, playerReady: Boolean,
): VideoBackdropWork {
    val enabled = glass && !pip
    return VideoBackdropWork(
        render = enabled && (controlsCurrent || controlsTarget || settings || error),
        capture = enabled && (controlsTarget || settings) && !error && playerReady,
    )
}
internal fun refreshAllowed(status: Int?, retries: Int) =
    retries == 0 && (status == 401 || status == 403 || status == 404 || status == 410)

/**
 * Extensions order streams primary-first with labelled fallbacks (e.g.
 * YouTube direct, then proxy). On a source/network failure (HTTP
 * 401/403/404/410 or Media3 source errors 2000..3999) advance to the
 * next stream instead of dead-ending; null when exhausted or the error
 * is not source-related (decoder/DRM/policy).
 */
internal fun nextFallbackStream(status: Int?, errorCode: Int, current: Int, count: Int): Int? {
    if (current + 1 !in 0 until count) return null
    val sourceFailure = status in listOf(401, 403, 404, 410) || errorCode in 2000..3999
    return if (sourceFailure) current + 1 else null
}

private fun JsonObject.string(key: String, limit: Int = 240): String =
    getValue(key).jsonPrimitive.let {
        require(it.isString && it.content.isNotBlank() && it.content.length <= limit)
        it.content.trim()
    }

internal object VideoContract {
    fun categories(raw: JsonElement): List<VideoCategory> =
        raw.jsonArray.also { require(it.size <= 100) }
            .map { row ->
                val obj = row.jsonObject
                VideoCategory(videoId(obj.string("id")), obj.string("name", 80))
            }
            .also { require(it.distinctBy(VideoCategory::id).size == it.size) }

    fun title(obj: JsonObject, policy: MediaPolicy? = null, source: String = ""): Title {
        // Bad or missing optional artwork must not prevent browsing/playback.
        val raw = (obj["coverUrl"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
        val cover = if (policy != null && source.isNotBlank() && raw.isNotBlank()) {
            runCatching { policy.coverUrl(raw).toString() }.getOrDefault("")
        } else ""
        return Title(videoId(obj.string("id")), obj.string("name"),
            if ("description" in obj) obj.string("description", 4096) else "",
            if ("author" in obj) obj.string("author") else "",
            cover, source.takeIf { cover.isNotBlank() }.orEmpty(), page(obj, policy))
    }

    private fun page(obj: JsonObject, policy: MediaPolicy?): String {
        val raw = (obj["pageUrl"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
        return if (policy != null && raw.isNotBlank()) runCatching { policy.pageUrl(raw).toString() }.getOrDefault("") else ""
    }

    fun titles(raw: JsonElement, policy: MediaPolicy? = null, source: String = "") =
        raw.jsonArray.also { require(it.size <= 200) }
            .map { title(it.jsonObject, policy, source) }
            .also { require(it.distinctBy(Title::id).size == it.size) }

    fun film(id: String, detail: JsonElement, toc: JsonElement, policy: MediaPolicy? = null, source: String = ""): Film {
        val title = title(detail.jsonObject, policy, source)
        require(title.id == id && toc.jsonArray.size in 1..2000)
        val episodes = toc.jsonArray.map { row ->
            val obj = row.jsonObject
            Episode(videoId(obj.string("id")), obj.string("name"), page(obj, policy))
        }
        require(episodes.distinctBy(Episode::id).size == episodes.size)
        return Film(title, episodes)
    }

    fun media(raw: JsonElement, policy: MediaPolicy): Media {
        val data = raw.jsonObject
        val list = data.getValue("streams").jsonArray
        if (list.isEmpty()) throw UnsupportedVideo()
        require(list.size in 1..16)
        val streams = list.mapNotNull {
            val row = it.jsonObject
            val format = row.string("format").lowercase()
            if (format !in listOf("mp4", "hls") || "drm" in row || "drm" in data) return@mapNotNull null
            val headers = row["headers"]?.jsonObject?.mapValues { entry ->
                entry.value.jsonPrimitive.also { value -> require(value.isString) }.content
            }.orEmpty()
            // Adaptive video-only formats (YouTube) may carry a separate
            // audio track URL; the player merges both like NewPipe does.
            val audioUrl = (row["audioUrl"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }
                ?.let { policy.url(it.content.trim()).toString() }
            val live = (row["live"] as? JsonPrimitive)?.booleanOrNull ?: false
            Stream(row.string("label", 64), policy.url(row.string("url", 8192)).toString(),
                format, policy.headers(headers), audioUrl, live)
        }
        if (streams.isEmpty()) throw UnsupportedVideo()
        val captions = data["subtitles"]?.jsonArray.orEmpty().also { require(it.size <= 16) }.map {
            val row = it.jsonObject
            val language = row.string("language", 35)
            require(language.matches(Regex("[A-Za-z]{2,3}(-[a-zA-Z0-9]{2,8})*")))
            require(("url" in row) xor ("vtt" in row))
            val vtt = if ("vtt" in row) row.string("vtt", 128_000) else null
            if (vtt != null) require(vtt.startsWith("WEBVTT") && "-->" in vtt)
            Caption(row.string("label", 64), language,
                if (vtt == null) policy.url(row.string("url", 8192)).toString() else null, vtt)
        }
        return Media(streams, captions, policy)
    }
}

internal fun validatedVideoPage(source: String, raw: String): String {
    if (source.isBlank() || raw.isBlank()) return ""
    val ext = NovelBookExtensionStore.findById(source)
        ?.takeIf { it.enabled && NovelBookExtensionPolicy.isVideoType(it.metadata.type) }
        ?: return ""
    return runCatching { MediaPolicy(ext.metadata.mediaHosts).pageUrl(raw).toString() }.getOrDefault("")
}

/** Recheck every request, including HLS variants, segments, keys and redirects. */
internal class MediaPolicy(private val hosts: List<String>) {
    init {
        checkedVideoPolicy(VideoFailureKind.ADDRESS) {
            require(hosts.size in 1..16)
            hosts.forEach { host ->
                if (host.startsWith("*.")) {
                    // Wildcard suffix for CDN host sprawl (e.g.
                    // *.googlevideo.com, *.chocolatemoo53.com companion
                    // hosts). The suffix must be a registrable-looking
                    // domain, never a bare public suffix like *.com/*.co.uk.
                    val suffix = host.removePrefix("*.")
                    val labels = suffix.split('.')
                    require(suffix.length <= 253 && labels.size >= 2 &&
                        labels.first().length >= 3 && labels.last().length >= 2 &&
                        suffix.matches(Regex("[a-z0-9.-]+")) &&
                        labels.none { it.isEmpty() || it.startsWith("-") || it.endsWith("-") })
                    require(url("https://probe.$suffix/").host == "probe.$suffix")
                } else {
                    require(host.length <= 253 && host.contains('.') && host.matches(Regex("[a-z0-9.-]+")))
                    require(url("https://$host/").host == host)
                }
            }
        }
    }

    private fun hostAllowed(host: String): Boolean = hosts.any { declared ->
        if (declared.startsWith("*.")) {
            val suffix = declared.removePrefix("*.")
            host == suffix || host.endsWith(".$suffix")
        } else host == declared
    }

    fun url(raw: String): HttpUrl = checkedVideoPolicy(VideoFailureKind.ADDRESS) {
        require(raw.length <= 8192 && raw.none { it <= ' ' || it == '\\' })
        val uri = URI(raw)
        require(uri.scheme == "https" && uri.userInfo == null && uri.fragment == null)
        val url = raw.toHttpUrl()
        require(url.port == 443 && hostAllowed(url.host) && url.host == uri.host?.lowercase())
        NovelBookUrlNormalizer.assertSafeExternalUrl(raw)
        url
    }

    // Only stable public image paths. No query (potential signed/credential
    // URLs), embedded data, player paths or arbitrary API requests as covers.
    fun coverUrl(raw: String): HttpUrl = checkedVideoPolicy(VideoFailureKind.ADDRESS) {
        val cover = url(raw)
        val path = cover.encodedPath.lowercase(java.util.Locale.ROOT)
        require(cover.query == null && listOf(".jpg", ".jpeg", ".png", ".webp", ".avif").any { path.endsWith(it) })
        cover
    }

    // Explicit public source page only; never synthesize from IDs or share
    // signed URLs, stream manifests, subtitle or image resources.
    fun pageUrl(raw: String): HttpUrl = checkedVideoPolicy(VideoFailureKind.ADDRESS) {
        val page = url(raw)
        val path = page.encodedPath.lowercase(java.util.Locale.ROOT)
        require(page.query == null && listOf(".mp4", ".m3u8", ".mpd", ".ts", ".m4s", ".webm", ".mkv",
            ".mov", ".aac", ".mp3", ".jpg", ".jpeg", ".png", ".webp", ".avif", ".vtt").none { path.endsWith(it) })
        page
    }

    fun headers(values: Map<String, String>, post: Boolean = false): Map<String, String> =
        checkedVideoPolicy(VideoFailureKind.HEADERS) {
            // POST (e.g. YouTube Innertube player) additionally needs a JSON
            // content type and the fixed client-format headers; credentials
            // (Authorization/Cookie) stay blocked for every method.
            val names = setOf("accept", "accept-language", "user-agent", "referer", "origin") +
                if (post) setOf("content-type", "x-goog-api-format-version",
                    "x-youtube-client-name", "x-youtube-client-version") else emptySet()
            require(values.keys.map { it.lowercase() }.distinct().size == values.size)
            values.forEach { (key, value) ->
                require(key.lowercase() in names && value.length in 1..1024 && value.all { it.code in 32..126 })
                if (key.lowercase() in setOf("origin", "referer")) {
                    val ref = url(value)
                    require(ref.query == null)
                    if (key.equals("origin", true)) require(ref.encodedPath == "/")
                }
                if (key.equals("content-type", true)) {
                    require(value.lowercase().substringBefore(';').trim() == "application/json")
                }
            }
            values
        }

    fun redirect(origin: HttpUrl, location: String?, hops: Int): HttpUrl =
        checkedVideoPolicy(VideoFailureKind.REDIRECT) {
            // YouTube live HLS segments (rr*.c.youtube.com) redirect
            // through several CDN hosts before serving; the chain length
            // varies by viewer region and exceeds 3 from some networks.
            // Every hop is still validated against mediaHosts below, so a
            // higher bounded cap does not widen the allowed hosts.
            require(!location.isNullOrBlank() && hops < 8)
            val target = requireNotNull(origin.resolve(requireNotNull(location)))
            // Cross-host redirects are fine when the target host is also
            // declared in mediaHosts (Invidious companion yt-compN hosts,
            // googlevideo 302s). Undeclared targets still fail via url().
            url(target.toString())
        }

    fun client(stream: Stream? = null): OkHttpClient {
        return OkHttpClient.Builder()
            .proxy(Proxy.NO_PROXY)
            .dns(Dns { name ->
                val result = Dns.SYSTEM.lookup(name)
                if (result.any { NovelBookUrlNormalizer.isDisallowedAddress(it) }) throw VideoFailure(VideoFailureKind.ADDRESS)
                result
            })
            .connectTimeout(10, TimeUnit.SECONDS).readTimeout(18, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .addInterceptor { chain ->
                var request = chain.request()
                var hops = 0
                while (true) {
                    val current = url(request.url.toString())
                    val outgoing = request.newBuilder()
                    stream?.headers?.forEach { (k, v) -> outgoing.header(k, v) }
                    val response = chain.proceed(outgoing.build())
                    if (!response.isRedirect) return@addInterceptor response
                    // A POST body may only be replayed on 307/308; other
                    // redirect codes would silently change the request.
                    if (request.method == "POST" && response.code !in listOf(307, 308)) {
                        response.close()
                        throw VideoFailure(VideoFailureKind.REDIRECT)
                    }
                    val next = response.use { redirect(current, it.header("Location"), hops++) }
                    request = request.newBuilder().url(next).build()
                }
                @Suppress("UNREACHABLE_CODE")
                throw IOException()
            }.build()
    }
}

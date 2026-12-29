package com.novel.book.app.video

import com.novel.book.app.engine.extensions.*
import com.novel.book.app.model.WebSearchHit
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Build one validated extension request. GET is unchanged; POST is JSON
 * only, to a declared mediaHost, with a bounded body (YouTube Innertube
 * player requests run from the phone so stream URLs bind to its IP). */
internal fun videoHttpRequest(policy: MediaPolicy, spec: NovelBookHttpSpec): Request {
    val method = spec.method.uppercase()
    if (method !in listOf("GET", "POST")) throw VideoFailure(VideoFailureKind.REQUEST)
    val url = policy.url(spec.url).newBuilder().apply {
        spec.queries.forEach { (key, value) -> addQueryParameter(key, value) }
    }.build()
    val builder = Request.Builder().url(url)
    if (method == "GET") {
        policy.headers(spec.headers).forEach { (key, value) -> builder.header(key, value) }
        return builder.build()
    }
    val body = spec.body
    val contentType = spec.headers.entries.firstOrNull { it.key.equals("content-type", true) }?.value
        ?: spec.contentType
    if (spec.params != null || spec.bodyType !in listOf("string", "json") || body.isNullOrEmpty() ||
        body.toByteArray(Charsets.UTF_8).size > 65_536 ||
        contentType?.lowercase()?.substringBefore(';')?.trim() != "application/json") {
        throw VideoFailure(VideoFailureKind.REQUEST)
    }
    policy.headers(spec.headers, post = true)
        .filterKeys { !it.equals("content-type", true) }
        .forEach { (key, value) -> builder.header(key, value) }
    return builder.post(body.toRequestBody("application/json".toMediaType())).build()
}

/** Film titles from a video extension mapped to Search result rows. */
internal suspend fun videoSearchHits(extensionId: String, query: String): List<WebSearchHit> {
    val ext = NovelBookExtensionStore.videoExtensions().firstOrNull { it.id == extensionId }
        ?: throw VideoFailure(VideoFailureKind.SOURCE_DISABLED)
    val sourceLabel = ext.effectiveDomain().ifBlank { ext.metadata.name }
    return VideoSource(extensionId).browse(query).map { title ->
        WebSearchHit(
            title = title.name,
            url = title.pageUrl.ifBlank { "video:${ext.id}/${title.id}" },
            author = title.author.ifBlank { title.description },
            coverUrl = title.coverUrl,
            source = sourceLabel,
            extensionId = ext.id,
            videoFilmId = title.id,
        )
    }
}

/** Resolve the enabled installation again on each operation, including retries. */
internal class VideoSource(source: String) {
    private val ext = NovelBookExtensionStore.videoExtensions().firstOrNull { it.id == source }
        ?: throw VideoFailure(VideoFailureKind.SOURCE_DISABLED)
    private val policy = MediaPolicy(ext.metadata.mediaHosts)
    suspend fun categories(): List<VideoCategory> {
        val script = ext.scripts.genre ?: return emptyList()
        val raw = call(script)
        return checkedVideoMetadata { VideoContract.categories(raw) }
    }

    suspend fun browse(query: String, category: String? = null): List<Title> {
        val raw = when {
            query.isNotBlank() -> call(ext.scripts.search, query.take(160), 1)
            category != null && ext.scripts.genre != null ->
                call(ext.scripts.home, checkedVideoMetadata { videoId(category) }, 1)
            else -> call(ext.scripts.home)
        }
        return checkedVideoMetadata { VideoContract.titles(raw, policy, ext.id) }
    }

    // The contract supplies independent metadata and episode-list scripts.
    // Each gets its own validated transport/cancellation scope, so one response
    // completing cannot cancel the other's network calls.
    suspend fun detail(id: String): Film = coroutineScope {
        val key = checkedVideoMetadata { videoId(id) }
        val detail = async { call(ext.scripts.detail, key) }
        val toc = async { call(ext.scripts.toc, key) }
        val detailData = detail.await()
        val tocData = toc.await()
        checkedVideoMetadata { VideoContract.film(key, detailData, tocData, policy, ext.id) }
    }

    suspend fun resolve(film: String, episode: String): Media {
        val (filmKey, episodeKey) = checkedVideoMetadata { videoId(film) to videoId(episode) }
        val raw = call(ext.scripts.chap, filmKey, episodeKey)
        return checkedVideoMetadata { VideoContract.media(raw, policy) }
    }

    private suspend fun call(script: String?, vararg args: Any): JsonElement = coroutineScope {
        val entry = script?.takeIf { it.isNotBlank() } ?: throw VideoFailure(VideoFailureKind.SCRIPT_RUNTIME)
        val job = currentCoroutineContext().job
        val client = lazy {
            policy.client().newBuilder().callTimeout(20, java.util.concurrent.TimeUnit.SECONDS).build()
        }
        val failure = AtomicReference<IOException?>(null)
        val requests = AtomicInteger()
        val cancellation = launch(start = CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() } finally {
                if (client.isInitialized()) client.value.dispatcher.cancelAll()
            }
        }
        try {
            val result = try {
                NovelBookJsEngine.executeRaw(ext, entry, args.toList(), httpExecutor = { spec ->
                    job.ensureActive()
                    try {
                        if (requests.incrementAndGet() > 12) {
                            throw VideoFailure(VideoFailureKind.REQUEST)
                        }
                        val request = videoHttpRequest(policy, spec)
                        client.value.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) throw SourceHttp(response.code)
                            val body = response.body
                            if (body.source().request(2_097_153)) throw VideoFailure(VideoFailureKind.RESPONSE_TOO_LARGE)
                            NovelBookHttpResult(response.code, response.message, true, response.request.url.toString(),
                                emptyMap(), body.bytes(), body.contentType()?.toString())
                        }
                    } catch (e: IOException) {
                        failure.set(e)
                        throw e
                    } catch (_: IllegalArgumentException) {
                        val rejected = VideoFailure(VideoFailureKind.REQUEST)
                        failure.set(rejected)
                        throw rejected
                    }
                })
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The JS engine can wrap callback/network errors with arbitrary
                // extension text. Return the recorded safe cause instead.
                throw failure.get() ?: VideoFailure(VideoFailureKind.SCRIPT_RUNTIME)
            }
            if (!result.success || result.dataJson == null) {
                failure.get()?.let { throw it }
                if (!result.success && result.rawText != null) {
                    throw VideoFailure(declaredVideoFailure(result.rawText))
                }
                throw VideoFailure(VideoFailureKind.MALFORMED)
            }
            result.dataJson
        } finally {
            cancellation.cancel()
        }
    }
}

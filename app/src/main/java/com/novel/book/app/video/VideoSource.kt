package com.novel.book.app.video

import com.novel.book.app.engine.extensions.*
import com.novel.book.app.model.WebSearchHit
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.serialization.json.JsonElement
import okhttp3.Request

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
    suspend fun browse(query: String): List<Title> {
        val raw = if (query.isBlank()) call(ext.scripts.home) else call(ext.scripts.search, query.take(160), 1)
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
                        if (requests.incrementAndGet() > 12 || spec.method != "GET") {
                            throw VideoFailure(VideoFailureKind.REQUEST)
                        }
                        val url = policy.url(spec.url).newBuilder().apply {
                            spec.queries.forEach { (key, value) -> addQueryParameter(key, value) }
                        }.build()
                        val request = Request.Builder().url(url).apply {
                            policy.headers(spec.headers).forEach { (key, value) -> header(key, value) }
                        }.build()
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

package com.novel.book.app.video

import com.novel.book.app.engine.extensions.*
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.serialization.json.JsonElement
import okhttp3.Request

/** Resolve the enabled installation again on each operation, including retries. */
internal class VideoSource(source: String) {
    private val ext = NovelBookExtensionStore.videoExtensions().firstOrNull { it.id == source }
        ?: throw IllegalStateException("Source unavailable")
    private val policy = MediaPolicy(ext.metadata.mediaHosts)
    suspend fun browse(query: String) = VideoContract.titles(
        if (query.isBlank()) call(ext.scripts.home) else call(ext.scripts.search, query.take(160), 1)
    )

    // The contract supplies independent metadata and episode-list scripts.
    // Each gets its own validated transport/cancellation scope, so one response
    // completing cannot cancel the other's network calls.
    suspend fun detail(id: String): Film = coroutineScope {
        val key = videoId(id)
        val detail = async { call(ext.scripts.detail, key) }
        val toc = async { call(ext.scripts.toc, key) }
        VideoContract.film(key, detail.await(), toc.await())
    }

    suspend fun resolve(film: String, episode: String) = VideoContract.media(
        call(ext.scripts.chap, videoId(film), videoId(episode)), policy,
    )

    private suspend fun call(script: String?, vararg args: Any): JsonElement = coroutineScope {
        val job = currentCoroutineContext().job
        val client by lazy {
            policy.client().newBuilder().callTimeout(20, java.util.concurrent.TimeUnit.SECONDS).build()
        }
        var failure: IOException? = null
        var requests = 0
        val cancellation = launch(start = CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() } finally {
                if (requests > 0) client.dispatcher.cancelAll()
            }
        }
        try {
            val result = NovelBookJsEngine.executeRaw(ext, requireNotNull(script), args.toList(), httpExecutor = { spec ->
                job.ensureActive()
                require(++requests <= 12 && spec.method == "GET")
                val url = policy.url(spec.url).newBuilder().apply {
                    spec.queries.forEach { (key, value) -> addQueryParameter(key, value) }
                }.build()
                val request = Request.Builder().url(url).apply {
                    policy.headers(spec.headers).forEach { (key, value) -> header(key, value) }
                }.build()
                try {
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) throw SourceHttp(response.code)
                        val body = response.body
                        require(!body.source().request(2_097_153))
                        NovelBookHttpResult(response.code, response.message, true, response.request.url.toString(),
                            emptyMap(), body.bytes(), body.contentType()?.toString())
                    }
                } catch (e: IOException) {
                    failure = e
                    throw e
                }
            })
            if (!result.success || result.dataJson == null) throw failure ?: IllegalArgumentException("Invalid video response")
            result.dataJson
        } finally {
            cancellation.cancel()
        }
    }
}

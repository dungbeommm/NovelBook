package com.novel.book.app.engine.extensions

import android.util.Log
import com.google.android.gms.net.CronetProviderInstaller
import com.google.android.gms.tasks.Tasks
import org.chromium.net.CronetEngine
import org.chromium.net.CronetException
import org.chromium.net.UploadDataProviders
import org.chromium.net.UrlRequest
import org.chromium.net.UrlResponseInfo
import com.novel.book.app.engine.Config
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Optional Chromium-backed HTTP transport via Google Play Services Cronet (matching NovelBook 1.3.0's
 * Cronet stack: Chromium TLS/JA3 fingerprint, HTTP/2, QUIC/HTTP3, and Brotli).
 *
 * Returns `null` transparently on JVM unit tests or devices without Google Play Services so
 * [NovelBookHostBridge] falls back seamlessly to OkHttp.
 */
internal object NovelBookCronetTransport {

    private const val TAG = "NovelBookCronetTransport"
    private const val MAX_REDIRECTS = 10
    private const val READ_BUFFER_BYTES = 32 * 1024
    private const val INIT_RETRY_COOLDOWN_MS = 60_000L

    data class CronetResponse(
        val status: Int,
        val statusText: String,
        val url: String,
        val headers: Map<String, String>,
        val setCookies: List<String>,
        val bytes: ByteArray,
        val contentType: String?,
    )

    private data class RedirectTarget(
        val locationUrl: String,
        val statusCode: Int,
    )

    private val lock = Any()
    @Volatile
    private var engine: CronetEngine? = null
    @Volatile
    private var lastFailedInitMs = 0L

    private val executor by lazy {
        Executors.newCachedThreadPool { r ->
            Thread(r, "novelbook-cronet").apply { isDaemon = true }
        }
    }

    private fun getEngineOrNull(): CronetEngine? {
        engine?.let { return it }
        val now = System.currentTimeMillis()
        if (lastFailedInitMs > 0L && now - lastFailedInitMs < INIT_RETRY_COOLDOWN_MS) return null
        val ctx = Config.appContext ?: return null
        synchronized(lock) {
            engine?.let { return it }
            val insideNow = System.currentTimeMillis()
            if (lastFailedInitMs > 0L && insideNow - lastFailedInitMs < INIT_RETRY_COOLDOWN_MS) return null
            val created = runCatching {
                runCatching {
                    Tasks.await(CronetProviderInstaller.installProvider(ctx), 3, TimeUnit.SECONDS)
                }
                CronetEngine.Builder(ctx)
                    .enableHttp2(true)
                    .enableQuic(true)
                    .enableBrotli(true)
                    .build()
            }.onFailure { err ->
                lastFailedInitMs = System.currentTimeMillis()
                runCatching { Log.w(TAG, "Cronet unavailable, using OkHttp fallback: ${err.message}") }
            }.getOrNull()
            if (created != null) {
                engine = created
                lastFailedInitMs = 0L
            }
            return created
        }
    }

    fun isAvailable(): Boolean = getEngineOrNull() != null

    /**
     * Executes an HTTP request through Cronet, or returns `null` if Cronet is unavailable.
     * Throws [SecurityException] if a redirect targets a blocked internal address, or [IOException]
     * on transport/timeout failure.
     */
    fun execute(
        url: String,
        method: String,
        headers: Map<String, String>,
        bodyBytes: ByteArray?,
        contentType: String?,
        timeoutMs: Long,
        maxResponseBytes: Int,
    ): CronetResponse? {
        val cronet = getEngineOrNull() ?: return null
        val effectiveTimeoutMs = if (timeoutMs <= 0L) 20_000L else timeoutMs.coerceIn(2_000L, 60_000L)
        val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(effectiveTimeoutMs + 5_000L)

        var currentUrl = url
        var currentMethod = method
        var currentHeaders = LinkedHashMap<String, String>(headers)
        var currentBodyBytes = bodyBytes
        var currentContentType = contentType
        var redirectCount = 0

        while (true) {
            val remainingMs = TimeUnit.NANOSECONDS.toMillis(deadlineNs - System.nanoTime())
            if (remainingMs <= 0L) {
                throw IOException("Cronet timeout sau ${effectiveTimeoutMs}ms")
            }

            val (response, redirect) = executeSingleHop(
                cronet = cronet,
                url = currentUrl,
                method = currentMethod,
                headers = currentHeaders,
                bodyBytes = currentBodyBytes,
                contentType = currentContentType,
                waitTimeoutMs = remainingMs,
                effectiveTimeoutMs = effectiveTimeoutMs,
                maxResponseBytes = maxResponseBytes,
            )

            if (response != null) return response
            val next = redirect ?: throw IOException("Cronet không trả về phản hồi")

            redirectCount++
            if (redirectCount > MAX_REDIRECTS) {
                throw IOException("Quá nhiều lần chuyển hướng ($MAX_REDIRECTS).")
            }

            val nextUrl = resolveRedirectUrl(currentUrl, next.locationUrl)
            NovelBookUrlNormalizer.assertSafeExternalUrl(nextUrl, allowHttp = true)

            val sameOrigin = isSameOrigin(currentUrl, nextUrl)
            val nextHeaders = LinkedHashMap<String, String>()
            var explicitCookie = ""
            for ((k, v) in currentHeaders) {
                if (!sameOrigin && (k.equals("authorization", true) || k.equals("cookie", true))) {
                    continue
                }
                if (k.equals("cookie", true)) {
                    explicitCookie = v
                    continue
                }
                nextHeaders[k] = v
            }

            // Re-attach fresh cookies from NovelBookCookieJar (including any Set-Cookie received on 3xx).
            val jarCookies = NovelBookHostBridge.Companion.NovelBookCookieJar.getCookieHeader(nextUrl)
            val mergedCookie = when {
                jarCookies.isNotBlank() && explicitCookie.isNotBlank() ->
                    NovelBookHostBridge.mergeCookieHeaders(jarCookies, explicitCookie)
                jarCookies.isNotBlank() -> jarCookies
                else -> explicitCookie
            }
            if (mergedCookie.isNotBlank()) {
                nextHeaders["Cookie"] = mergedCookie
            }

            // Match OkHttp / RFC 9110 redirect semantics: 307/308 preserve method & body; others switch to GET.
            val preserveMethod = next.statusCode == 307 || next.statusCode == 308
            if (!preserveMethod && currentMethod != "GET" && currentMethod != "HEAD") {
                currentMethod = "GET"
                currentBodyBytes = null
                currentContentType = null
                nextHeaders.keys.removeAll {
                    it.equals("content-type", true) ||
                        it.equals("content-length", true) ||
                        it.equals("transfer-encoding", true)
                }
            }

            currentUrl = nextUrl
            currentHeaders = nextHeaders
        }
    }

    private fun executeSingleHop(
        cronet: CronetEngine,
        url: String,
        method: String,
        headers: Map<String, String>,
        bodyBytes: ByteArray?,
        contentType: String?,
        waitTimeoutMs: Long,
        effectiveTimeoutMs: Long,
        maxResponseBytes: Int,
    ): Pair<CronetResponse?, RedirectTarget?> {
        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<CronetResponse>()
        val redirectRef = AtomicReference<RedirectTarget>()
        val errorRef = AtomicReference<Throwable>()
        val bodyStream = ByteArrayOutputStream()

        val callback = object : UrlRequest.Callback() {
            override fun onRedirectReceived(
                request: UrlRequest,
                info: UrlResponseInfo,
                newLocationUrl: String,
            ) {
                val redirectCookies = ArrayList<String>()
                for ((k, values) in info.allHeaders) {
                    if (k.equals("set-cookie", ignoreCase = true)) {
                        redirectCookies.addAll(values)
                    }
                }
                if (redirectCookies.isNotEmpty()) {
                    val sourceUrl = info.url.orEmpty().ifBlank { url }
                    NovelBookHostBridge.Companion.NovelBookCookieJar.saveRawSetCookies(sourceUrl, redirectCookies)
                }
                // Cancel this hop so the caller can issue the redirected request with updated Cookie headers.
                redirectRef.set(RedirectTarget(newLocationUrl, info.httpStatusCode))
                request.cancel()
                latch.countDown()
            }

            override fun onResponseStarted(request: UrlRequest, info: UrlResponseInfo) {
                request.read(ByteBuffer.allocateDirect(READ_BUFFER_BYTES))
            }

            override fun onReadCompleted(
                request: UrlRequest,
                info: UrlResponseInfo,
                byteBuffer: ByteBuffer,
            ) {
                byteBuffer.flip()
                val remaining = byteBuffer.remaining()
                if (remaining > 0) {
                    if (bodyStream.size() + remaining > maxResponseBytes) {
                        val limitLabel = if (maxResponseBytes >= 1024 * 1024 && maxResponseBytes % (1024 * 1024) == 0) {
                            "${maxResponseBytes / (1024 * 1024)} MB"
                        } else {
                            "$maxResponseBytes bytes"
                        }
                        errorRef.set(IllegalStateException("Phản hồi HTTP vượt giới hạn $limitLabel."))
                        request.cancel()
                        latch.countDown()
                        return
                    }
                    val chunk = ByteArray(remaining)
                    byteBuffer.get(chunk)
                    bodyStream.write(chunk)
                }
                byteBuffer.clear()
                request.read(byteBuffer)
            }

            override fun onSucceeded(request: UrlRequest, info: UrlResponseInfo) {
                val headersMap = LinkedHashMap<String, String>()
                val setCookies = ArrayList<String>()
                var contentTypeHeader: String? = null
                for ((k, values) in info.allHeaders) {
                    if (k.equals("set-cookie", ignoreCase = true)) {
                        setCookies.addAll(values)
                    }
                    // Cronet auto-decompresses gzip/deflate/brotli; omit stale Content-Encoding/Length.
                    if (k.equals("content-encoding", ignoreCase = true) ||
                        k.equals("content-length", ignoreCase = true)
                    ) {
                        continue
                    }
                    val joined = values.joinToString(", ")
                    headersMap[k] = joined
                    if (k.equals("content-type", ignoreCase = true)) {
                        contentTypeHeader = joined
                    }
                }
                resultRef.set(
                    CronetResponse(
                        status = info.httpStatusCode,
                        statusText = info.httpStatusText.orEmpty(),
                        url = info.url.orEmpty().ifBlank { url },
                        headers = headersMap,
                        setCookies = setCookies,
                        bytes = bodyStream.toByteArray(),
                        contentType = contentTypeHeader,
                    )
                )
                latch.countDown()
            }

            override fun onFailed(
                request: UrlRequest,
                info: UrlResponseInfo?,
                error: CronetException,
            ) {
                errorRef.set(IOException(error.message ?: "Cronet request failed", error))
                latch.countDown()
            }

            override fun onCanceled(request: UrlRequest, info: UrlResponseInfo?) {
                if (errorRef.get() == null && redirectRef.get() == null) {
                    errorRef.set(IOException("Cronet request canceled"))
                }
                latch.countDown()
            }
        }

        val reqBuilder = cronet.newUrlRequestBuilder(url, callback, executor)
            .setHttpMethod(method)

        var hasContentType = false
        for ((k, v) in headers) {
            if (k.isBlank() || k.equals("accept-encoding", ignoreCase = true)) continue
            if (k.equals("content-type", ignoreCase = true)) hasContentType = true
            reqBuilder.addHeader(k, v)
        }
        if (method != "GET" && method != "HEAD" && bodyBytes != null) {
            if (!hasContentType && !contentType.isNullOrBlank()) {
                reqBuilder.addHeader("Content-Type", contentType)
            }
            if (bodyBytes.isNotEmpty()) {
                reqBuilder.setUploadDataProvider(UploadDataProviders.create(bodyBytes), executor)
            }
        }

        val request = reqBuilder.build()
        request.start()

        val finished = try {
            latch.await(waitTimeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: InterruptedException) {
            request.cancel()
            Thread.currentThread().interrupt()
            throw IOException("Cronet bị ngắt trong lúc chờ phản hồi", e)
        }
        if (!finished) {
            request.cancel()
            throw IOException("Cronet timeout sau ${effectiveTimeoutMs}ms")
        }
        errorRef.get()?.let { throw it }
        return resultRef.get() to redirectRef.get()
    }

    private fun resolveRedirectUrl(baseUrl: String, location: String): String =
        runCatching { URI(baseUrl).resolve(location).toString() }.getOrDefault(location)

    private fun isSameOrigin(a: String, b: String): Boolean = runCatching {
        val ua = URI(a)
        val ub = URI(b)
        ua.scheme.equals(ub.scheme, ignoreCase = true) &&
            ua.host.equals(ub.host, ignoreCase = true) &&
            effectivePort(ua) == effectivePort(ub)
    }.getOrDefault(false)

    private fun effectivePort(uri: URI): Int = when {
        uri.port > 0 -> uri.port
        uri.scheme.equals("https", ignoreCase = true) -> 443
        uri.scheme.equals("http", ignoreCase = true) -> 80
        else -> -1
    }
}

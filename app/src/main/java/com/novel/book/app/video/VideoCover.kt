package com.novel.book.app.video

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.CoverDefaults
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Source ownership and URL policy are rechecked before any request or persistence. */
internal fun validatedVideoCover(source: String, raw: String): String {
    if (source.isBlank() || raw.isBlank()) return ""
    val ext = NovelBookExtensionStore.findById(source)
        ?.takeIf { it.enabled && NovelBookExtensionPolicy.isVideoType(it.metadata.type) }
        ?: return ""
    return runCatching { MediaPolicy(ext.metadata.mediaHosts).coverUrl(raw).toString() }
        .getOrDefault("")
}

/**
 * A video cover never uses the unrestricted shared book image client. Limit
 * concurrent anonymous reads, bytes and decoded pixels; retain only decoded
 * bitmaps in a bounded LRU (no network headers, cookies or URLs on disk).
 */
internal object VideoCoverImages {
    private const val MAX_BYTES = 2_097_152L
    private const val MAX_SOURCE_PIXELS = 16_777_216L
    private const val MAX_SOURCE_DIMENSION = 8192
    private const val MAX_DECODED_DIMENSION = 768
    private val workers = Dispatchers.IO.limitedParallelism(3)
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    private val clients = LinkedHashMap<String, OkHttpClient>(8, 0.75f, true)

    private fun client(host: String): OkHttpClient = synchronized(clients) {
        clients[host] ?: run {
            val policy = MediaPolicy(listOf(host))
            policy.client().newBuilder()
                .callTimeout(15, TimeUnit.SECONDS)
                // MediaPolicy's application interceptor validates each hop and
                // blocks cross-origin redirects. This guard also rejects any
                // same-origin redirect that is not a stable image path, before
                // a network request is issued.
                .addNetworkInterceptor { chain ->
                    policy.coverUrl(chain.request().url.toString())
                    chain.proceed(chain.request())
                }.build().also {
                    clients[host] = it
                    if (clients.size > 8) clients.keys.firstOrNull()?.let { oldest -> clients.remove(oldest) }
                }
        }
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w !in 1..MAX_SOURCE_DIMENSION || h !in 1..MAX_SOURCE_DIMENSION ||
            w.toLong() * h > MAX_SOURCE_PIXELS) return null
        var sample = 1
        while ((maxOf(w, h) + sample - 1) / sample > MAX_DECODED_DIMENSION) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.takeIf {
            it.width <= MAX_DECODED_DIMENSION && it.height <= MAX_DECODED_DIMENSION
        }
    }

    fun cached(source: String, validatedUrl: String): Bitmap? =
        validatedUrl.takeIf { it.isNotBlank() }?.let { cache.get("$source|$it") }

    suspend fun load(source: String, raw: String): Bitmap? {
        val url = validatedVideoCover(source, raw).takeIf { it.isNotBlank() } ?: return null
        val cacheKey = "$source|$url"
        cache.get(cacheKey)?.let { return it }
        return try {
            coroutineScope {
                withContext(workers) {
                    // Recheck after waiting for a worker; an extension may
                    // have been disabled or updated in the meantime.
                    if (validatedVideoCover(source, raw) != url) return@withContext null
                    cache.get(cacheKey)?.let { return@withContext it }
                    val host = url.toHttpUrl().host
                    val request = Request.Builder().url(url)
                        .header("Accept", "image/jpeg,image/png,image/webp,image/avif")
                        .build()
                    val call = client(host).newCall(request)
                    val cancellation = launch(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
                        try { awaitCancellation() } finally { call.cancel() }
                    }
                    try {
                        val bitmap = call.execute().use { response ->
                            if (!response.isSuccessful) return@use null
                            // Validate the final address even for any internal
                            // cached response (no query, no different origin).
                            MediaPolicy(listOf(host)).coverUrl(response.request.url.toString())
                            val body = response.body
                            val type = body.contentType()
                            if (type == null || type.type != "image" || type.subtype !in setOf("jpeg", "jpg", "png", "webp", "avif") ||
                                body.contentLength() > MAX_BYTES || body.source().request(MAX_BYTES + 1)) return@use null
                            decode(body.bytes())
                        }
                        if (bitmap != null && validatedVideoCover(source, raw) == url) {
                            cache.put(cacheKey, bitmap)
                            bitmap
                        } else null
                    } finally {
                        cancellation.cancel()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }
}

/** Only the root Film browser defers new poster work until its pager settles. */
internal val LocalVideoCoverFetchEnabled = compositionLocalOf { true }

/** Shared artwork for posters, detail, mini player and optional player backdrop. */
@Composable
internal fun rememberVideoCoverBitmap(title: Title): Bitmap? {
    val snapshot by NovelBookExtensionStore.state.collectAsState()
    val url = remember(snapshot.installed, title.coverSource, title.coverUrl) {
        validatedVideoCover(title.coverSource, title.coverUrl)
    }
    val fetchEnabled = LocalVideoCoverFetchEnabled.current
    // Key the state itself to avoid showing the old movie for one frame while
    // a recycled list cell starts a different request. A validated LRU hit
    // is immediately visible, including on an adjacent precomposed page.
    return key(title.coverSource, url) {
        val cached = remember(title.coverSource, url) { VideoCoverImages.cached(title.coverSource, url) }
        val bitmap by produceState<Bitmap?>(initialValue = cached, key1 = title.coverSource, key2 = url, key3 = fetchEnabled) {
            if (value == null && url.isNotBlank()) {
                value = VideoCoverImages.cached(title.coverSource, url)
                    ?: if (fetchEnabled) VideoCoverImages.load(title.coverSource, url) else null
            }
        }
        bitmap
    }
}

/** Caller supplies size/clipping; same local Miuix cover fallback as book cards. */
@Composable
internal fun VideoCover(
    title: Title,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bitmap = rememberVideoCoverBitmap(title)
    val fallbackKey = "${title.coverSource}|${title.id}"
    Box(modifier) {
        if (bitmap == null) {
            CoverArt(
                colorHex = CoverDefaults.colorForKey(fallbackKey),
                imageUrl = null,
                modifier = Modifier.matchParentSize(),
                corner = 0.dp,
                label = title.name,
                fallbackKey = fallbackKey,
            )
        } else {
            val image = remember(bitmap) { bitmap.asImageBitmap() }
            Image(image, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = contentScale)
        }
    }
}

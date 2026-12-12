package com.novel.book.app


import okhttp3.OkHttpClient
import android.app.Application
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.novel.book.app.engine.AppLogger
import com.novel.book.app.engine.Config
import com.novel.book.app.engine.HttpClient
import com.novel.book.app.engine.network.ProxyManager
import com.novel.book.app.engine.sources.AdBlockManager
import com.novel.book.app.engine.sources.BrowserHistoryManager
import com.novel.book.app.engine.speech.TtsManager
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import java.util.concurrent.TimeUnit

/**
 * App init: ReadingEngine on background thread + shared Coil ImageLoader for fast covers.
 */
class NovelBookApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        AppLogger.init(applicationContext)
        thread(isDaemon = true, name = "reader-core-init") { initCore() }
    }

    override fun newImageLoader(): ImageLoader {
        val baseClient = try {
            HttpClient.sharedClient.newBuilder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
        } catch (_: Exception) {
            com.novel.book.app.engine.HttpClient.baseClientBuilder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
        }
        val ok = baseClient
            .addInterceptor { chain ->
                val req = chain.request()
                val reqUrl = req.url.toString()
                val builder = req.newBuilder()
                if (req.header("Accept").isNullOrBlank()) {
                    builder.header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                }
                if (req.header("Cookie").isNullOrBlank()) {
                    val webCookie = runCatching {
                        android.webkit.CookieManager.getInstance().getCookie(reqUrl)
                    }.getOrNull()?.trim().orEmpty()
                    if (webCookie.isNotBlank()) {
                        builder.header("Cookie", webCookie)
                    }
                }
                chain.proceed(builder.build())
            }
            .build()
        val isLowRamDevice = (getSystemService(ACTIVITY_SERVICE) as? ActivityManager)
            ?.isLowRamDevice == true
        val memoryCachePercent = if (isLowRamDevice) 0.08 else 0.16
        return ImageLoader.Builder(this)
            .okHttpClient(ok)
            // Tắt crossfade mặc định toàn cục để tránh tạo lớp alpha thừa trên cell danh sách;
            // ảnh hero lớn tự bật crossfade trong CoverArt.
            .crossfade(false)
            .allowHardware(true)
            // TOI UU: anh bia khong can alpha -> RGB_565 giam mot nua bo nho va
            // thoi gian giai ma, cuon danh sach truyen do giat hon han.
            .allowRgb565(true)
            .memoryCache {
                MemoryCache.Builder(this)
                    // Giới hạn thích ứng giúp máy RAM thấp và multi-window tránh
                    // GC/trim liên tục; cache đĩa vẫn giữ ảnh để tải lại nhanh.
                    .maxSizePercent(memoryCachePercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "coil_covers"))
                    .maxSizeBytes(200L * 1024 * 1024)
                    .build()
            }
            .respectCacheHeaders(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    private fun initCore() {
        try {
            runCatching { AdBlockManager.init(applicationContext) }
            runCatching { BrowserHistoryManager.init(applicationContext) }
            val dataDir = File(filesDir, "data").apply { mkdirs() }
            Config.init(dataDir)
            Config.appContext = applicationContext

            try {
                NovelBookExtensionStore.init(applicationContext)
                if (!NovelBookExtensionStore.hasLinkBridgeSeeded()) {
                    runCatching {
                        applicationContext.assets.open("extensions/novelbook_link_bridge_core.zip").use { stream ->
                            kotlinx.coroutines.runBlocking {
                                com.novel.book.app.engine.extensions.NovelBookExtensionInstaller.installFromZipStream(
                                    context = applicationContext,
                                    inputStream = stream,
                                    sourceLabel = "asset://extensions/novelbook_link_bridge_core.zip",
                                )
                            }
                        }
                        NovelBookExtensionStore.markLinkBridgeSeeded()
                    }.onFailure { err ->
                        Log.w(TAG, "link bridge seed skipped: ${err.message}")
                    }
                }
            } catch (e: Exception) { Log.e(TAG, "novelbook ext init: ${e.message}") }

            try { ProxyManager.load() } catch (e: Exception) { Log.e(TAG, "proxy.json: ${e.message}") }
            try { TtsManager.init(applicationContext) } catch (e: Exception) { Log.e(TAG, "TTS init: ${e.message}") }

        } catch (e: Exception) {
            Log.e(TAG, "Init core loi: ${e.message}", e)
        } finally {
            readyLatch.countDown()
        }
    }

    companion object {
        private const val TAG = "ReadingEngine"
        @Volatile var appContext: Context? = null
            private set
        private val readyLatch = CountDownLatch(1)

        fun awaitReady() {
            try { readyLatch.await() } catch (_: InterruptedException) {}
        }
    }
}

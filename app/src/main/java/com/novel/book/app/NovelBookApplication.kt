package com.novel.book.app

import com.novel.book.app.engine.network.AppDns

import android.app.Application
import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.novel.book.app.engine.AppLogStore
import com.novel.book.app.engine.AppLogger
import com.novel.book.app.engine.SystemExitReports
import com.novel.book.app.engine.Config
import com.novel.book.app.engine.HttpClient
import com.novel.book.app.engine.ReadingEngine
import com.novel.book.app.engine.network.ProxyManager
import com.novel.book.app.engine.sources.AdBlockManager
import com.novel.book.app.engine.sources.BrowserHistoryManager
import com.novel.book.app.engine.sources.BrowserSession
import com.novel.book.app.engine.speech.TtsManager
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.presentation.PlayerViewModel
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import java.util.concurrent.TimeUnit

/**
 * App init: ReadingEngine on background thread + shared Coil ImageLoader for fast covers.
 */
class NovelBookApplication : Application(), ImageLoaderFactory, ViewModelStoreOwner {

    override val viewModelStore: ViewModelStore = ViewModelStore()

    @Volatile
    private var playerVm: PlayerViewModel? = null

    /**
     * Giữ PlayerViewModel sống theo vòng đời tiến trình ứng dụng thay vì gắn vào
     * ReaderActivity: khi người dùng thoát Activity hoặc hệ thống thu hồi Activity
     * lúc chạy nền, bộ phát TTS và trạng thái chương vẫn chạy liên tục không bị tắt.
     */
    fun getPlayerViewModel(): PlayerViewModel {
        playerVm?.let { return it }
        synchronized(this) {
            playerVm?.let { return it }
            val created = ViewModelProvider(
                this,
                ViewModelProvider.AndroidViewModelFactory.getInstance(this),
            )[PlayerViewModel::class.java]
            playerVm = created
            return created
        }
    }

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        AppLogStore.start(applicationContext)
        AppLogger.init(applicationContext)
        UpdateCacheCleanup.onStartup(this)
        if (Build.VERSION.SDK_INT >= 30) {
            thread(isDaemon = true, name = "system-exit-reports") {
                SystemExitReports.refresh(applicationContext)
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            // Clear the override used by earlier builds. Compose applies the app theme.
            runCatching {
                getSystemService(android.app.UiModeManager::class.java)
                    ?.setApplicationNightMode(android.app.UiModeManager.MODE_NIGHT_AUTO)
            }.onFailure { AppLogger.w("Theme", "Không đặt lại được chế độ giao diện Android", it) }
        }
        AppDns.init(applicationContext)
        thread(isDaemon = true, name = "reader-core-init") { initCore() }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        val aggressive = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
            level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        val uiHidden = level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        if (aggressive || uiHidden) {
            runCatching { ReadingEngine.trimMemory(aggressive = aggressive) }
            runCatching { playerVm?.trimMemoryCaches(aggressive = aggressive) }
            runCatching { Coil.imageLoader(this).memoryCache?.clear() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { ReadingEngine.trimMemory(aggressive = true) }
        runCatching { playerVm?.trimMemoryCaches(aggressive = true) }
        runCatching { Coil.imageLoader(this).memoryCache?.clear() }
    }

    internal val comicImageLoader: ImageLoader by lazy {
        Coil.imageLoader(this).newBuilder()
            .okHttpClient { newImageHttpClient(BrowserSession.comicImageCookieJar) }
            .respectCacheHeaders(true)
            .build()
    }

    private fun newImageHttpClient(cookieJar: CookieJar? = null): OkHttpClient {
        // Tăng số luồng đồng thời trên cùng host (mặc định OkHttp chỉ 5) để tải nhanh
        // hàng loạt icon tiện ích / ảnh bìa từ cùng CDN (Hugging Face / GitHub) qua HTTP/2.
        val imageDispatcher = okhttp3.Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
        val builder = try {
            HttpClient.sharedClient.newBuilder()
        } catch (_: Exception) {
            AppDns.clientBuilder()
        }
        if (cookieJar != null) builder.cookieJar(cookieJar)
        return builder
            .dispatcher(imageDispatcher)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    override fun newImageLoader(): ImageLoader {
        val isLowRamDevice = (getSystemService(ACTIVITY_SERVICE) as? ActivityManager)
            ?.isLowRamDevice == true
        val memoryCachePercent = if (isLowRamDevice) 0.08 else 0.16
        return ImageLoader.Builder(this)
            .okHttpClient(newImageHttpClient())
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

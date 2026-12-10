package com.novel.book.app

import com.novel.book.app.engine.network.AppDns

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
import android.util.Base64
import android.security.keystore.KeyProperties
import android.security.keystore.KeyGenParameterSpec
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.SecretKey
import javax.crypto.KeyGenerator
import javax.crypto.Cipher
import java.security.KeyStore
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
        AppDns.init(applicationContext)
        thread(isDaemon = true, name = "reader-core-init") { initCore() }
    }

    override fun newImageLoader(): ImageLoader {
        val coverInterceptor = okhttp3.Interceptor { chain ->
            val orig = chain.request()
            val url = orig.url
            val originReferer = "${url.scheme}://${url.host}/"
            val builder = orig.newBuilder()
            if (orig.header("User-Agent").isNullOrBlank()) {
                builder.header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
                )
            }
            if (orig.header("Accept").isNullOrBlank()) {
                builder.header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            }
            val effectiveReferer = orig.header("Referer")?.takeIf { it.isNotBlank() } ?: originReferer
            if (orig.header("Referer").isNullOrBlank()) {
                builder.header("Referer", effectiveReferer)
            }
            if (orig.header("Cookie").isNullOrBlank()) {
                val cookie = runCatching {
                    val cm = android.webkit.CookieManager.getInstance()
                    cm.getCookie(url.toString())?.takeIf { it.isNotBlank() }
                        ?: cm.getCookie(effectiveReferer)?.takeIf { it.isNotBlank() }
                }.getOrNull()
                if (!cookie.isNullOrBlank()) {
                    builder.header("Cookie", cookie)
                }
            }
            val firstReq = builder.build()
            val response = chain.proceed(firstReq)
            if (response.code == 403 || response.code == 401) {
                val altReferer = if (effectiveReferer != originReferer) originReferer else null
                response.close()
                val retryBuilder = firstReq.newBuilder()
                if (altReferer != null) {
                    retryBuilder.header("Referer", altReferer)
                } else {
                    retryBuilder.removeHeader("Referer")
                }
                chain.proceed(retryBuilder.build())
            } else {
                response
            }
        }
        val ok = try {
            HttpClient.sharedClient.newBuilder()
                .addInterceptor(coverInterceptor)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
        } catch (_: Exception) {
            AppDns.clientBuilder()
                .addInterceptor(coverInterceptor)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
        }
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
            loadTtsKeys()
            try { TtsManager.init(applicationContext) } catch (e: Exception) { Log.e(TAG, "TTS init: ${e.message}") }

        } catch (e: Exception) {
            Log.e(TAG, "Init core loi: ${e.message}", e)
        } finally {
            readyLatch.countDown()
        }
    }

    private fun loadTtsKeys() {
        try {
            Config.geminiApiKey = geminiApiKey(this)
            Config.zaloApiKey = zaloApiKey(this)
        } catch (e: Exception) {
            Log.e(TAG, "Load TTS keys loi: ${e.message}")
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

        private const val TTS_PREFS = "tts_keys"
        private const val LEGACY_KEY_GEMINI = "gemini_api_key"
        private const val KEY_GEMINI_ENCRYPTED = "gemini_api_key_v2"
        private const val KEY_ZALO_ENCRYPTED = "zalo_api_key_v2"
        private const val KEYSTORE_ALIAS = "novelreader_gemini_key"

        private fun secretKey(): SecretKey {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (store.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build())
                generateKey()
            }
        }

        private fun encryptSecret(value: String): String {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val payload = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            return Base64.encodeToString(payload, Base64.NO_WRAP)
        }

        private fun decryptSecret(value: String): String {
            val payload = Base64.decode(value, Base64.NO_WRAP)
            require(payload.size > 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, payload.copyOfRange(0, 12)))
            return cipher.doFinal(payload.copyOfRange(12, payload.size)).toString(Charsets.UTF_8)
        }

        /** Read encrypted Gemini key and migrate the old plaintext value once. */
        fun geminiApiKey(context: Context): String = try {
            val prefs = context.getSharedPreferences(TTS_PREFS, Context.MODE_PRIVATE)
            prefs.getString(KEY_GEMINI_ENCRYPTED, null)?.let(::decryptSecret) ?: run {
                val legacy = prefs.getString(LEGACY_KEY_GEMINI, "").orEmpty()
                if (legacy.isNotBlank()) {
                    prefs.edit()
                        .putString(KEY_GEMINI_ENCRYPTED, encryptSecret(legacy))
                        .remove(LEGACY_KEY_GEMINI)
                        .apply()
                }
                legacy
            }
        } catch (e: Exception) {
            Log.e(TAG, "Doc Gemini key loi: ${e.message}")
            ""
        }

        /**
         * Luu khoa Gemini va AP DUNG NGAY, khong doi khoi dong lai app:
         * ghi SharedPreferences (de lan sau NovelBookApplication.loadTtsKeys doc lai),
         * cap nhat Config, roi dung lai bang provider cloud cua TtsManager.
         */

        fun zaloApiKey(context: Context): String = try {
            val encrypted = context.getSharedPreferences(TTS_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_ZALO_ENCRYPTED, null)
            if (encrypted.isNullOrBlank()) "" else decryptSecret(encrypted)
        } catch (e: Exception) {
            Log.e(TAG, "Đọc Zalo key lỗi: ${e.message}")
            ""
        }

        fun saveZaloApiKey(context: Context, key: String) {
            val clean = key.trim()
            try {
                val edit = context.getSharedPreferences(TTS_PREFS, Context.MODE_PRIVATE).edit()
                if (clean.isBlank()) edit.remove(KEY_ZALO_ENCRYPTED)
                else edit.putString(KEY_ZALO_ENCRYPTED, encryptSecret(clean))
                edit.apply()
            } catch (e: Exception) {
                Log.e(TAG, "Lưu Zalo key lỗi: ${e.message}")
            }
            Config.zaloApiKey = clean
            try { TtsManager.reloadCloudProviders() } catch (e: Exception) {
                Log.e(TAG, "Reload Zalo TTS lỗi: ${e.message}")
            }
        }

        fun saveGeminiApiKey(context: Context, key: String) {
            val clean = key.trim()
            try {
                val edit = context.getSharedPreferences(TTS_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .remove(LEGACY_KEY_GEMINI)
                if (clean.isBlank()) edit.remove(KEY_GEMINI_ENCRYPTED)
                else edit.putString(KEY_GEMINI_ENCRYPTED, encryptSecret(clean))
                edit.apply()
            } catch (e: Exception) {
                Log.e(TAG, "Luu gemini key loi: ${e.message}")
            }
            Config.geminiApiKey = clean
            try { TtsManager.reloadCloudProviders() } catch (e: Exception) {
                Log.e(TAG, "Reload TTS loi: ${e.message}")
            }
        }
    }
}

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
        AppDns.init(applicationContext)
        AdBlockManager.init(applicationContext)
        BrowserHistoryManager.init(applicationContext)
        thread(isDaemon = true, name = "reader-core-init") { initCore() }
    }

    /** Remove Piper/Sherpa files left in app-private storage by older releases. */
    private fun removeLegacyOfflineVoiceModels() {
        val migration = getSharedPreferences("voice_migrations", Context.MODE_PRIVATE)
        if (migration.getBoolean("sherpa_models_removed_v1", false)) return
        val modelDirectory = File(filesDir, "offline_tts")
        val expectedParent = filesDir.canonicalFile
        if (modelDirectory.canonicalFile.parentFile != expectedParent) {
            Log.e(TAG, "Skipped legacy voice cleanup: unexpected model directory")
            return
        }
        val removed = !modelDirectory.exists() || modelDirectory.deleteRecursively()
        if (removed) migration.edit().putBoolean("sherpa_models_removed_v1", true).apply()
        else Log.e(TAG, "Could not remove legacy offline voice models; will retry next launch")
    }

    override fun newImageLoader(): ImageLoader {
        val ok = try {
            HttpClient.sharedClient.newBuilder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
        } catch (_: Exception) {
            AppDns.clientBuilder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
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
            runCatching { removeLegacyOfflineVoiceModels() }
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
            // Clean obsolete legacy parser directories once on background thread.
            runCatching { File(filesDir, "web_parser").deleteRecursively() }
            runCatching { File(filesDir, "parser_repo").deleteRecursively() }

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

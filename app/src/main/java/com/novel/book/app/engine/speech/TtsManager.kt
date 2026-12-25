package com.novel.book.app.engine.speech

import android.content.Context
import android.util.Log
import com.novel.book.app.engine.ApiError
import com.novel.book.app.engine.extensions.NovelBookTtsPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Quan ly cac provider TTS: Extension TTS (tien ich), NovelBook AI (ngoai tuyen) va Android TTS.
 * Voice key dang "provider:voice_id".
 */
object TtsManager {

    private const val TAG = "TtsManager"

    private lateinit var android: AndroidTtsProvider
    private lateinit var novelbook: NovelBookTtsProvider
    private val extensions = ExtensionTtsProvider()

    /** Nguon giong bi tat trong Cai dat (key provider, chu thuong). */
    @Volatile var disabledProviders: Set<String> = emptySet()
        private set

    fun setDisabledProviders(keys: Set<String>) {
        disabledProviders = keys.map { it.lowercase() }.filterNot { it == "offline" }.toSet()
    }

    fun isProviderDisabled(providerKey: String): Boolean =
        providerKey.lowercase() in disabledProviders

    @Volatile private var initialized = false
    @Volatile private var appContext: Context? = null

    /** Thong diep loi gan nhat — UI doc de hien thi cu the. */
    @Volatile var lastError: String? = null
        private set

    const val DEFAULT_VOICE = TtsVoicePolicy.DEFAULT_VOICE

    fun init(context: Context) {
        appContext = context.applicationContext
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            android = AndroidTtsProvider(context).also {
                it.onVoicesUpdated = onAndroidVoicesChangedListener
            }
            novelbook = NovelBookTtsProvider()
            NovelBookTtsRuntime.initialize(context.applicationContext)
            initialized = true
        }
    }

    private fun ensureInitialized() {
        if (initialized) return
        val ctx = appContext ?: return
        try {
            init(ctx)
        } catch (e: Exception) {
            Log.e(TAG, "TTS init retry: ${e.message}")
        }
    }

    @Volatile private var onAndroidVoicesChangedListener: (() -> Unit)? = null

    fun setOnAndroidVoicesChanged(listener: (() -> Unit)?) {
        onAndroidVoicesChangedListener = listener
        if (initialized) android.onVoicesUpdated = listener
    }

    suspend fun refreshAndroidVoices(timeoutMs: Long = 3_000L): Int {
        ensureInitialized()
        if (!initialized) return 0
        return android.awaitAndRefreshVoices(timeoutMs)
    }

    suspend fun refreshExtensionVoices() = extensions.refreshVoices()

    fun ttsPolicyForVoice(voiceKey: String?): NovelBookTtsPolicy? = extensions.policyForVoice(voiceKey)

    fun preferredDefaultVoice(): String {
        if (!isProviderDisabled("exttts")) {
            extensions.defaultVoiceId()?.let { return it }
        }
        return DEFAULT_VOICE
    }

    fun clearLastError() { lastError = null }

    private fun noteError(msg: String) {
        lastError = msg
        Log.w(TAG, msg)
    }

    private fun providerFor(key: String): Pair<TtsProvider?, String> {
        val idx = key.indexOf(':')
        if (idx < 0) return null to key
        val provider = key.substring(0, idx).lowercase()
        val voiceId = key.substring(idx + 1)
        return when (provider) {
            "android" -> android to voiceId
            "novelbook" -> novelbook to voiceId
            "exttts" -> extensions to key
            else -> null to voiceId
        }
    }

    suspend fun synthesize(text: String, voiceKey: String?, speed: Double = 1.0, pitch: Double = 1.0): ByteArray? {
        ensureInitialized()
        if (!initialized) {
            noteError("TTS chưa khởi tạo được — hãy thử lại sau")
            return null
        }
        val key = TtsVoicePolicy.migrate(voiceKey)
        val requestedProvider = key.substringBefore(':').lowercase()
        if (isProviderDisabled(requestedProvider)) {
            noteError("Nguồn giọng $requestedProvider đang tắt trong Cài đặt → Âm thanh & giọng đọc")
            return null
        }
        if (requestedProvider == "novelbook") {
            val modelId = key.substringAfter(':').substringBefore(':')
            val subEngine = NovelBookTtsRuntime.engineTypeForModel(modelId)?.lowercase()
            if (subEngine != null && isProviderDisabled(subEngine)) {
                noteError("Nguồn giọng $subEngine đang tắt trong Cài đặt → Âm thanh & giọng đọc")
                return null
            }
        }
        val (provider, voiceId) = providerFor(key)
        if (provider == null) {
            noteError("Không nhận diện được giọng: $key")
            val fallbackExt = if (!isProviderDisabled("exttts")) extensions.defaultVoiceId() else null
            if (fallbackExt != null) {
                extensions.synthesize(text, fallbackExt, speed, pitch)?.let { return it }
            }
            if (!isProviderDisabled("android")) return android.synthesize(text, "default", speed, pitch)
            return null
        }
        return try {
            val audio = provider.synthesize(normalizeVoice1Text(text, key), voiceId, speed, pitch)
            if (audio == null || audio.isEmpty()) {
                val detail = when (provider) {
                    is AndroidTtsProvider -> provider.lastError
                    is ExtensionTtsProvider -> provider.lastError
                    else -> null
                }
                noteError(detail ?: "Giọng ${key.substringBefore(':')} không tạo được âm thanh")
                null
            } else {
                clearLastError()
                audio
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: ApiError) {
            noteError(e.message ?: "Không tạo được âm thanh")
            throw e
        } catch (e: Throwable) {
            noteError(e.message?.takeIf { it.isNotBlank() } ?: "Lỗi TTS: ${e.javaClass.simpleName}")
            null
        }
    }

    /**
     * Quy tac doc rieng cho Voice1 (Halazy), giong ban tool HF da duyet:
     * bo moi loai ngoac, gop dong trong, dau cham doc nhu cham phay.
     * Giu nguyen dau cau khac. Giong khac khong doi.
     */
    private fun normalizeVoice1Text(text: String, voiceKey: String): String {
        val modelId = voiceKey.substringAfter(':').substringBefore(':')
        if (!modelId.equals("voice1", ignoreCase = true)) return text
        var out = text.replace(Regex("[\\(\\)\\[\\]\\{\\}<>«»「」『』【】]"), " ")
        out = out.replace(Regex("\\s+"), " ") // gop moi khoang trang/xuong dong/dong trong thanh 1 dau cach
        out = out.replace("...", ";").replace("…", ";")
        out = out.replace(Regex("(?<!\\d)\\.(?!\\d)"), ";")
        return out.replace(Regex("[ \\t]+"), " ").trim()
    }

    fun getAllVoices(): List<JsonObject> {
        ensureInitialized()
        if (!initialized) return emptyList()
        val seen = HashSet<String>()
        val out = ArrayList<JsonObject>()
        fun add(list: List<JsonObject>) {
            for (v in list) {
                val id = v["voice_id"]?.jsonPrimitive?.contentOrNull ?: continue
                if (isProviderDisabled(id.substringBefore(':'))) continue
                val engineKey = v["engine_key"]?.jsonPrimitive?.contentOrNull
                if (!engineKey.isNullOrBlank() && isProviderDisabled(engineKey)) continue
                if (seen.add(id)) out.add(v)
            }
        }
        add(extensions.voiceList)
        add(novelbook.voiceList)
        add(android.voiceList)
        return out
    }

    fun statusMap(): Map<String, Any> {
        ensureInitialized()
        if (!initialized) {
            return mapOf(
                "android_available" to false,
                "novelbook_available" to false,
                "exttts_available" to false,
                "cloud_providers" to emptyList<String>(),
                "total_voices" to 0,
                "default_voice" to DEFAULT_VOICE,
                "last_error" to (lastError ?: ""),
            )
        }
        return mapOf(
            "android_available" to true,
            "novelbook_available" to novelbook.isConfigured(),
            "exttts_available" to extensions.isConfigured(),
            "cloud_providers" to emptyList<String>(),
            "total_voices" to getAllVoices().size,
            "default_voice" to preferredDefaultVoice(),
            "last_error" to (lastError ?: ""),
        )
    }

    fun providerInfo(): List<ProviderInfo> {
        ensureInitialized()
        if (!initialized) return emptyList()
        val extensionVoices = extensions.voiceList
        return listOf(
            ProviderInfo("exttts", "Tiện ích TTS", extensions.isConfigured(), true, extensionVoices.size),
            ProviderInfo("novelbook", "NovelBook AI (ngoại tuyến)", novelbook.isConfigured(), true, novelbook.voiceList.size),
            ProviderInfo("android", "Android TTS", true, true, android.voiceList.size),
        )
    }

    data class ProviderInfo(val key: String, val name: String, val configured: Boolean, val free: Boolean, val voices: Int)

    fun cloudProviderKeys(): List<String> = emptyList()
}

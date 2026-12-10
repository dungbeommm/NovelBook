package com.novel.book.app.engine.speech

import android.content.Context
import android.util.Log
import com.novel.book.app.engine.ApiError
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Manages TTS providers:
 * - `android`: local device TextToSpeech engine
 * - `novelbook`: local offline AI models
 * - `exttts`: online TTS solely via installed `type = "tts"` extensions
 */
object TtsManager {

    private const val TAG = "TtsManager"

    private lateinit var android: AndroidTtsProvider
    private lateinit var novelbook: NovelBookTtsProvider
    private lateinit var exttts: ExtensionTtsProvider

    @Volatile var disabledProviders: Set<String> = emptySet()
        private set

    fun setDisabledProviders(keys: Set<String>) {
        disabledProviders = keys.map { it.lowercase() }.filterNot { it == "offline" }.toSet()
    }

    fun isProviderDisabled(providerKey: String): Boolean =
        providerKey.lowercase() in disabledProviders

    @Volatile private var initialized = false
    @Volatile private var appContext: Context? = null

    @Volatile var lastError: String? = null
        private set

    const val DEFAULT_VOICE = TtsVoicePolicy.DEFAULT_VOICE

    fun init(context: Context) {
        appContext = context.applicationContext
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            android = AndroidTtsProvider(context)
            novelbook = NovelBookTtsProvider()
            exttts = ExtensionTtsProvider()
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

    fun invalidateExtensionVoices(extensionId: String? = null) {
        if (initialized) {
            exttts.invalidate(extensionId)
        }
    }

    fun ttsPolicyForVoice(voiceKey: String?): com.novel.book.app.engine.extensions.NovelBookTtsPolicy? {
        if (voiceKey.isNullOrBlank()) return null
        if (!voiceKey.startsWith(ExtensionTtsProvider.PREFIX, ignoreCase = true)) return null
        return if (initialized) exttts.policyForVoice(voiceKey) else {
            val normalized = voiceKey.substring(ExtensionTtsProvider.PREFIX.length)
            val sep = normalized.indexOf(':')
            if (sep <= 0) null else com.novel.book.app.engine.extensions.NovelBookExtensionStore
                .findById(normalized.substring(0, sep))?.ttsPolicy
        }
    }

    fun reloadCloudProviders() {
        invalidateExtensionVoices()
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
            "exttts" -> exttts to voiceId
            else -> null to voiceId
        }
    }

    suspend fun synthesize(text: String, voiceKey: String?, speed: Double = 1.0, pitch: Double = 1.0): ByteArray? {
        clearLastError()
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
            return null
        }
        return try {
            val audio = provider.synthesize(text, voiceId, speed, pitch)
            if (audio == null || audio.isEmpty()) {
                val detail = when (provider) {
                    is AndroidTtsProvider -> provider.lastError
                    is ExtensionTtsProvider -> provider.lastError
                    else -> null
                }
                noteError(detail ?: "Giọng ${key.substringBefore(':')} không tạo được âm thanh")
                null
            } else {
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
        add(exttts.voiceList)
        add(android.voiceList)
        add(novelbook.voiceList)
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
            "exttts_available" to exttts.isConfigured(),
            "cloud_providers" to emptyList<String>(),
            "total_voices" to getAllVoices().size,
            "default_voice" to DEFAULT_VOICE,
            "last_error" to (lastError ?: ""),
        )
    }

    fun providerInfo(): List<ProviderInfo> {
        ensureInitialized()
        if (!initialized) return emptyList()
        val list = ArrayList<ProviderInfo>()
        list.add(ProviderInfo("android", "Android TTS (Thiết bị)", true, true, android.voiceList.size))
        list.add(ProviderInfo("novelbook", "NovelBook AI (ngoại tuyến)", novelbook.isConfigured(), true, novelbook.voiceList.size))
        list.add(ProviderInfo("exttts", "Extension TTS (trực tuyến)", exttts.isConfigured(), true, exttts.voiceList.size))
        return list
    }

    data class ProviderInfo(val key: String, val name: String, val configured: Boolean, val free: Boolean, val voices: Int)

    fun cloudProviderKeys(): List<String> = emptyList()
}

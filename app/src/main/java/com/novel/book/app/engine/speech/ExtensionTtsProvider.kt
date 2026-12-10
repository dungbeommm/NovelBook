package com.novel.book.app.engine.speech

import android.util.Base64
import android.util.Log
import android.os.SystemClock
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookJsEngine
import com.novel.book.app.engine.extensions.NovelBookTtsPolicy
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/**
 * Online TTS provider powered exclusively by installed vBook/NovelBook `type = "tts"` extensions.
 *
 * Voice IDs follow `"exttts:<extensionId>:<voiceId>"` so each installed TTS extension
 * appears as its own voice group in the player and settings UI.
 */
class ExtensionTtsProvider : TtsProvider {

    companion object {
        private const val TAG = "ExtensionTtsProvider"
        const val PREFIX = "exttts:"
    }

    @Volatile
    var lastError: String? = null
        private set

    private val cachedVoicesByExt = ConcurrentHashMap<String, List<JsonObject>>()
    private val throttleMutexByExt = ConcurrentHashMap<String, Mutex>()
    private val serialMutexByExt = ConcurrentHashMap<String, Mutex>()
    private val lastRequestMsByExt = ConcurrentHashMap<String, Long>()

    override fun isConfigured(): Boolean = NovelBookExtensionStore.ttsExtensions().isNotEmpty()

    fun policyForVoice(voiceId: String?): NovelBookTtsPolicy? {
        if (voiceId.isNullOrBlank()) return null
        if (!voiceId.startsWith(PREFIX, ignoreCase = true)) return null
        val normalized = voiceId.substring(PREFIX.length)
        val sep = normalized.indexOf(':')
        if (sep <= 0) return null
        val extId = normalized.substring(0, sep)
        return NovelBookExtensionStore.findById(extId)?.ttsPolicy
    }

    private suspend fun awaitThrottle(extId: String, delayMs: Long) {
        if (delayMs <= 0L) return
        val mutex = throttleMutexByExt.computeIfAbsent(extId) { Mutex() }
        mutex.withLock {
            val now = SystemClock.elapsedRealtime()
            val last = lastRequestMsByExt[extId] ?: 0L
            val wait = delayMs - (now - last)
            if (last > 0L && wait > 0L) delay(wait)
            lastRequestMsByExt[extId] = SystemClock.elapsedRealtime()
        }
    }

    fun invalidate(extensionId: String? = null) {
        if (extensionId.isNullOrBlank()) {
            cachedVoicesByExt.clear()
        } else {
            cachedVoicesByExt.remove(extensionId)
        }
    }

    override val voiceList: List<JsonObject>
        get() {
            val exts = NovelBookExtensionStore.ttsExtensions()
            if (exts.isEmpty()) return emptyList()
            val out = ArrayList<JsonObject>()
            for (ext in exts) {
                val voices = cachedVoicesByExt[ext.id] ?: loadVoicesForExtension(ext)
                out.addAll(voices)
            }
            return out
        }

    private fun loadVoicesForExtension(ext: NovelBookExtension): List<JsonObject> {
        val fetched = try {
            runBlocking { NovelBookJsEngine.ttsVoices(ext) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to load TTS voices from ${ext.metadata.name}: ${e.message}")
            return emptyList()
        }
        val mapped = fetched.mapNotNull { voice ->
            val rawId = voice.id.trim()
            if (rawId.isEmpty()) return@mapNotNull null
            val displayName = voice.name.trim().ifBlank { rawId }
            val lang = voice.language.trim().ifBlank { "vi-VN" }
            val gender = normalizeGender(voice.gender, rawId, displayName)
            TtsUtil.voice(
                voiceId = "$PREFIX${ext.id}:$rawId",
                name = displayName,
                gender = gender,
                tier = "Extension",
                language = lang,
                provider = ext.metadata.name.ifBlank { "Extension TTS" },
                icon = "exttts",
                needsApiKey = false,
            )
        }
        if (mapped.isNotEmpty()) {
            cachedVoicesByExt[ext.id] = mapped
        }
        return mapped
    }

    override suspend fun synthesize(
        text: String,
        voiceId: String,
        speed: Double,
        pitch: Double,
    ): ByteArray? {
        lastError = null
        val clean = text.trim()
        if (clean.isEmpty()) {
            lastError = "Đoạn văn bản rỗng"
            return null
        }
        val normalized = voiceId.removePrefix(PREFIX)
        val sep = normalized.indexOf(':')
        if (sep <= 0 || sep == normalized.lastIndex) {
            lastError = "Mã giọng extension không hợp lệ: $voiceId"
            return null
        }
        val extId = normalized.substring(0, sep)
        val rawVoiceId = normalized.substring(sep + 1)
        val ext = NovelBookExtensionStore.findById(extId)
        if (ext == null || !ext.enabled) {
            lastError = "Extension giọng đọc chưa được cài hoặc đang tắt"
            return null
        }
        val policy = ext.ttsPolicy
        return try {
            val base64Audio = if (!policy.preloadParallel) {
                val serial = serialMutexByExt.computeIfAbsent(ext.id) { Mutex() }
                serial.withLock {
                    awaitThrottle(ext.id, policy.requestDelayMs)
                    NovelBookJsEngine.ttsSpeak(ext, clean, rawVoiceId)
                }
            } else {
                awaitThrottle(ext.id, policy.requestDelayMs)
                NovelBookJsEngine.ttsSpeak(ext, clean, rawVoiceId)
            }
            val cleanedB64 = base64Audio
                .substringAfter("base64,", base64Audio)
                .replace(Regex("\\s+"), "")
            val bytes = Base64.decode(cleanedB64, Base64.DEFAULT)
            if (bytes.isEmpty()) {
                lastError = "Extension ${ext.metadata.name} trả về âm thanh rỗng"
                null
            } else {
                bytes
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Throwable) {
            lastError = e.message?.takeIf { it.isNotBlank() }
                ?: "Lỗi đọc từ extension ${ext.metadata.name}"
            null
        }
    }

    private fun normalizeGender(rawGender: String, voiceId: String, name: String): String {
        val g = rawGender.trim().uppercase()
        if (g == "FEMALE" || g == "F" || g == "NỮ" || g == "NU") return "FEMALE"
        if (g == "MALE" || g == "M" || g == "NAM") return "MALE"
        val hint = "$voiceId $name".lowercase()
        return when {
            "female" in hint || "woman" in hint || "girl" in hint || "hoaimy" in hint -> "FEMALE"
            "male" in hint || "man" in hint || "boy" in hint || "namminh" in hint -> "MALE"
            else -> "NEUTRAL"
        }
    }
}

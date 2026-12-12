package com.novel.book.app.engine.speech

import android.os.SystemClock
import android.util.Log
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookJsEngine
import com.novel.book.app.engine.extensions.NovelBookUrlNormalizer
import com.novel.book.app.engine.extensions.NovelBookTtsPolicy
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject
import okhttp3.Request
import java.util.Base64

/**
 * Primary TTS provider powered by installed NovelBook `type = "tts"` extensions.
 *
 * Voice IDs follow `"exttts:<extensionId>:<voiceId>"` so each installed TTS extension
 * appears as its own voice group in the player and settings UI, with per-extension
 * concurrency control, rate-limit throttling, and support for Base64, Base64URL,
 * data URIs, and direct HTTP(S) audio URLs.
 */
class ExtensionTtsProvider : TtsProvider {

    companion object {
        private const val TAG = "ExtensionTtsProvider"
        const val PREFIX = "exttts:"
        private const val DEFAULT_MAX_CONCURRENT_PER_EXT = 4
        private const val MAX_AUDIO_URL_BYTES = 16 * 1024 * 1024
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
    }

    @Volatile
    var lastError: String? = null
        private set

    private val audioHttp by lazy {
        TtsUtil.http.newBuilder()
            .dns(NovelBookUrlNormalizer.externalDns(TtsUtil.http.dns))
            .addNetworkInterceptor { chain ->
                NovelBookUrlNormalizer.assertSafeExternalUrl(chain.request().url.toString(), allowHttp = true)
                chain.proceed(chain.request())
            }
            .build()
    }

    private val cachedVoicesByExt = ConcurrentHashMap<String, List<JsonObject>>()
    private val throttleMutexByExt = ConcurrentHashMap<String, Mutex>()
    private val lastRequestMsByExt = ConcurrentHashMap<String, Long>()
    private val concurrencyLimitByExt = ConcurrentHashMap<String, Pair<Int, Semaphore>>()
    private val refreshMutex = Mutex()

    override fun isConfigured(): Boolean = NovelBookExtensionStore.ttsExtensions().isNotEmpty()

    fun policyForVoice(voiceId: String?): NovelBookTtsPolicy? {
        val extId = parseExtensionId(voiceId) ?: return null
        return NovelBookExtensionStore.findById(extId)?.ttsPolicy
    }

    fun defaultVoiceId(): String? {
        for (ext in NovelBookExtensionStore.ttsExtensions()) {
            val first = cachedVoicesByExt[ext.id]?.firstOrNull() ?: continue
            val id = first["voice_id"]?.toString()?.trim('"')?.takeIf { it.isNotBlank() }
            if (id != null) return id
        }
        return null
    }

    private fun stripPrefix(voiceId: String): String {
        val trimmed = voiceId.trim()
        return if (trimmed.startsWith(PREFIX, ignoreCase = true)) {
            trimmed.substring(PREFIX.length)
        } else {
            trimmed
        }
    }

    private fun parseExtensionId(voiceId: String?): String? {
        if (voiceId.isNullOrBlank()) return null
        val normalized = stripPrefix(voiceId)
        val sep = normalized.indexOf(':')
        return if (sep > 0) normalized.substring(0, sep) else null
    }

    private fun semaphoreFor(extId: String, parallel: Boolean, preloadSize: Int): Semaphore {
        val permits = if (!parallel) 1 else preloadSize.coerceIn(2, DEFAULT_MAX_CONCURRENT_PER_EXT)
        val existing = concurrencyLimitByExt[extId]
        if (existing != null && existing.first == permits) return existing.second
        val created = Semaphore(permits)
        concurrencyLimitByExt[extId] = permits to created
        return created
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

    suspend fun refreshVoices() = refreshMutex.withLock {
        val active = NovelBookExtensionStore.ttsExtensions()
        val activeIds = active.mapTo(mutableSetOf()) { it.id }
        cachedVoicesByExt.keys.retainAll(activeIds)
        concurrencyLimitByExt.keys.retainAll(activeIds)
        if (active.isEmpty()) return@withLock
        val results = coroutineScope {
            active.map { extension ->
                async {
                    val loaded = withTimeoutOrNull(8_000L) {
                        loadVoicesForExtension(extension)
                    }
                    extension.id to loaded
                }
            }.awaitAll()
        }
        for ((extId, loaded) in results) {
            if (loaded != null && (loaded.isNotEmpty() || cachedVoicesByExt[extId].isNullOrEmpty())) {
                cachedVoicesByExt[extId] = loaded
            }
        }
    }

    override val voiceList: List<JsonObject>
        get() = NovelBookExtensionStore.ttsExtensions()
            .flatMap { cachedVoicesByExt[it.id].orEmpty() }

    private suspend fun loadVoicesForExtension(ext: NovelBookExtension): List<JsonObject>? {
        val fetched = try {
            NovelBookJsEngine.ttsVoices(ext)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to load TTS voices from ${ext.metadata.name}: ${e.message}")
            return null
        }
        return fetched.mapNotNull { voice ->
            val rawId = voice.id.trim()
            if (rawId.isEmpty()) return@mapNotNull null
            val displayName = voice.name.trim().ifBlank { rawId }
            val lang = voice.language.trim().ifBlank { "vi-VN" }
            val gender = normalizeGender(voice.gender, rawId, displayName)
            TtsUtil.voice(
                voiceId = "$PREFIX${ext.id}:$rawId",
                name = displayName,
                gender = gender,
                tier = "Tiện ích",
                language = lang,
                provider = ext.metadata.name.ifBlank { "Tiện ích TTS" },
                icon = "exttts",
                needsApiKey = false,
            )
        }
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
        val normalized = stripPrefix(voiceId)
        val sep = normalized.indexOf(':')
        if (sep <= 0 || sep == normalized.lastIndex) {
            lastError = "Mã giọng tiện ích không hợp lệ: $voiceId"
            return null
        }
        val extId = normalized.substring(0, sep)
        val rawVoiceId = normalized.substring(sep + 1)
        val ext = NovelBookExtensionStore.findById(extId)
        if (ext == null || !ext.enabled || !NovelBookExtensionPolicy.isTtsType(ext.metadata.type)) {
            lastError = "Tiện ích giọng đọc chưa được cài hoặc đang tắt"
            return null
        }
        val policy = ext.ttsPolicy
        val gate = semaphoreFor(ext.id, policy.preloadParallel, policy.preloadSize)
        return try {
            val payload = gate.withPermit {
                awaitThrottle(ext.id, policy.requestDelayMs)
                NovelBookJsEngine.ttsSpeak(ext, clean, rawVoiceId)
            }
            val bytes = decodeAudioPayload(payload, ext.metadata.name)
            if (bytes == null || bytes.isEmpty()) {
                if (lastError == null) {
                    lastError = "Tiện ích ${ext.metadata.name} trả về âm thanh rỗng"
                }
                null
            } else {
                bytes
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Throwable) {
            lastError = e.message?.takeIf { it.isNotBlank() }
                ?: "Lỗi đọc từ tiện ích ${ext.metadata.name}"
            null
        }
    }

    private fun decodeAudioPayload(rawPayload: String, extName: String): ByteArray? {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return downloadAudioUrl(trimmed, extName)
        }
        var b64 = trimmed
            .substringAfter("base64,", trimmed)
            .replace(Regex("\\s+"), "")
            .replace('-', '+')
            .replace('_', '/')
        if (b64.isEmpty()) return null
        val mod = b64.length % 4
        if (mod != 0) b64 += "=".repeat(4 - mod)
        return runCatching { Base64.getDecoder().decode(b64) }
            .onFailure { lastError = "Tiện ích $extName trả về dữ liệu âm thanh không hợp lệ" }
            .getOrNull()
    }

    private fun downloadAudioUrl(url: String, extName: String): ByteArray? {
        val req = Request.Builder()
            .url(NovelBookUrlNormalizer.assertSafeExternalUrl(url, allowHttp = true))
            .header("User-Agent", USER_AGENT)
            .build()
        return runCatching {
            audioHttp.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    lastError = "Tiện ích $extName tải âm thanh lỗi HTTP ${res.code}"
                    return@use null
                }
                val body = res.body ?: return@use null
                if (body.contentLength() > MAX_AUDIO_URL_BYTES) {
                    lastError = "Âm thanh từ $extName vượt quá giới hạn dung lượng"
                    return@use null
                }
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                body.byteStream().use { input ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        if (out.size() + n > MAX_AUDIO_URL_BYTES) {
                            lastError = "Âm thanh từ $extName vượt quá giới hạn dung lượng"
                            return@use null
                        }
                        out.write(buf, 0, n)
                    }
                }
                out.toByteArray()
            }
        }.onFailure {
            lastError = "Không tải được âm thanh từ $extName"
        }.getOrNull()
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

package com.novel.book.app.engine.speech

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.novel.book.app.engine.Config
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.util.Locale

/**
 * System TextToSpeech provider. Availability depends on the installed Android engine.
 * synthesizeToFile -> WAV bytes. voice_id dang "android:{voiceName}" hoac "android:default".
 */
class AndroidTtsProvider(private val context: Context) : TtsProvider {

    private var tts: TextToSpeech? = null
    private val ready = CompletableDeferred<Boolean>()
    private val synthesisMutex = Mutex()
    @Volatile var lastError: String? = null
        private set
    @Volatile private var voicesCache: List<JsonObject> = listOf(
        TtsUtil.voice("android:default", "Android 1", "NEUTRAL", "Thiết bị", "vi-VN", "Android TTS", "android", false)
    )

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    try { tts?.language = Locale("vi", "VN") } catch (_: Exception) {}
                    refreshVoices()
                    if (!ready.isCompleted) ready.complete(true)
                } else {
                    if (!ready.isCompleted) ready.complete(false)
                }
            }
        } catch (_: Exception) {
            if (!ready.isCompleted) ready.complete(false)
        }
    }

    private fun resolveEngineLabel(engine: TextToSpeech): String {
        val pkg = runCatching { engine.defaultEngine.orEmpty() }.getOrDefault("")
        val installedLabel = runCatching {
            engine.engines.firstOrNull { it.name == pkg }?.label?.trim()
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return when {
            pkg.equals("com.google.android.tts", ignoreCase = true) -> "Google TTS"
            pkg.equals("com.samsung.smt", ignoreCase = true) -> "Samsung TTS"
            !installedLabel.isNullOrBlank() -> installedLabel
            else -> "Android TTS"
        }
    }

    private fun isLocalVoice(voice: Voice): Boolean {
        val netRequired = runCatching { voice.isNetworkConnectionRequired }.getOrDefault(false)
        if (netRequired) return false
        val features = runCatching { voice.features ?: emptySet() }.getOrDefault(emptySet())
        if (features.any { it.contains("network", ignoreCase = true) }) return false
        return !voice.name.contains("-network", ignoreCase = true)
    }

    private fun refreshVoices() {
        try {
            val engine = tts ?: return
            val out = ArrayList<JsonObject>()
            val engineLabel = resolveEngineLabel(engine)
            out.add(
                TtsUtil.voice(
                    voiceId = "android:default",
                    name = "$engineLabel · Mặc định",
                    gender = "NEUTRAL",
                    tier = "Thiết bị",
                    language = "vi-VN",
                    provider = "Android TTS",
                    icon = "android",
                    needsApiKey = false,
                ),
            )
            val allVoices: Set<Voice> = runCatching { engine.voices ?: emptySet() }.getOrDefault(emptySet())
            val sysLang = Locale.getDefault().language
            val localVoices = allVoices
                .filter { voice ->
                    if (!isLocalVoice(voice)) return@filter false
                    val lang = runCatching { voice.locale.language }.getOrDefault("")
                    lang.equals("vi", true) || lang.equals("vie", true) ||
                        lang.equals("en", true) || lang.equals(sysLang, true)
                }
                .sortedWith(
                    compareBy<Voice>(
                        {
                            val lang = runCatching { it.locale.language }.getOrDefault("")
                            if (lang.equals("vi", true) || lang.equals("vie", true)) 0 else 1
                        },
                        { runCatching { it.locale.toLanguageTag() }.getOrDefault("") },
                        { it.name },
                    ),
                )
            localVoices.forEachIndexed { index, voice ->
                val locale = runCatching { voice.locale }.getOrNull()
                val langTag = locale?.toLanguageTag()?.ifBlank { "vi-VN" } ?: "vi-VN"
                val langDisplay = locale?.getDisplayLanguage(Locale("vi", "VN"))
                    ?.replaceFirstChar { it.uppercase() }
                    ?.ifBlank { langTag }
                    ?: langTag
                val shortCode = voice.name
                    .substringAfterLast('#')
                    .substringAfterLast('-')
                    .removeSuffix("_local")
                    .ifBlank { "${index + 1}" }
                val gender = when {
                    voice.name.contains("female", true) || shortCode.endsWith("f", true) -> "FEMALE"
                    voice.name.contains("male", true) || shortCode.endsWith("m", true) -> "MALE"
                    else -> "NEUTRAL"
                }
                out.add(
                    TtsUtil.voice(
                        voiceId = "android:${voice.name}",
                        name = "$engineLabel · $langDisplay ($shortCode)",
                        gender = gender,
                        tier = "Thiết bị",
                        language = langTag,
                        provider = "Android TTS",
                        icon = "android",
                        needsApiKey = false,
                    ),
                )
            }
            voicesCache = out
        } catch (_: Exception) {}
    }

    override val voiceList: List<JsonObject>
        get() {
            if (ready.isCompleted && voicesCache.size <= 1) {
                refreshVoices()
            }
            return voicesCache
        }

    override fun isConfigured(): Boolean = true

    override suspend fun synthesize(text: String, voiceId: String, speed: Double, pitch: Double): ByteArray? = synthesisMutex.withLock {
        lastError = null
        val ok = withTimeoutOrNull(10_000) { ready.await() } ?: false
        val engine = tts
        if (!ok || engine == null) {
            lastError = "Android TTS chưa sẵn sàng hoặc thiết bị không có bộ đọc"
            return@withLock null
        }
        val clean = text.trim()
        if (clean.isEmpty()) {
            lastError = "Đoạn văn bản rỗng"
            return@withLock null
        }

        val targetVoice = voiceId.removePrefix("android:")
        try {
            if (targetVoice.isNotBlank() && targetVoice != "default") {
                val match = engine.voices?.firstOrNull { it.name == targetVoice }
                if (match != null) engine.voice = match
            }
            engine.setSpeechRate(TtsUtil.clampSpeed(speed).toFloat())
            engine.setPitch(TtsUtil.clampPitch(pitch).toFloat())
        } catch (_: Exception) {}

        val outFile = File(File(Config.dataDir, "tts_tmp").apply { mkdirs() }, "tts_${System.nanoTime()}.wav")
        val done = CompletableDeferred<Boolean>()
        val uid = "u${System.nanoTime()}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == uid && !done.isCompleted) done.complete(true)
            }
            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId == uid && !done.isCompleted) done.complete(false)
            }
            @Deprecated("deprecated") override fun onError(utteranceId: String?) {
                if (utteranceId == uid && !done.isCompleted) done.complete(false)
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == uid && !done.isCompleted) done.complete(false)
            }
        })

        return try {
            val params = Bundle()
            val res = engine.synthesizeToFile(clean, params, outFile, uid)
            if (res != TextToSpeech.SUCCESS) {
                lastError = "Android TTS từ chối tổng hợp (mã $res)"
                return@withLock null
            }
            val success = withTimeoutOrNull(120_000) { done.await() }
            if (success == null) {
                runCatching { engine.stop() }
                lastError = "Android TTS quá thời gian chờ"
                return@withLock null
            }
            if (success && outFile.exists() && outFile.length() > 0) {
                outFile.readBytes()
            } else {
                lastError = "Android TTS không tạo được tệp âm thanh"
                null
            }
        } catch (cancelled: CancellationException) {
            runCatching { engine.stop() }
            throw cancelled
        } finally {
            try { outFile.delete() } catch (_: Exception) {}
        }
    }
}

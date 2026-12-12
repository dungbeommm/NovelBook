package com.novel.book.app.engine.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.novel.book.app.engine.Config
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.util.Locale

/**
 * System TextToSpeech provider ưu tiên bind trực tiếp `com.google.android.tts`
 * (Speech Services by Google) để lấy đầy đủ bộ giọng tiếng Việt nhanh nhất,
 * tự fallback về bộ đọc mặc định của thiết bị nếu máy không cài Google TTS.
 */
class AndroidTtsProvider(private val context: Context) : TtsProvider {

    companion object {
        const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
    }

    private val appContext = context.applicationContext
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var activeEnginePackage: String = ""
    private val ready = CompletableDeferred<Boolean>()
    private val synthesisMutex = Mutex()
    @Volatile var lastError: String? = null
        private set
    @Volatile var onVoicesUpdated: (() -> Unit)? = null
    @Volatile private var voicesCache: List<JsonObject> = listOf(
        TtsUtil.voice("android:default", "Android Mặc định", "NEUTRAL", "Thiết bị", "vi-VN", "Android TTS", "android", false)
    )

    init {
        initEngine()
    }

    private fun isGoogleTtsInstalled(): Boolean {
        val pm = appContext.packageManager
        try {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(GOOGLE_TTS_PACKAGE, 0)
            return true
        } catch (_: Exception) {}
        return try {
            val intent = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
            @Suppress("DEPRECATION")
            pm.queryIntentServices(intent, 0).any {
                it.serviceInfo?.packageName.equals(GOOGLE_TTS_PACKAGE, ignoreCase = true)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun initEngine() {
        val preferGoogle = isGoogleTtsInstalled()
        if (preferGoogle) {
            bindEngine(GOOGLE_TTS_PACKAGE, fallbackToDefault = true)
        } else {
            bindEngine(null, fallbackToDefault = false)
        }
    }

    private fun bindEngine(enginePkg: String?, fallbackToDefault: Boolean) {
        try {
            val instanceRef = java.util.concurrent.atomic.AtomicReference<TextToSpeech?>(null)
            val initPending = java.util.concurrent.atomic.AtomicBoolean(false)
            fun finishInit(engine: TextToSpeech) {
                activeEnginePackage = enginePkg ?: runCatching { engine.defaultEngine.orEmpty() }.getOrDefault("")
                try { engine.language = Locale("vi", "VN") } catch (_: Exception) {}
                refreshVoicesInternal(engine)
                if (!ready.isCompleted) ready.complete(true)
            }
            val listener = TextToSpeech.OnInitListener { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = instanceRef.get() ?: tts
                    if (engine != null) {
                        finishInit(engine)
                    } else {
                        // onInit gọi đồng bộ trước khi constructor trả về -> xử lý ngay sau khi gán instanceRef.
                        initPending.set(true)
                    }
                } else if (fallbackToDefault && enginePkg != null) {
                    runCatching { instanceRef.get()?.shutdown() }
                    bindEngine(null, fallbackToDefault = false)
                } else {
                    if (!ready.isCompleted) ready.complete(false)
                }
            }
            val created = if (enginePkg != null) {
                TextToSpeech(appContext, listener, enginePkg)
            } else {
                TextToSpeech(appContext, listener)
            }
            instanceRef.set(created)
            tts = created
            if (initPending.getAndSet(false)) {
                finishInit(created)
            }
        } catch (_: Exception) {
            if (fallbackToDefault && enginePkg != null) {
                bindEngine(null, fallbackToDefault = false)
            } else if (!ready.isCompleted) {
                ready.complete(false)
            }
        }
    }

    /**
     * Đợi bộ đọc sẵn sàng và quét nhanh đến khi `com.google.android.tts` trả về
     * đầy đủ danh sách giọng (Google TTS thường nạp bảng giọng bất đồng bộ sau `onInit`).
     */
    suspend fun awaitAndRefreshVoices(timeoutMs: Long = 3_000L): Int {
        val ok = withTimeoutOrNull(timeoutMs) { ready.await() } ?: false
        if (!ok) return voicesCache.size
        var count = refreshVoicesInternal()
        if (count <= 1) {
            val pollDeadline = System.currentTimeMillis() + 1_200L
            while (System.currentTimeMillis() < pollDeadline) {
                delay(120L)
                count = refreshVoicesInternal()
                if (count > 1) break
            }
        }
        return count
    }

    private fun refreshVoicesInternal(engineOverride: TextToSpeech? = null): Int {
        try {
            val engine = engineOverride ?: tts ?: return voicesCache.size
            val pkg = activeEnginePackage.ifBlank {
                runCatching { engine.defaultEngine.orEmpty() }.getOrDefault("")
            }.lowercase()
            val engineName = when {
                pkg == GOOGLE_TTS_PACKAGE -> "Google"
                pkg.contains("samsung") -> "Samsung"
                else -> "Android"
            }
            val out = ArrayList<JsonObject>()
            out.add(
                TtsUtil.voice(
                    "android:default",
                    "$engineName Mặc định",
                    "NEUTRAL",
                    "Thiết bị",
                    "vi-VN",
                    "Android TTS",
                    "android",
                    false,
                ),
            )
            val allVoices: Set<Voice> = try { engine.voices ?: emptySet() } catch (_: Exception) { emptySet() }
            val vietnamese = allVoices.filter { voice ->
                val lang = runCatching { voice.locale.language }.getOrDefault("")
                val tag = runCatching { voice.locale.toLanguageTag() }.getOrDefault("")
                val name = voice.name
                lang.equals("vi", true) ||
                    lang.equals("vie", true) ||
                    tag.startsWith("vi", true) ||
                    name.startsWith("vi-", true) ||
                    name.startsWith("vi_", true)
            }
            val candidates = vietnamese
                .sortedWith(
                    compareBy<Voice>(
                        { runCatching { it.isNetworkConnectionRequired }.getOrDefault(false) },
                        { it.name.lowercase() },
                    ),
                )
            candidates.forEachIndexed { index, voice ->
                val network = runCatching { voice.isNetworkConnectionRequired }.getOrDefault(false)
                val shortCode = formatVoiceCode(voice.name)
                val langTag = runCatching { voice.locale.toLanguageTag() }.getOrDefault("vi-VN").ifBlank { "vi-VN" }
                val label = if (shortCode.isNotBlank()) {
                    "$engineName ${index + 1} ($shortCode)"
                } else {
                    "$engineName ${index + 1}"
                }
                out.add(
                    TtsUtil.voice(
                        "android:${voice.name}",
                        label,
                        "NEUTRAL",
                        if (network) "Online" else "Thiết bị",
                        langTag,
                        "Android TTS",
                        "android",
                        false,
                    ),
                )
            }
            val changed = out.size != voicesCache.size || out != voicesCache
            voicesCache = out
            if (changed) onVoicesUpdated?.invoke()
            return out.size
        } catch (_: Exception) {
            return voicesCache.size
        }
    }

    private fun formatVoiceCode(rawName: String): String {
        val cleaned = rawName.trim()
            .removePrefix("vi-vn-x-")
            .removePrefix("vi-VN-x-")
            .removePrefix("vi-vn-")
            .removePrefix("vi-VN-")
            .removeSuffix("-local")
            .removeSuffix("-network")
        return cleaned.take(18)
    }

    override val voiceList: List<JsonObject>
        get() {
            if (ready.isCompleted && voicesCache.size <= 1) {
                refreshVoicesInternal()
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
                if (match != null) {
                    engine.voice = match
                } else {
                    engine.language = Locale("vi", "VN")
                }
            } else {
                engine.language = Locale("vi", "VN")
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

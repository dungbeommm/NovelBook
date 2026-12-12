package com.novel.book.app.engine.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * System TextToSpeech provider ưu tiên bind trực tiếp `com.google.android.tts`
 * (Speech Services by Google) để lấy đầy đủ bộ giọng tiếng Việt nhanh nhất,
 * tự fallback về bộ đọc mặc định của thiết bị nếu máy không cài Google TTS.
 *
 * Tối ưu chống khựng/load giữa chừng:
 * - Cache bảng `Voice` và trạng thái voice/speed/pitch đã áp dụng để không gọi IPC mỗi câu.
 * - Đăng ký 1 `UtteranceProgressListener` duy nhất theo vòng đời engine.
 * - Ưu tiên giọng tiếng Việt ngoại tuyến (local) cho `android:default` và tự fallback
 *   sang giọng local khi giọng `*-network` gặp lỗi mạng.
 * - Tự động rebind `TextToSpeech` khi hệ thống/OEM ngắt dịch vụ nền hoặc quá thời gian chờ.
 */
class AndroidTtsProvider(private val context: Context) : TtsProvider {

    companion object {
        const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
        private const val INIT_TIMEOUT_MS = 8_000L
        private const val REBIND_TIMEOUT_MS = 5_000L
        private const val MIN_SYNTH_TIMEOUT_MS = 15_000L
        private const val MAX_SYNTH_TIMEOUT_MS = 35_000L
    }

    private val appContext = context.applicationContext
    private val ttsTmpDir: File by lazy {
        File(appContext.cacheDir, "tts_tmp").apply { mkdirs() }
    }

    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var activeEnginePackage: String = ""
    @Volatile private var ready: CompletableDeferred<Boolean> = CompletableDeferred()
    private val synthesisMutex = Mutex()
    private val pendingUtterances = ConcurrentHashMap<String, CompletableDeferred<Int>>()
    private val utteranceSeq = AtomicLong(0L)

    @Volatile private var voiceObjectsByName: Map<String, Voice> = emptyMap()
    @Volatile private var preferredOfflineViVoice: Voice? = null
    @Volatile private var appliedVoiceKey: String? = null
    @Volatile private var appliedSpeed: Float = Float.NaN
    @Volatile private var appliedPitch: Float = Float.NaN

    @Volatile var lastError: String? = null
        private set
    @Volatile var onVoicesUpdated: (() -> Unit)? = null
    @Volatile private var voicesCache: List<JsonObject> = listOf(
        TtsUtil.voice("android:default", "Android Mặc định", "NEUTRAL", "Thiết bị", "vi-VN", "Android TTS", "android", false)
    )

    init {
        cleanupStaleTempFiles()
        initEngine()
    }

    private fun cleanupStaleTempFiles() {
        runCatching {
            val cutoff = System.currentTimeMillis() - 5 * 60_000L
            ttsTmpDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith("tts_") && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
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

    private fun resetAppliedConfig() {
        appliedVoiceKey = null
        appliedSpeed = Float.NaN
        appliedPitch = Float.NaN
    }

    private fun failPendingUtterances() {
        val keys = pendingUtterances.keys.toList()
        for (key in keys) {
            pendingUtterances.remove(key)?.let { deferred ->
                if (!deferred.isCompleted) deferred.complete(TextToSpeech.ERROR)
            }
        }
    }

    private fun rebindEngine() {
        failPendingUtterances()
        val old = tts
        tts = null
        resetAppliedConfig()
        voiceObjectsByName = emptyMap()
        preferredOfflineViVoice = null
        ready = CompletableDeferred()
        runCatching { old?.stop() }
        runCatching { old?.shutdown() }
        initEngine()
    }

    private fun attachProgressListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                val id = utteranceId ?: return
                pendingUtterances.remove(id)?.let { deferred ->
                    if (!deferred.isCompleted) deferred.complete(TextToSpeech.SUCCESS)
                }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                val id = utteranceId ?: return
                pendingUtterances.remove(id)?.let { deferred ->
                    if (!deferred.isCompleted) deferred.complete(TextToSpeech.STOPPED)
                }
            }

            @Deprecated("deprecated")
            override fun onError(utteranceId: String?) {
                val id = utteranceId ?: return
                pendingUtterances.remove(id)?.let { deferred ->
                    if (!deferred.isCompleted) deferred.complete(TextToSpeech.ERROR)
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                val id = utteranceId ?: return
                pendingUtterances.remove(id)?.let { deferred ->
                    if (!deferred.isCompleted) deferred.complete(errorCode)
                }
            }
        })
    }

    private fun bindEngine(enginePkg: String?, fallbackToDefault: Boolean) {
        val readyTarget = ready
        try {
            val instanceRef = AtomicReference<TextToSpeech?>(null)
            val initPending = AtomicBoolean(false)
            fun finishInit(engine: TextToSpeech) {
                activeEnginePackage = enginePkg ?: runCatching { engine.defaultEngine.orEmpty() }.getOrDefault("")
                resetAppliedConfig()
                attachProgressListener(engine)
                refreshVoicesInternal(engine)
                preferredOfflineViVoice?.let { offline ->
                    runCatching {
                        engine.voice = offline
                        appliedVoiceKey = "voice:${offline.name}"
                    }
                } ?: runCatching {
                    engine.language = Locale("vi", "VN")
                    appliedVoiceKey = "locale:vi-VN"
                }
                if (!readyTarget.isCompleted) readyTarget.complete(true)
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
                    if (!readyTarget.isCompleted) readyTarget.complete(false)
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
            } else if (!readyTarget.isCompleted) {
                readyTarget.complete(false)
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
            if (allVoices.isNotEmpty()) {
                voiceObjectsByName = allVoices.associateBy { it.name }
            }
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
                        { -(runCatching { it.quality }.getOrDefault(Voice.QUALITY_NORMAL)) },
                        { it.name.lowercase() },
                    ),
                )
            preferredOfflineViVoice = candidates.firstOrNull { voice ->
                !runCatching { voice.isNetworkConnectionRequired }.getOrDefault(false) &&
                    !runCatching { voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true }.getOrDefault(false)
            } ?: candidates.firstOrNull { voice ->
                !runCatching { voice.isNetworkConnectionRequired }.getOrDefault(false)
            }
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

    /**
     * Áp dụng voice/speed/pitch lên [engine] chỉ khi giá trị thực sự thay đổi,
     * tránh gọi IPC `engine.voices` và ép Google TTS nạp lại giọng trên từng câu.
     * Trả về `true` nếu giọng đang chọn là giọng cần mạng (`isNetworkConnectionRequired`).
     */
    private fun applyEngineConfig(
        engine: TextToSpeech,
        voiceId: String,
        speed: Double,
        pitch: Double,
        forceOfflineFallback: Boolean,
    ): Boolean {
        val targetVoice = voiceId.removePrefix("android:")
        if (voiceObjectsByName.isEmpty() && targetVoice.isNotBlank() && targetVoice != "default") {
            refreshVoicesInternal(engine)
        }
        val selectedVoice: Voice? = when {
            forceOfflineFallback -> preferredOfflineViVoice
            targetVoice.isNotBlank() && targetVoice != "default" -> voiceObjectsByName[targetVoice]
            else -> preferredOfflineViVoice
        }
        val desiredVoiceKey = if (selectedVoice != null) {
            "voice:${selectedVoice.name}"
        } else {
            "locale:vi-VN"
        }
        try {
            if (desiredVoiceKey != appliedVoiceKey) {
                if (selectedVoice != null) {
                    engine.voice = selectedVoice
                } else {
                    engine.language = Locale("vi", "VN")
                }
                appliedVoiceKey = desiredVoiceKey
            }
            val clampedSpeed = TtsUtil.clampSpeed(speed).toFloat()
            if (clampedSpeed != appliedSpeed) {
                engine.setSpeechRate(clampedSpeed)
                appliedSpeed = clampedSpeed
            }
            val clampedPitch = TtsUtil.clampPitch(pitch).toFloat()
            if (clampedPitch != appliedPitch) {
                engine.setPitch(clampedPitch)
                appliedPitch = clampedPitch
            }
        } catch (_: Exception) {
            resetAppliedConfig()
        }
        return selectedVoice?.let {
            runCatching { it.isNetworkConnectionRequired }.getOrDefault(false)
        } ?: false
    }

    private data class SynthAttempt(
        val bytes: ByteArray? = null,
        val errorCode: Int = TextToSpeech.SUCCESS,
        val timedOut: Boolean = false,
        val errorMessage: String? = null,
    )

    private suspend fun synthesizeOnce(
        engine: TextToSpeech,
        cleanText: String,
        voiceId: String,
        speed: Double,
        pitch: Double,
        forceOfflineFallback: Boolean,
    ): Pair<SynthAttempt, Boolean> {
        val isNetworkVoice = applyEngineConfig(engine, voiceId, speed, pitch, forceOfflineFallback)
        if (!ttsTmpDir.exists()) ttsTmpDir.mkdirs()
        val uid = "u${utteranceSeq.incrementAndGet()}"
        val outFile = File(ttsTmpDir, "tts_$uid.wav")
        val done = CompletableDeferred<Int>()
        pendingUtterances[uid] = done

        val timeoutMs = (12_000L + cleanText.length * 40L).coerceIn(MIN_SYNTH_TIMEOUT_MS, MAX_SYNTH_TIMEOUT_MS)

        return try {
            val res = engine.synthesizeToFile(cleanText, Bundle.EMPTY, outFile, uid)
            if (res != TextToSpeech.SUCCESS) {
                pendingUtterances.remove(uid)
                SynthAttempt(
                    errorCode = res,
                    errorMessage = "Android TTS từ chối tổng hợp (mã $res)",
                ) to isNetworkVoice
            } else {
                val resultCode = withTimeoutOrNull(timeoutMs) { done.await() }
                if (resultCode == null) {
                    pendingUtterances.remove(uid)
                    runCatching { engine.stop() }
                    SynthAttempt(
                        errorCode = TextToSpeech.ERROR_NETWORK_TIMEOUT,
                        timedOut = true,
                        errorMessage = "Android TTS quá thời gian chờ",
                    ) to isNetworkVoice
                } else if (resultCode == TextToSpeech.SUCCESS && outFile.exists() && outFile.length() > 44L) {
                    SynthAttempt(bytes = outFile.readBytes()) to isNetworkVoice
                } else {
                    SynthAttempt(
                        errorCode = if (resultCode == TextToSpeech.SUCCESS) TextToSpeech.ERROR else resultCode,
                        errorMessage = "Android TTS không tạo được tệp âm thanh (mã $resultCode)",
                    ) to isNetworkVoice
                }
            }
        } catch (cancelled: CancellationException) {
            pendingUtterances.remove(uid)
            runCatching { engine.stop() }
            throw cancelled
        } catch (e: Exception) {
            pendingUtterances.remove(uid)
            SynthAttempt(
                errorCode = TextToSpeech.ERROR,
                errorMessage = e.message ?: "Lỗi Android TTS",
            ) to isNetworkVoice
        } finally {
            pendingUtterances.remove(uid)
            runCatching { outFile.delete() }
        }
    }

    override suspend fun synthesize(text: String, voiceId: String, speed: Double, pitch: Double): ByteArray? = synthesisMutex.withLock {
        lastError = null
        var ok = withTimeoutOrNull(INIT_TIMEOUT_MS) { ready.await() } ?: false
        var engine = tts
        if (!ok || engine == null) {
            rebindEngine()
            ok = withTimeoutOrNull(REBIND_TIMEOUT_MS) { ready.await() } ?: false
            engine = tts
            if (!ok || engine == null) {
                lastError = "Android TTS chưa sẵn sàng hoặc thiết bị không có bộ đọc"
                return@withLock null
            }
        }
        val maxLen = runCatching { TextToSpeech.getMaxSpeechInputLength() }
            .getOrDefault(4_000)
            .coerceAtLeast(1_000)
        val clean = text.trim().let { if (it.length > maxLen) it.take(maxLen) else it }
        if (clean.isEmpty()) {
            lastError = "Đoạn văn bản rỗng"
            return@withLock null
        }

        val (first, wasNetworkVoice) = synthesizeOnce(
            engine = engine,
            cleanText = clean,
            voiceId = voiceId,
            speed = speed,
            pitch = pitch,
            forceOfflineFallback = false,
        )
        if (first.bytes != null) return@withLock first.bytes

        // Nếu giọng mạng bị lỗi hoặc quá hạn, fallback ngay sang giọng tiếng Việt ngoại tuyến để không bị đứng loading.
        val isNetworkFailure = wasNetworkVoice ||
            first.errorCode == TextToSpeech.ERROR_NETWORK ||
            first.errorCode == TextToSpeech.ERROR_NETWORK_TIMEOUT
        if (isNetworkFailure && preferredOfflineViVoice != null) {
            val (offlineAttempt, _) = synthesizeOnce(
                engine = engine,
                cleanText = clean,
                voiceId = voiceId,
                speed = speed,
                pitch = pitch,
                forceOfflineFallback = true,
            )
            if (offlineAttempt.bytes != null) return@withLock offlineAttempt.bytes
        }

        // Dịch vụ TTS hệ thống có thể vừa bị OEM/Android ngắt ở nền -> rebind 1 lần và thử lại ngay.
        rebindEngine()
        val reboundOk = withTimeoutOrNull(REBIND_TIMEOUT_MS) { ready.await() } ?: false
        val reboundEngine = tts
        if (!reboundOk || reboundEngine == null) {
            lastError = first.errorMessage ?: "Android TTS mất kết nối dịch vụ"
            return@withLock null
        }
        val (retry, _) = synthesizeOnce(
            engine = reboundEngine,
            cleanText = clean,
            voiceId = voiceId,
            speed = speed,
            pitch = pitch,
            forceOfflineFallback = isNetworkFailure && preferredOfflineViVoice != null,
        )
        if (retry.bytes != null) return@withLock retry.bytes

        lastError = retry.errorMessage ?: first.errorMessage ?: "Android TTS không tạo được tệp âm thanh"
        null
    }
}

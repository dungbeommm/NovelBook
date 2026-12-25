package com.novel.book.app.engine.speech

import android.content.Context
import android.os.Build
import dalvik.system.DexClassLoader
import dalvik.system.InMemoryDexClassLoader
import com.android.dx.DexMaker
import com.android.dx.Local
import com.android.dx.TypeId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import com.novel.book.tts.Korva
import com.novel.book.tts.Piper
import com.novel.book.tts.PiperOnnx
import com.novel.book.tts.Supertonic
import com.novel.book.tts.ViFast
import com.novel.book.tts.VieNeu
import com.novel.book.tts.VieNeuNano
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import java.util.WeakHashMap
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class NovelBookModel(
    val id: String,
    val name: String,
    val language: String,
    val sizeBytes: Long,
    val description: String,
    val checksum: String,
    val downloadUrl: String,
    val speakerCount: Int,
    val gender: String,
    val modelType: String,
    val format: String,
    val sampleRate: Int,
    val previewUrl: String? = null,
    val catalogSpeakerNames: List<String> = emptyList(),
    val mahoaMethod: String = "",
    val mahoaPadBits: Int = 0,
    val encodedSizeBytes: Long = 0L,
)

data class NovelBookModelRow(
    val model: NovelBookModel,
    val installed: Boolean,
    val voiceCount: Int,
    val progress: Float? = null,
)

data class NovelBookTtsUiState(
    val models: List<NovelBookModelRow> = emptyList(),
    val loadingCatalog: Boolean = true,
    val runtimeReady: Boolean = false,
    val message: String? = null,
)

/** Downloads NovelBook's public model catalog and runs the speech engines packaged with NovelBook. */
object NovelBookTtsRuntime {
    private const val CATALOG_URL = "https://huggingface.co/buckets/uri410/NovelBook_Cloud/resolve/tts/catalog/vbook-models.json"
    private const val COMMON_DATA_URL = "https://huggingface.co/buckets/uri410/NovelBook_Cloud/resolve/runtime/voice/runtime/common/data.zip"
    private const val DATA_VERSION = 3
    private val reMultiSpace = Regex("\\s+")
    private val reValidModelId = Regex("[a-zA-Z0-9_-]{1,80}")
    private val reSha256Hex = Regex("[a-fA-F0-9]{64}")
    private val commonDataFiles = listOf("en-word_id.bin", "vi-word_id.bin", "sea_g2p.bin", "non-vietnamese-words.csv")
    private const val SILENCE_PAUSE_MS = 150
    private const val NATIVE_CALL_DRAIN_TIMEOUT_MS = 15_000L
    private const val RUNTIME_ASSET = "voice-runtime/novelbook-1.3.1"
    private const val MODEL_CATALOG_ASSET = "reader_catalog/novelbook-models.json"


    private val engines = listOf(
        Piper.ENGINE, PiperOnnx.ENGINE, ViFast.ENGINE, VieNeu.ENGINE, VieNeuNano.ENGINE, Supertonic.ENGINE, Korva.ENGINE,
    ).associateBy { it.id() }
    private val requiredNativeLibraries = engines.values.flatMap { it.libraries() }.toSet()
    private val mutableState = MutableStateFlow(NovelBookTtsUiState())
    val state: StateFlow<NovelBookTtsUiState> = mutableState.asStateFlow()
    private val engineLock = kotlinx.coroutines.sync.Mutex()
    private val runtimeInitLock = Any()
    private val bridgeIds = AtomicInteger()
    private val bridgeClasses = WeakHashMap<ClassLoader, Class<*>>()
    @Volatile private var appContext: Context? = null
    @Volatile private var runtimeHandle: RuntimeHandle? = null
    @Volatile private var activeNativeCall: CompletableDeferred<Unit>? = null
    private val downloadHttp by lazy {
        TtsUtil.http.newBuilder()
            .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Volatile private var cachedBundledLibraries: Set<String>? = null

    private fun resolveBundledLibraries(context: Context): Set<String> {
        cachedBundledLibraries?.takeIf { it.isNotEmpty() }?.let { return it }
        val info = context.applicationInfo
        val found = LinkedHashSet<String>()
        val nativeDir = info.nativeLibraryDir?.let(::File)
        if (nativeDir != null && nativeDir.isDirectory) {
            requiredNativeLibraries.filterTo(found) { File(nativeDir, it).isFile }
        }
        if (!found.containsAll(requiredNativeLibraries)) {
            listOfNotNull(info.sourceDir, *info.splitSourceDirs.orEmpty()).forEach { apk ->
                runCatching {
                    ZipFile(apk).use { zip ->
                        requiredNativeLibraries.filterTo(found) { zip.getEntry("lib/arm64-v8a/$it") != null }
                    }
                }
            }
        }
        if (found.isNotEmpty()) cachedBundledLibraries = found
        return found
    }

    private var activeEngine: LoadedEngine? = null

    private data class RuntimeHandle(val loader: DexClassLoader, val profile: DexProfile)
    private data class LoadedEngine(
        val modelId: String,
        val runtime: RuntimeHandle,
        val instance: Any,
        val modelRate: Int,
        val language: String,
        val synthesizeMethod: java.lang.reflect.Method,
        val sampleRateMethod: java.lang.reflect.Method?,
        val releaseMethod: java.lang.reflect.Method?,
    )

    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (mutableState.value.models.isEmpty()) {
            runCatching { context.assets.open(MODEL_CATALOG_ASSET).bufferedReader().use { it.readText() } }
                .getOrNull()?.let { publishCatalog(parseCatalog(it), loading = true) }
        }
        refreshInstalledRows()
    }

    suspend fun loadCatalog(context: Context) {
        initialize(context)
        val bundled = runCatching {
            context.assets.open(MODEL_CATALOG_ASSET).bufferedReader().use { it.readText() }
        }.getOrNull()
        if (bundled != null) publishCatalog(parseCatalog(bundled), loading = true)
        mutableState.value = mutableState.value.copy(loadingCatalog = true)
        val latest = runCatching {
            withContext(Dispatchers.IO) {
                val request = Request.Builder().url(CATALOG_URL).build()
                TtsUtil.http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("Không tải được danh mục giọng đọc NovelBook (${response.code})")
                    response.body?.string() ?: error("Danh mục giọng đọc NovelBook rỗng")
                }
            }
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
        val mahoaTtsIndex = runCatching {
            withContext(Dispatchers.IO) {
                val req = Request.Builder()
                    .url(com.novel.book.app.engine.extensions.NovelBookMahoaCodec.TTS_CATALOG_URL)
                    .build()
                TtsUtil.http.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyMap<String, MahoaTtsEntry>()
                    parseMahoaTtsIndex(response.body?.string().orEmpty())
                }
            }
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrDefault(emptyMap())

        val baseModels = if (latest != null) {
            val local = bundled?.let(::parseCatalog).orEmpty()
            val verified = local.associateBy { it.id }
            val published = local + parseCatalog(latest).map { model ->
                val known = verified[model.id]
                if (known?.checksum == model.checksum && model.catalogSpeakerNames.isEmpty()) {
                    model.copy(catalogSpeakerNames = known.catalogSpeakerNames)
                } else model
            }
            published.associateBy { it.id }.values.toList()
        } else {
            bundled?.let(::parseCatalog).orEmpty()
        }

        if (baseModels.isNotEmpty()) {
            val overlaid = baseModels.map { model ->
                val fileName = model.downloadUrl.substringAfterLast('/').substringBefore('?').lowercase(Locale.ROOT)
                val matched = mahoaTtsIndex[fileName]
                if (matched != null) {
                    model.copy(
                        downloadUrl = matched.downloadLink,
                        checksum = matched.sha256.ifBlank { model.checksum },
                        sizeBytes = if (matched.originalSize > 0L) matched.originalSize else model.sizeBytes,
                        mahoaMethod = matched.method,
                        mahoaPadBits = matched.padBits,
                        encodedSizeBytes = matched.encodedSize,
                    )
                } else {
                    model
                }
            }
            publishCatalog(overlaid, loading = false)
        } else {
            mutableState.value = mutableState.value.copy(loadingCatalog = false)
        }
    }

    suspend fun installModel(id: String) = withContext(Dispatchers.IO) {
        val context = appContext ?: error("TTS chưa khởi tạo")
        val row = mutableState.value.models.firstOrNull { it.model.id == id } ?: error("Không tìm thấy model $id")
        val model = row.model
        updateModelRow(id) { it.copy(progress = 0f) }
        val stage = File(context.cacheDir, "novelbook-model-$id-${System.nanoTime()}")
        stage.mkdirs()
        val archive = File(stage, "model.zip.part")
        try {
            val isMahoa = model.mahoaMethod.equals("bytes", ignoreCase = true) ||
                model.downloadUrl.substringBefore('?').endsWith(".mahoa.txt", ignoreCase = true)
            val request = Request.Builder().url(model.downloadUrl).header("Accept", "*/*").build()
            downloadHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Tải ${model.name} thất bại (${response.code})")
                val body = response.body ?: error("Gói ${model.name} rỗng")
                val expectedLength = body.contentLength().takeIf { it > 0L } ?: model.encodedSizeBytes
                if (isMahoa) {
                    val maxDecodedBytes = (model.sizeBytes + 16L * 1024 * 1024).coerceAtMost(512L * 1024 * 1024)
                    body.byteStream().use { input ->
                        FileOutputStream(archive).use { output ->
                            com.novel.book.app.engine.extensions.NovelBookMahoaCodec.decodeBytesStream(
                                input = input,
                                output = output,
                                padBits = model.mahoaPadBits,
                                expectedSha256 = model.checksum,
                                maxDecodedBytes = maxDecodedBytes,
                                onEncodedBytesRead = { readBytes ->
                                    val progress = if (expectedLength > 0L) {
                                        (readBytes.toFloat() / expectedLength).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    updateModelRow(id) { it.copy(progress = progress) }
                                },
                            )
                        }
                    }
                } else {
                    body.byteStream().use { input -> FileOutputStream(archive).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            downloaded += read
                            val maxDownloadBytes = (model.sizeBytes + 16L * 1024 * 1024).coerceAtMost(512L * 1024 * 1024)
                            check(downloaded <= maxDownloadBytes) { "Gói ${model.name} vượt kích thước trong danh mục" }
                            output.write(buffer, 0, read)
                            val progress = if (expectedLength > 0L) downloaded.toFloat() / expectedLength else -1f
                            updateModelRow(id) { it.copy(progress = progress.coerceAtLeast(0f)) }
                        }
                    } }
                    val actualHash = sha256(archive)
                    if (!actualHash.equals(model.checksum, ignoreCase = true)) error("Checksum của ${model.name} không khớp")
                }
            }
            val outputRoot = File(stage, "model").apply { mkdirs() }
            val engine = engines.getValue(model.modelType)
            unzipSafely(archive, outputRoot, (model.sizeBytes * 4).coerceAtMost(1024L * 1024 * 1024))
            check(engine.hasModelFiles(outputRoot)) { "Gói ${model.name} thiếu file model ${engine.format()}" }
            val configType = JSONObject(File(outputRoot, "config.json").readText()).optString("model_type")
            if (engine.format() == "mnn") {
                check(configType == engine.id()) { "Cấu hình ${model.name} không khớp engine ${engine.name()}" }
            }
            engineLock.lock()
            try {
                val target = modelDirectory(context, id)
                if (activeEngine?.modelId == id) {
                    releaseEngine(activeEngine)
                    activeEngine = null
                }
                PiperOnnxEngine.release(id)
                target.parentFile?.mkdirs()
                val backup = File(stage, "previous-model")
                if (target.exists() && !target.renameTo(backup)) error("Không thể thay thế model ${model.name}")
                if (!outputRoot.renameTo(target)) {
                    if (backup.exists() && !backup.renameTo(target)) backup.copyRecursively(target, overwrite = true)
                    error("Không thể lưu model ${model.name}")
                }
            } finally {
                engineLock.unlock()
            }
            updateModelRow(id) { it.copy(progress = null) }
            refreshInstalledRows()
            mutableState.value = mutableState.value.copy(message = "Đã cài ${model.name}")
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            updateModelRow(id) { it.copy(progress = null) }
            mutableState.value = mutableState.value.copy(message = null)
            throw cancelled
        } catch (error: Throwable) {
            updateModelRow(id) { it.copy(progress = null) }
            mutableState.value = mutableState.value.copy(message = error.message ?: "Không tải được ${model.name}")
            throw error
        } finally {
            archive.delete()
            stage.deleteRecursively()
        }
    }

    suspend fun removeModel(id: String) = withContext(Dispatchers.IO) {
        val context = appContext ?: return@withContext
        engineLock.lock()
        try {
            if (activeEngine?.modelId == id) {
                releaseEngine(activeEngine)
                activeEngine = null
            }
            PiperOnnxEngine.release(id)
            modelDirectory(context, id).deleteRecursively()
        } finally {
            engineLock.unlock()
        }
        refreshInstalledRows()
        mutableState.value = mutableState.value.copy(message = "Đã xóa model")
    }

    fun voices(): List<JsonObject> {
        val context = appContext ?: return emptyList()
        val rows = mutableState.value.models.filter { it.installed }
        return rows.flatMap { row ->
            val model = row.model
            val names = speakerNames(modelDirectory(context, model.id), model.speakerCount)
            names.mapIndexed { index, speaker ->
                buildJsonObject {
                    put("voice_id", "novelbook:${model.id}:$index")
                    put("name", if (names.size == 1) model.name else "${model.name} · $speaker")
                    put("gender", model.gender.uppercase(Locale.ROOT))
                    put("tier", model.description)
                    put("language", model.language)
                    put("provider", engineLabel(model.modelType))
                    put("engine_key", model.modelType)
                    put("icon", "")
                    put("needs_api_key", false)
                }
            }
        }
    }

    private fun hasInstalledModelFiles(context: Context, model: NovelBookModel): Boolean {
        val dir = modelDirectory(context, model.id)
        return engines[model.modelType]?.hasModelFiles(dir) == true
    }

    fun engineTypeForModel(id: String): String? {
        mutableState.value.models.firstOrNull { it.model.id == id }?.model?.modelType?.let { return it }
        val context = appContext ?: return null
        val configFile = File(modelDirectory(context, id), "config.json")
        if (!configFile.isFile) return null
        return runCatching { JSONObject(configFile.readText()).optString("model_type").takeIf { it.isNotBlank() } }.getOrNull()
    }

    fun isModelInstalled(context: Context, id: String): Boolean {
        val dir = modelDirectory(context, id)
        val model = mutableState.value.models.firstOrNull { it.model.id == id }?.model
        if (model != null) return engines[model.modelType]?.hasModelFiles(dir) == true
        val configFile = File(dir, "config.json")
        if (!configFile.isFile) return false
        val configType = runCatching { JSONObject(configFile.readText()).optString("model_type") }.getOrNull()
        val module = configType?.lowercase(Locale.ROOT)?.let { engines[it] }
        return module?.hasModelFiles(dir) ?: true
    }

    fun isConfigured(): Boolean = mutableState.value.runtimeReady && mutableState.value.models.any { it.installed }

    fun verifyRuntimeHealth(context: Context): Result<String> = runCatching {
        check("arm64-v8a" in Build.SUPPORTED_ABIS) { "Thiết bị không hỗ trợ ARM64 (arm64-v8a)" }
        val bundledLibs = resolveBundledLibraries(context)
        val missingLibs = requiredNativeLibraries - bundledLibs
        check(missingLibs.isEmpty()) { "Thiếu thư viện native: ${missingLibs.joinToString()}" }
        val assets = context.assets.list(RUNTIME_ASSET)?.toSet().orEmpty()
        val missingDex = (1..4).map { "engine-$it.jar" }.filterNot { it in assets }
        check(missingDex.isEmpty()) { "Thiếu gói runtime: ${missingDex.joinToString()}" }
        val handle = getRuntime(context)
        "Profile ${handle.profile.label} · ${bundledLibs.size} lib .so"
    }

    private fun isRuntimeReady(context: Context): Boolean =
        "arm64-v8a" in Build.SUPPORTED_ABIS && hasBundledRuntime(context)

    private fun hasBundledRuntime(context: Context): Boolean {
        if (!resolveBundledLibraries(context).containsAll(requiredNativeLibraries)) return false
        val assets = runCatching { context.assets.list(RUNTIME_ASSET)?.toSet().orEmpty() }.getOrDefault(emptySet())
        return (1..4).all { "engine-$it.jar" in assets }
    }

    suspend fun synthesize(text: String, voiceId: String, speed: Double): ByteArray = withContext(Dispatchers.IO) {
        val context = appContext ?: error("TTS chưa khởi tạo")
        // Piper ONNX voices run in-app through sherpa-onnx and must not go
        // through the dex runtime (its engine enum has no piper_onnx).
        val requestedModelId = voiceId.substringBefore(':')
        val requestedModel = mutableState.value.models
            .firstOrNull { it.model.id == requestedModelId && it.installed }?.model
        val piperOnnxModel = requestedModel?.takeIf { it.modelType == PiperOnnx.ENGINE.id() }
        if (piperOnnxModel != null) {
            if (text.codePoints().noneMatch { Character.isLetterOrDigit(it) }) {
                return@withContext pcmToWav(
                    ShortArray(PiperOnnxEngine.SAMPLE_RATE * SILENCE_PAUSE_MS / 1000),
                    PiperOnnxEngine.SAMPLE_RATE,
                )
            }
            engineLock.lock()
            try {
                val pcm = PiperOnnxEngine.synthesize(
                    modelDirectory(context, piperOnnxModel.id), piperOnnxModel.id, text, speed,
                )
                return@withContext pcmToWav(pcm, PiperOnnxEngine.SAMPLE_RATE)
            } finally {
                engineLock.unlock()
            }
        }
        if (!mutableState.value.runtimeReady) {
            check("arm64-v8a" in Build.SUPPORTED_ABIS) { "Thiết bị không hỗ trợ runtime giọng đọc ARM64" }
            runCatching { getRuntime(context) }
                .onFailure { error("Không tải được runtime giọng đọc: ${it.message ?: "lỗi không xác định"}") }
            mutableState.value = mutableState.value.copy(runtimeReady = true)
        }
        val modelId = voiceId.substringBefore(':')
        val speaker = voiceId.substringAfter(':', "0").toIntOrNull() ?: 0
        val model = mutableState.value.models.firstOrNull { it.model.id == modelId && it.installed }?.model
            ?: error("Model giọng đọc NovelBook chưa được tải")
        val module = engines.getValue(model.modelType)
        if (text.codePoints().noneMatch { Character.isLetterOrDigit(it) }) {
            val sampleRate = module.sampleRate()
            return@withContext pcmToWav(ShortArray(sampleRate * SILENCE_PAUSE_MS / 1000), sampleRate)
        }
        engineLock.lock()
        try {
            if (module.usesCommonData()) ensureCommonData(context)
            val engine = ensureEngine(context, model)
            val loader = engine.runtime.loader
            val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")
            val method = engine.synthesizeMethod
            val language = engine.language
            val synthArgs = NovelBookDexProfileResolver.buildSynthesizeArgs(method, text, speaker, speed, language)
            val generated = invokeSuspend(engine.runtime, continuationClass, method, engine.instance, synthArgs)
            currentCoroutineContext().ensureActive()
            var pcm = generated as? ShortArray
            if (pcm == null || pcm.isEmpty()) {
                val normalized = normalizeTextForFallback(text)
                if (normalized.isNotEmpty() && normalized != text && normalized.codePoints().anyMatch { Character.isLetterOrDigit(it) }) {
                    val retryArgs = NovelBookDexProfileResolver.buildSynthesizeArgs(method, normalized, speaker, speed, language)
                    val retried = invokeSuspend(engine.runtime, continuationClass, method, engine.instance, retryArgs)
                    currentCoroutineContext().ensureActive()
                    pcm = retried as? ShortArray
                }
            }
            if (pcm == null || pcm.isEmpty()) {
                val detail = nativeLastError(loader, model.modelType)
                val message = "${module.name()} · ${model.name}: không tạo được âm thanh cho đoạn này"
                error(detail?.let { "$message ($it)" } ?: message)
            }
            val sampleRate = runCatching { engine.sampleRateMethod?.invoke(engine.instance) as? Int }.getOrNull() ?: engine.modelRate
            pcmToWav(pcm, sampleRate)
        } finally {
            withContext(NonCancellable) {
                activeNativeCall?.let { pending ->
                    withTimeoutOrNull(NATIVE_CALL_DRAIN_TIMEOUT_MS) { pending.await() }
                }
            }
            engineLock.unlock()
        }
    }

    private fun normalizeTextForFallback(text: String): String {
        val cleaned = buildString(text.length) {
            text.codePoints().forEach { cp ->
                when {
                    Character.isLetterOrDigit(cp) -> appendCodePoint(cp)
                    Character.isWhitespace(cp) -> append(' ')
                    cp == '.'.code || cp == ','.code || cp == '!'.code || cp == '?'.code ||
                        cp == ';'.code || cp == ':'.code || cp == '-'.code ||
                        cp == '\''.code || cp == '"'.code || cp == '('.code || cp == ')'.code ->
                        appendCodePoint(cp)
                    else -> append(' ')
                }
            }
        }
        return cleaned.replace(reMultiSpace, " ").trim()
    }

    private suspend fun ensureEngine(context: Context, model: NovelBookModel): LoadedEngine {
        val runtime = getRuntime(context)
        val profile = runtime.profile
        activeEngine?.takeIf { it.modelId == model.id && it.runtime === runtime }?.let { return it }
        activeEngine?.let { releaseEngine(it) }
        activeEngine = null
        val module = engines.getValue(model.modelType)
        val modelDir = modelDirectory(context, model.id)
        check(module.hasModelFiles(modelDir)) { "Tải lại ${model.name}: thiếu file model ${module.format()}" }
        val config = JSONObject(File(modelDir, "config.json").readText())
        val sampleRateHint = config.optJSONObject("audio")?.optInt("sample_rate", model.sampleRate)
            ?: config.optInt("sample_rate", model.sampleRate)
        val languageList = config.optJSONArray("languages")
        val languages = if (languageList != null) {
            (0 until languageList.length()).map { languageList.getString(it) }
        } else {
            listOf(model.language)
        }
        val language = if (model.language == "mul") {
            if ("vi" in languages) "vi" else languages.firstOrNull() ?: "en"
        } else {
            model.language.substringBefore('-').ifBlank { "vi" }
        }
        val speakers = speakerNames(modelDir, model.speakerCount)
        val speakerMap = speakers.mapIndexed { index, name -> index to name }.toMap()
        val genderEnum = runtime.loader.loadClass(profile.genderEnum)
        val gender = genderEnum.getMethod("valueOf", String::class.java).invoke(null, when (model.gender.lowercase(Locale.ROOT)) {
            "male" -> "MALE"
            "female" -> "FEMALE"
            else -> "MULTI"
        })
        val engineType = module.runtimeType(runtime.loader, profile.engineEnum)
        val metadataClass = runtime.loader.loadClass(profile.metadataClass)
        val metadata = metadataClass
            .getConstructor(String::class.java, String::class.java, String::class.java, Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType, Map::class.java, genderEnum, Long::class.javaPrimitiveType,
                engineType.declaringJavaClass, String::class.java, List::class.java)
            .newInstance(model.id, model.name, model.language, sampleRateHint,
                model.speakerCount, speakerMap, gender, model.sizeBytes, engineType, model.format, languages)
        val path = NovelBookDexProfileResolver.invokePathFactory(runtime.loader, profile, modelDir.absolutePath, false)
        val instance = runCatching {
            NovelBookDexProfileResolver.invokeEngineFactory(
                loader = runtime.loader,
                profile = profile,
                engineType = engineType,
                appContext = context,
            )
        }.getOrNull() ?: module.createEngine(
            runtime.loader,
            engineType,
            profile.engineFactoryClass,
            profile.engineFactoryMethod,
        ) ?: error("NovelBook không tạo được engine ${module.name()}")
        val engineClass = instance.javaClass
        val continuationClass = runtime.loader.loadClass("kotlin.coroutines.Continuation")
        val loadMethod = NovelBookDexProfileResolver.findLoadMethod(
            engineClass,
            metadataClass,
            path.javaClass,
            continuationClass,
        ) ?: error("Không tìm thấy hàm nạp model giọng đọc NovelBook")
        val synthesizeMethod = NovelBookDexProfileResolver.findSynthesizeMethod(engineClass, continuationClass)
            ?: error("Không tìm thấy bộ tổng hợp giọng đọc NovelBook")
        val sampleRateMethod = NovelBookDexProfileResolver.findSampleRateMethod(engineClass)
        val releaseMethod = NovelBookDexProfileResolver.findReleaseMethod(engineClass)
        try {
            val loadArgs = NovelBookDexProfileResolver.buildLoadArgs(loadMethod, metadata, path, context)
            val loaded = invokeSuspend(runtime, continuationClass, loadMethod, instance, loadArgs)
            if (loaded != true) {
                val nativeError = nativeLastError(runtime.loader, model.modelType)
                val message = "${module.name()}: không mở được gói ${model.name}"
                error(nativeError?.takeIf { it.isNotBlank() }?.let { "$message ($it)" } ?: message)
            }
            val sampleRate = runCatching { sampleRateMethod?.invoke(instance) as? Int }.getOrNull()
                ?: sampleRateHint
            return LoadedEngine(
                modelId = model.id,
                runtime = runtime,
                instance = instance,
                modelRate = sampleRate,
                language = language,
                synthesizeMethod = synthesizeMethod,
                sampleRateMethod = sampleRateMethod,
                releaseMethod = releaseMethod,
            ).also { activeEngine = it }
        } catch (error: Throwable) {
            withContext(NonCancellable) {
                activeNativeCall?.let { pending ->
                    withTimeoutOrNull(NATIVE_CALL_DRAIN_TIMEOUT_MS) { pending.await() }
                }
                runCatching { releaseMethod?.invoke(instance) }
            }
            throw error
        }
    }

    private fun nativeLastError(loader: ClassLoader, modelType: String): String? {
        val classNames = when (modelType) {
            "piper" -> listOf("com.reader.piper.PiperTtsNative", "com.vbook.piper.PiperTtsNative")
            "vieneu_nano" -> listOf(
                "com.reader.vieneunano.VieNeuNanoNative",
                "com.reader.vieneu_nano.VieNeuNanoNative",
                "com.reader.vieneu.VieNeuNanoNative",
            )
            "vifast" -> listOf("com.reader.vifast.ViFastTtsNative")
            "vieneu" -> listOf("com.reader.vieneu.VieNeuTtsNative")
            "supertonic" -> listOf("com.reader.supertonic.SupertonicTtsNative")
            "korva" -> listOf("com.reader.korva.KorvaTtsNative")
            else -> return null
        }
        for (className in classNames) {
            val detail = runCatching {
                val wrapper = loader.loadClass(className)
                val method = wrapper.methods.firstOrNull { it.name == "lastError" && it.parameterTypes.isEmpty() }
                    ?: return@runCatching null
                val target = if (Modifier.isStatic(method.modifiers)) {
                    null
                } else {
                    wrapper.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
                }
                (method.invoke(target) as? String)?.trim()?.takeIf { it.isNotEmpty() }
            }.getOrNull()
            if (detail != null) return detail
        }
        return null
    }

    private suspend fun invokeSuspend(
        runtime: RuntimeHandle,
        continuationClass: Class<*>,
        method: java.lang.reflect.Method,
        target: Any,
        args: Array<Any?>,
    ): Any? {
        val profile = runtime.profile
        val callDone = CompletableDeferred<Unit>()
        activeNativeCall = callDone
        try {
            return suspendCancellableCoroutine { completion ->
                try {
                    val coroutineContext = NovelBookDexProfileResolver.resolveEmptyCoroutineContext(runtime.loader, profile)
                    val continuation = Proxy.newProxyInstance(runtime.loader, arrayOf(continuationClass)) { proxy, called, values ->
                        when (called.name) {
                            "getContext" -> coroutineContext
                            "resumeWith" -> {
                                try {
                                    if (completion.isActive) {
                                        val result = values?.firstOrNull()
                                        val failure = unwrapFailure(result, profile)
                                        if (failure != null) completion.resumeWithException(failure) else completion.resume(result)
                                    }
                                } finally {
                                    callDone.complete(Unit)
                                }
                                null
                            }
                            "toString" -> "NovelBook continuation"
                            "hashCode" -> System.identityHashCode(proxy)
                            "equals" -> (proxy === values?.firstOrNull())
                            else -> null
                        }
                    }
                    val bridgeClass = generateContinuationClass(runtime.loader, profile)
                    val bridge = bridgeClass.getConstructor(continuationClass).newInstance(continuation)
                    val callArgs = args.copyOf()
                    callArgs[callArgs.lastIndex] = bridge
                    val immediate = method.invoke(target, *callArgs)
                    val suspended = NovelBookDexProfileResolver.resolveCoroutineSuspended(runtime.loader, profile)
                    val isSuspended = immediate === suspended ||
                        (immediate is Enum<*> && immediate.name == "COROUTINE_SUSPENDED")
                    if (!isSuspended) {
                        callDone.complete(Unit)
                        if (completion.isActive) completion.resume(immediate)
                    }
                } catch (error: Throwable) {
                    callDone.complete(Unit)
                    val actual = if (error is InvocationTargetException) (error.targetException ?: error) else error
                    if (actual is kotlinx.coroutines.CancellationException) throw actual
                    if (completion.isActive) completion.resumeWithException(actual)
                }
            }
        } finally {
            withContext(NonCancellable) {
                withTimeoutOrNull(NATIVE_CALL_DRAIN_TIMEOUT_MS) { callDone.await() }
                if (activeNativeCall === callDone) activeNativeCall = null
            }
        }
    }

    private fun generateContinuationClass(loader: ClassLoader, profile: DexProfile): Class<*> {
        synchronized(bridgeClasses) {
            bridgeClasses[loader]?.let { return it }
            val id = bridgeIds.incrementAndGet()
            val className = "NovelBookContinuation$id"
            val descriptor = "L$className;"
            val bridgeType = TypeId.get<Any>(descriptor)
            val superType = TypeId.get<Any>(profile.baseContinuation)
            val callbackType = TypeId.get<Any>("Lkotlin/coroutines/Continuation;")
            val objectType = TypeId.OBJECT
            val maker = DexMaker()
            maker.declare(bridgeType, "NovelBook runtime bridge", Modifier.PUBLIC, superType)
            val constructor = bridgeType.getConstructor(callbackType)
            val constructorCode = maker.declare(constructor, Modifier.PUBLIC)
            val self = constructorCode.getThis(bridgeType)
            val callback: Local<Any> = constructorCode.getParameter(0, callbackType)
            constructorCode.invokeDirect(superType.getConstructor(callbackType), null, self, callback)
            constructorCode.returnVoid()
            val invoke = bridgeType.getMethod(objectType, "invokeSuspend", objectType)
            val invokeCode = maker.declare(invoke, Modifier.PUBLIC)
            invokeCode.returnValue(invokeCode.getParameter(0, objectType))
            val dexBytes = maker.generate()
            val generatedLoader = InMemoryDexClassLoader(ByteBuffer.wrap(dexBytes), loader)
            return generatedLoader.loadClass(className).also { bridgeClasses[loader] = it }
        }
    }

    private fun getRuntime(context: Context): RuntimeHandle {
        runtimeHandle?.let { return it }
        synchronized(runtimeInitLock) {
            runtimeHandle?.let { return it }
            check(hasBundledRuntime(context)) { "Bản cài đặt thiếu runtime giọng đọc tích hợp (ARM64)" }
            val runtimeCache = File(context.codeCacheDir, RUNTIME_ASSET).apply { mkdirs() }
            val apkStamp = runCatching {
                val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
                val version = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkg.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    pkg.versionCode.toLong()
                }
                "$version:${pkg.lastUpdateTime}"
            }.getOrNull()
            val stampFile = File(runtimeCache, ".apk-stamp")
            val fastReuse = apkStamp != null &&
                stampFile.isFile &&
                runCatching { stampFile.readText().trim() == apkStamp }.getOrDefault(false) &&
                (1..4).all { index ->
                    val cached = File(runtimeCache, "engine-$index.jar")
                    val hash = File(runtimeCache, "engine-$index.jar.sha256")
                    cached.isFile && cached.length() > 0L && hash.isFile && hash.length() >= 64L
                }
            val dexArchives = if (fastReuse) {
                (1..4).map { index ->
                    File(runtimeCache, "engine-$index.jar").also { destination ->
                        destination.setReadable(true, true)
                        check(destination.setReadOnly()) { "Không thể khóa mã giọng đọc" }
                    }
                }
            } else {
                (1..4).map { index ->
                    val name = "engine-$index.jar"
                    val assetPath = "$RUNTIME_ASSET/$name"
                    val destination = File(runtimeCache, name)
                    val hashFile = File(runtimeCache, "$name.sha256")
                    val expectedHash = context.assets.open(assetPath).use(::sha256Stream)
                    val cachedHash = runCatching { hashFile.takeIf { it.isFile }?.readText()?.trim() }.getOrNull()
                    val valid = destination.isFile &&
                        destination.length() > 0L &&
                        expectedHash.equals(cachedHash, ignoreCase = true) &&
                        sha256(destination).equals(expectedHash, ignoreCase = true)
                    if (!valid) {
                        val temporary = File.createTempFile("engine-", ".jar", runtimeCache)
                        try {
                            FileOutputStream(temporary).use { output ->
                                context.assets.open(assetPath).use { input -> input.copyTo(output) }
                            }
                            check(sha256(temporary).equals(expectedHash, ignoreCase = true)) {
                                "Mã giọng đọc $name bị hỏng khi giải nén"
                            }
                            temporary.setReadable(true, true)
                            check(temporary.setReadOnly()) { "Không thể khóa mã giọng đọc" }
                            if (destination.exists()) {
                                destination.setWritable(true)
                                destination.delete()
                            }
                            check(temporary.renameTo(destination)) { "Không thể chuẩn bị mã giọng đọc" }
                            if (hashFile.exists()) hashFile.setWritable(true)
                            hashFile.writeText(expectedHash)
                        } finally {
                            if (temporary.exists()) temporary.delete()
                        }
                    }
                    destination.setReadable(true, true)
                    check(destination.setReadOnly()) { "Không thể khóa mã giọng đọc" }
                    destination
                }.also {
                    if (apkStamp != null) {
                        runCatching {
                            if (stampFile.exists()) stampFile.setWritable(true)
                            stampFile.writeText(apkStamp)
                        }
                    }
                }
            }
            val info = context.applicationInfo
            val apkLibraryPaths = listOfNotNull(info.sourceDir, *info.splitSourceDirs.orEmpty())
                .map { "$it!/lib/arm64-v8a" }
            val librarySearchPaths = buildList {
                info.nativeLibraryDir?.takeIf { it.isNotBlank() }?.let(::add)
                addAll(apkLibraryPaths)
            }
            val loader = NovelBookDexClassLoader(
                dexArchives.joinToString(File.pathSeparator) { it.absolutePath },
                runtimeCache.absolutePath,
                librarySearchPaths.joinToString(File.pathSeparator),
                context.classLoader,
            )
            val profile = NovelBookDexProfileResolver.resolve(loader, dexArchives)
            val appContext = context.applicationContext
            NovelBookDexProfileResolver.injectAppContext(loader, profile, appContext)
            return RuntimeHandle(loader, profile).also { runtimeHandle = it }
        }
    }

    private class NovelBookDexClassLoader(dexPath: String, optimizedDirectory: String, librarySearchPath: String, parent: ClassLoader) :
        DexClassLoader(dexPath, optimizedDirectory, librarySearchPath, parent) {
        private fun shouldLoadChildFirst(name: String): Boolean =
            '.' !in name ||
                name.startsWith("kotlin.coroutines.") ||
                name == "kotlin.Result\$Failure" ||
                name.startsWith("com.reader.") ||
                name.startsWith("com.vbook.") ||
                name == "org.jetbrains.compose.resources.AndroidContextProvider"

        override fun loadClass(name: String, resolve: Boolean): Class<*> {
            if (shouldLoadChildFirst(name)) {
                synchronized(this) {
                    findLoadedClass(name)?.let { return it }
                    val embeddedClass = try {
                        findClass(name)
                    } catch (_: ClassNotFoundException) {
                        null
                    }
                    embeddedClass?.let { loaded ->
                        if (resolve) resolveClass(loaded)
                        return loaded
                    }
                }
            }
            return super.loadClass(name, resolve)
        }
    }

    private fun ensureCommonData(context: Context) {
        val dataDirectory = File(context.filesDir, "tts/data")
        val marker = File(dataDirectory, ".novelbook-data-version")
        if (marker.isFile && marker.readText().trim() == DATA_VERSION.toString() && hasCommonData(dataDirectory)) return
        val archive = File(context.cacheDir, "novelbook-tts-data.zip")
        val stage = File(context.cacheDir, "novelbook-tts-data-${System.nanoTime()}").apply { mkdirs() }
        try {
            downloadHttp.newCall(Request.Builder().url(COMMON_DATA_URL).header("Accept", "*/*").build()).execute().use { response ->
                if (!response.isSuccessful) error("Không tải được dữ liệu dùng chung giọng đọc NovelBook (${response.code})")
                response.body?.byteStream()?.use { input -> FileOutputStream(archive).use { input.copyTo(it) } }
                    ?: error("Dữ liệu dùng chung giọng đọc NovelBook rỗng")
            }
            unzipSafely(archive, stage, 100L * 1024 * 1024)
            if (!hasCommonData(stage)) {
                error("Gói dữ liệu dùng chung giọng đọc NovelBook không hợp lệ")
            }
            if (dataDirectory.exists()) dataDirectory.deleteRecursively()
            dataDirectory.mkdirs()
            stage.listFiles()?.forEach { source ->
                if (!source.renameTo(File(dataDirectory, source.name))) source.copyRecursively(File(dataDirectory, source.name), overwrite = true)
            }
            marker.writeText(DATA_VERSION.toString())
        } finally {
            archive.delete()
            stage.deleteRecursively()
        }
    }

    private fun hasCommonData(directory: File): Boolean = commonDataFiles.all { name ->
        val file = File(directory, name)
        file.isFile && file.length() > 0
    }

    private suspend fun releaseEngine(engine: LoadedEngine?) {
        engine ?: return
        withContext(NonCancellable) {
            activeNativeCall?.let { pending ->
                withTimeoutOrNull(NATIVE_CALL_DRAIN_TIMEOUT_MS) { pending.await() }
            }
            runCatching { engine.releaseMethod?.invoke(engine.instance) }
        }
    }

    private fun refreshInstalledRows() {
        val context = appContext ?: return
        val installedIds = mutableState.value.models
            .asSequence()
            .filter { hasInstalledModelFiles(context, it.model) }
            .map { it.model.id }
            .toSet()
        mutableState.value = mutableState.value.copy(
            runtimeReady = appContext?.let(::isRuntimeReady) ?: false,
            models = mutableState.value.models.map { row ->
                val installed = row.model.id in installedIds
                row.copy(
                    installed = installed,
                    voiceCount = if (installed) speakerNames(modelDirectory(context, row.model.id), row.model.speakerCount).size else row.model.speakerCount,
                    progress = null,
                )
            },
        )
    }

    private fun publishCatalog(models: List<NovelBookModel>, loading: Boolean) {
        val context = appContext
        val old = mutableState.value.models.associateBy { it.model.id }
        mutableState.value = mutableState.value.copy(
            runtimeReady = context?.let(::isRuntimeReady) ?: mutableState.value.runtimeReady,
            models = models.map { model ->
                val installed = context != null && hasInstalledModelFiles(context, model)
                NovelBookModelRow(model, installed, if (installed && context != null) speakerNames(modelDirectory(context, model.id), model.speakerCount).size else model.speakerCount, old[model.id]?.progress)
            },
            loadingCatalog = loading,
        )
    }

    private fun updateModelRow(id: String, transform: (NovelBookModelRow) -> NovelBookModelRow) {
        mutableState.value = mutableState.value.copy(models = mutableState.value.models.map { if (it.model.id == id) transform(it) else it })
    }

    private fun parseCatalog(text: String): List<NovelBookModel> {
        val array = JSONArray(text)
        return buildList(array.length()) {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val id = item.optString("id")
                val modelType = item.optString("model_type", "piper").lowercase(Locale.ROOT)
                val downloadUrl = item.optString("download_url", "")
                val checksum = item.optString("checksum", "")
                if (!id.matches(reValidModelId)) continue
                if (modelType == "vieneu_nano" && id != TtsVoicePolicy.NANO_V4_MODEL) continue
                val engine = engines[modelType] ?: continue
                val format = item.optString("model_format", engine.format())
                if (!engine.accepts(format)) continue
                val size = item.optLong("size_bytes")
                if (size !in 1..(512L * 1024 * 1024)) continue
                if (!downloadUrl.startsWith("https://github.com/Darkrai9x/vbook-settings/releases/download/ai-tts/") &&
                    !downloadUrl.startsWith("https://huggingface.co/buckets/uri410/NovelBook_Cloud/resolve/tts/") &&
                    !downloadUrl.startsWith(com.novel.book.app.engine.extensions.NovelBookMahoaCodec.BUCKET_RESOLVE_PREFIX)
                ) continue
                if (!checksum.matches(reSha256Hex)) continue
                add(NovelBookModel(
                    id = id, name = item.optString("name", id),
                    language = item.optString("language", ""), sizeBytes = size,
                    description = item.optString("description", ""), checksum = checksum,
                    downloadUrl = downloadUrl, speakerCount = item.optInt("num_speakers", 1).coerceAtLeast(1),
                    gender = item.optString("gender", "multi"), modelType = modelType,
                    format = format, sampleRate = item.optInt("sample_rate", engine.sampleRate()),
                    previewUrl = item.optString("preview_url").takeIf {
                        it.startsWith("https://huggingface.co/buckets/uri410/NovelBook_Cloud/resolve/tts/")
                    },
                    catalogSpeakerNames = item.optJSONArray("speaker_names")?.let { names ->
                        (0 until names.length()).map { names.optString(it) }.filter(String::isNotBlank)
                    }.orEmpty(),
                ))
            }
        }
    }

    private data class MahoaTtsEntry(
        val downloadLink: String,
        val sha256: String,
        val method: String,
        val padBits: Int,
        val originalSize: Long,
        val encodedSize: Long,
    )

    private fun parseMahoaTtsIndex(jsonText: String): Map<String, MahoaTtsEntry> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyMap()
        val items = root.optJSONArray("items") ?: return emptyMap()
        val out = LinkedHashMap<String, MahoaTtsEntry>(items.length())
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val name = item.optString("name").trim().lowercase(Locale.ROOT)
            val link = item.optString("download_link").trim()
            if (name.isBlank() || !link.startsWith(com.novel.book.app.engine.extensions.NovelBookMahoaCodec.BUCKET_RESOLVE_PREFIX)) {
                continue
            }
            out[name] = MahoaTtsEntry(
                downloadLink = link,
                sha256 = item.optString("sha256").trim(),
                method = item.optString("method", "bytes").trim(),
                padBits = item.optInt("pad_bits", 0).coerceIn(0, 4),
                originalSize = item.optLong("original_size", 0L),
                encodedSize = item.optLong("size", 0L),
            )
        }
        return out
    }

    private fun speakerNames(directory: File, fallbackCount: Int): List<String> {
        val config = runCatching { JSONObject(File(directory, "config.json").readText()) }.getOrNull()
        val list = config?.optJSONArray("speakers")
        if (list != null && list.length() > 0) return (0 until list.length()).map { list.optString(it).ifBlank { "Giọng ${it + 1}" } }
        val objectMap = config?.optJSONObject("speaker_id_map")
        if (objectMap != null && objectMap.length() > 0) {
            val byIndex = objectMap.keys().asSequence().mapNotNull { key ->
                val value = objectMap.opt(key)
                val index = if (value is Number) value.toInt() else key.toIntOrNull()
                val name = if (value is String) value else key.takeIf { index != null }
                if (index == null || name == null) null else index to name
            }.sortedBy { it.first }.map { it.second }.toList()
            if (byIndex.isNotEmpty()) return byIndex
        }
        return List(fallbackCount.coerceAtLeast(1)) { index -> "Giọng ${index + 1}" }
    }

    private fun unzipSafely(archive: File, destination: File, maxExpandedBytes: Long) {
        val canonicalRoot = destination.canonicalFile
        var total = 0L
        ZipInputStream(FileInputStream(archive)).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                val target = File(destination, entry.name).canonicalFile
                if (target != canonicalRoot && !target.path.startsWith(canonicalRoot.path + File.separator)) error("Đường dẫn không hợp lệ trong gói tải")
                if (entry.isDirectory) target.mkdirs() else {
                    target.parentFile?.mkdirs()
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > maxExpandedBytes) error("Gói model giải nén vượt giới hạn")
                            output.write(buffer, 0, count)
                        }
                    }
                }
                input.closeEntry()
            }
        }
    }

    private fun sha256(file: File): String = FileInputStream(file).use(::sha256Stream)

    private fun sha256Stream(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun modelDirectory(context: Context, id: String) = File(File(context.filesDir, "tts/models"), id)

    internal fun engineLabel(engine: String): String = engines[engine]?.name() ?: engine

    private fun pcmToWav(pcm: ShortArray, sampleRate: Int): ByteArray {
        val dataLength = pcm.size * 2
        val out = ByteArray(44 + dataLength)
        val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        buf.put('R'.code.toByte()).put('I'.code.toByte()).put('F'.code.toByte()).put('F'.code.toByte())
        buf.putInt(36 + dataLength)
        buf.put('W'.code.toByte()).put('A'.code.toByte()).put('V'.code.toByte()).put('E'.code.toByte())
        buf.put('f'.code.toByte()).put('m'.code.toByte()).put('t'.code.toByte()).put(' '.code.toByte())
        buf.putInt(16)
        buf.putShort(1)
        buf.putShort(1)
        buf.putInt(sampleRate)
        buf.putInt(sampleRate * 2)
        buf.putShort(2)
        buf.putShort(16)
        buf.put('d'.code.toByte()).put('a'.code.toByte()).put('t'.code.toByte()).put('a'.code.toByte())
        buf.putInt(dataLength)
        buf.asShortBuffer().put(pcm)
        return out
    }

    private fun unwrapFailure(result: Any?, profile: DexProfile): Throwable? {
        if (result == null) return null
        if (result.javaClass.name == profile.failureClass) {
            val field = runCatching {
                result.javaClass.getDeclaredField(profile.failureField).apply { isAccessible = true }
            }.getOrNull()
            if (field != null) return field.get(result) as? Throwable
        }
        if (result is java.io.Serializable && result.toString().startsWith("Failure(")) {
            val field = result.javaClass.declaredFields.firstOrNull { f ->
                !Modifier.isStatic(f.modifiers) && Throwable::class.java.isAssignableFrom(f.type)
            }
            if (field != null) {
                return runCatching {
                    field.isAccessible = true
                    field.get(result) as? Throwable
                }.getOrNull()
            }
        }
        return null
    }
}

class NovelBookTtsProvider : TtsProvider {
    override val voiceList: List<JsonObject> get() = NovelBookTtsRuntime.voices()
    override fun isConfigured(): Boolean = NovelBookTtsRuntime.isConfigured()
    override suspend fun synthesize(text: String, voiceId: String, speed: Double, pitch: Double): ByteArray =
        NovelBookTtsRuntime.synthesize(text, voiceId, speed)
}

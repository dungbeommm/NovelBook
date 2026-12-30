package com.novel.book.app.presentation

import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookJsEngine
import com.novel.book.app.engine.extensions.NovelBookTab

import android.app.Application
import android.net.Uri
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.novel.book.app.model.*
import com.novel.book.app.presentation.theme.hex
import com.novel.book.app.NovelBookApplication
import com.novel.book.app.ReadingMediaBridge
import com.novel.book.app.ReadingPlaybackService
import com.novel.book.app.engine.ApiError
import com.novel.book.app.engine.AppLogger
import com.novel.book.app.engine.Cleaner
import com.novel.book.app.engine.ReadingEngine
import com.novel.book.app.engine.ReadingPreferences
import com.novel.book.app.engine.Store
import com.novel.book.app.engine.UrlPolicy
import com.novel.book.app.engine.speech.TtsManager
import com.novel.book.app.engine.speech.TtsVoicePolicy
import com.novel.book.app.engine.speech.NovelBookTtsRuntime
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.max

private val RE_CHAPTER_KEYED = Regex("(?:chuong|chapter|chap|ch|c)[-_.]?(\\d{1,6})")
private val RE_CHAPTER_DIGITS = Regex("(\\d{1,6})(?!.*\\d)")

class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private val _ui = MutableStateFlow(UiState())
    internal val installedExtensionIndexCache = com.novel.book.app.presentation.screens.InstalledExtensionIndexCache()
    private val notices = MutableSharedFlow<Pair<String, Boolean>>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val readerNotices = notices.asSharedFlow()

    internal fun postReaderNotice(message: String, isError: Boolean = false) {
        notices.tryEmit(message to isError)
    }

    // Operation results are transient, not replayed from the persistent NovelBook state.
    // Explicit origin prevents catalog results from surfacing in another route.
    private val novelBookNotices = MutableSharedFlow<NovelBookOperationNotice>(
        replay = 0,
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val novelBookOperationNotices = novelBookNotices.asSharedFlow()

    internal fun postCatalogNotice(message: String, isError: Boolean) {
        novelBookNotices.tryEmit(NovelBookOperationNotice(message, isError, catalog = true))
    }

    internal fun postInstalledExtensionNotice(message: String, isError: Boolean) {
        novelBookNotices.tryEmit(NovelBookOperationNotice(message, isError, catalog = false))
    }

    private val voiceModelNotices = MutableSharedFlow<Pair<String, Boolean>>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    internal val voiceModelOperationNotices = voiceModelNotices.asSharedFlow()

    internal fun postVoiceModelNotice(message: String, isError: Boolean) {
        voiceModelNotices.tryEmit(message to isError)
    }

    val ui: StateFlow<UiState> = _ui.asStateFlow()
    private val s get() = _ui.value

    // Hot playback clock projected to a tiny state. Only the two progress leaves
    // collect it; the app shell observes contentUi and is never invalidated by ticks.
    // Dedicated hot clock: progress can update smoothly without touching the
    // large UiState, app shell, lists, or media notification every frame.
    private val _progressUi = MutableStateFlow(PlaybackProgressState())
    val progressUi: StateFlow<PlaybackProgressState> = _progressUi.asStateFlow()
    private val contentProjectionDispatcher = Dispatchers.Default.limitedParallelism(1)

    // Content-only projection of the UI state (root fix for C1).
    // The tab screens (Home/Library/Search/Settings) never read the live
    // position/duration/progress/playback fields, yet they used to recompose on
    // every ~1s position tick because the whole UiState changed. Zero those
    // volatile fields out + distinctUntilChanged so this flow only re-emits on
    // real content changes. With Kotlin 2.0.20 strong-skipping, the tab screens
    // then skip recomposition entirely while audio plays.
    val contentUi: StateFlow<UiState> = _ui
        .map {
            it.copy(
                positionMs = 0L,
                durationMs = 0L,
                progress = if (it.isTextReader) it.progress else 0f,
                // Keep stable controls/metadata for mini-player and player buttons;
                // strip only the hot clock values that change during playback.
                playback = it.playback.copy(positionMs = 0L, durationMs = 0L),
            )
        }
        .distinctUntilChanged()
        // copy/equals của UiState lớn chạy ngoài Main. Dù kết quả bị distinct loại
        // bỏ, phép chiếu mỗi lần metadata phát cập nhật không được lấy frame UI.
        .flowOn(contentProjectionDispatcher)
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState())

    internal val miniSessions = MiniSessionStore(app, viewModelScope)
    internal val dockLayout = DockLayout(app)
    internal val music = LocalMusic(app, viewModelScope, miniSessions)
    private val store = SettingsStore(app)
    internal val listeningTime = ListeningTimeTracker(app)
    private val smartStore = SmartFeaturesStore(app)
    private val epubImporter = EpubImportUseCase(app)
    private var stopAfterSentence = false
    private var stopAfterChapter = false
    private var stopAfterSentenceAt = -1
    /** Seek/doi giong trong luc pause: engine con giu audio o vi tri/giong cu,
     *  nen resume() phai speakFrom() lai thay vi play() tiep buffer cu. */
    private var restartOnResume = false
    private var playToken = 0
    private val audioCache = LruByteCache()
    private val pcmCache = LruPcmCache()
    @Volatile private var voicePreviewPlayer: MediaPlayer? = null
    /** Cùng một chapter/index/voice chỉ được tổng hợp một lần dù feeder và prefetch gặp nhau. */
    private val synthInFlight = java.util.concurrent.ConcurrentHashMap<String, CompletableDeferred<ByteArray?>>()
    /** Huy o phia chu so huu khong duoc nem thang CancellationException vao cac
     *  ben dang await() chung mot deferred: no se giet ca feeder dang chay. */
    private class SharedSynthCancelled(cause: Throwable) : Exception("shared synth cancelled", cause)
    private val chunkDurations = HashMap<Int, Long>() // index -> ms
    @Volatile private var paragraphEndIndices: Set<Int> = emptySet()
    private var voiceSwitchJob: Job? = null

    // Single gapless PCM playback engine.
    /** So doan PCM giu san trong hang doi cua engine (du dem chong khac giua cac cau). */
    private val pcmQueueDepth = 6
    /** Gioi han so MediaCodec giai ma nen dong thoi de tranh can pool codec tren may tam trung. */
    private val pcmDecodeDispatcher = Dispatchers.IO.limitedParallelism(2)
    /** Engine da khoi tao chua - tranh tao thread khi chua he phat gi. */
    private var pcmActive = false
    private var feedJob: Job? = null
    private var serializedPrefetchJob: Job? = null
    /**
     * User bam "Dung" tren thanh media -> tat notification cho den lan phat tiep.
     * Khong dung flag nay thi collector o ReaderActivity se start lai service ngay
     * vi activeStory van con, nut Dung tro thanh vo nghia.
     */
    @Volatile private var mediaSessionDismissed = false

    private val mediaCommands = object : ReadingMediaBridge.Commands {
        override fun play() = togglePlayIfPaused()
        override fun pause() = pauseFromMedia()
        override fun stop() = stopFromMedia()
        override fun next() {
            if (!s.isTextReader && s.activeStory?.isComic != true) nextChapter()
        }

        override fun prev() {
            if (!s.isTextReader && s.activeStory?.isComic != true) prevChapter()
        }
        override fun seekTo(positionMs: Long) = seekToMediaPosition(positionMs)
    }
    private val pcmEngine: GaplessAudioEngine by lazy {
        GaplessAudioEngine(
            onChunkStarted = { index -> onPcmChunkStarted(index) },
            onDrained = { index -> onPcmDrained(index) },
            onFatal = { _ -> onPcmFatal() },
        )
    }

    // Fix 2: next-chapter warm cache (content prefetched into ReadingEngine + first-chunk audio).
    private data class WarmedAudioChunk(
        val index: Int,
        val text: String,
        val bytes: ByteArray,
        val decoded: DecodedPcm?,
    )
    private data class WarmedChapter(
        val chapterUrl: String,
        val firstChunkText: String,
        val firstChunkParagraphEnd: Boolean = false,
        val voice: String,
        val bytes: ByteArray?,
        val decoded: DecodedPcm?,
        val responseJson: String,
        val preloadedChunks: List<WarmedAudioChunk> = emptyList(),
    )
    private data class WarmedAudio(val bytes: ByteArray, val decoded: DecodedPcm?)
    /**
     * Kho warm theo URL chuong. Truoc day chi giu DUY NHAT chuong ke tiep, nen
     * bam Prev la mat sach phan da chuan bi cho chuong sau.
     */
    private val warmEpoch = java.util.concurrent.atomic.AtomicLong(0)
    private val warmedChapters = java.util.concurrent.ConcurrentHashMap<String, WarmedChapter>()
    /** Task tai noi dung + audio chuong ke dang chay ngam de loadChapter await chung thay vi tai lai. */
    private val warmingTasks = java.util.concurrent.ConcurrentHashMap<String, Deferred<WarmedChapter?>>()
    /** Task audio đầu chương dùng chung giữa warm nền và feeder sau chuyển chương. */
    private val warmAudioTasks = java.util.concurrent.ConcurrentHashMap<String, Deferred<WarmedAudio?>>()
    /**
     * Cac URL dang warm dở. Thay cho `warmedForSig` cu: co cu duoc GO RA khi that
     * bai, nen mot lan fetch loi khong con khoa vinh vien viec warm chuong do.
     */
    private val warmingUrls: MutableSet<String> =
        java.util.Collections.synchronizedSet(HashSet<String>())
    /** So cu bam Next/Prev bi don lai trong luc dang tai chuong (duong: next, am: prev). */
    // Cached prefix-sum of chunk start offsets (ms). Recomputed only when
    // sentences / speed / known chunk durations change, so the 500ms ticker no
    // longer loops over every sentence on the main thread each tick (fix C2).
    private var chunkOffsets: LongArray = LongArray(1)
    @Volatile private var offsetsDirty = true
    // Ticker throttle bookkeeping (fix C1 hot path).
    private var lastTickPosSec = -1L
    private var lastTickFracBucket = -1
    // Exact PCM durations arrive asynchronously and rebuild prefix offsets. Keep
    // the visual clock monotonic within one playback token so the bar never moves
    // forward and then backward when an estimate is replaced by a real duration.
    private var progressClockToken = -1
    private var progressFloorMs = 0L
    private var progressFloorFraction = 0f
    private var chapterSig = ""
    private var backendReady = false
    internal val countdown = SleepCountdown(viewModelScope)
    private val sleepSeconds get() = countdown.remaining.value
    private var progressJob: Job? = null
    private var persistJob: Job? = null
    private var settingsPersistJob: Job? = null
    private var chapterLoadJob: Job? = null
    private var retryChapterLoad: (() -> Unit)? = null
    private var webSearchJob: Job? = null
    private var autoSearchJob: Job? = null
    private var openFirstChapterJob: Job? = null
    private var voicePreviewJob: Job? = null
    private var analyzeLinkJob: Job? = null
    private var lastOfferedClipboardLink: String? = null
    private var importEpubJob: Job? = null
    internal var storyDetailJob: Job? = null
    internal var exploreJob: Job? = null

    /** Cho nguoi dung ngung go bao lau roi moi ban ra web (tranh tim moi phim). */
    private val AUTO_SEARCH_DEBOUNCE_MS = 320L

    /**
     * Khoang cach toi thieu giua hai lan ve lai danh sach ket qua.
     *
     * 72 nguon tra ve rai rac, neu nguon nao ve cung ve lai giao dien ngay thi danh
     * sach nhay lien tuc va cuon bi khuc khuu. 160ms du de cam giac "hien dan" ma
     * khong lam roi mat.
     */
    private val PARTIAL_UI_MIN_GAP_MS = 900L

    /** So dong ket qua toi da giu lai - dai hon nua chi lam giao dien nang them. */
    private val MAX_WEB_RESULTS = 40

    /** Moc thoi gian lan cuoi day ket qua tam thoi len giao dien. */
    private var lastPartialPushAt = 0L

    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusRequest: AudioFocusRequest? = null
    @Volatile private var hasAudioFocus = false
    // Chi nguoi dung moi duoc tam dung: nut tam dung o mini-player, o player, hoac
    // nut tren notification / tai nghe (media session cua Android).
    // Moi su kien he thong khac (mat audio focus vi thong bao, chuong bao, app khac
    // phat am thanh ngan...) chi HA AM LUONG roi tra lai, KHONG BAO GIO tu tam dung.
    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                if (pcmActive) pcmEngine.setVolume(s.playerVolume * 0.3f)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (pcmActive) pcmEngine.setVolume(s.playerVolume * 0.3f)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                if (pcmActive) pcmEngine.setVolume(s.playerVolume)
            }
        }
    }

    // Preserve the order of a final read save followed immediately by a listen/chapter save.
    private val progressWrites = Dispatchers.IO.limitedParallelism(1)
    private val textStore = TextReaderStore()
    // Only the reader's progress label and open scrubber observe this hot path.
    private val _readingOffset = MutableStateFlow(0)
    internal val readingOffset = _readingOffset.asStateFlow()
    internal fun readingAnchor(): Int = _readingOffset.value

    private fun currentUnit(): Int = when {
        s.activeStory?.isComic == true -> s.comicPageIndex
        s.isTextReader -> s.textChapter?.chunkAt(readingAnchor()) ?: 0
        else -> s.activeSentenceIndex
    }

    private var readingSave: Job? = null
    private var listeningSwitch: Job? = null

    init {
        viewModelScope.launch {
            ui.map { state ->
                if (state.isPlayerOpen || state.isPlaying) state.readerSession() else null
            }.distinctUntilChanged().collect { selection ->
                if (selection != null && selection != MiniSession.Empty) miniSessions.select(selection)
            }
        }
        textStore.start(appCtx(), viewModelScope, { data ->
            _ui.update { it.copy(textSettings = data.settings, readerBookmarks = data.marks) }
        }, { postReaderNotice("Không thể lưu hoặc đọc tùy chỉnh đọc truyện", true) })
        // Dang ky SOM de MediaSession cua ReadingPlaybackService goi thang vao day,
        // khong can mo Activity (bi Android chan khi app o nen).
        ReadingMediaBridge.register(mediaCommands)
        loadPersisted()
        bootstrapBackend()
        startPositionTicker()
    }

    // ---------- persistence ----------
    private fun loadPersisted() = viewModelScope.launch {
        val p = try {
            store.load()
        } catch (error: IOException) {
            AppLogger.w("Settings", "Không đọc được cài đặt khi mở ứng dụng", error)
            _ui.update { it.copy(settingsLoaded = true) }
            return@launch
        }
        music.inheritBackdrop(p.playerBackdropStyle)
        _ui.update {
            it.copy(
                settingsLoaded = true,
                videoUnlocked = it.videoUnlocked || p.videoUnlocked,
                uiTheme = p.uiTheme,
                colorMode = p.colorMode,
                monetTheme = p.colorMode != ColorMode.MIUIX_DEFAULT,
                monetSeed = p.monetSeed,
                accentColor = p.accentColor,
                selectedVoice = availableSavedVoice(p.selectedVoice),
                autoNextChapter = p.autoNextChapter,
                karaokeFontSize = p.karaokeFontSize,
                playerVolume = p.playerVolume,
                frameRateMode = p.frameRateMode,
                playerBlur = p.playerBlur,
                appBlur = p.appBlur,
                hapticEnabled = p.hapticEnabled,
                hapticIntensity = p.hapticIntensity,
                voiceProfileEnabled = p.voiceProfileEnabled,
                contentLanguage = p.contentLanguage,
                contentExtractionMode = p.contentExtractionMode,
                disabledTtsSources = p.disabledTtsSources,
                pronunciationRules = smartStore.rules(),
                pitch = p.pitch,
                speed = p.speed,
                uiStyle = p.uiStyle,
                taskbarStyle = p.taskbarStyle,
                amoledDark = p.amoledDark,
                coverRadius = p.coverRadius,
                showCoverProgress = p.showCoverProgress,
                smoothAnimations = p.smoothAnimations,
                backPreviewStyle = p.backPreviewStyle,
                miuixAppearance = p.miuixAppearance,
                keepScreenAwake = p.keepScreenAwake,
                autoOpenClipboardLink = p.autoOpenClipboardLink,
                playerLayoutStyle = p.playerLayoutStyle,
                playerSeekStyle = p.playerSeekStyle,
                playerBackdropStyle = p.playerBackdropStyle,
                dynamicFlowColorMode = p.dynamicFlowColorMode,
                karaokeAutoScroll = p.karaokeAutoScroll,
                googleProfile = decodeGoogleProfile(p.googleProfileJson),
                autoGoogleSignIn = p.autoGoogleSignIn,
                browserAccounts = decodeBrowserAccounts(p.browserAccountsJson),
                driveAutoSync = p.driveAutoSync,
                driveBackups = decodeDriveBackups(p.driveBackupsJson),
                backupRetentionCount = p.backupRetentionCount,
                lastBackupAt = p.lastBackupAt,
                lastDriveSyncAt = p.lastDriveSyncAt,
                browserSearchEngine = p.browserSearchEngine,
                browserTextZoom = p.browserTextZoom,
                browserRestoreTabs = p.browserRestoreTabs,
                browserDesktopMode = p.browserDesktopMode,
                browserAdBlockEnabled = p.browserAdBlockEnabled,
                browserAdFilters = p.browserAdFilters,
                browserAllowJs = p.browserAllowJs,
                browserAllowCookies = p.browserAllowCookies,
                browserAllowPopups = p.browserAllowPopups,
                comicReadingMode = p.comicReadingMode,
                comicScaleMode = p.comicScaleMode,
                comicDimNightImages = p.comicDimNightImages,
                comicKeepScreenOn = p.comicKeepScreenOn,
                comicHideStatusBar = p.comicHideStatusBar,
                comicShowProgress = p.comicShowProgress,
                comicDoubleTapZoom = p.comicDoubleTapZoom,
                comicAutoScrollSpeed = p.comicAutoScrollSpeed,
                comicBrightness = p.comicBrightness,
                comicOrientation = p.comicOrientation,
                comicImageSpacingDp = p.comicImageSpacingDp,
            )
        }
        ReadingPreferences.update(p.contentLanguage, p.contentExtractionMode)
        TtsManager.setDisabledProviders(p.disabledTtsSources)
        com.novel.book.app.engine.sources.BrowserSession.applyBrowserPreferences(
            allowJs = p.browserAllowJs,
            allowCookies = p.browserAllowCookies,
            allowPopups = p.browserAllowPopups,
            textZoom = p.browserTextZoom,
            searchEngine = p.browserSearchEngine,
            restoreTabs = p.browserRestoreTabs,
            adFilters = p.browserAdFilters,
            desktopMode = p.browserDesktopMode,
        )
        com.novel.book.app.engine.sources.AdBlockManager.setEnabled(getApplication(), p.browserAdBlockEnabled)
        loadVoices()
        refreshStatsAndStorage()
        refreshExtensionStatus()
    }

    private var videoUnlockJob: Job? = null

    fun unlockVideo() {
        if (s.videoUnlocked || videoUnlockJob?.isActive == true) return
        videoUnlockJob = viewModelScope.launch {
            try {
                store.unlockVideo()
                _ui.update { it.copy(videoUnlocked = true) }
                postReaderNotice("Đã mở khóa mục Phim")
            } catch (error: IOException) {
                AppLogger.w("Settings", "Không lưu được trạng thái mở khóa Phim", error)
                postReaderNotice("Không thể mở khóa Phim. Hãy thử lại.", true)
            }
        }
    }

    internal fun persist() {
        settingsPersistJob?.cancel()
        settingsPersistJob = viewModelScope.launch {
            delay(250L)
            store.save(s)
        }
    }
    internal fun appCtx(): android.app.Application = getApplication()
    internal fun updateUiState(transform: (UiState) -> UiState) = _ui.update(transform)
    internal fun clearTtsAudioCachesForSettings() {
        synchronized(warmEpoch) {
            warmEpoch.incrementAndGet()
            cancelNextChapterAudioWarm()
            warmingTasks.values.forEach { it.cancel() }
            warmingTasks.clear()
            warmingUrls.clear()
            warmedChapters.clear()
            audioCache.clear()
            pcmCache.clear()
        }
    }

    /** Thu gọn cache âm thanh khi app vào nền / thiếu RAM để tránh bị Android kill tiến trình. */
    fun trimMemoryCaches(aggressive: Boolean) {
        if (aggressive) {
            audioCache.clear()
            pcmCache.trimTo(2L * 1024L * 1024L)
        } else {
            audioCache.trimTo(4L * 1024L * 1024L)
            pcmCache.trimTo(6L * 1024L * 1024L)
        }
        val nextUrl = adjacentChapterUrl(1)
        synchronized(warmEpoch) {
            if (nextUrl.isNullOrBlank()) {
                warmedChapters.clear()
            } else {
                val keep = warmedChapters[nextUrl]
                val keepResolved = keep?.chapterUrl
                val toRemove = warmedChapters.keys.filter { it != nextUrl && it != keepResolved }
                for (k in toRemove) warmedChapters.remove(k)
            }
        }
    }

    /** Đảm bảo Foreground Service được đồng bộ lại khi người dùng mở lại Activity. */
    fun ensurePlaybackServiceForeground() {
        if (s.isPlaying || s.isBuffering) {
            publishPlayback()
        }
    }
    internal fun reloadCollectionsAfterBackup() {
        refreshCollections()
        refreshStatsAndStorage()
    }
    internal fun launchIo(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) { block() }
    }
    internal fun launchIoJob(block: suspend () -> Unit): Job =
        viewModelScope.launch(Dispatchers.IO) { block() }
    internal fun currentSmartStore(): SmartFeaturesStore = smartStore
    internal fun currentUi(): UiState = s

    // ---------- backend ----------
    internal suspend fun ensureReady() {
        if (backendReady) return
        withContext(Dispatchers.IO) {
            try { NovelBookApplication.awaitReady() } catch (_: Exception) {}
        }
        backendReady = true
    }

    private fun bootstrapBackend() = viewModelScope.launch(Dispatchers.IO) {
        TtsManager.setOnAndroidVoicesChanged {
            viewModelScope.launch(Dispatchers.Main) { loadVoices() }
        }
        ensureReady()
        runCatching { Store.migrateSchema() }
        val extRefresh = viewModelScope.async(Dispatchers.IO) { runCatching { TtsManager.refreshExtensionVoices() } }
        val androidRefresh = viewModelScope.async(Dispatchers.IO) { runCatching { TtsManager.refreshAndroidVoices(2_500L) } }
        extRefresh.await()
        androidRefresh.await()
        loadVoices()
        refreshCollections()
        restoreLastSession()
    }

    private fun loadVoices() {
        try {
            val root = JSONObject(ReadingEngine.ttsVoices())
            val arr = root.optJSONArray("voices") ?: return
            val groups = LinkedHashMap<String, MutableList<VoiceOption>>()
            for (i in 0 until arr.length()) {
                val v = arr.getJSONObject(i)
                val id = v.optString("voice_id"); if (id.isBlank()) continue
                val provider = v.optString("provider", "Khác").ifBlank { "Khác" }
                val name = v.optString("name", id)
                val sub = listOf(genderLabel(v.optString("gender", "")), v.optString("tier", ""))
                    .filter { it.isNotBlank() }.joinToString(" · ")
                groups.getOrPut(provider) { mutableListOf() }.add(
                    VoiceOption(
                        id = id,
                        label = name,
                        sub = sub,
                        provider = provider,
                        language = v.optString("language"),
                        gender = v.optString("gender"),
                    ),
                )
            }
            val ordered = groups.entries
                .sortedBy { entry ->
                    val firstId = entry.value.firstOrNull()?.id.orEmpty()
                    when {
                        firstId.startsWith("exttts:", ignoreCase = true) -> 0
                        entry.key.equals("Piper", true) -> 1
                        entry.key.equals("ViFast", true) -> 2
                        entry.key.equals("VieNeu", true) -> 3
                        entry.key.equals("VieNeu Nano", true) -> 4
                        entry.key.equals("Supertonic", true) -> 5
                        entry.key.equals("Korva", true) -> 6
                        entry.key.contains("Android", true) -> 7
                        else -> 8
                    }
                }
                .map { VoiceGroup(it.key, it.value) }
            _ui.update { cur ->
                val allIds = ordered.flatMap { g -> g.voices.map { v -> v.id } }.toSet()
                val nextVoice = if (cur.selectedVoice in allIds) {
                    cur.selectedVoice
                } else {
                    TtsManager.preferredDefaultVoice().takeIf { it in allIds }
                        ?: ordered.firstOrNull()?.voices?.firstOrNull()?.id
                        ?: cur.selectedVoice
                }
                cur.copy(voiceGroups = ordered, selectedVoice = nextVoice)
            }
        } catch (_: Exception) {}
        refreshTtsSources()
    }

    fun refreshVoiceCatalog() = loadVoices()

    private var catalogJob: Job? = null

    fun reloadVoiceCatalog(manual: Boolean = false) = reloadVoiceCatalog(manual, null)

    internal fun reloadVoiceCatalog(manual: Boolean, feedback: ((String, Boolean) -> Unit)?) {
        if (catalogJob?.isActive == true || NovelBookTtsRuntime.state.value.models.any { it.progress != null }) return
        catalogJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val updated = NovelBookTtsRuntime.loadCatalog(appCtx())
                loadVoices()
                if (manual && !updated) {
                    val message = "Không tải được danh mục mới. Đang dùng danh sách đã lưu."
                    if (feedback != null) feedback(message, true) else postReaderNotice(message, true)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val message = error.message ?: "Không làm mới được danh mục giọng đọc."
                if (feedback != null) feedback(message, true) else postReaderNotice(message, true)
            }
        }
    }

    private fun availableSavedVoice(key: String): String {
        val voice = TtsVoicePolicy.migrate(key)
        val modelId = TtsVoicePolicy.NANO_V4_MODEL
        if (voice.startsWith("novelbook:$modelId:") && !NovelBookTtsRuntime.isModelInstalled(getApplication(), modelId)) {
            return TtsVoicePolicy.DEFAULT_VOICE
        }
        return voice
    }

    private val voiceModelOperations = mutableSetOf<String>()

    fun refreshVoicesAfterExternalChange() {
        refreshVoiceCatalog()
    }

    fun updateVoiceModel(modelId: String, install: Boolean) = updateVoiceModel(modelId, install, null)

    internal fun updateVoiceModel(modelId: String, install: Boolean, feedback: ((String, Boolean) -> Unit)?) {
        if (!install && s.selectedVoice.startsWith("novelbook:$modelId:")) {
            val message = "Chọn giọng khác trước khi xóa gói đang dùng."
            _ui.update { it.copy(voiceActionStatus = message) }
            feedback?.invoke(message, true)
            return
        }
        if (!voiceModelOperations.add(modelId)) return
        val modelName = NovelBookTtsRuntime.state.value.models.firstOrNull { it.model.id == modelId }?.model?.name
        _ui.update { it.copy(voiceActionStatus = null) }
        viewModelScope.launch {
            try {
                if (install) NovelBookTtsRuntime.installModel(modelId) else NovelBookTtsRuntime.removeModel(modelId)
                refreshVoiceCatalog()
                // Report the result of this model operation, not the shared runtime
                // message slot (another simultaneous model operation may overwrite it).
                val installed = NovelBookTtsRuntime.state.value.models
                    .firstOrNull { it.model.id == modelId }?.installed
                if (installed == install) {
                    feedback?.invoke(if (install) "Đã cài ${modelName ?: modelId}" else "Đã xóa model", false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val message = error.message ?: "Không thể cập nhật gói giọng"
                _ui.update { it.copy(voiceActionStatus = message) }
                feedback?.invoke(message, true)
            } finally {
                voiceModelOperations.remove(modelId)
            }
        }
    }


    private fun genderLabel(g: String): String = when (g.uppercase()) {
        "MALE" -> "Nam"; "FEMALE" -> "Nữ"; "NEUTRAL" -> "Trung tính"; else -> ""
    }

    private fun refreshCollections() {
        val history = parseItems(runCatching { ReadingEngine.historyGet() }.getOrNull())
        val library = parseItems(runCatching { ReadingEngine.libraryGet() }.getOrNull())
        _ui.update {
            it.copy(historyItems = history, libraryItems = library)
        }
    }

    private suspend fun restoreLastSession() {
        val owner = miniSessions.session.first { it != null } ?: return
        if (s.isPlayerOpen || s.isPlaying) return
        val selected = if (owner.kind == MiniKind.FILM) null else s.historyItems.firstOrNull { it.id == owner.id }
        val last = selected ?: s.historyItems.firstOrNull() ?: return
        if (last.id == placeholderStory.id) return
        val prog = Store.getProgress(last.id)
        fun pstr(key: String): String =
            (prog?.get(key) as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull ?: ""
        val readText = !last.isComic && when {
            selected != null && owner.kind == MiniKind.TEXT -> true
            selected != null && owner.kind == MiniKind.AUDIO -> false
            else -> pstr("readText").toBooleanStrictOrNull() ?: last.readText
        }
        val sentenceIdx = pstr("sentenceIndex").toIntOrNull() ?: last.sentenceIndex
        val chapterUrl = pstr("chapterUrl").ifBlank { last.chapterUrl }
        val chapterTitle = pstr("chapterTitle").ifBlank { last.chapterTitle }
        val chapterIndex = pstr("chapterIndex").toIntOrNull() ?: last.currentChapter
        val progress = pstr("progress").toFloatOrNull() ?: last.progress
        _ui.update {
            if (it.isPlayerOpen || it.isPlaying) return@update it
            it.copy(
                isTextReader = readText,
                activeStory = last.copy(
                    readText = readText,
                    textOffset = pstr("textOffset").toIntOrNull() ?: if (last.chapterUrl == chapterUrl) last.textOffset else -1,
                    chapterUrl = chapterUrl,
                    sentenceIndex = sentenceIdx,
                    chapterTitle = chapterTitle,
                    currentChapter = chapterIndex,
                    progress = progress,
                ),
                chapterNumber = chapterIndex,
                chapterTitle = chapterTitle,
                activeSentenceIndex = sentenceIdx,
                progress = progress,
            )
        }
        publishPlayback()
    }

    private fun parseItems(json: String?): List<Story> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONObject(json).optJSONArray("items") ?: return emptyList()
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { storyFromJson(it) } }
        } catch (_: Exception) { emptyList() }
    }

    private fun parseStories(json: String?): List<Story> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONObject(json).optJSONArray("stories") ?: return emptyList()
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { storyFromJson(it) } }
        } catch (_: Exception) { emptyList() }
    }

    private fun storyFromJson(o:JSONObject):Story{
        fun str(vararg k:String):String{k.forEach{val v=o.optString(it,"");if(v.isNotBlank()&&v!="null")return v};return ""}
        val chapter=str("chapterUrl","chapter_url").ifBlank{null};val storyUrl=str("storyUrl","story_url","tocUrl","toc_url").ifBlank{null};val local=str("localBookId","epubId").ifBlank{null}
        val type=runCatching{StorySourceType.valueOf(str("sourceType").ifBlank{if(local!=null||chapter?.startsWith("epub://")==true)"EPUB" else "ONLINE"})}.getOrDefault(StorySourceType.ONLINE)
        val title=str("title","story_title").ifBlank{"Truyện"};val source=str("source").ifBlank{if(type==StorySourceType.EPUB)"EPUB ngoại tuyến" else StoryIds.sourceLabel(storyUrl?:chapter)}
        val id=if(type==StorySourceType.EPUB)(str("id").ifBlank{local?:"epub"})else StoryIds.storyId(str("id").ifBlank{null},storyUrl,chapter,str("folder").ifBlank{null},title,source)
        val isComic = o.optBoolean("isComic", o.optBoolean("is_comic", false))
        val tags=o.optJSONArray("tags")?.let{a->(0 until a.length()).map{a.optString(it)}}?:emptyList()
        return Story(id,title,str("author").ifBlank{source},str("coverUrl","cover_url"),o.optInt("totalChapters",o.optInt("chapters",0)),tags,str("color").ifBlank{DEFAULT_ACCENT},o.optInt("currentChapter",o.optInt("chapterIndex",1)).coerceAtLeast(1),source,type,local,str("localFileName","fileName").ifBlank{null},o.optLong("fileSizeBytes",0),if(type==StorySourceType.EPUB)storyUrl else storyUrl?:StoryIds.guessStoryUrlFromChapter(chapter?:"").ifBlank{null},chapter,str("nextUrl","next_url").ifBlank{null},str("prevUrl","prev_url").ifBlank{null},str("chapterTitle","chapter_title"),o.optInt("sentenceIndex",0),o.optInt("sentenceCount",0),o.optDouble("progress",0.0).toFloat(),o.optLong("positionMs",0),o.optLong("updatedAt",0)).copy(
            mirrorUrls=(o.optJSONArray("mirrorUrls")?:org.json.JSONArray()).let{a->(0 until a.length()).map{a.optString(it)}.filter(String::isNotBlank)},
            extensionId=str("extensionId","extension_id").ifBlank{null},
            isComic = isComic,
            readText = !isComic && o.optBoolean("readText", false),
            textOffset = o.optInt("textOffset", -1),
            lastListenedAt = if (isComic) 0L else o.optLong("lastListenedAt", o.optLong("updatedAt", 0))
        )
    }
    private fun storyToJson(st:Story):String=JSONObject().apply{
        put("id",st.id);put("title",st.title);put("author",st.author);put("coverUrl",st.coverUrl);put("color",st.color);put("totalChapters",st.totalChapters);put("currentChapter",st.currentChapter);put("chapterIndex",st.currentChapter);put("chapterTitle",st.chapterTitle);put("textOffset",st.textOffset);put("readText",st.readText);put("sentenceIndex",st.sentenceIndex);put("sentenceCount",st.sentenceCount);put("progress",st.progress.toDouble());put("positionMs",st.positionMs);put("updatedAt",st.updatedAt);put("lastListenedAt",st.lastListenedAt);put("sourceType",st.sourceType.name);put("fileSizeBytes",st.fileSizeBytes);put("aliases",org.json.JSONArray(StoryIds.aliases(st.id,st.storyUrl,st.chapterUrl,st.localBookId,st.title,st.source)));st.source?.let{put("source",it)};st.localBookId?.let{put("localBookId",it)};st.localFileName?.let{put("localFileName",it)};st.storyUrl?.let{put("storyUrl",it)};put("mirrorUrls",org.json.JSONArray(st.mirrorUrls));st.chapterUrl?.let{put("chapterUrl",it)};st.nextUrl?.let{put("nextUrl",it)};st.prevUrl?.let{put("prevUrl",it)};st.extensionId?.let{put("extensionId",it)};if(st.isComic)put("isComic",true)
    }.toString()
    private fun storyIdentity(st:Story)=buildJsonObject{put("id",JsonPrimitive(st.id));st.storyUrl?.let{put("storyUrl",JsonPrimitive(it))};st.chapterUrl?.let{put("chapterUrl",JsonPrimitive(it))};st.localBookId?.let{put("localBookId",JsonPrimitive(it))};put("title",JsonPrimitive(st.title));put("source",JsonPrimitive(st.source.orEmpty()));put("aliases",JsonArray(StoryIds.aliases(st.id,st.storyUrl,st.chapterUrl,st.localBookId,st.title,st.source).map{JsonPrimitive(it)}))}
    private fun sameStory(first: Story, second: Story): Boolean {
        val firstAliases = StoryIds.aliases(
            first.id, first.storyUrl, first.chapterUrl, first.localBookId, first.title, first.source
        ).map { it.lowercase().trimEnd('/') }.toSet()
        val secondAliases = StoryIds.aliases(
            second.id, second.storyUrl, second.chapterUrl, second.localBookId, second.title, second.source
        ).map { it.lowercase().trimEnd('/') }.toSet()
        return firstAliases.intersect(secondAliases).isNotEmpty()
    }

    // ---------- derived ----------
    fun currentSeedColor(): Color = when (s.colorMode) {
        ColorMode.MIUIX_DEFAULT,
        ColorMode.CUSTOM_SEED,
        ColorMode.SYSTEM_WALLPAPER -> hex(MIUIX_MONET[s.monetSeed] ?: DEFAULT_ACCENT)
        ColorMode.COVER_ART -> hex(
            s.activeStory?.color?.takeIf { it.isNotBlank() }
                ?: (MIUIX_MONET[s.monetSeed] ?: DEFAULT_ACCENT)
        )
    }

    fun allStories(): List<Story> {
        val all = (s.libraryItems + s.historyItems)
            .distinctBy { it.id }
            .filter { it.id != placeholderStory.id }
        return all.ifEmpty { mockStories }
    }

    fun findStory(id: String): Story? = allStories().firstOrNull { it.id == id }

    fun historyStories(): List<Story> = s.historyItems.filter { it.id != placeholderStory.id }
    fun trendingStories(): List<Story> = allStories().filter { it.id != placeholderStory.id }.take(3)

    internal fun resolveEpubRef(url: String): Pair<String, Int>? = parseEpubRef(url)
    internal fun isSameStory(first: Story, second: Story): Boolean = sameStory(first, second)
    internal fun loadChapterFromExternal(
        url: String,
        autoPlay: Boolean,
        baseStory: Story? = null,
        resumeSentence: Int = 0,
        chapterNumberHint: Int? = null,
        preloadedUrls: List<String> = emptyList(),
        preloadedTitles: List<String> = emptyList(),
        preloadedItems: List<ChapterUiModel> = emptyList(),
    ) {
        if (preloadedItems.isNotEmpty() || preloadedUrls.isNotEmpty()) {
            _ui.update { cur ->
                cur.copy(
                    tocUrls = preloadedUrls,
                    tocTitles = preloadedTitles,
                    chapterItems = preloadedItems,
                )
            }
            loadChapter(
                url = url,
                autoPlay = autoPlay,
                baseStory = baseStory,
                resumeSentence = resumeSentence,
                chapterNumberHint = chapterNumberHint,
                preserveTocWhenBaseProvided = true,
            )
        } else {
            loadChapter(
                url = url,
                autoPlay = autoPlay,
                baseStory = baseStory,
                resumeSentence = resumeSentence,
                chapterNumberHint = chapterNumberHint,
            )
        }
    }
    internal fun refreshOnlineMetaForDetail(storyId: String, targetStoryUrl: String) =
        launchRefreshOnlineMeta(storyId, targetStoryUrl)

    // ---------- navigation ----------
    fun setTab(tab: Tab) = _ui.update {
        when {
            tab == Tab.VIDEO && !it.videoUnlocked -> it
            tab == it.currentTab && tab == Tab.SETTINGS -> it.copy(pendingSettingsRoute = SETTINGS_HOME_ROUTE)
            tab == it.currentTab -> it
            else -> it.copy(currentTab = tab, tabHistory = (it.tabHistory + tab).takeLast(10))
        }
    }

    fun setLibFilter(f: String) = _ui.update { it.copy(libFilter = f) }
    fun setChapterFilter(f: ChapterFilter) = _ui.update { it.copy(chapterFilter = f) }

    fun goBack() {
        if (s.standaloneSettingsRoute != null) {
            when {
                s.sheet != null -> closeSheet()
                s.pasteOpen -> closePaste()
                s.novelbook.exploreExt != null -> closeNovelBookExplore()
                else -> dismissStandaloneSettings()
            }
            return
        }
        if (s.sheet != null) { closeSheet(); return }
        if (s.isPlayerOpen) { closePlayer(); return }
        if (s.pasteOpen) { closePaste(); return }
        if (s.storyDetail.isOpen) { closeStoryDetail(); return }
        if (s.novelbook.exploreExt != null) { closeNovelBookExplore(); return }
        val hist = s.tabHistory.dropLast(1)
        if (hist.isNotEmpty()) _ui.update { it.copy(currentTab = hist.last(), tabHistory = hist) }
    }

    // ---------- player open/close ----------
    fun openPlayer(story: Story) = openPlayer(story, exactChapter = false)

    private fun openPlayer(story: Story, exactChapter: Boolean) {
        val url = story.chapterUrl ?: story.storyUrl
        if (story.id == placeholderStory.id || url == null) { openPaste(); return }
        // Chon DUNG truyen dang nghe (bam mini-player, bam lai trong thu vien,
        // vuot len mo player...) -> chi mo giao dien, KHONG nap lai chuong va
        // KHONG dung tieng. Am thanh chay lien mach tuyet doi.
        val cur = s.activeStory
        val hasOpenChapter = s.sentences.isNotEmpty() || s.comicImages.isNotEmpty() || s.isBuffering || s.chapterLoadError != null
        if (cur?.id == story.id && hasOpenChapter &&
            (!exactChapter || (cur.isComic == story.isComic &&
                StoryIds.chapterKey(cur.chapterUrl) == StoryIds.chapterKey(url)))
        ) {
            _ui.update { it.copy(isPlayerOpen = true, hiddenMiniPlayerStoryId = null, sheet = null) }
            return
        }
        persistProgress()
        val resumeIdx = story.sentenceIndex
        _ui.update {
            it.copy(
                activeStory = story,
                comicImages = emptyList(),
                comicPageIndex = 0,
                isPlayerOpen = true,
                hiddenMiniPlayerStoryId = null,
                sheet = null,
                isKaraoke = false,
                activeSentenceIndex = resumeIdx,
                chapterNumber = story.currentChapter,
                chapterTitle = story.chapterTitle,
            )
        }
        // Chon truyen KHAC -> doc luon truyen vua chon.
        loadChapter(
            url,
            autoPlay = !story.isComic && !story.readText,
            baseStory = story,
            resumeSentence = resumeIdx,
            chapterNumberHint = story.currentChapter.takeIf { exactChapter },
        )
    }

    fun browserUrl(): String = com.novel.book.app.engine.BrowserOpenPolicy.resolve(
        chapterUrl = s.activeStory?.chapterUrl, storyUrl = s.activeStory?.storyUrl,
    )

    fun closePlayer() {
        readingSave?.cancel()
        listeningSwitch?.cancel()
        persistProgress()
        _ui.update { it.copy(isPlayerOpen = false, hiddenMiniPlayerStoryId = null) }
    }
    fun hideMiniPlayer() = _ui.update { it.copy(hiddenMiniPlayerStoryId = it.activeStory?.id) }

    /** Hold-drag down on the mini-player: stop audio playback and dismiss the card. */

    fun toggleKaraoke() = _ui.update { it.copy(isKaraoke = !it.isKaraoke) }

    /**
     * Phát ngay trang chương đang mở trong BrowserSession.
     * Player mở thẳng ở chế độ lời truyện (karaoke), không qua hộp dán liên kết.
     */
    fun listenFromBrowser(rawUrl: String, chapterResponse: String) {
        val url = UrlPolicy.normalizeHttpOrHttps(rawUrl) ?: return
        val chapter = JSONObject(chapterResponse)
        val resolvedChapterUrl = chapter.optString("chapter_url").takeIf { it.isNotBlank() } ?: url
        val source = StoryIds.sourceLabel(resolvedChapterUrl)
        val storyUrl = chapter.optString("story_url").takeIf { it.isNotBlank() }
            ?: ReadingEngine.resolveStoryUrl(resolvedChapterUrl).ifBlank { null }
        val storyId = StoryIds.storyId(storyUrl = storyUrl, chapterUrl = resolvedChapterUrl)
        val title = chapter.optString("story_title").ifBlank {
            Cleaner.cleanStoryTitle(findStory(storyId)?.title.orEmpty(), chapter.optString("title"))
        }
        val extId = chapter.optString("extension_id").takeIf { it.isNotBlank() }
            ?: com.novel.book.app.engine.extensions.NovelBookExtensionStore.findForUrl(resolvedChapterUrl)?.id
        val tocIdx = chapter.optInt("toc_index", 0)
        val totalChaps = chapter.optInt("total_chapters", 0)
        val story = Story(
            id = storyId,
            title = title.ifBlank { "Truyện từ trình duyệt" },
            author = chapter.optString("author").ifBlank { source },
            coverUrl = findStory(storyId)?.coverUrl?.takeIf { it.isNotBlank() }
                ?: chapter.optString("cover_url"),
            totalChapters = totalChaps,
            tags = listOf("Trình duyệt"),
            color = DEFAULT_ACCENT,
            currentChapter = if (tocIdx > 0) tocIdx else 1,
            source = source,
            storyUrl = storyUrl,
            chapterUrl = resolvedChapterUrl,
            nextUrl = chapter.chapterLink("next_url"),
            prevUrl = chapter.chapterLink("prev_url"),
            chapterTitle = chapter.optString("title"),
            extensionId = extId,
            isComic = chapter.optBoolean("is_comic", false),
        )
        persistProgress()
        _ui.update {
            it.copy(
                activeStory = story,
                comicImages = emptyList(),
                comicPageIndex = 0,
                isPlayerOpen = true,
                hiddenMiniPlayerStoryId = null,
                sheet = null,
                isKaraoke = true,
                activeSentenceIndex = 0,
                chapterNumber = story.currentChapter,
                chapterTitle = story.chapterTitle,
                errorMessage = null,
            )
        }
        loadChapter(
            url = resolvedChapterUrl,
            autoPlay = true,
            baseStory = story,
            resumeSentence = 0,
            chapterNumberHint = story.currentChapter,
            browserChapter = chapterResponse,
        )
    }

    private suspend fun findBackupChapter(story: Story, chapterNumber: Int): Pair<String,String>? {
        for (mirror in story.mirrorUrls.filter(String::isNotBlank).distinct()) {
            try {
                val toc=JSONObject(ReadingEngine.toc(mirror));val arr=toc.optJSONArray("chapters")?:continue
                val items = (0 until arr.length()).mapNotNull(arr::optJSONObject)
                val item = items.firstOrNull { it.optInt("index", 0) == chapterNumber }
                    ?: arr.optJSONObject(chapterNumber - 1)?.takeIf { page -> page.optInt("index", 0) <= 0 }
                val url=item?.optString("url").orEmpty()
                if(url.isNotBlank()) return mirror to url
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {}
        }
        return null
    }

    // ---------- chapter loading ----------
    private fun loadChapter(
        url: String,
        autoPlay: Boolean,
        baseStory: Story? = null,
        resumeSentence: Int = 0,
        chapterDelta: Int = 0,
        chapterNumberHint: Int? = null,
        allowSourceFallback: Boolean = true,
        browserChapter: String? = null,
        allowTocRefresh: Boolean = true,
        preserveTocWhenBaseProvided: Boolean = false,
        fromAutoAdvance: Boolean = false,
        retryAttempt: Int = 0,
        readText: Boolean = !autoPlay && (baseStory?.readText ?: s.isTextReader),
        bookmarkOffset: Int? = null,
    ) {
        listeningSwitch?.cancel()
        readingSave?.cancel()
        chapterLoadJob?.cancel()
        retryChapterLoad = null
        val previous = s
        val requestedStory = baseStory ?: previous.activeStory
        val chapterUrlKey = StoryIds.chapterKey(url)
        val normRequestedUrl = StoryIds.normalizeUrl(url)
        val isRequestedComic = requestedStory?.isComic == true
        fun matchesRequestedChapter(candidate: String?): Boolean =
            (chapterUrlKey.isNotBlank() && StoryIds.chapterKey(candidate) == chapterUrlKey) ||
                (!isRequestedComic && StoryIds.normalizeUrl(candidate) == normRequestedUrl)

        val tocIdxAtRequest = if (baseStory == null || preserveTocWhenBaseProvided) {
            val byKey = comicChapterIndex(previous.tocUrls, url)
            if (byKey >= 0 || isRequestedComic) byKey
            else previous.tocUrls.indexOfFirst { StoryIds.normalizeUrl(it) == normRequestedUrl }
        } else {
            -1
        }
        val knownTitle = (if (isRequestedComic) previous.tocTitles.getOrNull(tocIdxAtRequest).orEmpty() else "")
            .ifBlank { requestedStory?.takeIf { matchesRequestedChapter(it.chapterUrl) }?.chapterTitle.orEmpty() }
            .ifBlank { previous.chapterItems.firstOrNull { matchesRequestedChapter(it.url) }?.title.orEmpty() }
        val epubRef = parseEpubRef(url)
        val requestedNumber = epubRef?.second?.plus(1) ?: chapterNumberHint
            ?: (if (tocIdxAtRequest >= 0) tocIdxAtRequest + 1 else null)
            ?: chapterNumberFromUrl(url)
            ?: ((requestedStory?.currentChapter ?: previous.chapterNumber) + chapterDelta).coerceAtLeast(1)
        voiceSwitchJob?.cancel()
        voiceSwitchJob = null
        // Fix A: cat tieng chuong cu NGAY LAP TUC.
        // Truoc day releasePlayer() chi chay SAU khi tai xong noi dung, nen
        // AudioTrack van con buffer + toi pcmQueueDepth doan da submit: nguoi nghe
        // tiep tuc nghe chuong cu vai giay trong khi giao dien da sang chuong moi.
        if (previous.comicImages.isNotEmpty() || (previous.isTextReader && baseStory == null)) persistProgress()
        if (readText) {
            cancelNextChapterAudioWarm()
            abandonAudioFocus()
            setSleepTimer(null)
        }
        playToken++
        val loadToken = playToken
        restartOnResume = false
        // Nguong cau cua che do ngu "het cau" thuoc ve chuong cu; nap chuong moi
        // thi huy, neu khong no ro sang chuong moi va khong bao gio kich hoat.
        val disarmSentenceSleep = stopAfterSentence
        stopAfterSentence = false
        stopAfterSentenceAt = -1
        releasePlayer()
        chapterSig = ""
        paragraphEndIndices = emptySet()
        chunkDurations.clear()
        offsetsDirty = true
        _ui.update {
            val keepToc = baseStory == null || preserveTocWhenBaseProvided
            it.copy(
                chapterNumber = requestedNumber,
                chapterTitle = knownTitle,
                sentences = emptyList(),
                isTextReader = readText && !isRequestedComic,
                textChapter = null,
                comicImages = emptyList(),
                comicPageIndex = 0,
                activeSentenceIndex = 0,
                progress = 0f,
                positionMs = 0L,
                durationMs = 0L,
                tocUrls = if (keepToc) it.tocUrls else emptyList(),
                tocTitles = if (keepToc) it.tocTitles else emptyList(),
                chapterItems = if (keepToc) it.chapterItems else emptyList(),
                isBuffering = true,
                isPlaying = false,
                prefetchStatus = null,
                ttsFallbackReason = null,
                errorMessage = null,
                chapterLoadError = null,
                chapterExternalUrl = null,
                sleepMode = if (disarmSentenceSleep) SleepMode.OFF else it.sleepMode,
            )
        }
        publishPlayback()
        chapterLoadJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                ensureReady()
                if (epubRef == null && url.startsWith("epub://")) throw ApiError(400, "Đường dẫn chương EPUB không hợp lệ")
                val warmAtLoad = warmedChapters[url] ?: if (browserChapter == null) {
                    warmingTasks[url]?.let { pendingWarm ->
                        runCatching { withTimeoutOrNull(2_500L) { pendingWarm.await() } }.getOrNull()
                    } ?: warmedChapters[url]
                } else null
                val responseJson = browserChapter ?: warmAtLoad?.responseJson ?: if (epubRef != null) {
                    ReadingEngine.epubChapter(epubRef.first, epubRef.second)
                } else {
                    ReadingEngine.chapter(url, extensionId = baseStory?.extensionId ?: _ui.value.activeStory?.extensionId)
                }
                val res = JSONObject(responseJson)
                if (!isActive) return@launch
                val content = res.optString("content", "")
                val tocNext = if (tocIdxAtRequest >= 0) previous.tocUrls.getOrNull(tocIdxAtRequest + 1) else null
                val tocPrev = if (tocIdxAtRequest > 0) previous.tocUrls.getOrNull(tocIdxAtRequest - 1) else null
                val nextUrl = (res.chapterLink("next_url") ?: tocNext)?.takeUnless { it == url }
                val prevUrl = (res.chapterLink("prev_url") ?: tocPrev)?.takeUnless { it == url }
                val chapterUrl = res.optString("chapter_url", url).ifBlank { url }
                val coverUrl = res.optString("cover_url", "")
                val author = res.optString("author", "")
                val comicImages = res.optJSONArray("comic_pages")?.let { pages ->
                    runCatching { Json.decodeFromString<List<ComicPageImage>>(pages.toString()) }.getOrNull()
                } ?: res.optJSONArray("images")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { ComicPageImage(it) }
                    }
                }.orEmpty()
                val externalUrl = res.optString("external_url", "").trim()
                    .takeIf { it.startsWith("http://") || it.startsWith("https://") }.orEmpty()
                // External-reader chapters render through the comic reader shell, which
                // auto-opens the official reader in the in-app browser.
                val isComicChapter = res.optBoolean("is_comic", false) || comicImages.isNotEmpty() ||
                    requestedStory?.isComic == true || externalUrl.isNotBlank()
                if (isComicChapter && comicImages.isEmpty() && externalUrl.isBlank()) {
                    throw ApiError(422, "Chương truyện tranh không có hình ảnh để hiển thị")
                }

                val chapterResponseTitle = res.optString("title").ifBlank { knownTitle }
                val chTitle = if (isComicChapter) knownTitle.ifBlank { chapterResponseTitle } else chapterResponseTitle
                val storyTitle = Cleaner.cleanStoryTitle(res.optString("story_title"), chTitle)
                    .ifBlank { Cleaner.cleanStoryTitle(requestedStory?.title.orEmpty(), chTitle) }

                val base=requestedStory;val isEpub=epubRef!=null||base?.sourceType==StorySourceType.EPUB
                val stableStoryUrl=if(isEpub)null else base?.storyUrl?:res.optString("story_url").takeIf{it.isNotBlank()}?:ReadingEngine.resolveStoryUrl(chapterUrl).ifBlank{null}
                val sid=if(isEpub)(base?.id?:epubRef?.first?:"epub")else StoryIds.storyId(base?.id,stableStoryUrl,chapterUrl,title=storyTitle.ifBlank{base?.title},source=base?.source)
                val preProfile = if (s.voiceProfileEnabled) smartStore.profile(sid) else null
                val preEffectiveVoice = preProfile?.first?.let { availableSavedVoice(it) } ?: s.selectedVoice
                val reading = readText && !isComicChapter
                val savedOffset = bookmarkOffset ?: baseStory?.takeIf {
                    StoryIds.chapterKey(it.chapterUrl) == chapterUrlKey && chapterDelta == 0
                }?.textOffset ?: -1
                val resumeOffset = if (!isComicChapter && !reading && savedOffset >= 0) TextChapter.wordAt(content, savedOffset) else savedOffset
                val prepared = if (isComicChapter) null else TextChapter.prepare(
                    content, preEffectiveVoice, if (reading) 0 else resumeOffset.coerceAtLeast(0),
                )
                val text = prepared?.first
                val chunks = prepared?.second.orEmpty()
                val chapterParagraphEnds = if (isComicChapter) emptySet() else SpeechAudioPolicy.paragraphEndIndices(content, chunks)
                if (!isComicChapter && chunks.isEmpty() && externalUrl.isBlank()) {
                    throw ApiError(422, "Chương không có nội dung để đọc")
                }
                val chapterId = StoryIds.chapterId(chapterUrl)
                val engineTocIdx = if (!isEpub) res.optInt("toc_index", 0) else 0
                val resolvedChapterNo = when {
                    !isEpub && tocIdxAtRequest >= 0 -> tocIdxAtRequest + 1
                    !isEpub && engineTocIdx > 0 -> engineTocIdx
                    else -> resolveChapterNumber(
                        isEpub = isEpub,
                        epubIndex = res.optInt("chapter_index", -1),
                        storyId = sid,
                        chapterUrl = chapterUrl,
                        requestUrl = url,
                        hint = chapterNumberHint,
                        delta = chapterDelta,
                        base = base?.currentChapter,
                    )
                }
                val lastCount = base?.sentenceCount ?: 0
                val totalUnits = if (isComicChapter) comicImages.size else chunks.size
                val startIdx = if (text != null && resumeOffset >= 0) text.chunkAt(text.clamp(resumeOffset))
                else if (totalUnits <= 0) 0 else if (!isComicChapter && resumeSentence > 0 && lastCount > 0 && lastCount != totalUnits) {
                    ((resumeSentence.toLong() * totalUnits) / lastCount).toInt().coerceIn(0, totalUnits - 1)
                } else resumeSentence.coerceIn(0, totalUnits - 1)
                val offset = text?.let { if (resumeOffset >= 0) it.clamp(resumeOffset) else it.startOf(startIdx) } ?: 0
                val story = (base ?: Story(
                    id = sid, title = storyTitle.ifBlank { "Truyện" }, author = author,
                    coverUrl = coverUrl, totalChapters = 0, tags = emptyList(), color = DEFAULT_ACCENT
                )).copy(
                    id = sid,
                    title = if (isEpub && base != null) base.title else storyTitle.ifBlank { base?.title ?: "Truyện" },
                    author = author.ifBlank { base?.author ?: "" },
                    coverUrl = base?.coverUrl?.takeIf { it.isNotBlank() } ?: coverUrl,
                    storyUrl=stableStoryUrl,sourceType=if(isEpub)StorySourceType.EPUB else(base?.sourceType?:StorySourceType.ONLINE),localBookId=if(isEpub)(base?.localBookId?:epubRef?.first)else base?.localBookId,source=if(isEpub)"EPUB ngoại tuyến" else base?.source,totalChapters=res.optInt("total_chapters",base?.totalChapters?:0),currentChapter=resolvedChapterNo,
                    chapterUrl = chapterUrl,
                    nextUrl = nextUrl,
                    prevUrl = prevUrl,
                    chapterTitle = chTitle,
                    sentenceIndex = startIdx,
                    sentenceCount = totalUnits,
                    isComic = isComicChapter,
                    readText = reading,
                    textOffset = if (isComicChapter) -1 else offset,
                )

                val profile = if (s.voiceProfileEnabled) smartStore.profile(story.id) else null
                val profileVoice = profile?.first?.let { stored ->
                    availableSavedVoice(stored)
                }
                val effectiveVoice = profileVoice ?: s.selectedVoice
                val effectiveSpeed = profile?.second?.coerceIn(0.5f,3f) ?: s.speed
                val estTotal = chunks.sumOf { estimateDurationMs(it, effectiveSpeed) }
                withContext(Dispatchers.Main) {
                if (loadToken != playToken) return@withContext
                chapterSig = chapterUrl
                paragraphEndIndices = chapterParagraphEnds
                if (browserChapter != null) {
                    synchronized(warmAudioTasks) {
                        warmAudioTasks.remove(warmAudioKey(chapterUrl, effectiveVoice))?.cancel()
                    }
                }
                // Fix D: KHONG clear audioCache nua. synthKey() da chua chapterSig nen
                // cac chuong khong dam nhau, va LruByteCache tu gioi han theo dung luong.
                // Nho vay lui chuong / quay lai chuong vua nghe khong phai tong hop lai
                // tu dau (ttsCache cua ReadingEngine chi cuu duoc phan mang, khong cuu duoc
                // phan giai ma MediaCodec).
                chunkDurations.clear()
                offsetsDirty = true
                // Seed toan bo cac cau dau da duoc warmChapter() chuan bi san cho moi giong doc.
                run {
                    val warm = warmedChapters.remove(chapterUrl)
                        ?.takeIf { it.voice == effectiveVoice && (it.bytes != null || it.preloadedChunks.isNotEmpty()) }
                        ?: warmedChapters.remove(url)
                            ?.takeIf { it.voice == effectiveVoice && (it.bytes != null || it.preloadedChunks.isNotEmpty()) }
                        ?: warmAtLoad
                    warmedChapters.remove(url)
                    if (browserChapter == null && warm != null && warm.voice == effectiveVoice && chunks.isNotEmpty()) {
                        val warmBytes = warm.bytes
                        if (warmBytes != null && chunks[0] == warm.firstChunkText) {
                            val key0 = synthKeyFor(chapterUrl, 0, effectiveVoice, chunks[0])
                            audioCache.put(key0, warmBytes)
                            warm.decoded?.let { pcmCache.put(key0, it) }
                        }
                        for (preChunk in warm.preloadedChunks) {
                            val idx = preChunk.index
                            if (idx in chunks.indices && chunks[idx] == preChunk.text) {
                                val keyN = synthKeyFor(chapterUrl, idx, effectiveVoice, chunks[idx])
                                audioCache.put(keyN, preChunk.bytes)
                                preChunk.decoded?.let { pcmCache.put(keyN, it) }
                            }
                        }
                        synchronized(warmAudioTasks) {
                            warmAudioTasks.remove(warmAudioKey(url, effectiveVoice))
                            warmAudioTasks.remove(warmAudioKey(chapterUrl, effectiveVoice))
                        }
                    }
                }

                val initialProgress = when {
                    isComicChapter -> if (comicImages.size <= 1) 1f else startIdx.toFloat() / (comicImages.size - 1).coerceAtLeast(1)
                    reading && text != null -> text.fraction(offset)
                    chunks.isEmpty() -> 0f
                    else -> startIdx.toFloat() / chunks.size
                }
                if (reading) _readingOffset.value = offset
                val willAutoPlay = !isComicChapter && !reading && autoPlay && chunks.isNotEmpty()
                _ui.update {
                    it.copy(
                        activeStory = story.copy(progress = initialProgress),
                        chapterNumber = resolvedChapterNo,
                        chapterTitle = chTitle,
                        sentences = chunks,
                        textChapter = text,
                        isTextReader = reading,
                        activeSentenceIndex = startIdx,
                        comicImages = if (isComicChapter) comicImages else emptyList(),
                        chapterExternalUrl = externalUrl.takeIf { it.isNotBlank() },
                        comicPageIndex = if (isComicChapter) startIdx else 0,
                        progress = initialProgress,
                        positionMs = 0L,
                        durationMs = if (isComicChapter) 0L else estTotal,
                        // Giu isBuffering=true khi sap tu dong phat de ReadingPlaybackService
                        // khong ha Foreground Service / WakeLock giua khe chuyen chuong.
                        isBuffering = willAutoPlay,
                        isPlaying = false,
                        selectedVoice = effectiveVoice,
                        speed = effectiveSpeed,
                    )
                }
                if (isComicChapter) {
                    publishPlayback()
                    saveProgressAndHistory(story.copy(progress = initialProgress), chapterId, chTitle, startIdx, comicImages.size, completed = externalUrl.isNotBlank())
                    loadToc(story)
                } else {
                    // Fix B: dung dung loadToken.
                    // Truoc day truyen playToken roi speakFrom() lai ++playToken mot lan
                    // nua ngay sau do, nen ca 4 job prefetch nay chet o dong
                    // `if (token != playToken) return@launch` truoc khi kip chay - dung
                    // tren nhanh autoPlay, tuc dung luc chuyen chuong.
                    // Tiện ích TTS prefetch song song theo chính sách PlaybackPrefetchPolicy;
                    // stagger ngắn để câu đầu chương giành lane trước, hết delay hàng đợi.
                    if (!reading) prefetchWindow(
                        startIdx, loadToken,
                        count = PlaybackPrefetchPolicy.parallelPrefetchCount(effectiveVoice),
                        staggerMs = PlaybackPrefetchPolicy.PREFETCH_STAGGER_MS,
                    )
                    publishPlayback()
                    saveProgressAndHistory(story, chapterId, chTitle, startIdx, chunks.size, completed = false)
                    loadToc(story)
                    warmNeighborChapters(preloadNextAudio = willAutoPlay || s.isPlaying)
                    if (willAutoPlay) speakFrom(startIdx, loadToken, fromAutoAdvance = fromAutoAdvance)
                }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (!isActive || loadToken != playToken) return@launch
                val failedStory = requestedStory
                val accessCheckRequired = e.message
                    ?.contains("yêu cầu xác minh", ignoreCase = true) == true || (e as? ApiError)?.status == 429
                val targetChapter = chapterNumberHint ?: requestedNumber
                if (fromAutoAdvance && !isRequestedComic && epubRef == null && browserChapter == null &&
                    !accessCheckRequired && retryAttempt < 4
                ) {
                    val retryDelayMs = when (retryAttempt) {
                        0 -> 1_500L
                        1 -> 3_000L
                        2 -> 5_000L
                        else -> 8_000L
                    }
                    delay(retryDelayMs)
                    if (isActive && loadToken == playToken) {
                        withContext(Dispatchers.Main) {
                            if (loadToken != playToken) return@withContext
                            chapterLoadJob = null
                            loadChapter(
                                url = url,
                                autoPlay = autoPlay,
                                baseStory = baseStory,
                                resumeSentence = resumeSentence,
                                chapterDelta = chapterDelta,
                                chapterNumberHint = chapterNumberHint,
                                allowSourceFallback = allowSourceFallback,
                                allowTocRefresh = allowTocRefresh,
                                preserveTocWhenBaseProvided = preserveTocWhenBaseProvided,
                                fromAutoAdvance = true,
                                retryAttempt = retryAttempt + 1,
                                readText = readText, bookmarkOffset = bookmarkOffset,
                            )
                        }
                    }
                    return@launch
                }
                // Like NovelBook's Ljfc.g(force=true) fallback: if an online chapter link returned empty/failed
                // (e.g., site changed chapter URL slugs), refresh TOC once to look up the updated link.
                val refreshedChapterUrl = if (!isRequestedComic && epubRef == null && browserChapter == null &&
                    allowTocRefresh && !accessCheckRequired && requestedStory?.sourceType != StorySourceType.EPUB
                ) {
                    val targetStoryUrl = requestedStory?.storyUrl?.takeIf { it.isNotBlank() }
                        ?: ReadingEngine.resolveStoryUrl(url).takeIf { it.isNotBlank() }
                    if (!targetStoryUrl.isNullOrBlank()) {
                        runCatching {
                            val refreshedToc = JSONObject(ReadingEngine.toc(targetStoryUrl, forceRefresh = true))
                            val arr = refreshedToc.optJSONArray("chapters")
                            val candidate = arr?.optJSONObject((targetChapter - 1).coerceAtLeast(0))?.optString("url").orEmpty().trim()
                            candidate.takeIf { it.isNotBlank() && StoryIds.chapterKey(it) != StoryIds.chapterKey(url) }
                        }.getOrNull()
                    } else null
                } else null
                if (refreshedChapterUrl != null && isActive && loadToken == playToken) {
                    withContext(Dispatchers.Main) {
                        if (loadToken != playToken) return@withContext
                        chapterLoadJob = null
                        loadChapter(
                            url = refreshedChapterUrl,
                            autoPlay = autoPlay,
                            baseStory = baseStory,
                            resumeSentence = resumeSentence,
                            chapterDelta = chapterDelta,
                            chapterNumberHint = targetChapter,
                            allowSourceFallback = allowSourceFallback,
                            allowTocRefresh = false,
                            readText = readText, bookmarkOffset = bookmarkOffset,
                            preserveTocWhenBaseProvided = preserveTocWhenBaseProvided,
                            fromAutoAdvance = fromAutoAdvance,
                        )
                    }
                    return@launch
                }
                val onlineFailedStory = failedStory?.takeIf {
                    !isRequestedComic && browserChapter == null && allowSourceFallback &&
                        !accessCheckRequired && it.sourceType == StorySourceType.ONLINE
                }
                val backup = onlineFailedStory?.let { findBackupChapter(it, targetChapter) }
                if (backup != null && onlineFailedStory != null) {
                    val (mirrorStoryUrl, mirrorChapterUrl) = backup
                    val switched = onlineFailedStory.copy(
                        storyUrl = mirrorStoryUrl,
                        source = StoryIds.sourceLabel(mirrorStoryUrl),
                        mirrorUrls = (onlineFailedStory.mirrorUrls - mirrorStoryUrl) + listOfNotNull(onlineFailedStory.storyUrl),
                    )
                    withContext(Dispatchers.Main) {
                        if (loadToken != playToken) return@withContext
                        chapterLoadJob = null
                        loadChapter(mirrorChapterUrl, autoPlay=autoPlay, baseStory=switched,
                            resumeSentence=resumeSentence, chapterNumberHint=targetChapter,
                            allowSourceFallback=false, fromAutoAdvance=fromAutoAdvance,
                            readText=readText, bookmarkOffset=bookmarkOffset)
                    }
                    return@launch
                }
                withContext(Dispatchers.Main) {
                    if (loadToken != playToken) return@withContext
                    retryChapterLoad = {
                        loadChapter(url, autoPlay, baseStory, resumeSentence, chapterDelta, chapterNumberHint, allowSourceFallback, browserChapter,
                            readText = readText, bookmarkOffset = bookmarkOffset)
                    }
                    val detail = e.message?.takeIf(String::isNotBlank) ?: "Không tải được chương"
                    _ui.update {
                        it.copy(isBuffering = false, isPlaying = false, chapterLoadError = detail)
                    }
                    publishPlayback()
                }
            }
        }
    }

    private fun JSONObject.chapterLink(key: String): String? =
        if (isNull(key)) null else optString(key).takeUnless { it.isBlank() || it == "null" }

    private fun parseEpubRef(url: String): Pair<String, Int>? {
        if (!url.startsWith("epub://")) return null
        val parts = url.removePrefix("epub://").split('/')
        val id = parts.firstOrNull()?.takeIf { value: String -> value.isNotBlank() } ?: return null
        if (parts.size != 2) return null
        val index = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return id to index
    }

    /**
     * Fix G: doc so chuong tu URL. Gan nhu moi nguon tieng Viet deu nhung so
     * chuong vao duong dan ("/chuong-123", "/chapter_45", "/c67.html"). Day la
     * nguon dang tin cay nhat va con tu chua duoc du lieu cu bi ghi sai so.
     */
    private fun chapterNumberFromUrl(rawUrl: String?): Int? {
        val clean = rawUrl?.substringBefore('#')?.substringBefore('?')?.trimEnd('/') ?: return null
        val tail = clean.substringAfterLast('/').lowercase()
        if (tail.isBlank()) return null
        val keyed = RE_CHAPTER_KEYED.find(tail)?.groupValues?.getOrNull(1)
        val digits = keyed ?: RE_CHAPTER_DIGITS.find(tail)?.groupValues?.getOrNull(1)
        return digits?.toIntOrNull()?.takeIf { value -> value in 1..999_999 }
    }

    /** So chuong da tung luu cho dung URL nay. */
    private fun storedChapterNumber(storyId: String, chapterUrl: String?): Int? {
        val target = StoryIds.normalizeUrl(chapterUrl)
        if (target.isBlank()) return null
        return try {
            Store.getChapterHistory(storyId).firstOrNull { item ->
                StoryIds.normalizeUrl((item["chapterUrl"] as? JsonPrimitive)?.contentOrNull.orEmpty()) == target
            }?.let { item -> (item["chapterIndex"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() }
                ?.takeIf { value -> value > 0 }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveChapterNumber(
        isEpub: Boolean,
        epubIndex: Int,
        storyId: String,
        chapterUrl: String,
        requestUrl: String,
        hint: Int?,
        delta: Int,
        base: Int?,
    ): Int {
        if (isEpub) return (if (epubIndex >= 0) epubIndex + 1 else (base ?: 1)).coerceAtLeast(1)
        chapterNumberFromUrl(chapterUrl)?.let { value -> return value }
        chapterNumberFromUrl(requestUrl)?.let { value -> return value }
        hint?.takeIf { value -> value > 0 }?.let { value -> return value }
        storedChapterNumber(storyId, chapterUrl)?.let { value -> return value }
        if (delta != 0) return ((base ?: 1) + delta).coerceAtLeast(1)
        return (base ?: 1).coerceAtLeast(1)
    }

    /**
     * Fix G: danh sach chuong cho nguon online (link dan).
     * Truoc day ham nay GHI DE danh sach bang DUY NHAT chuong dang doc, nen:
     *  - nguoi dung khong bao gio thay lai cac chuong da mo,
     *  - setChapter() khong co gi de tra cuu,
     *  - lui chuong mat diem tua khi nguon khong tra prev_url.
     * Nay danh sach duoc dung lai tu chapter_history da luu, gop them chuong
     * hien tai, roi sap xep theo SO CHUONG.
     */
    /**
     * Fix G: danh sach chuong cho nguon online (link dan).
     * Truoc day ham nay GHI DE danh sach bang DUY NHAT chuong dang doc, nen:
     *  - nguoi dung khong bao gio thay lai cac chuong da mo,
     *  - setChapter() khong co gi de tra cuu,
     *  - lui chuong mat diem tua khi nguon khong tra prev_url.
     * Nay danh sach duoc dung lai tu chapter_history da luu, gop them chuong
     * hien tai, roi sap xep theo SO CHUONG.
     */
    private fun loadCurrentChapterOnly(story: Story) {
        val url = story.chapterUrl ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val saved = try { Store.getChapterHistory(story.id) } catch (_: Exception) { emptyList() }

            fun field(obj: kotlinx.serialization.json.JsonObject?, key: String): String =
                (obj?.get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()

            fun statusOf(raw: String, fallback: ChapterListenStatus): ChapterListenStatus =
                try {
                    ChapterListenStatus.valueOf(raw.ifBlank { fallback.name })
                } catch (_: IllegalArgumentException) {
                    fallback
                }

            val currentKey = StoryIds.normalizeUrl(url)
            val merged = LinkedHashMap<String, ChapterUiModel>()

            saved.forEach { item ->
                val itemUrl = field(item, "chapterUrl")
                val key = StoryIds.normalizeUrl(itemUrl)
                if (key.isBlank()) return@forEach
                val number = chapterNumberFromUrl(itemUrl)
                    ?: field(item, "chapterIndex").toIntOrNull()?.takeIf { it > 0 }
                    ?: (merged.size + 1)
                merged[key] = ChapterUiModel(
                    index = number,
                    title = field(item, "chapterTitle").ifBlank { chapTitle(number) },
                    url = itemUrl,
                    chapterId = field(item, "chapterId").ifBlank { StoryIds.chapterId(itemUrl, number) },
                    status = statusOf(field(item, "status"), ChapterListenStatus.UNPLAYED),
                    progress = field(item, "progress").toFloatOrNull() ?: 0f,
                    isCurrent = key == currentKey,
                    lastListenedAt = field(item, "lastListenedAt").toLongOrNull() ?: 0L,
                )
            }

            val history = saved.firstOrNull { item ->
                StoryIds.normalizeUrl(field(item, "chapterUrl")) == currentKey
            }
            val chapterIndex = story.currentChapter.coerceAtLeast(1)
            merged[currentKey] = ChapterUiModel(
                index = chapterIndex,
                title = story.chapterTitle.ifBlank { s.chapterTitle.ifBlank { chapTitle(chapterIndex) } },
                url = url,
                chapterId = StoryIds.chapterId(url, chapterIndex),
                status = statusOf(field(history, "status"), ChapterListenStatus.IN_PROGRESS),
                progress = field(history, "progress").toFloatOrNull() ?: s.progress,
                isCurrent = true,
                lastListenedAt = story.lastListenedAt,
            )

            val items = merged.values.sortedWith(
                compareBy<ChapterUiModel> { item -> item.index }.thenBy { item -> item.title }
            )
            val maxIndex = items.maxOfOrNull { item -> item.index } ?: chapterIndex

            _ui.update { cur ->
                if (cur.activeStory?.id != story.id ||
                    StoryIds.normalizeUrl(cur.activeStory.chapterUrl) != StoryIds.normalizeUrl(story.chapterUrl)) return@update cur
                cur.copy(
                    tocUrls = items.map { item -> item.url },
                    tocTitles = items.map { item -> item.title },
                    chapterItems = items,
                    chapterNumber = chapterIndex,
                    activeStory = cur.activeStory?.let { st ->
                        st.copy(totalChapters = maxOf(st.totalChapters, maxIndex))
                    },
                )
            }
            publishPlayback()
        }
    }

    private var tocLoadJob: Job? = null

    private fun loadToc(story: Story) {
        val epubId: String? = story.localBookId
            ?: parseEpubRef(story.chapterUrl.orEmpty())?.first
        val isEpub = story.sourceType == StorySourceType.EPUB || epubId != null
        if (!isEpub) {
            loadOnlineNovelBookToc(story)
            return
        }
        tocLoadJob?.cancel()
        tocLoadJob = null
        if (s.tocUrls.size == story.totalChapters && s.tocUrls.isNotEmpty()) {
            _ui.update { current ->
                current.copy(chapterItems = current.chapterItems.map { chapter ->
                    val selected = chapter.index == story.currentChapter
                    if (chapter.isCurrent == selected) chapter else chapter.copy(isCurrent = selected)
                })
            }
            return
        }
        tocLoadJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val response: JSONObject = JSONObject(ReadingEngine.epubInfo(epubId))

                val array = response.optJSONArray("chapters") ?: return@launch
                val urls = ArrayList<String>(array.length())
                val titles = ArrayList<String>(array.length())

                for (index in 0 until array.length()) {
                    val chapter = array.getJSONObject(index)
                    val chapterUrl = chapter.optString("url").ifBlank {
                        if (epubId != null) "epub://$epubId/$index" else ""
                    }
                    urls.add(chapterUrl)
                    titles.add(chapter.optString("title"))
                }

                val historyByUrl: Map<String, kotlinx.serialization.json.JsonObject> =
                    Store.getChapterHistory(story.id).associateBy { item: kotlinx.serialization.json.JsonObject ->
                        val rawUrl = (item["chapterUrl"] as? JsonPrimitive)
                            ?.contentOrNull
                            .orEmpty()
                        StoryIds.normalizeUrl(rawUrl)
                    }

                val currentNormalized = StoryIds.normalizeUrl(story.chapterUrl)
                val currentIndex = urls.indexOfFirst { chapterUrl: String ->
                    StoryIds.normalizeUrl(chapterUrl) == currentNormalized
                }

                val chapterItems: List<ChapterUiModel> = urls.mapIndexed { index: Int, chapterUrl: String ->
                    val history = historyByUrl[StoryIds.normalizeUrl(chapterUrl)]

                    fun historyString(key: String): String =
                        (history?.get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()

                    val rawStatus = historyString("status").ifBlank {
                        ChapterListenStatus.UNPLAYED.name
                    }
                    val status = try {
                        ChapterListenStatus.valueOf(rawStatus)
                    } catch (_: IllegalArgumentException) {
                        ChapterListenStatus.UNPLAYED
                    }

                    ChapterUiModel(
                        index = index + 1,
                        title = titles.getOrElse(index) { chapTitle(index + 1) },
                        url = chapterUrl,
                        chapterId = if (epubId != null) {
                            "epub:$epubId:$index"
                        } else {
                            StoryIds.chapterId(chapterUrl, index + 1)
                        },
                        status = status,
                        progress = historyString("progress").toFloatOrNull() ?: 0f,
                        isCurrent = index == currentIndex,
                        lastListenedAt = historyString("lastListenedAt").toLongOrNull() ?: 0L,
                    )
                }

                _ui.update { currentState: UiState ->
                    val activeStory = currentState.activeStory
                    if (activeStory == null || activeStory.id != story.id ||
                        activeStory.chapterUrl != story.chapterUrl || (currentState.sentences.isEmpty() && currentState.comicImages.isEmpty())
                    ) return@update currentState
                    val chapterNumber = if (currentIndex >= 0) {
                        currentIndex + 1
                    } else {
                        story.currentChapter
                    }
                    currentState.copy(
                        tocUrls = urls,
                        tocTitles = titles,
                        chapterItems = chapterItems,
                        chapterNumber = chapterNumber,
                        activeStory = activeStory.copy(
                            totalChapters = urls.size,
                            currentChapter = chapterNumber,
                        ),
                    )
                }
                publishPlayback()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _ui.update { currentState ->
                    val activeStory = currentState.activeStory
                    if (activeStory?.id == story.id && activeStory.chapterUrl == story.chapterUrl &&
                        (currentState.sentences.isNotEmpty() || currentState.comicImages.isNotEmpty())
                    ) currentState.copy(errorMessage = error.message ?: "Không tải được danh sách chương")
                    else currentState
                }
            }
        }
    }

    private fun loadOnlineNovelBookToc(story: Story) {
        val targetStoryUrl = story.storyUrl?.takeIf { it.isNotBlank() }
            ?: story.chapterUrl?.let { ReadingEngine.resolveStoryUrl(it) }?.takeIf { it.isNotBlank() }
        val curKey = StoryIds.chapterKey(story.chapterUrl)
        val curNorm = StoryIds.normalizeUrl(story.chapterUrl)
        val existingIdx = when {
            story.isComic -> comicChapterIndex(s.tocUrls, story.chapterUrl)
            curKey.isNotBlank() -> s.tocUrls.indexOfFirst { StoryIds.chapterKey(it) == curKey }
                .takeIf { it >= 0 } ?: s.tocUrls.indexOfFirst { StoryIds.normalizeUrl(it) == curNorm }
            curNorm.isNotBlank() -> s.tocUrls.indexOfFirst { StoryIds.normalizeUrl(it) == curNorm }
            else -> -1
        }

        if (existingIdx >= 0 && s.chapterItems.size == s.tocUrls.size && s.tocUrls.size > 1) {
            tocLoadJob?.cancel()
            tocLoadJob = null
            val nextFromToc = s.tocUrls.getOrNull(existingIdx + 1)
            val prevFromToc = if (existingIdx > 0) s.tocUrls.getOrNull(existingIdx - 1) else null
            _ui.update { cur ->
                cur.copy(
                    chapterItems = cur.chapterItems.mapIndexed { idx, ch ->
                        val isCur = idx == existingIdx
                        if (ch.isCurrent == isCur) ch else ch.copy(isCurrent = isCur)
                    },
                    chapterNumber = existingIdx + 1,
                    activeStory = cur.activeStory?.let { st ->
                        if (st.id != story.id) st else st.copy(
                            currentChapter = existingIdx + 1,
                            nextUrl = st.nextUrl ?: nextFromToc,
                            prevUrl = st.prevUrl ?: prevFromToc,
                        )
                    },
                )
            }
            publishPlayback()
            if (story.coverUrl.isBlank() && !targetStoryUrl.isNullOrBlank()) {
                launchRefreshOnlineMeta(story.id, targetStoryUrl)
            }
            return
        }

        // Hydrate immediately from persisted NovelBook DbTocLink snapshot before hitting network,
        // falling back to local listening history if TOC wasn't cached yet.
        val hydratedJson = targetStoryUrl?.let { ReadingEngine.cachedTocJson(it) }
            ?: story.chapterUrl?.let { ReadingEngine.cachedTocJson(it) }
        if (hydratedJson == null && !story.isComic) {
            loadCurrentChapterOnly(story)
        }
        if (targetStoryUrl.isNullOrBlank() && hydratedJson == null) return

        tocLoadJob?.cancel()
        tocLoadJob = viewModelScope.launch(Dispatchers.IO) {
            suspend fun applyTocJson(res: JSONObject): Boolean {
                val arr = res.optJSONArray("chapters") ?: return false
                if (arr.length() == 0) return false
                val urls = ArrayList<String>(arr.length())
                val titles = ArrayList<String>(arr.length())
                val lockedFlags = ArrayList<Boolean>(arr.length())
                val sections = ArrayList<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val ch = arr.optJSONObject(i) ?: continue
                    val u = ch.optString("url").trim()
                    if (u.isBlank()) continue
                    urls += u
                    titles += ch.optString("title").ifBlank {
                        if (story.isComic) "" else chapTitle(urls.size)
                    }
                    lockedFlags += ch.optBoolean("locked", false)
                    sections += ch.optString("section")
                }
                if (urls.isEmpty()) return false

                val historyByUrl = Store.getChapterHistory(story.id).associateBy { item ->
                    val rawUrl = (item["chapterUrl"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    StoryIds.chapterKey(rawUrl).ifBlank { StoryIds.normalizeUrl(rawUrl) }
                }
                val foundIdx = when {
                    story.isComic -> comicChapterIndex(urls, story.chapterUrl)
                    curKey.isNotBlank() -> urls.indexOfFirst { StoryIds.chapterKey(it) == curKey }
                        .takeIf { it >= 0 } ?: urls.indexOfFirst { StoryIds.normalizeUrl(it) == curNorm }
                    curNorm.isNotBlank() -> urls.indexOfFirst { StoryIds.normalizeUrl(it) == curNorm }
                    else -> -1
                }
                val resolvedIdx = if (foundIdx >= 0 || story.isComic) foundIdx
                    else (story.currentChapter - 1).coerceIn(0, urls.lastIndex)
                val chapterItems = urls.mapIndexed { idx, chUrl ->
                    val chKey = StoryIds.chapterKey(chUrl)
                    val hist = historyByUrl[chKey] ?: historyByUrl[StoryIds.normalizeUrl(chUrl)]
                    fun histStr(key: String) = (hist?.get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val status = runCatching {
                        ChapterListenStatus.valueOf(histStr("status").ifBlank { ChapterListenStatus.UNPLAYED.name })
                    }.getOrDefault(ChapterListenStatus.UNPLAYED)
                    ChapterUiModel(
                        index = idx + 1,
                        title = titles[idx].ifBlank { "Chương" },
                        url = chUrl,
                        chapterId = StoryIds.chapterId(chUrl, idx + 1),
                        status = if (idx == resolvedIdx && status == ChapterListenStatus.UNPLAYED) {
                            ChapterListenStatus.IN_PROGRESS
                        } else status,
                        progress = histStr("progress").toFloatOrNull() ?: 0f,
                        isCurrent = idx == resolvedIdx,
                        lastListenedAt = histStr("lastListenedAt").toLongOrNull() ?: 0L,
                        locked = lockedFlags[idx],
                        section = sections[idx],
                    )
                }

                val nextFromToc = if (foundIdx >= 0) urls.getOrNull(foundIdx + 1) else null
                val prevFromToc = if (foundIdx > 0) urls.getOrNull(foundIdx - 1) else null
                val tocCover = res.optString("cover_url").trim()
                val tocTitle = res.optString("story_title").trim()
                val tocAuthor = res.optString("author").trim()
                val resolvedStoryUrl = res.optString("story_url").trim().ifBlank { targetStoryUrl.orEmpty() }
                val currentTocTitle = if (foundIdx >= 0) titles.getOrNull(foundIdx).orEmpty() else ""

                withContext(Dispatchers.Main) {
                    var enrichedActive: Story? = null
                    _ui.update { cur ->
                        val active = cur.activeStory
                        if (active == null || active.id != story.id || active.chapterUrl != story.chapterUrl ||
                            (cur.sentences.isEmpty() && cur.comicImages.isEmpty())
                        ) return@update cur
                        val mergedTitle = when {
                            active.title.isBlank() || active.title == "Truyện" || active.title == "Truyện từ trình duyệt" ->
                                tocTitle.ifBlank { active.title }
                            else -> active.title
                        }
                        val mergedCover = active.coverUrl.ifBlank { tocCover }
                        val mergedAuthor = if (active.author.isBlank() || active.author == active.source) {
                            tocAuthor.ifBlank { active.author }
                        } else active.author
                        val mergedChTitle = if (active.isComic) currentTocTitle.ifBlank { active.chapterTitle }
                            else active.chapterTitle.ifBlank { currentTocTitle }
                        val nextStory = active.copy(
                            title = mergedTitle,
                            author = mergedAuthor,
                            coverUrl = mergedCover,
                            storyUrl = active.storyUrl ?: resolvedStoryUrl.ifBlank { null },
                            totalChapters = maxOf(active.totalChapters, urls.size),
                            currentChapter = if (foundIdx >= 0) foundIdx + 1 else active.currentChapter,
                            chapterTitle = mergedChTitle,
                            nextUrl = active.nextUrl ?: nextFromToc,
                            prevUrl = active.prevUrl ?: prevFromToc,
                        )
                        enrichedActive = nextStory
                        val nextLib = cur.libraryItems.map { saved ->
                            if (sameStory(saved, nextStory)) nextStory else saved
                        }
                        cur.copy(
                            tocUrls = urls,
                            tocTitles = titles,
                            chapterItems = chapterItems,
                            chapterNumber = nextStory.currentChapter,
                            chapterTitle = mergedChTitle,
                            activeStory = nextStory,
                            libraryItems = nextLib,
                        )
                    }
                    if (enrichedActive != null) {
                        publishPlayback()
                        persistProgress()
                        warmNeighborChapters()
                    }
                }
                return true
            }

            try {
                if (hydratedJson != null) {
                    runCatching { applyTocJson(JSONObject(hydratedJson)) }
                }
                if (!targetStoryUrl.isNullOrBlank()) {
                    val res = JSONObject(ReadingEngine.toc(targetStoryUrl, forceRefresh = false, extensionId = story.extensionId))
                    val applied = applyTocJson(res)
                    if (!applied && story.coverUrl.isBlank()) {
                        launchRefreshOnlineMeta(story.id, targetStoryUrl)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (story.coverUrl.isBlank() && !targetStoryUrl.isNullOrBlank()) {
                    launchRefreshOnlineMeta(story.id, targetStoryUrl)
                }
            }
        }
    }

    private fun launchRefreshOnlineMeta(storyId: String, targetStoryUrl: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val metaJson = JSONObject(ReadingEngine.storyMeta(targetStoryUrl))
                val cover = metaJson.optString("cover_url").trim()
                val title = metaJson.optString("story_title").trim()
                val author = metaJson.optString("author").trim()
                if (cover.isBlank() && title.isBlank() && author.isBlank()) return@launch
                withContext(Dispatchers.Main) {
                    var updated = false
                    _ui.update { cur ->
                        val active = cur.activeStory ?: return@update cur
                        if (active.id != storyId) return@update cur
                        val nextStory = active.copy(
                            title = if (active.title.isBlank() || active.title == "Truyện" || active.title == "Truyện từ trình duyệt") {
                                title.ifBlank { active.title }
                            } else active.title,
                            author = if (active.author.isBlank() || active.author == active.source) {
                                author.ifBlank { active.author }
                            } else active.author,
                            coverUrl = active.coverUrl.ifBlank { cover },
                            storyUrl = active.storyUrl ?: metaJson.optString("story_url").takeIf { it.isNotBlank() },
                        )
                        updated = nextStory != active
                        if (!updated) return@update cur
                        cur.copy(
                            activeStory = nextStory,
                            libraryItems = cur.libraryItems.map { saved ->
                                if (sameStory(saved, nextStory)) nextStory else saved
                            },
                        )
                    }
                    if (updated) {
                        publishPlayback()
                        persistProgress()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {}
        }
    }

    private fun adjacentChapterUrl(direction: Int): String? {
        val story = s.activeStory ?: return null
        if (story.isComic) {
            val index = comicChapterIndex(s.tocUrls, story.chapterUrl)
            if (index >= 0 && s.tocTitles.size == s.tocUrls.size) {
                return comicNeighborIndex(s.tocTitles, index, direction)?.let(s.tocUrls::get)
            }
            // A source-provided link cannot establish the language when the TOC is missing.
            if (comicChapterLanguage(story.chapterTitle) != null) return null
            val direct = if (direction > 0) story.nextUrl else story.prevUrl
            return direct?.takeIf { it.isNotBlank() && it != "null" && it != story.chapterUrl }
        }
        val curKey = StoryIds.chapterKey(story.chapterUrl)
        val curNorm = StoryIds.normalizeUrl(story.chapterUrl)
        if ((curKey.isNotBlank() || curNorm.isNotBlank()) && s.tocUrls.isNotEmpty()) {
            val idx = if (curKey.isNotBlank()) {
                s.tocUrls.indexOfFirst { StoryIds.chapterKey(it) == curKey }
                    .takeIf { it >= 0 } ?: s.tocUrls.indexOfFirst { StoryIds.normalizeUrl(it) == curNorm }
            } else {
                s.tocUrls.indexOfFirst { StoryIds.normalizeUrl(it) == curNorm }
            }
            if (idx >= 0) {
                val neighbor = s.tocUrls.getOrNull(idx + direction)
                if (!neighbor.isNullOrBlank() && neighbor != story.chapterUrl) return neighbor
            }
        }
        val direct = if (direction > 0) story.nextUrl else story.prevUrl
        return direct?.takeIf { it.isNotBlank() && it != "null" && it != story.chapterUrl }
            ?: s.chapterItems.firstOrNull { it.index == story.currentChapter + direction }?.url
    }

    fun advanceTextChapter(): Boolean {
        if (!s.isTextReader || s.isBuffering || chapterLoadJob?.isActive == true) return false
        if (adjacentChapterUrl(1).isNullOrBlank()) {
            val story = s.activeStory ?: return false
            if (story.sourceType == StorySourceType.EPUB ||
                (story.totalChapters > 0 && s.chapterNumber >= story.totalChapters)
            ) {
                postReaderNotice("Đã đến chương cuối")
            } else {
                // A pending TOC resolution may successfully load the next chapter.
                resolveAdjacentChapterFromTocAndLoad(1)
                return s.isBuffering
            }
            return false
        }
        nextChapter()
        return true
    }

    fun nextChapter() {
        if (chapterLoadJob?.isActive == true) return
        val n = adjacentChapterUrl(1)
        if (!n.isNullOrBlank()) {
            markCurrentChapter(completed = false)
            loadChapter(n, autoPlay = s.isPlaying, chapterDelta = 1)
            return
        }
        resolveAdjacentChapterFromTocAndLoad(direction = 1)
    }

    fun prevChapter() {
        if (chapterLoadJob?.isActive == true) return
        val p = adjacentChapterUrl(-1)
        if (!p.isNullOrBlank()) {
            markCurrentChapter(completed = false)
            loadChapter(p, autoPlay = s.isPlaying, chapterDelta = -1)
            return
        }
        resolveAdjacentChapterFromTocAndLoad(direction = -1)
    }

    private fun finishPlaybackAtChapterEnd() {
        releasePlayer()
        // Dua ve dau chuong: de nguyen activeSentenceIndex o cau cuoi thi
        // nut Play sau do chi phat lai dung cau cuoi roi dung.
        _ui.update { it.copy(isPlaying = false, isBuffering = false, progress = 0f, positionMs = 0L, activeSentenceIndex = 0) }
        resetProgressClock(0)
        publishPlayback()
        persistProgress()
    }

    private fun resolveAdjacentChapterFromTocAndLoad(
        direction: Int,
        autoPlayOverride: Boolean? = null,
        fromAutoAdvance: Boolean = false,
    ) {
        val story = s.activeStory ?: run {
            if (fromAutoAdvance) finishPlaybackAtChapterEnd()
            return
        }
        if (story.sourceType == StorySourceType.EPUB) {
            if (fromAutoAdvance) finishPlaybackAtChapterEnd()
            return
        }
        val storyUrl = story.storyUrl?.takeIf { it.isNotBlank() }
            ?: story.chapterUrl?.let { ReadingEngine.resolveStoryUrl(it) }?.takeIf { it.isNotBlank() }
            ?: run {
                if (fromAutoAdvance) finishPlaybackAtChapterEnd()
                return
            }
        val wasPlaying = autoPlayOverride ?: s.isPlaying
        chapterLoadJob?.cancel()
        if (fromAutoAdvance) {
            releasePlayer()
            _ui.update { it.copy(isBuffering = true, isPlaying = false, chapterLoadError = null) }
            publishPlayback()
        } else {
            _ui.update { it.copy(isBuffering = true, chapterLoadError = null) }
        }
        chapterLoadJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                ensureReady()
                val res = JSONObject(ReadingEngine.toc(storyUrl, forceRefresh = direction > 0, extensionId = story.extensionId))
                val arr = res.optJSONArray("chapters")
                val urls = ArrayList<String>(arr?.length() ?: 0)
                val titles = ArrayList<String>(arr?.length() ?: 0)
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val chapter = arr.optJSONObject(i) ?: continue
                        val u = chapter.optString("url").trim()
                        if (u.isBlank()) continue
                        urls += u
                        titles += chapter.optString("title")
                    }
                }
                val curKey = StoryIds.chapterKey(story.chapterUrl)
                val curNorm = StoryIds.normalizeUrl(story.chapterUrl)
                val idx = urls.indexOfFirst {
                    (curKey.isNotBlank() && StoryIds.chapterKey(it) == curKey) ||
                        (curNorm.isNotBlank() && StoryIds.normalizeUrl(it) == curNorm)
                }.let { found ->
                    if (found >= 0) found else (story.currentChapter - 1).coerceIn(0, (urls.size - 1).coerceAtLeast(0))
                }
                val targetIndex = if (story.isComic) {
                    comicNeighborIndex(titles, comicChapterIndex(urls, story.chapterUrl), direction)
                } else {
                    idx + direction
                }
                val targetUrl = targetIndex?.let(urls::getOrNull)?.takeIf { it != story.chapterUrl }
                withContext(Dispatchers.Main) {
                    chapterLoadJob = null
                    if (targetUrl != null && targetIndex != null) {
                        if (!fromAutoAdvance) markCurrentChapter(completed = false)
                        loadChapter(
                            url = targetUrl,
                            autoPlay = wasPlaying,
                            chapterDelta = direction,
                            chapterNumberHint = targetIndex + 1,
                            fromAutoAdvance = fromAutoAdvance,
                        )
                    } else if (fromAutoAdvance) {
                        finishPlaybackAtChapterEnd()
                    } else {
                        _ui.update { it.copy(isBuffering = false) }
                        publishPlayback()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    chapterLoadJob = null
                    if (fromAutoAdvance) {
                        _ui.update { it.copy(isBuffering = false, isPlaying = false, errorMessage = e.message) }
                    } else {
                        _ui.update { it.copy(isBuffering = false, errorMessage = e.message) }
                    }
                    publishPlayback()
                }
            }
        }
    }

    fun setChapter(n: Int) {
        if (chapterLoadJob?.isActive == true) return
        _ui.update { it.copy(sheet = null) }
        if (s.isTextReader && s.textChapter != null && n == s.chapterNumber) return
        // Fix G: danh sach chuong online la danh sach THUA (chi gom cac chuong da
        // mo), nen tra cuu bang tocUrls[n - 1] se nhay sai chuong. Tim dung so chuong.
        // Khong fallback theo vi tri tocUrls[n - 1]: danh sach online THUA
        // (chi gom chuong da mo) nen chi so vi tri se nap nham chuong khac.
        val url = s.chapterItems.firstOrNull { item -> item.index == n }?.url
        when {
            url != null -> loadChapter(url, autoPlay = s.isPlaying, chapterNumberHint = n)
            n == s.activeStory?.currentChapter?.plus(1) -> nextChapter()
            n == s.activeStory?.currentChapter?.minus(1) -> prevChapter()
        }
    }

    private fun currentTextOffset(index: Int): Int {
        val chapter = s.textChapter ?: return -1
        if (s.isTextReader) return readingAnchor()
        val duration = chunkDurations[index] ?: return chapter.startOf(index)
        val elapsed = if (pcmActive && duration > 0) pcmEngine.withinChunkMs() else 0L
        return chapter.spokenOffset(index, elapsed, duration)
    }

    fun openTextReader() {
        val chapter = s.textChapter ?: return
        if (s.isTextReader) return
        val offset = currentTextOffset(s.activeSentenceIndex)
        stopPlayback()
        setSleepTimer(null)
        _readingOffset.value = offset
        _ui.update {
            it.copy(isTextReader = true, isKaraoke = false, sheet = null, progress = chapter.fraction(offset))
        }
        publishPlayback()
        persistProgress()
    }

    fun listenFromReader() {
        val chapter = s.textChapter ?: return
        if (!s.isTextReader || listeningSwitch?.isActive == true) return
        val offset = TextChapter.wordAt(chapter.text, readingAnchor())
        val voice = s.selectedVoice
        listeningSwitch = viewModelScope.launch {
            try {
                val (mapped, parts, ends) = withContext(Dispatchers.Default) {
                    val (mapped, parts) = TextChapter.prepare(chapter.text, voice, offset)
                    Triple(mapped, parts, SpeechAudioPolicy.paragraphEndIndices(chapter.text, parts))
                }
                if (s.textChapter !== chapter || !s.isTextReader || !s.isPlayerOpen || parts.isEmpty()) return@launch
                readingSave?.cancel()
                val index = mapped.chunkAt(offset)
                paragraphEndIndices = ends
                chunkDurations.clear()
                offsetsDirty = true
                _ui.update {
                    it.copy(isTextReader = false, sheet = null, sentences = parts, textChapter = mapped,
                        activeSentenceIndex = index, positionMs = 0L, progress = index.toFloat() / parts.size)
                }
                resetProgressClock(index)
                _ui.update { it.copy(positionMs = positionMsFor(index), durationMs = durationMsTotal()) }
                persistProgress()
                speakFrom(index)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                postReaderNotice("Không thể chuyển sang nghe truyện", true)
            }
        }
    }

    fun updateReadingPosition(chapter: TextChapter, target: Int, jump: Boolean = false) {
        if (!s.isTextReader || s.textChapter !== chapter) return
        val offset = chapter.clamp(target)
        if (!jump && offset == readingAnchor()) return
        _readingOffset.value = offset
        if (jump) _ui.update { it.copy(readerJump = it.readerJump + 1) }
        // Checkpoint only the small resume record during continuous reading.
        // Closing, switching chapters/mode and onStop still flush the full history.
        if (readingSave?.isActive != true) readingSave = viewModelScope.launch(progressWrites) {
            delay(12_000)
            val snapshot = s
            val story = snapshot.activeStory ?: return@launch
            val url = story.chapterUrl ?: return@launch
            if (!snapshot.isTextReader || snapshot.textChapter !== chapter || !snapshot.isPlayerOpen) return@launch
            val anchor = readingAnchor()
            val fraction = chapter.fraction(anchor)
            try {
                val generation = Store.writeGeneration()
                Store.withWriteGeneration(generation) {
                    if (s.isTextReader && s.textChapter === chapter && isActive) {
                        Store.upsertProgress(story.id, buildJsonObject {
                            put("chapterId", JsonPrimitive(StoryIds.chapterId(url, snapshot.chapterNumber)))
                            put("chapterUrl", JsonPrimitive(url))
                            put("chapterTitle", JsonPrimitive(snapshot.chapterTitle))
                            put("chapterIndex", JsonPrimitive(snapshot.chapterNumber))
                            put("sentenceIndex", JsonPrimitive(chapter.chunkAt(anchor)))
                            put("sentenceCount", JsonPrimitive(snapshot.sentences.size))
                            put("textOffset", JsonPrimitive(anchor))
                            put("readText", JsonPrimitive(true))
                            put("progress", JsonPrimitive(fraction.toDouble()))
                            put("positionMs", JsonPrimitive((snapshot.durationMs * fraction).toLong()))
                        })
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                AppLogger.w("Reader", "Không lưu được vị trí đọc tạm thời", failure)
            }
        }
    }

    fun retryTextChapter() { if (s.isTextReader) retryChapterLoad?.invoke() }

    fun setTextSettings(settings: TextReaderSettings) {
        _ui.update { it.copy(textSettings = settings) }
        textStore.save(s)
    }

    fun setTextPhoto(uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val resolver = appCtx().contentResolver
                    resolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    resolver.openInputStream(uri)?.use { require(it.read() != -1) } ?: error("empty")
                }
                setTextSettings(s.textSettings.copy(photo = uri.toString(), theme = 4))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                postReaderNotice("Không mở được ảnh nền", true)
            }
        }
    }

    fun bookmarkReadingPosition() {
        val story = s.activeStory ?: return
        val chapter = s.textChapter ?: return
        val url = story.chapterUrl ?: return
        val offset = readingAnchor()
        val mark = TextBookmark(story.id, url, s.chapterNumber, s.chapterTitle, offset,
            chapter.text.substring(offset, minOf(offset + 90, chapter.text.length)).replace('\n', ' '))
        _ui.update { state ->
            state.copy(readerBookmarks = listOf(mark) + state.readerBookmarks.filterNot {
                it.storyId == story.id && it.url == url && it.offset == offset
            })
        }
        textStore.save(s)
        postReaderNotice("Đã đánh dấu vị trí đọc")
    }

    fun deleteTextBookmark(mark: TextBookmark) {
        _ui.update { it.copy(readerBookmarks = it.readerBookmarks - mark) }
        textStore.save(s)
    }

    fun openTextBookmark(mark: TextBookmark) {
        val story = s.activeStory ?: return
        if (!s.isTextReader || mark.storyId != story.id) return
        val chapter = s.textChapter
        if (story.chapterUrl == mark.url && chapter != null) {
            updateReadingPosition(chapter, mark.offset, jump = true)
        } else {
            loadChapter(mark.url, autoPlay = false, chapterNumberHint = mark.chapter, bookmarkOffset = mark.offset)
        }
    }

    // ---------- playback ----------
    fun togglePlay() {
        if (s.isTextReader || s.activeStory?.isComic == true) return
        if (s.sentences.isEmpty()) {
            if (s.chapterLoadError != null) retryChapterLoad?.invoke()
            return
        }
        if (s.isPlaying) pause() else resume()
    }

    fun togglePlayIfPaused() { if (s.sentences.isNotEmpty() && !s.isPlaying) resume() }
    fun pauseFromMedia() { if (!s.isTextReader) pause() }

    /** Nut Dung tren thanh media: tat am + go notification, khong tu hien lai. */
    fun stopFromMedia() {
        if (s.isTextReader) return
        // Bat flag TRUOC stopPlayback: stopPlayback goi publishPlayback(), collector
        // ReaderActivity nhin thay isPlaying=false nhung activeStory van con. Neu flag
        // chua bat, no se start lai ReadingPlaybackService ngay -> nut Dung vo nghia.
        mediaSessionDismissed = true
        stopPlayback()
        runCatching { ReadingPlaybackService.stop(getApplication()) }
    }

    private fun requestAudioFocus(reuseExisting: Boolean = false): Boolean {
        if (reuseExisting && hasAudioFocus) return true
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
                .also { focusRequest = it }
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        hasAudioFocus = granted
        return granted
    }

    private fun abandonAudioFocus() {
        hasAudioFocus = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusChangeListener)
        }
        focusRequest = null
    }

    private fun resume() {
        if (s.isTextReader) return
        mediaSessionDismissed = false
        if (!requestAudioFocus()) {
            _ui.update { it.copy(isPlaying = false, isBuffering = false) }
            publishPlayback()
            return
        }
        if (restartOnResume) {
            restartOnResume = false
            speakFrom(s.activeSentenceIndex)
            return
        }
        // Dang nghen (isBuffering) nhung feeder con song va engine con audio
        // thi cu play() tiep: speakFrom() o day se reset engine va tong hop
        // lai cac doan da co san trong hang doi.
        if (pcmActive && pcmEngine.hasAudio() && (!s.isBuffering || feedJob?.isActive == true)) {
            pcmEngine.setVolume(s.playerVolume)
            pcmEngine.play()
            _ui.update { it.copy(isPlaying = true) }
            publishPlayback()
        } else {
            speakFrom(s.activeSentenceIndex)
        }
    }

    private fun pause() {
        val wasSwitching = voiceSwitchJob?.isActive == true
        voiceSwitchJob?.cancel()
        voiceSwitchJob = null
        if (wasSwitching) {
            playToken++
            restartOnResume = true
        }
        cancelNextChapterAudioWarm()
        if (pcmActive) pcmEngine.pause()
        listeningTime.pause()
        _ui.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                prefetchStatus = if (wasSwitching) null else it.prefetchStatus,
            )
        }
        publishPlayback()
        persistProgress()
    }

    private fun stopPlayback() {
        voiceSwitchJob?.cancel()
        voiceSwitchJob = null
        cancelNextChapterAudioWarm()
        playToken++
        releasePlayer()
        abandonAudioFocus()
        _ui.update { it.copy(isPlaying = false, isBuffering = false) }
        publishPlayback()
    }

    private fun cancelNextChapterAudioWarm() {
        synchronized(warmAudioTasks) {
            warmAudioTasks.values.forEach { it.cancel() }
            warmAudioTasks.clear()
        }
    }

    private fun releasePlayer() {
        listeningTime.pause()
        feedJob?.cancel()
        feedJob = null
        serializedPrefetchJob?.cancel()
        serializedPrefetchJob = null
        if (pcmActive) pcmEngine.reset()
    }

    private fun progressFor(index: Int): Float {
        val size = s.sentences.size
        return if (size <= 0) 0f else (index.toFloat() / size).coerceIn(0f, 1f)
    }

    /** Stable fraction based on sentence order instead of mutable duration sums. */
    private fun stableProgressFor(index: Int, withinChunkMs: Long = 0L): Float {
        val size = s.sentences.size
        if (size <= 0) return 0f
        val i = index.coerceIn(0, size - 1)
        val duration = (chunkDurations[i]
            ?: estimateDurationMs(s.sentences[i], s.speed)).coerceAtLeast(1L)
        val inside = (withinChunkMs.toFloat() / duration.toFloat()).coerceIn(0f, 0.999f)
        return ((i + inside) / size.toFloat()).coerceIn(0f, 1f)
    }

    /** Called after seek, replay, voice/speed restart, or chapter change. */
    private fun resetProgressClock(index: Int) {
        progressClockToken = playToken
        progressFloorMs = positionMsFor(index)
        progressFloorFraction = progressFor(index)
        lastTickPosSec = -1L
        lastTickFracBucket = -1
        _progressUi.value = PlaybackProgressState(
            positionMs = progressFloorMs,
            durationMs = durationMsTotal(),
            progress = progressFloorFraction,
        )
    }

    /**
     * Rebuild the prefix-sum of chunk start offsets. O(n), but runs only when a
     * chunk's real duration is learned or sentences/speed change — NOT every tick.
     */
    private fun recomputeOffsetsIfNeeded() {
        if (!offsetsDirty) return
        val sentences = s.sentences
        val speed = s.speed
        val arr = LongArray(sentences.size + 1)
        var acc = 0L
        for (i in sentences.indices) {
            acc += chunkDurations[i] ?: estimateDurationMs(sentences[i], speed)
            arr[i + 1] = acc
        }
        chunkOffsets = arr
        offsetsDirty = false
    }

    private fun positionMsFor(index: Int, withinChunkMs: Long = 0L): Long {
        recomputeOffsetsIfNeeded()
        val i = index.coerceIn(0, chunkOffsets.size - 1)
        return chunkOffsets[i] + withinChunkMs
    }

    private fun durationMsTotal(): Long {
        if (s.sentences.isEmpty()) return 0L
        recomputeOffsetsIfNeeded()
        return chunkOffsets[chunkOffsets.size - 1]
    }

    // Tốc độ được AudioTrack áp dụng trực tiếp, không phải thuộc tính của MP3/PCM.
    // Bỏ speed khỏi key để kéo slider không làm mất toàn bộ cache audio.
    private fun synthKeyFor(chapter: String, index: Int, voice: String, text: String) =
        "$voice|$chapter|$index|$text"

    private fun synthKey(index: Int) =
        synthKeyFor(chapterSig, index, s.selectedVoice, s.sentences.getOrNull(index).orEmpty())

    private fun warmAudioKey(chapter: String, voice: String): String = "$voice|$chapter"

    private suspend fun synth(index: Int): ByteArray? =
        synthesizeForVoice(index, s.selectedVoice, updateUi = true)

    private suspend fun synthesizeForVoice(
        index: Int,
        voice: String,
        updateUi: Boolean,
    ): ByteArray? {
        val epoch = warmEpoch.get()
        val chapter = chapterSig
        val rawText = s.sentences.getOrNull(index) ?: return null
        val text = smartStore.applyPronunciation(rawText, s.activeStory?.id)
        if (text.isBlank()) return null
        val key = synthKeyFor(chapter, index, voice, rawText)
        val provider = voice.substringBefore(':').replaceFirstChar { it.uppercase() }
        val token = playToken
        fun reportFailure(error: Exception, started: Long) {
            if (!updateUi || chapter != chapterSig || token != playToken) return
            val detail = error.message?.takeIf { it.isNotBlank() } ?: "$provider không phản hồi"
            val latency = android.os.SystemClock.elapsedRealtime() - started
            _ui.update { state ->
                state.copy(ttsProvider = provider, ttsLatencyMs = latency, ttsFallbackReason = detail, errorMessage = detail)
            }
        }
        audioCache.get(key)?.let {
            if (updateUi) _ui.update { state ->
                state.copy(ttsProvider = provider, ttsLatencyMs = 0L, ttsFallbackReason = null)
            }
            return it
        }
        // Nếu warm câu đầu vẫn đang chạy khi chương đổi, dùng chung đúng task đó
        // thay vì gửi thêm một request TTS trùng lặp rồi chờ hai lần.
        if (index == 0 && voice == s.selectedVoice) {
            val warmTask = warmAudioTasks[warmAudioKey(chapter, voice)]
            if (warmTask != null) {
                val warmed = try {
                    warmTask.await()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                if (warmed != null) {
                    synchronized(warmEpoch) {
                        if (epoch != warmEpoch.get()) throw CancellationException("Cache đã bị xoá")
                        audioCache.put(key, warmed.bytes)
                        warmed.decoded?.let { pcmCache.put(key, it) }
                    }
                    if (updateUi) _ui.update { state -> state.copy(
                            ttsProvider = provider,
                            ttsLatencyMs = 0L,
                            ttsFallbackReason = null,
                        )
                    }
                    return warmed.bytes
                }
            }
        }

        val started = android.os.SystemClock.elapsedRealtime()
        val mine = CompletableDeferred<ByteArray?>()
        val existing = synthInFlight.putIfAbsent(key, mine)
        if (existing != null) {
            // Chu so huu bi huy -> deferred loi bang SharedSynthCancelled (khong
            // phai CancellationException) nen ben cho chi mat doan nay, khong chet.
            return try {
                existing.await()
            } catch (_: SharedSynthCancelled) {
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                reportFailure(error, started)
                null
            }
        }

        try {
            val body = JSONObject()
                .put("text", text)
                .put("voice_id", voice)
                .put("speed", 1.0)
                .put("pitch", s.pitch.toDouble())
                .put("normalize", false)
            val bytes = ReadingEngine.synthesize(body.toString())
            synchronized(warmEpoch) {
                if (epoch != warmEpoch.get()) throw CancellationException("Cache đã bị xoá")
                audioCache.put(key, bytes)
            }
            mine.complete(bytes)
            val latency = android.os.SystemClock.elapsedRealtime() - started
            if (updateUi) _ui.update { state ->
                state.copy(ttsProvider = provider, ttsLatencyMs = latency, ttsFallbackReason = null)
            }
            return bytes
        } catch (cancelled: CancellationException) {
            mine.completeExceptionally(SharedSynthCancelled(cancelled))
            throw cancelled
        } catch (e: Exception) {
            mine.completeExceptionally(e)
            reportFailure(e, started)
            return null
        } finally {
            synchronized(synthInFlight) {
                if (synthInFlight[key] === mine) synthInFlight.remove(key)
            }
        }
    }

    private suspend fun preDecodePcm(index: Int, token: Int, bytes: ByteArray?) {
        if (bytes == null || token != playToken) return
        val key = synthKey(index)
        if (pcmCache.get(key) != null) return
        val decodeEpoch = warmEpoch.get()
        val decoded = withContext(pcmDecodeDispatcher) {
            if (token != playToken) null
            else PcmDecoder.decode(bytes, tailSilenceMs = 0)
        } ?: return
        synchronized(warmEpoch) {
            if (decodeEpoch == warmEpoch.get() && token == playToken) {
                pcmCache.put(key, decoded)
            }
        }
    }

    private fun prefetch(index: Int, token: Int, staggerMs: Long = 0L) {
        if (index < 0 || index >= s.sentences.size) return
        val key = synthKey(index)
        if (pcmCache.get(key) != null) return
        val cachedBytes = audioCache.get(key)
        if (cachedBytes == null && synthInFlight.containsKey(key)) return
        viewModelScope.launch(Dispatchers.IO) {
            if (cachedBytes != null) {
                preDecodePcm(index, token, cachedBytes)
                return@launch
            }
            // Stagger ngắn để câu đang phát (feeder gọi synth trực tiếp) giành
            // lane trước, prefetch không tạo backlog chắn đầu câu.
            if (staggerMs > 0L) delay(staggerMs)
            if (token != playToken) return@launch
            val bytes = synth(index)
            preDecodePcm(index, token, bytes)
        }
    }

    private fun prefetchWindow(
        startIndex: Int,
        token: Int,
        count: Int = PlaybackPrefetchPolicy.parallelPrefetchCount(s.selectedVoice),
        staggerMs: Long = 0L,
    ) {
        if (count <= 0) return
        val start = startIndex.coerceAtLeast(0)
        if (start >= s.sentences.size) return
        val end = minOf(s.sentences.lastIndex, start + count - 1)
        if (PlaybackPrefetchPolicy.isSerializedProvider(s.selectedVoice)) {
            serializedPrefetchJob?.cancel()
            serializedPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
                if (staggerMs > 0L) delay(staggerMs)
                for (i in start..end) {
                    if (token != playToken) return@launch
                    val key = synthKey(i)
                    if (pcmCache.get(key) != null) continue
                    val bytes = audioCache.get(key) ?: synth(i)
                    preDecodePcm(i, token, bytes)
                }
            }
            return
        }
        for (i in start..end) prefetch(i, token, staggerMs * (i - start + 1))
    }

    /**
     * Bat dau mot phien phat tai [index].
     *
     * [reuseToken] cho phep loadChapter() giao lai chinh token no vua cap thay vi
     * de speakFrom cap token moi - neu khong, moi prefetch ma loadChapter da khoi
     * dong deu bi vo hieu ngay tai khe chuyen chuong (Fix B).
     */
    private fun speakFrom(index: Int, reuseToken: Int? = null, fromAutoAdvance: Boolean = false) {
        if (s.isTextReader) return
        mediaSessionDismissed = false
        if (!requestAudioFocus(reuseExisting = fromAutoAdvance) && !fromAutoAdvance) {
            _ui.update { it.copy(isPlaying = false, isBuffering = false) }
            publishPlayback()
            return
        }
        pcmSpeakFrom(index, reuseToken)
    }

    // ---------- Single gapless PCM playback path ----------


    /**
     * Bat dau phien phat PCM tai [index].
     *
     * Duong PCM khong con khai niem "chuan bi player cho doan
     * ke tiep" va "ban giao". Chi co MOT AudioTrack chay lien tuc va mot feeder
     * nap PCM vao no, nen chuyen doan khong con la mot su kien co the tre.
     */
    private fun pcmSpeakFrom(index: Int, reuseToken: Int? = null) {
        if (reuseToken == null) {
            voiceSwitchJob?.cancel()
            voiceSwitchJob = null
        }
        restartOnResume = false
        pcmActive = true
        val token = reuseToken ?: ++playToken
        // Huy feeder cu va reset AudioTrack truoc khi bat dau phien moi.
        releasePlayer()
        if (index < 0 || index >= s.sentences.size) { onChapterEnd(); return }
        resetProgressClock(index)
        pcmEngine.setSpeed(s.speed.coerceIn(0.5f, 3.0f))
        pcmEngine.setVolume(s.playerVolume)
        val alreadyCached = pcmCache.get(synthKey(index)) != null
        _ui.update {
            it.copy(
                isPlaying = true,
                isBuffering = !alreadyCached,
                activeSentenceIndex = index,
                progress = progressFor(index),
                positionMs = positionMsFor(index),
            )
        }
        publishPlayback()
        pcmEngine.play()
        startPcmFeeder(index, token)
    }

    /**
     * Nap PCM cho engine theo thu tu, giu hang doi luon sau [pcmQueueDepth] doan.
     *
     * Feeder PCM giu san mot cua so cac doan tiep theo:
     * feeder chay lien tuc va tu chan lai khi hang doi day, nen do sau duong ong
     * KHONG BAO GIO tut ve 1 nhu loi cu.
     */
    private fun startPcmFeeder(startIndex: Int, token: Int) {
        feedJob?.cancel()
        val isSerializedProvider = PlaybackPrefetchPolicy.isSerializedProvider(s.selectedVoice)
        if (isSerializedProvider) {
            serializedPrefetchJob?.cancel()
            serializedPrefetchJob = null
        }
        feedJob = viewModelScope.launch(Dispatchers.IO) {
            var i = startIndex
            var failures = 0
            var submittedCount = 0
            val isSerializedExt = isSerializedProvider
            var nextWarmStarted = false
            while (isActive && token == playToken && i < s.sentences.size) {
                val queuedNow = pcmEngine.queued()
                // Với provider tuần tự (Android TTS / tiện ích tuần tự), chỉ warm chương kế
                // khi hàng đệm PCM đã đầy hoàn toàn để không tranh mutex với câu đang đọc.
                val shouldTriggerNextWarm = if (isSerializedExt) {
                    PlaybackPrefetchPolicy.shouldWarmSerializedNext(
                        voiceId = s.selectedVoice,
                        queued = queuedNow,
                        queueDepth = pcmQueueDepth,
                        hasNext = !adjacentChapterUrl(1).isNullOrBlank(),
                        alreadyStarted = nextWarmStarted,
                    )
                } else {
                    !nextWarmStarted && queuedNow >= minOf(pcmQueueDepth, 2)
                }
                if (shouldTriggerNextWarm) {
                    val nextUrl = adjacentChapterUrl(1)
                    if (!nextUrl.isNullOrBlank()) {
                        nextWarmStarted = if (isSerializedExt) {
                            warmSerializedNextAudio(nextUrl, token)
                        } else {
                            ensureNextChapterAudioWarmed(nextUrl)
                        }
                    }
                }
                if (queuedNow >= pcmQueueDepth) {
                    // Hàng đệm PCM đã đầy (6 câu): với provider tuần tự, tận dụng thời gian rảnh
                    // để nạp trước thêm vài câu vào pcmCache mà không cản feeder.
                    if (isSerializedExt && serializedPrefetchJob?.isActive != true && i < s.sentences.size) {
                        prefetchWindow(i, token, count = 3, staggerMs = 0L)
                    }
                    // Queue da du am thanh; ngu lau hon de nhường CPU cho UI/
                    // RenderThread ma van du xa nguong underrun.
                    delay(80)
                    continue
                }
                if (!isSerializedExt) {
                    prefetchWindow(i + 1, token, staggerMs = PlaybackPrefetchPolicy.PREFETCH_STAGGER_MS)
                }
                val decodeEpoch = warmEpoch.get()
                val decodeKey = synthKey(i)
                val cachedPcm = pcmCache.get(decodeKey)
                // CancellationException tu mot deferred dung chung (chu so huu
                // bi huy) khong duoc giet feeder: feeder con song thi coi nhu
                // doan nay that bai va di qua nhanh thu lai ben duoi.
                val bytes = if (cachedPcm != null) {
                    null
                } else {
                    try {
                        synth(i)
                    } catch (cancelled: CancellationException) {
                        if (isActive && token == playToken) null else throw cancelled
                    }
                }
                if (!isActive || token != playToken) return@launch
                val decoded = if (cachedPcm != null) {
                    cachedPcm
                } else if (bytes == null) {
                    null
                } else {
                    PcmDecoder.decode(bytes, tailSilenceMs = 0)?.also { pcm -> synchronized(warmEpoch) {
                        if (decodeEpoch == warmEpoch.get() && token == playToken) pcmCache.put(decodeKey, pcm)
                    } }
                }
                if (!isActive || token != playToken) return@launch
                val rawSentence = s.sentences.getOrNull(i).orEmpty()
                val hasSpeakable = rawSentence.any { it.isLetterOrDigit() }
                if (decoded == null && !hasSpeakable) {
                    // Cau chi toan ky tu phan cach (---, ***) khong co chu doc duoc: bo qua
                    // de khong lam chet cau dau hoac giua chuong.
                    failures = 0
                    i++
                    continue
                }
                if (decoded == null) {
                    failures++
                    // Không bỏ qua câu lỗi. Xóa file hỏng rồi thử lại chính câu đó;
                    // giữ nguyên câu 0 nếu bị lỗi, chỉ dừng hẳn khi thử lại liên tiếp không được.
                    audioCache.remove(synthKey(i))
                    pcmCache.remove(synthKey(i))
                    val why = s.ttsFallbackReason ?: TtsManager.lastError
                    if (!why.isNullOrBlank()) {
                        withContext(Dispatchers.Main) {
                            _ui.update { st -> st.copy(ttsFallbackReason = why) }
                        }
                    }
                    val failureLimit = 6
                    if (failures >= failureLimit) {
                        withContext(Dispatchers.Main) { onPcmFatal() }
                        return@launch
                    }
                    delay(minOf(5_000L, 800L * failures))
                    continue
                }
                failures = 0
                val tailPauseMs = SpeechAudioPolicy.tailSilenceMs(
                    s.sentences.getOrNull(i).orEmpty(),
                    isParagraphEnd = i in paragraphEndIndices,
                    voiceId = s.selectedVoice,
                )
                val exact = ((decoded.durationMs + tailPauseMs) / s.speed.coerceIn(0.5f, 3.0f))
                    .toLong().coerceAtLeast(1L)
                val at = i
                withContext(Dispatchers.Main) {
                    // chunkDurations la HashMap -> chi ghi tren main thread.
                    // Thoi luong nay la SO THAT (tinh tu so frame PCM + khoang nghi thuc),
                    // khong con la uoc luong theo so ky tu, nen thanh tien trinh khop that.
                    chunkDurations[at] = exact
                    offsetsDirty = true
                }
                pcmEngine.submit(at, decoded, tailSilenceMs = tailPauseMs)
                submittedCount++
                i++
            }
            // Nếu toàn bộ các câu còn lại từ startIndex chỉ là ký tự phân cách (---, ***)
            // nên không nộp được câu nào vào AudioTrack, kết thúc chương ngay để tránh treo buffering.
            if (isActive && token == playToken && i >= s.sentences.size &&
                submittedCount == 0 && pcmEngine.queued() == 0 && !pcmEngine.isRendering()
            ) {
                withContext(Dispatchers.Main) {
                    if (token == playToken && s.isPlaying) {
                        onChapterEnd()
                    }
                }
                return@launch
            }
            if (isActive && token == playToken && !nextWarmStarted) {
                val nextUrl = adjacentChapterUrl(1)
                var attempts = 0
                while (!nextWarmStarted && attempts < 20 &&
                    isActive && token == playToken && !nextUrl.isNullOrBlank()
                ) {
                    nextWarmStarted = if (isSerializedExt) {
                        warmSerializedNextAudio(nextUrl, token)
                    } else {
                        ensureNextChapterAudioWarmed(nextUrl)
                    }
                    if (!nextWarmStarted) delay(100L)
                    attempts++
                }
            }
        }
    }

    private fun onPcmChunkStarted(index: Int) {
        if (s.isTextReader) return
        if (index < 0 || index >= s.sentences.size) return
        if (stopAfterSentence && stopAfterSentenceAt >= 0 && index > stopAfterSentenceAt) {
            stopAfterSentence=false;stopAfterSentenceAt=-1;releasePlayer()
            _ui.update{it.copy(isPlaying=false,isBuffering=false,sleepMode=SleepMode.OFF)}
            publishPlayback();persistProgress();return
        }
        if (progressClockToken != playToken) resetProgressClock(index)
        progressFloorFraction = maxOf(progressFloorFraction, stableProgressFor(index))
        progressFloorMs = maxOf(progressFloorMs, positionMsFor(index))
        val liveDuration = maxOf(durationMsTotal(), progressFloorMs + 1L)
        _progressUi.value = PlaybackProgressState(
            progressFloorMs, liveDuration, progressFloorFraction,
        )
        _ui.update {
            it.copy(
                isBuffering = false,
                isPlaying = true,
                activeSentenceIndex = index,
                progress = progressFloorFraction,
                positionMs = progressFloorMs,
                durationMs = durationMsTotal(),
            )
        }
        publishPlayback()
        schedulePersist()
        maybeWarmNeighbors(index)
    }

    private fun hasRemainingSpeakableSentence(afterIndex: Int): Boolean {
        val sentences = s.sentences
        for (idx in (afterIndex + 1) until sentences.size) {
            if (sentences[idx].any { it.isLetterOrDigit() }) return true
        }
        return false
    }

    /** Engine da phat het buffer va hang doi rong. */
    private fun onPcmDrained(index: Int) {
        if (s.isTextReader) return
        if (index >= s.sentences.size - 1 || !hasRemainingSpeakableSentence(index)) {
            onChapterEnd()
            return
        }
        // Chua het chuong -> feeder khong theo kip (mang cham). Hien buffering roi
        // nap tiep, khong lam mat phien phat.
        _ui.update { it.copy(isBuffering = true) }
        publishPlayback()
        if (feedJob?.isActive != true) startPcmFeeder(index + 1, playToken)
    }

    private fun onPcmFatal() {
        if (s.isTextReader) return
        // Loi chi tu thi phai DUNG that: huy feeder (khong tong hop tiep vao
        // engine da hong) va pause+reset engine, neu khong tieng co the tu
        // song lai sau khi UI da bao dung.
        feedJob?.cancel()
        feedJob = null
        serializedPrefetchJob?.cancel()
        serializedPrefetchJob = null
        if (pcmActive) {
            pcmEngine.pause()
            pcmEngine.reset()
            pcmEngine.setVolume(s.playerVolume)
        }
        val detail = s.ttsFallbackReason
            ?: TtsManager.lastError?.takeIf { it.isNotBlank() }
            ?: "Không tạo được giọng đọc. Thử giọng Android (ngoại tuyến)."
        _ui.update {
            it.copy(
                isBuffering = false, isPlaying = false,
                errorMessage = detail,
                ttsFallbackReason = detail,
            )
        }
        publishPlayback()
    }

    /**
     * Fix C: quyet dinh khi nao warm hai chuong ke ben.
     *
     * Cu: chi warm o 2 doan CUOI chuong va chi khi bat autoNextChapter -> bam Next
     * giua chuong (truong hop pho bien nhat) khong he co gi duoc chuan bi truoc.
     * Moi: warm tu khoang 2/3 chuong, va warm chuong TRUOC ngay khi vao dau chuong
     * de nut Prev cung nhanh. Khong con phu thuoc autoNextChapter.
     */
    private fun maybeWarmNeighbors(index: Int) {
        if (!s.isPlaying) return
        val total = s.sentences.size
        if (total <= 0) return
        // Chuẩn bị chương kế ngay từ đầu chương (câu 0/1) và kiểm tra lại giữa/cuối chương
        // (phòng trường hợp lần tải trước đó gặp lỗi mạng hoặc TOC vừa tải xong).
        if (index <= 1 || index == total / 2 || index >= (total * 2) / 3) {
            warmNeighborChapters(preloadNextAudio = true)
        }
    }

    private fun warmNeighborChapters(preloadNextAudio: Boolean = s.isPlaying) {
        warmChapter(adjacentChapterUrl(1), preloadAudio = preloadNextAudio)
        warmChapter(adjacentChapterUrl(-1), preloadAudio = false)
    }

    /** Kiểm tra xem chương kế đã có sẵn audio cho giọng hiện tại chưa; nếu chưa thì kích hoạt warm. */
    private fun ensureNextChapterAudioWarmed(url: String): Boolean {
        val voice = s.selectedVoice
        val existing = warmedChapters[url]
        if (existing != null && existing.voice == voice &&
            (existing.bytes != null || existing.preloadedChunks.isNotEmpty())
        ) {
            return true
        }
        warmChapter(url, preloadAudio = true)
        return warmingUrls.contains(url)
    }

    private fun trimWarmedChaptersLocked(keepUrl: String, keepResolvedUrl: String) {
        if (warmedChapters.size <= 4) return
        val toRemove = warmedChapters.keys.filter { it != keepUrl && it != keepResolvedUrl }
        for (k in toRemove.take(warmedChapters.size - 2)) {
            warmedChapters.remove(k)
        }
    }

    /**
     * Nap truoc mot chuong o nen: tai san noi dung vao cache va tong hop + giai ma PCM
     * san toi da 4 cau doc duoc dau tien cua chuong ke tiep, ghi tang dan tung cau vao
     * audioCache/pcmCache ngay khi xong de chuyen chuong phat lien mach gan nhu 0ms delay.
     */
    private fun warmChapter(rawUrl: String?, preloadAudio: Boolean = true) {
        val url = rawUrl?.takeIf { it.isNotBlank() } ?: return
        val voice = s.selectedVoice
        val existing = warmedChapters[url]
        val hasMatchingAudio = existing != null &&
            existing.voice == voice &&
            (existing.bytes != null || existing.preloadedChunks.isNotEmpty())
        if (existing != null && (!preloadAudio || hasMatchingAudio)) return

        // Với provider TTS tuần tự (Android TTS / tiện ích tuần tự), chỉ giao warmSerializedNextAudio khi hàng đệm PCM đã đầy.
        if (existing != null && preloadAudio && PlaybackPrefetchPolicy.isSerializedProvider(voice)) {
            if (s.isPlaying && pcmEngine.queued() >= pcmQueueDepth) {
                warmSerializedNextAudio(url, playToken)
            }
            return
        }

        // Khac cu: co "dang warm" duoc GO RA trong finally, ke ca khi loi, nen mot
        // lan fetch that bai khong khoa vinh vien viec warm chuong nay.
        if (!warmingUrls.add(url)) return
        if (preloadAudio) {
            _ui.update { it.copy(prefetchStatus = "Đang chuẩn bị chương kế tiếp…") }
        }
        val epoch = warmEpoch.get()
        val storyId = s.activeStory?.id
        val extId = _ui.value.activeStory?.extensionId
        val pitch = s.pitch.toDouble()
        val cachedResponseJson = existing?.responseJson
        val task = viewModelScope.async(Dispatchers.IO, start = CoroutineStart.LAZY) {
            try {
                val responseJson = cachedResponseJson ?: run {
                    val epubRef = parseEpubRef(url)
                    if (epubRef != null) {
                        ReadingEngine.epubChapter(epubRef.first, epubRef.second)
                    } else {
                        ReadingEngine.chapter(url, extensionId = extId)
                    }
                }
                val res = JSONObject(responseJson)
                val content = res.optString("content", "")
                val chapterUrl = res.optString("chapter_url", url).ifBlank { url }
                val allChunks = if (preloadAudio) {
                    splitIntoChunks(content, voiceId = voice)
                } else {
                    splitIntoChunks(content, firstOnly = true, voiceId = voice)
                }
                val firstText = allChunks.firstOrNull()
                val firstIsParagraphEnd = SpeechAudioPolicy.isFirstChunkParagraphEnd(content, firstText.orEmpty())
                val preloaded = ArrayList<WarmedAudioChunk>(4)
                var firstBytes: ByteArray? = null
                var firstDecoded: DecodedPcm? = null

                // Lưu ngay nội dung chương vào cache để chuyển chương dùng tức thì không phải chờ TTS.
                val textReady = WarmedChapter(
                    chapterUrl = chapterUrl,
                    firstChunkText = firstText ?: "",
                    firstChunkParagraphEnd = firstIsParagraphEnd,
                    voice = voice,
                    bytes = null,
                    decoded = null,
                    responseJson = responseJson,
                    preloadedChunks = emptyList(),
                )
                synchronized(warmEpoch) {
                    if (epoch != warmEpoch.get()) return@async null
                    trimWarmedChaptersLocked(url, chapterUrl)
                    warmedChapters[url] = textReady
                    warmedChapters[chapterUrl] = textReady
                }

                // Các giọng chạy song song warm sẵn tối đa 4 câu đọc được đầu tiên của chương kế ngay tại đây,
                // lưu tăng dần vào audioCache/pcmCache ngay khi từng câu xong để không bao giờ bị hụt.
                if (preloadAudio && allChunks.isNotEmpty() &&
                    !PlaybackPrefetchPolicy.isSerializedProvider(voice)
                ) {
                    // Nhuong nhe 250ms de cau 0 cua chuong hien tai luon uu tien truoc.
                    delay(250L)
                    val scanLimit = minOf(allChunks.size, 8)
                    for (idx in 0 until scanLimit) {
                        if (preloaded.size >= 4) break
                        if (epoch != warmEpoch.get() || voice != s.selectedVoice) break
                        val chunkText = allChunks[idx]
                        val spoken = smartStore.applyPronunciation(chunkText, storyId)
                        if (spoken.isBlank() || !spoken.any { it.isLetterOrDigit() }) continue
                        val k = synthKeyFor(chapterUrl, idx, voice, chunkText)
                        val existingPcm = pcmCache.get(k)
                        val existingBytes = audioCache.get(k)
                        val bytes: ByteArray
                        val decoded: DecodedPcm?
                        if (existingBytes != null && existingPcm != null) {
                            bytes = existingBytes
                            decoded = existingPcm
                        } else {
                            val synthBytes = existingBytes ?: try {
                                val body = JSONObject()
                                    .put("text", spoken)
                                    .put("voice_id", voice)
                                    .put("speed", 1.0)
                                    .put("pitch", pitch)
                                    .put("normalize", false)
                                ReadingEngine.synthesize(body.toString())
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            } ?: continue
                            bytes = synthBytes
                            decoded = PcmDecoder.decode(bytes, tailSilenceMs = 0)
                        }
                        if (firstBytes == null) {
                            firstBytes = bytes
                            firstDecoded = decoded
                        }
                        val chunk = WarmedAudioChunk(idx, chunkText, bytes, decoded)
                        preloaded.add(chunk)
                        val snapshot = WarmedChapter(
                            chapterUrl = chapterUrl,
                            firstChunkText = firstText ?: "",
                            firstChunkParagraphEnd = firstIsParagraphEnd,
                            voice = voice,
                            bytes = firstBytes,
                            decoded = firstDecoded,
                            responseJson = responseJson,
                            preloadedChunks = preloaded.toList(),
                        )
                        synchronized(warmEpoch) {
                            if (epoch != warmEpoch.get()) return@async null
                            trimWarmedChaptersLocked(url, chapterUrl)
                            warmedChapters[url] = snapshot
                            warmedChapters[chapterUrl] = snapshot
                            audioCache.put(k, bytes)
                            decoded?.let { pcmCache.put(k, it) }
                        }
                    }
                }

                val warmed = WarmedChapter(
                    chapterUrl = chapterUrl,
                    firstChunkText = firstText ?: "",
                    firstChunkParagraphEnd = firstIsParagraphEnd,
                    voice = voice,
                    bytes = firstBytes,
                    decoded = firstDecoded,
                    responseJson = responseJson,
                    preloadedChunks = preloaded.toList(),
                )
                synchronized(warmEpoch) {
                    if (epoch != warmEpoch.get()) return@async null
                    trimWarmedChaptersLocked(url, chapterUrl)
                    warmedChapters[url] = warmed
                    warmedChapters[chapterUrl] = warmed
                }
                if (preloadAudio) {
                    _ui.update {
                        it.copy(
                            prefetchStatus = if (firstBytes != null) {
                                "Chương kế tiếp và audio đã sẵn sàng"
                            } else {
                                "Nội dung chương kế tiếp đã sẵn sàng"
                            },
                        )
                    }
                }
                warmed
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (epoch == warmEpoch.get() && preloadAudio) {
                    _ui.update { it.copy(prefetchStatus = "Tải trước thất bại; sẽ tải khi chuyển chương") }
                }
                null
            } finally {
                warmingUrls.remove(url)
                warmingTasks.remove(url)
            }
        }
        warmingTasks[url] = task
        task.start()
    }

    /**
     * Warm san toi da 4 cau doc duoc dau tien cua chuong ke cho tien ich TTS tuan tu
     * ngay khi hang dem PCM cua chuong hien tai dat >= 2 cau.
     * Ghi tang dan tung cau vao audioCache/pcmCache ngay khi giai ma xong de chuyen chuong
     * phat lien mach tu chuong 1 -> 2 -> 3 ... cho den khi nguoi dung dung nghe.
     */
    private fun warmSerializedNextAudio(rawUrl: String?, token: Int): Boolean {
        if (token != playToken) return false
        val url = rawUrl?.takeIf { it.isNotBlank() } ?: return false
        val voice = s.selectedVoice
        if (!PlaybackPrefetchPolicy.isSerializedProvider(voice)) return false
        val warm = warmedChapters[url] ?: run {
            warmChapter(url, preloadAudio = true)
            return false
        }
        if (warm.firstChunkText.isBlank()) return false
        if (warm.voice == voice && warm.bytes != null && warm.preloadedChunks.size >= 3) return true

        val requestKey = warmAudioKey(url, voice)
        val resolvedKey = warmAudioKey(warm.chapterUrl, voice)
        synchronized(warmAudioTasks) {
            if (warmAudioTasks[requestKey]?.isActive == true || warmAudioTasks[resolvedKey]?.isActive == true) {
                return true
            }
            if (warmAudioTasks.size > 16) {
                warmAudioTasks.entries.removeAll { !it.value.isActive }
            }
            val epoch = warmEpoch.get()
            val storyId = s.activeStory?.id
            val pitch = s.pitch.toDouble()
            val nextContent = runCatching { JSONObject(warm.responseJson).optString("content", "") }.getOrDefault("")
            val allNextChunks = if (nextContent.isNotBlank()) {
                splitIntoChunks(nextContent, voiceId = voice)
            } else {
                listOf(warm.firstChunkText)
            }
            val task = viewModelScope.async(Dispatchers.IO, start = CoroutineStart.LAZY) {
                try {
                    val preloaded = ArrayList<WarmedAudioChunk>(4)
                    var firstResult: WarmedAudio? = null
                    val scanLimit = minOf(allNextChunks.size, 8)
                    for (idx in 0 until scanLimit) {
                        if (preloaded.size >= 4) break
                        if (epoch != warmEpoch.get() || voice != s.selectedVoice) break
                        val chunkText = allNextChunks[idx]
                        val spoken = smartStore.applyPronunciation(chunkText, storyId)
                        if (spoken.isBlank() || !spoken.any { it.isLetterOrDigit() }) continue
                        val k = synthKeyFor(warm.chapterUrl, idx, voice, chunkText)
                        val existingBytes = audioCache.get(k)
                        val existingPcm = pcmCache.get(k)
                        val bytes: ByteArray
                        val decoded: DecodedPcm?
                        if (existingBytes != null && existingPcm != null) {
                            bytes = existingBytes
                            decoded = existingPcm
                        } else {
                            val synthBytes = existingBytes ?: try {
                                val body = JSONObject()
                                    .put("text", spoken)
                                    .put("voice_id", voice)
                                    .put("speed", 1.0)
                                    .put("pitch", pitch)
                                    .put("normalize", false)
                                ReadingEngine.synthesize(body.toString())
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            } ?: continue
                            bytes = synthBytes
                            decoded = PcmDecoder.decode(bytes, tailSilenceMs = 0)
                        }
                        if (firstResult == null) firstResult = WarmedAudio(bytes, decoded)
                        preloaded.add(WarmedAudioChunk(idx, chunkText, bytes, decoded))
                        val updated = warm.copy(
                            voice = voice,
                            bytes = firstResult?.bytes ?: warm.bytes,
                            decoded = firstResult?.decoded ?: warm.decoded,
                            preloadedChunks = preloaded.toList(),
                        )
                        synchronized(warmEpoch) {
                            if (epoch != warmEpoch.get()) return@async null
                            trimWarmedChaptersLocked(url, warm.chapterUrl)
                            warmedChapters[url] = updated
                            warmedChapters[warm.chapterUrl] = updated
                            audioCache.put(k, bytes)
                            decoded?.let { pcmCache.put(k, it) }
                        }
                    }
                    _ui.update {
                        it.copy(
                            prefetchStatus = if (firstResult != null) {
                                "Chương kế tiếp và audio đã sẵn sàng"
                            } else {
                                "Nội dung chương kế tiếp đã sẵn sàng"
                            },
                        )
                    }
                    firstResult
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    if (epoch != warmEpoch.get()) return@async null
                    _ui.update { it.copy(prefetchStatus = "Nội dung chương kế tiếp đã sẵn sàng") }
                    null
                } finally {
                    synchronized(warmAudioTasks) {
                        warmAudioTasks.remove(requestKey)
                        warmAudioTasks.remove(resolvedKey)
                    }
                }
            }
            warmAudioTasks[requestKey] = task
            warmAudioTasks[resolvedKey] = task
            task.start()
        }
        return true
    }

    private fun onChapterEnd() {
        if (s.isTextReader) return
        markCurrentChapter(completed = true)
        // "Dung o cuoi cau" dat o cau cuoi chuong khong bao gio kich hoat trong
        // onPcmChunkStarted (khong con cau nao sau do): phai chan o day, neu
        // khong nguong cu ro sang chuong ke va app phat tiep ca chuong sau.
        if (stopAfterSentence) {
            stopAfterSentence=false;stopAfterSentenceAt=-1;releasePlayer()
            _ui.update{it.copy(isPlaying=false,isBuffering=false,sleepMode=SleepMode.OFF)}
            publishPlayback();persistProgress();return
        }
        if (stopAfterChapter) {
            stopAfterChapter=false;releasePlayer()
            _ui.update{it.copy(isPlaying=false,isBuffering=false,progress=0f,positionMs=0L,activeSentenceIndex=0,sleepMode=SleepMode.OFF)}
            resetProgressClock(0)
            publishPlayback();persistProgress();return
        }
        if (s.loop) { speakFrom(0); return }
        val next = adjacentChapterUrl(1)
        if (s.autoNextChapter && !next.isNullOrBlank()) {
            loadChapter(next, autoPlay = true, chapterDelta = 1, fromAutoAdvance = true)
        } else if (s.autoNextChapter && s.activeStory?.sourceType != StorySourceType.EPUB) {
            resolveAdjacentChapterFromTocAndLoad(
                direction = 1,
                autoPlayOverride = true,
                fromAutoAdvance = true,
            )
        } else {
            finishPlaybackAtChapterEnd()
        }
    }

    private fun startPositionTicker() {
        progressJob = viewModelScope.launch {
            var idleStallTicks = 0
            while (isActive) {
                // 10 Hz is smooth enough visually; only the tiny progress leaves
                // collect these updates.
                // Khi pause, ha tan suat danh thuc 5 lan de tiet kiem CPU/pin va
                // tranh tranh lich voi RenderThread tren Android 16.
                delay(if (s.isPlaying) 120 else 800)
                val storyId = s.activeStory?.takeUnless { it.isComic }?.id
                val renderFrame = if (s.isPlaying && pcmActive) pcmEngine.renderedFramePosition() else null
                if (storyId != null && renderFrame != null) {
                    listeningTime.sample(storyId, playToken, renderFrame)
                } else {
                    listeningTime.pause()
                }
                if (!s.isPlaying) {
                    idleStallTicks = 0
                    continue
                }
                try {
                    if (!pcmActive || !pcmEngine.isRendering()) {
                        // Watchdog chống treo im lặng cuối chương / sau khi lỡ callback onDrained.
                        if (!s.isBuffering && pcmActive && feedJob?.isActive != true &&
                            chapterLoadJob?.isActive != true && pcmEngine.queued() == 0 &&
                            s.sentences.isNotEmpty()
                        ) {
                            idleStallTicks++
                            if (idleStallTicks >= 20) {
                                idleStallTicks = 0
                                val curIdx = s.activeSentenceIndex.coerceIn(0, s.sentences.lastIndex)
                                onPcmDrained(curIdx)
                            }
                        } else {
                            idleStallTicks = 0
                        }
                        continue
                    }
                    idleStallTicks = 0
                    val within = pcmEngine.withinChunkMs()
                    val index = s.activeSentenceIndex
                    if (progressClockToken != playToken) resetProgressClock(index)
                    val rawPos = positionMsFor(index, within)
                    val rawFraction = stableProgressFor(index, within)
                    val pos = maxOf(rawPos, progressFloorMs)
                    val frac = maxOf(rawFraction, progressFloorFraction)
                    progressFloorMs = pos
                    progressFloorFraction = frac
                    val dur = maxOf(durationMsTotal(), pos + 1L)
                    _progressUi.value = PlaybackProgressState(pos, dur, frac)
                    // Throttle (fix C1 hot path): the entire UiState is emitted here, so
                    // every screen recomposes on each emission. Skip when nothing the user
                    // can see changed — the clock ticks per second, the bar per ~0.5%.
                    val posSec = pos / 1000L
                    val fracBucket = (frac * 200f).toInt()
                    // Heavy UiState/media path only every 2s. Seek bar already has progressUi.
                    if (posSec == lastTickPosSec || posSec % 2L != 0L) continue
                    lastTickPosSec = posSec
                    lastTickFracBucket = fracBucket
                    // Single emission per visible change (fix M1): fold the media-notification
                    // metadata into the SAME update instead of a second publishPlayback() pass.
                    // Root fix for C1: do NOT copy activeStory here every tick. That churn used
                    // to invalidate the whole UiState (and every tab screen) each second. The
                    // enriched story is rebuilt from positionMs/progress at save time, so
                    // persisted progress is unaffected.
                    _ui.update { current ->
                        current.copy(
                            positionMs = pos,
                            durationMs = dur,
                            progress = frac,
                            playback = current.playback.copy(
                                positionMs = pos,
                                durationMs = dur.coerceAtLeast(1L),
                            ),
                        )
                    }
                    // Cập nhật trực tiếp tiến độ vào ReadingPlaybackService đang chạy trong cùng
                    // tiến trình (không gọi startService() mỗi 2 giây khi ở nền).
                    if (!ReadingPlaybackService.updatePositionIfRunning(pos, dur, s.isPlaying, s.isBuffering)) {
                        syncPlaybackService(s.playback)
                    }
                } catch (_: Exception) {}
            }
        }
    }

    private fun seekToMediaPosition(positionMs: Long) {
        val duration = maxOf(s.durationMs, _progressUi.value.durationMs, 1L)
        seekTo(positionMs.coerceIn(0L, duration).toFloat() / duration.toFloat())
    }

    fun seekTo(ratio: Float) {
        val r = ratio.coerceIn(0f, 1f)
        if (s.sentences.isEmpty()) return
        seekToSentence(indexForRatio(r))
    }

    /** Anh xa ti le THOI GIAN -> cau bang tong tien to chunkOffsets (cung mot
     *  thang do voi positionMs/durationMs), khong phai ti le theo so cau. */
    private fun indexForRatio(r: Float): Int {
        val size = s.sentences.size
        val total = durationMsTotal()
        if (total <= 0L) return (r * size).toInt().coerceIn(0, size - 1)
        val target = (r * total.toDouble()).toLong()
        var lo = 0
        var hi = size - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (chunkOffsets[mid] <= target) lo = mid else hi = mid - 1
        }
        return lo
    }

    fun seekToSentence(target: Int) {
        if (s.isTextReader) return
        val size = s.sentences.size
        if (size == 0) return
        val idx = target.coerceIn(0, size - 1)
        if (s.isPlaying) speakFrom(idx)
        else {
            restartOnResume = true
            val pos = positionMsFor(idx)
            val frac = progressFor(idx)
            _ui.update {
                it.copy(
                    activeSentenceIndex = idx,
                    progress = frac,
                    positionMs = pos,
                )
            }
            resetProgressClock(idx)
            publishPlayback()
        }
    }

    fun replay() {
        if (s.isPlaying) speakFrom(0)
        else {
            restartOnResume = true
            _ui.update { it.copy(activeSentenceIndex = 0, progress = 0f, positionMs = 0L) }
            resetProgressClock(0)
        }
    }

    /** Nhay chinh xac theo cau, dung cho menu ba cham va mini-player Loi truyen. */
    fun skipSentence(delta: Int) {
        val count = s.sentences.size
        if (count <= 0 || delta == 0) return
        val target = (s.activeSentenceIndex + delta).coerceIn(0, count - 1)
        seekToSentence(target)
    }

    fun toggleLoop() = _ui.update { it.copy(loop = !it.loop) }

    fun setSpeed(v: Float, closeSheet: Boolean = false) {
        val newSpeed = v.coerceIn(0.5f, 3.0f)
        _ui.update { current ->
            current.copy(
                speed = newSpeed,
                sheet = if (closeSheet) null else current.sheet,
                durationMs = estimateChapterDuration(current.sentences, newSpeed),
            )
        }
        chunkDurations.clear()
        offsetsDirty = true
        // AudioTrack doi toc do duoc NGAY GIUA DONG PHAT, khong gian doan - day la
        // ly do duong PCM lien mach o moi toc do, khong chi 1.0x.
        if (pcmActive) pcmEngine.setSpeed(newSpeed)
        if (s.voiceProfileEnabled) s.activeStory?.id?.let { smartStore.saveProfile(it, s.selectedVoice, newSpeed) }
        persist()
        publishPlayback()
    }

    private fun estimateChapterDuration(sentences: List<String>, speed: Float): Long =
        sentences.sumOf { sentence -> estimateDurationMs(sentence, speed) }

    /** Chuẩn bị cả MP3 và PCM cho một giọng nhưng chưa đụng vào AudioTrack hiện tại. */
    private suspend fun prepareVoiceChunk(index: Int, voice: String, chapter: String): Boolean {
        val epoch = warmEpoch.get()
        if (chapter != chapterSig || index !in s.sentences.indices) return false
        val key = synthKeyFor(chapter, index, voice, s.sentences.getOrNull(index).orEmpty())
        if (pcmCache.get(key) != null) return true
        val bytes = synthesizeForVoice(index, voice, updateUi = false) ?: return false
        if (chapter != chapterSig) return false
        val decoded = PcmDecoder.decode(bytes, tailSilenceMs = 0)
        if (decoded == null) {
            audioCache.remove(key)
            return false
        }
        synchronized(warmEpoch) {
            if (epoch != warmEpoch.get() || chapter != chapterSig) return false
            pcmCache.put(key, decoded)
        }
        return true
    }

    private fun commitVoiceSelection(
        id: String,
        isPlayingAfter: Boolean,
        isBufferingAfter: Boolean,
        status: String?,
    ) {
        _ui.update {
            it.copy(
                selectedVoice = id,
                sheet = null,
                isPlaying = isPlayingAfter,
                isBuffering = isBufferingAfter,
                prefetchStatus = status,
                errorMessage = null,
            )
        }
        // Xoá cache chương kế đã warm bằng giọng cũ để tải ngầm lại bằng giọng mới.
        synchronized(warmEpoch) {
            val staleKeys = warmedChapters.entries
                .filter { it.value.voice != id }
                .map { it.key }
            staleKeys.forEach { warmedChapters.remove(it) }
        }
        if (s.voiceProfileEnabled) {
            s.activeStory?.id?.let { smartStore.saveProfile(it, id, s.speed) }
        }
        persist()
        publishPlayback()
    }

    /**
     * Quy tắc đổi giọng ổn định:
     * 1. Dừng audio hiện tại và hủy mọi feeder/prefetch của giọng cũ ngay lập tức.
     * 2. Tải + giải mã xong giọng mới cho câu hiện tại (có thử lại 1 lần nếu lỗi tạm thời).
     * 3. Chỉ khi giọng mới đã sẵn sàng trong bộ đệm PCM mới bắt đầu phát lại.
     */
    fun setVoice(rawId: String) {
        val id = TtsVoicePolicy.migrate(rawId)
        if (id == s.selectedVoice) {
            _ui.update { it.copy(sheet = null) }
            return
        }

        // Bước 1: Dừng toàn bộ luồng đổi giọng/âm lượng cũ và dừng hẳn audio hiện tại.
        voiceSwitchJob?.cancel()
        voiceSwitchJob = null
        if (pcmActive) pcmEngine.setVolume(s.playerVolume)

        val wasPlaying = s.isPlaying
        val chapter = chapterSig
        val sentences = s.sentences

        val token = ++playToken
        releasePlayer()
        restartOnResume = true

        // Nếu không đang phát hoặc chưa có nội dung: chỉ cập nhật giọng mới và giữ trạng thái dừng.
        if (!wasPlaying || sentences.isEmpty() || chapter.isBlank()) {
            commitVoiceSelection(
                id = id,
                isPlayingAfter = false,
                isBufferingAfter = false,
                status = null,
            )
            if (chapter.isNotBlank()) {
                warmNeighborChapters()
            }
            return
        }

        // Tìm câu đọc được đầu tiên từ vị trí hiện tại (bỏ qua dòng phân cách ---, ***).
        var targetIndex = s.activeSentenceIndex.coerceIn(0, sentences.lastIndex)
        while (targetIndex < sentences.size && !sentences[targetIndex].any { it.isLetterOrDigit() }) {
            targetIndex++
        }
        if (targetIndex >= sentences.size) {
            commitVoiceSelection(
                id = id,
                isPlayingAfter = false,
                isBufferingAfter = false,
                status = null,
            )
            return
        }

        // Cập nhật sang giọng mới ngay ở trạng thái đang tải (audio đã dừng).
        commitVoiceSelection(
            id = id,
            isPlayingAfter = true,
            isBufferingAfter = true,
            status = "Đang tải giọng mới…",
        )

        // Bước 2: Load giọng mới xong hoàn toàn rồi mới phát ở Bước 3.
        voiceSwitchJob = viewModelScope.launch(Dispatchers.IO) {
            var prepared = prepareVoiceChunk(targetIndex, id, chapter)
            if (!prepared && isActive && token == playToken && chapter == chapterSig) {
                delay(250L)
                if (isActive && token == playToken && chapter == chapterSig) {
                    prepared = prepareVoiceChunk(targetIndex, id, chapter)
                }
            }
            if (!isActive || token != playToken || chapter != chapterSig) return@launch

            if (!prepared) {
                withContext(Dispatchers.Main) {
                    if (token != playToken || chapter != chapterSig) return@withContext
                    val detail = TtsManager.lastError?.takeIf { it.isNotBlank() }
                        ?: "Không tải được giọng mới"
                    restartOnResume = true
                    _ui.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            prefetchStatus = null,
                            errorMessage = detail,
                        )
                    }
                    publishPlayback()
                }
                return@launch
            }

            // Bước 3: Giọng mới đã load xong PCM -> bắt đầu phát từ đúng câu mục tiêu.
            withContext(Dispatchers.Main) {
                if (token != playToken || chapter != chapterSig || !s.isPlaying) return@withContext
                _ui.update { it.copy(prefetchStatus = null, errorMessage = null) }
                pcmEngine.setVolume(s.playerVolume)
                speakFrom(targetIndex, reuseToken = token, fromAutoAdvance = true)
                warmNeighborChapters()
            }
        }
    }

    fun openSheet(name: String?) {
        val next = if (s.sheet == name) null else name
        _ui.update { it.copy(sheet = next) }
        if (next == "voice") {
            viewModelScope.launch(Dispatchers.IO) {
                val before = TtsManager.getAllVoices().size
                runCatching { TtsManager.refreshAndroidVoices(1_500L) }
                if (TtsManager.getAllVoices().size != before) {
                    withContext(Dispatchers.Main) { loadVoices() }
                }
            }
        }
    }
    fun setComicPageIndex(index: Int) {
        val images = s.comicImages
        if (images.isEmpty()) return
        val clamped = index.coerceIn(0, images.lastIndex)
        val prog = if (images.size <= 1) 1f else clamped.toFloat() / images.lastIndex.toFloat()
        val updatedStory = s.activeStory?.copy(
            sentenceIndex = clamped,
            sentenceCount = images.size,
            progress = prog,
        )
        _ui.update {
            it.copy(
                comicPageIndex = clamped,
                activeSentenceIndex = clamped,
                progress = prog,
                activeStory = updatedStory ?: it.activeStory,
            )
        }
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(800L)
            persistProgress()
        }
    }

    fun reloadCurrentComicChapter() {
        val story = s.activeStory ?: return
        val url = story.chapterUrl?.takeIf { it.isNotBlank() } ?: return
        loadChapter(
            url = url,
            autoPlay = false,
            baseStory = story,
            resumeSentence = s.comicPageIndex,
            chapterNumberHint = s.chapterNumber,
        )
    }

    fun setComicReadingMode(mode: com.novel.book.app.model.ComicReadingMode) {
        _ui.update { it.copy(comicReadingMode = mode) }
        persist()
    }

    fun setComicScaleMode(mode: com.novel.book.app.model.ComicImageScaleMode) {
        _ui.update { it.copy(comicScaleMode = mode) }
        persist()
    }

    fun setComicDimNightImages(enabled: Boolean) {
        _ui.update { it.copy(comicDimNightImages = enabled) }
        persist()
    }

    fun setComicKeepScreenOn(enabled: Boolean) {
        _ui.update { it.copy(comicKeepScreenOn = enabled) }
        persist()
    }

    fun setComicHideStatusBar(enabled: Boolean) {
        _ui.update { it.copy(comicHideStatusBar = enabled) }
        persist()
    }

    fun setComicShowProgress(enabled: Boolean) {
        _ui.update { it.copy(comicShowProgress = enabled) }
        persist()
    }

    fun setComicDoubleTapZoom(enabled: Boolean) {
        _ui.update { it.copy(comicDoubleTapZoom = enabled) }
        persist()
    }

    fun setComicAutoScrollSpeed(speed: Float) {
        _ui.update { it.copy(comicAutoScrollSpeed = speed.coerceIn(0.4f, 3.0f)) }
        persist()
    }

    fun setComicBrightness(brightness: Float) {
        val normalized = if (brightness < 0f) -1f else brightness.coerceIn(0.05f, 1.0f)
        _ui.update { it.copy(comicBrightness = normalized) }
        persist()
    }

    fun setComicOrientation(orientation: com.novel.book.app.model.ComicScreenOrientation) {
        _ui.update { it.copy(comicOrientation = orientation) }
        persist()
    }

    fun setComicImageSpacingDp(dp: Int) {
        _ui.update { it.copy(comicImageSpacingDp = dp.coerceIn(0, 24)) }
        persist()
    }

    fun closeSheet() = _ui.update { it.copy(sheet = null) }
    fun clearError() = _ui.update { it.copy(errorMessage = null) }

    /** Generate and play a short sample without changing the selected story voice. */
    fun previewVoice(voiceId: String) = previewVoice(voiceId, 1f)

    internal fun previewVoice(voiceId: String, speed: Float) = previewVoice(voiceId, speed, null)

    internal fun previewVoice(voiceId: String, feedback: (String, Boolean) -> Unit) =
        previewVoice(voiceId, 1f, feedback)

    private fun previewVoice(voiceId: String, speed: Float, feedback: ((String, Boolean) -> Unit)?) {
        voicePreviewJob?.cancel()
        _ui.update { it.copy(voiceActionStatus = null) }
        voicePreviewJob = viewModelScope.launch(Dispatchers.IO) {
            val bytes = try {
                TtsManager.synthesize("Xin chào, đây là giọng đọc thử của NovelBook.", voiceId, speed.coerceIn(0.5f, 3f).toDouble(), 1.0)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (bytes == null || bytes.isEmpty()) {
                val message = TtsManager.lastError ?: "Không tạo được audio nghe thử"
                _ui.update { it.copy(voiceActionStatus = message) }
                feedback?.invoke(message, true)
                return@launch
            }
            withContext(Dispatchers.Main) {
                playVoicePreview(feedback) { player -> player.setDataSource(ByteArrayMediaDataSource(bytes)) }
            }
        }
    }

    fun previewVoiceModel(url: String) = previewVoiceModel(url, null)

    internal fun previewVoiceModel(url: String, feedback: ((String, Boolean) -> Unit)?) {
        voicePreviewJob?.cancel()
        _ui.update { it.copy(voiceActionStatus = null) }
        playVoicePreview(feedback) { it.setDataSource(url) }
    }

    private fun playVoicePreview(feedback: ((String, Boolean) -> Unit)?, setSource: (MediaPlayer) -> Unit) {
        if (s.isPlaying) pause()
        voicePreviewPlayer?.release()
        voicePreviewPlayer = null
        runCatching {
            val player = MediaPlayer()
            voicePreviewPlayer = player
            setSource(player)
            player.setOnPreparedListener { if (voicePreviewPlayer === it) it.start() }
            player.setOnCompletionListener {
                it.release()
                if (voicePreviewPlayer === it) voicePreviewPlayer = null
            }
            player.setOnErrorListener { failed, _, _ ->
                failed.release()
                if (voicePreviewPlayer === failed) {
                    voicePreviewPlayer = null
                    val message = "Không phát được mẫu giọng"
                    _ui.update { it.copy(voiceActionStatus = message) }
                    feedback?.invoke(message, true)
                }
                true
            }
            player.prepareAsync()
        }.onFailure {
            voicePreviewPlayer?.release()
            voicePreviewPlayer = null
            val message = "Không phát được mẫu giọng: ${it.message}"
            _ui.update { state -> state.copy(voiceActionStatus = message) }
            feedback?.invoke(message, true)
        }
    }

    // ---------- settings ----------
    fun setUiTheme(t: UiTheme) {
        _ui.update { it.copy(uiTheme = t) }
        persist()
    }
    fun setColorMode(mode: ColorMode) {
        _ui.update { it.copy(colorMode = mode, monetTheme = mode != ColorMode.MIUIX_DEFAULT) }
        persist()
    }
    @Deprecated("Use setColorMode") fun toggleMonet() {
        val next = if (s.colorMode == ColorMode.CUSTOM_SEED) ColorMode.SYSTEM_WALLPAPER else ColorMode.CUSTOM_SEED
        setColorMode(next)
    }
    fun setSeed(name: String) {
        _ui.update { it.copy(monetSeed = name, colorMode = ColorMode.CUSTOM_SEED, monetTheme = true) }
        persist()
    }
    fun setFrameRateMode(mode: FrameRateMode) {
        _ui.update { it.copy(frameRateMode = mode) }
        persist()
    }
    fun setHapticEnabled(enabled: Boolean) {
        _ui.update { it.copy(hapticEnabled = enabled) }
        persist()
    }
    fun setHapticIntensity(value: Int) {
        _ui.update { it.copy(hapticIntensity = value.coerceIn(1, 100)) }
        persist()
    }
    fun setKaraokeFont(px: Int) { _ui.update { it.copy(karaokeFontSize = px.coerceIn(14, 48)) }; persist() }
    fun setPlayerVolume(value: Float) {
        val volume = value.coerceIn(0f, 1f)
        _ui.update { it.copy(playerVolume = volume) }
        if (pcmActive) {
                        val effective = if (sleepSeconds in 1..30) volume * sleepSeconds / 30f else volume
            pcmEngine.setVolume(effective)
        }
        persist()
    }

    fun setPlayerBlurLive(value: Int) {
        val v = value.coerceIn(0, 60)
        if (s.playerBlur == v) return
        _ui.update { it.copy(playerBlur = v) }
    }
    fun setPlayerBlur(value: Int) {
        val v = value.coerceIn(0, 60)
        _ui.update { it.copy(playerBlur = v) }
        persist()
    }
    fun setAppBlur(value: Int) {
        val v = value.coerceIn(0, 32)
        _ui.update {
            val resumeDp = (v.takeIf { it > 0 } ?: it.appBlur.takeIf { level -> level > 0 }
                ?: it.miuixAppearance.globalBlurResumeDp).coerceIn(1, 32)
            it.copy(appBlur = v, miuixAppearance = it.miuixAppearance.copy(globalBlurResumeDp = resumeDp))
        }
        persist()
    }
    fun toggleVoiceProfile() { _ui.update { it.copy(voiceProfileEnabled=!it.voiceProfileEnabled) }; persist() }

    /** Danh sach nguon giong cho man Cai dat: ten, so giong, da cau hinh chua, dang bat/tat. */
    private fun refreshTtsSources() {
        val disabled = s.disabledTtsSources
        val infos = try { TtsManager.providerInfo() } catch (_: Exception) { emptyList() }
        val byKey = infos.associateBy { it.key.lowercase() }
        val catalog = listOf(
            "exttts" to "Tiện ích TTS",
            "piper" to "Piper",
            "vifast" to "ViFast",
            "vieneu" to "VieNeu",
            "vieneu_nano" to "VieNeu Nano",
            "supertonic" to "Supertonic",
            "korva" to "Korva",
            "android" to "Android TTS",
        )
        val rows = catalog.map { (key, name) ->
            val info = byKey[key]
            TtsSourceUi(
                key = key,
                name = info?.name?.takeIf { it.isNotBlank() && it != key } ?: name,
                voices = info?.voices ?: 0,
                configured = info?.configured ?: true,
                enabled = key !in disabled,
            )
        }
        _ui.update { it.copy(ttsSources = rows) }
    }

    /**
     * Bat/tat mot nguon giong doc. Tat nguon se an het giong cua nguon do khoi
     * danh sach chon giong va chan tong hop bang nguon do; giong dang chon
     * thuoc nguon vua tat thi tu chuyen sang giong cua nguon con bat.
     * Khong cho tat nguon cuoi cung con bat.
     */
    fun toggleTtsSource(key: String, enabled: Boolean) {
        val k = key.lowercase()
        val current = s.disabledTtsSources
        val next = if (enabled) current - k else current + k
        if (next == current) return
        if (!enabled) {
            val allKeys = s.ttsSources.map { it.key }.ifEmpty {
                listOf("exttts", "android")
            }
            if ((allKeys - next).isEmpty()) {
                _ui.update { it.copy(errorMessage = "Phải bật ít nhất một nguồn giọng đọc") }
                return
            }
        }
        _ui.update { it.copy(disabledTtsSources = next) }
        TtsManager.setDisabledProviders(next)
        persist()
        loadVoices()
        refreshTtsSources()
        val selectedIsDisabled = if (s.selectedVoice.startsWith("novelbook:")) {
            val modelId = s.selectedVoice.substringAfter(':').substringBefore(':')
            com.novel.book.app.engine.speech.NovelBookTtsRuntime.engineTypeForModel(modelId)?.lowercase() == k || k == "novelbook"
        } else {
            s.selectedVoice.substringBefore(':').lowercase() == k
        }
        if (!enabled && selectedIsDisabled) {
            val fallback = firstEnabledVoiceKey(next)
            if (fallback != null && fallback != s.selectedVoice) setVoice(fallback)
        }
    }

    private fun firstEnabledVoiceKey(disabled: Set<String>): String? {
        return try {
            TtsManager.getAllVoices().firstOrNull()
                ?.get("voice_id")?.jsonPrimitive?.contentOrNull
        } catch (_: Exception) { null }
            ?: if ("android" !in disabled) TtsManager.DEFAULT_VOICE else null
    }
    fun setContentLanguage(value: String) {
        _ui.update { it.copy(contentLanguage = value) }
        ReadingPreferences.update(value, s.contentExtractionMode)
        audioCache.clear()
        pcmCache.clear()
        persist()
    }
    fun setContentExtractionMode(value: String) {
        _ui.update { it.copy(contentExtractionMode = value) }
        ReadingPreferences.update(s.contentLanguage, value)
        persist()
    }
    fun addPronunciation(from:String,to:String,onlyCurrent:Boolean) {
        val sid=if(onlyCurrent)s.activeStory?.id else null
        _ui.update { it.copy(pronunciationRules=smartStore.addRule(from,to,sid)) }
        audioCache.clear()
        pcmCache.clear()
    }
    fun removePronunciation(id:String) { _ui.update { it.copy(pronunciationRules=smartStore.removeRule(id)) }; audioCache.clear(); pcmCache.clear() }
    fun updatePronunciation(id: String, from: String, to: String, onlyCurrent: Boolean) {
        smartStore.removeRule(id)
        val sid = if (onlyCurrent) s.activeStory?.id else null
        _ui.update { it.copy(pronunciationRules = smartStore.addRule(from, to, sid)) }
        audioCache.clear(); pcmCache.clear()
    }
    fun exportPronunciationRulesJson(): String = smartStore.exportJson().optJSONArray("pronunciation")?.toString(2) ?: "[]"
    fun importPronunciationRulesJson(raw: String): Int {
        val arr = org.json.JSONArray(raw)
        var added = 0
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val from = item.optString("from", "").trim()
            val to = item.optString("to", "").trim()
            val sid = item.optString("storyId", "").takeIf { it.isNotBlank() }
            if (from.isNotBlank() && to.isNotBlank()) {
                smartStore.addRule(from, to, sid)
                added++
            }
        }
        _ui.update { it.copy(pronunciationRules = smartStore.rules()) }
        audioCache.clear(); pcmCache.clear()
        return added
    }
    fun exportBackupJson(): String = JSONObject()
        .put("format", 3)
        .put("store", JSONObject(Store.exportBackup()))
        .put("features", smartStore.exportJson())
        .put(
            "settings",
            JSONObject()
                .put("voice", s.selectedVoice)
                .put("playerBlur", s.playerBlur)
                .put("appBlur", s.appBlur)
                .put("miuixAppearance", s.miuixAppearance.toJson())
                .put("volume", s.playerVolume)
                .put("pitch", s.pitch)
                .put("speed", s.speed)
                .put("uiStyle", s.uiStyle.id)
                .put("taskbarStyle", s.taskbarStyle.id)
                .put("amoledDark", s.amoledDark)
                .put("playerLayoutStyle", s.playerLayoutStyle.id)
                .put("playerSeekStyle", s.playerSeekStyle.id)
                .put("playerBackdropStyle", s.playerBackdropStyle.id)
                .put("dynamicFlowColorMode", s.dynamicFlowColorMode.id)
                .put("voiceProfile", s.voiceProfileEnabled)
                .put("contentLanguage", s.contentLanguage)
                .put("contentExtractionMode", s.contentExtractionMode),
        )
        .toString(2)
    suspend fun importBackupJsonSuspend(raw: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val o = JSONObject(raw)
            Store.importBackup(o.getJSONObject("store").toString())
            smartStore.importJson(o.optJSONObject("features") ?: JSONObject())
            val set = o.optJSONObject("settings")
            _ui.update { cur ->
                val rawImportedVoice = set?.optString("voice", cur.selectedVoice) ?: cur.selectedVoice
                val safeVoice = availableSavedVoice(rawImportedVoice)
                val appearanceJson = set?.optJSONObject("miuixAppearance")
                val appearance = appearanceJson?.let { MiuixAppearance.fromJson(it) } ?: cur.miuixAppearance
                val appBlur = restoreLegacyGlobalBlurDp(
                    set?.optInt("appBlur", cur.appBlur) ?: cur.appBlur,
                    appearance.backdropBlur.takeIf { set?.has("appBlur") == true && appearanceJson != null },
                    appearanceJson?.has(GLOBAL_BLUR_RESUME_KEY) == true,
                )
                cur.copy(
                    selectedVoice = safeVoice,
                    playerBlur = (set?.optInt("playerBlur", cur.playerBlur) ?: cur.playerBlur).coerceIn(0, 60),
                    appBlur = appBlur,
                    miuixAppearance = appearance,
                    playerVolume = (set?.optDouble("volume", cur.playerVolume.toDouble())?.toFloat() ?: cur.playerVolume).coerceIn(0f, 1f),
                    pitch = (set?.optDouble("pitch", cur.pitch.toDouble())?.toFloat() ?: cur.pitch).coerceIn(0.5f, 2.0f),
                    speed = (set?.optDouble("speed", cur.speed.toDouble())?.toFloat() ?: cur.speed).coerceIn(0.5f, 3.0f),
                    uiStyle = if (set != null && set.has("uiStyle")) UiStyle.fromId(set.optString("uiStyle")) else cur.uiStyle,
                    taskbarStyle = if (set != null && set.has("taskbarStyle")) TaskbarStyle.fromId(set.optString("taskbarStyle")) else cur.taskbarStyle,
                    amoledDark = set?.optBoolean("amoledDark", cur.amoledDark) ?: cur.amoledDark,
                    playerLayoutStyle = if (set != null && set.has("playerLayoutStyle")) PlayerLayoutStyle.fromId(set.optString("playerLayoutStyle")) else cur.playerLayoutStyle,
                    playerSeekStyle = if (set != null && set.has("playerSeekStyle")) PlayerSeekStyle.fromId(set.optString("playerSeekStyle")) else cur.playerSeekStyle,
                    playerBackdropStyle = set?.optString("playerBackdropStyle", cur.playerBackdropStyle.id)
                        ?.let { PlayerBackdropStyle.fromId(it) } ?: cur.playerBackdropStyle,
                    dynamicFlowColorMode = set?.optString("dynamicFlowColorMode", cur.dynamicFlowColorMode.id)
                        ?.let { DynamicFlowColorMode.fromId(it) } ?: cur.dynamicFlowColorMode,
                    voiceProfileEnabled = set?.optBoolean("voiceProfile", cur.voiceProfileEnabled) ?: cur.voiceProfileEnabled,
                    contentLanguage = set?.optString("contentLanguage", cur.contentLanguage) ?: cur.contentLanguage,
                    contentExtractionMode = set?.optString("contentExtractionMode", cur.contentExtractionMode) ?: cur.contentExtractionMode,
                    pronunciationRules = smartStore.rules(),
                )
            }
            if (pcmActive) {
                pcmEngine.setVolume(s.playerVolume)
                pcmEngine.setSpeed(s.speed)
            }
            ReadingPreferences.update(s.contentLanguage, s.contentExtractionMode)
            persist()
            refreshCollections()
        }
    }
    fun importBackupJson(raw: String) {
        viewModelScope.launch {
            importBackupJsonSuspend(raw)
                .onSuccess { postReaderNotice("Đã khôi phục dữ liệu từ tệp") }
                .onFailure { postReaderNotice(it.message ?: "Tệp sao lưu không hợp lệ", isError = true) }
        }
    }
    fun toggleAutoNext() { _ui.update { it.copy(autoNextChapter = !it.autoNextChapter) }; persist() }
    fun setSleepTimer(minutes: Int?) = setSleepSeconds((minutes ?: 0) * 60)

    fun setSleepSeconds(seconds: Int) {
        val minutes = ((seconds + 59) / 60).takeIf { it > 0 }
        stopAfterSentence = false; stopAfterChapter = false
        _ui.update { it.copy(sleepTimer = minutes, sleepMode = if (minutes == null) SleepMode.OFF else SleepMode.MINUTES) }
        if (pcmActive) pcmEngine.setVolume(s.playerVolume)
        countdown.set(seconds) { left ->
            if (left in 1..30 && pcmActive) pcmEngine.setVolume(s.playerVolume * left / 30f)
            if (left == 0) {
                pause()
                if (pcmActive) pcmEngine.setVolume(s.playerVolume)
                _ui.update { it.copy(sleepTimer = null, sleepMode = SleepMode.OFF) }
            } else if (s.sleepTimer != (left + 59) / 60) {
                _ui.update { it.copy(sleepTimer = (left + 59) / 60) }
            }
        }
    }
    fun setSmartSleep(mode:SleepMode) {
        countdown.cancel()
        stopAfterSentence=mode==SleepMode.END_SENTENCE;stopAfterChapter=mode==SleepMode.END_CHAPTER
        stopAfterSentenceAt=if(stopAfterSentence)s.activeSentenceIndex else -1
        if(pcmActive)pcmEngine.setVolume(s.playerVolume)
        _ui.update{it.copy(sleepTimer=null,sleepMode=mode)}
    }

    // ---------- progress / history / library ----------
    private fun markCurrentChapter(completed: Boolean) {
        if (s.sentences.isEmpty()) return
        val st = s.activeStory ?: return
        val url = st.chapterUrl ?: return
        val chapterId = StoryIds.chapterId(url, s.chapterNumber)
        val prog = when {
            completed -> 1f
            s.isTextReader -> s.textChapter?.fraction(readingAnchor()) ?: s.progress
            else -> s.textChapter?.fraction(currentTextOffset(s.activeSentenceIndex)) ?: progressFor(s.activeSentenceIndex)
        }
        val status = if (completed || prog >= 0.95f) ChapterListenStatus.COMPLETED else ChapterListenStatus.IN_PROGRESS
        val generation = Store.writeGeneration()
        // Chup gia tri NGAY tai day: khoi IO ben duoi chay sau, neu doc s song
        // thi nextChapter() nap chuong moi xong truoc se lam ban ghi cua
        // chuong cu mang tieu de/so chuong/tien do cua chuong moi.
        val capTitle = s.chapterTitle
        val capNumber = s.chapterNumber
        val capSentenceIndex = currentUnit()
        val capSentenceCount = s.sentences.size
        val chapterKey = StoryIds.chapterKey(url)
        viewModelScope.launch(progressWrites) {
            Store.withWriteGeneration(generation) {
            try {
                Store.upsertChapterHistory(st.id, buildJsonObject {
                    put("chapterId", JsonPrimitive(chapterId))
                    put("chapterUrl", JsonPrimitive(url))
                    put("chapterTitle", JsonPrimitive(capTitle))
                    put("chapterIndex", JsonPrimitive(capNumber))
                    put("lastSentenceIndex", JsonPrimitive(capSentenceIndex))
                    put("sentenceCount", JsonPrimitive(capSentenceCount))
                    put("progress", JsonPrimitive(prog.toDouble()))
                    put("status", JsonPrimitive(status.name))
                })
            } catch (_: Exception) {}
            }
            // refresh chapter items status in UI
            _ui.update { ui ->
                if (ui.activeStory?.id != st.id || ui.chapterItems.isEmpty()) return@update ui
                ui.copy(chapterItems = ui.chapterItems.map { item ->
                    if (StoryIds.chapterKey(item.url) == chapterKey)
                        item.copy(status = status, progress = prog, lastListenedAt = System.currentTimeMillis())
                    else item
                })
            }
        }
    }

    private fun saveProgressAndHistory(
        story: Story,
        chapterId: String,
        chapterTitle: String,
        sentenceIndex: Int,
        sentenceCount: Int,
        completed: Boolean,
    ) {
        val sentenceProgress = if (sentenceCount <= 0) 0f else sentenceIndex.toFloat() / sentenceCount
        val timedProgress = if (s.durationMs > 0L) {
            (s.positionMs.toFloat() / s.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            s.progress.coerceIn(0f, 1f)
        }
        val offset = currentTextOffset(sentenceIndex)
        // Persist progress in the same coordinate system in both modes. The player
        // can keep a duration-based seek bar without rewriting the library fraction.
        val prog = when {
            completed -> 1f
            s.isTextReader -> s.textChapter?.fraction(readingAnchor()) ?: s.progress
            offset >= 0 -> s.textChapter?.fraction(offset) ?: sentenceProgress
            else -> maxOf(sentenceProgress, timedProgress)
        }
        val status = if (completed || prog >= 0.95f) ChapterListenStatus.COMPLETED else ChapterListenStatus.IN_PROGRESS
        val now = System.currentTimeMillis()
        val enriched = story.copy(
            // Fix G: coerceAtLeast(story.currentChapter) khien so chuong chi tang,
            // khong bao gio giam - lui chuong xong van luu so cua chuong cao nhat.
            currentChapter = (if (story.currentChapter > 0) story.currentChapter else s.chapterNumber).coerceAtLeast(1),
            chapterTitle = chapterTitle,
            sentenceIndex = sentenceIndex,
            sentenceCount = sentenceCount,
            textOffset = offset,
            readText = s.isTextReader,
            progress = prog,
            positionMs = if (s.isTextReader) (s.durationMs * prog).toLong() else s.positionMs,
            updatedAt = now,
            lastListenedAt = if (story.isComic) 0L else now,
            totalChapters = story.totalChapters.coerceAtLeast(s.tocUrls.size),
        )
        _ui.update { current ->
            val exists = current.libraryItems.any { saved -> sameStory(saved, enriched) }
            val nextLibrary = if (exists) current.libraryItems.map { saved ->
                if (sameStory(saved, enriched)) {
                    enriched
                } else saved
            } else listOf(enriched) + current.libraryItems
            current.copy(
                activeStory = enriched,
                libraryItems = nextLibrary,
                chapterItems = current.chapterItems.map { item ->
                    val sameItem = item.url == enriched.chapterUrl ||
                        (enriched.chapterUrl != null && StoryIds.normalizeUrl(item.url) == StoryIds.normalizeUrl(enriched.chapterUrl))
                    if (sameItem && item.index == enriched.currentChapter) {
                        item.copy(status = status, progress = prog, lastListenedAt = enriched.lastListenedAt)
                    } else item
                },
            )
        }
        val generation = Store.writeGeneration()
        viewModelScope.launch(progressWrites) {
            Store.withWriteGeneration(generation) {
            try {
                ReadingEngine.historyUpsert(storyToJson(enriched))
                Store.upsertProgress(enriched.id, buildJsonObject {
                    put("chapterId", JsonPrimitive(chapterId))
                    put("chapterUrl", JsonPrimitive(enriched.chapterUrl ?: ""))
                    put("chapterTitle", JsonPrimitive(chapterTitle))
                    put("chapterIndex", JsonPrimitive(enriched.currentChapter))
                    put("sentenceIndex", JsonPrimitive(sentenceIndex))
                    put("sentenceCount", JsonPrimitive(sentenceCount))
                    put("progress", JsonPrimitive(prog.toDouble()))
                    put("textOffset", JsonPrimitive(enriched.textOffset))
                    put("readText", JsonPrimitive(enriched.readText))
                    put("positionMs", JsonPrimitive(enriched.positionMs))
                })
                Store.upsertChapterHistory(enriched.id, buildJsonObject {
                    put("chapterId", JsonPrimitive(chapterId))
                    put("chapterUrl", JsonPrimitive(enriched.chapterUrl ?: ""))
                    put("chapterTitle", JsonPrimitive(chapterTitle))
                    put("chapterIndex", JsonPrimitive(enriched.currentChapter))
                    put("lastSentenceIndex", JsonPrimitive(sentenceIndex))
                    put("sentenceCount", JsonPrimitive(sentenceCount))
                    put("progress", JsonPrimitive(prog.toDouble()))
                    put("status", JsonPrimitive(status.name))
                    if (enriched.isComic) put("isComic", JsonPrimitive(true))
                })
                // Always keep the story in the library so it appears under "Thư viện".
                ReadingEngine.libraryUpsert(storyToJson(enriched))
                if (Store.isInLibrary(storyIdentity(enriched))) {
                    Store.updateLibraryProgress(storyIdentity(enriched), buildJsonObject {
                        put("currentChapter", JsonPrimitive(enriched.currentChapter))
                        put("chapterIndex", JsonPrimitive(enriched.currentChapter))
                        put("chapterUrl", JsonPrimitive(enriched.chapterUrl ?: ""))
                        put("chapterTitle", JsonPrimitive(chapterTitle))
                        put("sentenceIndex", JsonPrimitive(sentenceIndex))
                        put("sentenceCount", JsonPrimitive(sentenceCount))
                        put("progress", JsonPrimitive(prog.toDouble()))
                        put("textOffset", JsonPrimitive(enriched.textOffset))
                        put("readText", JsonPrimitive(enriched.readText))
                        put("positionMs", JsonPrimitive(enriched.positionMs))
                        put("totalChapters", JsonPrimitive(enriched.totalChapters))
                        put("nextUrl", JsonPrimitive(enriched.nextUrl ?: ""))
                        put("prevUrl", JsonPrimitive(enriched.prevUrl ?: ""))
                        put("coverUrl", JsonPrimitive(enriched.coverUrl))
                        put("title", JsonPrimitive(enriched.title))
                    })
                }
            } catch (_: Exception) {}
            }
            refreshCollections()
        }
    }

    private fun schedulePersist() {
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(12_000)
            persistProgress()
        }
    }

    private fun persistProgress() {
        triggerAutoDriveSyncIfEligible()
        val st = s.activeStory ?: return
        val url = st.chapterUrl ?: return
        val units = if (st.isComic) s.comicImages.size else s.sentences.size
        if (units == 0) return
        saveProgressAndHistory(
            story = st,
            chapterId = StoryIds.chapterId(url, s.chapterNumber),
            chapterTitle = s.chapterTitle,
            sentenceIndex = currentUnit(),
            sentenceCount = units,
            completed = false,
        )
    }

    /** Called from Activity.onStop / process lifecycle to flush progress without pausing. */
    fun forceSaveProgress() = persistProgress()

    fun saveToLibrary(story: Story) {
        val latest = s.activeStory?.takeIf { active ->
            sameStory(active, story) && StoryIds.normalizeUrl(active.chapterUrl) == StoryIds.normalizeUrl(story.chapterUrl)
        } ?: story
        _ui.update { current ->
            current.copy(
                libraryItems = listOf(latest) + current.libraryItems.filterNot { saved ->
                    sameStory(saved, latest)
                }
            )
        }
        val generation = Store.writeGeneration()
        viewModelScope.launch(Dispatchers.IO) {
            Store.withWriteGeneration(generation) {
                ReadingEngine.libraryUpsert(storyToJson(latest))
            }
            refreshCollections()
        }
    }

    fun deleteFromLibrary(id: String) = viewModelScope.launch {
        val story = (s.libraryItems + s.historyItems + listOfNotNull(s.activeStory))
            .firstOrNull { it.id == id } ?: return@launch
        val deletingActive = s.activeStory?.let { sameStory(it, story) } == true
        val identity = storyIdentity(story)
        val urls = StoryIds.aliases(story.id, story.storyUrl, story.chapterUrl,
            story.localBookId, story.title, story.source).filter { it.startsWith("http") }
            .map(StoryIds::normalizeUrl).toSet()
        if (deletingActive) {
            persistJob?.cancel()
            readingSave?.cancel()
            listeningSwitch?.cancel()
            chapterLoadJob?.cancel()
            retryChapterLoad = null
            openFirstChapterJob?.cancel()
            stopFromMedia()
            _ui.update { it.copy(activeStory = null, isPlayerOpen = false, chapterLoadError = null, chapterExternalUrl = null,
                sentences = emptyList(), comicImages = emptyList(), comicPageIndex = 0,
                isTextReader = false, textChapter = null,
                tocUrls = emptyList(), tocTitles = emptyList(),
                chapterItems = emptyList(), chapterTitle = "", chapterNumber = 1,
                activeSentenceIndex = 0, positionMs = 0, durationMs = 0, progress = 0f,
                playback = PlaybackMetadata(), sheet = null, hiddenMiniPlayerStoryId = null) }
        }
        // Cache keys are shared/text-based: clear disposable caches, never other books/settings.
        synchronized(warmEpoch) {
        warmEpoch.incrementAndGet()
        cancelNextChapterAudioWarm()
        warmingTasks.values.forEach { it.cancel() }
        warmingTasks.clear()
        warmedChapters.clear(); warmingUrls.clear()
        audioCache.clear(); pcmCache.clear()
        if (deletingActive) { chunkDurations.clear(); chapterSig = ""; chunkOffsets = LongArray(1) }
        synthInFlight.values.forEach { it.cancel() }; synthInFlight.clear()
        }
        suggestionsJob?.cancel(); webSearchJob?.cancel(); autoSearchJob?.cancel()
        try {
            val ids = kotlinx.coroutines.withContext(Dispatchers.IO) {
                val removedIds = Store.deleteStory(identity)
                ReadingEngine.clearStoryCaches()
                if (story.sourceType == StorySourceType.EPUB && story.localBookId != null)
                    check(com.novel.book.app.engine.ebooks.EpubParser.delete(story.localBookId)) { "Không xoá được tệp EPUB" }
                smartStore.deleteStories(removedIds + story.id)
                com.novel.book.app.engine.sources.BrowserHistoryManager.deleteStoryUrls(urls +
                    removedIds.filter { it.startsWith("http") }.map(StoryIds::normalizeUrl))
                // Chỉ xóa cache ảnh bìa của đúng truyện bị xóa, không shutdown ImageLoader
                // hay xóa sạch 200MB cache ảnh bìa/icon tiện ích của toàn ứng dụng.
                val images = coil.Coil.imageLoader(getApplication())
                val coverToEvict = story.coverUrl?.trim().orEmpty()
                if (coverToEvict.isNotEmpty()) {
                    val coverKeys = listOf(coverToEvict, "cover_$coverToEvict")
                    images.memoryCache?.let { mem ->
                        for (k in coverKeys) {
                            runCatching { mem.remove(coil.memory.MemoryCache.Key(k)) }
                        }
                    }
                    images.diskCache?.let { disk ->
                        for (k in coverKeys) {
                            runCatching { disk.remove(k) }
                        }
                    }
                }
                removedIds
            }
            _ui.update { state ->
                state.copy(readerBookmarks = state.readerBookmarks.filterNot { it.storyId == story.id || it.storyId in ids })
            }
            textStore.save(s)
            com.novel.book.app.engine.sources.BrowserSession.clearStoryData(urls +
                ids.filter { it.startsWith("http") }.map(StoryIds::normalizeUrl))
            refreshCollections()
            _ui.update { current -> current.copy(storyToDelete = null,
                libraryItems = current.libraryItems.filterNot { sameStory(it, story) },
                historyItems = current.historyItems.filterNot { sameStory(it, story) },
                pronunciationRules = smartStore.rules(), prefetchStatus = null,
                webResults = emptyList(), webSuggestions = emptyList(), webSearching = false,
                webSuggestionsLoading = false, webOpeningUrl = null,
                paste = PasteState(), epubImport = EpubImportState()) }
        } catch (e: Exception) {
            _ui.update { it.copy(storyToDelete = null,
                errorMessage = "Chưa xoá hết dữ liệu truyện: ${e.message}. Hãy thử lại.") }
        }
    }

    fun removeFromHistory(id: String) = viewModelScope.launch(Dispatchers.IO) {
        try { ReadingEngine.historyRemove(id) } catch (_: Exception) {}
        refreshCollections()
    }

    fun askDelete(story: Story?) = _ui.update { it.copy(storyToDelete = story) }

    // ---------- tim kiem ----------
    // Tim kiem CUC BO tren du lieu da co san tren may (thu vien, lich su,
    // danh sach chuong cua truyen dang mo). Khong cham mang, khong the hong
    // khi site nguon doi HTML.

    /**
     * Search source keys: reading extensions first, then installed video
     * extensions (`video:<id>`) only while the Film section is unlocked.
     * Reading stays first so a video source is never auto-selected on open.
     */
    private fun searchSourceKeys(): List<String> {
        val reading = ReadingEngine.searchSourceDomains()
        if (!s.videoUnlocked) return reading
        return reading + NovelBookExtensionStore.videoSearchKeys()
    }

    private fun isVideoSearchKey(key: String): Boolean =
        NovelBookExtensionStore.isVideoSearchKey(key)

    /** Reload the search source list after extensions are installed, toggled, or removed. */
    fun reloadWebSearchSources() {
        viewModelScope.launch {
            ensureReady()
            val domains = withContext(Dispatchers.IO) { searchSourceKeys() }
            val previousSelected = s.selectedWebSearchSource
            _ui.update { current ->
                val chosen = domains.firstOrNull { it.equals(current.selectedWebSearchSource, ignoreCase = true) }
                    ?: domains.firstOrNull { !isVideoSearchKey(it) }
                    ?: domains.firstOrNull().orEmpty()
                current.copy(
                    webSearchSources = domains,
                    selectedWebSearchSource = chosen,
                )
            }
            val nowSelected = s.selectedWebSearchSource
            val needsExplore = nowSelected.isNotBlank() && (
                nowSelected != previousSelected ||
                    s.searchExplore.sourceKey != nowSelected ||
                    (s.searchExplore.homeTabs.isEmpty() && s.searchExplore.genreTabs.isEmpty() && !s.searchExplore.loadingTabs)
                )
            if (needsExplore) {
                loadSearchExplore(nowSelected, forceReload = nowSelected != previousSelected)
            }
        }
    }

    /** Prefer the saved home recommendation for the current source type when Search opens. */
    suspend fun prepareWebSearchSources() {
        ensureReady()
        val sources = withContext(Dispatchers.IO) { searchSourceKeys() }
        val saved = try {
            store.homeRecommendationSources.first()
        } catch (error: java.io.IOException) {
            AppLogger.w("Search", "Không đọc được nguồn đề xuất đã lưu", error)
            HomeRecommendationSources()
        }
        val current = s.selectedWebSearchSource
        val comic = s.novelbook.installed.any {
            NovelBookExtensionStore.searchKeyFor(it).equals(current, ignoreCase = true) &&
                NovelBookExtensionPolicy.isComicType(it.metadata.type)
        }
        val sourceIds = if (comic) listOf(saved.comicId, saved.audioId) else listOf(saved.audioId, saved.comicId)
        val preferred = sourceIds.filterNotNull().firstNotNullOfOrNull { id ->
            val key = "${NovelBookExtensionPolicy.SEARCH_KEY_PREFIX}$id"
            sources.firstOrNull { it.equals(key, ignoreCase = true) }
        }
        // Keep an explicitly chosen video source; otherwise prefer the saved
        // reading recommendation so video is never auto-selected on open.
        val keepVideo = s.videoUnlocked && isVideoSearchKey(current) &&
            sources.any { it.equals(current, ignoreCase = true) }
        val selected = if (keepVideo) current else preferred
            ?: sources.firstOrNull { it.equals(current, ignoreCase = true) }
            ?: sources.firstOrNull { !isVideoSearchKey(it) }
            ?: sources.firstOrNull().orEmpty()
        _ui.update { it.copy(webSearchSources = sources) }
        if (selected.isBlank()) return
        if (selected != current) {
            selectWebSearchSource(selected)
            return
        }

        val explore = s.searchExplore
        if (!explore.loadingTabs && !explore.loadingItems &&
            (explore.sourceKey != selected || (explore.homeTabs.isEmpty() && explore.genreTabs.isEmpty() && explore.error == null))
        ) {
            loadSearchExplore(selected)
        }
    }

    private var suggestionsJob: Job? = null
    private var exploreItemsJob: Job? = null

    fun loadWebSuggestions(domain: String = s.selectedWebSearchSource) {
        loadSearchExplore(domain, forceReload = true)
    }

    /** Loads home + genre tabs and initial tab items for the inline Khám phá section on SearchScreen. */
    fun loadSearchExplore(domain: String = s.selectedWebSearchSource, forceReload: Boolean = false) {
        val matchedKey = s.webSearchSources.firstOrNull { it.equals(domain.trim(), ignoreCase = true) }
            ?: domain.trim().takeIf { it.isNotBlank() }
            ?: return
        val curExplore = s.searchExplore
        if (!forceReload &&
            curExplore.sourceKey == matchedKey &&
            (curExplore.items.isNotEmpty() || curExplore.loadingTabs || curExplore.loadingItems)
        ) return
        if (isVideoSearchKey(matchedKey)) {
            loadVideoSearchExplore(matchedKey)
            return
        }

        suggestionsJob?.cancel()
        exploreItemsJob?.cancel()
        _ui.update {
            it.copy(
                webSuggestions = emptyList(),
                webSuggestionsSource = matchedKey,
                webSuggestionsLoading = true,
                webSuggestionsError = null,
                searchExplore = SearchExploreState(
                    sourceKey = matchedKey,
                    loadingTabs = true,
                    loadingItems = true,
                ),
            )
        }
        suggestionsJob = viewModelScope.launch {
            try {
                ensureReady()
                val ext = withContext(Dispatchers.IO) { NovelBookExtensionStore.findBySearchKey(matchedKey) }
                    ?: throw IllegalStateException("Nguồn đã chọn hiện chưa được bật.")
                val (homeTabs, genreTabs) = withContext(Dispatchers.IO) {
                    kotlinx.coroutines.withTimeoutOrNull(20_000L) {
                        kotlinx.coroutines.coroutineScope {
                            val homeDef = async {
                                runCatching { NovelBookJsEngine.home(ext) }.getOrDefault(emptyList())
                            }
                            val genreDef = async {
                                runCatching { NovelBookJsEngine.genre(ext) }.getOrDefault(emptyList())
                            }
                            homeDef.await() to genreDef.await()
                        }
                    } ?: throw IllegalStateException("Tải danh mục Khám phá quá thời gian chờ.")
                }
                if (s.selectedWebSearchSource != matchedKey) return@launch
                val showGenres = homeTabs.isEmpty() && genreTabs.isNotEmpty()
                val firstTab = if (showGenres) genreTabs.firstOrNull() else homeTabs.firstOrNull()
                _ui.update {
                    it.copy(
                        webSuggestionsLoading = firstTab != null,
                        webSuggestionsError = if (firstTab == null) "Nguồn này chưa có mục Khám phá (home/genre)." else null,
                        searchExplore = SearchExploreState(
                            sourceKey = matchedKey,
                            homeTabs = homeTabs,
                            genreTabs = genreTabs,
                            showGenres = showGenres,
                            selectedTab = firstTab,
                            loadingTabs = false,
                            loadingItems = firstTab != null,
                            error = if (firstTab == null) "Nguồn này chưa có mục Khám phá (home/genre)." else null,
                        ),
                    )
                }
                if (firstTab != null) {
                    fetchSearchExploreTabPage(ext, matchedKey, firstTab, page = "", append = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (s.selectedWebSearchSource == matchedKey) {
                    val msg = e.message?.takeIf { it.isNotBlank() } ?: "Không tải được danh mục Khám phá. Thử lại nhé."
                    _ui.update {
                        it.copy(
                            webSuggestionsLoading = false,
                            webSuggestionsError = msg,
                            searchExplore = it.searchExplore.copy(
                                loadingTabs = false,
                                loadingItems = false,
                                error = msg,
                            ),
                        )
                    }
                }
            }
        }
    }

    /** Keep the selected film category scoped to the active extension. */
    private fun loadVideoSearchExplore(matchedKey: String, requested: NovelBookTab? = null) {
        if (!s.videoUnlocked || s.selectedWebSearchSource != matchedKey) return
        val previous = s.searchExplore.takeIf { it.sourceKey == matchedKey }
        val all = NovelBookTab("Tất cả")
        val tabs = previous?.homeTabs.orEmpty().ifEmpty { listOf(all) }
        val tab = requested ?: previous?.selectedTab?.takeIf { it in tabs } ?: tabs.first()
        if (tab !in tabs) return
        suggestionsJob?.cancel()
        exploreItemsJob?.cancel()
        _ui.update {
            it.copy(
                webSuggestions = emptyList(),
                webSuggestionsSource = matchedKey,
                webSuggestionsLoading = true,
                webSuggestionsError = null,
                searchExplore = SearchExploreState(
                    sourceKey = matchedKey, homeTabs = tabs, selectedTab = tab,
                    loadingTabs = requested == null, loadingItems = true,
                    categoryError = requested != null && previous?.categoryError == true,
                ),
            )
        }
        // Loading an optional genre script must not hold up the home page.
        if (requested == null) suggestionsJob = viewModelScope.launch {
            val refreshed = try {
                ensureReady()
                withContext(Dispatchers.IO) {
                    val ext = NovelBookExtensionStore.findByVideoSearchKey(matchedKey) ?: return@withContext null
                    withTimeoutOrNull(20_000L) {
                        listOf(all) + com.novel.book.app.video.VideoSource(ext.id).categories().map {
                            NovelBookTab(title = it.name, input = it.id)
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException && !isActive) throw e
                null
            }
            if (!isActive || !s.videoUnlocked || s.selectedWebSearchSource != matchedKey ||
                s.searchExplore.sourceKey != matchedKey) return@launch
            val available = refreshed ?: tabs
            val selected = available.firstOrNull { it.input == tab.input } ?: all
            _ui.update { it.copy(searchExplore = it.searchExplore.copy(
                homeTabs = available, selectedTab = selected, loadingTabs = false, categoryError = refreshed == null,
            )) }
            if (selected.input != tab.input) loadVideoSearchExplore(matchedKey, selected)
        }
        exploreItemsJob = viewModelScope.launch {
            try {
                ensureReady()
                val ext = withContext(Dispatchers.IO) { NovelBookExtensionStore.findByVideoSearchKey(matchedKey) }
                    ?: throw IllegalStateException("Nguồn phim đã chọn hiện chưa được bật.")
                val hits = withContext(Dispatchers.IO) {
                    kotlinx.coroutines.withTimeoutOrNull(25_000L) {
                        com.novel.book.app.video.videoSearchHits(ext.id, "", tab.input.takeIf { it.isNotBlank() })
                    } ?: throw IllegalStateException("Tải danh sách phim quá thời gian chờ.")
                }
                if (!isActive || s.selectedWebSearchSource != matchedKey || !s.videoUnlocked) return@launch
                val emptyErr = if (hits.isEmpty()) "Chưa có phim trong mục này." else null
                _ui.update {
                    it.copy(
                        webSuggestions = hits,
                        webSuggestionsSource = matchedKey,
                        webSuggestionsLoading = false,
                        webSuggestionsError = emptyErr,
                        searchExplore = it.searchExplore.copy(
                            items = hits,
                            loadingItems = false,
                            error = emptyErr,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive && s.videoUnlocked && s.selectedWebSearchSource == matchedKey) {
                    val msg = "Không tải được danh sách phim. Thử lại nhé."
                    _ui.update {
                        it.copy(
                            webSuggestionsLoading = false,
                            webSuggestionsError = msg,
                            searchExplore = it.searchExplore.copy(
                                loadingItems = false,
                                error = msg,
                            ),
                        )
                    }
                }
            }
        }
    }

    /** Switches between Home tabs ("Trang chủ") and Genre tabs ("Thể loại") on SearchScreen. */
    fun switchSearchExploreSection(showGenres: Boolean) {
        val explore = s.searchExplore
        val targetTabs = if (showGenres) explore.genreTabs else explore.homeTabs
        if (targetTabs.isEmpty()) return
        if (explore.showGenres == showGenres && explore.selectedTab in targetTabs) return
        val nextTab = if (explore.selectedTab in targetTabs) explore.selectedTab else targetTabs.first()
        _ui.update {
            it.copy(searchExplore = it.searchExplore.copy(showGenres = showGenres))
        }
        if (nextTab != null && nextTab != explore.selectedTab) {
            selectSearchExploreTab(nextTab)
        }
    }

    /** Selects a specific Khám phá category tab directly on SearchScreen. */
    fun selectSearchExploreTab(tab: NovelBookTab) {
        val sourceKey = s.selectedWebSearchSource
        if (sourceKey.isBlank()) return
        if (isVideoSearchKey(sourceKey)) {
            if (s.searchExplore.sourceKey == sourceKey && !s.searchExplore.loadingTabs) {
                loadVideoSearchExplore(sourceKey, tab)
            }
            return
        }
        exploreItemsJob?.cancel()
        val inGenres = tab in s.searchExplore.genreTabs && tab !in s.searchExplore.homeTabs
        _ui.update {
            val sameTab = it.searchExplore.selectedTab == tab && it.searchExplore.sourceKey == sourceKey
            it.copy(
                webSuggestionsLoading = true,
                webSuggestionsError = null,
                searchExplore = it.searchExplore.copy(
                    showGenres = if (inGenres) true else it.searchExplore.showGenres,
                    selectedTab = tab,
                    items = if (sameTab) it.searchExplore.items else emptyList(),
                    nextPage = if (sameTab) it.searchExplore.nextPage else null,
                    loadingItems = true,
                    loadingMore = false,
                    error = null,
                ),
            )
        }
        exploreItemsJob = viewModelScope.launch {
            val ext = withContext(Dispatchers.IO) { NovelBookExtensionStore.findBySearchKey(sourceKey) }
            if (ext == null) {
                _ui.update {
                    it.copy(
                        webSuggestionsLoading = false,
                        searchExplore = it.searchExplore.copy(
                            loadingItems = false,
                            error = "Nguồn đã chọn hiện chưa được bật.",
                        ),
                    )
                }
                return@launch
            }
            fetchSearchExploreTabPage(ext, sourceKey, tab, page = "", append = false)
        }
    }

    /** Loads the next page for the active Khám phá tab on SearchScreen. */
    fun loadMoreSearchExplore() {
        val explore = s.searchExplore
        val sourceKey = s.selectedWebSearchSource
        if (isVideoSearchKey(sourceKey)) return
        val tab = explore.selectedTab ?: return
        val nextPage = explore.nextPage?.takeIf { it.isNotBlank() } ?: return
        if (explore.loadingTabs || explore.loadingItems || explore.loadingMore) return
        _ui.update {
            it.copy(searchExplore = it.searchExplore.copy(loadingMore = true, error = null))
        }
        exploreItemsJob = viewModelScope.launch {
            val ext = withContext(Dispatchers.IO) { NovelBookExtensionStore.findBySearchKey(sourceKey) }
            if (ext == null) {
                _ui.update { it.copy(searchExplore = it.searchExplore.copy(loadingMore = false)) }
                return@launch
            }
            fetchSearchExploreTabPage(ext, sourceKey, tab, page = nextPage, append = true)
        }
    }

    /** Refreshes the active Khám phá tab, or reloads all tabs if none were loaded yet. */
    fun refreshSearchExplore() {
        val explore = s.searchExplore
        if (explore.loadingMore || explore.loadingTabs || explore.loadingItems) return
        val tab = explore.selectedTab
        if (tab != null && explore.sourceKey == s.selectedWebSearchSource && !isVideoSearchKey(explore.sourceKey)) {
            selectSearchExploreTab(tab)
        } else {
            loadSearchExplore(s.selectedWebSearchSource, forceReload = true)
        }
    }

    private suspend fun fetchSearchExploreTabPage(
        ext: com.novel.book.app.engine.extensions.NovelBookExtension,
        sourceKey: String,
        tab: NovelBookTab,
        page: String,
        append: Boolean,
    ) {
        try {
            val paged = withContext(Dispatchers.IO) {
                kotlinx.coroutines.withTimeoutOrNull(25_000L) {
                    NovelBookJsEngine.browseTab(ext, tab.script, tab.input, page)
                } ?: throw IllegalStateException("Tải danh sách truyện quá thời gian chờ.")
            }
            if (s.selectedWebSearchSource != sourceKey || s.searchExplore.selectedTab != tab) return
            val sourceLabel = ext.effectiveDomain().ifBlank { ext.metadata.name }
            val mapped = paged.items.map { item ->
                WebSearchHit(
                    title = item.name,
                    url = item.link,
                    coverUrl = item.cover,
                    author = item.description,
                    source = sourceLabel,
                    matchLabel = item.tag,
                    extensionId = ext.id,
                )
            }
            val combined = if (append) {
                (s.searchExplore.items + mapped).distinctBy { it.url }
            } else {
                mapped.distinctBy { it.url }
            }
            val emptyErr = if (combined.isEmpty()) "Mục \"${tab.title}\" chưa có truyện." else null
            _ui.update {
                it.copy(
                    webSuggestions = combined,
                    webSuggestionsSource = sourceKey,
                    webSuggestionsLoading = false,
                    webSuggestionsError = emptyErr,
                    searchExplore = it.searchExplore.copy(
                        items = combined,
                        nextPage = paged.next?.takeIf { n -> n.isNotBlank() && n != page },
                        loadingTabs = false,
                        loadingItems = false,
                        loadingMore = false,
                        error = emptyErr,
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (s.selectedWebSearchSource == sourceKey && s.searchExplore.selectedTab == tab) {
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Không tải được danh sách truyện. Thử lại nhé."
                if (s.searchExplore.items.isNotEmpty()) postReaderNotice(msg, true)
                _ui.update {
                    it.copy(
                        webSuggestionsLoading = false,
                        webSuggestionsError = if (it.searchExplore.items.isEmpty()) msg else null,
                        searchExplore = it.searchExplore.copy(
                            loadingTabs = false,
                            loadingItems = false,
                            loadingMore = false,
                            error = if (it.searchExplore.items.isEmpty()) msg else null,
                        ),
                    )
                }
            }
        }
    }

    /** Selecting another source clears old results and switches both Khám phá and Search to that source. */
    fun selectWebSearchSource(domain: String) {
        val clean = domain.trim()
        val matched = s.webSearchSources.firstOrNull { it.equals(clean, ignoreCase = true) } ?: return
        if (matched == s.selectedWebSearchSource) return
        autoSearchJob?.cancel()
        webSearchJob?.cancel()
        val query = s.searchQuery.trim()
        _ui.update {
            it.copy(
                selectedWebSearchSource = matched,
                webResults = emptyList(),
                webSearchNextPage = null,
                webSearchLoadingMore = false,
                webError = null,
                webSearching = false,
                webSearchedQuery = "",
                webSearchedSource = "",
            )
        }
        loadSearchExplore(matched, forceReload = true)
        if (query.isNotBlank() && !isLinkQuery(query)) searchWeb(query, matched)
    }

    /** Search the selected web only. Cancel the prior query before displaying new results. */
    fun setSearchQuery(q: String) {
        if (q == s.searchQuery) return
        autoSearchJob?.cancel()
        webSearchJob?.cancel()
        _ui.update { it.copy(searchQuery = q, webSearching = false, webSearchLoadingMore = false) }
        val key = q.trim()
        if (key.length < 2 || isLinkQuery(key)) {
            _ui.update {
                it.copy(
                    webResults = emptyList(),
                    webSearchNextPage = null,
                    webSearchLoadingMore = false,
                    webError = null,
                    webSearching = false,
                    webSearchedQuery = "",
                    webSearchedSource = "",
                )
            }
            if (key.isEmpty() && s.selectedWebSearchSource.isNotBlank() &&
                s.searchExplore.sourceKey != s.selectedWebSearchSource
            ) {
                loadSearchExplore(s.selectedWebSearchSource)
            }
            return
        }
        if (key.equals(s.webSearchedQuery, ignoreCase = true) &&
            s.selectedWebSearchSource == s.webSearchedSource && s.webResults.isNotEmpty()
        ) return
        _ui.update {
            it.copy(
                webResults = emptyList(),
                webSearchNextPage = null,
                webSearchLoadingMore = false,
                webError = null,
                webSearching = false,
                webSearchedQuery = "",
                webSearchedSource = "",
            )
        }
        autoSearchJob = viewModelScope.launch {
            delay(AUTO_SEARCH_DEBOUNCE_MS)
            autoSearchJob = null
            lastPartialPushAt = 0L
            searchWeb(key)
        }
    }

    /** Nguoi dung dan link thay vi go tu khoa? */
    fun isLinkQuery(q: String): Boolean {
        val t = q.trim().lowercase()
        return t.startsWith("http://") || t.startsWith("https://") || t.startsWith("www.")
    }

    fun searchStories(q: String): List<Story> {
        val k = q.trim().lowercase()
        if (k.isEmpty()) return emptyList()
        return allStories()
            .filter { st -> st.id != placeholderStory.id }
            .filter { st ->
                st.title.lowercase().contains(k) ||
                    st.author.lowercase().contains(k) ||
                    st.source.orEmpty().lowercase().contains(k)
            }
    }

    fun searchChapters(q: String): List<ChapterUiModel> {
        val k = q.trim().lowercase()
        if (k.isEmpty()) return emptyList()
        return s.chapterItems.filter { item -> item.title.lowercase().contains(k) }.take(30)
    }

    /** Dan link vao o tim kiem -> mo thang bang phan tich link san co. */
    fun analyzeFromSearch(q: String) {
        val url = q.trim()
        if (url.isEmpty()) return
        _ui.update { it.copy(pasteOpen = true, paste = PasteState(url = url)) }
        analyzeLink(url)
    }

    /** Han gio tuyet doi cho 1 lan tim tren web (tinh ca moi tang ben duoi). */
    private val WEB_SEARCH_TIMEOUT_MS = 30_000L

    /** Query only the selected source, never fan out across the source catalog. */
    fun searchWeb(query: String, sourceDomain: String? = null) {
        val key = query.trim()
        if (key.isBlank() || isLinkQuery(key)) return
        autoSearchJob?.cancel()
        val current = s
        val sameSource = sourceDomain == null || sourceDomain == current.selectedWebSearchSource
        if (sameSource && current.searchQuery.trim() == key && (current.webSearching || current.webSearchLoadingMore)) return
        val refreshing = sameSource && current.webSearchedSource == current.selectedWebSearchSource &&
            current.webSearchedQuery.equals(key, ignoreCase = true) && current.webResults.isNotEmpty()
        webSearchJob?.cancel()
        _ui.update {
            it.copy(
                webSearching = true,
                webSearchNextPage = if (refreshing) it.webSearchNextPage else null,
                webSearchLoadingMore = false,
                webError = null,
            )
        }
        webSearchJob = viewModelScope.launch {
            try {
                ensureReady()
                val domains = withContext(Dispatchers.IO) { searchSourceKeys() }
                val wanted = sourceDomain ?: s.selectedWebSearchSource
                val selected = domains.firstOrNull { it.equals(wanted, ignoreCase = true) }
                    ?: domains.firstOrNull { !isVideoSearchKey(it) }
                    ?: domains.firstOrNull()
                    ?: throw RuntimeException("Chưa có extension nào hỗ trợ tìm kiếm.")
                _ui.update {
                    it.copy(
                        webSearchSources = domains,
                        selectedWebSearchSource = selected,
                    )
                }
                if (isVideoSearchKey(selected)) {
                    val ext = withContext(Dispatchers.IO) {
                        NovelBookExtensionStore.findByVideoSearchKey(selected)
                    } ?: throw RuntimeException("Nguồn phim đã chọn hiện chưa được bật.")
                    val hits = withContext(Dispatchers.IO) {
                        kotlinx.coroutines.withTimeoutOrNull(WEB_SEARCH_TIMEOUT_MS) {
                            com.novel.book.app.video.videoSearchHits(ext.id, key)
                        }
                    } ?: throw RuntimeException("Trang nguồn phản hồi quá chậm. Bấm tìm lại giúp mình nhé.")
                    if (_ui.value.selectedWebSearchSource != selected ||
                        !_ui.value.searchQuery.trim().equals(key, ignoreCase = true)
                    ) return@launch
                    _ui.update {
                        it.copy(
                            webSearching = false,
                            webResults = hits,
                            webSearchNextPage = null,
                            webSearchLoadingMore = false,
                            webSearchedQuery = key,
                            webSearchedSource = selected,
                            webSitesSearched = 1,
                            webError = if (hits.isEmpty()) "Không thấy phim nào khớp với \"$key\"." else null,
                        )
                    }
                    return@launch
                }
                val res = withContext(Dispatchers.IO) {
                    kotlinx.coroutines.withTimeoutOrNull(WEB_SEARCH_TIMEOUT_MS) {
                        JSONObject(
                            ReadingEngine.searchStream(
                                query = key,
                                genre = null,
                                onlyDomains = listOf(selected),
                                page = "",
                                onPartial = { partialJson ->
                                    val partial = parseWebHits(JSONObject(partialJson))
                                    val stillWanted = _ui.value.searchQuery.trim()
                                        .equals(key, ignoreCase = true) &&
                                        _ui.value.selectedWebSearchSource == selected
                                    val now = android.os.SystemClock.elapsedRealtime()
                                    val paced = now - lastPartialPushAt >= PARTIAL_UI_MIN_GAP_MS
                                    if (paced) lastPartialPushAt = now
                                    if (!refreshing && partial.isNotEmpty() && stillWanted && paced) {
                                        _ui.update { st ->
                                            st.copy(
                                                webResults = partial,
                                                webSearchedQuery = key,
                                                webSearchedSource = selected,
                                                webError = null,
                                                webSearching = true,
                                            )
                                        }
                                    }
                                },
                            )
                        )
                    }
                } ?: throw RuntimeException("Trang nguồn phản hồi quá chậm. Bấm tìm lại giúp mình nhé.")
                if (_ui.value.selectedWebSearchSource != selected ||
                    !_ui.value.searchQuery.trim().equals(key, ignoreCase = true)
                ) return@launch
                val parsed = parseWebHits(res)
                val nextPage = res.optString("next_page").takeIf { it.isNotBlank() }
                val errMsg = res.optString("error_message").takeIf { it.isNotBlank() }
                val failedArray = res.optJSONArray("failed_sites") ?: org.json.JSONArray()
                val failedDomains = (0 until failedArray.length()).mapNotNull { i ->
                    failedArray.optString(i).takeIf { it.isNotBlank() }
                }.toSet()
                if (failedDomains.isNotEmpty()) {
                    _ui.update { it.copy(webUnavailableSources = it.webUnavailableSources + failedDomains) }
                }
                val shown = _ui.value.webResults
                if (refreshing && parsed.isEmpty() && (errMsg != null || failedDomains.isNotEmpty())) {
                    postReaderNotice(errMsg ?: "Không làm mới được kết quả. Đang giữ danh sách cũ.", true)
                }
                val list = if (parsed.isEmpty() && shown.isNotEmpty() &&
                    _ui.value.webSearchedQuery.equals(key, ignoreCase = true)
                ) shown else parsed
                _ui.update {
                    it.copy(
                        webSearching = false,
                        webResults = list,
                        webSearchNextPage = if (refreshing && parsed.isEmpty()) it.webSearchNextPage else nextPage,
                        webSearchLoadingMore = false,
                        webSearchedQuery = key,
                        webSearchedSource = selected,
                        webSitesSearched = res.optInt("searched_sites", 0),
                        webError = if (list.isEmpty()) {
                            val failed = failedArray.length()
                            val total = res.optInt("searched_sites", 0)
                            when {
                                errMsg != null -> errMsg
                                failed > 0 && failed >= total ->
                                    "Không nguồn nào phản hồi. Có thể mất mạng hoặc nguồn đang bị chặn."
                                else -> "Không thấy truyện nào khớp với \"$key\"."
                            }
                        } else null,
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (refreshing) postReaderNotice(e.message ?: "Không làm mới được kết quả.", true)
                _ui.update { st ->
                    val keep = st.webResults
                    st.copy(
                        webSearching = false,
                        webSearchLoadingMore = false,
                        webResults = keep,
                        webError = if (keep.isEmpty()) {
                            e.message ?: "Không kết nối được tới trang nguồn."
                        } else null,
                    )
                }
            }
        }
    }

    /** Loads the next page of search results for the active query & source. */
    fun loadMoreWebSearch() {
        val key = s.searchQuery.trim()
        val selected = s.selectedWebSearchSource
        val nextPage = s.webSearchNextPage?.takeIf { it.isNotBlank() } ?: return
        if (key.isBlank() || selected.isBlank() || isVideoSearchKey(selected) ||
            s.webSearching || s.webSearchLoadingMore) return
        _ui.update { it.copy(webSearchLoadingMore = true) }
        webSearchJob = viewModelScope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    kotlinx.coroutines.withTimeoutOrNull(WEB_SEARCH_TIMEOUT_MS) {
                        JSONObject(
                            ReadingEngine.searchStream(
                                query = key,
                                genre = null,
                                onlyDomains = listOf(selected),
                                page = nextPage,
                                onPartial = null,
                            )
                        )
                    }
                } ?: throw RuntimeException("Tải thêm kết quả quá thời gian chờ.")
                if (_ui.value.selectedWebSearchSource != selected ||
                    !_ui.value.searchQuery.trim().equals(key, ignoreCase = true)
                ) return@launch
                val more = parseWebHits(res)
                val newNext = res.optString("next_page").takeIf { it.isNotBlank() && it != nextPage }
                _ui.update { st ->
                    st.copy(
                        webResults = (st.webResults + more).distinctBy { it.url },
                        webSearchNextPage = if (more.isEmpty()) null else newNext,
                        webSearchLoadingMore = false,
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.update { it.copy(webSearchLoadingMore = false) }
            }
        }
    }

    /** Doc mang "results" trong JSON tim kiem thanh danh sach hien thi. */
    private fun parseWebHits(res: JSONObject): List<WebSearchHit> {
        val arr = res.optJSONArray("results") ?: org.json.JSONArray()
        // CAT BOT cho nhe: khong ai cuon qua 60 dong, ma danh sach cang dai thi
        // moi lan cap nhat giao dien cang giat.
        return (0 until minOf(arr.length(), MAX_WEB_RESULTS)).map { i ->
            val o = arr.getJSONObject(i)
            val mirrorsArr = o.optJSONArray("mirrors") ?: org.json.JSONArray()
            WebSearchHit(
                title = o.optString("title"),
                url = o.optString("url"),
                author = o.optString("author"),
                coverUrl = o.optString("cover_url"),
                source = o.optString("source"),
                score = o.optDouble("score", 0.0),
                exact = o.optBoolean("exact", false),
                matchLabel = o.optString("match_label"),
                mirrors = (0 until mirrorsArr.length()).map { m -> mirrorsArr.optString(m) }
                    .filter { m -> m.isNotBlank() },
                extensionId = o.optString("extension_id").takeIf { id -> id.isNotBlank() },
            )
        }.distinctBy { it.url }
    }

    /**
     * LAM NONG truoc khi go: mo san ket noi (DNS + TLS) toi cac nguon chinh.
     * Goi khi mo man hinh Tim kiem. Chay am tham, that bai cung khong sao.
     */
    fun prewarmSearch() {
        if (searchPrewarmed) return
        searchPrewarmed = true
        viewModelScope.launch {
            try {
                ensureReady()
                val unavailable = withContext(Dispatchers.IO) { ReadingEngine.warmUpSearch() }
                if (unavailable.isNotEmpty()) {
                    _ui.update { it.copy(webUnavailableSources = it.webUnavailableSources + unavailable) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private var searchPrewarmed = false

    fun clearWebResults() =
        _ui.update {
            it.copy(
                webResults = emptyList(), webError = null, webSearching = false,
                webOpeningUrl = null, webSearchedQuery = "",
            )
        }

    /**
     * BAM KET QUA -> NGHE NGAY CHUONG 1.
     *
     * Tu link trang gioi thieu, tu tim ra link chuong dau (nut "doc tu dau" hoac
     * chuong dau trong muc luc), mo trinh phat va PHAT LUON, khong bat nguoi dung
     * qua man hinh trung gian nao.
     *
     * Neu nguon chinh loi, tu dong thu cac nguon du phong (mirrors) cua cung bo truyen.
     */
    fun playFirstChapter(hit: WebSearchHit, fromDetailStoryId: String? = null, readText: Boolean = false) {
        openFirstChapterJob?.cancel()
        _ui.update { it.copy(webOpeningUrl = hit.url, webError = null) }
        openFirstChapterJob = viewModelScope.launch {
            ensureReady()
            val candidates = (listOf(hit.url) + hit.mirrors).filter { it.isNotBlank() }.distinct()
            var lastError: String? = null
            for (storyUrl in candidates) {
                try {
                    val pinnedExtId = hit.extensionId?.takeIf { it.isNotBlank() }
                    val res = withContext(Dispatchers.IO) {
                        JSONObject(ReadingEngine.firstChapter(storyUrl, extensionId = pinnedExtId))
                    }
                    val chapterUrl = res.optString("first_chapter_url")
                    if (chapterUrl.isBlank()) { lastError = "Khong tim thay chuong dau."; continue }
                    val metadata = pinnedExtId?.let { NovelBookExtensionStore.findById(it)?.metadata }
                        ?: NovelBookExtensionStore.findForUrl(storyUrl)?.metadata
                    val source = metadata?.name?.takeIf { it.isNotBlank() } ?: StoryIds.sourceLabel(storyUrl)
                    val story = Story(
                        id = StoryIds.storyId(storyUrl = storyUrl, chapterUrl = chapterUrl,
                            title = res.optString("story_title").ifBlank { hit.title }, source = source),
                        title = res.optString("story_title").ifBlank { hit.title },
                        author = res.optString("author").ifBlank { hit.author },
                        // The search result is the story-level source of truth.
                        // Chapter parsers sometimes return a site/default cover
                        // belonging to another item; only use it when the search
                        // result itself has no cover.
                        coverUrl = hit.coverUrl.ifBlank { res.optString("cover_url") },
                        totalChapters = res.optInt("total_chapters", 0),
                        tags = listOf("Tim kiem"),
                        color = DEFAULT_ACCENT,
                        currentChapter = 1,
                        source = source,
                        storyUrl = storyUrl,
                        mirrorUrls = candidates.filterNot { it == storyUrl },
                        chapterUrl = chapterUrl,
                        nextUrl = res.chapterLink("next_chapter_url"),
                        chapterTitle = res.optString("chapter_title"),
                        extensionId = pinnedExtId,
                        readText = readText,
                        isComic = NovelBookExtensionPolicy.isComicType(metadata?.type),
                    )
                    if (fromDetailStoryId != null) {
                        if (!s.storyDetail.isOpen || s.storyDetail.story?.id != fromDetailStoryId) {
                            _ui.update { it.copy(webOpeningUrl = null) }
                            return@launch
                        }
                        closeStoryDetail()
                    }
                    persistProgress()
                    _ui.update {
                        it.copy(
                            webOpeningUrl = null,
                            activeStory = story,
                            comicImages = emptyList(),
                            comicPageIndex = 0,
                            isPlayerOpen = true,
                            hiddenMiniPlayerStoryId = null,
                            sheet = null,
                            isKaraoke = false,
                            activeSentenceIndex = 0,
                            chapterNumber = 1,
                            chapterTitle = story.chapterTitle,
                        )
                    }
                    playChapterUrl(chapterUrl, story)
                    return@launch
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e.message
                }
            }
            val failMsg = lastError ?: "Không mở được chương 1 của truyện này."
            _ui.update { cur ->
                if (fromDetailStoryId != null && (!cur.storyDetail.isOpen || cur.storyDetail.story?.id != fromDetailStoryId)) {
                    return@update cur.copy(webOpeningUrl = null)
                }
                cur.copy(
                    webOpeningUrl = null,
                    webError = failMsg,
                    errorMessage = failMsg,
                    storyDetail = if (fromDetailStoryId != null && cur.storyDetail.isOpen) {
                        cur.storyDetail.copy(errorMessage = failMsg)
                    } else cur.storyDetail,
                )
            }
        }
    }

    /** Mo 1 URL chuong va phat ngay (dung cho luong "bam ket qua la nghe"). */
    private fun playChapterUrl(chapterUrl: String, baseStory: Story) =
        loadChapter(chapterUrl, autoPlay = !baseStory.isComic && !baseStory.readText, baseStory = baseStory, resumeSentence = 0, chapterNumberHint = 1)

    // ---------- paste ----------
    fun setAutoOpenClipboardLink(enabled: Boolean) {
        _ui.update { it.copy(autoOpenClipboardLink = enabled) }
        persist()
    }

    internal fun offerClipboardLink(text: String) {
        if (!s.autoOpenClipboardLink) return
        val url = UrlPolicy.normalizeHttpOrHttps(text) ?: return
        if (url == lastOfferedClipboardLink || s.currentTab != Tab.HOME || s.pasteOpen ||
            s.isPlayerOpen || s.storyDetail.isOpen || s.standaloneSettingsRoute != null ||
            s.sheet != null || s.novelbook.exploreExt != null
        ) return

        lastOfferedClipboardLink = url
        _ui.update { it.copy(pasteOpen = true, paste = PasteState(url = url)) }
    }

    fun openPaste() = _ui.update { it.copy(pasteOpen = true, paste = PasteState()) }
    fun closePaste() = _ui.update { it.copy(pasteOpen = false) }
    fun setPasteUrl(u: String) = _ui.update { it.copy(paste = it.paste.copy(url = u, clipErr = false, error = null)) }

    fun markClipboardEmpty() = _ui.update { it.copy(paste = it.paste.copy(clipErr = true)) }
    fun clearPasteResult() = _ui.update { it.copy(paste = it.paste.copy(result = null)) }

    private fun openWithMode(story: Story, readText: Boolean) {
        val existing = (listOfNotNull(s.activeStory) + s.libraryItems + s.historyItems).firstOrNull {
            sameStory(it, story) && StoryIds.chapterKey(it.chapterUrl) == StoryIds.chapterKey(story.chapterUrl)
        }
        val target = (existing ?: story).copy(readText = !story.isComic && readText)
        openPlayer(target, exactChapter = true)
        if (s.textChapter != null && !story.isComic) {
            if (readText) openTextReader()
            else if (s.isTextReader) listenFromReader()
            else if (!s.isPlaying && !s.isBuffering) togglePlay()
        }
    }

    fun openPastedStory(readText: Boolean = false) {
        val story = s.paste.result?.story ?: return
        closePaste()
        openWithMode(story, readText)
    }

    fun analyzeLink(link: String) {
        val url = UrlPolicy.normalizeHttpOrHttps(link)
        if (url == null) {
            _ui.update {
                it.copy(paste = it.paste.copy(error = "Chỉ hỗ trợ liên kết HTTP/HTTPS hợp lệ"))
            }
            return
        }
        analyzeLinkJob?.cancel()
        _ui.update { it.copy(paste = it.paste.copy(analyzing = true, step = 1, error = null, result = null)) }
        analyzeLinkJob = viewModelScope.launch(Dispatchers.IO) {
            ensureReady()
            try {
                _ui.update { it.copy(paste = it.paste.copy(step = 1)) }
                val res = JSONObject(ReadingEngine.resolveLinkForListen(url))
                _ui.update { it.copy(paste = it.paste.copy(step = 2)) }
                val storyTitle = listOf(
                    res.optString("story_title"),
                    res.optString("title"),
                ).firstOrNull { it.isNotBlank() } ?: "Truyện"
                val coverUrl = res.optString("cover_url")
                val chapterUrl = res.optString("chapter_url").ifBlank { url }
                val nextUrl = res.chapterLink("next_url")
                val prevUrl = res.chapterLink("prev_url")
                val chTitle = res.optString("title", "")
                val source = StoryIds.sourceLabel(chapterUrl)
                val author = res.optString("author").ifBlank { source }
                val totalChapters = res.optInt("total_chapters", 0)
                val tocIdx = res.optInt("toc_index", 0)
                val extId = res.optString("extension_id").takeIf { it.isNotBlank() }
                    ?: com.novel.book.app.engine.extensions.NovelBookExtensionStore.findForUrl(chapterUrl)?.id
                val storyUrl = res.optString("story_url").takeIf { it.isNotBlank() }
                    ?: ReadingEngine.resolveStoryUrl(chapterUrl).ifBlank { null }
                val sid = StoryIds.storyId(storyUrl = storyUrl, chapterUrl = chapterUrl, title = storyTitle, source = source)
                val story = Story(
                    id = sid, title = storyTitle, author = author,
                    coverUrl = coverUrl, totalChapters = totalChapters, tags = listOf("Nhập khẩu"),
                    color = DEFAULT_ACCENT,
                    currentChapter = if (tocIdx > 0) tocIdx else 1,
                    source = source,
                    storyUrl = storyUrl, chapterUrl = chapterUrl, nextUrl = nextUrl, prevUrl = prevUrl,
                    chapterTitle = chTitle,
                    extensionId = extId,
                    isComic = res.optBoolean("is_comic", false),
                )
                delay(120)
                _ui.update { it.copy(paste = it.paste.copy(analyzing = false, step = 3, result = PasteResult(story, source))) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _ui.update {
                    it.copy(paste = it.paste.copy(analyzing = false, error = e.message ?: "Không phân tích được link"))
                }
            }
        }
    }

    fun importEpub(uri: Uri) {
        importEpubJob?.cancel()
        _ui.update { it.copy(epubImport = EpubImportState(importing = true)) }
        importEpubJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                ensureReady()
                val result = epubImporter.import(uri)
                _ui.update {
                    it.copy(
                        epubImport = EpubImportState(
                            importing = false,
                            fileName = result.story.localFileName.orEmpty(),
                            result = result,
                        ),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _ui.update {
                    it.copy(epubImport = EpubImportState(error = e.message ?: "Không nhập được EPUB"))
                }
            }
        }
    }
    fun clearEpubImport()=_ui.update{it.copy(epubImport=EpubImportState())}
    private fun importedEpubStory(): Story? {
        val state = s
        val imported = state.epubImport.result?.story ?: return null
        return state.activeStory?.takeIf { it.id == imported.id }
            ?: (state.libraryItems.asSequence() + state.historyItems.asSequence())
                .filter { it.id == imported.id }
                .maxByOrNull { it.updatedAt }
            ?: imported
    }

    fun openImportedEpub(readText: Boolean) {
        val story = importedEpubStory() ?: return
        clearEpubImport()
        openWithMode(story, readText)
    }

    fun saveImportedEpub(openLibrary: Boolean = true) {
        val story = importedEpubStory() ?: return
        saveToLibrary(story)
        clearEpubImport()
        if (openLibrary) setTab(Tab.LIBRARY)
    }

    // ---------- media metadata ----------
    private fun publishPlayback() {
        val st = s.activeStory
        if (st?.isComic == true || s.isTextReader) {
            val meta = PlaybackMetadata()
            _ui.update { it.copy(playback = meta) }
            syncPlaybackService(meta)
            return
        }
        val meta = PlaybackMetadata(
            storyId = st?.id ?: "",
            storyTitle = st?.title ?: "NovelBook",
            author = st?.author ?: "",
            chapterTitle = s.chapterTitle,
            chapterIndex = s.chapterNumber,
            totalChapters = st?.totalChapters ?: s.tocUrls.size,
            coverUrl = st?.coverUrl ?: "",
            source = st?.source,
            positionMs = s.positionMs,
            durationMs = s.durationMs.coerceAtLeast(1L),
            speed = s.speed,
            voiceId = s.selectedVoice,
            isPlaying = s.isPlaying,
            isBuffering = s.isBuffering,
            hasPrevious = !st?.prevUrl.isNullOrBlank() ||
                s.chapterItems.any { item -> item.index == (st?.currentChapter ?: s.chapterNumber) - 1 },
            hasNext = !st?.nextUrl.isNullOrBlank() ||
                s.chapterItems.any { item -> item.index == (st?.currentChapter ?: s.chapterNumber) + 1 },
        )
        _ui.update { it.copy(playback = meta) }
        syncPlaybackService(meta)
    }

    private fun syncPlaybackService(meta: PlaybackMetadata) {
        val story = s.activeStory
        if (mediaSessionDismissed || story == null || story.isComic || s.isTextReader) {
            runCatching { ReadingPlaybackService.stop(getApplication()) }
        } else {
            runCatching { ReadingPlaybackService.update(getApplication(), meta) }
        }
    }

    fun filteredChapterItems(): List<ChapterUiModel> {
        val all = s.chapterItems
        return when(s.chapterFilter){ChapterFilter.LISTENING->all.filter{it.isCurrent||it.status==ChapterListenStatus.IN_PROGRESS};ChapterFilter.HEARD->all.filter{it.status==ChapterListenStatus.COMPLETED};ChapterFilter.ALL->all}
    }

    /** Final small atomic snapshot; does not depend on viewModelScope staying alive. */
    private fun persistProgressNow() {
        val generation = Store.writeGeneration()
        val story = s.activeStory ?: return
        val url = story.chapterUrl ?: return
        val sentenceCount = if (story.isComic) s.comicImages.size else s.sentences.size
        if (sentenceCount == 0) return
        val sentenceIndex = currentUnit().coerceAtLeast(0)
        val offset = currentTextOffset(sentenceIndex)
        val progress = if (story.isComic) s.progress
            else s.textChapter?.fraction(offset) ?: (sentenceIndex.toFloat() / sentenceCount).coerceIn(0f, 1f)
        val now = System.currentTimeMillis()
        val saved = story.copy(
            currentChapter = s.chapterNumber,
            chapterTitle = s.chapterTitle,
            sentenceIndex = sentenceIndex,
            sentenceCount = sentenceCount,
            textOffset = offset,
            readText = s.isTextReader,
            progress = progress,
            positionMs = if (s.isTextReader) (s.durationMs * progress).toLong() else s.positionMs,
            updatedAt = now,
            lastListenedAt = if (story.isComic) 0L else now,
        )
        val chapterId = StoryIds.chapterId(url, s.chapterNumber)
        Store.withWriteGeneration(generation) {
        runCatching { ReadingEngine.historyUpsert(storyToJson(saved)) }
        runCatching { ReadingEngine.libraryUpsert(storyToJson(saved)) }
        runCatching {
            Store.upsertProgress(saved.id, buildJsonObject {
                put("chapterId", JsonPrimitive(chapterId)); put("chapterUrl", JsonPrimitive(url))
                put("chapterTitle", JsonPrimitive(s.chapterTitle)); put("chapterIndex", JsonPrimitive(s.chapterNumber))
                put("sentenceIndex", JsonPrimitive(sentenceIndex)); put("sentenceCount", JsonPrimitive(sentenceCount))
                put("textOffset", JsonPrimitive(saved.textOffset)); put("readText", JsonPrimitive(saved.readText))
                put("progress", JsonPrimitive(progress.toDouble())); put("positionMs", JsonPrimitive(saved.positionMs))
            })
        }
        }
    }

    override fun onCleared() {
        music.release()
        voicePreviewPlayer?.runCatching { release() }
        voicePreviewPlayer = null
        ReadingMediaBridge.unregister(mediaCommands)
        persistProgressNow()
        mediaSessionDismissed = true
        stopPlayback()
        if (pcmActive) pcmEngine.release()
        progressJob?.cancel()
        persistJob?.cancel()
        settingsPersistJob?.cancel()
        chapterLoadJob?.cancel()
        tocLoadJob?.cancel()
        webSearchJob?.cancel()
        autoSearchJob?.cancel()
        openFirstChapterJob?.cancel()
        voicePreviewJob?.cancel()
        analyzeLinkJob?.cancel()
        importEpubJob?.cancel()
        storyDetailJob?.cancel()
        exploreJob?.cancel()
        super.onCleared()
    }
}

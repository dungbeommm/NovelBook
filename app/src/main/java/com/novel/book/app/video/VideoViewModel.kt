package com.novel.book.app.video

import com.novel.book.app.presentation.MediaStats
import com.novel.book.app.presentation.MediaUsageTracker
import com.novel.book.app.presentation.PlayedItem

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.novel.book.app.NovelBookApplication
import com.novel.book.app.engine.AppLogger
import android.os.SystemClock
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import okhttp3.OkHttpClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import com.novel.book.app.presentation.MiniKind
import com.novel.book.app.presentation.MiniSession
import com.novel.book.app.presentation.readerSession
import com.novel.book.app.presentation.canRestoreFilm

internal data class SourceOption(val id: String, val name: String)

/** A browser detail route keeps the originating shelf/search independent of its source. */
internal data class VideoDetailRoute(
    val source: String, val titleId: String, val returnSource: String,
    val returnShelf: VideoShelf, val returnQuery: String, val returnTitles: List<Title>,
)
internal data class VideoState(
    val sources: List<SourceOption> = emptyList(),
    val source: String = "",
    val shelf: VideoShelf = VideoShelf.HOME,
    val library: ShelfData = ShelfData(),
    val query: String = "",
    val titles: List<Title> = emptyList(),
    val film: Film? = null,
    val index: Int = -1,
    val player: Player? = null,
    val playing: Boolean = false,
    val waiting: Boolean = false,
    val error: String? = null,
    val streams: List<String> = emptyList(),
    val stream: Int = 0,
    val video: List<TrackOption> = emptyList(),
    val audio: List<TrackOption> = emptyList(),
    val subtitles: List<TrackOption> = emptyList(),
    val manualVideo: Boolean = false,
    val speed: Float = 1f,
    val autoNext: Boolean = true,
    val videoAspect: Float = 16f / 9f,
    val detailRoute: VideoDetailRoute? = null,
    val selectedSavedKey: String? = null,
    val categories: List<VideoCategory> = emptyList(),
    val category: String? = null,
    val categoryError: Boolean = false,
) {
    val episode get() = film?.episodes?.getOrNull(index)
    val saved get() = library.saved.any { it.source == source && it.title.id == film?.title?.id }
    fun history(titleId: String, episodeId: String? = null) = library.history.firstOrNull {
        it.source == source && it.title.id == titleId && (episodeId == null || episodeId == it.episode)
    }
}

/** Resume the last episode only if the selected source still lists it. */
internal fun VideoState.quickPlayIndex(film: Film): Int {
    val episodeId = history(film.title.id)?.episode ?: return 0
    return film.episodes.indexOfFirst { it.id == episodeId }.coerceAtLeast(0)
}

/** Keep the list/header rendered under the child while its source or detail loads. */
internal fun VideoState.browserPage(): VideoState {
    val route = detailRoute ?: return this
    return copy(source = route.returnSource, shelf = route.returnShelf, query = route.returnQuery,
        titles = route.returnTitles, film = null, waiting = false, error = null, detailRoute = null)
}

internal fun VideoState.searchPage(value: String): VideoState? {
    val next = value.take(160)
    if (shelf != VideoShelf.HOME || source.isBlank() || query == next || film != null ||
        detailRoute != null || sources.none { it.id == source }) return null
    return copy(query = next, titles = emptyList())
}

internal data class Clock(val position: Long = 0, val duration: Long = 0)

internal class VideoViewModel(app: Application) : AndroidViewModel(app) {
    val deviceVolume by lazy {
        VideoDeviceVolume(getApplication<Application>().getSystemService(android.media.AudioManager::class.java), viewModelScope)
    }
    val gestureSettings by lazy { VideoGestureSettings(getApplication<Application>(), viewModelScope) }
    private val library = VideoLibrary()
    private val mutable = MutableStateFlow(VideoState())
    val state = mutable.asStateFlow()
    private val presentation = MutableStateFlow(false)
    val expanded = presentation.asStateFlow()
    private val minimizedHidden = MutableStateFlow(false)
    val miniHidden = minimizedHidden.asStateFlow()
    private val progress = MutableStateFlow(Clock())
    val time = progress.asStateFlow()
    private var ui: VideoState
        get() = mutable.value
        set(value) { mutable.value = value }
    private var request: Job? = null
    private var ticker: Job? = null
    private var player: ExoPlayer? = null
    private var media: Media? = null
    private var transport: OkHttpClient? = null
    private var ready = false
    private var firstFrameStartedAt: Long? = null
    private var retries = 0
    private var playWanted = true
    private var started = false
    private var resumed = false
    private var pip = false
    private var retryAction: (() -> Unit)? = null
    private val allowed get() = mayPlay(started, resumed, pip)

    private val reader get() = getApplication<NovelBookApplication>().getPlayerViewModel()
    private var dockJob: Job? = null
    private var restoredPaused = false

    /** Only the playback VM participates. The catalog VM never owns the dock. */
    fun connectMiniPlayer() {
        if (dockJob != null) return
        dockJob = viewModelScope.launch {
            reader.miniSessions.session.collectLatest { owner ->
                if (owner == null) return@collectLatest
                if (owner.kind != MiniKind.FILM) {
                    if (ui.episode != null || presentation.value) closePlayback()
                    return@collectLatest
                }
                if (ui.episode != null || presentation.value) return@collectLatest
                val settings = reader.ui.first { it.settingsLoaded }
                if (!settings.videoUnlocked || settings.isPlayerOpen || settings.isPlaying) {
                    releaseFilmDock(owner)
                    return@collectLatest
                }
                val app = getApplication<Application>()
                val restored = try {
                    withContext(Dispatchers.IO) {
                        NovelBookExtensionStore.init(app)
                        val catalog = library.read(app)
                        val mark = catalog.history.firstOrNull { it.key == owner.id } ?: return@withContext null
                        val sources = NovelBookExtensionStore.videoExtensions().map { SourceOption(it.id, filmSourceLabel(it.metadata.name)) }
                        if (sources.none { it.id == mark.source }) return@withContext null
                        val film = library.restoredFilm(app, mark)
                        VideoState(sources = sources, source = mark.source, library = catalog, film = film,
                            index = film.episodes.indexOfFirst { it.id == mark.episode }) to mark
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    null
                }
                // A late read cannot override an explicit open or switch to a reader.
                if (!owner.canRestoreFilm(reader.miniSessions.session.value, reader.currentUi().videoUnlocked,
                        presentation.value, ui.episode != null)) return@collectLatest
                if (restored == null) {
                    releaseFilmDock(owner)
                    return@collectLatest
                }
                val (state, mark) = restored
                playWanted = false
                restoredPaused = true
                progress.value = Clock(resumeMs(mark.position, mark.duration), mark.duration)
                ui = state
            }
        }
    }

    private fun releaseFilmDock(owner: MiniSession? = reader.miniSessions.session.value) {
        if (owner?.kind == MiniKind.FILM && owner == reader.miniSessions.session.value) {
            reader.miniSessions.select(reader.currentUi().readerSession())
        }
    }

    /** Browser state is separate from this playback owner. Start with the
     * already-resolved film instead of reloading its detail and episode list. */
    fun playFromBrowser(browser: VideoState, index: Int) {
        val film = browser.film ?: return
        val episode = film.episodes.getOrNull(index) ?: return
        if (ui.source == browser.source && ui.film?.title?.id == film.title.id && ui.episode?.id == episode.id) {
            expand()
            resumeByUser()
            return
        }
        closeEpisode()
        val history = (ui.library.history + browser.library.history)
            .sortedByDescending { it.updated }.distinctBy { it.key }
        ui = VideoState(sources = browser.sources, source = browser.source, shelf = browser.shelf,
            library = browser.library.copy(history = history), film = film, speed = ui.speed, autoNext = ui.autoNext)
        presentation.value = true
        play(index)
    }

    fun playTitle(source: String, titleId: String) {
        if (ui.source == source && ui.film?.title?.id == titleId && ui.episode != null) {
            expand()
            resumeByUser()
            return
        }
        presentation.value = true
        open(source, VideoShelf.HISTORY, titleId)
    }

    fun openEpisode(source: String, titleId: String, episodeId: String) {
        if (ui.source == source && ui.film?.title?.id == titleId && ui.episode?.id == episodeId) {
            expand()
            resumeByUser()
            return
        }
        presentation.value = true
        if (dockJob != null) {
            reader.miniSessions.select(MiniSession(MiniKind.FILM, playbackKey(source, titleId, episodeId)))
        }
        open(source, VideoShelf.HISTORY, titleId, episodeId)
    }

    fun expand() {
        if (ui.episode != null) {
            minimizedHidden.value = false
            presentation.value = true
            if (restoredPaused) {
                restoredPaused = false
                resolve()
            }
        }
    }

    fun minimize() {
        checkpoint()
        if (ui.episode == null) closePlayback()
        else {
            minimizedHidden.value = false
            presentation.value = false
        }
    }

    // X on the native mini dock is deliberately NOT stop/release. It also
    // cancels the intent to auto-play if the source is still resolving.
    fun hideMiniPlayer() {
        if (ui.episode == null) return
        playWanted = false
        player?.pause()
        checkpoint()
        minimizedHidden.value = true
        presentation.value = false
    }

    fun closePlayback() {
        closeEpisode()
        retryAction = null
        presentation.value = false
        minimizedHidden.value = false
        ui = ui.copy(film = null)
        releaseFilmDock()
    }

    fun open(source: String?, shelf: VideoShelf, titleId: String? = null, episodeId: String? = null) {
        closeEpisode()
        shelfRefresh?.cancel()
        categoryJob?.cancel()
        categoryJob = null
        val requestedSource = source ?: ui.browserPage().source
        ui = VideoState(shelf = shelf)
        val stamp = ShelfStamp()
        loadedShelf = null
        load({ open(source, shelf, titleId, episodeId) }, {
            NovelBookExtensionStore.init(getApplication<Application>())
            NovelBookExtensionStore.videoExtensions().map { SourceOption(it.id, filmSourceLabel(it.metadata.name)) } to
                library.read(getApplication<Application>())
        }) { (sources, data) ->
            loadedShelf = stamp
            val selected = sources.firstOrNull { it.id == requestedSource } ?: sources.firstOrNull()
            ui = ui.copy(sources = sources, source = selected?.id.orEmpty(), library = data)
            if (titleId != null && source != null) {
                detail(source, titleId, episodeId, quickPlay = episodeId == null)
            } else if (shelf == VideoShelf.HOME && selected != null) browse(selected.id, "")
        }
    }

    // Re-read only the source index and shelves after returning from playback or
    // extension settings. Do not interrupt a selected film or pending query.
    private class ShelfStamp {
        private val installed = NovelBookExtensionStore.allExtensions()
        private val revision = VideoLibrary.revision
        fun current() = revision == VideoLibrary.revision && installed === NovelBookExtensionStore.allExtensions()
    }

    private var loadedShelf: ShelfStamp? = null
    private var shelfRefresh: Job? = null

    fun activateShelf() {
        if (shelfRefresh?.isActive == true || loadedShelf?.current() == true) return
        if (ui == VideoState()) open(null, VideoShelf.HOME) else refreshShelf()
    }

    fun refreshShelf() {
        shelfRefresh?.cancel()
        val stamp = ShelfStamp()
        shelfRefresh = viewModelScope.launch {
            val result = try { withContext(Dispatchers.IO) {
                NovelBookExtensionStore.init(getApplication<Application>())
                NovelBookExtensionStore.videoExtensions().map { SourceOption(it.id, filmSourceLabel(it.metadata.name)) } to
                    library.read(getApplication<Application>())
            } } catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { return@launch }
            val (sources, data) = result
            loadedShelf = stamp
            val selected = sources.firstOrNull { it.id == ui.source }
            val hadSource = ui.source.isNotBlank()
            ui = ui.copy(sources = sources, library = data)
            if (!ui.waiting && ui.episode == null && ui.detailRoute == null && selected == null) {
                // Never send an existing query to a fallback extension. A temporary
                // disappearance must not silently replace a user's explicit selection.
                if (hadSource) {
                    categoryJob?.cancel()
                    categoryJob = null
                    ui = ui.copy(film = null, titles = emptyList(), category = null, categories = emptyList(), categoryError = false)
                } else if (ui.shelf == VideoShelf.HOME) {
                    sources.firstOrNull()?.let { browse(it.id, "") }
                }
            }
        }
    }

    private fun <T> load(retry: () -> Unit, task: suspend () -> T, apply: (T) -> Unit) {
        request?.cancel()
        retryAction = retry
        ui = ui.copy(waiting = true, error = null)
        request = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { task() }
                ensureActive()
                ui = ui.copy(waiting = false)
                apply(result)
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                ensureActive()
                ui = ui.copy(waiting = false, error = videoLoadFailureNotice(e))
            }
        }
    }

    /** A delayed IME callback can only change the query, never the selected extension. */
    fun search(query: String) {
        val page = ui.searchPage(query) ?: return
        browse(page.source, page.query)
    }

    private var categoryJob: Job? = null

    // Separate from search and detail loading. A broken optional script must never block home.
    private fun refreshCategories(source: String) {
        categoryJob?.cancel()
        categoryJob = viewModelScope.launch {
            val categories = try {
                withContext(Dispatchers.IO) { VideoSource(source).categories() }
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                ensureActive()
                if (ui.browserPage().source == source) ui = ui.copy(categoryError = true)
                return@launch
            }
            ensureActive()
            if (ui.browserPage().source != source) return@launch
            val old = ui.category
            val keep = old?.takeIf { id -> categories.any { it.id == id } }
            ui = ui.copy(categories = categories, category = keep, categoryError = false)
            if (old != keep && ui.shelf == VideoShelf.HOME && ui.detailRoute == null && ui.query.isBlank()) {
                browse(source, "")
            }
        }
    }

    fun selectCategory(id: String?) {
        if (ui.shelf != VideoShelf.HOME || ui.detailRoute != null || ui.query.isNotBlank() ||
            ui.category == id || (id != null && ui.categories.none { it.id == id })) return
        ui = ui.copy(category = id)
        browse(ui.source, "")
    }

    fun refreshResults() {
        if (ui.shelf == VideoShelf.HOME && ui.sources.any { it.id == ui.source } && ui.detailRoute == null) {
            refreshCategories(ui.source)
            browse(ui.source, ui.query)
        }
    }

    fun selectSource(id: String) {
        if (ui.shelf != VideoShelf.HOME || ui.detailRoute != null || id == ui.source ||
            ui.sources.none { it.id == id }) return
        browse(id, "")
    }

    private fun browse(source: String, query: String) {
        val changed = source != ui.source
        if (changed) ui = ui.copy(categories = emptyList(), category = null, categoryError = false)
        ui = ui.copy(source = source, query = query, shelf = VideoShelf.HOME, titles = emptyList(), film = null, detailRoute = null)
        if (changed || categoryJob == null) refreshCategories(source)
        val category = ui.category
        load({ browse(source, query) }, {
            if (query.isNotEmpty()) delay(350)
            VideoSource(source).browse(query, category)
        }) { ui = ui.copy(titles = it) }
    }

    fun selectSaved(key: String?) {
        if (key != null && (ui.shelf != VideoShelf.SAVED || ui.detailRoute != null ||
                ui.library.saved.none { it.key == key })) return
        ui = ui.copy(selectedSavedKey = key)
    }

    fun removeSaved(key: String) {
        val item = ui.library.saved.firstOrNull { it.key == key } ?: return
        shelfRefresh?.cancel()
        ui = ui.copy(selectedSavedKey = null, library = ui.library.copy(saved = ui.library.saved - item))
        library.write(getApplication<Application>(), item, false)
    }

    fun shelf(value: VideoShelf) {
        if (value == ui.shelf || ui.detailRoute != null) return
        selectSaved(null)
        if (value == VideoShelf.HOME && ui.sources.isNotEmpty()) {
            val source = ui.sources.firstOrNull { it.id == ui.source }
            if (source != null) return browse(source.id, ui.query)
            if (ui.source.isBlank()) return browse(ui.sources.first().id, "")
        }
        request?.cancel()
        ui = ui.copy(shelf = value, waiting = false, error = null)
    }

    /** Open the child immediately, including its own loading/retry state. Only the
     * browser VM uses this route; the separate playback/legacy VMs retain detail(). */
    fun openBrowserDetail(source: String, id: String) {
        val page = ui.browserPage()
        ui = ui.copy(selectedSavedKey = null, film = null, error = null, detailRoute = VideoDetailRoute(
            source, id, page.source, page.shelf, page.query, page.titles,
        ))
        detail(source, id)
    }

    fun closeBrowserDetail(): Boolean {
        if (ui.detailRoute == null) return false
        request?.cancel()
        retryAction = null
        ui = ui.browserPage()
        if (ui.shelf == VideoShelf.HOME && ui.source.isBlank() && ui.sources.isNotEmpty()) {
            browse(ui.sources.first().id, "")
        }
        return true
    }

    fun detail(source: String, id: String, resume: String? = null, quickPlay: Boolean = false) {
        if (source != ui.source) ui = ui.copy(source = source, query = "", titles = emptyList())
        load({ detail(source, id, resume, quickPlay) }, { VideoSource(source).detail(id) }) { film ->
            ui = ui.copy(film = film)
            val index = if (quickPlay) ui.quickPlayIndex(film) else film.episodes.indexOfFirst { it.id == resume }
            if (index >= 0) play(index)
            else if (resume != null) ui = ui.copy(error = "Không tìm thấy tập đã lưu.")
        }
    }

    fun favorite() {
        val film = ui.film ?: return
        val first = film.episodes.first()
        val item = Watch(ui.source, film.title, first.id, first.name, 0, 0, System.currentTimeMillis())
        shelfRefresh?.cancel()
        val save = !ui.saved
        val saved = if (save) listOf(item) + ui.library.saved
            else ui.library.saved.filterNot { it.source == item.source && it.title.id == item.title.id }
        ui = ui.copy(library = ui.library.copy(saved = saved))
        library.write(getApplication<Application>(), item, save)
    }

    fun play(index: Int) {
        val film = ui.film ?: return
        val episode = film.episodes.getOrNull(index) ?: return
        closeEpisode()
        retries = 0
        playWanted = true
        val mark = ui.history(film.title.id, episode.id)
        progress.value = if (mark == null) Clock() else Clock(resumeMs(mark.position, mark.duration), mark.duration)
        minimizedHidden.value = false
        ui = ui.copy(index = index, stream = 0, videoAspect = 16f / 9f)
        if (dockJob != null) {
            reader.miniSessions.select(MiniSession(MiniKind.FILM, playbackKey(ui.source, film.title.id, episode.id)))
            library.rememberEpisodes(getApplication<Application>(), ui.source, film)
        }
        resolve()
    }

    private fun resolve() {
        val film = ui.film ?: return
        val episode = ui.episode ?: return
        val source = ui.source
        val startedAt = SystemClock.elapsedRealtime()
        load(::resolve, { VideoSource(source).resolve(film.title.id, episode.id) }) { result ->
            AppLogger.d("Video", "Đã phân giải luồng: ${SystemClock.elapsedRealtime() - startedAt} ms")
            media = result
            ui = ui.copy(streams = result.streams.map { it.label }, stream = ui.stream.coerceIn(result.streams.indices))
            if (allowed && !minimizedHidden.value) prepare()
        }
    }

    private var usage: MediaUsageTracker? = null

    private fun prepare() {
        val selected = media ?: return
        val film = ui.film ?: return
        val episode = ui.episode ?: return
        val key = playbackKey(ui.source, film.title.id, episode.id)
        try {
            val engine = player ?: VideoPlayback.create(getApplication<Application>()).also { player = it }
            ready = false
            ui = ui.copy(player = engine, waiting = true, error = null, manualVideo = false,
                video = emptyList(), audio = emptyList(), subtitles = emptyList())
            engine.removeListener(listener)
            engine.addListener(listener)
            engine.setPlaybackSpeed(ui.speed)
            transport?.dispatcher?.cancelAll()
            val client = selected.policy.client(selected.streams[ui.stream])
            transport = client
            firstFrameStartedAt = SystemClock.elapsedRealtime()
            usage?.close()
            VideoPlayback.prepare(engine, selected, ui.stream, key, progress.value.position, client)
            usage = MediaUsageTracker(getApplication<Application>(), MediaStats.FILM, engine,
                PlayedItem(key, key.substringBeforeLast('/'), film.title.name, film.title.author))
            if (playWanted && allowed) startPlayback(engine)
            ticker?.cancel()
            ticker = viewModelScope.launch {
                var ticks = 0
                while (isActive) {
                    delay(500)
                    if (engine.isPlaying) {
                        updateClock()
                        if (++ticks % 10 == 0) checkpoint()
                    }
                }
            }
        } catch (_: Exception) {
            release()
            ui = ui.copy(waiting = false, error = "Không thể khởi tạo trình phát.")
        }
    }

    private fun startPlayback(engine: Player) {
        if (reader.currentUi().isPlaying) reader.pauseFromMedia()
        engine.play()
    }

    private val listener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            firstFrameStartedAt?.let {
                AppLogger.d("Video", "Khung hình đầu tiên: ${SystemClock.elapsedRealtime() - it} ms")
            }
            firstFrameStartedAt = null
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                val ratio = validVideoAspect(videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio / videoSize.height)
                ui = ui.copy(videoAspect = ratio)
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)) {
                playWanted = false
                checkpoint()
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (player !== this@VideoViewModel.player || player.playerError != null) return
            if (!ready && player.playbackState == Player.STATE_READY) {
                ready = true
                checkpoint()
            }
            if (events.contains(Player.EVENT_TRACKS_CHANGED) || events.contains(Player.EVENT_TRACK_SELECTION_PARAMETERS_CHANGED)) {
                ui = ui.copy(
                    video = VideoPlayback.tracks(player, C.TRACK_TYPE_VIDEO),
                    audio = VideoPlayback.tracks(player, C.TRACK_TYPE_AUDIO),
                    subtitles = VideoPlayback.tracks(player, C.TRACK_TYPE_TEXT),
                )
            }
            ui = ui.copy(playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
                waiting = player.playbackState == Player.STATE_BUFFERING)
            if (events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED) && player.playbackState == Player.STATE_ENDED) {
                checkpoint()
                val index = ui.index
                if (ui.autoNext && ui.film?.episodes?.getOrNull(index + 1) != null) {
                    viewModelScope.launch {
                        yield()
                        if (player === this@VideoViewModel.player && ui.index == index && allowed) play(index + 1)
                    }
                } else playWanted = false
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val failed = player ?: return
            val status = VideoPlayback.httpStatus(error)
            val policyFailure = VideoPlayback.policyFailure(error)
            viewModelScope.launch {
                yield()
                if (failed !== player || failed.playerError !== error) return@launch
                // Ordered fallback streams (direct -> proxy): a 403/404
                // on one route advances to the next instead of a dead
                // popup. Re-resolving would return the same route.
                val next = if (policyFailure == null && allowed)
                    nextFallbackStream(status, error.errorCode, ui.stream, media?.streams?.size ?: 0)
                else null
                if (next != null) {
                    AppLogger.d("Video", "Luồng ${ui.stream} lỗi (HTTP $status), chuyển dự phòng $next")
                    if (ready) updateClock()
                    ui = ui.copy(stream = next, error = null)
                    prepare()
                    return@launch
                }
                release()
                media = null
                if (policyFailure == null && refreshAllowed(status, retries) && allowed) {
                    retries++
                    ui = ui.copy(stream = 0)
                    resolve()
                } else {
                    val message = when {
                        policyFailure != null -> policyFailure.kind.notice
                        status != null -> "Máy chủ phim trả HTTP $status."
                        error.errorCode in 3000..3999 -> "Danh sách phát hoặc tệp phim sai định dạng."
                        error.errorCode in 4000..6999 -> "Thiết bị không hỗ trợ giải mã hoặc nội dung được bảo vệ."
                        else -> "Không tải được luồng phát. Kiểm tra kết nối mạng."
                    }
                    ui = ui.copy(waiting = false, error = message)
                }
            }
        }
    }

    fun lifecycle(started: Boolean, resumed: Boolean, pip: Boolean) {
        val previouslyAllowed = allowed
        this.started = started
        this.resumed = resumed
        this.pip = pip
        if (ui.episode == null) {
            // A history detail still resolving must not run a foreground
            // request indefinitely after the host is stopped.
            if (presentation.value) {
                if (!started) {
                    request?.cancel()
                    ui = ui.copy(waiting = false)
                } else if (allowed && !previouslyAllowed && ui.error == null && request?.isActive != true) {
                    retryAction?.invoke()
                }
            }
            return
        }
        val engine = player
        if (!allowed) {
            if (previouslyAllowed && engine != null && engine.playbackState != Player.STATE_ENDED) playWanted = engine.playWhenReady
            engine?.pause()
            checkpoint()
            if (!started) {
                request?.cancel()
                release()
                media = null
            }
        } else if (!restoredPaused && ui.error == null && (!minimizedHidden.value || playWanted)) {
            when {
                engine != null && playWanted -> startPlayback(engine)
                engine == null && media != null -> prepare()
                engine == null && request?.isActive != true -> resolve()
            }
        }
    }

    private fun resumeByUser() {
        if (ui.episode == null) return
        restoredPaused = false
        playWanted = true
        if (!allowed) return
        val engine = player
        when {
            engine != null -> {
                if (engine.playbackState == Player.STATE_ENDED) engine.seekTo(0)
                startPlayback(engine)
            }
            media != null -> prepare()
            request?.isActive != true -> { retries = 0; resolve() }
        }
    }

    fun toggle() {
        val engine = player
        if (engine == null) {
            // A paused hidden session may have released its surface/engine
            // while the Activity was stopped. Only this explicit action resumes.
            resumeByUser()
            return
        }
        if (engine.playbackState == Player.STATE_ENDED) {
            engine.seekTo(0)
            playWanted = true
        } else playWanted = !engine.playWhenReady
        if (playWanted && allowed) startPlayback(engine) else {
            engine.pause()
            checkpoint()
        }
    }

    fun stopFromSystem() {
        if (pip) pauseFromSystem() else closePlayback()
    }

    fun pauseForReaderAudio() {
        if (player?.playWhenReady == true) pauseFromSystem()
    }

    fun playFromSystem() {
        val engine = player ?: return
        if (engine.playbackState == Player.STATE_ENDED || !engine.playWhenReady) resumeByUser()
    }

    fun pauseFromSystem() {
        if (!playWanted && player?.playWhenReady != true) return
        playWanted = false
        player?.pause()
        checkpoint()
    }

    fun jump(forward: Boolean): Boolean {
        val engine = player ?: return false
        if (!engine.isCurrentMediaItemSeekable) return false
        val target = videoJumpTarget(engine.currentPosition, engine.duration, forward) ?: return false
        engine.seekTo(target)
        updateClock()
        return true
    }

    // Leave the chosen speed intact so release, cancellation and a new engine all restore it.
    fun holdSpeed(active: Boolean) {
        player?.setPlaybackSpeed(if (active) 2f else ui.speed)
    }

    fun seek(ms: Long) {
        val engine = player ?: return
        val duration = engine.duration.takeIf { it > 0L } ?: progress.value.duration
        if (duration <= 0L || !engine.isCurrentMediaItemSeekable) return
        engine.seekTo(ms.coerceIn(0L, duration))
        updateClock()
    }

    fun speed(value: Float) {
        ui = ui.copy(speed = value)
        player?.setPlaybackSpeed(value)
    }

    fun stream(index: Int) {
        if (index == ui.stream || media?.streams?.getOrNull(index) == null) return
        checkpoint()
        ui = ui.copy(stream = index)
        prepare()
    }

    fun track(type: Int, option: TrackOption?) {
        player?.let { VideoPlayback.choose(it, type, option) }
        if (type == C.TRACK_TYPE_VIDEO) ui = ui.copy(manualVideo = option != null)
    }

    fun toggleNext(value: Boolean) { ui = ui.copy(autoNext = value) }

    private fun updateClock() {
        val engine = player ?: return
        if (ready) progress.value = Clock(engine.currentPosition.coerceAtLeast(0), engine.duration.coerceAtLeast(0))
    }

    private fun checkpoint() {
        if (!ready) return
        updateClock()
        val film = ui.film ?: return
        val episode = ui.episode ?: return
        val clock = progress.value
        val mark = Watch(ui.source, film.title, episode.id, episode.name, clock.position,
            clock.duration, System.currentTimeMillis())
        val history = listOf(mark) + ui.library.history.filterNot {
            it.source == mark.source && it.title.id == mark.title.id && it.episode == mark.episode
        }
        ui = ui.copy(library = ui.library.copy(history = history))
        library.write(getApplication<Application>(), mark)
    }

    private fun release() {
        usage?.close()
        usage = null
        ticker?.cancel()
        transport?.dispatcher?.cancelAll()
        transport = null
        player?.let {
            checkpoint()
            it.removeListener(listener)
            it.release()
        }
        ready = false
        firstFrameStartedAt = null
        player = null
        ui = ui.copy(player = null, playing = false, waiting = false)
    }

    private fun closeEpisode() {
        restoredPaused = false
        request?.cancel()
        release()
        media = null
        ui = ui.copy(index = -1, error = null, streams = emptyList())
    }

    fun retry() {
        if (ui.episode != null) {
            retries = 0
            resolve()
        } else retryAction?.invoke()
    }

    fun back(): Boolean {
        if (closeBrowserDetail()) return true
        if (ui.episode != null) closeEpisode()
        else if (ui.film != null) ui = ui.copy(film = null, error = null)
        else return false
        return true
    }

    override fun onCleared() { release() }
}

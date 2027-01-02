package com.novel.book.app.presentation.screens

import com.novel.book.app.presentation.components.ReaderPullToRefresh
import com.novel.book.app.presentation.components.readerPressClick
import com.novel.book.app.presentation.AlbumArt
import com.novel.book.app.presentation.Song
import com.novel.book.app.presentation.components.BannerArtwork
import com.novel.book.app.presentation.components.PlayerBackdrop
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.musicTime
import com.novel.book.app.video.VideoCover
import com.novel.book.app.video.timestamp
import androidx.compose.ui.graphics.RectangleShape
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlurEffect
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import com.novel.book.app.video.Watch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.novel.book.app.LocalHomeLaunchFallback
import com.novel.book.app.LocalHomeLaunchReady
import com.novel.book.app.model.Story
import com.novel.book.app.model.Tab
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.engine.extensions.NovelBookBookItem
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookRepoItem
import com.novel.book.app.engine.extensions.NovelBookJsEngine
import com.novel.book.app.engine.extensions.NovelBookTab
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.ReaderSourceDropdownPreference
import com.novel.book.app.presentation.SettingsStore
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.LocalReaderPageHorizontalInsets
import com.novel.book.app.presentation.LocalDockRailFraction
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.CoverDefaults
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.ReaderPlayPauseButton
import com.novel.book.app.presentation.components.ReaderPlayPauseIcon
import com.novel.book.app.presentation.openExtensionsSettings
import com.novel.book.app.presentation.openSettingsRoute
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.openStoryDetailFromExplore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import org.json.JSONArray
import org.json.JSONException
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderArrowPreference as ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HomeTabActions(vm: PlayerViewModel) {
    ReaderGlassHeaderButton(onClick = vm::openPaste) {
        Icon(ReaderIcons.Link, "Mở truyện từ liên kết")
    }
    ReaderGlassHeaderButton(onClick = { vm.openSettingsRoute(SettingsRoute.ACCOUNT) }) {
        Icon(ReaderIcons.ContactsFill, "Quản lý tài khoản")
    }
}

@Composable
internal fun HomeScreen(
    vm: PlayerViewModel,
    ui: UiState,
    suggestions: HomeRecommendationContent,
    scrollBehavior: ScrollBehavior,
    padding: PaddingValues,
    films: List<Watch>,
    playFilm: (Watch) -> Unit,
) {
    val library = remember(ui.libraryItems, ui.activeStory) {
        ui.libraryItems.filterNot { it.id == placeholderStory.id }.distinctBy { it.id }.map { story ->
            ui.activeStory?.takeIf { it.id == story.id } ?: story
        }
    }
    val history = remember(ui.historyItems) { vm.historyStories().distinctBy { it.id } }
    val resumeStories = remember(ui.activeStory, history, library) {
        val savedProgress = library.filter { it.lastListenedAt > 0L || it.progress > 0f || (it.isComic && it.sentenceCount > 0) }
        (listOfNotNull(ui.activeStory) + history + savedProgress)
            .filterNot { it.id == placeholderStory.id }
            .distinctBy { it.id }
    }
    var recentTab by rememberSaveable { mutableIntStateOf(0) }
    val recentMusic = vm.music.recent.filterNot { it.id in vm.music.hiddenIds }.take(6)
    val recentFilms = remember(films) { recentMovies(films) }
    val novels = remember(resumeStories) { recentStories(resumeStories, comics = false) }
    val comicsHistory = remember(resumeStories) { recentStories(resumeStories, comics = true) }
    @Suppress("DEPRECATION")
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val windowInfo = LocalWindowInfo.current
    val windowFocused = windowInfo.isWindowFocused
    LaunchedEffect(windowFocused, ui.currentTab, ui.standaloneSettingsRoute, ui.autoOpenClipboardLink) {
        if (!ui.autoOpenClipboardLink || !windowFocused ||
            ui.currentTab != Tab.HOME || ui.standaloneSettingsRoute != null
        ) {
            return@LaunchedEffect
        }
        // Android only gives the app clipboard access once its window has focus.
        withFrameNanos {}
        if (windowInfo.isWindowFocused) {
            clipboard.getText()?.text?.let(vm::offerClipboardLink)
        }
    }
    var showRecommendationSettings by rememberSaveable { mutableStateOf(false) }
    val banner = remember(novels, comicsHistory) { bannerStories(novels.firstOrNull(), comicsHistory.firstOrNull()) }
    val homeList = remember { LazyListState() }
    val audio = suggestions.audio
    val comics = suggestions.comics
    val reportHomeReady = LocalHomeLaunchReady.current
    val song = recentMusic.firstOrNull()
    val launch = remember(banner.map { it.id to it.coverUrl }, song?.id, song?.artwork,
        LocalUiStyleConfig.current.isDark, windowInfo.containerSize) {
        HomeLaunchFrame(banner.size, song != null)
    }
    val ready = reportHomeReady != null && ui.launchHistoryLoaded && vm.music.recentLoaded &&
        suggestions.loaded && launch.complete
    LaunchedEffect(reportHomeReady, launch, ready) {
        if (reportHomeReady == null) return@LaunchedEffect
        reportHomeReady(false)
        if (ready) {
            // Let placement, Coil painters and the final Flow frame reach a complete draw.
            withFrameNanos { }
            withFrameNanos { }
            reportHomeReady(true)
        }
    }
    ReaderPullToRefresh(
        scrollBehavior = scrollBehavior,
        busy = audio.state.loading || comics.state.loading,
        enabled = audio.hasSource || comics.hasSource,
        headerInset = padding.calculateTopPadding(),
        onRefresh = {
            if (audio.hasSource) audio.retry()
            if (comics.hasSource) comics.retry()
        },
    ) {
        LazyColumn(
            state = homeList,
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = 16.dp + LocalBottomBarInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Keep the first key stable while history loads. Otherwise LazyColumn anchors
            // the first recommendation and positions a late-arriving banner above the viewport.
            item(key = "home_top") {
                Column(Modifier.onGloballyPositioned { launch.placed = it.size.width > 0 && it.size.height > 0 },
                    verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    ResumeBanner(banner, song, vm, ui, homeList, launch, reportHomeReady != null)
                    HomeRecommendations(
                        title = "Đề xuất truyện audio",
                        hasSource = audio.hasSource,
                        unavailableSelection = audio.unavailableSelection,
                        onSettings = { showRecommendationSettings = true },
                        recommendations = audio.state,
                        onBrowseSources = vm::openExtensionsSettings,
                        onRetry = audio.retry,
                        onOpen = vm::openStoryDetailFromExplore,
                    )
                }
            }
            item(key = "comic_recommendations", contentType = "recommendations") {
                HomeRecommendations(
                    title = "Đề xuất truyện tranh",
                    hasSource = comics.hasSource,
                    unavailableSelection = comics.unavailableSelection,
                    onSettings = { showRecommendationSettings = true },
                    recommendations = comics.state,
                    onBrowseSources = vm::openExtensionsSettings,
                    onRetry = comics.retry,
                    onOpen = vm::openStoryDetailFromExplore,
                )
            }
            if (resumeStories.isNotEmpty() || recentMusic.isNotEmpty() || recentFilms.isNotEmpty()) {
                item(key = "resume", contentType = "resume_section") {
                    HomeSection("Gần đây") {
                        val tabs = if (ui.videoUnlocked) listOf("Truyện chữ", "Truyện tranh", "Nhạc", "Phim")
                            else listOf("Truyện chữ", "Truyện tranh", "Nhạc")
                        val selected = recentTab.takeIf { it in tabs.indices } ?: 0
                        ReaderFilterTabs(
                            tabs = tabs, selectedTabIndex = selected,
                            onTabSelected = { recentTab = it },
                            modifier = Modifier.padding(horizontal = ReaderPageGutter, vertical = 4.dp).fillMaxWidth(),
                            minWidth = 60.dp,
                        )
                        when (selected) {
                            0, 1 -> {
                                val stories = if (selected == 0) novels else comicsHistory
                                if (stories.isEmpty()) RecentEmpty(if (selected == 0) "Chưa đọc hoặc nghe truyện chữ" else "Chưa đọc truyện tranh")
                                else HomeActivityList(stories, ui, onOpen = { vm.openStoryDetail(it) }) { story ->
                                    if (!story.isComic && !ui.isTextReader && ui.activeStory?.id == story.id && ui.sentences.isNotEmpty())
                                        vm.togglePlay()
                                    else vm.openPlayer(story)
                                }
                            }
                            2 -> if (recentMusic.isEmpty()) RecentEmpty("Chưa nghe nhạc") else ActivityCard {
                                recentMusic.forEach { song ->
                                    val active = song.id == vm.music.current?.id
                                    ActivityRow(song.title, listOfNotNull(song.artist,
                                        song.duration.takeIf { it > 0 }?.let(::musicTime)).joinToString(" · "),
                                        artwork = { AlbumArt(song, it.size(44.dp), 9.dp) },
                                        onOpen = {
                                            if (active) vm.music.expanded = true else vm.music.play(song, vm.music.recent)
                                        },
                                    ) {
                                        ReaderPlayPauseButton(playing = active && vm.music.playing, buffering = false,
                                            smooth = ui.smoothAnimations, size = 44.dp, iconSize = 19.dp,
                                            tint = if (active) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                            onClick = {
                                                if (active) vm.music.toggle()
                                                else vm.music.play(song, vm.music.recent, open = false)
                                            })
                                    }
                                }
                            }
                            3 -> if (recentFilms.isEmpty()) RecentEmpty("Chưa xem phim") else ActivityCard {
                                recentFilms.forEach { film ->
                                    val resume = { playFilm(film) }
                                    val progress = if (film.duration > 0) " / " + timestamp(film.duration) else ""
                                    ActivityRow(film.title.name, film.name.ifBlank { "Xem tiếp" } + " · " + timestamp(film.position) + progress,
                                        artwork = { VideoCover(film.title, it.size(44.dp, 58.dp).clip(RoundedCornerShape(9.dp))) },
                                        onOpen = resume,
                                    ) {
                                        IconButton(onClick = resume, minWidth = 44.dp, minHeight = 44.dp) {
                                            ReaderPlayPauseIcon(playing = false, buffering = false, smooth = ui.smoothAnimations,
                                                iconSize = 19.dp, tint = MiuixTheme.colorScheme.onSurface, describeAction = true)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    ReaderBottomSheet(
        show = showRecommendationSettings,
        title = "Tùy chỉnh đề xuất",
        onDismissRequest = { showRecommendationSettings = false },
        insideMargin = DpSize(16.dp, 8.dp),
    ) {
        val repoItems = remember(ui.novelbook.repoItems) { ui.novelbook.repoItems.values.flatten() }
        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
            RecommendationSourcePreference("Truyện audio", audio.sources, audio.selectedId, suggestions.loaded, repoItems) { id ->
                suggestions.selectSource(false, id)
            }
            RecommendationCategoryPreference("Danh mục truyện audio", audio, suggestions.selectCategory)
            RecommendationSourcePreference("Truyện tranh", comics.sources, comics.selectedId, suggestions.loaded, repoItems) { id ->
                suggestions.selectSource(true, id)
            }
            RecommendationCategoryPreference("Danh mục truyện tranh", comics, suggestions.selectCategory)
        }
    }
}

@Composable
private fun RecommendationSourcePreference(
    title: String,
    sources: List<NovelBookExtension>,
    storedId: String?,
    loaded: Boolean,
    repoItems: List<NovelBookRepoItem>,
    onSelect: (String?) -> Unit,
) {
    val context = LocalContext.current
    val icons = remember(context, sources, repoItems) {
        sources.associate { it.id to sourceMenuIconRequest(context, it, repoItems) }
    }
    val options = buildList {
        add(ReaderMenuAction("Tự động", icon = ReaderIcons.Refresh, selected = storedId == null) { onSelect(null) })
        sources.forEach { source ->
            val label = source.metadata.name
            add(ReaderMenuAction(
                title = label,
                customIcon = { modifier -> SourceMenuIcon(icons[source.id], label, modifier) },
                selected = source.id == storedId,
            ) { onSelect(source.id) })
        }
        if (storedId != null && sources.none { it.id == storedId }) {
            add(ReaderMenuAction("Nguồn đã chọn không khả dụng", icon = ReaderIcons.ThirdPartyAppsData, selected = true))
        }
    }
    ReaderSourceDropdownPreference(title = title, options = options, enabled = loaded)
}

private fun NovelBookTab.recommendationKey(): String =
    JSONArray().put(script).put(input).put(title).toString()

private fun String.toRecommendationTab(): NovelBookTab? = try {
    val values = JSONArray(this)
    val script = values.getString(0)
    val input = values.getString(1)
    val title = values.getString(2)
    if (values.length() == 3 && script.isNotBlank() && title.isNotBlank()) {
        NovelBookTab(title = title, input = input, script = script)
    } else null
} catch (_: JSONException) {
    null
}

private suspend fun recommendationCategories(source: NovelBookExtension): List<NovelBookTab> = coroutineScope {
    val home = async { loadRecommendationTabs { NovelBookJsEngine.home(source) } }
    val genres = async { loadRecommendationTabs { NovelBookJsEngine.genre(source) } }
    (home.await() + genres.await()).distinctBy { it.recommendationKey() }
}

private suspend fun loadRecommendationTabs(load: suspend () -> List<NovelBookTab>): List<NovelBookTab> =
    try {
        withTimeoutOrNull(12_000L) { load() }.orEmpty()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        emptyList()
    }

@Composable
private fun RecommendationCategoryPreference(
    title: String,
    feed: HomeRecommendationFeed,
    onSelect: (String, String?) -> Unit,
) {
    val source = feed.sources.firstOrNull { it.id == feed.selectedId } ?: return
    val categories by produceState<List<NovelBookTab>?>(null, source, feed.sourceConfig[source.id]) {
        value = null
        value = withContext(Dispatchers.IO) { recommendationCategories(source) }
    }
    val loadedTabs = categories
    if (loadedTabs == null) {
        BasicComponent(title = title, summary = "Đang tải danh mục…")
        return
    }
    val savedTab = feed.categoryId?.toRecommendationTab()
    val tabs = if (savedTab != null && savedTab !in loadedTabs) loadedTabs + savedTab else loadedTabs
    if (tabs.isEmpty()) {
        BasicComponent(title = title, summary = "Nguồn chưa có danh mục khả dụng")
        return
    }
    val selectedIndex = tabs.indexOfFirst { it.recommendationKey() == feed.categoryId } + 1
    ReaderDropdownPreference(
        title = title,
        items = listOf("Mặc định của nguồn") + tabs.map { it.title },
        selectedIndex = selectedIndex,
        onSelectedIndexChange = { index -> onSelect(source.id, tabs.getOrNull(index - 1)?.recommendationKey()) },
    )
}

internal data class HomeRecommendationShelf(
    val source: NovelBookExtension,
    val books: List<NovelBookBookItem>,
    val categoryId: String?,
)

internal data class HomeRecommendationsState(
    val loading: Boolean = false,
    val shelf: HomeRecommendationShelf? = null,
)

internal data class HomeRecommendationFeed(
    val sources: List<NovelBookExtension>,
    val selectedId: String?,
    val hasSource: Boolean,
    val categoryId: String?,
    val sourceConfig: Map<String, Map<String, String>>,
    val state: HomeRecommendationsState,
    val retry: () -> Unit,
) {
    val unavailableSelection: Boolean get() = selectedId != null && !hasSource
}

internal data class HomeRecommendationContent(
    val audio: HomeRecommendationFeed,
    val comics: HomeRecommendationFeed,
    val loaded: Boolean,
    val selectSource: (Boolean, String?) -> Unit,
    val selectCategory: (String, String?) -> Unit,
)

@Composable
internal fun rememberHomeRecommendationContent(ui: UiState): HomeRecommendationContent {
    val context = LocalContext.current
    val settings = remember(context) { SettingsStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val sourceChoices = remember(settings) { settings.homeRecommendationSources }
    val preferences by sourceChoices.collectAsState(initial = null)
    var foreground by remember { mutableIntStateOf(0) }
    LifecycleStartEffect(Unit) {
        foreground++
        onStopOrDispose {}
    }
    // Keep the default source order stable throughout a foreground session.
    val preferredSource = remember(foreground) { ui.selectedWebSearchSource }
    val sources = remember(ui.novelbook.installed, preferredSource) {
        ui.novelbook.installed.filter {
            it.enabled && (!it.scripts.home.isNullOrBlank() || !it.scripts.genre.isNullOrBlank())
        }.sortedByDescending { NovelBookExtensionStore.searchKeyFor(it) == preferredSource }
    }
    val audioSources = remember(sources) {
        sources.filter { NovelBookExtensionPolicy.isTextNovelType(it.metadata.type) }
    }
    val comicSources = remember(sources) {
        sources.filter { NovelBookExtensionPolicy.isComicType(it.metadata.type) }
    }
    val loaded = preferences != null && ui.novelbook.installedLoaded
    val categories = preferences?.categoryBySource.orEmpty()
    val config = ui.novelbook.configValues
    val audioId = preferences?.audioId
    val comicId = preferences?.comicId
    return HomeRecommendationContent(
        audio = rememberRecommendationFeed(audioSources, audioId, audioId?.let(categories::get), loaded, config, foreground),
        comics = rememberRecommendationFeed(comicSources, comicId, comicId?.let(categories::get), loaded, config, foreground),
        loaded = loaded,
        selectSource = { comic, id -> scope.launch { settings.saveHomeRecommendationSource(comic, id) } },
        selectCategory = { sourceId, category -> scope.launch { settings.saveHomeRecommendationCategory(sourceId, category) } },
    )
}

@Composable
private fun rememberRecommendationFeed(
    sources: List<NovelBookExtension>,
    selectedId: String?,
    categoryId: String?,
    loaded: Boolean,
    sourceConfig: Map<String, Map<String, String>>,
    foreground: Int,
): HomeRecommendationFeed {
    val activeSources = remember(sources, selectedId, loaded) {
        if (loaded) sources.filter { selectedId == null || it.id == selectedId }.take(2) else emptyList()
    }
    val activeConfig = remember(activeSources, sourceConfig) {
        sourceConfig.filterKeys { id -> activeSources.any { it.id == id } }
    }
    var retry by remember { mutableIntStateOf(0) }
    val state = rememberHomeRecommendations(activeSources, activeConfig, categoryId, foreground, retry)
    return HomeRecommendationFeed(
        sources, selectedId, activeSources.isNotEmpty(), categoryId, activeConfig, state,
    ) { retry++ }
}

@Composable
private fun rememberHomeRecommendations(
    sources: List<NovelBookExtension>,
    sourceConfig: Map<String, Map<String, String>>,
    categoryId: String?,
    foreground: Int,
    retry: Int,
): HomeRecommendationsState {
    val state by produceState(HomeRecommendationsState(), sources, sourceConfig, categoryId, foreground, retry) {
        if (foreground == 0) return@produceState
        val existing = value.shelf?.takeIf { shelf -> shelf.categoryId == categoryId && sources.any { it.id == shelf.source.id } }
        value = HomeRecommendationsState(loading = sources.isNotEmpty(), shelf = existing)
        val shelf = withContext(Dispatchers.IO) {
            for (source in sources) {
                val books = try {
                    withTimeoutOrNull(12_000L) {
                        val tab = if (categoryId == null) {
                            NovelBookJsEngine.home(source).ifEmpty { NovelBookJsEngine.genre(source) }.firstOrNull()
                        } else {
                            // The stored selection already contains the exact script and input.
                            categoryId.toRecommendationTab()
                        } ?: return@withTimeoutOrNull emptyList()
                        NovelBookJsEngine.browseTab(source, tab.script, tab.input, "").items
                            .filter { it.link.isNotBlank() && it.name.isNotBlank() }
                            .distinctBy { it.link }
                            .take(8)
                    }.orEmpty()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
                if (books.isNotEmpty()) return@withContext HomeRecommendationShelf(source, books, categoryId)
            }
            null
        }
        value = HomeRecommendationsState(shelf = shelf ?: existing)
    }
    return state
}

// Leave a short transition above the caption, including when titles wrap or text is enlarged.
internal fun coverClearFraction(heightPx: Int, captionPx: Int): Float =
    if (heightPx <= 0 || captionPx <= 0) .62f
    else (1f - captionPx.toFloat() / heightPx - .045f).coerceIn(.30f, .80f)

@Composable
internal fun BoxScope.GradientCoverArtwork(
    clearUntil: Float,
    coverBackdrop: LayerBackdrop? = null,
    cover: @Composable (Modifier) -> Unit,
) {
    val mask = remember(clearUntil) {
        Brush.verticalGradient(clearUntil to Color.Transparent, (clearUntil + .14f) to Color.Black)
    }
    if (com.novel.book.app.engine.RenderRecovery.restricted) {
        cover(Modifier.matchParentSize())
    } else if (isRuntimeShaderSupported()) {
        val layer = coverBackdrop ?: rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
        val ramp = remember(clearUntil) { ProgressiveBlur.Top.copy(startFraction = 1f, endFraction = clearUntil) }
        cover(Modifier.matchParentSize().layerBackdrop(layer))
        Spacer(Modifier.matchParentSize().drawBackdrop(
            backdrop = layer,
            shape = { RectangleShape },
            effects = { progressiveTextureBlurEffect(blurRadiusX = 50f, gradient = ramp) },
            progressiveGradient = ramp,
            onDrawFront = { drawRect(mask, blendMode = BlendMode.DstIn) },
        ))
    } else {
        cover(Modifier.matchParentSize())
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            cover(Modifier.matchParentSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(mask, blendMode = BlendMode.DstIn)
                }.blur(20.dp))
        }
    }
    val shade = remember(clearUntil) {
        Brush.verticalGradient(clearUntil to Color.Transparent,
            (clearUntil + (1f - clearUntil) * .55f) to Color.Black.copy(alpha = .37f),
            1f to Color.Black.copy(alpha = .65f))
    }
    Spacer(Modifier.matchParentSize().background(shade))
}

internal fun bannerStories(novel: Story?, comic: Story?): List<Story> =
    listOfNotNull(novel, comic).sortedByDescending { maxOf(it.updatedAt, it.lastListenedAt) }

internal enum class BannerLayout { EMPTY, SONG, STORY, PAIR, STORIES, FULL }

internal fun bannerLayout(stories: Int, music: Boolean) = when (stories) {
    0 -> if (music) BannerLayout.SONG else BannerLayout.EMPTY
    1 -> if (music) BannerLayout.PAIR else BannerLayout.STORY
    else -> if (music) BannerLayout.FULL else BannerLayout.STORIES
}

internal class HomeLaunchFrame(storyCount: Int, hasSong: Boolean) {
    var placed by mutableStateOf(false)
    var leftReady by mutableStateOf(storyCount == 0 || (storyCount == 1 && !hasSong))
    var storyReady by mutableStateOf(storyCount < 2 && (storyCount == 0 || hasSong))
    var musicReady by mutableStateOf(!hasSong)
    val complete get() = placed && leftReady && storyReady && musicReady
}

@Composable
private fun ResumeBanner(
    stories: List<Story>, song: Song?, vm: PlayerViewModel, ui: UiState, list: LazyListState,
    launch: HomeLaunchFrame, launching: Boolean,
) {
    val first = stories.firstOrNull()
    val second = stories.getOrNull(1)
    val layout = bannerLayout(stories.size, song != null)
    val window = LocalWindowInfo.current.containerSize
    val dimensions = when (layout) {
        BannerLayout.EMPTY -> return
        BannerLayout.SONG -> Modifier.height(100.dp)
        BannerLayout.STORY -> Modifier.height(124.dp)
        BannerLayout.PAIR -> Modifier.height(144.dp)
        BannerLayout.STORIES, BannerLayout.FULL -> Modifier.aspectRatio(1.85f)
    }
    val gap = 10.dp
    val corner = 18.dp * (LocalMiuixAppearance.current.tuning().corner / 100f)
    val shape = RoundedCornerShape(corner)
    val inset = 8.dp
    val open: (Story) -> Unit = { story ->
        vm.openPlayer(story)
        if (!story.isComic && !story.readText && ui.activeStory?.id == story.id && !ui.isTextReader)
            vm.togglePlayIfPaused()
    }
    if (window.width > window.height) {
        LandscapeResumeBanner(stories, song, vm, ui, list, launch, launching, corner, open)
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter).then(dimensions)) {
        val height = maxHeight
        val split = first != null && (second != null || song != null)
        val story = if (split) second else first
        val bannerPx = constraints.maxHeight
        val visible by remember(list, bannerPx) {
            derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < bannerPx }
        }
        val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
        val render = visible && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && ui.currentTab == Tab.HOME && !ui.isPlayerOpen && !ui.storyDetail.isOpen &&
            !vm.music.expanded && ui.standaloneSettingsRoute == null && ui.sheet == null
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            val twoCovers = layout == BannerLayout.STORIES
            for (index in 0 until (if (twoCovers) 2 else if (split) 1 else 0)) {
                val first = stories[index]
                var caption by remember { mutableIntStateOf(0) }
                var loaded by remember(first.id, first.coverUrl) { mutableStateOf(first.coverUrl.isNullOrBlank()) }
                LaunchedEffect(launch, loaded, caption) {
                    if (index == 0) launch.leftReady = loaded && caption > 0
                    else launch.storyReady = loaded && caption > 0
                }
                Box(Modifier.weight(if (twoCovers) 1f else .42f).fillMaxHeight()
                    .readerPressClick { open(first) }.clip(shape)) {
                    GradientCoverArtwork(coverClearFraction(bannerPx, caption)) { modifier ->
                        CoverArt(first, modifier = modifier, corner = 0.dp, sizeHintPx = 560, onArtwork = { loaded = true })
                    }
                    BannerCaption(first, true, height < 180.dp,
                        Modifier.align(Alignment.BottomStart).fillMaxWidth().onSizeChanged { caption = it.height })
                }
            }
            if (!twoCovers) Column(Modifier.weight(.58f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                if (story != null) {
                    var art by remember(story.id, story.coverUrl) {
                        mutableStateOf(if (story.coverUrl.isNullOrBlank()) BannerArtwork(null) else null)
                    }
                    Box(Modifier.fillMaxWidth().weight(.65f).readerPressClick { open(story) }.clip(shape)) {
                        PlayerBackdrop("story:${story.id}", story.coverUrl, art,
                            render, ui.smoothAnimations && !launching, Modifier.matchParentSize(), launch) { launch.storyReady = it }
                        BoxWithConstraints(Modifier.fillMaxSize().padding(inset), contentAlignment = Alignment.CenterStart) {
                            val coverHeight = minOf(maxHeight, maxWidth * .59f)
                            Row(Modifier.fillMaxWidth().height(coverHeight), horizontalArrangement = Arrangement.spacedBy(inset)) {
                                CoverArt(story, modifier = Modifier.fillMaxHeight().aspectRatio(2f / 3f, matchHeightConstraintsFirst = true),
                                    corner = (corner - inset).coerceAtLeast(0.dp), sizeHintPx = 360, onArtwork = { art = BannerArtwork(it) })
                                BannerCaption(story, false, coverHeight < 100.dp, Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                }
                if (song != null) {
                    var art by remember(song.id, song.artwork) { mutableStateOf<BannerArtwork?>(null) }
                    BoxWithConstraints(Modifier.weight(.35f).fillMaxWidth().readerPressClick(onClickLabel = "Phát nhạc") { vm.music.playRecent(song) }.clip(shape)) {
                        PlayerBackdrop("music:${song.id}", song.artwork, art,
                            render, ui.smoothAnimations && !launching, Modifier.matchParentSize(), launch) { launch.musicReady = it }
                        val stacked = layout == BannerLayout.PAIR
                        val side = when (layout) {
                            BannerLayout.PAIR -> minOf(76.dp, maxWidth - 16.dp)
                            BannerLayout.SONG -> 64.dp
                            else -> bannerAlbumSide(maxHeight)
                        }
                        val albumInset = if (stacked) 8.dp else (maxHeight - side) / 2
                        val album: @Composable () -> Unit = {
                            key(song.id, song.artwork) {
                                AlbumArt(song, Modifier.size(side), (corner - albumInset).coerceAtLeast(0.dp)) { art = BannerArtwork(it) }
                            }
                        }
                        val labels: @Composable () -> Unit = {
                                Text(song.title, style = MiuixTheme.textStyles.body2, color = Color.White,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(song.artist, style = MiuixTheme.textStyles.footnote2, color = Color.White.copy(alpha = .9f),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (stacked) {
                            Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.SpaceEvenly,
                                horizontalAlignment = Alignment.CenterHorizontally) { album(); labels() }
                        } else Row(Modifier.fillMaxSize().padding(horizontal = albumInset),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            album()
                            Column(Modifier.weight(1f)) { labels() }
                        }
                    }
                }
            }
        }
    }
}

// Compute in pixels so identical children never split an odd rounding pixel.
internal data class LandscapeBannerSize(val storyWidth: Int, val storyHeight: Int, val album: Int)

internal fun landscapeBannerSize(
    width: Int, height: Int, gap: Int, stories: Int, music: Boolean, rail: Boolean,
): LandscapeBannerSize {
    val stacked = rail && stories == 2
    val columns = (if (stacked) 1 else stories) + if (music) 1 else 0
    if (columns == 0) return LandscapeBannerSize(0, 0, 0)
    val available = (width - gap * (columns - 1)).coerceAtLeast(0)
    val units = (if (stacked) 2 else stories * 2) + if (music) 1 else 0
    val side = minOf(height, available / units).coerceAtLeast(0)
    val row = if (stacked) ((side - gap) / 2).coerceAtLeast(0) else side
    val total = if (stacked) row * 2 + gap else side
    return LandscapeBannerSize(if (stories > 0) total * 2 else 0, if (stories > 0) row else 0,
        if (music) total else 0)
}

internal data class LandscapePlacement(
    val size: LandscapeBannerSize, val secondX: Int, val secondY: Int,
    val albumX: Int, val width: Int, val height: Int,
)

internal fun landscapePlacement(width: Int, rowCap: Int, railCap: Int, gap: Int,
    stories: Int, music: Boolean, railFraction: Float): LandscapePlacement {
    val row = landscapeBannerSize(width, rowCap, gap, stories, music, false)
    if (stories != 2) {
        val x = if (stories == 1 && music) row.storyWidth + gap else row.storyWidth
        return LandscapePlacement(row, 0, 0, x, x + row.album, maxOf(row.album, row.storyHeight))
    }
    val stack = landscapeBannerSize(width, railCap, gap, stories, music, true)
    val t = railFraction.coerceIn(0f, 1f)
    fun mix(a: Int, b: Int, fraction: Float) = (a + (b - a) * fraction).roundToInt()
    val height = mix(row.storyHeight, stack.storyHeight * 2 + gap, t)
    val span = mix(row.storyWidth * 2 + gap, stack.storyWidth, t)
    // Separate vertically before sharing the same horizontal space, also in reverse.
    val dy = mix(0, (height + gap + 1) / 2, (t * 2f).coerceAtMost(1f))
    val dx = mix((span + gap + 1) / 2, 0, (t * 2f - 1f).coerceAtLeast(0f))
    val album = if (music) height else 0
    val albumX = span + if (music) gap else 0
    return LandscapePlacement(LandscapeBannerSize(span - dx, height - dy, album),
        dx, dy, albumX, albumX + album, height)
}

@Composable
internal fun LandscapeResumeBanner(
    stories: List<Story>, song: Song?, vm: PlayerViewModel, ui: UiState, list: LazyListState,
    launch: HomeLaunchFrame, launching: Boolean, corner: Dp, open: (Story) -> Unit,
) {
    val railFraction = LocalDockRailFraction.current
    val insets = LocalReaderPageHorizontalInsets.current ?: WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    val safe = WindowInsets.safeDrawing
    val window = LocalWindowInfo.current.containerSize
    val bottom = LocalBottomBarInset.current
    val gap = 10.dp
    val shape = RoundedCornerShape(corner)
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    BoxWithConstraints(Modifier.fillMaxWidth().windowInsetsPadding(insets).padding(horizontal = ReaderPageGutter),
        contentAlignment = Alignment.TopCenter) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val gapPx = with(density) { gap.roundToPx() }
        val frame = with(density) {
            val viewport = window.height - safe.getTop(this) - maxOf(safe.getBottom(this), bottom.roundToPx())
            val cap = (viewport * .78f).toInt().coerceAtLeast(0)
            landscapePlacement(constraints.maxWidth, minOf(cap, 192.dp.roundToPx()),
                minOf(cap, 300.dp.roundToPx()), gapPx, stories.size, song != null, railFraction())
        }
        val size = frame.size
        val height = frame.height
        val visible by remember(list, height) {
            derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < height }
        }
        val render = visible && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && ui.currentTab == Tab.HOME &&
            !ui.isPlayerOpen && !ui.storyDetail.isOpen && !vm.music.expanded && ui.standaloneSettingsRoute == null && ui.sheet == null
        Box(Modifier.size(with(density) { frame.width.toDp() }, with(density) { height.toDp() })) {
            stories.forEachIndexed { index, story ->
                key(story.id, story.coverUrl) {
                    var art by remember { mutableStateOf(if (story.coverUrl.isNullOrBlank()) BannerArtwork(null) else null) }
                    val cardHeight = with(density) { size.storyHeight.toDp() }
                    val inset = minOf(8.dp, cardHeight / 10)
                    val coverHeight = cardHeight - inset * 2
                    val coverWidth = coverHeight * (2f / 3f)
                    val radius = (minOf(corner, cardHeight / 2) - inset).coerceIn(0.dp, coverWidth / 2)
                    Box(Modifier.absoluteOffset { if (index == 0) IntOffset.Zero else IntOffset(frame.secondX, frame.secondY) }
                        .size(with(density) { size.storyWidth.toDp() }, cardHeight)
                        .readerPressClick { open(story) }.clip(shape)) {
                        PlayerBackdrop("story:${story.id}", story.coverUrl, art, render, ui.smoothAnimations && !launching,
                            Modifier.matchParentSize(), launch) { ready ->
                            if (index == 0 && (stories.size > 1 || song != null)) launch.leftReady = ready
                            else launch.storyReady = ready
                        }
                        Row(Modifier.fillMaxSize().padding(inset), horizontalArrangement = Arrangement.spacedBy(inset)) {
                            CoverArt(story, modifier = Modifier.size(coverWidth, coverHeight), corner = radius,
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                sizeHintPx = 360, onArtwork = { art = BannerArtwork(it) })
                            BannerCaption(story, false, coverHeight < 100.dp, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
            if (song != null) key(song.id, song.artwork, song.metadataRevision) {
                var caption by remember { mutableIntStateOf(0) }
                var loaded by remember { mutableStateOf(false) }
                LaunchedEffect(launch, loaded, caption) { launch.musicReady = loaded && caption > 0 }
                Box(Modifier.absoluteOffset { IntOffset(frame.albumX, 0) }.size(with(density) { size.album.toDp() })
                    .readerPressClick(onClickLabel = "Phát nhạc") { vm.music.playRecent(song) }.clip(shape)) {
                    GradientCoverArtwork(coverClearFraction(size.album, caption)) { modifier ->
                        AlbumArt(song, modifier, 0.dp) { loaded = true }
                    }
                    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().onSizeChanged { caption = it.height }
                        .padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(song.title, style = MiuixTheme.textStyles.body2, color = Color.White,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, style = MiuixTheme.textStyles.footnote2, color = Color.White.copy(alpha = .9f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerCaption(story: Story, portrait: Boolean, small: Boolean, modifier: Modifier) {
    val reading = story.isComic || story.readText
    val progress = (story.progress.coerceIn(0f, 1f) * 100).toInt()
    val styles = MiuixTheme.textStyles
    val action: @Composable () -> Unit = {
        Box(Modifier.size(32.dp).background(Color.White.copy(alpha = .2f), RoundedCornerShape(50)),
            contentAlignment = Alignment.Center) {
            Icon(if (reading) ReaderIcons.Book else ReaderIcons.MusicPlay, null, Modifier.size(20.dp), tint = Color.White)
        }
    }
    val label = if (reading) "Đọc tiếp" else "Nghe tiếp"
    val title: @Composable () -> Unit = {
        Text(story.title, style = styles.body2, fontWeight = FontWeight.SemiBold, color = Color.White,
            maxLines = if (portrait || !small) 2 else 1, overflow = TextOverflow.Ellipsis)
    }
    val metadata: @Composable () -> Unit = {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val measurer = rememberTextMeasurer()
            fun fits(candidate: String) =
                measurer.measure(candidate, style = styles.footnote2).size.width <= constraints.maxWidth
            val compact = "${story.currentChapter} · $progress%"
            val text = bannerProgress(story.currentChapter, progress, ::fits).let {
                if ((portrait || small) && '\n' in it && fits(compact)) compact else it
            }
            Text(text, style = styles.footnote2, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    if (portrait) {
        Box(modifier.padding(8.dp)) {
            Column(Modifier.align(Alignment.BottomStart).padding(end = 36.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = styles.footnote2, color = Color.White.copy(alpha = .9f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                title()
                metadata()
            }
            Box(Modifier.align(Alignment.BottomEnd)) { action() }
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.Bottom) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                Box(Modifier.align(Alignment.TopEnd)) { action() }
                Text(label, Modifier.align(Alignment.BottomStart).padding(end = if (maxHeight < 52.dp) 34.dp else 0.dp),
                    style = styles.footnote2, color = Color.White.copy(alpha = .9f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            title()
            metadata()
        }
    }
}

internal fun bannerAlbumSide(height: Dp): Dp = (height - 12.dp).coerceIn(1.dp, 46.dp)

internal fun recommendationSize(originalWidth: Dp): DpSize =
    DpSize(originalWidth * .9f, (originalWidth / .75f + 42.dp) * .9f)

internal fun bannerProgress(chapter: Int, percent: Int, fits: (String) -> Boolean): String {
    val full = "Chương $chapter · $percent%"
    val short = "Ch. $chapter · $percent%"
    return when {
        fits(full) -> full
        fits(short) -> short
        else -> "Ch. $chapter\n$percent%"
    }
}

@Composable
private fun HomeRecommendations(
    title: String,
    hasSource: Boolean,
    recommendations: HomeRecommendationsState,
    unavailableSelection: Boolean,
    onSettings: () -> Unit,
    onBrowseSources: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (NovelBookBookItem, NovelBookExtension) -> Unit,
) {
    val cardShape = RoundedCornerShape(18.dp * (LocalMiuixAppearance.current.tuning().corner / 100f))
    HomeSection(title, onSettings = onSettings) {
        val shelf = recommendations.shelf
        if (shelf != null && hasSource) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val spacing = 12.dp
                val cardSize = recommendationSize(((maxWidth - ReaderPageGutter * 2 - spacing * 2) / 2.65f).coerceIn(1.dp, 146.dp))
                val rowState = key(shelf.source.id, shelf.categoryId) { rememberLazyListState() }
                LazyRow(
                    state = rowState,
                    contentPadding = PaddingValues(horizontal = ReaderPageGutter),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    items(shelf.books, key = { it.link }, contentType = { "home_recommendation_book" }) { book ->
                        val coverColor = CoverDefaults.colorForKey(book.link)
                        var caption by remember { mutableIntStateOf(0) }
                        val heightPx = with(androidx.compose.ui.platform.LocalDensity.current) { cardSize.height.roundToPx() }
                        Box(Modifier.size(cardSize)
                            .readerPressClick(onClick = { onOpen(book, shelf.source) }).clip(cardShape)) {
                            GradientCoverArtwork(clearUntil = minOf(.63f, coverClearFraction(heightPx, caption))) { modifier ->
                                CoverArt(
                                    colorHex = coverColor, imageUrl = book.cover, bookUrl = book.link,
                                    modifier = modifier, corner = 0.dp, fallbackKey = book.link, sizeHintPx = 360,
                                )
                            }
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                    .onSizeChanged { caption = it.height }
                                    .padding(horizontal = 9.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    book.name,
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    shelf.source.metadata.name,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = Color.White.copy(alpha = 0.76f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        } else if (recommendations.loading && hasSource && !LocalHomeLaunchFallback.current) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(size = 20.dp)
            }
        } else {
            Card(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter), insideMargin = PaddingValues(0.dp)) {
                ArrowPreference(
                    title = when {
                        unavailableSelection || recommendations.loading -> "Đổi nguồn đề xuất"
                        hasSource -> "Tải lại đề xuất"
                        else -> "Chọn nguồn truyện"
                    },
                    summary = when {
                        unavailableSelection -> "Nguồn đã chọn không khả dụng"
                        recommendations.loading -> "Nguồn hiện tại đang tải đề xuất"
                        hasSource -> "Danh mục chưa trả về truyện"
                        else -> "Bật tiện ích có danh mục khám phá"
                    },
                    onClick = when {
                        unavailableSelection || recommendations.loading -> onSettings
                        hasSource -> onRetry
                        else -> onBrowseSources
                    },
                )
            }
        }
    }
}

@Composable
private fun HomeSection(title: String, onSettings: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth()
                .then(if (onSettings != null) Modifier.readerPressClick(
                    onClickLabel = "Tùy chỉnh $title",
                    onClick = onSettings,
                ) else Modifier)
                .then(
                    Modifier.padding(start = TopAppBarDefaults.TitlePadding, end = ReaderPageGutter, top = 2.dp, bottom = 10.dp),
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            if (onSettings != null) Icon(
                ReaderIcons.ChevronForward,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        }
        content()
    }
}

@Composable
private fun RecentEmpty(message: String) {
    Text(message, Modifier.padding(horizontal = ReaderPageGutter, vertical = 12.dp),
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
}

internal fun recentStories(history: List<Story>, comics: Boolean): List<Story> =
    history.filter { it.isComic == comics }.sortedByDescending { maxOf(it.updatedAt, it.lastListenedAt) }
        .distinctBy { it.id }.take(6)

internal fun recentMovies(history: List<Watch>): List<Watch> =
    history.sortedByDescending { it.updated }.distinctBy { it.source to it.title.id }.take(6)

private fun recentActivity(history: List<Story>, limit: Int): List<Story> {
    val ordered = history.distinctBy(Story::id)
        .sortedByDescending { maxOf(it.updatedAt, it.lastListenedAt) }
    val recent = ordered.take(limit)
    val first = recent.firstOrNull() ?: return recent
    if (recent.any { it.isComic != first.isComic }) return recent
    val otherType = ordered.firstOrNull { it.isComic != first.isComic } ?: return recent
    return recent.take(limit - 1) + otherType
}

@Composable
internal fun RecentListeningSheet(vm: PlayerViewModel, ui: UiState) {
    val stories = remember(ui.historyItems) { recentActivity(vm.historyStories(), limit = 20) }
    ReaderBottomSheet(scrollBody = stories.isNotEmpty(),
        show = true,
        title = "Hoạt động gần đây",
        onDismissRequest = vm::closeSheet,
        insideMargin = DpSize(0.dp, 8.dp),
    ) {
        if (stories.isEmpty()) {
            Text(
                "Chưa có truyện đã đọc hoặc nghe",
                modifier = Modifier.padding(ReaderPageGutter),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        } else {
            Column(Modifier.fillMaxWidth().then(com.novel.book.app.presentation.LocalSheetScroll.current ?: Modifier.verticalScroll(rememberScrollState())).padding(bottom = 8.dp)) {
                HomeActivityList(
                    stories = stories,
                    ui = ui,
                    onOpen = { story ->
                        vm.closeSheet()
                        vm.openStoryDetail(story)
                    },
                    onPlay = { story ->
                        vm.closeSheet()
                        if (!story.isComic && !ui.isTextReader && ui.activeStory?.id == story.id && ui.sentences.isNotEmpty()) vm.togglePlay() else vm.openPlayer(story)
                    },
                )
            }
        }
    }
}

@Composable
private fun ActivityCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.padding(horizontal = ReaderPageGutter).fillMaxWidth(),
        insideMargin = PaddingValues(vertical = 4.dp),
        content = content,
    )
}

@Composable
private fun ActivityRow(
    title: String,
    subtitle: String,
    artwork: @Composable (Modifier) -> Unit,
    onOpen: () -> Unit,
    action: @Composable () -> Unit,
) {
    BasicComponent(
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
        startAction = { artwork(Modifier.padding(end = 12.dp)) },
        endActions = { action() },
        onClick = onOpen,
    ) {
        Text(title, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeActivityList(
    stories: List<Story>,
    ui: UiState,
    onOpen: (Story) -> Unit,
    onPlay: (Story) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    ActivityCard {
        stories.forEach { story ->
            val active = ui.activeStory?.id == story.id
            ActivityRow(
                story.title, story.chapterTitle.ifBlank { "Chương ${story.currentChapter}" },
                artwork = { CoverArt(story, modifier = it.size(44.dp, 58.dp), corner = 9.dp, sizeHintPx = 128) },
                onOpen = { onOpen(story) },
            ) {
                if (story.isComic || story.readText) {
                    IconButton(onClick = { onPlay(story) }, minWidth = 44.dp, minHeight = 44.dp) {
                        Icon(ReaderIcons.Book, "Đọc tiếp", tint = colors.onSurface, modifier = Modifier.size(19.dp))
                    }
                } else {
                    ReaderPlayPauseButton(
                        playing = active && ui.isPlaying, buffering = active && ui.isBuffering,
                        smooth = ui.smoothAnimations, size = 44.dp, iconSize = 19.dp,
                        tint = if (active) colors.primary else colors.onSurface,
                        onClick = { onPlay(story) },
                    )
                }
            }
        }
    }
}

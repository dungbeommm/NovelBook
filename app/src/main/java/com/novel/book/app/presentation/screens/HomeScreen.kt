package com.novel.book.app.presentation.screens

import com.novel.book.app.presentation.components.ReaderPullToRefresh
import com.novel.book.app.presentation.components.readerPressClick
import com.novel.book.app.presentation.DockLayoutButton
import com.novel.book.app.presentation.RecentMusic
import com.novel.book.app.video.Watch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.novel.book.app.LocalHomeLaunchFallback
import com.novel.book.app.LocalHomeLaunchReady
import com.novel.book.app.model.Story
import com.novel.book.app.model.StoryCategory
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
import com.novel.book.app.presentation.useGlassCards
import com.novel.book.app.presentation.theme.rememberCoverSeedColor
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
import top.yukonga.miuix.kmp.basic.CardDefaults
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
    DockLayoutButton(vm)
    ReaderGlassHeaderButton(onClick = vm::openPaste) {
        Icon(ReaderIcons.Link, "Mở truyện từ liên kết")
    }
    ReaderGlassHeaderButton(onClick = { vm.openSettingsRoute(SettingsRoute.ACCOUNT) }) {
        Icon(ReaderIcons.Profile, "Quản lý tài khoản")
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
    val visibleResume = remember(resumeStories) {
        recentActivity(resumeStories, limit = 6)
    }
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
    val audio = suggestions.audio
    val comics = suggestions.comics
    val reportHomeReady = LocalHomeLaunchReady.current
    val homeReady = suggestions.loaded && audio.initialContentReady && comics.initialContentReady
    LaunchedEffect(reportHomeReady, homeReady) {
        if (homeReady && reportHomeReady != null) {
            withFrameNanos { }
            withFrameNanos { }
            reportHomeReady()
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
            state = remember { androidx.compose.foundation.lazy.LazyListState() },
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = 16.dp + LocalBottomBarInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (resumeStories.isNotEmpty()) {
                val first = resumeStories.first()
                item("resume_feature") {
                    val ratio = first.progress.coerceIn(0f, 1f)
                    val colors = MiuixTheme.colorScheme
                    Box(Modifier.padding(horizontal = ReaderPageGutter).fillMaxWidth().aspectRatio(1.85f)
                        .clip(RoundedCornerShape(22.dp)).readerPressClick(onClick = { vm.openPlayer(first) })) {
                        CoverArt(first, modifier = Modifier.matchParentSize(), sizeHintPx = 860)
                        CoverArt(first, modifier = Modifier.matchParentSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(Brush.verticalGradient(
                                    .3f to Color.Transparent, .85f to Color.Black,
                                    startY = 0f, endY = size.height,
                                ), topLeft = Offset.Zero, blendMode = BlendMode.DstIn)
                            }.blur(24.dp), sizeHintPx = 860)
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                            0f to Color.Transparent, .38f to Color.Transparent, .74f to colors.surface.copy(alpha = .78f), 1f to colors.surface)))
                        Row(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 14.dp)) {
                                Text(if (first.isComic || first.readText) "Đọc tiếp" else "Nghe tiếp", color = colors.onSurface)
                                Text(first.title, style = MiuixTheme.textStyles.title4, color = colors.onSurface,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("Chương ${first.currentChapter} · ${(ratio * 100).toInt()}%", color = colors.onSurface,
                                    style = MiuixTheme.textStyles.footnote2)
                                Box(Modifier.padding(top = 8.dp).fillMaxWidth(.84f).height(4.dp)
                                    .clip(RoundedCornerShape(4.dp)).background(colors.onSurface.copy(alpha = .3f))) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth(ratio).background(colors.primary))
                                }
                            }
                            Box(Modifier.size(44.dp).background(colors.primary, RoundedCornerShape(22.dp)),contentAlignment = Alignment.Center) {
                                if (first.isComic || first.readText) Icon(ReaderIcons.Book, "Đọc tiếp", tint = colors.onPrimary)
                                else ReaderPlayPauseIcon(playing = false, buffering = false, smooth = ui.smoothAnimations,
                                    iconSize = 22.dp, tint = colors.onPrimary, describeAction = true)
                            }
                        }
                    }
                }
            }
            item(key = "audio_recommendations", contentType = "recommendations") {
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
            val recentMusic = vm.music.recent
            val recentFilms = films.distinctBy { it.source to it.title.id }.take(6)
            if (visibleResume.isNotEmpty() || recentMusic.isNotEmpty() || recentFilms.isNotEmpty()) {
                item(key = "resume", contentType = "resume_section") {
                    HomeSection("Gần đây") {
                        ReaderFilterTabs(
                            tabs = listOf("Truyện", "Nhạc", "Phim"),
                            selectedTabIndex = recentTab,
                            onTabSelected = { recentTab = it },
                            modifier = Modifier.padding(horizontal = ReaderPageGutter, vertical = 4.dp).fillMaxWidth(),
                        )
                        when (recentTab) {
                            0 -> if (visibleResume.isEmpty()) RecentEmpty("Chưa đọc hoặc nghe truyện") else HomeActivityList(
                                stories = visibleResume,
                                ui = ui,
                                onOpen = { vm.openStoryDetail(it) },
                                onPlay = { story ->
                                    if (!story.isComic && !ui.isTextReader && ui.activeStory?.id == story.id && ui.sentences.isNotEmpty())
                                        vm.togglePlay()
                                    else vm.openPlayer(story)
                                },
                            )
                            1 -> if (recentMusic.isEmpty()) RecentEmpty("Chưa nghe nhạc") else RecentMusic(vm.music)
                            2 -> if (recentFilms.isEmpty()) RecentEmpty("Chưa xem phim") else recentFilms.forEach { film ->
                                BasicComponent(title = film.title.name, summary = film.name, onClick = { playFilm(film) })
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
    val completedSourceIds: List<String>? = null,
)

internal data class HomeRecommendationFeed(
    val sources: List<NovelBookExtension>,
    val selectedId: String?,
    val hasSource: Boolean,
    val categoryId: String?,
    val sourceConfig: Map<String, Map<String, String>>,
    val state: HomeRecommendationsState,
    val initialContentReady: Boolean,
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
    val initialContentReady = activeSources.isEmpty() ||
        state.shelf?.let { shelf -> shelf.categoryId == categoryId && activeSources.any { it.id == shelf.source.id } } == true ||
        state.completedSourceIds == activeSources.map { it.id }
    return HomeRecommendationFeed(
        sources, selectedId, activeSources.isNotEmpty(), categoryId, activeConfig, state, initialContentReady,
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
        value = HomeRecommendationsState(shelf = shelf ?: existing, completedSourceIds = sources.map { it.id })
    }
    return state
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
    HomeSection(title, onSettings = onSettings) {
        val shelf = recommendations.shelf
        if (shelf != null && hasSource) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val spacing = 12.dp
                val width = ((maxWidth - ReaderPageGutter * 2 - spacing * 2) / 2.65f).coerceIn(1.dp, 146.dp)
                val rowState = key(shelf.source.id, shelf.categoryId) { rememberLazyListState() }
                LazyRow(
                    state = rowState,
                    contentPadding = PaddingValues(horizontal = ReaderPageGutter),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    items(shelf.books, key = { it.link }, contentType = { "home_recommendation_book" }) { book ->
                        val coverColor = CoverDefaults.colorForKey(book.link)
                        val colors = MiuixTheme.colorScheme
                        val glassCards = useGlassCards()
                        val contentColor = if (glassCards) colors.onSurface else Color.White
                        val captionColor = if (glassCards) colors.surfaceContainer else {
                            lerp(rememberCoverSeedColor(book.cover, colors.surfaceContainerHigh), Color.Black, 0.58f)
                        }
                        Card(
                            modifier = Modifier.width(width),
                            cornerRadius = 18.dp,
                            insideMargin = PaddingValues(0.dp),
                            colors = CardDefaults.defaultColors(color = captionColor, contentColor = contentColor),
                            onClick = { onOpen(book, shelf.source) },
                        ) {
                            CoverArt(
                                colorHex = coverColor,
                                imageUrl = book.cover,
                                bookUrl = book.link,
                                modifier = Modifier.fillMaxWidth().aspectRatio(0.75f),
                                corner = 0.dp,
                                fallbackKey = book.link,
                                sizeHintPx = 360,
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    book.name,
                                    style = MiuixTheme.textStyles.body1,
                                    fontWeight = FontWeight.Medium,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    shelf.source.metadata.name,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = contentColor.copy(alpha = 0.76f),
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
    ReaderBottomSheet(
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
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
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
private fun HomeActivityList(
    stories: List<Story>,
    ui: UiState,
    onOpen: (Story) -> Unit,
    onPlay: (Story) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Card(
        modifier = Modifier.padding(horizontal = ReaderPageGutter).fillMaxWidth(),
        insideMargin = PaddingValues(vertical = 4.dp),
    ) {
        stories.forEach { story ->
            val active = ui.activeStory?.id == story.id
            BasicComponent(
                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                startAction = {
                    CoverArt(
                        story,
                        modifier = Modifier.padding(end = 12.dp).size(width = 44.dp, height = 58.dp),
                        corner = 9.dp,
                        showProgressBar = false,
                        sizeHintPx = 128,
                    )
                },
                endActions = {
                    if (story.isComic || story.readText) {
                        IconButton(
                            onClick = { onPlay(story) },
                            minWidth = 44.dp,
                            minHeight = 44.dp,
                        ) {
                            Icon(ReaderIcons.Book, "Đọc tiếp", tint = colors.onSurface, modifier = Modifier.size(19.dp))
                        }
                    } else {
                        ReaderPlayPauseButton(
                            playing = active && ui.isPlaying,
                            buffering = active && ui.isBuffering,
                            smooth = ui.smoothAnimations,
                            size = 44.dp,
                            iconSize = 19.dp,
                            tint = if (active) colors.primary else colors.onSurface,
                            onClick = { onPlay(story) },
                        )
                    }
                },
                onClick = { onOpen(story) },
            ) {
                Text(
                    story.title,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    story.chapterTitle.ifBlank { "Chương ${story.currentChapter}" },
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

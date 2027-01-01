package com.novel.book.app.presentation.screens

import com.novel.book.app.presentation.components.ReaderPullToRefresh
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novel.book.app.presentation.motion.readerTabSwipe
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import coil.Coil
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.BrowserOpenPolicy
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.CoverDefaults
import com.novel.book.app.model.WebSearchHit
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.LocalHeaderBackdrop
import com.novel.book.app.presentation.LocalReaderPageHorizontalInsets
import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.rememberSolidMaterialBackdrop
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.LocalReaderMessage
import com.novel.book.app.video.Title
import com.novel.book.app.video.VideoCover
import com.novel.book.app.video.filmPageForCopy
import com.novel.book.app.video.filmSourceLabel
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import android.content.ClipData
import android.content.ClipboardManager
import kotlinx.coroutines.CancellationException
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.openStoryDetailFromSearch
import com.novel.book.app.presentation.openExtensionsSettings
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.ReaderSearchHeaderAction
import com.novel.book.app.presentation.components.ReaderSearchHeaderField
import com.novel.book.app.presentation.components.rememberReaderSearchHeader
import com.novel.book.app.presentation.components.searchHeaderPosition
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import com.novel.book.app.presentation.components.WallpaperCard as Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.PageUp
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import com.novel.book.app.presentation.components.ReaderFilterTabs
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import com.novel.book.app.presentation.ReaderDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SearchScreen(
    vm: PlayerViewModel,
    ui: UiState,
    onBack: () -> Unit,
    onPlayVideoFilm: (extensionId: String, filmId: String) -> Unit = { _, _ -> },
    onOpenVideoFilm: (extensionId: String, filmId: String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val gridState = rememberLazyGridState()
    val searchHeader = rememberReaderSearchHeader(MiuixScrollBehavior()) {
        gridState.searchHeaderPosition(Triple(ui.selectedWebSearchSource, ui.searchQuery.isBlank(), ui.searchExplore.showGenres))
    }
    val wide = useReaderWideLayout()
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val openBrowser = {
        keyboard?.hide()
        context.startActivity(
            SourceBrowserActivity.createIntent(context, BrowserOpenPolicy.HOME, vm),
        )
    }
    val openExtensions = {
        keyboard?.hide()
        vm.openExtensionsSettings()
    }
    val query = ui.searchQuery
    val isLink = vm.isLinkQuery(query)
    val isBrowsing = query.isBlank()
    val isComicSource = remember(ui.selectedWebSearchSource, ui.novelbook.installed) {
        NovelBookExtensionPolicy.isComicType(
            NovelBookExtensionStore.findBySearchKey(ui.selectedWebSearchSource)?.metadata?.type,
        )
    }
    val isVideoSource = ui.videoUnlocked &&
        NovelBookExtensionStore.isVideoSearchKey(ui.selectedWebSearchSource)
    val explore = ui.searchExplore
    val hasExploreTabs = !isLink && isBrowsing && ui.webSearchSources.isNotEmpty() &&
        explore.homeTabs.isNotEmpty() && explore.genreTabs.isNotEmpty()
    val selectExploreTab: (Int) -> Unit = { vm.switchSearchExploreSection(it == 1) }
    val hits = if (isBrowsing) {
        explore.items.takeIf { explore.sourceKey == ui.selectedWebSearchSource }.orEmpty()
    } else {
        ui.webResults
    }
    val isLoading = if (isBrowsing) explore.loadingTabs || explore.loadingItems else ui.webSearching
    val error = if (isBrowsing) explore.error else ui.webError
    val nextPage = if (isBrowsing) explore.nextPage else ui.webSearchNextPage
    val loadingMore = if (isBrowsing) explore.loadingMore else ui.webSearchLoadingMore

    val collapsedSearch: @Composable () -> Unit = {
        ReaderSearchHeaderAction(searchHeader) { onClick ->
            ReaderGlassHeaderButton(
                onClick = onClick,
                modifier = Modifier.size(SearchActionSize),
            ) {
                Icon(ReaderIcons.Search, "Mở ô tìm kiếm", Modifier.size(22.dp))
            }
        }
    }

    fun submitSearch(value: String) {
        if (value.isBlank()) return
        focusManager.clearFocus()
        keyboard?.hide()
        if (vm.isLinkQuery(value)) vm.analyzeFromSearch(value) else vm.searchWeb(value)
    }

    ReaderPageBackdrop { backdropModifier ->
        Scaffold(
            containerColor = wallpaperSurfaceColor(MiuixTheme.colorScheme.surface),
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(
                    title = "Tìm kiếm",
                    scrollBehavior = searchHeader.scrollBehavior,
                    navigationIcon = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            ReaderGlassHeaderButton(onClick = onBack, modifier = Modifier.size(SearchActionSize)) {
                                Icon(ReaderIcons.Back, "Quay lại", Modifier.size(22.dp))
                            }
                            if (wide) {
                                collapsedSearch()
                            }
                        }
                    },
                    actions = {
                        if (!wide) {
                            collapsedSearch()
                        }
                        ReaderGlassHeaderButton(onClick = openBrowser, modifier = Modifier.size(SearchActionSize)) {
                            Icon(ReaderIcons.Compass, "Mở trình duyệt", Modifier.size(25.dp))
                        }
                        ReaderGlassHeaderButton(onClick = openExtensions, modifier = Modifier.size(SearchActionSize)) {
                            Icon(ReaderIcons.ThirdPartyAppsData, "Tiện ích mở rộng", Modifier.size(22.dp))
                        }
                    },
                    bottomContent = {
                        Column(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter)) {
                            if (hasExploreTabs) {
                                ReaderFilterTabs(
                                    tabs = listOf("Khám phá", "Thể loại"),
                                    selectedTabIndex = if (explore.showGenres) 1 else 0,
                                    onTabSelected = selectExploreTab,
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                                )
                            }
                            ReaderSearchHeaderField(searchHeader) {
                                ReaderSearchField(
                                    query = query,
                                    onQueryChange = vm::setSearchQuery,
                                    onSearch = ::submitSearch,
                                    label = if (isVideoSource) "Tên phim" else "Tên truyện, tác giả hoặc liên kết",
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    headerState = searchHeader,
                                )
                            }
                        }
                    },
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().readerTabSwipe(
                selectedIndex = if (explore.showGenres) 1 else 0,
                tabCount = 2,
                enabled = hasExploreTabs && !searchHeader.isSearching,
                onSelect = selectExploreTab,
            )) {
                ReaderPullToRefresh(
                    enabled = !searchHeader.isSearching && !isLink && ui.webSearchSources.isNotEmpty(),
                    scrollBehavior = searchHeader.scrollBehavior,
                    busy = isLoading || loadingMore,
                    headerInset = padding.calculateTopPadding(),
                    onRefresh = { if (isBrowsing) vm.refreshSearchExplore() else submitSearch(query) },
                ) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = when {
                            isLink -> GridCells.Fixed(1)
                            isComicSource -> GridCells.Adaptive(if (wide) 144.dp else 132.dp)
                            wide -> GridCells.Adaptive(265.dp)
                            else -> GridCells.Fixed(1)
                        },
                        modifier = Modifier.fillMaxSize().then(backdropModifier),
                        contentPadding = PaddingValues(
                            start = ReaderPageGutter,
                            end = ReaderPageGutter,
                            top = padding.calculateTopPadding() + 8.dp,
                            bottom = (if (!isLink && hits.isNotEmpty()) 80.dp else 24.dp) + LocalBottomBarInset.current,
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (isComicSource) 12.dp else if (wide) 8.dp else 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isLink) {
                            item(key = "link", span = { GridItemSpan(maxLineSpan) }) {
                                Card {
                                    BasicComponent(
                                        title = "Mở liên kết truyện",
                                        summary = query,
                                        insideMargin = PaddingValues(start = 16.dp, end = SearchActionEndInset, top = 12.dp, bottom = 12.dp),
                                        startAction = { Icon(ReaderIcons.Link, null, Modifier.size(20.dp)) },
                                        endActions = {
                                            Box(Modifier.size(SearchActionSize), contentAlignment = Alignment.Center) {
                                                Icon(ReaderIcons.ChevronForward, null, Modifier.size(20.dp))
                                            }
                                        },
                                        onClick = { submitSearch(query) },
                                    )
                                }
                            }
                        } else {
                            item(key = "filters", span = { GridItemSpan(maxLineSpan) }) { SearchFilters(vm, ui, showExplore = isBrowsing, wide = wide) }

                            if (isBrowsing && isVideoSource && explore.categoryError) {
                                item("category_error", span = { GridItemSpan(maxLineSpan) }) {
                                    BasicComponent(title = "Không tải được danh mục", summary = "Chạm để thử lại",
                                        onClick = vm::refreshSearchExplore)
                                }
                            }
                            if (!isBrowsing) {
                                item(key = "results_status", span = { GridItemSpan(maxLineSpan) }) {
                                    BasicComponent(
                                        title = when {
                                            isVideoSource -> "Kết quả phim"
                                            isComicSource -> "Kết quả truyện tranh"
                                            else -> "Kết quả tìm kiếm"
                                        },
                                        summary = when {
                                            isLoading && isVideoSource -> "Đang tìm phim"
                                            isLoading -> "Đang tìm trên ${ui.webSitesSearched} nguồn"
                                            isVideoSource -> "${hits.size} kết quả"
                                            else -> "${hits.size} kết quả · ${hits.count { it.exact }} đúng tên"
                                        },
                                        insideMargin = PaddingValues(start = 16.dp, end = SearchActionEndInset, top = 12.dp, bottom = 12.dp),
                                        endActions = {
                                            SearchActionButton(
                                                icon = ReaderIcons.Refresh,
                                                description = "Tìm lại",
                                                onClick = { submitSearch(query) },
                                                loading = isLoading,
                                            )
                                        },
                                    )
                                }
                            }

                            if (isLoading && hits.isEmpty()) {
                                item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        CircularProgressIndicator(size = 20.dp)
                                    }
                                }
                            }
                            if (!isLoading && hits.isEmpty()) {
                                item(key = "empty", contentType = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                    when {
                                        ui.webSearchSources.isEmpty() && isBrowsing -> SearchMessage(
                                            "Chưa có nguồn truyện",
                                            "Tải hoặc bật tiện ích để khám phá truyện.",
                                            "Mở tiện ích",
                                            vm::openExtensionsSettings,
                                        )
                                        error != null -> SearchMessage(error, action = "Thử lại") {
                                            if (isBrowsing) vm.refreshSearchExplore() else submitSearch(query)
                                        }
                                        isBrowsing -> SearchMessage(
                                            if (isVideoSource) "Chưa có phim trong mục này" else "Chưa có truyện trong mục này",
                                        )
                                        ui.webSearchedQuery.equals(query.trim(), ignoreCase = true) &&
                                            ui.webSearchedSource == ui.selectedWebSearchSource ->
                                            SearchMessage(
                                                if (isVideoSource) "Không tìm thấy phim" else "Không tìm thấy truyện",
                                                action = "Tìm lại",
                                            ) { submitSearch(query) }
                                        else -> SearchMessage("Chọn Tìm để tra cứu", action = "Tìm ngay") { submitSearch(query) }
                                    }
                                }
                            }

                            itemsIndexed(
                                hits,
                                key = { index, hit -> "${hit.url}:$index" },
                                contentType = { _, _ -> if (isComicSource) "poster_hit" else "novel_hit" },
                            ) { _, hit ->
                                if (isVideoSource) {
                                    FilmResultRow(
                                        hit = hit,
                                        onOpen = { source, id ->
                                            focusManager.clearFocus()
                                            keyboard?.hide()
                                            onOpenVideoFilm(source, id)
                                        },
                                        onPlay = { source, id ->
                                            focusManager.clearFocus()
                                            keyboard?.hide()
                                            onPlayVideoFilm(source, id)
                                        },
                                    )
                                } else if (isComicSource) {
                                    ComicSearchResultCard(
                                        hit = hit,
                                        opening = ui.webOpeningUrl == hit.url,
                                        onOpen = { vm.openStoryDetailFromSearch(hit) },
                                        onRead = { vm.playFirstChapter(hit) },
                                    )
                                } else {
                                    SearchResultRow(
                                        hit = hit,
                                        opening = ui.webOpeningUrl == hit.url,
                                        onOpen = { vm.openStoryDetailFromSearch(hit) },
                                        onPlay = { vm.playFirstChapter(hit) },
                                        onOpenLink = { vm.analyzeFromSearch(hit.url) },
                                    )
                                }
                            }
                            if (hits.isNotEmpty() && !nextPage.isNullOrBlank()) {
                                item(key = "load_more", contentType = "load_more", span = { GridItemSpan(maxLineSpan) }) {
                                    TextButton(
                                        text = if (loadingMore) "Đang tải…" else "Tải thêm",
                                        enabled = !isLoading && !loadingMore,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            if (isBrowsing) vm.loadMoreSearchExplore() else vm.loadMoreWebSearch()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                // The scrolling grid alone is the recorded backdrop. Keeping the
                // FAB as a sibling prevents it from sampling and blurring itself.
                val horizontalInsets = LocalReaderPageHorizontalInsets.current
                val safePosition = if (horizontalInsets != null) {
                    Modifier.windowInsetsPadding(horizontalInsets)
                } else Modifier
                SearchScrollToTopFab(
                    gridState = gridState,
                    enabled = !isLink && hits.isNotEmpty(),
                    smooth = smooth,
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .then(safePosition)
                        .padding(end = ReaderPageGutter, bottom = LocalBottomBarInset.current + 16.dp),
                )
            }
        }
    }
}

/** Native Miuix FAB over actual grid capture, or the solid native FAB in Miuix mode. */
@Composable
internal fun SearchScrollToTopFab(
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    smooth: Boolean = true,
    onReturnToTop: () -> Unit = {},
) {
    // Keep the scope alive when the FAB disappears at the end of scrolling.
    val scope = rememberCoroutineScope()
    if (!enabled || !gridState.canScrollBackward) return
    val onClick: () -> Unit = {
        scope.launch {
            // Scroll the grid state directly. Do not reopen the search field
            // or change the top app bar's scroll-behavior state here.
            if (smooth) gridState.animateScrollToItem(0) else gridState.scrollToItem(0)
            onReturnToTop()
        }
    }
    val colors = MiuixTheme.colorScheme
    if (useMiuixGlass()) {
        // The main page backdrop includes the visible search results rather
        // than only wallpaper. When live capture is unavailable, use an
        // independent theme-colour source, keeping the selected glass optics.
        val backdrop = LocalHeaderBackdrop.current ?: LocalPageWallpaperBackdrop.current
            ?: rememberSolidMaterialBackdrop(colors.surface)
        GlassFloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            backdrop = backdrop,
            material = GlassTopAppBarDefaults.buttonMaterial(),
            fill = colors.surfaceContainerHigh,
        ) {
            Icon(rememberSymbolPainter(MiuixIcons.Symbol.PageUp), "Về đầu trang", Modifier.size(25.dp), tint = colors.onSurface)
        }
    } else {
        FloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            minWidth = 56.dp,
            minHeight = 56.dp,
        ) {
            Icon(rememberSymbolPainter(MiuixIcons.Symbol.PageUp), "Về đầu trang", Modifier.size(25.dp), tint = colors.onPrimary)
        }
    }
}

@Composable
internal fun SearchCategoryRow(
    labels: List<String>, selectedIndex: Int, loading: Boolean, refreshing: Boolean,
    onSelect: (Int) -> Unit, onRefresh: () -> Unit, modifier: Modifier = Modifier,
) {
    Row(modifier.padding(end = SearchActionEndInset), verticalAlignment = Alignment.CenterVertically) {
        if (labels.isNotEmpty()) {
            ReaderDropdownPreference(
                title = "Danh mục", items = labels, selectedIndex = selectedIndex,
                modifier = Modifier.weight(1f), enabled = !loading, onSelectedIndexChange = onSelect,
            )
        } else {
            BasicComponent(
                title = "Danh mục",
                summary = if (loading) "Đang tải…" else "Nguồn này chỉ hỗ trợ tìm kiếm",
                modifier = Modifier.weight(1f),
            )
        }
        SearchActionButton(
            icon = ReaderIcons.Refresh, description = "Tải lại danh mục",
            onClick = onRefresh, enabled = !loading && !refreshing,
        )
    }
}

@Composable
private fun SearchFilters(vm: PlayerViewModel, ui: UiState, showExplore: Boolean, wide: Boolean) {
    val sources = ui.webSearchSources.distinct()
    if (sources.isEmpty()) return
    val explore = ui.searchExplore
    val tabs = if (explore.showGenres) {
        explore.genreTabs.ifEmpty { explore.homeTabs }
    } else {
        explore.homeTabs.ifEmpty { explore.genreTabs }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val source: @Composable (Modifier) -> Unit = { modifier ->
            SearchSourcePreference(
                sources = sources,
                ui = ui,
                onSelect = vm::selectWebSearchSource,
                onOpenExtensions = vm::openExtensionsSettings,
                modifier = modifier,
            )
        }
        val category: @Composable (Modifier) -> Unit = { modifier ->
            SearchCategoryRow(
                labels = tabs.map { it.title }, selectedIndex = tabs.indexOf(explore.selectedTab),
                loading = explore.loadingTabs, refreshing = explore.loadingItems,
                onSelect = { index -> tabs.getOrNull(index)?.let(vm::selectSearchExploreTab) },
                onRefresh = vm::refreshSearchExplore, modifier = modifier,
            )
        }
        SettingsPreferenceGroup {
            BoxWithConstraints {
                if (wide && showExplore && maxWidth >= 520.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        source(Modifier.weight(1f))
                        category(Modifier.weight(1f))
                    }
                } else {
                    Column {
                        source(Modifier.fillMaxWidth())
                        if (showExplore) category(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

private data class SearchSource(
    val key: String,
    val label: String,
    val comic: Boolean,
    val video: Boolean = false,
    val iconRequest: coil.request.ImageRequest? = null,
)

@Composable
internal fun SearchSourcePreference(
    sources: List<String>,
    ui: UiState,
    onSelect: (String) -> Unit,
    onOpenExtensions: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val options = remember(context, sources, ui.novelbook.installed, ui.novelbook.repoItems) {
        val allRepoItems = ui.novelbook.repoItems.values.asSequence().flatten().toList()
        sources.map { key ->
            val video = NovelBookExtensionStore.isVideoSearchKey(key)
            val ext = if (video) NovelBookExtensionStore.findByVideoSearchKey(key)
            else NovelBookExtensionStore.findBySearchKey(key)
            val metadata = ext?.metadata
            SearchSource(
                key = key,
                label = if (video) filmSourceLabel(metadata?.name.orEmpty()).ifBlank { "Phim" }
                    else metadata?.name?.takeIf(String::isNotBlank) ?: key.removePrefix("www."),
                comic = NovelBookExtensionPolicy.isComicType(metadata?.type),
                video = video,
                iconRequest = ext?.let { sourceMenuIconRequest(context, it, allRepoItems) },
            )
        }
    }
    LaunchedEffect(options) {
        if (options.isEmpty()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val loader = Coil.imageLoader(context)
            for (source in options) {
                val request = source.iconRequest ?: continue
                loader.enqueue(request)
            }
        }
    }
    val selected = remember(options, ui.selectedWebSearchSource) {
        options.firstOrNull { it.key == ui.selectedWebSearchSource }
    }
    val groups = remember(options, selected, onSelect, onOpenExtensions, ui.videoUnlocked) {
        val kinds = buildList {
            add(Triple("Truyện chữ", ReaderIcons.Book) { s: SearchSource -> !s.comic && !s.video })
            add(Triple("Truyện tranh", ReaderIcons.Book) { s: SearchSource -> s.comic })
            if (ui.videoUnlocked) {
                add(Triple("Phim", ReaderIcons.Movie) { s: SearchSource -> s.video })
            }
        }
        kinds.map { (title, icon, matches) ->
            ReaderMenuAction(
                title = title,
                icon = icon,
                summary = selected?.takeIf(matches)?.label,
                children = options.filter(matches).map { source ->
                    ReaderMenuAction(
                        title = source.label,
                        customIcon = { iconModifier ->
                            SourceMenuIcon(
                                request = source.iconRequest,
                                label = source.label,
                                modifier = iconModifier,
                            )
                        },
                        selected = source == selected,
                    ) { onSelect(source.key) }
                }.ifEmpty {
                    listOf(ReaderMenuAction("Thêm nguồn trong Tiện ích", icon = ReaderIcons.ThirdPartyAppsData, onClick = onOpenExtensions))
                },
            )
        }
    }
    BasicComponent(
        title = if (selected?.video == true) "Nguồn phim" else "Nguồn tìm kiếm",
        modifier = modifier,
        onClick = { open = true },
        onClickLabel = "Chọn nguồn tìm kiếm",
        endActions = {
            selected?.let { source ->
                Text(
                    source.label,
                    modifier = Modifier.padding(end = 8.dp).align(Alignment.CenterVertically).weight(1f, fill = false),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ReaderOverflowMenu(
                description = "Chọn nguồn tìm kiếm",
                show = open,
                onShowChange = { open = it },
                actions = groups,
                inlineTrigger = true,
            )
        },
    )
}

@Composable
private fun ComicSearchResultCard(
    hit: WebSearchHit,
    opening: Boolean,
    onOpen: () -> Unit,
    onRead: () -> Unit,
    actionIcon: ImageVector = ReaderIcons.Book,
    actionDescription: String = "Đọc chương đầu",
    subtitle: String = hit.source.removePrefix("www."),
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(0.dp),
        onClick = onOpen,
    ) {
        var height by remember { mutableStateOf(0) }
        var caption by remember { mutableStateOf(0) }
        Box(Modifier.fillMaxWidth().aspectRatio(.68f).onSizeChanged { height = it.height }) {
            GradientCoverArtwork(clearUntil = coverClearFraction(height, caption)) { artwork ->
                CoverArt(
                    colorHex = CoverDefaults.colorForKey(hit.url),
                    imageUrl = hit.coverUrl, bookUrl = hit.url, modifier = artwork,
                    corner = 0.dp, sizeHintPx = 420, fallbackKey = hit.url,
                )
            }
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                IconButton(onClick = onRead, enabled = !opening, modifier = Modifier.size(36.dp),
                    backgroundColor = Color.Black.copy(alpha = .42f)) {
                    if (opening) CircularProgressIndicator(size = 18.dp)
                    else Icon(actionIcon, actionDescription, Modifier.size(19.dp), tint = Color.White)
                }
            }
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().onSizeChanged { caption = it.height }
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(hit.title, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.SemiBold,
                    color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MiuixTheme.textStyles.footnote2, color = Color.White.copy(alpha = .86f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun FilmResultRow(
    hit: WebSearchHit, onOpen: (String, String) -> Unit, onPlay: (String, String) -> Unit,
) {
    val source = hit.extensionId?.takeIf { it.isNotBlank() } ?: return
    val id = hit.videoFilmId?.takeIf { it.isNotBlank() } ?: return
    val cover = remember(hit) { Title(id, hit.title, coverUrl = hit.coverUrl, coverSource = source) }
    val context = LocalContext.current
    val message = LocalReaderMessage.current
    val scope = rememberCoroutineScope()
    var copying by remember(source, id) { mutableStateOf(false) }
    SearchResultRow(
        hit = hit, film = cover, copying = copying, opening = false,
        onOpen = { onOpen(source, id) }, onPlay = { onPlay(source, id) },
        onOpenLink = {
            if (!copying) scope.launch {
                copying = true
                try {
                    val page = filmPageForCopy(source, id, hit.url)
                    if (page.isBlank()) {
                        message("Nguồn phim chưa cung cấp liên kết trang", true)
                    } else {
                        val clipboard = checkNotNull(context.getSystemService(ClipboardManager::class.java))
                        clipboard.setPrimaryClip(ClipData.newPlainText(hit.title, page))
                        if (android.os.Build.VERSION.SDK_INT < 33) message("Đã sao chép liên kết phim", false)
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    message("Không sao chép được liên kết phim. Thử lại nhé.", true)
                } finally {
                    copying = false
                }
            }
        },
    )
}

@Composable
private fun SearchResultRow(
    hit: WebSearchHit,
    opening: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onOpenLink: () -> Unit,
    film: Title? = null,
    copying: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val source = listOfNotNull(
        hit.source.removePrefix("www.").takeIf { it.isNotBlank() },
        if (hit.exact) "Đúng tên" else hit.matchLabel.takeIf { it.isNotBlank() },
        hit.mirrors.size.takeIf { it > 0 }?.let { "+$it nguồn" },
    ).joinToString(" · ")
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
        BasicComponent(
            insideMargin = PaddingValues(start = 12.dp, end = SearchActionEndInset, top = 9.dp, bottom = 9.dp),
            onClick = onOpen,
            startAction = {
                if (film != null) VideoCover(film, Modifier.width(48.dp).height(66.dp).clip(RoundedCornerShape(8.dp)))
                else CoverArt(
                    colorHex = CoverDefaults.colorForKey(hit.url),
                    imageUrl = hit.coverUrl,
                    bookUrl = hit.url,
                    modifier = Modifier.width(48.dp).height(66.dp),
                    corner = 8.dp,
                    sizeHintPx = 160,
                    fallbackKey = hit.url,
                )
            },
            endActions = {
                SearchActionButton(
                    icon = ReaderIcons.Link,
                    description = if (film == null) "Xem liên kết" else "Sao chép liên kết phim",
                    loading = copying,
                    onClick = onOpenLink,
                    tint = colors.onSurfaceVariantActions,
                )
                SearchActionButton(
                    icon = ReaderIcons.PlayFill,
                    description = if (film == null) "Nghe chương 1" else "Phát phim",
                    onClick = onPlay,
                    loading = opening,
                    tint = colors.primary,
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    hit.title,
                    style = MiuixTheme.textStyles.body1,
                    color = colors.onSurfaceContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hit.author.isNotBlank()) {
                    Text(
                        hit.author,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (source.isNotEmpty()) {
                    Text(
                        source,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private val SearchActionSize = 44.dp
private val SearchActionEndInset = 8.dp

@Composable
private fun SearchActionButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    loading: Boolean = false,
    tint: Color = MiuixTheme.colorScheme.onSurface,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(SearchActionSize),
        enabled = enabled && !loading,
    ) {
        if (loading) {
            CircularProgressIndicator(size = 18.dp)
        } else {
            val iconTint = if (enabled) tint else MiuixTheme.colorScheme.disabledOnSurface
            Icon(icon, description, Modifier.size(20.dp), tint = iconTint)
        }
    }
}

@Composable
private fun SearchMessage(
    title: String,
    summary: String? = null,
    action: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val cs = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
        )
        if (summary != null) {
            Text(
                text = summary,
                style = MiuixTheme.textStyles.body2,
                color = cs.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null && onClick != null) {
            Spacer(Modifier.height(6.dp))
            TextButton(
                text = action,
                onClick = onClick,
                colors = ButtonDefaults.textButtonColorsPrimary(),
                insideMargin = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
            )
        }
    }
}

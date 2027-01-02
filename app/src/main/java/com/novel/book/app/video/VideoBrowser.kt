package com.novel.book.app.video

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.novel.book.app.R
import com.novel.book.app.model.ChapterFilter
import androidx.compose.ui.unit.DpSize
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import com.novel.book.app.presentation.*
import com.novel.book.app.presentation.components.*
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.squircle.rememberSquircleShape
import com.novel.book.app.presentation.screens.DetailLinkRow
import com.novel.book.app.presentation.screens.FilmResultRow
import com.novel.book.app.presentation.screens.SearchCategoryRow
import com.novel.book.app.presentation.motion.readerTabSwipe
import com.novel.book.app.presentation.screens.DetailChapterRow
import com.novel.book.app.presentation.screens.SettingsPreferenceGroup
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun VideoEntry() {
    val context = LocalContext.current
    WallpaperCard(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter), insideMargin = PaddingValues(0.dp)) {
        ReaderArrowPreference(title = "Xem phim", summary = "Nguồn phim, phim đã lưu và lịch sử xem",
            startAction = { Icon(ReaderIcons.PlayFill, null) },
            onClick = { VideoActivity.open(context) })
    }
}

internal fun timestamp(ms: Long): String {
    val total = ms.coerceAtLeast(0) / 1000
    val minutes = (total / 60 % 60).toString().padStart(2, '0')
    val seconds = (total % 60).toString().padStart(2, '0')
    return (if (total >= 3600) "${total / 3600}:" else "") + "$minutes:$seconds"
}


/** Root header follows Library category tabs and Search's shared collapsing search field. */
@Composable
internal fun VideoBrowseHeaderTabs(
    state: VideoState,
    onShelf: (VideoShelf) -> Unit,
    searchHeader: ReaderSearchHeaderState? = null,
    shelfQuery: String? = null,
    onSearchQuery: ((String) -> Unit)? = null,
    searchOpen: Boolean = false,
    onCloseSearch: (() -> Unit)? = null,
) {
    if (state.film != null) return
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    Column(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter)) {
        ReaderFilterTabs(
            tabs = listOf("Khám phá", "Đã lưu", "Lịch sử"),
            selectedTabIndex = state.shelf.ordinal,
            onTabSelected = { index ->
                focusManager.clearFocus()
                keyboard?.hide()
                VideoShelf.entries.getOrNull(index)?.let(onShelf)
            },
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        )
        val available = filmShelfSearchAvailable(state.shelf, state.sources.isNotEmpty(),
            state.library.saved.isNotEmpty(), state.library.history.isNotEmpty())
        val query = if (state.shelf == VideoShelf.HOME) state.query else shelfQuery
        if (searchOpen && available && query != null && searchHeader != null && onSearchQuery != null) {
            ReaderSearchField(
                query = query,
                onQueryChange = { value ->
                    val next = value.take(160)
                    if (next != query) onSearchQuery(next)
                },
                onSearch = { focusManager.clearFocus(); keyboard?.hide() },
                label = when (state.shelf) {
                    VideoShelf.HOME -> "Tên phim"
                    VideoShelf.SAVED -> "Tìm phim đã lưu"
                    VideoShelf.HISTORY -> "Tìm trong lịch sử"
                },
                headerState = searchHeader,
                onCancel = onCloseSearch,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
internal fun VideoBrowseHeaderSearchAction(state: VideoState, searchHeader: ReaderSearchHeaderState?) {
    if (state.film != null || state.shelf != VideoShelf.HOME || state.sources.isEmpty() || searchHeader == null) return
    ReaderSearchHeaderAction(searchHeader) { onClick ->
        ReaderGlassHeaderButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
            Icon(ReaderIcons.Search, "Mở ô tìm kiếm", Modifier.size(22.dp))
        }
    }
}

// Favorite belongs to the contextual detail action bar (or wide inline actions), not a duplicate header button.
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun VideoFilmHeaderActions(state: VideoState, onFavorite: () -> Unit) = Unit

@Composable
internal fun VideoTab(
    scrollBehavior: ScrollBehavior,
    insets: PaddingValues,
    active: Boolean,
    onOpenCatalog: (() -> Unit)? = null,
    browserVm: VideoViewModel? = null,
    headerIntegrated: Boolean = false,
    onPlay: ((VideoState, Int) -> Unit)? = null,
    onPlayTitle: ((String, String) -> Unit)? = null,
    onOpenHistory: ((Watch) -> Unit)? = null,
    browseGridState: LazyGridState? = null,
    searchHeader: ReaderSearchHeaderState? = null,
    shelfQuery: String? = null,
    settled: Boolean = true,
) {
    val context = LocalContext.current
    val vm: VideoViewModel = browserVm ?: viewModel(key = "reader-video-browser")
    val currentState by vm.state.collectAsStateSafe()
    val state = if (browserVm != null) currentState.browserPage() else currentState
    // A tab activation and an Android resume are the same refresh event.
    // Wait for the actual pager settle, not the dock's optimistic selection;
    // a cancelled gesture on the same tab does not restart this lifecycle job.
    val scope = rememberCoroutineScope()
    val isSettled by rememberUpdatedState(settled)
    LifecycleResumeEffect(active) {
        val job = if (active) scope.launch {
            snapshotFlow { isSettled }.first { it }
            if (vm.state.value == VideoState()) vm.open(null, VideoShelf.HOME)
            else vm.refreshShelf()
        } else null
        onPauseOrDispose { job?.cancel() }
    }
    BackHandler(enabled = active && settled && state.film != null) { vm.back() }
    CompositionLocalProvider(LocalVideoCoverFetchEnabled provides (active && settled)) {
        VideoContent(
            vm, state, scrollBehavior, insets,
            bottomInset = LocalBottomBarInset.current,
            headerIntegrated = headerIntegrated,
            browseGridState = browseGridState,
            searchHeader = searchHeader,
            shelfQuery = shelfQuery,
            onOpenCatalog = onOpenCatalog?.let { open -> { if (active && settled) open() } },
            openDetail = { source, id ->
                if (active && settled) {
                    if (browserVm != null) vm.openBrowserDetail(source, id) else vm.detail(source, id)
                }
            },
            playTitle = { source, id ->
                if (active && settled) {
                    if (onPlayTitle != null) onPlayTitle(source, id) else vm.playTitle(source, id)
                }
            },
            play = { index ->
                val film = state.film
                val episode = film?.episodes?.getOrNull(index)
                if (active && settled && film != null && episode != null) {
                    if (onPlay != null) onPlay(state, index)
                    else VideoActivity.openEpisode(context, state.source, film.title.id, episode.id)
                }
            },
            openHistory = { mark ->
                if (active && settled) {
                    if (onOpenHistory != null) onOpenHistory(mark)
                    else VideoActivity.openEpisode(context, mark.source, mark.title.id, mark.episode)
                }
            },
        )
    }
}


@Composable
internal fun VideoBrowser(vm: VideoViewModel, state: VideoState, back: () -> Unit) {
    val gridState = rememberLazyGridState()
    val searchHeader = rememberReaderSearchHeader(MiuixScrollBehavior()) {
        gridState.searchHeaderPosition(state.source)
    }
    ReaderPageBackdrop { capture ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = wallpaperSurfaceColor(MiuixTheme.colorScheme.surface),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(
                    title = if (state.film == null) "Phim" else "Chi tiết phim",
                    scrollBehavior = searchHeader.scrollBehavior,
                    navigationIcon = { ReaderGlassHeaderButton(onClick = back) { Icon(ReaderIcons.Back, "Quay lại") } },
                    actions = { VideoBrowseHeaderSearchAction(state, searchHeader) },
                    bottomContent = {
                        // This standalone legacy browser has no dock action.
                        VideoBrowseHeaderTabs(state, vm::shelf, searchHeader,
                            onSearchQuery = { query ->
                                gridState.requestScrollToItem(0)
                                vm.search(query)
                            },
                            searchOpen = true,
                        )
                    },
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().then(capture)) {
                VideoContent(vm, state, searchHeader.scrollBehavior, padding,
                    bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    headerIntegrated = true, onOpenCatalog = null, browseGridState = gridState,
                    searchHeader = searchHeader, play = vm::play,
                    openHistory = { mark -> vm.detail(mark.source, mark.title.id, mark.episode) })
            }
        }
    }
}

/** Main Film opens a full child page, just as StoryDetailScreen does.
 * Source browsing remains composed beneath this overlay; the loading and retry
 * states belong to the child so a failed lookup does not lose the shelf. */
@Composable
internal fun VideoChildDetailPage(
    vm: VideoViewModel,
    state: VideoState,
    back: () -> Unit,
    play: (Int) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    ReaderPageBackdrop { capture ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = wallpaperSurfaceColor(MiuixTheme.colorScheme.surface),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(
                    title = "Chi tiết phim", scrollBehavior = scrollBehavior,
                    navigationIcon = { ReaderGlassHeaderButton(onClick = back) { Icon(ReaderIcons.Back, "Quay lại") } },
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().then(capture)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                val film = state.film
                if (film != null) {
                    VideoFilmDetail(vm, state, film, scrollBehavior, padding,
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                        headerIntegrated = true, play = play)
                } else {
                    Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())
                        .navigationBarsPadding(), contentAlignment = Alignment.Center) {
                        if (state.error != null) {
                            VideoMessage("Không tải được phim", state.error, "Thử lại", vm::retry)
                        } else VideoLoading("Đang tải chi tiết phim…")
                    }
                }
            }
        }
    }
}

/** Source SearchResultRow's native horizontal composition: real cover,
 * title, metadata and bounded synopsis, no empty oversized poster card. */
@Composable
private fun VideoTitleRow(
    title: Title, summary: String, progress: Int?, history: Boolean = false,
    isSelected: Boolean = false, onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val selection = if (onLongClick != null) Modifier
        .semantics { selected = isSelected }
        .noGrayCombinedClick(onClick = onClick, onLongClick = onLongClick)
        .then(if (isSelected) {
            val radius = CardDefaults.CornerRadius * (LocalMiuixAppearance.current.tuning().corner / 100f)
            Modifier.border(2.dp, cs.primary, rememberSquircleShape(RoundedCornerShape(radius)))
        } else Modifier)
    else Modifier
    WallpaperCard(Modifier.fillMaxWidth().then(selection), insideMargin = PaddingValues(0.dp)) {
        ReaderBasicComponent(
            insideMargin = PaddingValues(start = 12.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
            startAction = {
                VideoCover(title, Modifier.size(width = 56.dp, height = 78.dp).clip(RoundedCornerShape(8.dp)))
            },
            endActions = {
                Icon(if (isSelected) ReaderIcons.Ok else if (history) ReaderIcons.PlayFill else ReaderIcons.ChevronForward,
                    null, Modifier.size(20.dp),
                    tint = if (history || isSelected) cs.primary else cs.onSurfaceVariantActions)
            },
            role = Role.Button,
            onClickLabel = if (history) "Xem tiếp ${title.name}" else "Chi tiết ${title.name}",
            onClick = if (onLongClick == null) onClick else null,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title.name, style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold, color = cs.onSurfaceContainer,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                val meta = listOfNotNull(summary.takeIf { it.isNotBlank() }, progress?.let { "$it%" }).joinToString(" · ")
                if (meta.isNotBlank()) Text(meta, style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (title.description.isNotBlank() && title.description != summary) {
                    Text(title.description, style = MiuixTheme.textStyles.footnote2,
                        color = cs.onSurfaceVariantSummary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun VideoSourceSelector(
    state: VideoState, onSource: (String) -> Unit, onCategory: (String?) -> Unit, onRefresh: () -> Unit,
) {
    val currentSelect by rememberUpdatedState(onSource)
    val options = remember(state.sources, state.source) {
        state.sources.map { source ->
            ReaderMenuAction(title = source.name, selected = source.id == state.source) {
                currentSelect(source.id)
            }
        }
    }
    SettingsPreferenceGroup {
        ReaderSourceDropdownPreference("Nguồn phim", options, enabled = options.isNotEmpty())
        if (state.query.isBlank()) {
            SearchCategoryRow(
                labels = remember(state.categories) { listOf("Tất cả") + state.categories.map { it.name } },
                selectedIndex = state.categories.indexOfFirst { it.id == state.category } + 1,
                loading = false, refreshing = state.waiting,
                onSelect = { index -> onCategory(state.categories.getOrNull(index - 1)?.id) },
                onRefresh = onRefresh, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun VideoMessage(title: String, summary: String? = null, action: String? = null, onClick: (() -> Unit)? = null) {
    val cs = MiuixTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MiuixTheme.textStyles.title4, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, color = cs.onSurface)
        if (!summary.isNullOrBlank()) Text(summary, style = MiuixTheme.textStyles.body2,
            color = cs.onSurfaceVariantSummary, textAlign = TextAlign.Center)
        if (action != null && onClick != null) ReaderTextButton(action, onClick,
            modifier = Modifier.padding(top = 4.dp), colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary))
    }
}

@Composable
private fun VideoLoading(message: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(size = 20.dp)
        Text(message, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
    }
}

private fun watchPercent(watch: Watch?): Int? = watch?.takeIf { it.duration > 0L && it.position > 0L }
    ?.let { (it.position.toDouble() / it.duration * 100.0).toInt().coerceIn(1, 100) }

@Composable
private fun VideoContent(
    vm: VideoViewModel, state: VideoState, scrollBehavior: ScrollBehavior,
    padding: PaddingValues, bottomInset: Dp,
    headerIntegrated: Boolean, onOpenCatalog: (() -> Unit)?,
    browseGridState: LazyGridState? = null,
    searchHeader: ReaderSearchHeaderState? = null,
    shelfQuery: String? = null,
    openDetail: (String, String) -> Unit = { source, id -> vm.detail(source, id) },
    playTitle: (String, String) -> Unit = vm::playTitle,
    play: (Int) -> Unit, openHistory: (Watch) -> Unit,
) {
    val routeStates = rememberSaveableStateHolder()
    val film = state.film
    if (film != null) {
        VideoFilmDetail(vm, state, film, scrollBehavior, padding, bottomInset, headerIntegrated, play)
        return
    }
    val shelf = state.shelf
    val wide = useReaderWideLayout()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val dismissKeyboard = { focusManager.clearFocus(); keyboard?.hide(); Unit }
    val routeKey = if (shelf == VideoShelf.HOME) "browse|${state.source}" else shelf.name
    val isHome = shelf == VideoShelf.HOME
    ReaderPullToRefresh(
        scrollBehavior = scrollBehavior, busy = state.waiting,
        enabled = isHome && state.sources.isNotEmpty() && searchHeader?.isSearching != true,
        headerInset = padding.calculateTopPadding(), onRefresh = { vm.refreshResults() },
    ) {
        routeStates.SaveableStateProvider(routeKey) {
            val gridState = if (browseGridState != null && (isHome || shelfQuery != null)) browseGridState else rememberLazyGridState()
            var libraryQuery by rememberSaveable { mutableStateOf("") }
            val localRows = if (shelf == VideoShelf.HISTORY) state.library.history else state.library.saved
            val q = (shelfQuery ?: libraryQuery).trim()
            val rows = remember(localRows, q, state.sources) {
                if (q.isBlank()) localRows else localRows.filter { mark ->
                    mark.title.name.contains(q, ignoreCase = true) || mark.name.contains(q, ignoreCase = true) ||
                        state.sources.firstOrNull { it.id == mark.source }?.name?.contains(q, ignoreCase = true) == true
                }
            }
            val selected = if (shelf == VideoShelf.SAVED && state.selectedSavedKey != null)
                rows.firstOrNull { it.key == state.selectedSavedKey } else null
            LaunchedEffect(selected, state.selectedSavedKey) {
                if (selected == null && state.selectedSavedKey != null) vm.selectSaved(null)
            }
            val capture = rememberReaderActionBarCapture(enabled = selected != null)
            var actionBarPx by remember { mutableIntStateOf(0) }
            val barHeight = with(LocalDensity.current) { actionBarPx.toDp() }
            val inset = if (selected == null) bottomInset else maxOf(bottomInset, barHeight, 88.dp)
            Box(Modifier.fillMaxSize()) {
            // SearchScreen uses horizontal result rows; wide windows can display two or more columns.
            LazyVerticalGrid(
                state = gridState,
                columns = if (wide) GridCells.Adaptive(if (isHome) 265.dp else 300.dp) else GridCells.Fixed(1),
                modifier = Modifier.fillMaxSize().then(capture.modifier).consumeWindowInsets(padding).imePadding(),
                contentPadding = PaddingValues(start = ReaderPageGutter, end = ReaderPageGutter,
                    top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp + inset),
                verticalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!headerIntegrated) item("shelves", span = { GridItemSpan(maxLineSpan) }) {
                    ReaderFilterTabs(tabs = listOf("Khám phá", "Đã lưu", "Lịch sử"),
                        selectedTabIndex = shelf.ordinal,
                        onTabSelected = { index -> VideoShelf.entries.getOrNull(index)?.let(vm::shelf) },
                        modifier = Modifier.fillMaxWidth())
                }
                if (isHome) {
                    if (state.sources.isNotEmpty()) {
                        // Legacy hosts still get the real search component; integrated hosts
                        // use Search's shared collapse behavior in the root header.
                        if (searchHeader == null) item("search", span = { GridItemSpan(maxLineSpan) }) {
                            ReaderSearchField(query = state.query,
                                onQueryChange = { value ->
                                    val query = value.take(160)
                                    if (query != state.query) {
                                        gridState.requestScrollToItem(0)
                                        vm.search(query)
                                    }
                                },
                                onSearch = { dismissKeyboard() }, label = "Tên phim",
                                modifier = Modifier.fillMaxWidth())
                        }
                        item("source", span = { GridItemSpan(maxLineSpan) }) {
                            VideoSourceSelector(state, { source ->
                                dismissKeyboard()
                                if (source != state.source) {
                                    gridState.requestScrollToItem(0)
                                    vm.selectSource(source)
                                }
                            }, { category ->
                                dismissKeyboard()
                                if (category != state.category) {
                                    gridState.requestScrollToItem(0)
                                    vm.selectCategory(category)
                                }
                            }, onRefresh = vm::refreshResults)
                        }
                        if (state.categoryError && state.query.isBlank()) {
                            item("category_error", span = { GridItemSpan(maxLineSpan) }) {
                                ReaderBasicComponent(title = "Không tải được danh mục", summary = "Chạm để thử lại",
                                    onClick = vm::refreshResults)
                            }
                        }
                        if (state.titles.isNotEmpty() && state.query.isNotBlank()) {
                            item("status", span = { GridItemSpan(maxLineSpan) }) {
                                ReaderBasicComponent(title = "Kết quả tìm kiếm",
                                    summary = "${state.titles.size} kết quả",
                                    endActions = {
                                        ReaderIconButton(onClick = { vm.refreshResults() }) {
                                            Icon(ReaderIcons.Refresh, "Tìm lại", Modifier.size(20.dp))
                                        }
                                    })
                            }
                        }
                    }
                    if (state.error != null) item("error", span = { GridItemSpan(maxLineSpan) }) {
                        VideoMessage("Không tải được phim", state.error, "Thử lại", vm::retry)
                    } else if (state.waiting) item("loading", span = { GridItemSpan(maxLineSpan) }) {
                        VideoLoading(if (state.titles.isNotEmpty()) "Đang mở chi tiết…" else "Đang tải phim…")
                    } else if (state.titles.isEmpty()) item("empty", span = { GridItemSpan(maxLineSpan) }) {
                        if (state.sources.isEmpty()) VideoMessage("Chưa có nguồn phim",
                            "Cài hoặc bật tiện ích Phim trong Kho tiện ích.",
                            if (onOpenCatalog != null) "Kho tiện ích" else null, onOpenCatalog)
                        else if (state.sources.none { it.id == state.source }) VideoMessage("Nguồn phim đã chọn không khả dụng",
                            "Chọn nguồn phim khác hoặc bật lại tiện ích.")
                        else VideoMessage(when {
                            state.query.isNotBlank() -> "Không tìm thấy phim"
                            state.category != null -> "Chưa có phim trong danh mục này"
                            else -> "Chưa có phim trong nguồn này"
                        },
                            action = "Tải lại", onClick = { vm.refreshResults() })
                    }
                    items(state.titles, key = { "${state.source}/${it.id}" }, contentType = { "film_row" }) { title ->
                        val progress = watchPercent(state.history(title.id))
                        val hit = remember(title, state.source, state.sources, progress) {
                            val name = state.sources.firstOrNull { it.id == state.source }?.name.orEmpty()
                            val label = listOfNotNull(name.takeIf { it.isNotBlank() }, progress?.let { "$it%" })
                                .joinToString(" · ")
                            title.searchHit(state.source, label)
                        }
                        FilmResultRow(hit,
                            onOpen = { source, id -> dismissKeyboard(); openDetail(source, id) },
                            onPlay = { source, id -> dismissKeyboard(); playTitle(source, id) },
                        )
                    }
                } else {
                    val history = shelf == VideoShelf.HISTORY
                    if (localRows.isNotEmpty() && shelfQuery == null) item("search", span = { GridItemSpan(maxLineSpan) }) {
                        ReaderSearchField(query = libraryQuery, onQueryChange = {
                            libraryQuery = it.take(160); gridState.requestScrollToItem(0)
                        }, onSearch = { dismissKeyboard() },
                            label = if (history) "Tìm trong lịch sử" else "Tìm phim đã lưu",
                            modifier = Modifier.fillMaxWidth())
                    }
                    if (state.error != null) item("error", span = { GridItemSpan(maxLineSpan) }) {
                        VideoMessage("Không tải được phim", state.error, "Thử lại", vm::retry)
                    } else if (state.waiting) item("loading", span = { GridItemSpan(maxLineSpan) }) {
                        VideoLoading("Đang tải phim…")
                    } else if (rows.isEmpty()) item("empty", span = { GridItemSpan(maxLineSpan) }) {
                        if (q.isNotBlank()) VideoMessage("Không tìm thấy phim")
                        else VideoMessage(if (history) "Chưa có lịch sử xem" else "Chưa lưu phim nào",
                            if (history) "Phim đã xem sẽ hiện ở đây." else "Lưu phim từ trang chi tiết.",
                            "Khám phá", { vm.shelf(VideoShelf.HOME) })
                    }
                    items(rows, key = { it.key }, contentType = { "film_row" }) { mark ->
                        val source = state.sources.firstOrNull { it.id == mark.source }
                        val label = source?.name ?: "Cần bật lại nguồn"
                        val summary = if (history) "${mark.name} · ${timestamp(mark.position)}" else label
                        VideoTitleRow(mark.title, if (source == null) label else summary,
                            watchPercent(mark), history = history, isSelected = selected?.key == mark.key,
                            onLongClick = if (history) null else ({
                                dismissKeyboard()
                                vm.selectSaved(mark.key)
                            })) {
                            dismissKeyboard()
                            if (selected != null) vm.selectSaved(mark.key.takeUnless { it == selected.key })
                            else if (source == null && onOpenCatalog != null) onOpenCatalog()
                            else if (history) openHistory(mark) else openDetail(mark.source, mark.title.id)
                        }
                    }
                }
            }
            if (shelf == VideoShelf.SAVED) {
                var previous by remember { mutableStateOf<Watch?>(null) }
                SideEffect { if (selected != null) previous = selected }
                var confirming by remember(selected?.key) { mutableStateOf(false) }
                (selected ?: previous)?.let { item ->
                    val latest = remember(state.library.history, item) { state.library.latestFor(item) }
                    val available = state.sources.any { it.id == item.source }
                    val horizontal = LocalReaderPageHorizontalInsets.current
                    ReaderGlassActionBar(
                        items = listOf(
                            ReaderGlassAction(ReaderIcons.Info, "Thông tin", enabled = available),
                            ReaderGlassAction(ReaderIcons.PlayFill, if (latest == null) "Xem phim" else "Xem tiếp", enabled = available),
                            ReaderGlassAction(ReaderIcons.Delete, "Bỏ lưu"),
                            ReaderGlassAction(ReaderIcons.Close1, "Hủy"),
                        ),
                        visible = selected != null,
                        explicitBackdrop = capture.backdrop,
                        enterDelayMillis = if (wide) 0L else 100L,
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .then(if (horizontal != null) Modifier.windowInsetsPadding(horizontal) else Modifier)
                            .onSizeChanged { actionBarPx = it.height },
                        onAction = { action ->
                            if (selected != null) {
                                if (action != 2) vm.selectSaved(null)
                                when (action) {
                                    0 -> openDetail(item.source, item.title.id)
                                    1 -> openHistory(latest ?: item)
                                    2 -> confirming = true
                                    else -> Unit
                                }
                            }
                        },
                    )
                    if (confirming && selected != null) {
                        com.novel.book.app.presentation.ReaderDeleteDialog("Bỏ lưu phim?", "Bỏ “${item.title.name}” khỏi Đã lưu? Lịch sử xem vẫn được giữ.", { confirming = false }) {
                            confirming = false
                            vm.removeSaved(item.key)
                        }
                    }
                }
            }
            }
        }
    }
}

/** Match StoryDetailScreen.storyHero: no enclosing card, portrait cover and metadata
 * side by side, compact progress line below. The synopsis lives in its own tab. */
@Composable
private fun VideoFilmOverview(film: Film, state: VideoState, headerIntegrated: Boolean, back: () -> Unit) {
    val cs = MiuixTheme.colorScheme
    val coverCorner = rememberCoverCornerDp()
    val latest = state.history(film.title.id)
    Column(Modifier.fillMaxWidth()) {
        if (!headerIntegrated) {
            ReaderIconButton(onClick = back) { Icon(ReaderIcons.Back, "Quay lại") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            VideoCover(film.title, modifier = Modifier.width(76.dp).aspectRatio(0.70f)
                .clip(RoundedCornerShape(coverCorner)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(film.title.name, style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold,
                    lineBreak = LineBreak.Heading), color = cs.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (film.title.author.isNotBlank()) Text(film.title.author,
                    style = MiuixTheme.textStyles.body2, color = cs.onSurfaceSecondary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                val source = state.sources.firstOrNull { it.id == state.source }?.name
                Text(listOfNotNull(source?.takeIf { it != film.title.author }, "${film.episodes.size} tập").joinToString(" · "),
                    style = MiuixTheme.textStyles.footnote1, color = cs.onSurfaceSecondary)
            }
        }
        val percent = watchPercent(latest)
        if (latest != null && percent != null) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Đang xem · ${latest.name}", modifier = Modifier.weight(1f, fill = false),
                    style = MiuixTheme.textStyles.footnote1, color = cs.onSurfaceSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(" · $percent%", style = MiuixTheme.textStyles.footnote1,
                    color = cs.onSurfaceSecondary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun VideoFilmDetail(
    vm: VideoViewModel, state: VideoState, film: Film, scrollBehavior: ScrollBehavior,
    padding: PaddingValues, bottomInset: Dp, headerIntegrated: Boolean, play: (Int) -> Unit,
) {
    val wide = useReaderWideLayout()
    val latest = state.history(film.title.id)
    val resume = film.episodes.indexOfFirst { it.id == latest?.episode }
    val resumeTime = latest?.let { resumeMs(it.position, it.duration) } ?: 0L
    val playLabel = if (resume >= 0 && resumeTime > 0L) "Xem tiếp" else if (resume >= 0) "Xem lại" else "Xem phim"
    val playSelected = { play(resume.coerceAtLeast(0)) }
    val playIcon = ImageVector.vectorResource(R.drawable.melox_player_play)
    val savedIcon = if (state.saved) ReaderIcons.Ok else ReaderIcons.AddBookmark
    val listState = key(film.title.id) { rememberLazyListState() }
    var selectedTab by rememberSaveable(film.title.id) { mutableIntStateOf(0) }
    val selectTab: (Int) -> Unit = { next ->
        if (next != selectedTab) {
            if (listState.firstVisibleItemIndex > 0) listState.requestScrollToItem(if (wide) 2 else 1)
            selectedTab = next
        }
    }
    val context = LocalContext.current
    val showMessage = LocalReaderMessage.current
    val pageLinks = listOfNotNull(
        film.title.pageUrl.takeIf { it.isNotBlank() }?.let { "Liên kết phim" to it },
        film.episodes.getOrNull(resume.coerceAtLeast(0))?.pageUrl?.takeIf { it.isNotBlank() }
            ?.let { (if (resume >= 0) "Liên kết tập đang xem" else "Liên kết tập đầu tiên") to it },
    )

    // Independent sibling capture, same implementation as the story detail action bar.
    val capture = rememberReaderActionBarCapture(enabled = !wide)
    var actionBarPx by remember { mutableIntStateOf(0) }
    val actionBarHeight = if (wide) 0.dp else if (actionBarPx > 0) {
        with(LocalDensity.current) { actionBarPx.toDp() }
    } else 70.dp
    Box(Modifier.fillMaxSize()) {
        val scrollEpisodes = remember(film, state.source, state.library.history, selectedTab, resume) {
            if (selectedTab == 1) film.episodeRows(state.source, state.library.history,
                if (resumeTime > 0L) resume else -1) else emptyList()
        }
        ReaderChapterList(
                chapters = scrollEpisodes, state = listState, scrollBehavior = scrollBehavior,
                modifier = Modifier.fillMaxSize()
                    .padding(bottom = if (!wide && capture.backdrop == null) actionBarHeight else 0.dp)
                    .then(capture.modifier).consumeWindowInsets(padding).imePadding()
                    .readerTabSwipe(selectedTab, 2, onSelect = selectTab),
                contentPadding = PaddingValues(start = ReaderPageGutter, end = ReaderPageGutter,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = 20.dp + bottomInset + if (capture.backdrop != null) actionBarHeight else 0.dp),
                verticalArrangement = Arrangement.spacedBy(if (selectedTab == 1) 0.dp else 8.dp),
            ) {
                item("overview") {
                    VideoFilmOverview(film, state, headerIntegrated, { vm.back() })
                }
                if (wide) item("actions") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReaderTextButton(playLabel, playSelected, Modifier.weight(1.4f),
                            enabled = film.episodes.isNotEmpty(), colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary))
                        ReaderTextButton(if (state.saved) "Đã lưu" else "Lưu", vm::favorite, Modifier.weight(1f))
                    }
                }
                item("tabs") {
                    ReaderFilterTabs(
                        tabs = listOf("Giới thiệu", "Danh sách tập (${film.episodes.size})"),
                        selectedTabIndex = selectedTab,
                        onTabSelected = selectTab,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                    )
                }
                state.error?.let { err ->
                    item("error") { VideoMessage("Không tải được phim", err, "Thử lại", vm::retry) }
                }
                if (selectedTab == 0) {
                    item("description") {
                        SmallTitle("Tóm tắt nội dung", insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp))
                        WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                            Text(film.title.description.ifBlank { "Nguồn phim chưa cung cấp mô tả chi tiết." },
                                style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                    item("link_info") {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("Liên kết", insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp))
                            WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                if (pageLinks.isEmpty()) {
                                    ReaderBasicComponent(title = "Nguồn phim chưa cung cấp liên kết trang")
                                } else pageLinks.forEach { (label, url) ->
                                    DetailLinkRow(label, url, onCopy = {
                                        val safeUrl = validatedVideoPage(state.source, url)
                                        if (safeUrl.isBlank()) showMessage("Liên kết nguồn không còn hợp lệ", true)
                                        else {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText(label, safeUrl))
                                            showMessage("Đã sao chép $label", false)
                                        }
                                    }, onOpen = {
                                        val safeUrl = validatedVideoPage(state.source, url)
                                        if (safeUrl.isBlank()) showMessage("Liên kết nguồn không còn hợp lệ", true)
                                        else runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))) }
                                            .onFailure { showMessage("Không mở được liên kết", true) }
                                    })
                                }
                            }
                        }
                    }
                } else {
                    if (film.episodes.isEmpty()) item("empty") { VideoMessage("Chưa có tập phim") }
                    itemsIndexed(scrollEpisodes, key = { _, row -> "episode/" + row.chapterId },
                        contentType = { _, _ -> "episode" }) { i, row ->
                        DetailChapterRow(row, reading = false, playing = false, buffering = false,
                            smooth = false, endsGroup = i == scrollEpisodes.lastIndex, video = true) { play(i) }
                    }
                }
                if (state.waiting) item("loading") { VideoLoading("Đang tải phim…") }
            }
        if (!wide) ReaderGlassActionBar(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset)
                .onSizeChanged { actionBarPx = it.height },
            explicitBackdrop = capture.backdrop,
            defaultWindowInsetsPadding = false,
            items = listOf(
                ReaderGlassAction(playIcon, playLabel, enabled = film.episodes.isNotEmpty()),
                ReaderGlassAction(savedIcon, if (state.saved) "Đã lưu" else "Lưu"),
            ),
            onAction = { action -> if (action == 0) playSelected() else vm.favorite() },
        )
    }
}


@Composable
internal fun VideoEpisodePicker(state: VideoState, show: Boolean, dismiss: () -> Unit, select: (Int) -> Unit) {
    val film = state.film ?: return
    if (!show) return
    var query by remember(state.source, film.title.id) { mutableStateOf("") }
    var filter by remember(state.source, film.title.id) { mutableStateOf(ChapterFilter.ALL) }
    val rows = remember(film, state.library.history, state.source, state.index) {
        film.episodeRows(state.source, state.library.history, state.index)
    }
    val visible = remember(rows, filter, query) { filterEpisodes(rows, filter, query) }
    ReaderBottomSheet(
        progressiveHeader = false, show = true, title = "Danh sách tập", onDismissRequest = dismiss,
        sheetMaxWidth = if (useReaderWideLayout()) 760.dp else BottomSheetDefaults.maxWidth,
        insideMargin = DpSize(0.dp, 8.dp), defaultWindowInsetsPadding = false,
    ) {
        SessionChapterList(visible, query, { query = it }, filter, { filter = it },
            playing = state.playing, video = true) { number ->
            dismiss()
            select(number - 1)
        }
    }
}

package com.novel.book.app.video

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novel.book.app.presentation.*
import com.novel.book.app.presentation.components.*
import com.novel.book.app.presentation.screens.SettingsGlassDivider
import com.novel.book.app.presentation.screens.SettingsPreferenceGroup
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
        ReaderArrowPreference(title = "Xem video", summary = "Nguồn video, phim đã lưu và lịch sử xem",
            startAction = { Icon(ReaderIcons.Play, null) },
            onClick = { VideoActivity.open(context) })
    }
}

internal fun timestamp(ms: Long): String {
    val total = ms.coerceAtLeast(0) / 1000
    val minutes = (total / 60 % 60).toString().padStart(2, '0')
    val seconds = (total % 60).toString().padStart(2, '0')
    return (if (total >= 3600) "${total / 3600}:" else "") + "$minutes:$seconds"
}

/** The root embeds these same tabs in ReaderTopAppBar, just like LibraryCategoryTabs. */
@Composable
internal fun VideoBrowseHeaderTabs(state: VideoState, onShelf: (VideoShelf) -> Unit) {
    if (state.film != null) return
    ReaderFilterTabs(
        tabs = listOf("Khám phá", "Đã lưu", "Lịch sử"),
        selectedTabIndex = state.shelf.ordinal,
        onTabSelected = { index -> VideoShelf.entries.getOrNull(index)?.let(onShelf) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter, vertical = 6.dp),
    )
}

@Composable
internal fun VideoFilmHeaderActions(state: VideoState, onFavorite: () -> Unit) {
    if (state.film == null) return
    ReaderGlassHeaderButton(onClick = onFavorite) {
        Icon(if (state.saved) ReaderIcons.Ok else ReaderIcons.AddBookmark,
            if (state.saved) "Bỏ lưu phim" else "Lưu phim")
    }
}

@Composable
internal fun VideoTab(
    scrollBehavior: ScrollBehavior,
    insets: PaddingValues,
    active: Boolean,
    onOpenCatalog: (() -> Unit)? = null,
    browserVm: VideoViewModel? = null,
    headerIntegrated: Boolean = false,
    onPlay: ((VideoState, Int) -> Unit)? = null,
    onOpenHistory: ((Watch) -> Unit)? = null,
) {
    val context = LocalContext.current
    val vm: VideoViewModel = browserVm ?: viewModel(key = "reader-video-browser")
    val state by vm.state.collectAsStateSafe()
    LaunchedEffect(active) {
        if (active) {
            if (vm.state.value == VideoState()) vm.open(null, VideoShelf.HOME)
            else vm.refreshShelf()
        }
    }
    LifecycleResumeEffect(active) {
        if (active && vm.state.value != VideoState()) vm.refreshShelf()
        onPauseOrDispose {}
    }
    BackHandler(enabled = active && state.film != null) { vm.back() }
    VideoContent(
        vm, state, scrollBehavior, insets,
        bottomInset = LocalBottomBarInset.current,
        headerIntegrated = headerIntegrated,
        onOpenCatalog = onOpenCatalog,
        play = { index ->
            val film = state.film
            val episode = film?.episodes?.getOrNull(index)
            if (active && film != null && episode != null) {
                if (onPlay != null) onPlay(state, index)
                else VideoActivity.openEpisode(context, state.source, film.title.id, episode.id)
            }
        },
        openHistory = { mark ->
            if (active) {
                if (onOpenHistory != null) onOpenHistory(mark)
                else VideoActivity.openEpisode(context, mark.source, mark.title.id, mark.episode)
            }
        },
    )
}

@Composable
internal fun VideoBrowser(vm: VideoViewModel, state: VideoState, back: () -> Unit) {
    val scrollBehavior = MiuixScrollBehavior()
    val film = state.film
    ReaderPageBackdrop { capture ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = wallpaperSurfaceColor(MiuixTheme.colorScheme.surface),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(
                    title = if (film == null) "Phim" else "Chi tiết phim",
                    scrollBehavior = scrollBehavior,
                    navigationIcon = { ReaderGlassHeaderButton(onClick = back) { Icon(ReaderIcons.Back, "Quay lại") } },
                    actions = { VideoFilmHeaderActions(state, vm::favorite) },
                    bottomContent = { VideoBrowseHeaderTabs(state, vm::shelf) },
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().then(capture)) {
                VideoContent(vm, state, scrollBehavior, padding,
                    bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    headerIntegrated = true, onOpenCatalog = null, play = vm::play,
                    openHistory = { mark -> vm.detail(mark.source, mark.title.id, mark.episode) })
            }
        }
    }
}

/** Match SearchResultRow's native card/BasicComponent, but do not invent posters:
 * the current video extension Title contract has no cover URL. */
@Composable
private fun VideoTitleRow(
    title: Title,
    subtitle: String,
    icon: ImageVector = ReaderIcons.Movie,
    actionIcon: ImageVector = ReaderIcons.ChevronForward,
    actionLabel: String,
    showDescription: Boolean = true,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
        ReaderBasicComponent(
            insideMargin = PaddingValues(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            startAction = {
                Icon(icon, null, Modifier.size(26.dp), tint = cs.onSurfaceVariantActions)
            },
            endActions = {
                Icon(actionIcon, null, Modifier.size(20.dp),
                    tint = if (actionIcon == ReaderIcons.Play) cs.primary else cs.onSurfaceVariantActions)
            },
            role = Role.Button,
            onClickLabel = actionLabel,
            onClick = onClick,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title.name, style = MiuixTheme.textStyles.body1, color = cs.onSurfaceContainer,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(subtitle, style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (showDescription && title.description.isNotBlank() && title.description != subtitle) {
                    Text(title.description, style = MiuixTheme.textStyles.footnote2,
                        color = cs.onSurfaceVariantSummary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun VideoSourceSelector(state: VideoState, onSource: (String) -> Unit, onOpenCatalog: (() -> Unit)?) {
    SettingsPreferenceGroup {
        ReaderDropdownPreference(
            title = "Nguồn phim",
            items = state.sources.map { it.name },
            selectedIndex = state.sources.indexOfFirst { it.id == state.source }.coerceAtLeast(0),
            onSelectedIndexChange = { index -> state.sources.getOrNull(index)?.let { onSource(it.id) } },
        )
        if (onOpenCatalog != null) {
            SettingsGlassDivider(Modifier.padding(horizontal = 12.dp))
            ReaderArrowPreference(
                title = "Quản lý nguồn phim",
                startAction = { Icon(ReaderIcons.ThirdPartyAppsData, null, Modifier.size(22.dp)) },
                onClick = onOpenCatalog,
            )
        }
    }
}

@Composable
private fun VideoMessage(
    title: String,
    summary: String? = null,
    action: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val cs = MiuixTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MiuixTheme.textStyles.title4, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, color = cs.onSurface)
        if (!summary.isNullOrBlank()) Text(summary, style = MiuixTheme.textStyles.body2,
            color = cs.onSurfaceVariantSummary, textAlign = TextAlign.Center)
        if (action != null && onClick != null) {
            ReaderTextButton(action, onClick, modifier = Modifier.padding(top = 4.dp),
                colors = readerModalTextButtonColors(GlassDialogButtonRole.Primary))
        }
    }
}

@Composable
private fun VideoLoading(message: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(size = 20.dp)
        Text(message, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
    }
}

@Composable
private fun VideoDescription(text: String) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var canExpand by remember(text) { mutableStateOf(false) }
    Text(text, style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        maxLines = if (expanded) Int.MAX_VALUE else 4,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { canExpand = it.hasVisualOverflow || it.lineCount > 4 },
        modifier = Modifier.fillMaxWidth())
    if (canExpand || expanded) {
        ReaderTextButton(text = if (expanded) "Thu gọn" else "Xem thêm", onClick = { expanded = !expanded })
    }
}

@Composable
private fun VideoFilmHero(
    film: Film, state: VideoState, headerIntegrated: Boolean, back: () -> Unit, favorite: () -> Unit, play: (Int) -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val latest = state.history(film.title.id)
    val resume = film.episodes.indexOfFirst { it.id == latest?.episode }
    val resumeTime = latest?.let { resumeMs(it.position, it.duration) } ?: 0L
    WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!headerIntegrated) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ReaderIconButton(onClick = back) { Icon(ReaderIcons.Back, "Quay lại") }
                    Spacer(Modifier.weight(1f))
                    ReaderIconButton(onClick = favorite) {
                        Icon(if (state.saved) ReaderIcons.Ok else ReaderIcons.AddBookmark,
                            if (state.saved) "Bỏ lưu phim" else "Lưu phim")
                    }
                }
            }
            Text(film.title.name, style = MiuixTheme.textStyles.title3, color = cs.onSurface)
            val sourceLabel = state.sources.firstOrNull { it.id == state.source }?.name
            val metadata = listOfNotNull(
                film.title.author.takeIf { it.isNotBlank() }, sourceLabel?.takeIf { it != film.title.author },
                "${film.episodes.size} tập",
            ).joinToString(" · ")
            Text(metadata, style = MiuixTheme.textStyles.footnote1, color = cs.onSurfaceVariantSummary)
            if (film.title.description.isNotBlank()) VideoDescription(film.title.description)
            ReaderButton(
                onClick = { play(resume.coerceAtLeast(0)) },
                enabled = film.episodes.isNotEmpty(),
                colors = readerModalButtonColors(GlassDialogButtonRole.Primary),
                modifier = Modifier.fillMaxWidth(),
                minHeight = 44.dp,
            ) {
                Icon(ReaderIcons.Play, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(when {
                    resume >= 0 && resumeTime > 0L -> "Xem tiếp · ${timestamp(resumeTime)}"
                    resume >= 0 -> "Phát lại"
                    else -> "Phát phim"
                })
            }
        }
    }
}

/** Reuse the flat Chapter row style; a very long episode list does not need
 * an individual glass capture/rim for every item. */
@Composable
private fun VideoEpisodeRow(episode: Episode, mark: Watch?, last: Boolean, play: () -> Unit) {
    val cs = MiuixTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        ReaderBasicComponent(
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            role = Role.Button,
            onClickLabel = "Phát ${episode.name}",
            onClick = play,
            endActions = {
                Icon(ReaderIcons.Play, null, Modifier.size(20.dp),
                    tint = if (mark != null && mark.position > 0L) cs.primary else cs.onSurfaceVariantActions)
            },
        ) {
            Text(episode.name, style = MiuixTheme.textStyles.body1, color = cs.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (mark != null && mark.position > 0L) {
                Text("Đã xem ${timestamp(mark.position)} / ${timestamp(mark.duration)}",
                    style = MiuixTheme.textStyles.footnote2, color = cs.onSurfaceVariantSummary)
            }
        }
        if (!last) SettingsGlassDivider(Modifier.padding(horizontal = 12.dp))
    }
}

@Composable
private fun VideoContent(
    vm: VideoViewModel, state: VideoState, scrollBehavior: ScrollBehavior,
    padding: PaddingValues, bottomInset: Dp,
    headerIntegrated: Boolean, onOpenCatalog: (() -> Unit)?,
    play: (Int) -> Unit, openHistory: (Watch) -> Unit,
) {
    val film = state.film
    val shelf = state.shelf
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val dismissKeyboard = { focusManager.clearFocus(); keyboard?.hide(); Unit }
    val routeStates = rememberSaveableStateHolder()
    // Give returning from film detail the same list position as Library tabs.
    val routeKey = if (film != null) "detail"
        else if (shelf == VideoShelf.HOME) "browse|${state.source}" else shelf.name
    val canRefresh = film == null && shelf == VideoShelf.HOME && state.sources.isNotEmpty()
    ReaderPullToRefresh(
        scrollBehavior = scrollBehavior,
        busy = state.waiting,
        enabled = canRefresh,
        headerInset = padding.calculateTopPadding(),
        onRefresh = { vm.browse(state.source, state.query) },
    ) {
        routeStates.SaveableStateProvider(routeKey) {
            val listState = key(film?.title?.id) { rememberLazyListState() }
            var libraryQuery by rememberSaveable { mutableStateOf("") }
            val localRows = if (shelf == VideoShelf.HISTORY) state.library.history else state.library.saved
            val q = libraryQuery.trim()
            val rows = remember(localRows, q, state.sources) {
                if (q.isBlank()) localRows else localRows.filter { mark ->
                    mark.title.name.contains(q, ignoreCase = true) || mark.name.contains(q, ignoreCase = true) ||
                        state.sources.firstOrNull { it.id == mark.source }?.name?.contains(q, ignoreCase = true) == true
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding(),
                contentPadding = PaddingValues(
                    start = ReaderPageGutter, end = ReaderPageGutter,
                    top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp + bottomInset,
                ),
                verticalArrangement = Arrangement.spacedBy(if (film == null) 8.dp else 0.dp),
            ) {
                if (film == null && !headerIntegrated) item("shelves") {
                    // In older hosts only; the root and standalone header hold
                    // these tabs in the native TopAppBar when integrated.
                    ReaderFilterTabs(
                        tabs = listOf("Khám phá", "Đã lưu", "Lịch sử"),
                        selectedTabIndex = shelf.ordinal,
                        onTabSelected = { index -> VideoShelf.entries.getOrNull(index)?.let(vm::shelf) },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    )
                }
                if (film != null) {
                    item("about") {
                        VideoFilmHero(film, state, headerIntegrated, { vm.back() }, vm::favorite, play)
                    }
                    item("chapters") {
                        SmallTitle("Danh sách tập", insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp))
                    }
                    itemsIndexed(film.episodes, key = { _, ep -> "episode/" + ep.id }, contentType = { _, _ -> "episode" }) { i, ep ->
                        VideoEpisodeRow(ep, state.history(film.title.id, ep.id), i == film.episodes.lastIndex) { play(i) }
                    }
                } else if (shelf == VideoShelf.HOME) {
                    if (state.sources.isNotEmpty()) {
                        item("source", contentType = "filters") {
                            VideoSourceSelector(state, onSource = { source ->
                                dismissKeyboard()
                                if (source != state.source) vm.browse(source, "")
                            }, onOpenCatalog = onOpenCatalog)
                        }
                        item("search", contentType = "search") {
                            ReaderSearchField(
                                query = state.query,
                                onQueryChange = { value ->
                                    val query = value.take(160)
                                    if (query != state.query) {
                                        listState.requestScrollToItem(0)
                                        vm.browse(state.source, query)
                                    }
                                },
                                onSearch = { dismissKeyboard() },
                                label = "Tên phim",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.titles.isNotEmpty()) item("result_status") {
                            SmallTitle(
                                if (state.query.isBlank()) "Khám phá · ${state.titles.size}" else "Kết quả · ${state.titles.size}",
                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    if (state.error != null) item("load_error") {
                        VideoMessage("Không tải được phim", state.error, "Thử lại", vm::retry)
                    } else if (state.waiting) item("loading") {
                        VideoLoading(if (state.titles.isNotEmpty()) "Đang mở chi tiết…" else "Đang tải phim…")
                    } else if (state.titles.isEmpty()) item("empty") {
                        if (state.sources.isEmpty()) {
                            VideoMessage("Chưa có nguồn phim", "Cài hoặc bật tiện ích Video trong Kho tiện ích.",
                                if (onOpenCatalog != null) "Kho tiện ích" else null, onOpenCatalog)
                        } else VideoMessage(
                            if (state.query.isBlank()) "Chưa có phim trong nguồn này" else "Không tìm thấy phim",
                            action = "Tải lại", onClick = { vm.browse(state.source, state.query) },
                        )
                    }
                    items(state.titles, key = { "film/" + it.id }, contentType = { "film" }) { title ->
                        VideoTitleRow(title, subtitle = title.author, actionLabel = "Chi tiết ${title.name}") {
                            dismissKeyboard(); vm.detail(state.source, title.id)
                        }
                    }
                } else {
                    val history = shelf == VideoShelf.HISTORY
                    if (localRows.isNotEmpty()) item("local_search") {
                        ReaderSearchField(
                            query = libraryQuery,
                            onQueryChange = {
                                libraryQuery = it.take(160)
                                listState.requestScrollToItem(0)
                            },
                            onSearch = { dismissKeyboard() },
                            label = if (history) "Tìm trong lịch sử" else "Tìm phim đã lưu",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.error != null) item("load_error") {
                        VideoMessage("Không tải được phim", state.error, "Thử lại", vm::retry)
                    } else if (state.waiting) item("loading") {
                        VideoLoading("Đang tải phim…")
                    } else if (rows.isEmpty()) item("empty") {
                        if (q.isNotBlank()) VideoMessage("Không tìm thấy phim")
                        else VideoMessage(
                            if (history) "Chưa có lịch sử xem" else "Chưa lưu phim nào",
                            if (history) "Phim đã xem sẽ hiện ở đây." else "Nhấn dấu trang trong chi tiết phim để lưu.",
                            "Khám phá", { vm.shelf(VideoShelf.HOME) },
                        )
                    }
                    items(rows, key = { it.key }, contentType = { if (history) "history" else "saved" }) { mark ->
                        val source = state.sources.firstOrNull { it.id == mark.source }
                        val label = source?.name ?: "Cần cài hoặc bật lại nguồn"
                        val summary = if (history) listOf(label, mark.name, timestamp(mark.position)).joinToString(" · ") else label
                        VideoTitleRow(
                            title = mark.title, subtitle = summary,
                            actionIcon = if (history) ReaderIcons.Play else ReaderIcons.ChevronForward,
                            actionLabel = if (history) "Xem tiếp ${mark.title.name}" else "Chi tiết ${mark.title.name}",
                            showDescription = false,
                        ) {
                            dismissKeyboard()
                            if (source == null && onOpenCatalog != null) onOpenCatalog()
                            else if (history) openHistory(mark) else vm.detail(mark.source, mark.title.id)
                        }
                    }
                }
                if (film != null && state.waiting) item("loading") { VideoLoading("Đang tải…") }
                if (film != null && state.error != null) item("error") {
                    VideoMessage("Không tải được phim", state.error, "Thử lại", vm::retry)
                }
            }
        }
    }
}

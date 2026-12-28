package com.novel.book.app.video

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novel.book.app.presentation.*
import com.novel.book.app.presentation.components.*
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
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


@Composable
internal fun VideoTab(
    scrollBehavior: ScrollBehavior,
    insets: PaddingValues,
    active: Boolean,
    onOpenCatalog: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val vm: VideoViewModel = viewModel(key = "reader-video-browser")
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
        showFilmActions = true,
        onOpenCatalog = onOpenCatalog,
        play = { index ->
            val film = state.film
            val episode = film?.episodes?.getOrNull(index)
            if (active && film != null && episode != null) VideoActivity.openEpisode(context, state.source, film.title.id, episode.id)
        },
        openHistory = { mark ->
            if (active) VideoActivity.openEpisode(context, mark.source, mark.title.id, mark.episode)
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
                    title = film?.title?.name ?: "Phim", scrollBehavior = scrollBehavior,
                    navigationIcon = { ReaderGlassHeaderButton(onClick = back) { Icon(ReaderIcons.Back, "Quay lại") } },
                    actions = {
                        if (film != null) ReaderGlassHeaderButton(onClick = vm::favorite) {
                            Icon(if (state.saved) ReaderIcons.Ok else ReaderIcons.AddBookmark, if (state.saved) "Bỏ lưu" else "Lưu phim")
                        }
                    },
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().then(capture)) {
                VideoContent(vm, state, scrollBehavior, padding,
                    bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    showFilmActions = false, onOpenCatalog = null, play = vm::play,
                    openHistory = { mark -> vm.detail(mark.source, mark.title.id, mark.episode) })
            }
        }
    }
}

@Composable
private fun VideoRow(label: String, summary: String?, click: () -> Unit) {
    WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
        ReaderArrowPreference(title = label, summary = summary?.takeIf { it.isNotBlank() }, onClick = click)
    }
}

@Composable
private fun VideoContent(
    vm: VideoViewModel, state: VideoState, scrollBehavior: ScrollBehavior,
    padding: PaddingValues, bottomInset: androidx.compose.ui.unit.Dp,
    showFilmActions: Boolean, onOpenCatalog: (() -> Unit)?,
    play: (Int) -> Unit, openHistory: (Watch) -> Unit,
) {
    val film = state.film
    val shelf = state.shelf
    val cs = MiuixTheme.colorScheme
    ReaderPullToRefresh(
        scrollBehavior = scrollBehavior,
        busy = state.waiting,
        enabled = film == null && shelf == VideoShelf.HOME && state.sources.isNotEmpty(),
        headerInset = padding.calculateTopPadding(),
        onRefresh = { vm.browse(state.source, state.query) },
    ) {
        key(shelf, state.source, film?.title?.id) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding(),
                contentPadding = PaddingValues(
                    start = ReaderPageGutter, end = ReaderPageGutter,
                    top = padding.calculateTopPadding() + 4.dp, bottom = 28.dp + bottomInset,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (film == null) item("shelves") {
                    ReaderFilterTabs(
                        tabs = listOf("Khám phá", "Đã lưu", "Lịch sử"),
                        selectedTabIndex = shelf.ordinal, onTabSelected = { vm.shelf(VideoShelf.entries[it]) },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    )
                }
                if (film != null) {
                    val latest = state.history(film.title.id)
                    item("about") {
                        WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (showFilmActions) Row(
                                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ReaderIconButton(onClick = { vm.back() }) { Icon(ReaderIcons.Back, "Quay lại") }
                                    Text(film.title.name, style = MiuixTheme.textStyles.title4, modifier = Modifier.weight(1f))
                                    ReaderIconButton(onClick = vm::favorite) {
                                        Icon(if (state.saved) ReaderIcons.Ok else ReaderIcons.AddBookmark,
                                            if (state.saved) "Bỏ lưu" else "Lưu phim")
                                    }
                                } else Text(film.title.name, style = MiuixTheme.textStyles.title4)
                                if (film.title.author.isNotBlank()) Text(film.title.author, color = cs.primary, style = MiuixTheme.textStyles.footnote1)
                                if (film.title.description.isNotBlank()) Text(film.title.description, style = MiuixTheme.textStyles.body2)
                                val resume = film.episodes.indexOfFirst { it.id == latest?.episode }
                                ReaderTextButton(
                                    text = if (resume >= 0) "Xem tiếp · ${timestamp(latest?.position ?: 0L)}" else "Phát từ đầu",
                                    onClick = { play(resume.coerceAtLeast(0)) }, modifier = Modifier.fillMaxWidth(),
                                    colors = readerModalTextButtonColors(top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Primary),
                                )
                            }
                        }
                    }
                    item("chapterCount") { SectionLabel("Danh sách tập · ${film.episodes.size}") }
                    itemsIndexed(film.episodes, key = { _, ep -> "episode/" + ep.id }) { i, ep ->
                        val mark = state.history(film.title.id, ep.id)
                        VideoRow(ep.name, mark?.let { timestamp(it.position) + " / " + timestamp(it.duration) }) { play(i) }
                    }
                } else if (shelf == VideoShelf.HOME) {
                    if (state.sources.isNotEmpty()) {
                        item("source") {
                            WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                ReaderDropdownPreference("Nguồn", state.sources.map { it.name },
                                    state.sources.indexOfFirst { it.id == state.source }.coerceAtLeast(0),
                                    { vm.browse(state.sources[it].id, "") })
                            }
                        }
                        item("search") {
                            ReaderSearchField(state.query, { vm.browse(state.source, it.take(160)) },
                                "Tìm phim trong nguồn", modifier = Modifier.fillMaxWidth())
                        }
                    }
                    items(state.titles, key = { "film/" + it.id }) { title ->
                        VideoRow(title.name, title.description.ifBlank { title.author }) { vm.detail(state.source, title.id) }
                    }
                    if (!state.waiting && state.error == null && state.titles.isEmpty()) item("empty") {
                        WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(if (state.sources.isEmpty()) "Cài và bật nguồn ở Kho tiện ích → Video." else "Không tìm thấy phim.",
                                    style = MiuixTheme.textStyles.body2, color = cs.onSurfaceVariantSummary)
                                if (state.sources.isEmpty() && onOpenCatalog != null)
                                    ReaderTextButton("Kho tiện ích", onOpenCatalog, Modifier.fillMaxWidth())
                            }
                        }
                    }
                } else {
                    val history = shelf == VideoShelf.HISTORY
                    val rows = if (history) state.library.history else state.library.saved
                    if (rows.isEmpty() && !state.waiting) item("empty") {
                        WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                            Text(if (history) "Chưa có lịch sử xem." else "Mở chi tiết phim rồi nhấn dấu trang để lưu.",
                                style = MiuixTheme.textStyles.body2, color = cs.onSurfaceVariantSummary)
                        }
                    }
                    items(rows, key = { it.key }) { mark ->
                        val source = state.sources.firstOrNull { it.id == mark.source }
                        val label = source?.name ?: "Cần cài hoặc bật lại nguồn"
                        VideoRow(mark.title.name, if (history) "$label · ${mark.name} · ${timestamp(mark.position)}" else label) {
                            if (history) openHistory(mark) else vm.detail(mark.source, mark.title.id)
                        }
                    }
                }
                if (state.waiting) item("loading") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(size = 28.dp) }
                }
                state.error?.let { item("error") { VideoRow("Thử lại", it, vm::retry) } }
            }
        }
    }
}

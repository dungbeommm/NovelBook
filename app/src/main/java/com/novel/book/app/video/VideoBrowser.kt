package com.novel.book.app.video

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.*
import com.novel.book.app.presentation.components.*
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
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
private fun VideoRow(label: String, summary: String?, click: () -> Unit) {
    WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
        ReaderArrowPreference(title = label, summary = summary?.takeIf { it.isNotBlank() }, onClick = click)
    }
}

@Composable
internal fun VideoBrowser(vm: VideoViewModel, state: VideoState, back: () -> Unit) {
    val film = state.film
    val saved = state.saved
    val shelf = state.shelf
    ReaderPageBackdrop { capture ->
        Column(Modifier.fillMaxSize().navigationBarsPadding().displayCutoutPadding()) {
            ReaderTopAppBar(
                title = film?.title?.name ?: "Video", expandable = false,
                navigationIcon = {
                    ReaderGlassHeaderButton(onClick = back) { Icon(ReaderIcons.Back, "Quay lại") }
                },
                actions = {
                    if (film != null) ReaderGlassHeaderButton(onClick = vm::favorite) {
                        Icon(if (saved) ReaderIcons.Ok else ReaderIcons.AddBookmark, if (saved) "Bỏ lưu" else "Lưu phim")
                    }
                },
            )
            if (film == null) {
                ReaderFilterTabs(
                    tabs = listOf("Khám phá", "Đã lưu", "Lịch sử"),
                    selectedTabIndex = shelf.ordinal, onTabSelected = { vm.shelf(VideoShelf.entries[it]) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter, vertical = 8.dp),
                )
            }
            key(shelf, state.source, film?.title?.id) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().then(capture),
                    contentPadding = PaddingValues(horizontal = ReaderPageGutter, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (film != null) {
                        val latest = state.history(film.title.id)
                        item("about") {
                            WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(18.dp)) {
                                Text(film.title.name, style = MiuixTheme.textStyles.body1)
                                if (film.title.author.isNotEmpty()) Text(film.title.author,
                                    color = MiuixTheme.colorScheme.primary, style = MiuixTheme.textStyles.footnote1)
                                if (film.title.description.isNotEmpty()) Text(film.title.description,
                                    modifier = Modifier.padding(vertical = 12.dp), style = MiuixTheme.textStyles.body2)
                                val resume = film.episodes.indexOfFirst { it.id == latest?.episode }
                                ReaderTextButton(
                                    text = if (resume >= 0) "Xem tiếp · ${timestamp(latest?.position ?: 0L)}" else "Phát từ đầu",
                                    onClick = { vm.play(resume.coerceAtLeast(0)) }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                        item("chapterCount") { Text("Danh sách tập · ${film.episodes.size}") }
                        itemsIndexed(film.episodes, key = { _, ep -> "episode/" + ep.id }) { i, ep ->
                            val mark = state.history(film.title.id, ep.id)
                            VideoRow(ep.name, mark?.let { timestamp(it.position) + " / " + timestamp(it.duration) }) { vm.play(i) }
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
                            VideoRow(title.name, title.description.ifBlank { title.author }) {
                                vm.detail(state.source, title.id)
                            }
                        }
                        if (!state.waiting && state.error == null && state.titles.isEmpty()) item("empty") {
                            Text(if (state.sources.isEmpty()) "Cài và bật nguồn ở Kho tiện ích → Video." else "Không tìm thấy phim.")
                        }
                    } else {
                        val history = shelf == VideoShelf.HISTORY
                        val rows = if (history) state.library.history else state.library.saved
                        if (rows.isEmpty() && !state.waiting) item("empty") {
                            Text(if (history) "Chưa có lịch sử xem." else "Mở chi tiết phim rồi nhấn dấu trang để lưu.")
                        }
                        items(rows, key = { it.key }) { mark ->
                            val source = state.sources.firstOrNull { it.id == mark.source }
                            val label = source?.name ?: "Cần cài hoặc bật lại nguồn"
                            VideoRow(mark.title.name, if (history) "$label · ${mark.name} · ${timestamp(mark.position)}" else label) {
                                vm.detail(mark.source, mark.title.id, if (history) mark.episode else null)
                            }
                        }
                    }
                    if (state.waiting) item("loading") { CircularProgressIndicator(size = 28.dp) }
                    state.error?.let { item("error") { VideoRow("Thử lại", it, vm::retry) } }
                }
            }
        }
    }
}

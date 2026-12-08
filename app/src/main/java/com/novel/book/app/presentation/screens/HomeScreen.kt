package com.novel.book.app.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Story
import com.novel.book.app.model.Tab
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.openStoryDetail
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(vm: PlayerViewModel, ui: UiState) {
    val library = remember(ui.historyItems, ui.libraryItems) { vm.allStories() }
    val history = remember(ui.historyItems, ui.libraryItems) { vm.historyStories() }
    val resumeStories = remember(ui.activeStory, history, library) {
        (listOfNotNull(ui.activeStory) + history + library)
            .asSequence()
            .filterNot { it.id == placeholderStory.id }
            .distinctBy { it.id }
            .take(6)
            .toList()
    }
    @Suppress("DEPRECATION")
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var clipboardLink by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        clipboardLink = clipboard.getText()?.text?.trim()?.takeIf { vm.isLinkQuery(it) }
    }

    val scrollBehavior = MiuixScrollBehavior()
    ReaderPageBackdrop { backdropModifier ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(
                    title = "Trang chủ",

                    scrollBehavior = scrollBehavior,

                    actions = {
                        IconButton(onClick = vm::openPaste) {
                            Icon(ReaderIcons.Link, "Thêm truyện từ liên kết")
                        }
                    },
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().then(backdropModifier).consumeWindowInsets(padding)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = 16.dp + LocalBottomBarInset.current,
                ),
            ) {
                clipboardLink?.let { link ->
                    item(key = "clipboard") {
                        Card(Modifier.padding(horizontal = ReaderPageGutter).fillMaxWidth()) {
                            BasicComponent(
                                title = "Liên kết trong bộ nhớ đệm",
                                startAction = { Icon(ReaderIcons.Link, null) },
                                endActions = {
                                    IconButton(onClick = { clipboardLink = null }) {
                                        Icon(ReaderIcons.Close1, "Bỏ qua")
                                    }
                                },
                                onClick = {
                                    clipboardLink = null
                                    vm.analyzeFromSearch(link)
                                },
                            )
                        }
                    }
                }

                if (resumeStories.isNotEmpty()) {
                    item(key = "resume") {
                        SmallTitle("Tiếp tục nghe", insideMargin = PaddingValues(horizontal = ReaderPageGutter, vertical = 8.dp))
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val coverWidth = (maxWidth * 0.68f).coerceAtMost(228.dp)
                            val pagerState = rememberPagerState { resumeStories.size }
                            HorizontalPager(
                                state = pagerState,
                                pageSize = PageSize.Fixed(coverWidth),
                                contentPadding = PaddingValues(horizontal = ReaderPageGutter),
                                pageSpacing = 10.dp,
                                key = { resumeStories[it].id },
                            ) { index ->
                                val story = resumeStories[index]
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(0.dp),
                                    onClick = { vm.openStoryDetail(story) },
                                ) {
                                    CoverArt(
                                        story,
                                        modifier = Modifier.fillMaxWidth().height(coverWidth * 0.86f),
                                        corner = 0.dp,
                                        sizeHintPx = 480,
                                    )
                                    BasicComponent(
                                        title = story.title,
                                        summary = "Chương ${story.currentChapter}",
                                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        endActions = {
                                            IconButton(onClick = { vm.openPlayer(story) }) {
                                                Icon(ReaderIcons.Play, "Nghe ${story.title}")
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item(key = "add_story") {
                        Card(Modifier.padding(horizontal = ReaderPageGutter).fillMaxWidth()) {
                            BasicComponent(
                                title = "Thêm truyện từ liên kết",
                                summary = "Dán đường dẫn để tải truyện và bắt đầu nghe",
                                startAction = { Icon(ReaderIcons.Link, null) },
                                onClick = vm::openPaste,
                            )
                        }
                    }
                }

                if (library.isNotEmpty()) {
                    item(key = "library") {
                        SmallTitle("Tủ sách", insideMargin = PaddingValues(horizontal = ReaderPageGutter, vertical = 8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ReaderPageGutter),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(library, key = { it.id }) { story ->
                                Card(
                                    modifier = Modifier.width(120.dp),
                                    insideMargin = PaddingValues(8.dp),
                                    onClick = { vm.openStoryDetail(story) },
                                ) {
                                    CoverArt(
                                        story,
                                        modifier = Modifier.fillMaxWidth().height(144.dp),
                                        showProgressBar = ui.showCoverProgress,
                                        sizeHintPx = 200,
                                    )
                                    Text(
                                        story.title,
                                        modifier = Modifier.padding(top = 6.dp),
                                        style = MiuixTheme.textStyles.body2,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        BasicComponent(
                            title = "Xem tất cả",
                            modifier = Modifier.padding(horizontal = ReaderPageGutter),
                            onClick = {
                                vm.setLibFilter("all")
                                vm.setTab(Tab.LIBRARY)
                            },
                        )
                    }
                }

                if (history.isNotEmpty()) {
                    item(key = "history") {
                        SmallTitle("Nghe gần đây", insideMargin = PaddingValues(horizontal = ReaderPageGutter, vertical = 8.dp))
                        Card(Modifier.padding(horizontal = ReaderPageGutter).fillMaxWidth()) {
                            history.take(3).forEachIndexed { index, story ->
                                if (index > 0) HorizontalDivider()
                                StoryRow(story, onOpen = { vm.openStoryDetail(story) }, onPlay = { vm.openPlayer(story) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryRow(story: Story, onOpen: () -> Unit, onPlay: () -> Unit) {
    BasicComponent(
        title = story.title,
        summary = "Chương ${story.currentChapter}",
        startAction = { CoverArt(story, modifier = Modifier.size(44.dp), corner = 8.dp, sizeHintPx = 128) },
        endActions = {
            IconButton(onClick = onPlay) { Icon(ReaderIcons.Play, "Nghe ${story.title}") }
        },
        onClick = onOpen,
    )
}

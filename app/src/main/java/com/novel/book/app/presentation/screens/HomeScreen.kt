package com.novel.book.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Story
import com.novel.book.app.model.Tab
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderDivider
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.openStoryDetail
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(vm: PlayerViewModel, ui: UiState) {
    val library = remember(ui.libraryItems, ui.activeStory) {
        ui.libraryItems.filterNot { it.id == placeholderStory.id }.distinctBy { it.id }.map { story ->
            ui.activeStory?.takeIf { it.id == story.id } ?: story
        }
    }
    val history = remember(ui.historyItems) { vm.historyStories().distinctBy { it.id } }
    val resumeStories = remember(ui.activeStory, history, library) {
        val savedProgress = library.filter { it.lastListenedAt > 0L || it.progress > 0f }
        (listOfNotNull(ui.activeStory) + history + savedProgress)
            .filterNot { it.id == placeholderStory.id }
            .distinctBy { it.id }
            .take(6)
    }
    @Suppress("DEPRECATION")
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var clipboardLink by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        clipboardLink = clipboard.getText()?.text?.trim()?.takeIf { vm.isLinkQuery(it) }
    }
    val openLibrary = {
        vm.setLibFilter("all")
        vm.setTab(Tab.LIBRARY)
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
                            Icon(ReaderIcons.Link, "Mở truyện từ liên kết")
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
                    bottom = 20.dp + LocalBottomBarInset.current,
                ),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                clipboardLink?.let { link ->
                    item(key = "clipboard") {
                        Card(Modifier.padding(horizontal = ReaderPageGutter).fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                            BasicComponent(
                                title = "Mở liên kết đã sao chép",
                                startAction = { Icon(ReaderIcons.Link, null, Modifier.padding(end = 8.dp)) },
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
                        HomeSection("Tiếp tục nghe") {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val width = (maxWidth - ReaderPageGutter * 2 - 32.dp).coerceIn(160.dp, 290.dp)
                                val pagerState = rememberPagerState { resumeStories.size }
                                HorizontalPager(
                                    state = pagerState,
                                    pageSize = PageSize.Fixed(width),
                                    contentPadding = PaddingValues(horizontal = ReaderPageGutter),
                                    pageSpacing = 12.dp,
                                    key = { resumeStories[it].id },
                                ) { index ->
                                    val story = resumeStories[index]
                                    HomeResumeCard(
                                        story = story,
                                        onOpen = { vm.openStoryDetail(story) },
                                        onPlay = { vm.openPlayer(story) },
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "library") {
                    HomeSection("Tủ sách", onOpen = openLibrary) {
                        if (library.isEmpty()) {
                            Card(Modifier.padding(horizontal = ReaderPageGutter).fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                ArrowPreference(
                                    title = "Thêm truyện từ liên kết",
                                    summary = "Dán liên kết truyện hoặc chương để bắt đầu nghe",
                                    startAction = { Icon(ReaderIcons.Link, null, Modifier.padding(end = 8.dp)) },
                                    onClick = vm::openPaste,
                                )
                            }
                        } else {
                            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter)) {
                                val columns = if (maxWidth >= 480.dp) 3 else 2
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    library.take(6).chunked(columns).forEach { stories ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            stories.forEach { story ->
                                                Card(
                                                    modifier = Modifier.weight(1f),
                                                    insideMargin = PaddingValues(0.dp),
                                                    onClick = { vm.openStoryDetail(story) },
                                                ) {
                                                    CoverArt(
                                                        story,
                                                        modifier = Modifier.fillMaxWidth().aspectRatio(0.82f),
                                                        corner = 0.dp,
                                                        showProgressBar = ui.showCoverProgress,
                                                        sizeHintPx = 384,
                                                    )
                                                    Text(
                                                        text = story.title,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                        style = MiuixTheme.textStyles.body2,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            repeat(columns - stories.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (history.isNotEmpty()) {
                    item(key = "history") {
                        HomeSection("Nghe gần đây") {
                            Card(
                                Modifier.padding(horizontal = ReaderPageGutter).fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                history.take(3).forEachIndexed { index, story ->
                                    if (index > 0) ReaderDivider()
                                    BasicComponent(
                                        title = story.title,
                                        summary = story.chapterTitle.ifBlank { "Chương ${story.currentChapter}" },
                                        startAction = {
                                            CoverArt(story, modifier = Modifier.padding(end = 10.dp).size(42.dp), sizeHintPx = 128)
                                        },
                                        endActions = {
                                            IconButton(onClick = { vm.openPlayer(story) }) {
                                                Icon(ReaderIcons.Play, "Nghe ${story.title}")
                                            }
                                        },
                                        onClick = { vm.openStoryDetail(story) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSection(
    title: String,
    onOpen: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, modifier = Modifier.weight(1f), style = MiuixTheme.textStyles.title4)
            if (onOpen != null) {
                IconButton(onClick = onOpen) {
                    Icon(ReaderIcons.ChevronForward, "Mở tủ sách")
                }
            }
        }
        content()
    }
}

@Composable
private fun HomeResumeCard(story: Story, onOpen: () -> Unit, onPlay: () -> Unit) {
    val gradient = remember {
        Brush.verticalGradient(0.44f to Color.Transparent, 1f to Color(0xF2111015))
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(0.dp),
        onClick = onOpen,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            CoverArt(story, modifier = Modifier.fillMaxSize(), corner = 0.dp, sizeHintPx = 640)
            Box(Modifier.matchParentSize().background(gradient))
            Row(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        story.title,
                        color = Color.White,
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        story.chapterTitle.ifBlank { "Chương ${story.currentChapter}" },
                        color = Color.White.copy(alpha = 0.82f),
                        style = MiuixTheme.textStyles.footnote1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onPlay) {
                    Icon(ReaderIcons.Play, "Nghe ${story.title}", tint = Color.White)
                }
            }
        }
    }
}

package com.novel.book.app.presentation.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Story
import com.novel.book.app.model.Tab
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.engine.UrlPolicy
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.RecommendationCard
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.ReaderPlayPauseButton
import com.novel.book.app.presentation.openExtensionsSettings
import com.novel.book.app.presentation.openSettingsRoute
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.openStoryDetailFromSearch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BadgedBox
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
        val savedProgress = library.filter { it.lastListenedAt > 0L || it.progress > 0f || (it.isComic && it.sentenceCount > 0) }
        (listOfNotNull(ui.activeStory) + history + savedProgress)
            .filterNot { it.id == placeholderStory.id }
            .distinctBy { it.id }
    }
    val resumeAudio = remember(resumeStories) { resumeStories.filterNot { it.isComic }.take(6) }
    val resumeComics = remember(resumeStories) { resumeStories.filter { it.isComic }.take(6) }
    val recentStories = remember(history, resumeAudio, resumeComics) {
        val resumeIds = (resumeAudio + resumeComics).map { it.id }.toSet()
        history.filterNot { it.id in resumeIds }.take(5)
    }
    @Suppress("DEPRECATION")
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var clipboardLink by remember { mutableStateOf<String?>(null) }
    var dismissedLink by remember { mutableStateOf<String?>(null) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused, ui.currentTab) {
        if (windowFocused && ui.currentTab == Tab.HOME) {
            val link = clipboard.getText()?.text?.trim()?.takeIf { UrlPolicy.isHttpOrHttpsAllowed(it) }
            clipboardLink = link?.takeUnless { it == dismissedLink }
            if (link != null && link != dismissedLink) dismissedLink = null
        }
    }
    LaunchedEffect(ui.currentTab) {
        if (ui.currentTab == Tab.HOME) vm.prepareWebSearchSources()
    }
    val recommendations = remember(ui.webSuggestions, ui.webSuggestionsSource, ui.selectedWebSearchSource) {
        ui.webSuggestions
            .takeIf { ui.webSuggestionsSource == ui.selectedWebSearchSource }
            .orEmpty()
            .distinctBy { it.url }
            .take(8)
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
                        ReaderGlassHeaderButton(onClick = {
                            val copiedLink = clipboardLink
                            if (copiedLink == null) {
                                vm.openPaste()
                            } else {
                                dismissedLink = copiedLink
                                clipboardLink = null
                                vm.analyzeFromSearch(copiedLink)
                            }
                        }) {
                            val hasCopiedLink = clipboardLink != null
                            BadgedBox(badge = { if (hasCopiedLink) Badge() }) {
                                Icon(
                                    ReaderIcons.Link,
                                    if (hasCopiedLink) "Mở liên kết đã sao chép" else "Mở truyện từ liên kết",
                                )
                            }
                        }
                        ReaderGlassHeaderButton(onClick = { vm.openSettingsRoute(SettingsRoute.ACCOUNT) }) {
                            Icon(ReaderIcons.Profile, "Quản lý tài khoản")
                        }
                    },
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().then(backdropModifier).consumeWindowInsets(padding)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = 16.dp + LocalBottomBarInset.current,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item(key = "recommendations") {
                    HomeSection("Đề xuất") {
                        when {
                            recommendations.isNotEmpty() -> BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val gutter = ReaderPageGutter
                                val coverWidth = ((maxWidth - gutter * 2 - 16.dp) / 2.7f).coerceIn(1.dp, 146.dp)
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = gutter),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(recommendations, key = { it.url }) { book ->
                                        RecommendationCard(
                                            title = book.title,
                                            url = book.url,
                                            coverUrl = book.coverUrl,
                                            width = coverWidth,
                                            onClick = { vm.openStoryDetailFromSearch(book) },
                                        )
                                    }
                                }
                            }
                            ui.webSuggestionsLoading -> Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(size = 20.dp)
                            }
                            else -> Card(
                                Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                if (ui.webSearchSources.isEmpty()) {
                                    ArrowPreference(
                                        title = "Khám phá nguồn truyện",
                                        summary = "Bật tiện ích để xem đề xuất",
                                        onClick = vm::openExtensionsSettings,
                                    )
                                } else {
                                    ArrowPreference(
                                        title = "Chưa có truyện đề xuất",
                                        summary = "Thử tải lại danh sách",
                                        onClick = vm::refreshSearchExplore,
                                    )
                                }
                            }
                        }
                    }
                }
                if (resumeAudio.isNotEmpty()) {
                    item(key = "resume") {
                        HomeSection("Tiếp tục nghe") {
                            HomeActivityList(
                                stories = resumeAudio,
                                ui = ui,
                                onOpen = { vm.openStoryDetail(it) },
                                onPlay = { story ->
                                    if (ui.activeStory?.id == story.id) vm.togglePlay() else vm.openPlayer(story)
                                },
                            )
                        }
                    }
                }

                if (resumeComics.isNotEmpty()) {
                    item(key = "resume_comics") {
                        HomeSection("Tiếp tục đọc truyện tranh") {
                            HomeActivityList(
                                stories = resumeComics,
                                ui = ui,
                                onOpen = { vm.openStoryDetail(it) },
                                onPlay = vm::openPlayer,
                            )
                        }
                    }
                }

                if (recentStories.isNotEmpty()) {
                    item(key = "history") {
                        HomeSection("Hoạt động gần đây") {
                            HomeActivityList(
                                stories = recentStories,
                                ui = ui,
                                onOpen = { vm.openStoryDetail(it) },
                                onPlay = { story ->
                                    if (!story.isComic && ui.activeStory?.id == story.id) vm.togglePlay() else vm.openPlayer(story)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            modifier = Modifier.padding(horizontal = ReaderPageGutter + 4.dp),
            style = MiuixTheme.textStyles.title4,
        )
        content()
    }
}

@Composable
internal fun RecentListeningSheet(vm: PlayerViewModel, ui: UiState) {
    val stories = remember(ui.historyItems) { vm.historyStories().distinctBy { it.id }.take(20) }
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
                        if (!story.isComic && ui.activeStory?.id == story.id) vm.togglePlay() else vm.openPlayer(story)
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
                    if (story.isComic) {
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

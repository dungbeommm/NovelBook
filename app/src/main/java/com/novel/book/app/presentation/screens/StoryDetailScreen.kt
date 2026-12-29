package com.novel.book.app.presentation.screens

import com.novel.book.app.presentation.components.ReaderChapterList
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novel.book.app.presentation.motion.readerTabSwipe
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.LocalReaderMessage
import com.novel.book.app.R
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.model.ChapterListenStatus
import com.novel.book.app.model.ChapterUiModel
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.presentation.ReaderHeaderPopup
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.comicChapterLabel
import com.novel.book.app.presentation.closeStoryDetail
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ComicChapterLanguagePicker
import com.novel.book.app.presentation.comicChapterLanguage
import com.novel.book.app.presentation.comicChapterMatchesQuery
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderGlassAction
import com.novel.book.app.presentation.components.ReaderGlassActionBar
import com.novel.book.app.presentation.components.rememberReaderActionBarCapture
import com.novel.book.app.presentation.components.ReaderPlayPauseIcon
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.RecommendationCard
import com.novel.book.app.presentation.components.readerCardMaterial
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.openStoryDetailFromExplore
import com.novel.book.app.presentation.playDetailChapter
import com.novel.book.app.presentation.playFromStoryDetail
import com.novel.book.app.presentation.refreshStoryDetail
import com.novel.book.app.presentation.setDetailChapterSearch
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import com.novel.book.app.presentation.toggleDetailChapterOrder
import com.novel.book.app.presentation.toggleLibraryFromDetail
import com.novel.book.app.presentation.useGlassCards
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.CardColors
import com.novel.book.app.presentation.components.WallpaperCard as Card
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import com.novel.book.app.presentation.components.ReaderButton as Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import com.novel.book.app.presentation.components.ReaderTextButton as TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassPopupItem

private enum class StoryDetailTab { INFO, CHAPTERS, SUGGESTS }

@Composable
fun StoryDetailScreen(
    vm: PlayerViewModel,
    ui: UiState,
) {
    val cs = MiuixTheme.colorScheme
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val showMessage = LocalReaderMessage.current
    val detail = ui.storyDetail
    val story = detail.story ?: return
    val coverCorner = rememberCoverCornerDp()
    val portraitListState = key(story.id) { rememberLazyListState() }
    val landscapeListState = key(story.id) { rememberLazyListState() }
    var titleClipped by remember(story.id, story.title) { mutableStateOf(false) }
    var authorClipped by remember(story.id, story.author) { mutableStateOf(false) }
    var selectedTab by rememberSaveable(story.id) { mutableStateOf(StoryDetailTab.CHAPTERS) }

    val smooth = LocalUiStyleConfig.current.smoothAnimations
    var showMenu by remember(story.id) { mutableStateOf(false) }

    val savedInLibrary = remember(ui.libraryItems, story.id, story.storyUrl) {
        ui.libraryItems.any { saved ->
            saved.id == story.id ||
                (!saved.storyUrl.isNullOrBlank() && saved.storyUrl == story.storyUrl)
        }
    }

    var selectedLanguage by rememberSaveable(story.id) { mutableStateOf<String?>(null) }
    val languages = remember(detail.chapters, story.isComic) {
        if (story.isComic) detail.chapters.mapNotNull { comicChapterLanguage(it.title) }.distinct().sorted()
        else emptyList()
    }
    val chapterLanguage = selectedLanguage?.takeIf { it in languages }
    val displayedChapters = remember(
        detail.chapters,
        chapterLanguage,
        detail.reverseChapters,
        detail.chapterSearchQuery,
    ) {
        val base = if (detail.reverseChapters) detail.chapters.asReversed() else detail.chapters
        val q = detail.chapterSearchQuery.trim().lowercase()
        base.filter { ch ->
            (chapterLanguage == null || comicChapterLanguage(ch.title) == chapterLanguage) &&
                (if (story.isComic) comicChapterMatchesQuery(ch.title, q)
                else q.isEmpty() || ch.title.lowercase().contains(q) ||
                    "chương ${ch.index}".contains(q) || ch.index.toString().contains(q))
        }
    }

    fun copyUrlToClipboard(url: String, label: String) {
        if (url.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, url))
        showMessage("Đã sao chép $label", false)
    }

    fun openInBrowser(url: String) {
        if (url.isBlank()) return
        context.startActivity(
            SourceBrowserActivity.createIntent(context, url, vm),
        )
    }

    val hasListeningProgress = story.lastListenedAt > 0L ||
        story.progress > 0f ||
        story.sentenceIndex > 0 ||
        (story.isComic && story.sentenceCount > 0) ||
        story.currentChapter > 1 ||
        !story.chapterUrl.isNullOrBlank()
    val isActiveStory = ui.activeStory?.let { vm.isSameStory(it, story) } == true
    val isComic = story.isComic || (isActiveStory && ui.activeStory?.isComic == true)
    val activeChapterNum = if (isActiveStory) ui.chapterNumber else story.currentChapter
    val playerHasChapter = ui.sentences.isNotEmpty() || ui.comicImages.isNotEmpty() || ui.isBuffering || ui.chapterLoadError != null
    val totalCount = maxOf(story.totalChapters, detail.chapters.size)
    val reading = isComic || (if (isActiveStory) ui.isTextReader else story.readText)
    val readLabel = if (hasListeningProgress) "Đọc tiếp" else "Đọc"
    val playLabel = when {
        isComic && isActiveStory && playerHasChapter -> "Mở trình đọc"
        isComic && hasListeningProgress -> "Đọc tiếp"
        isComic -> "Đọc từ đầu"
        hasListeningProgress -> "Nghe tiếp"
        else -> "Nghe"
    }
    val listeningFraction = when {
        totalCount > 0 && hasListeningProgress -> (activeChapterNum.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
        story.progress > 0f -> story.progress.coerceIn(0f, 1f)
        else -> 0f
    }
    val genreLabels = remember(detail.genres, story.tags) {
        detail.genres.map { it.title }.ifEmpty { story.tags }.filter { it.isNotBlank() }
    }
    val statusText = when {
        story.sourceType == StorySourceType.EPUB -> "EPUB"
        detail.ongoing -> "Đang ra"
        else -> "Hoàn thành"
    }
    val sourceChipText = when {
        story.sourceType == StorySourceType.EPUB -> "Ngoại tuyến"
        detail.sourceLabel.isNotBlank() -> detail.sourceLabel
        else -> story.source.orEmpty()
    }
    val storyMetadata = listOfNotNull(
        if (isComic) "Truyện tranh" else null,
        totalCount.takeIf { it > 0 }?.let { "$it chương" },
        statusText,
        sourceChipText.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    val availableTabs = remember(detail.suggestBooks.isNotEmpty()) {
        buildList {
            add(StoryDetailTab.INFO to "Giới thiệu")
            add(StoryDetailTab.CHAPTERS to "Mục lục")
            if (detail.suggestBooks.isNotEmpty()) {
                add(StoryDetailTab.SUGGESTS to "Đề cử")
            }
        }
    }
    val effectiveTab = if (selectedTab == StoryDetailTab.SUGGESTS && detail.suggestBooks.isEmpty()) {
        StoryDetailTab.CHAPTERS
    } else {
        selectedTab
    }

    val wide = useReaderWideLayout()
    val scrollBehavior = MiuixScrollBehavior()
    ReaderPageBackdrop { backdropModifier ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = wallpaperSurfaceColor(cs.surface),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(
                    title = "Chi tiết truyện",
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        ReaderGlassHeaderButton(onClick = {
                            haptics.back()
                            vm.closeStoryDetail()
                        }) {
                            Icon(ReaderIcons.Back, "Quay lại", tint = cs.onSurface)
                        }
                    },
                    actions = {
                        val menu = buildList {
                            if (story.sourceType == StorySourceType.ONLINE) {
                                add(ReaderMenuAction(
                                    if (detail.refreshingChapters) "Đang cập nhật chương…" else "Cập nhật chương mới",
                                    ReaderIcons.Refresh,
                                ) {
                                    if (!detail.refreshingChapters) {
                                        haptics.tick()
                                        vm.refreshStoryDetail()
                                    }
                                })
                                if (detail.storyUrl.isNotBlank()) {
                                    add(ReaderMenuAction("Mở trang nguồn", ReaderIcons.HtmlViewer) {
                                        openInBrowser(detail.storyUrl)
                                    })
                                }
                            }
                            val copyTarget = detail.readingChapterUrl.ifBlank { detail.storyUrl }
                            if (copyTarget.isNotBlank()) {
                                add(ReaderMenuAction("Sao chép liên kết", ReaderIcons.Link) {
                                    copyUrlToClipboard(copyTarget, "liên kết")
                                })
                            }
                        }
                        if (menu.isNotEmpty()) {
                            ReaderOverflowMenu(
                                description = "Tùy chọn truyện",
                                show = showMenu,
                                onShowChange = { showMenu = it },
                                actions = menu,
                            )
                        }
                    },
                )
            },
        ) { padding ->
            BoxWithConstraints(
                Modifier.fillMaxSize().then(backdropModifier)
                    .consumeWindowInsets(padding)
                    .imePadding()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .navigationBarsPadding(),
            ) {
                val twoPanes = maxWidth >= 540.dp && (wide || maxWidth > maxHeight)
                val storyHero: @Composable (Modifier) -> Unit = { modifier ->
                    Column(
                        modifier = modifier.fillMaxWidth()
                            .padding(end = if (twoPanes) 8.dp else 0.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            CoverArt(
                                story = story,
                                corner = coverCorner,
                                modifier = Modifier.width(76.dp).aspectRatio(0.70f),
                                showProgressBar = false,
                                sizeHintPx = 360,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = story.title.ifBlank { "Truyện" },
                                    style = MiuixTheme.textStyles.title3.copy(
                                        fontWeight = FontWeight.Bold,
                                        lineBreak = LineBreak.Heading,
                                    ),
                                    color = cs.onSurface,
                                    maxLines = if (twoPanes) 4 else 3,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { titleClipped = it.hasVisualOverflow },
                                )
                                if (story.author.isNotBlank()) {
                                    Text(
                                        text = story.author,
                                        style = MiuixTheme.textStyles.body2,
                                        color = cs.onSurfaceSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        onTextLayout = { authorClipped = it.hasVisualOverflow },
                                    )
                                }
                                Text(
                                    text = storyMetadata,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = cs.onSurfaceSecondary,
                                )
                            }
                        }
                        if (listeningFraction > 0f) {
                            Spacer(Modifier.height(6.dp))
                            val chapterLabel = if (isComic) {
                                val title = if (isActiveStory) ui.comicChapterLabel else story.chapterTitle
                                title.ifBlank { "Chương $activeChapterNum" }
                            } else "Chương $activeChapterNum"
                            val progressLabel = if (listeningFraction < 0.01f) "<1%" else "${(listeningFraction * 100).toInt()}%"
                            Row(
                                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${if (reading) "Đang đọc" else "Đang nghe"} · $chapterLabel",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = cs.onSurfaceSecondary,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = " · $progressLabel",
                                    maxLines = 1,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = cs.onSurfaceSecondary,
                                )
                            }
                        }
                        if (twoPanes) {
                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (!isComic) DetailAction(
                                    label = readLabel,
                                    icon = ReaderIcons.Book,
                                    modifier = Modifier.weight(1.4f),
                                    showIcon = false,
                                    emphasized = reading,
                                    onClick = { haptics.snap(); vm.playFromStoryDetail(readText = true) },
                                )
                                DetailAction(
                                    label = playLabel,
                                    icon = if (isComic) ReaderIcons.Book else ImageVector.vectorResource(R.drawable.melox_player_play),
                                    modifier = Modifier.weight(1.4f),
                                    showIcon = !twoPanes,
                                    emphasized = isComic || !reading,
                                    onClick = {
                                        haptics.snap()
                                        vm.playFromStoryDetail()
                                    },
                                )
                                DetailAction(
                                    label = if (savedInLibrary) "Đã lưu" else "Lưu",
                                    icon = if (savedInLibrary) ReaderIcons.Ok else ReaderIcons.AddBookmark,
                                    modifier = Modifier.weight(1f),
                                    showIcon = !twoPanes,
                                    onClick = {
                                        haptics.tap()
                                        vm.toggleLibraryFromDetail()
                                    },
                                )
                            }
                        }
                    }
                }
                val activeTabIndex = availableTabs.indexOfFirst { it.first == effectiveTab }.coerceAtLeast(0)
                val selectStoryTab: (Int) -> Unit = { index ->
                    val next = availableTabs[index].first
                    if (next != effectiveTab) {
                        if (twoPanes) {
                            landscapeListState.requestScrollToItem(0)
                        } else if (portraitListState.firstVisibleItemIndex > 0) {
                            portraitListState.requestScrollToItem(1)
                        }
                        selectedTab = next
                    }
                }
                val storyTabs: @Composable () -> Unit = {
                    ReaderFilterTabs(
                        tabs = availableTabs.map { (tab, label) ->
                            if (tab == StoryDetailTab.CHAPTERS && totalCount > 0) "$label ($totalCount)" else label
                        },
                        selectedTabIndex = activeTabIndex,
                        onTabSelected = selectStoryTab,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter)
                            .padding(top = 10.dp, bottom = 6.dp),
                    )
                }
                val sections: LazyListScope.() -> Unit = {
                    detail.errorMessage?.let { err ->
                        item(key = "detail_error", contentType = "detail_error") {
                            DetailCard(colors = CardDefaults.defaultColors(color = cs.errorContainer)) {
                                BasicComponent(
                                    title = "Không tải được thông tin truyện",
                                    summary = err,
                                    titleColor = BasicComponentDefaults.titleColor(cs.onErrorContainer),
                                    summaryColor = BasicComponentDefaults.summaryColor(cs.onErrorContainer),
                                    endActions = {
                                        TextButton(text = "Thử lại", onClick = vm::refreshStoryDetail)
                                    },
                                )
                            }
                        }
                    }

                    // Tab Content
                    when (effectiveTab) {
                        StoryDetailTab.INFO -> {
                            if (detail.loadingDetail && detail.description.isBlank()) {
                                item(key = "synopsis_loading", contentType = "synopsis_loading") {
                                    DetailLoadingRow("Đang tải thông tin truyện…")
                                }
                            } else {
                                item(key = "synopsis", contentType = "synopsis") {
                                    DetailSection("Tóm tắt nội dung") {
                                        if (detail.description.isBlank()) {
                                            Text(
                                                "Nguồn truyện chưa cung cấp mô tả chi tiết.",
                                                style = MiuixTheme.textStyles.body2,
                                                color = cs.onSurfaceVariantSummary,
                                            )
                                        } else {
                                            DetailExpandableText(
                                                text = detail.description,
                                                textStyle = MiuixTheme.textStyles.body1,
                                                collapsedLines = 5,
                                                smooth = smooth,
                                            )
                                        }
                                    }
                                }
                            }

                            if (genreLabels.isNotEmpty()) {
                                item(key = "genres", contentType = "genres") {
                                    DetailCard {
                                        BasicComponent(title = "Thể loại", summary = genreLabels.joinToString(" · "))
                                    }
                                }
                            }

                            if (detail.detailInfo.isNotBlank() || titleClipped || authorClipped) {
                                item(key = "extra_detail", contentType = "extra_detail") {
                                    val extraInfo = buildList {
                                        if (titleClipped) add("Tên truyện: ${story.title}")
                                        if (authorClipped) add("Tác giả: ${story.author}")
                                        if (detail.detailInfo.isNotBlank()) add(detail.detailInfo)
                                    }.joinToString("\n")
                                    DetailSection("Chi tiết") {
                                        DetailExpandableText(
                                            text = extraInfo,
                                            textStyle = MiuixTheme.textStyles.body2,
                                            collapsedLines = 6,
                                            smooth = smooth,
                                        )
                                    }
                                }
                            }

                            if (detail.storyUrl.isNotBlank() || detail.readingChapterUrl.isNotBlank()) {
                                item(key = "link_info", contentType = "link_info") {
                                    Column(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter)) {
                                        SmallTitle(
                                            "Liên kết",
                                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                        Card(Modifier.fillMaxWidth()) {
                                            if (detail.storyUrl.isNotBlank()) {
                                                DetailLinkRow(
                                                    label = "URL nguồn",
                                                    url = detail.storyUrl,
                                                    onCopy = { copyUrlToClipboard(detail.storyUrl, "URL nguồn") },
                                                    onOpen = if (detail.storyUrl.startsWith("http")) {
                                                        { openInBrowser(detail.storyUrl) }
                                                    } else null,
                                                )
                                            }
                                            if (detail.readingChapterUrl.isNotBlank()) {
                                                DetailLinkRow(
                                                    label = if (reading) "Liên kết chương đang đọc" else "Liên kết chương đang nghe",
                                                    url = detail.readingChapterUrl,
                                                    onCopy = { copyUrlToClipboard(detail.readingChapterUrl, "liên kết chương") },
                                                    onOpen = if (detail.readingChapterUrl.startsWith("http")) {
                                                        { openInBrowser(detail.readingChapterUrl) }
                                                    } else null,
                                                )
                                            }
                                            if (detail.mirrorUrls.isNotEmpty()) {
                                                BasicComponent(
                                                    title = "Nguồn dự phòng",
                                                    summary = "${detail.mirrorUrls.size} nguồn thay thế khi chương bị lỗi",
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        StoryDetailTab.CHAPTERS -> {
                            item(key = "toc_header", contentType = "toc_header") {
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(horizontal = ReaderPageGutter, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = when {
                                                detail.loadingChapters && detail.chapters.isEmpty() -> "Đang lấy danh sách chương…"
                                                detail.chapterSearchQuery.isNotBlank() || chapterLanguage != null -> "${displayedChapters.size} / ${detail.chapters.size} chương"
                                                else -> "${detail.chapters.size} chương"
                                            },
                                            style = MiuixTheme.textStyles.body2,
                                            color = cs.onSurfaceVariantSummary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        DetailChapterOrderPopup(
                                            reverse = detail.reverseChapters,
                                            onSelect = { reverse ->
                                                if (reverse != detail.reverseChapters) {
                                                    haptics.tick()
                                                    vm.toggleDetailChapterOrder()
                                                }
                                            },
                                        )
                                    }
                                    ComicChapterLanguagePicker(languages, chapterLanguage) { selectedLanguage = it }
                                    if (detail.chapters.size > 10 || detail.chapterSearchQuery.isNotEmpty()) {
                                        ReaderSearchField(
                                            query = detail.chapterSearchQuery,
                                            onQueryChange = vm::setDetailChapterSearch,
                                            label = "Tên hoặc số chương",
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }

                            if (detail.loadingChapters && detail.chapters.isEmpty()) {
                                item(key = "toc_loading", contentType = "toc_loading") {
                                    DetailLoadingRow("Đang tải mục lục từ nguồn…")
                                }
                            } else if (!detail.chaptersError.isNullOrBlank() && detail.chapters.isEmpty()) {
                                item(key = "toc_error", contentType = "toc_error") {
                                    DetailCard {
                                        BasicComponent(
                                            title = "Không tải được mục lục",
                                            summary = detail.chaptersError,
                                            endActions = {
                                                TextButton(text = "Thử lại", onClick = vm::refreshStoryDetail)
                                            },
                                        )
                                    }
                                }
                            } else if (displayedChapters.isEmpty()) {
                                item(key = "toc_empty", contentType = "toc_empty") {
                                    DetailCard {
                                        BasicComponent(
                                            title = if (detail.chapterSearchQuery.isBlank()) "Chưa có chương"
                                                else "Không tìm thấy chương phù hợp",
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = displayedChapters,
                                    key = { _, item -> detailChapterKey(item) },
                                    contentType = { _, _ -> "detail_chapter" },
                                ) { idx, item ->
                                    val startsGroup = idx == 0 || displayedChapters[idx - 1].section != item.section
                                    val endsGroup = idx == displayedChapters.lastIndex || displayedChapters[idx + 1].section != item.section
                                    Column {
                                        if (startsGroup) {
                                            Spacer(Modifier.height(8.dp))
                                            if (item.section.isNotBlank()) {
                                                SmallTitle(
                                                    text = item.section,
                                                    modifier = Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter),
                                                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                )
                                            }
                                        }
                                        val isActiveChapter = isActiveStory && item.index == ui.chapterNumber && playerHasChapter
                                        DetailChapterRow(
                                            chapter = item,
                                            reading = reading,
                                            playing = isActiveChapter && ui.isPlaying,
                                            buffering = isActiveChapter && ui.isBuffering,
                                            smooth = smooth,
                                            endsGroup = endsGroup,
                                            onClick = {
                                                haptics.tap()
                                                when {
                                                    isActiveChapter && !item.locked && reading -> vm.playFromStoryDetail(readText = !isComic)
                                                    isActiveChapter && !item.locked -> vm.togglePlay()
                                                    else -> vm.playDetailChapter(item)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        StoryDetailTab.SUGGESTS -> {
                            item(key = "suggests_tab", contentType = "suggests") {
                                val sourceUrlForExt = detail.storyUrl.ifBlank { story.storyUrl.orEmpty() }
                                val ext = remember(sourceUrlForExt, story.extensionId) {
                                    NovelBookExtensionStore.findForUrl(sourceUrlForExt, story.extensionId)
                                }
                                DetailCard(insideMargin = PaddingValues(vertical = 14.dp)) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        itemsIndexed(
                                            detail.suggestBooks,
                                            key = { index, it -> "$index:${it.link}" },
                                            contentType = { _, _ -> "suggest_book" },
                                        ) { _, book ->
                                            RecommendationCard(
                                                title = book.name,
                                                url = book.link,
                                                coverUrl = book.cover,
                                                onClick = { vm.openStoryDetailFromExplore(book, ext) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val scrollChapters = if (effectiveTab == StoryDetailTab.CHAPTERS) displayedChapters else emptyList()
                val refresh: (() -> Unit)? = if (story.sourceType == StorySourceType.ONLINE) vm::refreshStoryDetail else null
                val busy = detail.refreshingChapters || detail.loadingChapters || detail.loadingDetail
                if (twoPanes) {
                    val overviewWidth = (maxWidth * 0.38f).coerceIn(212.dp, 360.dp)
                    val headerInset = padding.calculateTopPadding()
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LazyColumn(
                            modifier = Modifier.width(overviewWidth).fillMaxHeight()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                start = ReaderPageGutter,
                                top = headerInset + 4.dp,
                                bottom = 16.dp,
                            ),
                        ) {
                            item(key = "story_overview") { storyHero(Modifier) }
                        }
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            ReaderChapterList(
                                chapters = scrollChapters,
                                refreshing = busy,
                                onRefresh = refresh,
                                state = landscapeListState,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                                    .readerTabSwipe(activeTabIndex, availableTabs.size, onSelect = selectStoryTab),
                                contentPadding = PaddingValues(top = headerInset + 4.dp, bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(if (effectiveTab == StoryDetailTab.CHAPTERS) 0.dp else 8.dp),
                                scrollBehavior = scrollBehavior,
                            ) {
                                item(key = "story_tabs", contentType = "story_tabs") { storyTabs() }
                                sections(this)
                            }
                        }
                    }
                } else {
                    // Record the scrolling content in a sibling layer, not the
                    // enclosing header capture, so Liquid Glass can sample it.
                    // Keep the final list item above the measured action bar.
                    val actionBarCapture = rememberReaderActionBarCapture()
                    var actionBarHeightPx by remember { mutableIntStateOf(0) }
                    val actionBarHeight = if (actionBarHeightPx > 0) {
                        with(LocalDensity.current) { actionBarHeightPx.toDp() }
                    } else 70.dp
                    Box(Modifier.fillMaxSize()) {
                        ReaderChapterList(
                            chapters = scrollChapters,
                            refreshing = busy,
                            onRefresh = refresh,
                            state = portraitListState,
                            // The whole list is captured beneath the header; reserve its
                            // measured height with lazy content padding, not viewport clipping.
                            modifier = Modifier.fillMaxSize()
                                .padding(bottom = if (actionBarCapture.backdrop == null) actionBarHeight else 0.dp)
                                .then(actionBarCapture.modifier)
                                .readerTabSwipe(activeTabIndex, availableTabs.size, onSelect = selectStoryTab),
                            contentPadding = PaddingValues(
                                top = padding.calculateTopPadding() + 4.dp,
                                bottom = 20.dp + if (actionBarCapture.backdrop != null) actionBarHeight else 0.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (effectiveTab == StoryDetailTab.CHAPTERS) 0.dp else 8.dp),
                            scrollBehavior = scrollBehavior,
                        ) {
                            item(key = "story_hero", contentType = "story_hero") {
                                storyHero(Modifier.padding(horizontal = ReaderPageGutter))
                            }
                            item(key = "story_tabs", contentType = "story_tabs") { storyTabs() }
                            sections(this)
                        }
                        ReaderGlassActionBar(
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .onSizeChanged { actionBarHeightPx = it.height },
                            explicitBackdrop = actionBarCapture.backdrop,
                            items = listOfNotNull(
                                if (!isComic) ReaderGlassAction(icon = ReaderIcons.Book, label = readLabel) else null,
                                ReaderGlassAction(
                                    icon = if (isComic) ReaderIcons.Book else ImageVector.vectorResource(R.drawable.melox_player_play),
                                    label = playLabel,
                                ),
                                ReaderGlassAction(
                                    icon = if (savedInLibrary) ReaderIcons.Ok else ReaderIcons.AddBookmark,
                                    label = if (savedInLibrary) "Đã lưu" else "Lưu",
                                ),
                            ),
                            onAction = { action ->
                                when {
                                    !isComic && action == 0 -> {
                                        haptics.snap()
                                        vm.playFromStoryDetail(readText = true)
                                    }
                                    action == (if (isComic) 0 else 1) -> {
                                        haptics.snap()
                                        vm.playFromStoryDetail()
                                    }
                                    else -> {
                                        haptics.tap()
                                        vm.toggleLibraryFromDetail()
                                    }
                                }
                            },
                            defaultWindowInsetsPadding = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailCard(
    insideMargin: PaddingValues = PaddingValues(0.dp),
    colors: CardColors = CardDefaults.defaultColors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter),
        insideMargin = insideMargin,
        colors = colors,
        content = content,
    )
}

@Composable
private fun DetailSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter)) {
        SmallTitle(title, insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(16.dp),
            content = content,
        )
    }
}

@Composable
private fun DetailExpandableText(
    text: String,
    textStyle: TextStyle,
    collapsedLines: Int,
    smooth: Boolean,
) {
    val cs = MiuixTheme.colorScheme
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var canExpand by remember(text) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = text,
            style = textStyle,
            color = cs.onSurfaceVariantSummary,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { canExpand = it.hasVisualOverflow || it.lineCount > collapsedLines },
            modifier = Modifier.fillMaxWidth(),
        )
        if (canExpand || expanded) {
            DetailAction(
                label = if (expanded) "Thu gọn" else "Xem thêm",
                icon = if (expanded) ReaderIcons.ExpandLess else ReaderIcons.ExpandMore1,
                onClick = { expanded = !expanded },
                minHeight = 44.dp,
            )
        }
    }
}

@Composable
private fun DetailLoadingRow(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(label, style = MiuixTheme.textStyles.body1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

@Composable
private fun DetailChapterOrderPopup(
    reverse: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ReaderHeaderPopup(
        show = expanded,
        onShowChange = { expanded = it },
        maxHeight = 180.dp,
        icon = {
            Icon(
                ReaderIcons.Sort1,
                "Sắp xếp chương: ${if (reverse) "Mới nhất" else "Cũ nhất"}",
                modifier = Modifier.size(20.dp),
            )
        },
    ) {
        listOf(false to "Cũ nhất", true to "Mới nhất").forEach { (choice, label) ->
            val chosen = choice == reverse
            val choose: () -> Unit = {
                expanded = false
                if (!chosen) onSelect(choice)
            }
            if (useMiuixGlass()) {
                GlassPopupItem(text = label, selected = chosen, onClick = choose)
            } else {
                BasicComponent(
                    title = label,
                    modifier = Modifier.semantics { selected = chosen },
                    endActions = {
                        if (chosen) {
                            Icon(ReaderIcons.Ok, "Đã chọn", modifier = Modifier.size(18.dp))
                        }
                    },
                    onClick = choose,
                )
            }
        }
    }
}

@Composable
internal fun DetailAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    showIcon: Boolean = true,
    minHeight: Dp = 48.dp,
) {
    Button(
        modifier = modifier,
        onClick = onClick,
        minHeight = minHeight,
        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
        colors = if (emphasized) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
    ) {
        if (showIcon) {
            Icon(icon, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun DetailLinkRow(
    label: String,
    url: String,
    onCopy: () -> Unit,
    onOpen: (() -> Unit)? = null,
) {
    BasicComponent(
        endActions = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy, modifier = Modifier.size(40.dp)) {
                    Icon(ReaderIcons.Copy, "Sao chép $label", modifier = Modifier.size(17.dp))
                }
                if (onOpen != null) {
                    IconButton(onClick = onOpen, modifier = Modifier.size(40.dp)) {
                        Icon(ReaderIcons.HtmlViewer, "Mở trình duyệt", modifier = Modifier.size(17.dp))
                    }
                }
            }
        },
    ) {
        Text(label, style = MiuixTheme.textStyles.headline1)
        Text(
            text = url,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun detailChapterKey(chapter: ChapterUiModel): String = "detail_ch_${chapter.index}_${chapter.url}"

@Composable
internal fun DetailChapterRow(
    chapter: ChapterUiModel,
    reading: Boolean,
    playing: Boolean,
    buffering: Boolean,
    smooth: Boolean,
    endsGroup: Boolean,
    video: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val status = when {
        video && chapter.isCurrent -> "Đang xem"
        video && chapter.status == ChapterListenStatus.COMPLETED -> "Đã xem"
        video && chapter.status == ChapterListenStatus.IN_PROGRESS ->
            "Đã xem ${(chapter.progress * 100).toInt().coerceIn(1, 99)}%"
        chapter.isCurrent && reading -> "Đang đọc"
        chapter.isCurrent -> "Đang nghe"
        chapter.status == ChapterListenStatus.COMPLETED && reading -> "Đã đọc"
        chapter.status == ChapterListenStatus.COMPLETED -> "Đã nghe"
        chapter.status == ChapterListenStatus.IN_PROGRESS && chapter.progress > 0f ->
            "${if (reading) "Đọc" else "Nghe"} ${(chapter.progress * 100).toInt().coerceIn(1, 99)}%"
        else -> null
    }
    val rowBackground = if (chapter.isCurrent) {
        val material = if (useGlassCards()) Modifier.readerCardMaterial(cs.surfaceContainer, 12.dp) else Modifier
        material.background(cs.primary.copy(alpha = 0.06f))
    } else Modifier
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = if (video) 0.dp else ReaderPageGutter),
    ) {
        BasicComponent(
            modifier = rowBackground,
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            endActions = {
                if (chapter.locked) {
                    Icon(ReaderIcons.Lock, "Chương có khoá", modifier = Modifier.size(16.dp), tint = cs.onSurfaceVariantActions)
                } else if (reading) {
                    Icon(ReaderIcons.Book, null, modifier = Modifier.size(20.dp), tint = if (chapter.isCurrent) cs.primary else cs.onSurfaceVariantActions)
                } else if (chapter.isCurrent || playing || buffering) {
                    ReaderPlayPauseIcon(
                        playing = playing,
                        buffering = buffering,
                        smooth = smooth,
                        iconSize = 20.dp,
                        tint = if (chapter.isCurrent) cs.primary else cs.onSurfaceVariantActions,
                    )
                } else {
                    Icon(
                        painterResource(R.drawable.melox_player_play),
                        contentDescription = null,
                        tint = cs.onSurfaceVariantActions,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            role = Role.Button,
            onClickLabel = when {
                video -> "Phát ${chapter.title}"
                reading -> "Đọc ${chapter.title.ifBlank { "chương ${chapter.index}" }}"
                playing -> "Tạm dừng chương ${chapter.index}"
                else -> "Nghe chương ${chapter.index}"
            },
            onClick = onClick,
        ) {
            Text(
                text = chapter.title.ifBlank { "Chương ${chapter.index}" },
                style = MiuixTheme.textStyles.body1,
                fontWeight = if (chapter.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                color = if (chapter.isCurrent) cs.primary else cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (status != null) {
                Text(
                    text = status,
                    style = MiuixTheme.textStyles.footnote2,
                    color = cs.onSurfaceVariantSummary,
                )
            }
        }
        if (!endsGroup) SettingsGlassDivider(Modifier.padding(horizontal = 12.dp))
    }
}

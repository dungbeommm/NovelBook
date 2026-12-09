@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.novel.book.app.presentation.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.model.ChapterListenStatus
import com.novel.book.app.model.ChapterUiModel
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderGlassScene
import com.novel.book.app.presentation.ReaderOverflowMenu
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.closeStoryDetail
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderSearchField
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.RecommendationCard
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.openStoryDetailFromExplore
import com.novel.book.app.presentation.playDetailChapter
import com.novel.book.app.presentation.playFromStoryDetail
import com.novel.book.app.presentation.readerGlassPanel
import com.novel.book.app.presentation.refreshStoryDetail
import com.novel.book.app.presentation.setDetailChapterSearch
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import com.novel.book.app.presentation.toggleDetailChapterOrder
import com.novel.book.app.presentation.toggleLibraryFromDetail
import com.novel.book.app.presentation.useReaderWideLayout
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class StoryDetailTab { INFO, CHAPTERS, SUGGESTS }

@Composable
fun StoryDetailScreen(
    vm: PlayerViewModel,
    ui: UiState,
) {
    val cs = MiuixTheme.colorScheme
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val detail = ui.storyDetail
    val story = detail.story ?: return
    val coverCorner = rememberCoverCornerDp()
    val listState = rememberLazyListState()
    var titleClipped by remember(story.id, story.title) { mutableStateOf(false) }
    var authorClipped by remember(story.id, story.author) { mutableStateOf(false) }
    var selectedTab by remember(story.id) { mutableStateOf(StoryDetailTab.CHAPTERS) }

    val scrollBehavior = MiuixScrollBehavior()
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    var showMenu by remember(story.id) { mutableStateOf(false) }

    val savedInLibrary = remember(ui.libraryItems, story.id, story.storyUrl) {
        ui.libraryItems.any { saved ->
            saved.id == story.id ||
                (!saved.storyUrl.isNullOrBlank() && saved.storyUrl == story.storyUrl)
        }
    }

    val displayedChapters = remember(
        detail.chapters,
        detail.reverseChapters,
        detail.chapterSearchQuery,
    ) {
        val base = if (detail.reverseChapters) detail.chapters.asReversed() else detail.chapters
        val q = detail.chapterSearchQuery.trim().lowercase()
        if (q.isEmpty()) base
        else base.filter { ch ->
            ch.title.lowercase().contains(q) ||
                "chương ${ch.index}".contains(q) ||
                ch.index.toString().contains(q)
        }
    }

    fun copyUrlToClipboard(url: String, label: String) {
        if (url.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, url))
        Toast.makeText(context, "Đã sao chép $label", Toast.LENGTH_SHORT).show()
    }

    fun openInBrowser(url: String) {
        if (url.isBlank()) return
        context.startActivity(
            Intent(context, SourceBrowserActivity::class.java)
                .putExtra(SourceBrowserActivity.EXTRA_URL, url),
        )
    }

    val hasListeningProgress = story.lastListenedAt > 0L ||
        story.progress > 0f ||
        story.sentenceIndex > 0 ||
        story.currentChapter > 1 ||
        !story.chapterUrl.isNullOrBlank()
    val isActiveStory = ui.activeStory?.let { vm.isSameStory(it, story) } == true
    val activeChapterNum = if (isActiveStory) ui.chapterNumber else story.currentChapter
    val playerHasChapter = ui.sentences.isNotEmpty() || ui.isBuffering || ui.chapterLoadError != null
    val totalCount = maxOf(story.totalChapters, detail.chapters.size)
    val playLabel = when {
        isActiveStory && playerHasChapter -> "Mở trình phát"
        hasListeningProgress -> "Nghe tiếp"
        else -> "Nghe từ đầu"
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
    ReaderPageBackdrop { backdropModifier ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = cs.background,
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
            ReaderGlassScene(
                modifier = Modifier.fillMaxSize().then(backdropModifier),
                background = {
                    CoverArt(
                        story = story,
                        corner = 0.dp,
                        showProgressBar = false,
                        modifier = Modifier.fillMaxSize().blur(if (wide) 22.dp else 36.dp),
                        sizeHintPx = 192,
                    )
                },
            ) {
                val storyHero: @Composable (Modifier) -> Unit = { modifier ->
                    Column(
                        modifier = modifier.fillMaxWidth()
                            .readerGlassPanel(26.dp, tintOpacity = 0.84f)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(if (wide) 10.dp else 14.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CoverArt(
                                story = story,
                                corner = coverCorner.coerceAtLeast(14.dp),
                                modifier = Modifier.width(if (wide) 76.dp else 96.dp).height(if (wide) 108.dp else 136.dp),
                                showProgressBar = false,
                                sizeHintPx = 360,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = story.title.ifBlank { "Truyện" },
                                    style = (if (wide) MiuixTheme.textStyles.title4 else MiuixTheme.textStyles.title3).copy(
                                        fontWeight = FontWeight.Bold,
                                        lineBreak = LineBreak.Heading,
                                    ),
                                    color = cs.onSurface,
                                    maxLines = 3,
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
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (listeningFraction > 0f) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Đang nghe chương $activeChapterNum",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = cs.onSurfaceSecondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = if (listeningFraction < 0.01f) "<1%" else "${(listeningFraction * 100).toInt()}%",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = cs.onSurface,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { listeningFraction },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DetailAction(
                                label = playLabel,
                                icon = ReaderIcons.Play,
                                modifier = Modifier.weight(1.3f),
                                emphasized = true,
                                onClick = {
                                    haptics.snap()
                                    vm.playFromStoryDetail()
                                },
                            )
                            DetailAction(
                                label = if (savedInLibrary) "Đã lưu" else "Lưu",
                                icon = if (savedInLibrary) ReaderIcons.Ok else ReaderIcons.AddBookmark,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptics.tap()
                                    vm.toggleLibraryFromDetail()
                                },
                            )
                        }
                    }
                }
                val storyTabs: @Composable () -> Unit = {
                    ReaderFilterTabs(
                        tabs = availableTabs.map { (tab, label) ->
                            if (tab == StoryDetailTab.CHAPTERS && totalCount > 0) "$label ($totalCount)" else label
                        },
                        selectedTabIndex = availableTabs.indexOfFirst { it.first == effectiveTab }.coerceAtLeast(0),
                        onTabSelected = { selectedTab = availableTabs[it].first },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter, vertical = 4.dp),
                        glass = true,
                    )
                }
                val sections: LazyListScope.() -> Unit = {
                    detail.errorMessage?.let { err ->
                        item(key = "detail_error", contentType = "detail_error") {
                            Box(
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = ReaderPageGutter)
                                    .readerGlassPanel(16.dp, fill = cs.errorContainer, tintOpacity = 0.90f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = err,
                                        style = MiuixTheme.textStyles.body2,
                                        color = cs.onErrorContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        text = "Thử lại",
                                        onClick = { vm.refreshStoryDetail() },
                                    )
                                }
                            }
                        }
                    }

                    // Tab Content
                    when (effectiveTab) {
                        StoryDetailTab.INFO -> {
                            if (detail.description.isNotBlank()) {
                                item(key = "synopsis", contentType = "synopsis") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                            .readerGlassPanel(18.dp, tintOpacity = 0.88f)
                                            .padding(16.dp),
                                    ) {
                                        Text(
                                            text = "Tóm tắt nội dung",
                                            style = MiuixTheme.textStyles.title4,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        DetailExpandableText(
                                            text = detail.description,
                                            textStyle = MiuixTheme.textStyles.body1,
                                            collapsedLines = 5,
                                            smooth = smooth,
                                        )
                                    }
                                }
                            } else if (detail.loadingDetail) {
                                item(key = "synopsis_loading", contentType = "synopsis_loading") {
                                    DetailLoadingRow("Đang tải thông tin truyện…")
                                }
                            } else {
                                item(key = "synopsis_empty", contentType = "synopsis_empty") {
                                    Box(
                                        Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter)
                                            .readerGlassPanel(18.dp, tintOpacity = 0.88f),
                                    ) {
                                        Text(
                                            text = "Nguồn truyện chưa cung cấp mô tả chi tiết.",
                                            style = MiuixTheme.textStyles.body1,
                                            color = cs.onSurfaceVariantSummary,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }
                            }

                            if (genreLabels.isNotEmpty()) {
                                item(key = "genres", contentType = "genres") {
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        genreLabels.forEach { tag ->
                                            Text(
                                                text = tag,
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = cs.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.clip(CircleShape)
                                                    .background(cs.onSurface.copy(alpha = 0.08f))
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            if (detail.detailInfo.isNotBlank() || titleClipped || authorClipped) {
                                item(key = "extra_detail", contentType = "extra_detail") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                            .readerGlassPanel(18.dp, tintOpacity = 0.88f)
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "Chi tiết",
                                            style = MiuixTheme.textStyles.title4,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                        )
                                        val extraInfo = buildList {
                                            if (titleClipped) add("Tên truyện: ${story.title}")
                                            if (authorClipped) add("Tác giả: ${story.author}")
                                            if (detail.detailInfo.isNotBlank()) add(detail.detailInfo)
                                        }.joinToString("\n")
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
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                            .readerGlassPanel(18.dp, tintOpacity = 0.88f)
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(ReaderIcons.Info, null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Thông tin liên kết",
                                                style = MiuixTheme.textStyles.title4,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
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
                                                label = "Liên kết chương đang nghe",
                                                url = detail.readingChapterUrl,
                                                onCopy = { copyUrlToClipboard(detail.readingChapterUrl, "liên kết chương") },
                                                onOpen = if (detail.readingChapterUrl.startsWith("http")) {
                                                    { openInBrowser(detail.readingChapterUrl) }
                                                } else null,
                                            )
                                        }
                                        if (detail.mirrorUrls.isNotEmpty()) {
                                            Text(
                                                text = "Có thêm ${detail.mirrorUrls.size} nguồn dự phòng khi chương bị lỗi",
                                                style = MiuixTheme.textStyles.footnote2,
                                                color = cs.onSurfaceVariantSummary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        StoryDetailTab.CHAPTERS -> {
                            item(key = "toc_header", contentType = "toc_header") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(top = 10.dp, bottom = 6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = when {
                                                detail.loadingChapters && detail.chapters.isEmpty() -> "Đang lấy danh sách chương…"
                                                else -> "${displayedChapters.size} / ${detail.chapters.size} chương"
                                            },
                                            style = MiuixTheme.textStyles.body2,
                                            color = cs.onSurfaceVariantSummary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        DetailAction(
                                            label = if (detail.reverseChapters) "Mới nhất" else "Cũ nhất",
                                            icon = ReaderIcons.Sort1,
                                            onClick = {
                                                haptics.tick()
                                                vm.toggleDetailChapterOrder()
                                            },
                                            minHeight = 44.dp,
                                        )
                                    }

                                    if (detail.chapters.size > 10 || detail.chapterSearchQuery.isNotEmpty()) {
                                        Spacer(Modifier.height(10.dp))
                                        ReaderSearchField(
                                            query = detail.chapterSearchQuery,
                                            onQueryChange = vm::setDetailChapterSearch,
                                            label = "Tên hoặc số chương",
                                            modifier = Modifier.fillMaxWidth(),
                                            glass = true,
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
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp)
                                            .readerGlassPanel(18.dp, tintOpacity = 0.88f)
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = detail.chaptersError,
                                            style = MiuixTheme.textStyles.body2,
                                            color = cs.error,
                                        )
                                        DetailAction(
                                            label = "Thử tải lại mục lục",
                                            icon = ReaderIcons.Refresh,
                                            onClick = { vm.refreshStoryDetail() },
                                        )
                                    }
                                }
                            } else if (displayedChapters.isEmpty()) {
                                item(key = "toc_empty", contentType = "toc_empty") {
                                    Text(
                                        text = if (detail.chapterSearchQuery.isBlank()) "Chưa có chương"
                                            else "Không tìm thấy chương phù hợp",
                                        style = MiuixTheme.textStyles.body2,
                                        color = cs.onSurfaceSecondary,
                                        modifier = Modifier.padding(horizontal = ReaderPageGutter, vertical = 16.dp),
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = displayedChapters,
                                    key = { _, item -> "detail_ch_${item.index}_${item.url}" },
                                    contentType = { _, _ -> "detail_chapter" },
                                ) { idx, item ->
                                    val prevSection = displayedChapters.getOrNull(idx - 1)?.section.orEmpty()
                                    Column(
                                        Modifier.animateItem(
                                            fadeInSpec = Motion.effectsFloat(smooth),
                                            fadeOutSpec = Motion.effectsFastFloat(smooth),
                                            placementSpec = if (smooth) Motion.ListPlacementSpring else null,
                                        ),
                                    ) {
                                        if (item.section.isNotBlank() && item.section != prevSection) {
                                            Text(
                                                text = item.section,
                                                style = MiuixTheme.textStyles.subtitle,
                                                fontWeight = FontWeight.SemiBold,
                                                color = cs.primary,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                            )
                                        }
                                        DetailChapterRow(
                                            chapter = item,
                                            onClick = {
                                                haptics.tap()
                                                vm.playDetailChapter(item)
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
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp, bottom = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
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
                BoxWithConstraints(
                    Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding()
                        .then(if (wide) Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                        ) else Modifier),
                ) {
                    if (wide && maxWidth >= 540.dp) {
                        Row(
                            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding() + 8.dp),
                        ) {
                            Column(
                                Modifier.weight(0.42f).fillMaxHeight().navigationBarsPadding()
                                    .verticalScroll(rememberScrollState())
                                    .padding(start = ReaderPageGutter, end = 4.dp, bottom = 12.dp),
                            ) {
                                storyHero(Modifier)
                            }
                            Column(Modifier.weight(0.58f).fillMaxHeight()) {
                                storyTabs()
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    content = sections,
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            item(key = "story_hero", contentType = "story_hero") {
                                storyHero(Modifier.padding(horizontal = ReaderPageGutter))
                            }
                            item(key = "story_tabs", contentType = "story_tabs") { storyTabs() }
                            sections(this)
                            item(key = "bottom_nav_pad", contentType = "bottom_nav_pad") {
                                Spacer(Modifier.navigationBarsPadding().height(20.dp))
                            }
                        }
                    }
                }
            }
        }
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
            modifier = Modifier.fillMaxWidth().animateContentSize(Motion.spatialSize(smooth)),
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
private fun DetailAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    minHeight: Dp = 48.dp,
) {
    Button(
        modifier = modifier,
        cornerRadius = 15.dp,
        onClick = onClick,
        minHeight = minHeight,
        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
        colors = if (emphasized) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
    ) {
        Icon(icon, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DetailLinkRow(
    label: String,
    url: String,
    onCopy: () -> Unit,
    onOpen: (() -> Unit)? = null,
) {
    val cs = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cs.onSurface.copy(alpha = 0.06f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MiuixTheme.textStyles.footnote2, color = cs.primary)
            Text(
                text = url,
                style = MiuixTheme.textStyles.body2,
                color = cs.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(44.dp)) {
            Icon(ReaderIcons.Copy, "Sao chép $label", modifier = Modifier.size(17.dp))
        }
        if (onOpen != null) {
            IconButton(onClick = onOpen, modifier = Modifier.size(44.dp)) {
                Icon(ReaderIcons.HtmlViewer, "Mở trình duyệt", modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun DetailChapterRow(
    chapter: ChapterUiModel,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val titleColor = when {
        chapter.isCurrent -> cs.onSurface
        chapter.status == ChapterListenStatus.COMPLETED -> cs.onSurfaceVariantSummary
        else -> cs.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ReaderPageGutter)
            .clip(RoundedCornerShape(14.dp))
            .then(if (chapter.isCurrent) Modifier.background(cs.primary.copy(alpha = 0.13f)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${chapter.index}.",
            style = MiuixTheme.textStyles.subtitle,
            color = if (chapter.isCurrent) cs.primary else cs.onSurfaceVariantSummary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 42.dp).padding(end = 8.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = chapter.title.ifBlank { "Chương ${chapter.index}" },
                style = MiuixTheme.textStyles.body1,
                fontWeight = if (chapter.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            when {
                chapter.isCurrent -> Text(
                    text = "Đang nghe",
                    style = MiuixTheme.textStyles.footnote2,
                    color = cs.onSurfaceSecondary,
                )
                chapter.status == ChapterListenStatus.COMPLETED -> Text(
                    text = "Đã nghe",
                    style = MiuixTheme.textStyles.footnote2,
                    color = cs.onSurfaceVariantSummary,
                )
                chapter.status == ChapterListenStatus.IN_PROGRESS && chapter.progress > 0f -> Text(
                    text = "Nghe ${(chapter.progress * 100).toInt().coerceIn(1, 99)}%",
                    style = MiuixTheme.textStyles.footnote2,
                    color = cs.onSurfaceVariantSummary,
                )
            }
        }
        if (chapter.locked) {
            Icon(
                ReaderIcons.Lock,
                contentDescription = "Chương có khoá",
                tint = cs.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            ReaderIcons.Play,
            contentDescription = "Nghe chương",
            tint = if (chapter.isCurrent) cs.primary else cs.onSurfaceVariantSummary.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
        )
    }
}

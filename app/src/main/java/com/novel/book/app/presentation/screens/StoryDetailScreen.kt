@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.novel.book.app.presentation.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.extensions.NovelBookBookItem
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.model.ChapterListenStatus
import com.novel.book.app.model.ChapterUiModel
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.presentation.ReaderPageBackdrop
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.closeStoryDetail
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.CoverDefaults
import com.novel.book.app.presentation.components.ReaderFilterTabs
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.motion.BouncyOverscrollContainer
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.bouncyTitleHeader
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.openStoryDetailFromExplore
import com.novel.book.app.presentation.playDetailChapter
import com.novel.book.app.presentation.playFromStoryDetail
import com.novel.book.app.presentation.refreshStoryDetail
import com.novel.book.app.presentation.setDetailChapterSearch
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.nbAppBackground
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import com.novel.book.app.presentation.toggleDetailChapterOrder
import com.novel.book.app.presentation.toggleLibraryFromDetail
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class StoryDetailTab { INFO, CHAPTERS, SUGGESTS }

/**
 * Full-screen Cinematic Story Information / Detail page (Design 2 — Cinematic Immersive
 * with centered title, full-bleed blurred cover backdrop, 28dp rounded overlapping sheet,
 * 3 compact stat tiles, and clean underline tabs for Giới thiệu / Mục lục / Đề cử).
 */
@Composable
fun StoryDetailScreen(
    vm: PlayerViewModel,
    ui: UiState,
    topBarInset: Dp = 0.dp,
) {
    val cs = MiuixTheme.colorScheme
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val detail = ui.storyDetail
    val story = detail.story ?: return
    val coverCorner = rememberCoverCornerDp()
    val listState = rememberLazyListState()
    var descExpanded by remember(story.id) { mutableStateOf(false) }
    var selectedTab by remember(story.id) { mutableStateOf(StoryDetailTab.CHAPTERS) }

    val resolvedTopInset = maxOf(
        topBarInset,
        WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding(),
    )
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140
        }
    }
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val topBarBgAlphaState = animateFloatAsState(
        targetValue = if (isScrolled) 0.96f else 0f,
        animationSpec = Motion.effectsFloat(smooth),
        label = "detailTopBarBgAlpha",
    )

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
    val isCurrentlyPlayingThis = ui.activeStory?.id == story.id
    val activeChapterNum = if (isCurrentlyPlayingThis) ui.chapterNumber else story.currentChapter
    val totalCount = maxOf(story.totalChapters, detail.chapters.size)
    val playLabel = when {
        isCurrentlyPlayingThis && ui.sentences.isNotEmpty() -> "Mở trình phát"
        hasListeningProgress -> "Nghe tiếp"
        else -> "Nghe từ đầu"
    }
    val listeningFraction = when {
        totalCount > 0 && hasListeningProgress -> (activeChapterNum.toFloat() / totalCount.toFloat()).coerceIn(0.02f, 1f)
        story.progress > 0f -> story.progress.coerceIn(0.02f, 1f)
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
    val primaryGenreOrSource = genreLabels.firstOrNull()
        ?: sourceChipText.ifBlank { "Truyện chữ" }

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

    ReaderPageBackdrop { backdropModifier ->
        BouncyOverscrollContainer(
            modifier = Modifier
                .fillMaxSize()
                .nbAppBackground(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().then(backdropModifier),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                // 1. Cinematic Full-Bleed Blurred Hero + Centered Title + Rounded Sheet Cap
                item(key = "cinematic_hero", contentType = "cinematic_hero") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Background blurred cover
                        if (story.coverUrl.isNotBlank()) {
                            CoverArt(
                                story = story,
                                corner = 0.dp,
                                sizeHintPx = 96,
                                shape = RoundedCornerShape(0.dp),
                                modifier = Modifier
                                    .matchParentSize()
                                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(22.dp) else Modifier)
                                    .alpha(0.62f),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(cs.primaryContainer, cs.surfaceContainerHighest),
                                        ),
                                    ),
                            )
                        }
                        // Dark cinematic scrim for crisp white hero text in both Light & Dark modes
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.52f),
                                        0.55f to Color.Black.copy(alpha = 0.48f),
                                        1.0f to Color.Black.copy(alpha = 0.78f),
                                    ),
                                ),
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = resolvedTopInset + TopAppBarDefaults.SmallTopAppBarCenterHeight + 12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ReaderPageGutter)
                                    .bouncyTitleHeader(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Left crisp cover with subtle glass frame
                                CoverArt(
                                    story = story,
                                    corner = coverCorner.coerceAtLeast(16.dp),
                                    modifier = Modifier
                                        .width(106.dp)
                                        .height(150.dp)
                                        .border(
                                            width = 1.dp,
                                            color = Color.White.copy(alpha = 0.20f),
                                            shape = RoundedCornerShape(coverCorner.coerceAtLeast(16.dp)),
                                        ),
                                    showProgressBar = false,
                                    sizeHintPx = 420,
                                )

                                // Right metadata column vertically centered beside the cover
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    val heroPill = listOfNotNull(
                                        sourceChipText.takeIf { it.isNotBlank() },
                                        statusText,
                                    ).joinToString(" · ")
                                    if (heroPill.isNotBlank()) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.20f),
                                        ) {
                                            Text(
                                                text = heroPill,
                                                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }

                                    Text(
                                        text = story.title.ifBlank { "Truyện" },
                                        style = MiuixTheme.textStyles.title2.copy(
                                            fontSize = 19.sp,
                                            lineHeight = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineBreak = LineBreak.Heading,
                                        ),
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )

                                    if (story.author.isNotBlank()) {
                                        Text(
                                            text = story.author,
                                            style = MiuixTheme.textStyles.body1,
                                            color = Color.White.copy(alpha = 0.84f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    if (listeningFraction > 0f) {
                                        Spacer(Modifier.height(2.dp))
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = "Đang nghe Ch. $activeChapterNum",
                                                    style = MiuixTheme.textStyles.footnote2,
                                                    color = Color.White.copy(alpha = 0.86f),
                                                )
                                                Text(
                                                    text = "${(listeningFraction * 100).toInt().coerceIn(1, 100)}%",
                                                    style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                                    color = Color.White,
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.25f)),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(listeningFraction)
                                                        .height(5.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(22.dp))

                            // Elevated 28dp rounded sheet cap seamlessly merging into the body surface
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                                color = cs.surface,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    // Primary Action Bar
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Button(
                                            onClick = {
                                                haptics.snap()
                                                vm.playFromStoryDetail()
                                            },
                                            modifier = Modifier
                                                .weight(1.35f)
                                                .heightIn(min = 48.dp),
                                            insideMargin = PaddingValues(horizontal = 14.dp),
                                            colors = ButtonDefaults.buttonColorsPrimary(),
                                        ) {
                                            Icon(ReaderIcons.Play, null, Modifier.size(20.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = playLabel,
                                                style = MiuixTheme.textStyles.body2,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                haptics.tap()
                                                vm.toggleLibraryFromDetail()
                                            },
                                            modifier = Modifier
                                                .weight(0.95f)
                                                .heightIn(min = 48.dp),
                                            insideMargin = PaddingValues(horizontal = 12.dp),
                                        ) {
                                            Icon(
                                                if (savedInLibrary) ReaderIcons.Ok else ReaderIcons.AddBookmark,
                                                null,
                                                Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (savedInLibrary) "Đã lưu" else "Lưu",
                                                style = MiuixTheme.textStyles.body2,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }

                                    // 3 Compact Stat Tiles (Chapters, Status, Genre/Source)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        DetailStatTile(
                                            value = when {
                                                totalCount > 0 -> totalCount.toString()
                                                detail.loadingChapters -> "…"
                                                else -> "—"
                                            },
                                            label = "Chương",
                                            modifier = Modifier.weight(1f),
                                        )
                                        DetailStatTile(
                                            value = statusText,
                                            label = "Trạng thái",
                                            modifier = Modifier.weight(1f),
                                        )
                                        DetailStatTile(
                                            value = primaryGenreOrSource,
                                            label = if (genreLabels.isNotEmpty()) "Thể loại" else "Nguồn",
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    ReaderFilterTabs(
                                        tabs = availableTabs.map { (tab, label) ->
                                            if (tab == StoryDetailTab.CHAPTERS && totalCount > 0) "$label ($totalCount)" else label
                                        },
                                        selectedTabIndex = availableTabs.indexOfFirst { it.first == effectiveTab }.coerceAtLeast(0),
                                        onTabSelected = { selectedTab = availableTabs[it].first },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                // Loading / Error Banners
                if (detail.loadingDetail && detail.description.isBlank()) {
                    item(key = "detail_loading", contentType = "detail_loading") {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }
                detail.errorMessage?.let { err ->
                    item(key = "detail_error", contentType = "detail_error") {
                        Surface(
                            shape = nbCardShape(16.dp),
                            color = cs.errorContainer.copy(alpha = 0.85f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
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
                                        .nbCardSurface(shape = nbCardShape(18.dp))
                                        .padding(16.dp),
                                ) {
                                    Text(
                                        text = "Tóm tắt nội dung",
                                        style = MiuixTheme.textStyles.title4,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = detail.description,
                                        style = MiuixTheme.textStyles.body1,
                                        color = cs.onSurfaceVariantSummary,
                                        maxLines = if (descExpanded) Int.MAX_VALUE else 5,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.animateContentSize(Motion.spatialSize(smooth)),
                                    )
                                    if (detail.description.length > 160 || detail.description.count { it == '\n' } >= 3) {
                                        TextButton(
                                            text = if (descExpanded) "Thu gọn" else "Xem thêm",
                                            onClick = { descExpanded = !descExpanded },
                                            insideMargin = PaddingValues(0.dp),
                                        )
                                    }
                                }
                            }
                        } else if (!detail.loadingDetail) {
                            item(key = "synopsis_empty", contentType = "synopsis_empty") {
                                Surface(
                                    shape = nbCardShape(18.dp),
                                    color = cs.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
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
                                        Surface(
                                            shape = CircleShape,
                                            color = cs.surfaceContainerHigh,
                                            contentColor = cs.onSurfaceVariantSummary,
                                        ) {
                                            Text(
                                                text = tag,
                                                style = MiuixTheme.textStyles.footnote1,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (detail.detailInfo.isNotBlank()) {
                            item(key = "extra_detail", contentType = "extra_detail") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .nbCardSurface(shape = nbCardShape(18.dp))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Chi tiết",
                                        style = MiuixTheme.textStyles.title4,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                    )
                                    Text(
                                        text = detail.detailInfo,
                                        style = MiuixTheme.textStyles.body2,
                                        color = cs.onSurfaceVariantSummary,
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
                                        .nbCardSurface(shape = nbCardShape(18.dp))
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
                                    Surface(
                                        shape = CircleShape,
                                        color = cs.secondaryContainer,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                haptics.tick()
                                                vm.toggleDetailChapterOrder()
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                ReaderIcons.Sort1,
                                                contentDescription = null,
                                                tint = cs.onSecondaryContainer,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (detail.reverseChapters) "Mới nhất" else "Cũ nhất",
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = cs.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }

                                if (detail.chapters.size > 10 || detail.chapterSearchQuery.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    TextField(
                                        value = detail.chapterSearchQuery,
                                        onValueChange = vm::setDetailChapterSearch,
                                        leadingIcon = {
                                            Icon(ReaderIcons.Search, null, Modifier.padding(start = 14.dp, end = 8.dp).size(20.dp))
                                        },
                                        trailingIcon = {
                                            if (detail.chapterSearchQuery.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { vm.setDetailChapterSearch("") },
                                                    modifier = Modifier.padding(end = 4.dp),
                                                ) {
                                                    Icon(ReaderIcons.Close1, "Xoá tìm kiếm", Modifier.size(18.dp))
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        label = "Tìm theo tên hoặc số chương",
                                        cornerRadius = 28.dp,
                                        insideMargin = DpSize(12.dp, 10.dp),
                                        textStyle = MiuixTheme.textStyles.body1,
                                        useLabelAsPlaceholder = true,
                                    )
                                }
                            }
                        }

                        if (detail.loadingChapters && detail.chapters.isEmpty()) {
                            item(key = "toc_loading", contentType = "toc_loading") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 24.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Đang tải mục lục từ nguồn…", style = MiuixTheme.textStyles.body1, color = cs.onSurfaceVariantSummary)
                                }
                            }
                        } else if (!detail.chaptersError.isNullOrBlank() && detail.chapters.isEmpty()) {
                            item(key = "toc_error", contentType = "toc_error") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                        .nbCardSurface(shape = nbCardShape(18.dp))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = detail.chaptersError,
                                        style = MiuixTheme.textStyles.body2,
                                        color = cs.error,
                                    )
                                    Button(
                                        onClick = { vm.refreshStoryDetail() },
                                    ) {
                                        Icon(ReaderIcons.Refresh, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Thử tải lại mục lục")
                                    }
                                }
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
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = cs.dividerLine.copy(alpha = 0.25f),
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
                                        SuggestBookCard(
                                            item = book,
                                            onClick = { vm.openStoryDetailFromExplore(book, ext) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "bottom_nav_pad", contentType = "bottom_nav_pad") {
                    Spacer(Modifier.navigationBarsPadding().height(20.dp))
                }
            }

            // Pinned translucent top bar floating cleanly over the Cinematic hero
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .drawBehind {
                        val alpha = topBarBgAlphaState.value
                        if (alpha > 0.001f) {
                            drawRect(cs.surface.copy(alpha = alpha))
                        }
                    },
            ) {
                ReaderTopAppBar(
                    title = if (isScrolled) story.title.ifBlank { "Thông tin truyện" } else "",
                    expandable = false,
                    color = Color.Transparent,
                    navigationIcon = {
                        DetailRoundIconButton(
                            icon = ReaderIcons.Back,
                            contentDescription = "Quay lại",
                            overHero = !isScrolled,
                            onClick = {
                                haptics.back()
                                vm.closeStoryDetail()
                            },
                        )
                    },
                    actions = {
                        if (story.sourceType == StorySourceType.ONLINE) {
                            DetailRoundIconButton(
                                icon = ReaderIcons.Refresh,
                                contentDescription = "Cập nhật chương mới",
                                loading = detail.refreshingChapters,
                                overHero = !isScrolled,
                                onClick = {
                                    haptics.tick()
                                    vm.refreshStoryDetail()
                                },
                            )
                            if (detail.storyUrl.isNotBlank()) {
                                DetailRoundIconButton(
                                    icon = ReaderIcons.HtmlViewer,
                                    contentDescription = "Mở trang nguồn",
                                    overHero = !isScrolled,
                                    onClick = { openInBrowser(detail.storyUrl) },
                                )
                            }
                        }
                        val copyTarget = detail.readingChapterUrl.ifBlank { detail.storyUrl }
                        if (copyTarget.isNotBlank()) {
                            DetailRoundIconButton(
                                icon = ReaderIcons.Link,
                                contentDescription = "Sao chép liên kết",
                                overHero = !isScrolled,
                                onClick = { copyUrlToClipboard(copyTarget, "liên kết") },
                            )
                        }
                    },
                )
                AnimatedVisibility(
                    visible = isScrolled,
                    enter = fadeIn(Motion.effectsFloat(smooth)),
                    exit = fadeOut(Motion.effectsFastFloat(smooth)),
                ) {
                    HorizontalDivider(color = cs.dividerLine.copy(alpha = 0.25f))
                }
            }
        }
    }
}

@Composable
private fun DetailStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val cs = MiuixTheme.colorScheme
    Column(
        modifier = modifier
            .nbCardSurface(shape = RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 36.dp), contentAlignment = Alignment.Center) {
            Text(
                text = value,
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = cs.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailRoundIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    loading: Boolean = false,
    overHero: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val container = if (overHero) Color.Black.copy(alpha = 0.36f) else cs.surfaceContainerHigh.copy(alpha = 0.90f)
    val tint = if (overHero) Color.White else cs.onSurface
    IconButton(
        onClick = onClick,
        enabled = !loading,
        backgroundColor = container,
        minWidth = 40.dp,
        minHeight = 40.dp,
    ) {
        if (loading) {
            CircularProgressIndicator(
                size = 18.dp,
                strokeWidth = 2.dp,
                colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = tint),
            )
        } else {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
        }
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
            .clip(nbControlShape(12.dp))
            .background(cs.surfaceVariant)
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
private fun SuggestBookCard(
    item: NovelBookBookItem,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val coverCorner = rememberCoverCornerDp()
    Column(
        modifier = Modifier
            .width(104.dp)
            .noGrayClick(onClick = onClick),
    ) {
        CoverArt(
            colorHex = CoverDefaults.colorForKey(item.link),
            imageUrl = item.cover,
            modifier = Modifier
                .width(104.dp)
                .height(140.dp),
            corner = coverCorner.coerceAtMost(12.dp),
            label = item.name,
            sizeHintPx = 220,
            fallbackKey = item.link,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.name,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = cs.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailChapterRow(
    chapter: ChapterUiModel,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val titleColor = when {
        chapter.isCurrent -> cs.primary
        chapter.status == ChapterListenStatus.COMPLETED -> cs.onSurfaceVariantSummary
        else -> cs.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (chapter.isCurrent) Modifier.background(cs.primaryContainer.copy(alpha = 0.25f)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                    color = cs.primary,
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

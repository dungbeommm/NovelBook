@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.novel.book.app.presentation.screens
import androidx.compose.ui.draw.drawBehind

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.SourceBrowserActivity
import com.novel.book.app.engine.extensions.NovelBookBookItem
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.model.ChapterListenStatus
import com.novel.book.app.model.ChapterUiModel
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.closeStoryDetail
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.CoverDefaults
import com.novel.book.app.presentation.components.SourceBadge
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.openStoryDetailFromExplore
import com.novel.book.app.presentation.playDetailChapter
import com.novel.book.app.presentation.playFromStoryDetail
import com.novel.book.app.presentation.refreshStoryDetail
import com.novel.book.app.presentation.setDetailChapterSearch
import com.novel.book.app.presentation.theme.nbAppBackground
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import com.novel.book.app.presentation.toggleDetailChapterOrder
import com.novel.book.app.presentation.toggleLibraryFromDetail

/**
 * Full-screen NovelBook-style Story Information / Detail page shown when tapping any story.
 * Displays blurred backdrop cover, metadata, genres, collapsible synopsis, source & current
 * chapter links, suggested stories, and searchable/sortable chapter TOC.
 */
@Composable
fun StoryDetailScreen(
    vm: PlayerViewModel,
    ui: UiState,
    topBarInset: Dp = 0.dp,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val detail = ui.storyDetail
    val story = detail.story ?: return
    val coverCorner = rememberCoverCornerDp()
    val listState = rememberLazyListState()
    var descExpanded by remember(story.id) { mutableStateOf(false) }
    val resolvedTopInset = maxOf(
        topBarInset,
        WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding(),
    )
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 24
        }
    }
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val uiStyle = LocalUiStyleConfig.current.style
    val topBarBgAlphaState = animateFloatAsState(
        targetValue = if (isScrolled) 0.94f else 0f,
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
    val playLabel = when {
        isCurrentlyPlayingThis && ui.sentences.isNotEmpty() -> "Mở trình phát · Ch. ${ui.chapterNumber}"
        hasListeningProgress -> "Nghe tiếp · Ch. ${story.currentChapter}"
        else -> "Nghe từ đầu"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nbAppBackground(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            // 1. Blurred backdrop + Hero book info (NovelBook DetailScreen header)
            item(key = "hero_header", contentType = "hero_header") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (story.coverUrl.isNotBlank()) {
                        CoverArt(
                            story = story,
                            corner = 0.dp,
                            sizeHintPx = 72,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .matchParentSize()
                                .alpha(0.24f),
                        )
                    }
                    val heroScrim = remember(cs.surface) {
                        Brush.verticalGradient(
                            0f to cs.surface.copy(alpha = 0.55f),
                            0.7f to cs.surface.copy(alpha = 0.82f),
                            1f to cs.surface,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(heroScrim),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = resolvedTopInset + 64.dp,
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 10.dp,
                            ),
                    ) {
                        // Cover + Book metadata row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            CoverArt(
                                story = story,
                                corner = coverCorner,
                                modifier = Modifier
                                    .width(114.dp)
                                    .height(162.dp),
                                showProgressBar = true,
                                sizeHintPx = 420,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = story.title.ifBlank { "Truyện" },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (story.author.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Outlined.Person,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = story.author,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (story.sourceType == StorySourceType.EPUB) {
                                        DetailBadgeChip(
                                            label = "EPUB ngoại tuyến",
                                            containerColor = cs.secondaryContainer,
                                            contentColor = cs.onSecondaryContainer,
                                            icon = Icons.Outlined.MenuBook,
                                        )
                                    } else {
                                        DetailBadgeChip(
                                            label = if (detail.ongoing) "Đang ra" else "Hoàn thành",
                                            containerColor = if (detail.ongoing) cs.primaryContainer else cs.tertiaryContainer,
                                            contentColor = if (detail.ongoing) cs.onPrimaryContainer else cs.onTertiaryContainer,
                                        )
                                    }
                                    if (detail.sourceLabel.isNotBlank() && story.sourceType == StorySourceType.ONLINE) {
                                        Surface(
                                            shape = nbControlShape(12.dp),
                                            color = cs.surfaceContainerHigh,
                                            contentColor = cs.onSurfaceVariant,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                SourceBadge(domain = detail.storyUrl.ifBlank { detail.sourceLabel }, size = 15.dp)
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = detail.sourceLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                                val totalCount = maxOf(story.totalChapters, detail.chapters.size)
                                val statusLine = when {
                                    isCurrentlyPlayingThis ->
                                        "Đang nghe chương ${ui.chapterNumber}" + if (totalCount > 0) " / $totalCount" else ""
                                    story.lastListenedAt > 0L || story.progress > 0f ->
                                        "Đã nghe đến chương ${story.currentChapter}" + if (totalCount > 0) " / $totalCount" else ""
                                    totalCount > 0 -> "$totalCount chương"
                                    detail.loadingChapters -> "Đang tải mục lục…"
                                    else -> "Sẵn sàng nghe"
                                }
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = cs.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Primary action bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    haptics.snap()
                                    vm.playFromStoryDetail()
                                },
                                shape = nbControlShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Filled.PlayArrow, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = playLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    haptics.tap()
                                    vm.toggleLibraryFromDetail()
                                },
                                shape = nbControlShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Icon(
                                    if (savedInLibrary) Icons.Filled.Check else Icons.Outlined.BookmarkAdd,
                                    null,
                                    Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (savedInLibrary) "Đã lưu tủ" else "Thêm vào tủ",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Genres / Tags
            val genreLabels = detail.genres.map { it.title }.ifEmpty { story.tags }.filter { it.isNotBlank() }
            if (genreLabels.isNotEmpty()) {
                item(key = "genres", contentType = "genres") {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        genreLabels.forEach { tag ->
                            Surface(
                                shape = CircleShape,
                                color = cs.surfaceContainerHigh,
                                contentColor = cs.onSurfaceVariant,
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 3. Loading / Error Banner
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
                        shape = nbCardShape(14.dp),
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
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { vm.refreshStoryDetail() }) {
                                Text("Thử lại")
                            }
                        }
                    }
                }
            }

            // 4. Extra detail info from detail.js (`detail` string)
            if (detail.detailInfo.isNotBlank()) {
                item(key = "extra_detail", contentType = "extra_detail") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .nbCardSurface(shape = nbCardShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Chi tiết",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        Text(
                            text = detail.detailInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }

            // 5. Synopsis ("Giới thiệu")
            if (detail.description.isNotBlank()) {
                item(key = "synopsis", contentType = "synopsis") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .nbCardSurface(shape = nbCardShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Text(
                            text = "Giới thiệu",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = detail.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            maxLines = if (descExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.animateContentSize(Motion.spatialSize(smooth)),
                        )
                        if (detail.description.length > 160 || detail.description.count { it == '\n' } >= 3) {
                            TextButton(
                                onClick = { descExpanded = !descExpanded },
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text(if (descExpanded) "Thu gọn" else "Xem thêm")
                            }
                        }
                    }
                }
            }

            // 6. NovelBook-style BookDetail URL & Chapter Link card (`URL nguồn` + `Liên kết chương`)
            if (detail.storyUrl.isNotBlank() || detail.readingChapterUrl.isNotBlank()) {
                item(key = "link_info", contentType = "link_info") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .nbCardSurface(shape = nbCardShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Info, null, tint = cs.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Thông tin liên kết",
                                style = MaterialTheme.typography.titleSmall,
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
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 7. Similar / Suggest stories from NovelBook detail.js
            if (detail.suggestBooks.isNotEmpty()) {
                item(key = "suggests", contentType = "suggests") {
                    val sourceUrlForExt = detail.storyUrl.ifBlank { story.storyUrl.orEmpty() }
                    val ext = remember(sourceUrlForExt, story.extensionId) {
                        NovelBookExtensionStore.findForUrl(sourceUrlForExt, story.extensionId)
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)) {
                        Text(
                            text = "Truyện tương tự",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(detail.suggestBooks, key = { index, it -> "$index:${it.link}" }, contentType = { _, _ -> "suggest_book" }) { _, book ->
                                SuggestBookCard(
                                    item = book,
                                    onClick = { vm.openStoryDetailFromExplore(book, ext) },
                                )
                            }
                        }
                    }
                }
            }

            // 8. Table of Contents header + filter + reverse sort
            item(key = "toc_header", contentType = "toc_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp, bottom = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Danh sách chương",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                            )
                            Text(
                                text = when {
                                    detail.loadingChapters && detail.chapters.isEmpty() -> "Đang lấy danh sách chương…"
                                    else -> "${displayedChapters.size} / ${detail.chapters.size} chương"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = nbControlShape(14.dp),
                            color = cs.secondaryContainer,
                            modifier = Modifier
                                .clip(nbControlShape(14.dp))
                                .clickable {
                                    haptics.tick()
                                    vm.toggleDetailChapterOrder()
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.SwapVert,
                                    contentDescription = null,
                                    tint = cs.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (detail.reverseChapters) "Mới nhất" else "Cũ nhất",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (detail.chapters.size > 10 || detail.chapterSearchQuery.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = detail.chapterSearchQuery,
                            onValueChange = vm::setDetailChapterSearch,
                            placeholder = { Text("Tìm theo tên hoặc số chương") },
                            leadingIcon = { Icon(Icons.Filled.Search, null, Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (detail.chapterSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { vm.setDetailChapterSearch("") }) {
                                        Icon(Icons.Filled.Close, "Xoá tìm kiếm", Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = nbControlShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (detail.loadingChapters && detail.chapters.isEmpty()) {
                item(key = "toc_loading", contentType = "toc_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Đang tải mục lục từ nguồn…", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                }
            } else if (!detail.chaptersError.isNullOrBlank() && detail.chapters.isEmpty()) {
                item(key = "toc_error", contentType = "toc_error") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .nbCardSurface(shape = nbCardShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = detail.chaptersError,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.error,
                        )
                        OutlinedButton(
                            onClick = { vm.refreshStoryDetail() },
                            shape = nbControlShape(14.dp),
                        ) {
                            Icon(Icons.Outlined.Refresh, null, Modifier.size(16.dp))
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
                            style = MaterialTheme.typography.labelLarge,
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
                        color = cs.outlineVariant.copy(alpha = 0.25f),
                    )
                    }
                }
            }

            item(key = "bottom_nav_pad", contentType = "bottom_nav_pad") {
                Spacer(Modifier.navigationBarsPadding().height(20.dp))
            }
        }

        // Pinned translucent top bar outside LazyColumn so status bar / cutout insets never collapse or overlap.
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
            Spacer(Modifier.height(resolvedTopInset))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailRoundIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    onClick = {
                        haptics.back()
                        vm.closeStoryDetail()
                    },
                )
                AnimatedContent(
                    targetState = isScrolled,
                    transitionSpec = {
                        Motion.tabFadeThroughTransform(smooth, uiStyle)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    label = "detailTopBarTitle",
                ) { scrolled ->
                    Text(
                        text = if (scrolled) story.title.ifBlank { "Thông tin truyện" } else "Thông tin truyện",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (story.sourceType == StorySourceType.ONLINE) {
                    DetailRoundIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "Cập nhật chương mới",
                        loading = detail.refreshingChapters,
                        onClick = {
                            haptics.tick()
                            vm.refreshStoryDetail()
                        },
                    )
                    Spacer(Modifier.width(6.dp))
                    if (detail.storyUrl.isNotBlank()) {
                        DetailRoundIconButton(
                            icon = Icons.Outlined.Public,
                            contentDescription = "Mở trang nguồn",
                            onClick = { openInBrowser(detail.storyUrl) },
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                }
                val copyTarget = detail.readingChapterUrl.ifBlank { detail.storyUrl }
                if (copyTarget.isNotBlank()) {
                    DetailRoundIconButton(
                        icon = Icons.Outlined.Link,
                        contentDescription = "Sao chép liên kết",
                        onClick = { copyUrlToClipboard(copyTarget, "liên kết") },
                    )
                }
            }
            if (isScrolled) {
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.25f))
            }
        }
    }
}

@Composable
private fun DetailRoundIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = cs.surfaceContainerHigh.copy(alpha = 0.88f),
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = !loading, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun DetailBadgeChip(
    label: String,
    containerColor: Color,
    contentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = nbControlShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(nbControlShape(12.dp))
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = cs.primary)
            Text(
                text = url,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Outlined.ContentCopy, "Sao chép $label", modifier = Modifier.size(17.dp))
        }
        if (onOpen != null) {
            IconButton(onClick = onOpen, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Outlined.Public, "Mở trình duyệt", modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun SuggestBookCard(
    item: NovelBookBookItem,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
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
            style = MaterialTheme.typography.bodySmall,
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
    val cs = MaterialTheme.colorScheme
    val titleColor = when {
        chapter.isCurrent -> cs.primary
        chapter.status == ChapterListenStatus.COMPLETED -> cs.onSurfaceVariant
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
            style = MaterialTheme.typography.labelLarge,
            color = if (chapter.isCurrent) cs.primary else cs.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 42.dp).padding(end = 8.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = chapter.title.ifBlank { "Chương ${chapter.index}" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (chapter.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            when {
                chapter.isCurrent -> Text(
                    text = "Đang nghe",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.primary,
                )
                chapter.status == ChapterListenStatus.COMPLETED -> Text(
                    text = "Đã nghe",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                chapter.status == ChapterListenStatus.IN_PROGRESS && chapter.progress > 0f -> Text(
                    text = "Nghe ${(chapter.progress * 100).toInt().coerceIn(1, 99)}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        if (chapter.locked) {
            Icon(
                Icons.Outlined.Lock,
                contentDescription = "Chương có khoá",
                tint = cs.tertiary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = "Nghe chương",
            tint = if (chapter.isCurrent) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
        )
    }
}

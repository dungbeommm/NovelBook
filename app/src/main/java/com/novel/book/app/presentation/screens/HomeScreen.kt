package com.novel.book.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.model.Story
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.model.Tab
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.components.AppLogo
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.SectionHeader
import androidx.compose.animation.AnimatedVisibility
import com.novel.book.app.presentation.motion.BouncyOverscrollContainer
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.bouncyTitleHeader
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    val library = remember(ui.historyItems, ui.libraryItems) { vm.allStories() }
    val history = remember(ui.historyItems, ui.libraryItems) { vm.historyStories() }
    val resumeStories = remember(ui.activeStory, history, library) {
        (listOfNotNull(ui.activeStory) + history + library.take(1))
            .filterNot { it.id == placeholderStory.id }
            .distinctBy { it.id }
            .take(5)
    }
    val recent = history.take(3)
    @Suppress("DEPRECATION")
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var clipboardLink by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        clipboardLink = clipboard.getText()?.text?.trim()?.takeIf { vm.isLinkQuery(it) }
    }

    BouncyOverscrollContainer(modifier = Modifier.fillMaxSize().background(cs.surface)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 14.dp,
                bottom = 24.dp + LocalBottomBarInset.current,
            ),
        ) {
            item(key = "home_header", contentType = "header") {
                HomeHeader(onSettings = { vm.setTab(Tab.SETTINGS) })
            }

            item(key = "clipboard_link", contentType = "action") {
                AnimatedVisibility(
                    visible = clipboardLink != null,
                    enter = Motion.expandFadeEnter(ui.smoothAnimations),
                    exit = Motion.shrinkFadeExit(ui.smoothAnimations),
                ) {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        ClipboardLinkCard(
                            onOpen = {
                                clipboardLink?.let(vm::analyzeFromSearch)
                                clipboardLink = null
                            },
                            onDismiss = { clipboardLink = null },
                        )
                    }
                }
            }

            if (resumeStories.isNotEmpty()) {
                item(key = "continue_listening", contentType = "hero") {
                    SectionHeader("Tiếp tục nghe")
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val coverWidth = (maxWidth * 0.68f).coerceAtMost(232.dp)
                        val state = rememberLazyListState()
                        LazyRow(
                            state = state,
                            flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(resumeStories, key = { it.id }, contentType = { "resume_cover" }) { story ->
                                ContinueListeningCover(
                                    story = story,
                                    width = coverWidth,
                                    onOpenDetail = { vm.openStoryDetail(story) },
                                    onPlay = { vm.openPlayer(story) },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "add_story", contentType = "action") {
                Spacer(Modifier.height(if (resumeStories.isNotEmpty() || clipboardLink != null) 12.dp else 24.dp))
                AddStoryCard(onClick = vm::openPaste)
            }

            if (library.isNotEmpty()) {
                item(key = "library_shelf", contentType = "shelf") {
                    SectionHeader("Tủ sách của bạn") {
                        TextButton(
                            text = "Xem tất cả",
                            onClick = {
                                vm.setLibFilter("all")
                                vm.setTab(Tab.LIBRARY)
                            },
                            minHeight = 36.dp,
                            minWidth = 0.dp,
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    val shelfState = rememberLazyListState()
                    LazyRow(
                        state = shelfState,
                        flingBehavior = rememberSnapFlingBehavior(shelfState, SnapPosition.Start),
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(end = 4.dp),
                    ) {
                        items(library, key = { it.id }, contentType = { "story" }) { story ->
                            val smooth = LocalUiStyleConfig.current.smoothAnimations
                            Box(
                                Modifier.animateItem(
                                    fadeInSpec = Motion.effectsFloat(smooth),
                                    fadeOutSpec = Motion.effectsFastFloat(smooth),
                                    placementSpec = if (smooth) Motion.ListPlacementSpring else null,
                                ),
                            ) {
                                ExploreCard(
                                    story = story,
                                    showProgressBar = ui.showCoverProgress,
                                    onClick = { vm.openStoryDetail(story) },
                                )
                            }
                        }
                    }
                }
            }

            if (recent.isNotEmpty()) {
                item(key = "trending_header", contentType = "header") {
                    SectionHeader("Được nghe gần đây")
                }
                item(key = "recent_listened", contentType = "recent") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        recent.forEachIndexed { index, story ->
                            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            RecentListenedCard(
                                story = story,
                                onClick = { vm.openStoryDetail(story) },
                                onPlayClick = { vm.openPlayer(story) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardLinkCard(onOpen: () -> Unit, onDismiss: () -> Unit) {
    val cs = MiuixTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Link, null, Modifier.size(20.dp), tint = cs.onSurfaceContainer)
            Spacer(Modifier.width(9.dp))
            Text(
                "Đã tìm thấy liên kết trong bộ nhớ",
                style = MiuixTheme.textStyles.button,
                color = cs.onSurfaceContainer,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(
                text = "Mở",
                onClick = onOpen,
                minWidth = 0.dp,
                minHeight = 40.dp,
                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, "Bỏ qua", tint = cs.onSurfaceContainer, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun HomeHeader(onSettings: () -> Unit) {
    val cs = MiuixTheme.colorScheme
    val logoShape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier.bouncyTitleHeader(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(logoShape)
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            AppLogo(
                modifier = Modifier.size(28.dp),
                tint = cs.onPrimaryContainer,
            )
        }
        Text(
            "Trang chủ",
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.headline1,
            textAlign = TextAlign.Center,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(
            onClick = onSettings,
            modifier = Modifier.size(48.dp),
            backgroundColor = cs.surfaceContainer,
            cornerRadius = 16.dp,
        ) {
            Icon(Icons.Outlined.Settings, "Cài đặt", tint = cs.onSurfaceContainer, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun AddStoryCard(onClick: () -> Unit) {
    val cs = MiuixTheme.colorScheme
    val contentColor = cs.onSurfaceContainer
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(18.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cs.primary.copy(alpha = 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Link,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Thêm truyện từ liên kết",
                    style = MiuixTheme.textStyles.headline1,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "Dán link, app tự tải chương và chuẩn bị giọng đọc.",
                    style = MiuixTheme.textStyles.body2,
                    color = contentColor.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun ContinueListeningCover(
    story: Story,
    width: Dp,
    onOpenDetail: () -> Unit,
    onPlay: () -> Unit,
) {
    val chapter = "Chương ${story.currentChapter}" +
        if (story.totalChapters > 0) "/${story.totalChapters}" else ""
    val coverShape = RoundedCornerShape(17.dp)
    Card(
        modifier = Modifier.width(width),
        cornerRadius = 17.dp,
        insideMargin = PaddingValues(0.dp),
        onClick = onOpenDetail,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(0.95f).clip(coverShape),
            contentAlignment = Alignment.BottomStart,
        ) {
            CoverArt(
                story = story,
                modifier = Modifier.matchParentSize(),
                shape = coverShape,
                sizeHintPx = 480,
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0.36f to Color.Transparent,
                        0.70f to Color.Black.copy(alpha = 0.66f),
                        1f to Color.Black.copy(alpha = 0.90f),
                    ),
                ),
            )
            Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, bottom = 12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            story.title,
                            style = MiuixTheme.textStyles.headline1,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            chapter,
                            style = MiuixTheme.textStyles.footnote2,
                            color = Color.White.copy(alpha = 0.83f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onPlay,
                        modifier = Modifier.size(44.dp),
                        backgroundColor = Color.White.copy(alpha = 0.22f),
                        cornerRadius = 22.dp,
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            "Nghe tiếp ${story.title}",
                            modifier = Modifier.size(23.dp),
                            tint = Color.White,
                        )
                    }
                }
                val progress = story.progress.coerceIn(0f, 1f)
                if (progress > 0f) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        progress = progress,
                        height = 2.dp,
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = Color.White.copy(alpha = 0.88f),
                            backgroundColor = Color.White.copy(alpha = 0.24f),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreCard(
    story: Story,
    showProgressBar: Boolean,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val coverCorner = rememberCoverCornerDp()
    Column(
        modifier = Modifier.width(106.dp).clip(RoundedCornerShape(12.dp)).noGrayClick(onClick = onClick),
    ) {
        CoverArt(
            story = story,
            corner = coverCorner.coerceAtMost(12.dp),
            modifier = Modifier.fillMaxWidth().aspectRatio(0.90f),
            showProgressBar = showProgressBar,
            sizeHintPx = 200,
        )
        Column(Modifier.padding(horizontal = 2.dp, vertical = 6.dp)) {
            Text(
                story.title,
                style = MiuixTheme.textStyles.body2,
                color = cs.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                recentMetaLabel(story),
                style = MiuixTheme.textStyles.footnote2,
                color = cs.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecentListenedCard(
    story: Story,
    onClick: () -> Unit,
    onPlayClick: () -> Unit = onClick,
) {
    val cs = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .noGrayClick(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            story = story,
            corner = 11.dp,
            modifier = Modifier.width(44.dp).height(56.dp),
            showProgressBar = false,
            sizeHintPx = 128,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                story.title,
                style = MiuixTheme.textStyles.headline2.copy(fontSize = 15.sp),
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                recentMetaLabel(story),
                style = MiuixTheme.textStyles.body2,
                color = cs.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        IconButton(
            onClick = onPlayClick,
            modifier = Modifier.size(44.dp),
            cornerRadius = 22.dp,
        ) {
            Icon(Icons.Filled.PlayArrow, "Phát", tint = cs.onSurfaceContainer, modifier = Modifier.size(18.dp))
        }
    }
}

private fun recentMetaLabel(story: Story): String {
    val sourceLabel = if (story.sourceType == StorySourceType.EPUB) {
        "EPUB"
    } else {
        story.source?.trim()?.removePrefix("www.")?.ifBlank { null } ?: "Web"
    }
    return if (story.totalChapters > 0) {
        "$sourceLabel · ${story.totalChapters} chương"
    } else {
        sourceLabel
    }
}

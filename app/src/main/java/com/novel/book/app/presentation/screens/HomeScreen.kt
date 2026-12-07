package com.novel.book.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Headphones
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.R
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
import androidx.compose.animation.animateContentSize
import com.novel.book.app.presentation.motion.BouncyOverscrollContainer
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.bouncyTitleHeader
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(vm: PlayerViewModel, ui: UiState) {
    val cs = MiuixTheme.colorScheme
    val continuation = remember(ui.historyItems, ui.activeStory, ui.libraryItems) {
        ui.activeStory?.takeIf { it.id != placeholderStory.id }
            ?: vm.historyStories().firstOrNull()
            ?: vm.allStories().firstOrNull()
            ?: placeholderStory
    }
    val explore = remember(ui.historyItems, ui.libraryItems) { vm.allStories() }
    val trending = remember(explore) { vm.trendingStories().take(3) }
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

            item(key = "add_story", contentType = "action") {
                Spacer(Modifier.height(if (clipboardLink == null) 24.dp else 12.dp))
                AddStoryCard(onClick = vm::openPaste)
            }

            item(key = "continue_listening", contentType = "hero") {
                SectionHeader("Tiếp tục nghe")
                ContinueListeningCard(
                    story = continuation,
                    onOpenDetail = {
                        if (continuation.id == placeholderStory.id) vm.openPaste()
                        else vm.openStoryDetail(continuation)
                    },
                    onClick = {
                        if (continuation.id == placeholderStory.id) vm.openPaste()
                        else vm.openPlayer(continuation)
                    },
                )
            }

            if (explore.isNotEmpty()) {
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
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(end = 4.dp),
                    ) {
                        items(explore, key = { it.id }, contentType = { "story" }) { story ->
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

            if (trending.isNotEmpty()) {
                item(key = "trending_header", contentType = "header") {
                    SectionHeader("Được nghe gần đây")
                }
                item(key = "recent_listened", contentType = "recent") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        trending.forEachIndexed { index, story ->
                            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            RecentListenedCard(
                                rank = index + 1,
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
        Spacer(Modifier.width(13.dp))
        Text(
            stringResource(R.string.app_name),
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.title2,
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
    val contentColor = cs.onPrimary
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(18.dp),
        colors = CardDefaults.defaultColors(color = cs.primary, contentColor = contentColor),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(contentColor.copy(alpha = 0.10f)),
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
private fun ContinueListeningCard(
    story: Story,
    onOpenDetail: () -> Unit = {},
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val isEmpty = story.id == placeholderStory.id
    val coverCorner = rememberCoverCornerDp().coerceAtMost(20.dp)
    val progress = if (isEmpty) 0f else story.progress.coerceIn(0f, 1f)

    val smoothAnim = LocalUiStyleConfig.current.smoothAnimations
    Card(
        modifier = Modifier.fillMaxWidth()
            .animateContentSize(animationSpec = Motion.spatialSize(smoothAnim)),
        insideMargin = PaddingValues(14.dp),
        onClick = if (isEmpty) onClick else onOpenDetail,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoverArt(
                story = story,
                corner = coverCorner,
                modifier = Modifier.width(96.dp).height(122.dp),
                showProgressBar = false,
                sizeHintPx = 256,
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Headphones,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = cs.primary,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isEmpty) "BẮT ĐẦU" else "ĐANG NGHE",
                        style = MiuixTheme.textStyles.footnote1.copy(letterSpacing = 0.8.sp),
                        color = cs.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    story.title,
                    style = MiuixTheme.textStyles.title4.copy(
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                    ),
                    color = cs.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (isEmpty) {
                        "Dán liên kết truyện đầu tiên"
                    } else {
                        "Chương ${story.currentChapter}${story.totalChapters.takeIf { it > 0 }?.let { "/$it" }.orEmpty()}"
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(14.dp))
                if (!isEmpty) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        progress = progress,
                        height = 5.dp,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onClick,
                    minWidth = 0.dp,
                    minHeight = 40.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp), tint = cs.onPrimary)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (isEmpty) "Thêm truyện" else "Nghe tiếp",
                        style = MiuixTheme.textStyles.button,
                        color = cs.onPrimary,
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
        modifier = Modifier
            .width(144.dp)
            .noGrayClick(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CoverArt(
            story = story,
            corner = coverCorner,
            modifier = Modifier.width(144.dp).height(184.dp),
            showProgressBar = showProgressBar,
            sizeHintPx = 320,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            story.title,
            style = MiuixTheme.textStyles.headline2,
            color = cs.onSurface,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RecentListenedCard(
    rank: Int,
    story: Story,
    onClick: () -> Unit,
    onPlayClick: () -> Unit = onClick,
) {
    val cs = MiuixTheme.colorScheme
    val isTop = rank == 1
    val badgeShape = RoundedCornerShape(10.dp)
    val playBg = if (isTop) cs.primary else cs.primaryContainer
    val playFg = if (isTop) cs.onPrimary else cs.onPrimaryContainer

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .noGrayClick(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 28.dp, minHeight = 28.dp)
                .clip(badgeShape)
                .background(if (isTop) cs.primaryContainer else cs.surfaceContainerHigh)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                rank.toString(),
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.Bold,
                color = if (isTop) cs.onPrimaryContainer else cs.onSurfaceVariantSummary,
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(Modifier.width(12.dp))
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
            backgroundColor = playBg,
            cornerRadius = 22.dp,
        ) {
            Icon(Icons.Filled.PlayArrow, "Phát", tint = playFg, modifier = Modifier.size(18.dp))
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

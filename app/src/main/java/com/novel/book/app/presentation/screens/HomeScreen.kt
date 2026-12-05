package com.novel.book.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.R
import com.novel.book.app.model.Story
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.model.Tab
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.LocalBottomBarInset
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.components.AppLogo
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.SectionHeader
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import com.novel.book.app.presentation.theme.rememberCoverCornerDp

@Composable
fun HomeScreen(vm: PlayerViewModel, ui: UiState) {
    val cs = MaterialTheme.colorScheme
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
                    Row(
                        modifier = Modifier
                            .nbPillButtonSurface(
                                containerColor = cs.primaryContainer,
                                shape = CircleShape,
                            )
                            .clip(CircleShape)
                            .noGrayClick {
                                vm.setLibFilter("all")
                                vm.setTab(Tab.LIBRARY)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Xem tất cả",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onPrimaryContainer,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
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
            itemsIndexed(
                items = trending,
                key = { _, story -> "trending_${story.id}" },
                contentType = { _, _ -> "trending_story" },
            ) { index, story ->
                val smooth = LocalUiStyleConfig.current.smoothAnimations
                Column(
                    Modifier.animateItem(
                        fadeInSpec = Motion.effectsFloat(smooth),
                        fadeOutSpec = Motion.effectsFastFloat(smooth),
                        placementSpec = if (smooth) Motion.ListPlacementSpring else null,
                    ),
                ) {
                    if (index > 0) {
                        Spacer(Modifier.height(8.dp))
                    }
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

@Composable
private fun ClipboardLinkCard(onOpen: () -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .nbCardSurface(shape = shape, containerColor = cs.secondaryContainer)
            .clip(shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Link, null, Modifier.size(20.dp), tint = cs.onSecondaryContainer)
        Spacer(Modifier.width(9.dp))
        Text(
            "Đã tìm thấy liên kết trong bộ nhớ",
            style = MaterialTheme.typography.labelLarge,
            color = cs.onSecondaryContainer,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = onOpen) {
            Text("Mở", color = cs.primary, fontWeight = FontWeight.SemiBold)
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Close, "Bỏ qua", tint = cs.onSecondaryContainer, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomeHeader(onSettings: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val isMornye = LocalUiStyleConfig.current.isMornye
    val logoShape = RoundedCornerShape(if (isMornye) 16.dp else 17.dp)
    val settingsShape = if (isMornye) CircleShape else RoundedCornerShape(16.dp)
    val greeting = remember {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Chào buổi sáng"
            in 12..17 -> "Chào buổi chiều"
            else -> "Chào buổi tối"
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.labelMedium,
                color = cs.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .nbPillButtonSurface(
                    containerColor = cs.secondaryContainer,
                    shape = settingsShape,
                )
                .clip(settingsShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "Cài đặt"
                }
                .noGrayClick(onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Settings,
                contentDescription = null,
                tint = cs.onSecondaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun AddStoryCard(onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val style = LocalUiStyleConfig.current.style
    val cardShape = RoundedCornerShape(28.dp)
    val contentColor = if (style == UiStyle.MINIMALIST) cs.onSurface else cs.onPrimaryContainer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .nbCardSurface(
                shape = cardShape,
                containerColor = cs.primaryContainer,
            )
            .clip(cardShape)
            .noGrayClick(onClick = onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "Dán link, app tự tải chương và chuẩn bị giọng đọc.",
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun ContinueListeningCard(
    story: Story,
    onOpenDetail: () -> Unit = {},
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isEmpty = story.id == placeholderStory.id
    val cardShape = RoundedCornerShape(28.dp)
    val coverCorner = rememberCoverCornerDp().coerceAtMost(20.dp)
    val progress = if (isEmpty) 0f else story.progress.coerceIn(0f, 1f)
    val pillShape = nbControlShape(50.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .nbCardSurface(
                shape = cardShape,
                containerColor = null,
            )
            .clip(cardShape)
            .noGrayClick(onClick = if (isEmpty) onClick else onOpenDetail)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    color = cs.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(
                story.title,
                style = MaterialTheme.typography.titleLarge.copy(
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
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(cs.surfaceVariant),
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress.coerceAtLeast(0.03f))
                            .clip(CircleShape)
                            .background(cs.primary),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .nbPillButtonSurface(
                        containerColor = cs.secondaryContainer,
                        shape = pillShape,
                    )
                    .clip(pillShape)
                    .noGrayClick(onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = cs.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (isEmpty) "Thêm truyện" else "Nghe tiếp",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSecondaryContainer,
                )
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
    val cs = MaterialTheme.colorScheme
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
            style = MaterialTheme.typography.titleSmall,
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
    val cs = MaterialTheme.colorScheme
    val isTop = rank == 1
    val cardShape = nbCardShape(20.dp)
    val badgeShape = RoundedCornerShape(10.dp)
    val playBg = if (isTop) cs.primary else cs.primaryContainer
    val playFg = if (isTop) cs.onPrimary else cs.onPrimaryContainer

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .nbCardSurface(shape = cardShape)
            .clip(cardShape)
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
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isTop) cs.onPrimaryContainer else cs.onSurfaceVariant,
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
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                recentMetaLabel(story),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .nbPillButtonSurface(
                    containerColor = playBg,
                    shape = CircleShape,
                )
                .clip(CircleShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "Phát"
                }
                .noGrayClick(onClick = onPlayClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = playFg,
                modifier = Modifier.size(18.dp),
            )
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

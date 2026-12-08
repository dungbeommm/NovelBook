package com.novel.book.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Story
import com.novel.book.app.model.Tab
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val ReaderPageGutter = 16.dp
internal val ReaderMiniPlayerCorner = 26.dp

internal val readerNavigationItems = listOf(
    Tab.HOME to NavigationItem("Trang chủ", ReaderIcons.HomeScreen),
    Tab.LIBRARY to NavigationItem("Thư viện", ReaderIcons.Book),
    Tab.SETTINGS to NavigationItem("Cài đặt", ReaderIcons.AppSettings),
)

@Composable
fun NbFloatingDock(
    vm: PlayerViewModel,
    ui: UiState,
    miniPlayerColor: Color = MiuixTheme.colorScheme.surfaceContainer,
    miniPlayerModifier: Modifier = Modifier,
    navigation: @Composable () -> Unit,
) {
    val story = ui.activeStory?.takeIf {
        it.id != placeholderStory.id && it.id != ui.hiddenMiniPlayerStoryId
    }
    val insets = WindowInsets.navigationBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
    Column(
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = ReaderPageGutter, end = ReaderPageGutter, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (story != null) {
                if (ui.taskbarStyle == TaskbarStyle.PILL_CD) {
                    IconButton(
                        onClick = { vm.openPlayer(story) },
                        modifier = Modifier.align(Alignment.End).padding(bottom = 8.dp)
                            .swipeUpToOpen { vm.openPlayer(story) },
                    ) {
                        Icon(ReaderIcons.Earphones, "Mở trình phát")
                    }
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).then(miniPlayerModifier),
                        cornerRadius = ReaderMiniPlayerCorner,
                        colors = CardDefaults.defaultColors(color = miniPlayerColor),
                    ) {
                        ReaderMiniPlayer(vm, ui, story)
                    }
                }
            }
            navigation()
        }
    }
}

@Composable
private fun ReaderMiniPlayer(vm: PlayerViewModel, ui: UiState, story: Story) {
    val colors = MiuixTheme.colorScheme
    val threshold = with(LocalDensity.current) { 42.dp.toPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val canGoBack = ui.playback.hasPrevious
    val canGoForward = ui.playback.hasNext
    var dragDistance by remember(story.id) { mutableFloatStateOf(0f) }

    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .swipeUpToOpen { vm.openPlayer(story) }
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f)
                .semantics {
                    customActions = buildList {
                        if (canGoBack) add(CustomAccessibilityAction("Chương trước") {
                            vm.prevChapter()
                            true
                        })
                        if (canGoForward) add(CustomAccessibilityAction("Chương sau") {
                            vm.nextChapter()
                            true
                        })
                    }
                }
                .clickable(onClickLabel = "Mở trình phát") { vm.openPlayer(story) }
                .draggable(
                    state = rememberDraggableState { dragDistance += it },
                    orientation = Orientation.Horizontal,
                    enabled = canGoBack || canGoForward,
                    onDragStarted = { dragDistance = 0f },
                    onDragStopped = {
                        val distance = if (rtl) -dragDistance else dragDistance
                        if (distance <= -threshold && canGoForward) vm.nextChapter()
                        if (distance >= threshold && canGoBack) vm.prevChapter()
                        dragDistance = 0f
                    },
                )
                .padding(vertical = 8.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(story, modifier = Modifier.size(36.dp), corner = 6.dp, sizeHintPx = 128)
            Column(Modifier.weight(1f)) {
                Text(
                    story.title,
                    style = MiuixTheme.textStyles.body1,
                    color = colors.onSurfaceContainer,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onSurfaceContainer.copy(alpha = 0.74f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = vm::togglePlay, minWidth = 44.dp, minHeight = 44.dp) {
            if (ui.isBuffering) {
                CircularProgressIndicator(size = 20.dp)
            } else {
                Icon(
                    if (ui.isPlaying) ReaderIcons.Pause else ReaderIcons.Play,
                    if (ui.isPlaying) "Tạm dừng" else "Phát",
                    modifier = Modifier.size(23.dp),
                    tint = colors.onSurfaceContainer,
                )
            }
        }
        IconButton(
            onClick = { vm.openSheet("chapters") },
            minWidth = 44.dp,
            minHeight = 44.dp,
        ) {
            Icon(ReaderIcons.Playlist, "Danh sách chương", modifier = Modifier.size(22.dp), tint = colors.onSurfaceContainer)
        }
    }
}

@Composable
private fun Modifier.swipeUpToOpen(onOpen: () -> Unit): Modifier {
    val threshold = with(LocalDensity.current) { 24.dp.toPx() }
    var distance by remember { mutableFloatStateOf(0f) }
    return draggable(
        state = rememberDraggableState { distance += it },
        orientation = Orientation.Vertical,
        onDragStarted = { distance = 0f },
        onDragStopped = {
            if (distance <= -threshold) onOpen()
            distance = 0f
        },
    )
}

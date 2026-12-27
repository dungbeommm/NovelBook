package com.novel.book.app.presentation.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.ChapterUiModel
import top.yukonga.miuix.kmp.basic.ScrollBarAdapter
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.basic.verticalScrollBar
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val FastScrollThreshold = 30

@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun ReaderChapterList(
    state: LazyListState,
    chapters: List<ChapterUiModel>,
    modifier: Modifier,
    contentPadding: PaddingValues,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    underlay: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val fastScroll = chapters.size >= FastScrollThreshold
    val base = rememberScrollBarAdapter(state)
    var dragging by remember(state) { mutableStateOf(false) }
    var pointerDown by remember(state) { mutableStateOf(false) }
    // Only the native scrollbar calls this adapter. A normal fling must not show the chapter label.
    val adapter = remember(base) {
        object : ScrollBarAdapter by base {
            override suspend fun scrollTo(scrollOffset: Double) {
                if (pointerDown) dragging = true
                base.scrollTo(scrollOffset)
            }
        }
    }
    val bar = if (fastScroll) {
        Modifier.pointerInput(state) {
            try {
                awaitPointerEventScope {
                    while (true) {
                        pointerDown = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                        if (!pointerDown) dragging = false
                    }
                }
            } finally {
                dragging = false
                pointerDown = false
            }
        }.verticalScrollBar(
            adapter = adapter,
            trackPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            ),
            endPadding = 6.dp,
        )
    } else Modifier
    // Keep short online lists draggable over the whole pane. Sheets still wrap their rows.
    val listSize = if (onRefresh != null) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
    Box(modifier) {
        ReaderPullToRefresh(
            enabled = onRefresh != null,
            busy = refreshing,
            onRefresh = { onRefresh?.invoke() },
            modifier = Modifier,
            headerInset = contentPadding.calculateTopPadding(),
        ) {
            val list: @Composable () -> Unit = {
                LazyColumn(
                    state = state,
                    modifier = listSize.then(bar),
                    contentPadding = contentPadding,
                    verticalArrangement = verticalArrangement,
                    content = content,
                )
            }
            if (underlay == null) {
                list()
            } else {
                // Measure the real LazyColumn first; the independent underlay shares
                // its exact viewport and the same pull-to-refresh displacement.
                Box {
                    Box(Modifier.matchParentSize()) { underlay() }
                    list()
                }
            }
        }
        AnimatedVisibility(
            visible = fastScroll && dragging,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 28.dp),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            ChapterScrollLabel(state, chapters)
        }
    }
}

@Composable
private fun ChapterScrollLabel(state: LazyListState, chapters: List<ChapterUiModel>) {
    if (chapters.isEmpty()) return
    // All non-chapter items precede the rows (hero, tabs and filter in portrait).
    val headers = (state.layoutInfo.totalItemsCount - chapters.size).coerceAtLeast(0)
    val position = if (state.canScrollForward) {
        (state.firstVisibleItemIndex - headers).coerceIn(chapters.indices)
    } else chapters.lastIndex
    val chapter = chapters[position]
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier.widthIn(max = 200.dp)
            .readerCardMaterial(colors.surfaceContainerHigh, 18.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = chapter.title.ifBlank { "Chương ${chapter.index}" },
            color = colors.onSurface,
            style = MiuixTheme.textStyles.body2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${position + 1} / ${chapters.size}",
            color = colors.onSurfaceVariantActions,
            style = MiuixTheme.textStyles.body2,
        )
    }
}

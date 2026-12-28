package com.novel.book.app.presentation.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.novel.book.app.presentation.TextChapter
import com.novel.book.app.presentation.TextReaderSettings
import com.novel.book.app.presentation.components.ReaderArrowPreference
import com.novel.book.app.presentation.components.WallpaperCard
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private class Paragraph(val start: Int, val layout: TextLayoutResult) {
    val height get() = layout.size.height
    fun lineAt(y: Int) = layout.getLineForVerticalPosition(y.toFloat())
    fun lineTop(line: Int) = layout.getLineTop(line).roundToInt()
    fun startAt(line: Int) = start + layout.getLineStart(line)
}

// Each slice shares its paragraph's layout. Never re-wrap a line after splitting a page.
private class Slice(val block: Paragraph, val first: Int, val last: Int, val y: Int)
private class Page(val start: Int, val slices: List<Slice>)
private class ReadingLayout(val blocks: List<Paragraph>, val pages: List<Page>)

private suspend fun measureChapter(
    text: String,
    measurer: TextMeasurer,
    style: TextStyle,
    width: Int,
    height: Int,
    gap: Int,
    paged: Boolean,
): ReadingLayout {
    val blocks = mutableListOf<Paragraph>()
    val pages = mutableListOf<Page>()
    var slices = mutableListOf<Slice>()
    var used = 0
    fun finishPage() {
        val first = slices.firstOrNull() ?: return
        pages += Page(first.block.startAt(first.first), slices)
        slices = mutableListOf()
        used = 0
    }
    var start = 0
    while (start < text.length) {
        currentCoroutineContext().ensureActive()
        while (start < text.length && text[start].isWhitespace()) start++
        if (start == text.length) break
        var end = start
        // Bound the height of a lazy item even when an EPUB has no paragraph breaks.
        val limit = minOf(text.length, start + 1600)
        while (end < limit && text[end] != '\r' && text[end] != '\n') end++
        if (end == limit && end < text.length && !text[end].isWhitespace()) {
            val space = (end downTo start + 1201).firstOrNull { text[it].isWhitespace() } ?: -1
            if (space > start + 1200) end = space
            else if (text[end].isLowSurrogate()) end--
        }
        val result = measurer.measure(
            AnnotatedString(text.substring(start, end).trimEnd()), style,
            constraints = Constraints.fixedWidth(width), skipCache = true,
        )
        val block = Paragraph(start, result)
        blocks += block
        start = end
        if (!paged) continue
        var line = 0
        while (line < result.lineCount) {
            val top = block.lineTop(line)
            if (used > 0 && used + result.getLineBottom(line) - top > height) finishPage()
            val first = line
            do {
                line++
            } while (line < result.lineCount && used + result.getLineBottom(line) - top <= height)
            slices += Slice(block, first, line - 1, used)
            used += result.getLineBottom(line - 1).roundToInt() - top + gap
            if (line < result.lineCount) finishPage()
        }
    }
    finishPage()
    return ReadingLayout(blocks, pages)
}

@Composable
internal fun TextReaderPages(
    chapter: TextChapter,
    settings: TextReaderSettings,
    ink: Color,
    readOffset: () -> Int,
    jump: Long,
    autoScroll: Boolean,
    autoScrollActive: Boolean,
    onPosition: (Int) -> Unit,
    onToggleControls: () -> Unit,
    onAutoPause: () -> Unit,
    onAutoTap: () -> Unit,
    onAutoStop: () -> Unit,
    onEnd: () -> Unit,
) {
    val density = LocalDensity.current
    val gap = with(density) { settings.spacing.dp.roundToPx() }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val style = TextStyle(
        fontFamily = when (settings.font) {
            3 -> MiuixTheme.textStyles.body1.fontFamily
            1 -> FontFamily.Serif
            2 -> FontFamily.Monospace
            else -> FontFamily.SansSerif
        },
        fontWeight = if (settings.bold) FontWeight.Bold else FontWeight.Normal,
        fontSize = settings.size.sp,
        lineHeight = (settings.size * settings.lineHeight / 100f).sp,
        textAlign = if (settings.justify) TextAlign.Justify else TextAlign.Start,
    )
    val tap by rememberUpdatedState(onToggleControls)
    val position by rememberUpdatedState(onPosition)
    val finish by rememberUpdatedState(onEnd)
    val stop by rememberUpdatedState(onAutoStop)
    val pause by rememberUpdatedState(onAutoPause)
    val autoTap by rememberUpdatedState(onAutoTap)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = settings.margin.dp, vertical = 10.dp),
    ) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (width <= 0 || height <= 0) return@BoxWithConstraints
        val paged = settings.paged
        var layout by remember(chapter, style, width, height, gap, paged, measurer) {
            mutableStateOf<ReadingLayout?>(null)
        }
        var error by remember(chapter, style, width, height) { mutableStateOf(false) }
        LaunchedEffect(chapter, style, width, height, gap, paged, measurer) {
            error = false
            try {
                layout = withContext(Dispatchers.Default) {
                    measureChapter(chapter.text, measurer, style, width, height, gap, paged)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                error = true
                stop()
            }
        }
        val content = layout
        if (content == null || content.blocks.isEmpty()) {
            TextReaderStatus(
                message = if (error) "Không thể dàn trang. Hãy thử giảm cỡ chữ." else "Đang dàn trang…",
                modifier = Modifier.align(Alignment.Center).pointerInput(Unit) { detectTapGestures { tap() } },
                loading = !error,
            )
            return@BoxWithConstraints
        }
        key(content, jump) {
            val offset = remember { readOffset() }
            if (paged) {
                val pages = content.pages
                val initial = remember { pages.indexOfLast { it.start <= offset }.coerceAtLeast(0) }
                val pager = rememberPagerState(initialPage = initial) { pages.size + 1 }
                val next = rememberUpdatedState(settings.autoNext)
                LaunchedEffect(pager) {
                    var previous = initial
                    snapshotFlow { pager.settledPage }.collect { page ->
                        if (previous == page) return@collect
                        previous = page
                        if (page < pages.size) position(pages[page].start)
                        else {
                            position(chapter.text.lastIndex)
                            if (next.value) finish()
                        }
                    }
                }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize().pointerInput(pager) {
                        detectTapGestures { at ->
                            val page = pager.currentPage
                            when {
                                at.x < size.width * 0.26f && page > 0 ->
                                    scope.launch { pager.animateScrollToPage(page - 1) }
                                at.x > size.width * 0.74f && page < pages.size ->
                                    scope.launch { pager.animateScrollToPage(page + 1) }
                                else -> tap()
                            }
                        }
                    },
                ) { index ->
                    val page = pages.getOrNull(index)
                    if (page == null) EndOfChapter(onEnd)
                    else {
                        val end = pages.getOrNull(index + 1)?.start ?: chapter.text.length
                        Canvas(Modifier.fillMaxSize().semantics {
                            text = AnnotatedString(chapter.text.substring(page.start, end))
                        }) {
                            for (slice in page.slices) {
                                val block = slice.block
                                val top = block.lineTop(slice.first)
                                val bottom = block.layout.getLineBottom(slice.last) - top + slice.y
                                clipRect(top = slice.y.toFloat(), bottom = bottom) {
                                    drawText(block.layout, color = ink, topLeft = Offset(0f, (slice.y - top).toFloat()))
                                }
                            }
                        }
                    }
                }
                Text("${pager.currentPage.coerceAtMost(pages.lastIndex) + 1} / ${pages.size}",
                    Modifier.align(Alignment.BottomEnd).offset(y = 19.dp),
                    color = ink.copy(alpha = .7f), style = MiuixTheme.textStyles.footnote1.copy(fontSize = 11.sp))
            } else {
                val blocks = content.blocks
                val state = remember {
                    val index = blocks.indexOfLast { it.start <= offset }.coerceAtLeast(0)
                    val block = blocks[index]
                    val local = (offset - block.start).coerceIn(0, block.layout.layoutInput.text.length)
                    LazyListState(index, block.lineTop(block.layout.getLineForOffset(local)))
                }
                val next by rememberUpdatedState(settings.autoNext)
                val automatic by rememberUpdatedState(autoScroll)
                // Reaching the bottom can leave a whole screen of unread text. Only an
                // intentional drag beyond the footer advances, never a high velocity fling.
                val boundary = remember(state, density) {
                    object : NestedScrollConnection {
                        private var distance = 0f
                        override suspend fun onPreFling(available: Velocity): Velocity {
                            distance = 0f
                            return Velocity.Zero
                        }
                        private val threshold = with(density) { 64.dp.toPx() }
                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            if (source != NestedScrollSource.UserInput || !next || automatic) return Offset.Zero
                            if (available.y >= 0f) distance = 0f else distance -= available.y
                            if (distance >= threshold) {
                                distance = 0f
                                position(chapter.text.lastIndex)
                                finish()
                            }
                            return Offset.Zero
                        }
                    }
                }
                LaunchedEffect(state) {
                    // Keep the exact saved word until a real scroll (also after font/size changes).
                    var moved = false
                    snapshotFlow {
                        val i = state.firstVisibleItemIndex
                        val block = blocks.getOrNull(i)
                        val first = block?.let { it.startAt(it.lineAt(state.firstVisibleItemScrollOffset)) }
                            ?: chapter.text.lastIndex
                        first to state.isScrollInProgress
                    }.distinctUntilChanged().collect { (first, scrolling) ->
                        if (scrolling || automatic) moved = true
                        if (moved) position(first)
                        if (!scrolling) moved = false
                    }
                }
                LaunchedEffect(autoScroll, state, settings.speed, lifecycle) {
                    if (!autoScroll) return@LaunchedEffect
                    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        val speed = with(density) { settings.speed.dp.toPx() }
                        // Keep one mutation for uninterrupted motion; a native touch may
                        // cancel MutatorMutex's mutation, not this lifecycle session.
                        while (isActive && automatic && state.canScrollForward) {
                            if (state.isScrollInProgress) {
                                withFrameNanos { }
                                continue
                            }
                            val mutation = launch {
                                state.scroll {
                                    var previous = withFrameNanos { it }
                                    while (automatic && state.canScrollForward) {
                                        val now = withFrameNanos { it }
                                        val delta = (now - previous).coerceIn(0L, 50_000_000L)
                                        previous = now
                                        scrollBy(speed * (delta / 1_000_000_000f))
                                    }
                                }
                            }
                            mutation.join()
                            if (automatic && state.canScrollForward) withFrameNanos { }
                        }
                        if (!automatic) return@repeatOnLifecycle
                        val dwell = if (state.canScrollBackward) 1200L else
                            (chapter.text.length * 70L).coerceIn(4000L, 90000L)
                        delay(dwell)
                        if (!state.canScrollForward && automatic) {
                            position(chapter.text.lastIndex)
                            if (next) finish() else stop()
                        }
                    }
                }
                LazyColumn(
                    state = state,
                    modifier = Modifier.fillMaxSize().nestedScroll(boundary)
                        .pointerInput(state) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val wasAutomatic = automatic
                                val info = state.layoutInfo
                                val footer = info.visibleItemsInfo.firstOrNull { it.key == "end" }
                                val footerHit = footer?.let {
                                    val top = it.offset - info.viewportStartOffset
                                    down.position.y >= top && down.position.y < top + it.size
                                } == true
                                // Native scrollable can consume this down while cancelling the
                                // active mutation. Keep the session but pause before it wins.
                                if (wasAutomatic) pause()
                                var moved = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                    if (event.changes.any { it.id != down.id && it.pressed }) break
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    val delta = change.position - down.position
                                    if (delta.getDistance() > viewConfiguration.touchSlop) moved = true
                                    if (!change.pressed) {
                                        // One tap owner: recover the running-auto tap even if
                                        // the scrollable consumed it, but leave footer clicks
                                        // and any deliberate drag to their native handlers.
                                        if (!moved && !footerHit && (wasAutomatic || !change.isConsumed) &&
                                            change.position.x in 0f..size.width.toFloat() &&
                                            change.position.y in 0f..size.height.toFloat()
                                        ) {
                                            if (wasAutomatic) autoTap() else tap()
                                        }
                                        break
                                    }
                                }
                            }
                        },
                    contentPadding = PaddingValues(bottom = if (autoScrollActive) with(density) { (height * .8f).toDp() } else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(settings.spacing.dp),
                ) {
                    items(blocks.size, key = { blocks[it].start }) { index ->
                        val block = blocks[index]
                        Canvas(Modifier.fillMaxWidth().height(with(density) { block.height.toDp() })
                            .semantics { text = block.layout.layoutInput.text }) {
                            drawText(block.layout, color = ink)
                        }
                    }
                    item(key = "end") { EndOfChapter { position(chapter.text.lastIndex); finish() } }
                }
            }
        }
    }
}

@Composable
private fun EndOfChapter(onEnd: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 84.dp), contentAlignment = Alignment.Center) {
        WallpaperCard(modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
            ReaderArrowPreference(title = "Chương sau", summary = "Đã đọc hết chương này", onClick = onEnd)
        }
    }
}

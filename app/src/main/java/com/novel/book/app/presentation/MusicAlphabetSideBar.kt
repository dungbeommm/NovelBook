// Adapted directly from Inefy-03/Melox AlphabetSideBar.kt @ d19d5a1 (GPL-3.0).
package com.novel.book.app.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.novel.book.app.presentation.motion.rememberHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBarState
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Melox CustomPageBackground.kt / TopAppBar.kt @ d19d5a1:
// The index's viewport is independent of the scrolling list's contentPadding.
// Measure the full expanded header using the native large-title collapse LIMIT
// and the measured TabRow/bottom content, never the animated heightOffset.
internal val LocalMusicPageAlphabetIndexPadding = compositionLocalOf<PaddingValues> { PaddingValues() }

internal fun expandedMusicIndexHeaderHeight(
    statusTopPx: Int,
    collapsedHeightPx: Int,
    largeTitleBottomPaddingPx: Int,
    bottomContentHeightPx: Int,
    heightOffsetLimit: Float,
): Int? {
    if (!heightOffsetLimit.isFinite() || heightOffsetLimit == -Float.MAX_VALUE || heightOffsetLimit > 0f) return null
    val expandedTitleHeight = (-heightOffsetLimit).roundToInt().coerceAtLeast(0)
    return statusTopPx + collapsedHeightPx + expandedTitleHeight + largeTitleBottomPaddingPx + bottomContentHeightPx
}

@Composable
internal fun MusicAlphabetIndexHeader(
    scrollBehavior: ScrollBehavior,
    indexTopBarHeight: MutableIntState,
    compactExpandedContent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val wide = useReaderWideLayout()
    if (wide && !compactExpandedContent) {
        // A non-expandable wide bar uses its own stationary scaffold padding,
        // matching Melox SmallTopAppBar.
        content()
        return
    }
    val topInsets = if (wide) WindowInsets.systemBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
        else WindowInsets.statusBars.union(WindowInsets.displayCutout)
    Box(Modifier.layout { measurable, constraints ->
        val bottom = measurable.measure(constraints)
        val expanded = expandedMusicIndexHeaderHeight(
            statusTopPx = topInsets.getTop(this),
            collapsedHeightPx = TopAppBarDefaults.CollapsedHeight.roundToPx(),
            largeTitleBottomPaddingPx = if (compactExpandedContent) {
                (TopAppBarDefaults.CollapsedHeight + 6.dp).roundToPx() - TopAppBarDefaults.CollapsedHeight.roundToPx()
            } else TopAppBarDefaults.LargeTitleBottomPadding.roundToPx(),
            bottomContentHeightPx = bottom.height,
            heightOffsetLimit = scrollBehavior.state.heightOffsetLimit,
        )
        if (expanded != null && indexTopBarHeight.intValue != expanded) {
            indexTopBarHeight.intValue = expanded
        }
        layout(bottom.width, bottom.height) { bottom.placeRelative(0, 0) }
    }) { content() }
}

@Composable
internal fun rememberMusicAlphabetIndexPadding(
    pagePadding: PaddingValues,
    indexTopBarHeight: MutableIntState?,
    indexBottomPadding: Dp,
): PaddingValues {
    val density = LocalDensity.current
    return remember(pagePadding, density, indexTopBarHeight, indexBottomPadding) {
        object : PaddingValues {
            override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
                if (layoutDirection == LayoutDirection.Rtl) pagePadding.calculateLeftPadding(layoutDirection) else 0.dp
            override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
                if (layoutDirection == LayoutDirection.Ltr) pagePadding.calculateRightPadding(layoutDirection) else 0.dp
            override fun calculateTopPadding(): Dp =
                indexTopBarHeight?.intValue?.takeIf { it > 0 }?.let { with(density) { it.toDp() } }
                    ?: pagePadding.calculateTopPadding()
            override fun calculateBottomPadding(): Dp = indexBottomPadding
        }
    }
}

internal val MusicAlphabetSideBarWidth = 20.dp

internal val MusicAlphabetSections =
    listOf("0") + ('A'..'Z').map(Char::toString) + listOf("#")

@Composable
internal fun MusicAlphabetSideBar(
    sectionIndexMap: Map<String, Int>,
    itemCount: Int,
    scrollStateKey: Any,
    isAtTarget: (Int) -> Boolean,
    canScrollBackward: () -> Boolean,
    scrollToItem: suspend (Int) -> Unit,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    sections: List<String> = MusicAlphabetSections,
) {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val scope = rememberCoroutineScope()
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    var selectedIndex by remember { mutableIntStateOf(-1) }
    var indicatorSection by remember { mutableStateOf<String?>(null) }
    var indicatorVisible by remember { mutableStateOf(false) }
    val currentItemCount by rememberUpdatedState(itemCount)
    val currentSectionIndexMap by rememberUpdatedState(sectionIndexMap)
    val currentIsAtTarget by rememberUpdatedState(isAtTarget)
    val currentCanScrollBackward by rememberUpdatedState(canScrollBackward)
    val currentScrollToItem by rememberUpdatedState(scrollToItem)
    val currentScrollBehavior by rememberUpdatedState(scrollBehavior)

    LaunchedEffect(sectionIndexMap, itemCount, scrollStateKey, sections) {
        scrollJob?.cancel()
        scrollJob = null
        selectedIndex = -1
        indicatorVisible = false
    }

    fun updateSelection(index: Int) {
        if (index !in sections.indices || index == selectedIndex) return
        val section = sections[index]
        selectedIndex = index
        indicatorSection = section
        indicatorVisible = true

        val maxIndex = currentItemCount - 1
        if (maxIndex < 0) return
        val targetIndex = findMusicAlphabetTargetIndex(section, currentSectionIndexMap, sections)
            .coerceIn(0, maxIndex)
        scrollJob?.cancel()
        scrollJob = scope.launch {
            try {
                val latestMaxIndex = currentItemCount - 1
                if (latestMaxIndex < 0) return@launch
                val destination = targetIndex.coerceAtMost(latestMaxIndex)
                val behavior = currentScrollBehavior
                syncMusicAlphabetJumpTopBar(behavior.state, behavior.isPinned, destination > 0)
                if (!currentIsAtTarget(destination)) {
                    currentScrollToItem(destination)
                }
                syncMusicAlphabetJumpTopBar(behavior.state, behavior.isPinned, currentCanScrollBackward())
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: IndexOutOfBoundsException) {
                // A sort can replace the lazy layout between validation and scrolling.
            } catch (_: IllegalArgumentException) {
                // Lazy layouts reject an index from a concurrently replaced item provider.
            }
        }
        haptics.tick()
    }

    val preferredCellHeight = 15.dp
    BoxWithConstraints(modifier = modifier.padding(contentPadding).fillMaxHeight()) {
        if (maxHeight <= 0.dp || sections.isEmpty()) return@BoxWithConstraints

        val slotCount = (maxHeight / preferredCellHeight).toInt()
        val ranges = remember(sections.size, slotCount) {
            musicAlphabetSectionRanges(sections.size, slotCount)
        }
        val currentRanges by rememberUpdatedState(ranges)
        val cellSize = with(density) {
            val availablePx = constraints.maxHeight / ranges.size
            minOf(preferredCellHeight.roundToPx(), availablePx).toDp()
        }
        if (cellSize <= 0.dp) return@BoxWithConstraints
        val barHeight = cellSize * ranges.size
        val textScale = cellSize / preferredCellHeight

        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlphabetIndicator(
                section = indicatorSection,
                visible = indicatorVisible,
            )
            Box(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier
                    .width(MusicAlphabetSideBarWidth)
                    .height(barHeight)
                    .pointerInput(sections, sectionIndexMap, scrollStateKey, barHeight, ranges) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            var dragged = false
                            updateSelection(musicAlphabetItemIndexAt(down.position.y, size.height, currentRanges))
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: break
                                    if (!change.pressed) break
                                    change.consume()
                                    if (
                                        !dragged &&
                                        (change.position - down.position).getDistance() >= touchSlop
                                    ) {
                                        dragged = true
                                    }
                                    if (dragged) {
                                        updateSelection(musicAlphabetItemIndexAt(change.position.y, size.height, currentRanges))
                                    }
                                }
                            } finally {
                                selectedIndex = -1
                                indicatorVisible = false
                            }
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                ranges.forEach { range ->
                    AlphabetCell(
                        section = sections[range.first].takeIf { range.first == range.last },
                        selected = selectedIndex in range,
                        size = cellSize,
                        textScale = textScale,
                    )
                }
            }
        }
    }
}

internal fun syncMusicAlphabetJumpTopBar(state: TopAppBarState, isPinned: Boolean, canScrollBackward: Boolean) {
    if (isPinned) return
    if (canScrollBackward) {
        val limit = state.heightOffsetLimit
        if (!limit.isFinite() || limit == -Float.MAX_VALUE) return
        state.heightOffset = limit
        state.contentOffset = limit
    } else {
        state.heightOffset = 0f
        state.contentOffset = 0f
    }
}

@Composable
private fun AlphabetIndicator(
    section: String?,
    visible: Boolean,
) {
    AnimatedVisibility(
        visible = visible && section != null,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .squircleBackground(
                    color = CardDefaults.defaultColors().color.copy(alpha = 0.8f),
                    cornerRadius = 25.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AlphabetText(
                text = section.orEmpty(),
                style = MiuixTheme.textStyles.title1.copy(fontWeight = FontWeight.Bold),
                color = MiuixTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun AlphabetCell(
    section: String?,
    selected: Boolean,
    size: Dp,
    textScale: Float,
) {
    val selectedColor = if (MiuixTheme.colorScheme.surface.luminance() > 0.5f) {
        Color.Black
    } else {
        Color.White
    }
    val cellColor = if (selected) {
        selectedColor
    } else {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    }

    Box(
        modifier = Modifier.width(MusicAlphabetSideBarWidth).height(size),
        contentAlignment = Alignment.Center,
    ) {
        AlphabetText(
            text = section ?: "·",
            style = MiuixTheme.textStyles.footnote2.let {
                it.copy(
                    fontSize = it.fontSize * textScale,
                    lineHeight = if (it.lineHeight.isSpecified) it.lineHeight * textScale else it.lineHeight,
                )
            },
            color = cellColor,
        )
    }
}

@Composable
private fun AlphabetText(text: String, style: TextStyle, color: Color) {
    val density = LocalDensity.current.density
    val fixedTextDensity = remember(density) { Density(density, fontScale = 1f) }
    CompositionLocalProvider(LocalDensity provides fixedTextDensity) {
        Text(text = text, style = style, color = color, textAlign = TextAlign.Center, maxLines = 1)
    }
}

// The first and last sections flank the letter range.
internal fun musicAlphabetSectionRanges(sectionCount: Int, slots: Int): List<IntRange> {
    if (slots >= sectionCount || sectionCount <= 5) {
        return (0 until sectionCount).map { it..it }
    }

    val lastLetter = sectionCount - 2
    val visibleLetters = ((slots - 1) / 2).coerceAtLeast(2)
    return buildList {
        add(0..0)
        var previous = 0
        for (index in 0 until visibleLetters) {
            val letter = 1 + (index * (lastLetter - 1f) / (visibleLetters - 1)).roundToInt()
            if (letter > previous + 1) add((previous + 1) until letter)
            add(letter..letter)
            previous = letter
        }
        add(sectionCount - 1..sectionCount - 1)
    }
}

internal fun musicAlphabetItemIndexAt(y: Float, height: Int, ranges: List<IntRange>): Int {
    if (height <= 0) return 0
    val position = (y / height * ranges.size).coerceIn(0f, ranges.size.toFloat())
    val slot = position.toInt().coerceAtMost(ranges.lastIndex)
    val range = ranges[slot]
    return (range.first + ((position - slot) * (range.last - range.first + 1)).toInt())
        .coerceAtMost(range.last)
}

internal fun findMusicAlphabetTargetIndex(
    section: String,
    sectionIndexMap: Map<String, Int>,
    sections: List<String> = MusicAlphabetSections,
): Int {
    if (sectionIndexMap.isEmpty()) return 0
    sectionIndexMap[section]?.let { return it }

    val requestedIndex = sections.indexOf(section)
    if (requestedIndex < 0) return 0

    sections
        .drop(requestedIndex + 1)
        .firstNotNullOfOrNull(sectionIndexMap::get)
        ?.let { return it }

    return sections
        .asReversed()
        .firstNotNullOfOrNull(sectionIndexMap::get)
        ?: 0
}


// Melox has a dedicated numeric section. Normalize Vietnamese accents consistently.
internal fun musicInitial(title: String): String {
    val letter = java.text.Normalizer.normalize(title.trimStart(), java.text.Normalizer.Form.NFD)
        .firstOrNull()?.uppercaseChar()
    return when {
        letter == 'Đ' -> "D"
        letter?.isDigit() == true -> "0"
        letter != null && letter in 'A'..'Z' -> letter.toString()
        else -> "#"
    }
}

internal fun musicAlphabetSections(descending: Boolean): List<String> =
    if (descending) MusicAlphabetSections.asReversed() else MusicAlphabetSections

internal fun offsetMusicAlphabetIndices(index: Map<String, Int>, leadingItems: Int): Map<String, Int> =
    if (leadingItems == 0) index else index.mapValues { (_, position) -> position + leadingItems }

// Same Melox sidebar for all lazy lists. Include any leading header row in the
// scroll target and item count; grids use the identical underlying component.
@Composable
internal fun MusicListAlphabetSideBar(
    index: Map<String, Int>,
    itemCount: Int,
    listState: LazyListState,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    descending: Boolean = false,
    leadingItems: Int = 0,
) {
    val sectionIndexMap = remember(index, leadingItems) { offsetMusicAlphabetIndices(index, leadingItems) }
    val sections = remember(descending) { musicAlphabetSections(descending) }
    MusicAlphabetSideBar(
        sectionIndexMap = sectionIndexMap,
        itemCount = itemCount + leadingItems,
        scrollStateKey = listState,
        isAtTarget = { target -> listState.firstVisibleItemIndex == target && listState.firstVisibleItemScrollOffset == 0 },
        canScrollBackward = { listState.canScrollBackward },
        scrollToItem = { listState.scrollToItem(it) },
        scrollBehavior = scrollBehavior,
        contentPadding = contentPadding,
        modifier = modifier,
        sections = sections,
    )
}

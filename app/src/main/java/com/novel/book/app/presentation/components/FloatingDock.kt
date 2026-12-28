package com.novel.book.app.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Story
import com.novel.book.app.model.Tab
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.LocalPlayerReveal
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.comicChapterLabel
import com.novel.book.app.presentation.readerBounds
import com.novel.book.app.presentation.readerTabs
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import kotlinx.coroutines.Job
import com.novel.book.app.video.videoMiniRevealMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

internal val ReaderPageGutter = 16.dp
@Composable
internal fun readerMiniPlayerCorner(wide: Boolean): Dp =
    (if (wide) 32.dp else 28.dp) * (LocalMiuixAppearance.current.tuning().corner / 100f)
internal fun miniPlayerHeight(wide: Boolean): Dp = if (wide) 64.dp else 52.dp

/** Film and reading share the same fixed/floating dock shell and sizing. */
internal typealias VideoMiniDockContent = @Composable (Boolean, Boolean, Boolean) -> Unit

internal fun UiState.videoMiniDockInset(wide: Boolean): Dp =
    if (taskbarStyle == TaskbarStyle.FIXED) 0.dp
    else miniPlayerHeight(wide) + 12.dp

internal fun readerNavigationItems(videoUnlocked: Boolean = false) = readerTabs(videoUnlocked).map { tab ->
    tab to when (tab) {
        Tab.HOME -> NavigationItem("Trang chủ", ReaderIcons.HomeScreen)
        Tab.LIBRARY -> NavigationItem("Thư viện", ReaderIcons.Book)
        Tab.VIDEO -> NavigationItem("Phim", ReaderIcons.Movie)
        Tab.SETTINGS -> NavigationItem("Cài đặt", ReaderIcons.AppSettings)
        Tab.SEARCH -> NavigationItem("Tìm kiếm", ReaderIcons.Search)
    }
}

internal data class MiniPlayerVisibility(
    val modifier: Modifier = Modifier,
    val rendered: Boolean = true,
    val interactive: Boolean = true,
)

@Composable
internal fun rememberMiniPlayerVisibility(ui: UiState, visible: Boolean): MiniPlayerVisibility {
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible, ui.smoothAnimations) {
        val target = if (visible) 1f else 0f
        if (ui.smoothAnimations) {
            if (visible) delay(GlassMotion.NAV_SHOW_DELAY_MS)
            progress.animateTo(target, GlassMotion.navShowHide())
        } else {
            progress.snapTo(target)
        }
    }
    val hasVisiblePixels by remember(progress) { derivedStateOf { progress.value > 0.005f } }
    val interactive = visible && hasVisiblePixels
    val modifier = Modifier.graphicsLayer {
        val shown = progress.value.coerceIn(0f, 1f)
        alpha = shown
        scaleX = GlassMotion.NAV_HIDE_SCALE + (1f - GlassMotion.NAV_HIDE_SCALE) * shown
        scaleY = scaleX
    }.then(if (interactive) Modifier else Modifier.clearAndSetSemantics {})
    return MiniPlayerVisibility(modifier, rendered = visible || hasVisiblePixels, interactive = interactive)
}

@Composable
internal fun NbFloatingDock(
    vm: PlayerViewModel,
    ui: UiState,
    fixedPlayerModifier: Modifier = Modifier,
    fixedPlayerColor: Color = MiuixTheme.colorScheme.surfaceContainer,
    navigationHandlesSwipe: Boolean = false,
    navigationVisible: Boolean = true,
    miniPlayerVisibility: MiniPlayerVisibility = MiniPlayerVisibility(),
    maxWidth: Dp = 440.dp,
    videoMiniContent: VideoMiniDockContent? = null,
    navigation: (@Composable () -> Unit)? = null,
) {
    val wide = useReaderWideLayout()
    val tabs = readerTabs(ui.videoUnlocked)
    val insets = WindowInsets.navigationBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
    Column(
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = ReaderPageGutter, end = ReaderPageGutter, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) dock@{
            if (ui.taskbarStyle == TaskbarStyle.FIXED && miniPlayerVisibility.rendered) {
                val story = if (videoMiniContent == null) ui.miniPlayerStory() else null
                if (videoMiniContent != null || story != null) {
                    val openPlayer = story?.let { rememberOpenMiniPlayer(vm, it) }
                    val modifier = Modifier.fillMaxWidth()
                        .padding(bottom = if (navigation != null) 8.dp else 0.dp)
                        .then(miniPlayerVisibility.modifier)
                        .then(if (videoMiniContent != null) Modifier.videoMiniRevealMotion() else Modifier)
                    val cornerRadius = readerMiniPlayerCorner(wide)
                    val player: @Composable () -> Unit = {
                        if (videoMiniContent != null) videoMiniContent(wide, false, miniPlayerVisibility.interactive)
                        else if (story != null && openPlayer != null) {
                            ReaderMiniPlayer(vm, ui, story, openPlayer, wide, miniPlayerVisibility.interactive)
                        }
                    }
                    if (useMiuixGlass()) {
                        Card(
                            modifier = modifier.then(fixedPlayerModifier),
                            cornerRadius = cornerRadius,
                            colors = CardDefaults.defaultColors(color = fixedPlayerColor),
                        ) { player() }
                    } else {
                        FloatingToolbar(
                            modifier = modifier,
                            color = fixedPlayerColor,
                            cornerRadius = cornerRadius,
                            outSidePadding = PaddingValues(0.dp),
                            content = player,
                        )
                    }
                }
            }
            if (navigation == null) return@dock
            if (navigationHandlesSwipe) {
                navigation()
                return@dock
            }
            val animate = ui.smoothAnimations
            AnimatedVisibility(
                visible = navigationVisible,
                enter = if (animate) fadeIn() + expandVertically() else EnterTransition.None,
                exit = if (animate) fadeOut() + shrinkVertically() else ExitTransition.None,
            ) {
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                val swipeThreshold = with(LocalDensity.current) { 28.dp.toPx() }
                var swipe by remember { mutableFloatStateOf(0f) }
                Box(
                    Modifier.fillMaxWidth().draggable(
                        state = rememberDraggableState { swipe += it },
                        orientation = Orientation.Horizontal,
                        enabled = navigationVisible && ui.currentTab in tabs && !ui.isPlayerOpen && ui.sheet == null,
                        onDragStarted = { swipe = 0f },
                        onDragStopped = {
                            val distance = if (rtl) -swipe else swipe
                            val index = tabs.indexOf(ui.currentTab)
                            if (kotlin.math.abs(distance) >= swipeThreshold) {
                                val nextIndex = if (distance < 0f) index + 1 else index - 1
                                tabs.getOrNull(nextIndex)?.let(vm::setTab)
                            }
                        },
                    ),
                ) {
                    navigation()
                }
            }
        }
    }
}

internal fun UiState.miniPlayerStory(): Story? = activeStory?.takeIf {
    it.id != placeholderStory.id && it.id != hiddenMiniPlayerStoryId
}

internal fun UiState.miniPlayerInset(wide: Boolean): Dp =
    if (taskbarStyle == TaskbarStyle.FIXED || miniPlayerStory() == null) 0.dp else miniPlayerHeight(wide) + 12.dp

private fun UiState.miniPlayerHasChapter(story: Story, previous: Boolean): Boolean {
    if (!story.isComic && !isTextReader) return if (previous) playback.hasPrevious else playback.hasNext
    if (isBuffering) return false
    val directUrl = if (previous) story.prevUrl else story.nextUrl
    val chapter = chapterNumber + if (previous) -1 else 1
    return (!directUrl.isNullOrBlank() && directUrl != story.chapterUrl) ||
        chapterItems.any { it.index == chapter && it.url.isNotBlank() } ||
        (previous && chapterNumber > 1) || (!previous && story.totalChapters > chapterNumber)
}

@Composable
private fun rememberOpenMiniPlayer(vm: PlayerViewModel, story: Story): () -> Unit {
    val reveal = LocalPlayerReveal.current
    return {
        reveal?.fromDock = story.chapterUrl != null || story.storyUrl != null
        vm.openPlayer(story)
    }
}

@Composable
internal fun ReaderFloatingMiniPlayer(
    vm: PlayerViewModel,
    ui: UiState,
    bottomInset: Dp,
    surfaceModifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.surfaceContainer,
    visibilityModifier: MiniPlayerVisibility = MiniPlayerVisibility(),
    videoMiniContent: VideoMiniDockContent? = null,
) {
    // Fractions keep the toolbar within the safe area after rotation or inset changes.
    var xFraction by rememberSaveable { mutableFloatStateOf(Float.NaN) }
    var yFraction by rememberSaveable { mutableFloatStateOf(1f) }
    if (ui.taskbarStyle == TaskbarStyle.FIXED || !visibilityModifier.rendered) return
    val interactive = visibilityModifier.interactive
    val story = if (videoMiniContent == null) ui.miniPlayerStory() else null
    if (story == null && videoMiniContent == null) return
    val compact = ui.taskbarStyle == TaskbarStyle.PILL_CD
    val wide = useReaderWideLayout()
    val height = miniPlayerHeight(wide)
    val reveal = LocalPlayerReveal.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val hapticEnabled by rememberUpdatedState(ui.hapticEnabled)
    val openPlayer = story?.let { rememberOpenMiniPlayer(vm, it) }
    val safeInsets = WindowInsets.statusBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .windowInsetsPadding(safeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomInset + 8.dp),
    ) {
        val density = LocalDensity.current
        val width = if (compact) maxWidth.coerceAtMost(if (wide) 216.dp else 192.dp)
            else (maxWidth * 0.88f).coerceAtMost(if (wide) 420.dp else 324.dp)
        var toolbarHeight by remember(compact, density, height) {
            mutableIntStateOf(with(density) { height.roundToPx() })
        }
        val maxX = with(density) { (maxWidth - width).toPx() }.coerceAtLeast(0f)
        val maxY = (with(density) { maxHeight.toPx() } - toolbarHeight).coerceAtLeast(0f)
        val defaultX = if (!compact) 0.5f else if (rtl) 0f else 1f
        val limits by rememberUpdatedState(maxX to maxY)
        val initialX by rememberUpdatedState(defaultX)
        val resetPosition = {
            xFraction = Float.NaN
            yFraction = 1f
            true
        }
        FloatingToolbar(
            modifier = Modifier
                .absoluteOffset {
                    IntOffset(
                        (maxX * (if (xFraction.isNaN()) defaultX else xFraction)).roundToInt(),
                        (maxY * yFraction).roundToInt(),
                    )
                }
                .width(width)
                .then(visibilityModifier.modifier)
                .then(if (videoMiniContent != null) Modifier.videoMiniRevealMotion() else Modifier)
                .onSizeChanged { toolbarHeight = it.height }
                .semantics {
                    if (interactive) {
                        customActions = listOf(CustomAccessibilityAction("Đặt lại vị trí trình phát thu nhỏ", resetPosition))
                    }
                }
                .pointerInput(ui.isPlayerOpen, interactive) {
                    if (ui.isPlayerOpen || !interactive) return@pointerInput
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, delta ->
                            change.consume()
                            val (horizontal, vertical) = limits
                            if (horizontal > 0f) {
                                val currentX = if (xFraction.isNaN()) initialX else xFraction
                                xFraction = (currentX + delta.x / horizontal).coerceIn(0f, 1f)
                            }
                            if (vertical > 0f) {
                                yFraction = (yFraction + delta.y / vertical).coerceIn(0f, 1f)
                            }
                        },
                    )
                }
                .then(surfaceModifier),
            color = color,
            cornerRadius = readerMiniPlayerCorner(wide),
            outSidePadding = PaddingValues(0.dp),
            shadowElevation = if (color == Color.Transparent) 0.dp else 4.dp,
        ) {
            if (videoMiniContent != null) {
                videoMiniContent(wide, compact, interactive)
            } else if (compact && story != null && openPlayer != null) {
                val canGoBack = ui.miniPlayerHasChapter(story, previous = true)
                val canGoForward = ui.miniPlayerHasChapter(story, previous = false)
                val swipe = remember(story.id, interactive && (canGoBack || canGoForward), ui.smoothAnimations) { ChapterSwipe() }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = height)
                        .swipeUpToOpen(ui, interactive, openPlayer)
                        .chapterSwipe(swipe, vm, canGoBack, canGoForward, interactive, ui.smoothAnimations)
                        .graphicsLayer { translationX = swipe.progress * 4.dp.toPx() }
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = openPlayer,
                        enabled = interactive,
                        minWidth = 44.dp,
                        minHeight = 44.dp,
                        modifier = Modifier.semantics { contentDescription = if (story.isComic || ui.isTextReader) "Mở trình đọc" else "Mở trình phát" },
                    ) {
                        CoverArt(
                            story,
                            modifier = Modifier.size(if (wide) 36.dp else 30.dp).onGloballyPositioned {
                                reveal?.dockCover = it.readerBounds()
                                reveal?.dockLabels = null
                            },
                            corner = 8.dp,
                            sizeHintPx = 128,
                        )
                    }
                    IconButton(
                        onClick = vm::prevChapter,
                        enabled = interactive && canGoBack,
                        minWidth = 44.dp,
                        minHeight = 44.dp,
                    ) {
                        val colors = MiuixTheme.colorScheme
                        ReaderChapterSkipIcon(
                            previous = true,
                            size = 20.dp,
                            tint = if (canGoBack) colors.onSurfaceContainer else colors.disabledOnSurface,
                            contentDescription = "Chương trước",
                        )
                    }
                    MiniPlayerMainAction(vm, ui, story, openPlayer, iconSize = 22.dp, enabled = interactive)
                    IconButton(
                        onClick = vm::nextChapter,
                        enabled = interactive && canGoForward,
                        minWidth = 44.dp,
                        minHeight = 44.dp,
                    ) {
                        val colors = MiuixTheme.colorScheme
                        ReaderChapterSkipIcon(
                            previous = false,
                            size = 20.dp,
                            tint = if (canGoForward) colors.onSurfaceContainer else colors.disabledOnSurface,
                            contentDescription = "Chương sau",
                        )
                    }
                }
            } else if (story != null && openPlayer != null) {
                ReaderMiniPlayer(vm, ui, story, openPlayer, wide, interactive)
            }
        }
    }
}

// Keep the hit target stationary. The cover and labels read the physical
// displacement in graphicsLayer, so dragging does not recompose the dock.
private class ChapterSwipe {
    var progress by mutableFloatStateOf(0f)
    var rebound: Job? = null
}

@Composable
private fun Modifier.chapterSwipe(
    swipe: ChapterSwipe,
    vm: PlayerViewModel,
    canGoBack: Boolean,
    canGoForward: Boolean,
    enabled: Boolean,
    smooth: Boolean,
): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val previousAllowed by rememberUpdatedState(canGoBack)
    val nextAllowed by rememberUpdatedState(canGoForward)
    if (!enabled || (!canGoBack && !canGoForward)) return this
    return pointerInput(swipe, rtl, vm) {
        val threshold = 42.dp.toPx()
        var distance = 0f
        var origin = 0f
        fun release() {
            swipe.rebound?.cancel()
            val start = swipe.progress
            if (start == 0f) return
            swipe.rebound = scope.launch {
                animate(start, 0f, animationSpec = spring(dampingRatio = 0.88f, stiffness = 300f)) { value, _ ->
                    swipe.progress = value
                }
            }
        }
        detectHorizontalDragGestures(
            onDragStart = {
                swipe.rebound?.cancel()
                origin = swipe.progress
                distance = 0f
            },
            onHorizontalDrag = { change, dx ->
                change.consume()
                distance += if (rtl) -dx else dx
                if (smooth) {
                    val allowed = if (distance > 0f) previousAllowed else nextAllowed
                    val fraction = (distance / threshold).coerceIn(-1f, 1f)
                    val shift = if (rtl) -fraction else fraction
                    // Catch a returning label without counting its momentum as a new swipe.
                    swipe.progress = origin * (1f - kotlin.math.abs(fraction)) +
                        shift * (if (allowed) 1f else 0.12f)
                }
            },
            onDragCancel = { release() },
            onDragEnd = {
                release()
                when {
                    distance <= -threshold && nextAllowed -> vm.nextChapter()
                    distance >= threshold && previousAllowed -> vm.prevChapter()
                }
            },
        )
    }
}

@Composable
private fun ReaderMiniPlayer(
    vm: PlayerViewModel,
    ui: UiState,
    story: Story,
    openPlayer: () -> Unit,
    wide: Boolean,
    interactive: Boolean,
) {
    val colors = MiuixTheme.colorScheme
    val reveal = LocalPlayerReveal.current
    val canGoBack = ui.miniPlayerHasChapter(story, previous = true)
    val canGoForward = ui.miniPlayerHasChapter(story, previous = false)
    val swipe = remember(story.id, interactive && (canGoBack || canGoForward), ui.smoothAnimations) { ChapterSwipe() }

    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = miniPlayerHeight(wide))
            .swipeUpToOpen(ui, interactive, openPlayer)
            .padding(start = if (wide) 16.dp else 12.dp, end = if (wide) 10.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f)
                .semantics {
                    customActions = buildList {
                        if (interactive && canGoBack) add(CustomAccessibilityAction("Chương trước") {
                            vm.prevChapter()
                            true
                        })
                        if (interactive && canGoForward) add(CustomAccessibilityAction("Chương sau") {
                            vm.nextChapter()
                            true
                        })
                    }
                }
                .clickable(
                    enabled = interactive,
                    onClickLabel = if (story.isComic || ui.isTextReader) "Mở trình đọc" else "Mở trình phát",
                    onClick = openPlayer,
                )
                .chapterSwipe(swipe, vm, canGoBack, canGoForward, interactive, ui.smoothAnimations)
                .padding(vertical = 8.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(
                story,
                modifier = Modifier.size(if (wide) 44.dp else 36.dp)
                    .onGloballyPositioned { reveal?.dockCover = it.readerBounds() }
                    .graphicsLayer { translationX = swipe.progress * 4.dp.toPx() },
                corner = 6.dp,
                sizeHintPx = 128,
            )
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Box(
                Modifier.weight(1f).onGloballyPositioned { reveal?.dockLabels = it.readerBounds() }.clipToBounds(),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (ui.smoothAnimations) {
                    for (side in 0..1) {
                        val previous = side == 0
                        val direction = if (previous != rtl) 1f else -1f
                        Box(
                            Modifier.align(if (previous) Alignment.CenterStart else Alignment.CenterEnd)
                                .graphicsLayer {
                                    val amount = (direction * swipe.progress).coerceIn(0f, 1f)
                                    alpha = amount
                                    translationX = direction * (amount - 1f) * 32.dp.toPx()
                                },
                        ) {
                            ReaderChapterSkipIcon(previous, 20.dp, colors.primary)
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().graphicsLayer { translationX = swipe.progress * 32.dp.toPx() }) {
                    Text(
                        story.title,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceContainer,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (story.isComic && ui.comicImages.isNotEmpty()) {
                            "${ui.comicChapterLabel} · Trang ${ui.comicPageIndex + 1}/${ui.comicImages.size}"
                        } else ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.onSurfaceContainer.copy(alpha = 0.74f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        MiniPlayerMainAction(vm, ui, story, openPlayer, iconSize = 24.dp, enabled = interactive)
        IconButton(
            onClick = { vm.openSheet("chapters") },
            enabled = interactive,
            minWidth = 44.dp,
            minHeight = 44.dp,
        ) {
            Icon(ReaderIcons.Playlist, "Danh sách chương", modifier = Modifier.size(22.dp), tint = colors.onSurfaceContainer)
        }
    }
}

@Composable
private fun MiniPlayerMainAction(
    vm: PlayerViewModel,
    ui: UiState,
    story: Story,
    openPlayer: () -> Unit,
    iconSize: Dp,
    enabled: Boolean,
) {
    val tint = MiuixTheme.colorScheme.onSurfaceContainer
    if (story.isComic || ui.isTextReader) {
        IconButton(onClick = openPlayer, enabled = enabled, minWidth = 44.dp, minHeight = 44.dp) {
            Icon(ReaderIcons.Book, "Đọc tiếp", modifier = Modifier.size(iconSize), tint = tint)
        }
    } else {
        ReaderPlayPauseButton(
            playing = ui.isPlaying,
            buffering = ui.isBuffering,
            smooth = ui.smoothAnimations,
            size = 44.dp,
            iconSize = iconSize,
            tint = tint,
            enabled = enabled,
            onClick = vm::togglePlay,
        )
    }
}

@Composable
private fun Modifier.swipeUpToOpen(ui: UiState, interactive: Boolean, onOpen: () -> Unit): Modifier {
    val reveal = LocalPlayerReveal.current
    val threshold = with(LocalDensity.current) { 32.dp.toPx() }
    val flickDistance = with(LocalDensity.current) { 10.dp.toPx() }
    val flickSpeed = with(LocalDensity.current) { 600.dp.toPx() }
    val canPreview = ui.activeStory?.chapterUrl != null || ui.activeStory?.storyUrl != null
    var distance by remember { mutableFloatStateOf(0f) }
    return onGloballyPositioned { coordinates ->
        reveal?.dockBounds = coordinates.readerBounds()
    }.draggable(
        state = rememberDraggableState { delta ->
            distance = (distance - delta).coerceAtLeast(0f)
            if (canPreview && reveal != null) reveal.dragDistance = distance
        },
        orientation = Orientation.Vertical,
        enabled = interactive && !ui.isPlayerOpen,
        onDragStarted = {
            distance = 0f
            if (canPreview && reveal != null) {
                reveal.fromDock = true
                reveal.dragDistance = 0f
                reveal.releaseVelocityPx = 0f
                reveal.draggingClosed = false
                reveal.released = false
                reveal.dragging = true
            }
        },
        onDragStopped = { velocity ->
            if (interactive && (distance >= threshold || (distance >= flickDistance && velocity <= -flickSpeed))) {
                onOpen()
            }
            if (reveal?.dragging == true) {
                reveal.releaseVelocityPx = velocity
                reveal.released = true
                reveal.dragging = false
            }
            distance = 0f
        },
    )
}

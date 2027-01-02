package com.novel.book.app.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.novel.book.app.presentation.captureMiniContent
import com.novel.book.app.presentation.navigationMotion
import com.novel.book.app.presentation.LocalMusicReveal
import com.novel.book.app.presentation.PlayerRevealState
import com.novel.book.app.presentation.PlayerInputOwner
import com.novel.book.app.presentation.inputOwner
import com.novel.book.app.presentation.islandOffset
import com.novel.book.app.presentation.playerSheetDragTarget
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
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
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
import com.novel.book.app.presentation.opensMiniPlayer
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.comicChapterLabel
import com.novel.book.app.presentation.dockSourceBounds
import com.novel.book.app.presentation.readerTabs
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.collectAsStateSafe
import kotlinx.coroutines.Job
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
internal fun miniPlayerHeight(wide: Boolean): Dp = if (wide) 64.dp else 52.dp

@Composable
private fun Modifier.islandMotion(self: PlayerRevealState?, other: PlayerRevealState?, right: Boolean): Modifier {
    if (self == null) return this
    // Measure outside the translated layer. A sibling sliding offscreen must never feed its
    // translated coordinates back into either island's starting position.
    val shell = rememberGraphicsLayer()
    return layout { measurable, constraints ->
        val child = measurable.measure(constraints)
        layout(child.width, child.height) {
            child.placeWithLayer(0, 0) {
                val peer = other?.takeIf { it.fromDock }?.motion
                val window = peer?.target
                val source = peer?.frozen?.panel ?: other?.dockBounds
                translationX = if (peer == null || window == null || source == null) 0f
                    else islandOffset(source, window, peer.displayed(), right)
            }
        }
    }.drawWithContent {
        val motion = self.motion
        if (!self.fromDock || motion.displayed() <= .001f) {
            drawContent()
        } else if (motion.generation != null && (motion.displayed() < .3f || !motion.ready)) {
            // Refresh the inner row after a track change without painting a second capsule.
            shell.record { this@drawWithContent.drawContent() }
        }
    }.pointerInput(self, other) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!self.fromDock && other?.fromDock != true) self.motion.prepared = true
            if ((self.fromDock && self.inputOwner() != PlayerInputOwner.MINI) ||
                (other?.fromDock == true && other.motion.displayed() > 0f)) {
                down.consume()
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }
}

internal class MiniDockContent(
    private val owner: PlayerRevealState? = null,
    private val reading: Boolean = false,
    private val music: (@Composable (wide: Boolean, interactive: Boolean) -> Unit)? = null,
    private val primary: @Composable (Boolean, Boolean, Boolean) -> Unit,
) {
    @Composable
    fun splitFraction(smooth: Boolean): Float {
        val target = if (music == null) 0f else 1f
        if (!smooth || !reading) return target
        return animateFloatAsState(target, GlassMotion.springOf<Float>(.82f, .3f), label = "musicDock").value.coerceIn(0f, 1f)
    }

    @Composable
    fun Render(
        modifier: Modifier, surface: Modifier, color: Color, wide: Boolean, compact: Boolean,
        interactive: Boolean, fraction: Float, fixed: Boolean,
    ) {
        val height = miniPlayerHeight(wide)
        val corner = height / 2
        val glassCard = fixed && useMiuixGlass()
        // Keep only the outgoing artwork until the spring settles. It cannot receive input.
        var outgoing by remember { mutableStateOf(music) }
        SideEffect { if (music != null || fraction == 0f) outgoing = music }
        val cover = music ?: outgoing
        val right = LocalMusicReveal.current?.takeIf { cover != null && it !== owner }
        SideEffect { owner?.motion?.color = color; right?.motion?.color = color }
        val primarySurface = Modifier.islandMotion(owner, right, false).then(surface)
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            val player: @Composable () -> Unit = { primary(wide, compact, interactive) }
            if (glassCard) {
                Card(modifier = Modifier.weight(1f).then(primarySurface), cornerRadius = corner,
                    colors = CardDefaults.defaultColors(color = color)) { player() }
            } else {
                FloatingToolbar(
                    modifier = Modifier.weight(1f).then(primarySurface), color = color,
                    cornerRadius = corner, outSidePadding = PaddingValues(0.dp),
                    shadowElevation = if (color == Color.Transparent) 0.dp else 4.dp,
                    content = player,
                )
            }
            if (cover != null && fraction > 0f) {
                Box(Modifier.width((height + 8.dp) * fraction).padding(start = 8.dp * fraction),
                    contentAlignment = Alignment.Center) {
                    val circle = Modifier.requiredSize(height).islandMotion(right, owner, true).graphicsLayer {
                        translationX = (1f - fraction) * size.width * .5f
                        scaleX = fraction
                        scaleY = fraction
                        alpha = fraction
                    }.then(surface)
                    val enabled = interactive && music != null && fraction > 0.95f
                    if (glassCard) {
                        Card(modifier = circle, cornerRadius = height / 2,
                            colors = CardDefaults.defaultColors(color = color)) { cover(wide, enabled) }
                    } else {
                        FloatingToolbar(modifier = circle, color = color, cornerRadius = height / 2,
                            outSidePadding = PaddingValues(0.dp),
                            shadowElevation = if (color == Color.Transparent) 0.dp else 4.dp,
                        ) { cover(wide, enabled) }
                    }
                }
            }
        }
    }
}

internal fun UiState.sessionDockInset(wide: Boolean): Dp =
    if (taskbarStyle == TaskbarStyle.FIXED) 0.dp
    else miniPlayerHeight(wide) + 12.dp

internal fun readerNavigationItems(videoUnlocked: Boolean = false, tabs: List<Tab> = readerTabs(videoUnlocked)) = tabs.map { tab ->
    tab to when (tab) {
        Tab.HOME -> NavigationItem("Trang chủ", ReaderIcons.HomeScreen)
        Tab.LIBRARY -> NavigationItem("Thư viện", ReaderIcons.Book)
        Tab.MUSIC -> NavigationItem("Nhạc", ReaderIcons.Music1)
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
internal fun rememberSessionVisibility(ui: UiState, visible: Boolean): MiniPlayerVisibility {
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible, ui.smoothAnimations) {
        val target = if (visible) 1f else 0f
        if (ui.smoothAnimations) {
            if (visible) delay(GlassMotion.NAV_SHOW_DELAY_MS)
            progress.animateTo(target, GlassMotion.navShowHide())
        } else progress.snapTo(target)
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
    miniContent: MiniDockContent? = null,
    navigation: (@Composable () -> Unit)? = null,
) {
    val wide = useReaderWideLayout()
    val tabs = com.novel.book.app.presentation.LocalReaderTabs.current ?: readerTabs(ui.videoUnlocked)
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
            if (ui.taskbarStyle == TaskbarStyle.FIXED && miniPlayerVisibility.rendered && miniContent != null) {
                val modifier = Modifier.fillMaxWidth()
                    .padding(bottom = if (navigation != null) 8.dp else 0.dp)
                    .then(miniPlayerVisibility.modifier)
                miniContent.Render(modifier, fixedPlayerModifier, fixedPlayerColor, wide, false,
                    miniPlayerVisibility.interactive, miniContent.splitFraction(ui.smoothAnimations), fixed = true)
            }
            if (navigation == null) return@dock
            if (navigationHandlesSwipe) {
                Box(Modifier.navigationMotion(visible = navigationVisible, smooth = ui.smoothAnimations)) { navigation() }
                return@dock
            }
            Box(Modifier.navigationMotion(visible = navigationVisible, smooth = ui.smoothAnimations)
                .graphicsLayer { clip = true }) {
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
    ui: UiState,
    bottomInset: Dp,
    surfaceModifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.surfaceContainer,
    visibilityModifier: MiniPlayerVisibility = MiniPlayerVisibility(),
    miniContent: MiniDockContent? = null,
) {
    // Fractions keep the toolbar within the safe area after rotation or inset changes.
    var xFraction by rememberSaveable { mutableFloatStateOf(Float.NaN) }
    var yFraction by rememberSaveable { mutableFloatStateOf(1f) }
    if (ui.taskbarStyle == TaskbarStyle.FIXED || !visibilityModifier.rendered) return
    val interactive = visibilityModifier.interactive
    if (miniContent == null) return
    val compact = ui.taskbarStyle == TaskbarStyle.PILL_CD
    val wide = useReaderWideLayout()
    val height = miniPlayerHeight(wide)
    val reveal = LocalPlayerReveal.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val hapticEnabled by rememberUpdatedState(ui.hapticEnabled)
    val safeInsets = WindowInsets.statusBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .windowInsetsPadding(safeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomInset + 8.dp),
    ) {
        val density = LocalDensity.current
        val fraction = miniContent.splitFraction(ui.smoothAnimations)
        val baseWidth = if (compact) (if (wide) 216.dp else 192.dp)
            else (maxWidth * 0.88f).coerceAtMost(if (wide) 420.dp else 324.dp)
        val width = (baseWidth + (height + 8.dp) * fraction).coerceAtMost(maxWidth)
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
        miniContent.Render(
            modifier = Modifier
                .absoluteOffset {
                    IntOffset(
                        (maxX * (if (xFraction.isNaN()) defaultX else xFraction)).roundToInt(),
                        (maxY * yFraction).roundToInt(),
                    )
                }
                .width(width)
                .then(visibilityModifier.modifier)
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
                },
            surface = surfaceModifier, color = color, wide = wide, compact = compact,
            interactive = interactive, fraction = fraction, fixed = false,
        )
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
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    canGoBack: Boolean,
    canGoForward: Boolean,
    enabled: Boolean,
    smooth: Boolean,
): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val previousAction by rememberUpdatedState(onPrevious)
    val nextAction by rememberUpdatedState(onNext)
    val previousAllowed by rememberUpdatedState(canGoBack)
    val nextAllowed by rememberUpdatedState(canGoForward)
    if (!enabled || (!canGoBack && !canGoForward)) return this
    return pointerInput(swipe, rtl, smooth) {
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
        detectMiniDrag(horizontal = true,
            onDragStart = {
                swipe.rebound?.cancel()
                origin = swipe.progress
                distance = 0f
            },
            onDelta = { dx ->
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
            onDragEnd = { _ ->
                release()
                when {
                    distance <= -threshold && nextAllowed -> nextAction()
                    distance >= threshold && previousAllowed -> previousAction()
                }
            },
        )
    }
}

@Composable
internal fun ReaderMiniPlayer(
    vm: PlayerViewModel, ui: UiState, story: Story,
    wide: Boolean, interactive: Boolean, compact: Boolean = false,
) {
    val reveal = LocalPlayerReveal.current
    val openPlayer = rememberOpenMiniPlayer(vm, story)
    val label = if (story.isComic || ui.isTextReader) "Mở trình đọc" else "Mở trình phát"
    ReaderSessionMiniPlayer(
        sessionKey = story.id, skipItem = ui.chapterNumber,
        skipReady = !ui.isBuffering, skipFailed = ui.chapterLoadError != null, title = story.title,
        subtitle = if (story.isComic && ui.comicImages.isNotEmpty()) {
            "${ui.comicChapterLabel} · Trang ${ui.comicPageIndex + 1}/${ui.comicImages.size}"
        } else ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
        wide = wide, compact = compact, interactive = interactive, smooth = ui.smoothAnimations,
        openLabel = label, open = openPlayer, previous = vm::prevChapter, next = vm::nextChapter,
        canGoBack = ui.miniPlayerHasChapter(story, previous = true),
        canGoForward = ui.miniPlayerHasChapter(story, previous = false),
        listLabel = "Danh sách chương", openList = { vm.openSheet("chapters") },
        revealModifier = Modifier.then(if (ui.audioMiniProgress && !story.isComic && !ui.isTextReader) {
            val progress = vm.progressUi.collectAsStateSafe()
            Modifier.miniBarProgress { progress.value.progress }
        } else Modifier).swipeUpToOpen(interactive && !ui.isPlayerOpen,
            ui.activeStory?.chapterUrl != null || ui.activeStory?.storyUrl != null, openPlayer),
        labelBounds = { reveal?.dockLabels = it },
        artwork = { modifier, height, corner ->
            val portrait = ui.playerSeekStyle != com.novel.book.app.model.PlayerSeekStyle.VINYL &&
                !story.isComic && !ui.isTextReader
            val scale = if (portrait) androidx.compose.ui.layout.ContentScale.Fit else androidx.compose.ui.layout.ContentScale.Crop
            CoverArt(story, contentScale = scale, modifier = Modifier.size(if (portrait) height * .74f else height, height).onGloballyPositioned {
                reveal?.dockCover = it.dockSourceBounds()
                if (compact) reveal?.dockLabels = null
            }.then(modifier), corner = corner, sizeHintPx = 128)
        },
        mainAction = { iconSize -> MiniPlayerMainAction(vm, ui, story, openPlayer, iconSize, interactive) },
    )
}

/** One native mini layout for audio, text, comics and Film. Only the media
 * artwork and the session's existing actions are supplied by the owner. */
@Composable
internal fun ReaderSessionMiniPlayer(
    sessionKey: String, title: String, subtitle: String, wide: Boolean, compact: Boolean,
    interactive: Boolean, smooth: Boolean,
    openLabel: String, open: () -> Unit, previous: () -> Unit, next: () -> Unit,
    canGoBack: Boolean, canGoForward: Boolean,
    listLabel: String, openList: () -> Unit, listEnabled: Boolean = true,
    previousLabel: String = "Chương trước", nextLabel: String = "Chương sau",
    trailingNext: Boolean = false,
    skipItem: Any = sessionKey, skipReady: Boolean = true, skipFailed: Boolean = false,
    revealModifier: Modifier = Modifier,
    labelBounds: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    artwork: @Composable (Modifier, Dp, Dp) -> Unit,
    mainAction: @Composable (Dp) -> Unit,
    subtitleContent: (@Composable () -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val feedback = rememberSkipFeedback(skipItem, smooth, skipReady, skipFailed)
    val swipe = remember(sessionKey, interactive && (canGoBack || canGoForward), smooth) { ChapterSwipe() }
    val chapterMotion = Modifier.chapterSwipe(swipe, previous, next, canGoBack, canGoForward, interactive, smooth)
    if (compact) {
        Row(Modifier.fillMaxWidth().heightIn(min = miniPlayerHeight(wide))
            .then(revealModifier).then(chapterMotion)
            .graphicsLayer { translationX = swipe.progress * 4.dp.toPx() }
            .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = open, enabled = interactive, minWidth = 44.dp, minHeight = 44.dp,
                modifier = Modifier.semantics { contentDescription = openLabel }) {
                artwork(Modifier, if (wide) 36.dp else 30.dp, 8.dp)
            }
            TransportButton(44.dp, smooth, interactive && canGoBack, feedback.click(true, skipItem, previous)) {
                val tint = if (canGoBack) colors.onSurfaceContainer else colors.disabledOnSurface
                ReaderChapterSkipIcon(true, 20.dp, tint, previousLabel, feedback)
            }
            mainAction(22.dp)
            TransportButton(44.dp, smooth, interactive && canGoForward, feedback.click(false, skipItem, next)) {
                val tint = if (canGoForward) colors.onSurfaceContainer else colors.disabledOnSurface
                ReaderChapterSkipIcon(false, 20.dp, tint, nextLabel, feedback)
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().heightIn(min = miniPlayerHeight(wide))
        .then(revealModifier).padding(start = if (wide) 16.dp else 12.dp, end = if (wide) 10.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).semantics {
            customActions = buildList {
                if (interactive && canGoBack) add(CustomAccessibilityAction(previousLabel) { previous(); true })
                if (interactive && canGoForward) add(CustomAccessibilityAction(nextLabel) { next(); true })
            }
        }.clickable(enabled = interactive, onClickLabel = openLabel, onClick = open)
            .then(chapterMotion).padding(vertical = 8.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            artwork(Modifier.graphicsLayer { translationX = swipe.progress * 4.dp.toPx() },
                if (wide) 44.dp else 36.dp, 6.dp)
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Box(Modifier.weight(1f).onGloballyPositioned { labelBounds?.invoke(it.dockSourceBounds()) }.clipToBounds(),
                contentAlignment = Alignment.CenterStart) {
                if (smooth) {
                    for (side in 0..1) {
                        val isPrevious = side == 0
                        val direction = if (isPrevious != rtl) 1f else -1f
                        Box(Modifier.align(if (isPrevious) Alignment.CenterStart else Alignment.CenterEnd)
                            .graphicsLayer {
                                val amount = (direction * swipe.progress).coerceIn(0f, 1f)
                                alpha = amount
                                translationX = direction * (amount - 1f) * 32.dp.toPx()
                            }) {
                            ReaderChapterSkipIcon(isPrevious, 20.dp, colors.primary)
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().graphicsLayer { translationX = swipe.progress * 32.dp.toPx() }) {
                    Text(title, style = MiuixTheme.textStyles.body2, color = colors.onSurfaceContainer,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (subtitleContent != null) subtitleContent() else Text(subtitle, style = MiuixTheme.textStyles.footnote1,
                        color = colors.onSurfaceContainer.copy(alpha = 0.74f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        mainAction(24.dp)
        if (trailingNext) {
            TransportButton(44.dp, smooth, interactive && canGoForward, feedback.click(false, skipItem, next)) {
                val tint = if (canGoForward) colors.onSurfaceContainer else colors.disabledOnSurface
                ReaderChapterSkipIcon(false, 22.dp, tint, nextLabel, feedback)
            }
        } else {
            IconButton(onClick = openList, enabled = interactive && listEnabled, minWidth = 44.dp, minHeight = 44.dp) {
                Icon(ReaderIcons.Playlist, listLabel, modifier = Modifier.size(22.dp), tint = colors.onSurfaceContainer)
            }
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

/** The entire dock, including the artwork, is one vertical drag target for all four modes. */
internal fun miniDragAxis(x: Float, y: Float, slop: Float): Orientation? {
    val dx = kotlin.math.abs(x)
    val dy = kotlin.math.abs(y)
    return when {
        dx > slop && dx > dy * 1.2f -> Orientation.Horizontal
        dy > slop && dy > dx * 1.2f -> Orientation.Vertical
        else -> null
    }
}

// Both detectors see the same displacement. The losing axis retires until all fingers lift.
private suspend fun PointerInputScope.detectMiniDrag(
    horizontal: Boolean, onDragStart: () -> Unit, onDelta: (Float) -> Unit,
    onDragCancel: () -> Unit, onDragEnd: (Float) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val tracker = VelocityTracker()
    tracker.addPosition(down.uptimeMillis, down.position)
    var locked = false
    try {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.singleOrNull()?.takeIf { it.id == down.id } ?: break
            if (change.isConsumed) break
            if (!change.pressed) {
                if (locked) {
                    locked = false
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    onDragEnd(tracker.calculateVelocity().y)
                }
                break
            }
            tracker.addPosition(change.uptimeMillis, change.position)
            val delta = change.position - if (locked) change.previousPosition else down.position
            var amount = if (horizontal) delta.x else delta.y
            if (!locked) {
                val axis = miniDragAxis(delta.x, delta.y, viewConfiguration.touchSlop) ?: continue
                if ((axis == Orientation.Horizontal) != horizontal || (!horizontal && amount > 0f)) break
                locked = true
                onDragStart()
                amount -= kotlin.math.sign(amount) * viewConfiguration.touchSlop
            }
            change.consume()
            onDelta(amount)
        }
    } finally {
        if (locked) onDragCancel()
    }
}

@Composable
internal fun Modifier.miniPlayerSwipeUp(
    enabled: Boolean,
    sheet: com.novel.book.app.presentation.PlayerRevealState? = null,
    onStart: () -> Unit,
    onDistance: (Float) -> Unit,
    onRelease: (Boolean, Float) -> Unit,
): Modifier {
    val start by rememberUpdatedState(onStart)
    val move by rememberUpdatedState(onDistance)
    val release by rememberUpdatedState(onRelease)
    if (!enabled) return this
    return pointerInput(sheet) {
        var distance = 0f
        detectMiniDrag(false, onDragStart = { distance = 0f; start() },
            onDelta = { delta ->
                val minimum = if (sheet?.dragging == true) -sheet.motion.start * sheet.motion.travel else 0f
                distance = (distance - delta).coerceAtLeast(minimum)
                move(distance)
            },
            onDragCancel = { release(false, 0f) },
            onDragEnd = { velocity ->
                val open = if (sheet != null && sheet.dragging) {
                    val motion = sheet.motion
                    playerSheetDragTarget(velocity, motion.progress(), motion.travel, false, density, motion.start)
                } else opensMiniPlayer(distance, velocity, 32.dp.toPx(), 10.dp.toPx(), 600.dp.toPx())
                release(open, velocity)
            })
    }
}

@Composable
internal fun Modifier.swipeUpToOpen(interactive: Boolean, canPreview: Boolean, onOpen: () -> Unit): Modifier {
    val reveal = LocalPlayerReveal.current
    return onGloballyPositioned { coordinates ->
        reveal?.dockBounds = coordinates.dockSourceBounds()
    }.captureMiniContent(reveal).miniPlayerSwipeUp(
        sheet = reveal,
        enabled = interactive,
        onStart = {
            if (canPreview && reveal != null) {
                reveal.motion.freeze(reveal)
                reveal.fromDock = true
                reveal.motion.start = reveal.motion.progress()
                reveal.dragDistance = 0f
                reveal.releaseVelocityPx = 0f
                reveal.draggingClosed = false
                reveal.released = false
                reveal.dragging = true
            }
        },
        onDistance = { if (canPreview) reveal?.dragDistance = it },
        onRelease = { open, velocity ->
            if (open && interactive) onOpen()
            if (reveal?.dragging == true) {
                reveal.releaseVelocityPx = velocity
                reveal.released = true
                reveal.dragging = false
            }
        },
    )
}

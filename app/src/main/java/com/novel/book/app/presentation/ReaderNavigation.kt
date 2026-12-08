package com.novel.book.app.presentation

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.model.PlayerLayoutStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.DeleteDialogModal
import com.novel.book.app.presentation.components.EpubImportModal
import com.novel.book.app.presentation.components.PasteLinkDialog
import com.novel.book.app.presentation.components.PlayerSheetModal
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.applyReaderBackPose
import com.novel.book.app.presentation.motion.horizontalPageSwipe
import com.novel.book.app.presentation.motion.readerSwipeBack
import com.novel.book.app.presentation.screens.HomeScreen
import com.novel.book.app.presentation.screens.LibraryScreen
import com.novel.book.app.presentation.screens.NovelBookExploreModal
import com.novel.book.app.presentation.screens.PlayerScreen
import com.novel.book.app.presentation.screens.SearchScreen
import com.novel.book.app.presentation.screens.SettingsScreen
import com.novel.book.app.presentation.screens.StoryDetailScreen
import com.novel.book.app.presentation.screens.VinylPlatter
import com.novel.book.app.presentation.screens.rememberPlayerBackdrop
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val readerTabs = listOf(Tab.HOME, Tab.LIBRARY, Tab.SETTINGS)
private val readerTravelSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 255f)
private val playerSettleSpring = spring<Float>(dampingRatio = 1f, stiffness = 320f)

// Interactive navigation uses a short local settle even if decorative animations are disabled.
private object ReaderGestureDurationScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }
internal val LocalReaderBlurEnabled = staticCompositionLocalOf { false }
internal val LocalPlayerReveal = staticCompositionLocalOf<PlayerRevealState?> { null }

internal class PlayerRevealState {
    var dockBounds by mutableStateOf<Rect?>(null)
    var dockCover by mutableStateOf<Rect?>(null)
    var dockLabels by mutableStateOf<Rect?>(null)
    var dragDistance by mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)
    var draggingClosed by mutableStateOf(false)
    var released by mutableStateOf(false)
    var fromDock by mutableStateOf(false)
}

@Composable
fun ReaderNavigation(vm: PlayerViewModel) {
    val ui by vm.contentUi.collectAsStateSafe()
    ReaderOverlayHost(blurEnabled = ui.appBlur > 0) {
        ReaderNavigationContent(vm, ui)
    }
}

@Composable
private fun ReaderNavigationContent(vm: PlayerViewModel, ui: UiState) {
    val snackbar = remember { SnackbarHostState() }
    val reveal = remember { PlayerRevealState() }
    LaunchedEffect(ui.errorMessage) {
        ui.errorMessage?.let {
            snackbar.showSnackbar(it, actionLabel = "Đóng")
            vm.clearError()
        }
    }

    val previewTarget = when {
        ui.sheet != null || ui.pasteOpen || ui.novelbook.exploreExt != null -> null
        ui.isPlayerOpen -> BackPreviewTarget.PLAYER
        ui.storyDetail.isOpen -> BackPreviewTarget.DETAIL
        ui.currentTab == Tab.SEARCH -> BackPreviewTarget.SEARCH
        else -> null
    }
    val predictiveBack = previewTarget != null && ui.backPreviewStyle != BackPreviewStyle.OFF
    val backPreview = remember { Animatable(0f) }
    val backSettle = remember { Animatable(0f) }
    val backScope = rememberCoroutineScope()
    var previewLayer by remember { mutableStateOf<BackPreviewTarget?>(null) }
    var completedPreview by remember { mutableStateOf<BackPreviewTarget?>(null) }
    val previewRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var previewFromRight by remember { mutableStateOf(false) }
    var previewDeltaY by remember { mutableFloatStateOf(0f) }

    BackHandler(
        enabled = !predictiveBack && (ui.isPlayerOpen || ui.pasteOpen || ui.sheet != null ||
            ui.storyDetail.isOpen || ui.novelbook.exploreExt != null || ui.currentTab != Tab.HOME),
        onBack = vm::goBack,
    )
    PredictiveBackHandler(enabled = predictiveBack) { events ->
        val target = previewTarget ?: return@PredictiveBackHandler
        var initialTouchY: Float? = null
        backSettle.snapTo(0f)
        backPreview.snapTo(0f)
        try {
            events.collect { event ->
                previewLayer = target
                previewFromRight = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                val startY = initialTouchY ?: event.touchY.also { initialTouchY = it }
                previewDeltaY = event.touchY - startY
                backPreview.snapTo(event.progress.coerceIn(0f, 1f))
            }
            if (previewLayer == target && backPreview.value > 0f) {
                if (ui.backPreviewStyle == BackPreviewStyle.AOSP) {
                    backSettle.animateTo(0.25f, tween(90))
                } else {
                    backPreview.animateTo(1f, tween(110))
                }
                // Keep the outgoing composition hidden until its normal disposal.
                completedPreview = target
                previewLayer = null
            }
            vm.goBack()
        } catch (cancelled: CancellationException) {
            backScope.launch {
                backPreview.animateTo(0f, readerTravelSpring)
                previewLayer = null
            }
            throw cancelled
        }
    }
    LaunchedEffect(previewTarget) {
        if (previewTarget != null && previewTarget == completedPreview) completedPreview = null
    }
    fun previewModifier(layer: BackPreviewTarget): Modifier = Modifier.graphicsLayer {
        if (previewLayer == layer) {
            val fraction = backPreview.value
            applyReaderBackPose(
                ui.backPreviewStyle, fraction, previewRtl, previewFromRight, previewDeltaY,
                settled = backSettle.value,
                cornerClip = ui.miuixAppearance.cornerClip,
            )
        }
        if (completedPreview == layer) alpha = 0f
    }

    CompositionLocalProvider(
        LocalReaderBlurEnabled provides (ui.appBlur > 0),
        LocalPlayerReveal provides reveal,
    ) {
        ReaderScaffold(vm, ui, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                ReaderTabs(vm, ui, previewModifier(BackPreviewTarget.SEARCH))
            }
        }

        ReaderPlayerLayer(vm, ui, reveal, previewModifier(BackPreviewTarget.PLAYER))

        AnimatedVisibility(
            visible = ui.storyDetail.isOpen,
            enter = Motion.storyDetailEnter(ui.smoothAnimations, ui.uiStyle),
            exit = Motion.storyDetailExit(ui.smoothAnimations, ui.uiStyle),
        ) {
            Box(
                Modifier.fillMaxSize().then(previewModifier(BackPreviewTarget.DETAIL))
                    .readerSwipeBack(
                        enabled = ui.storyDetail.isOpen && ui.miuixAppearance.swipeBack && !ui.pasteOpen,
                        onBack = vm::closeStoryDetail,
                    ),
            ) {
                StoryDetailScreen(vm, ui)
            }
        }
    }

    if (ui.sheet != null && (ui.isPlayerOpen || ui.sheet == "chapters")) {
        PlayerSheetModal(vm, ui)
    }
    PasteLinkDialog(vm, ui)
    if (ui.novelbook.exploreExt != null && !ui.storyDetail.isOpen && !ui.isPlayerOpen) {
        NovelBookExploreModal(vm, ui)
    }
    if (ui.epubImport.importing || ui.epubImport.result != null || ui.epubImport.error != null) {
        EpubImportModal(vm, ui)
    }
    DeleteDialogModal(vm, ui)
}

private enum class BackPreviewTarget { SEARCH, DETAIL, PLAYER }

@Composable
private fun ReaderTabs(vm: PlayerViewModel, ui: UiState, searchPreview: Modifier) {
    val holder = rememberSaveableStateHolder()
    val pager = rememberPagerState(initialPage = readerTabs.indexOf(ui.currentTab).coerceAtLeast(0)) { readerTabs.size }
    val searchOpen = ui.currentTab == Tab.SEARCH
    val tabIndex = readerTabs.indexOf(ui.currentTab)
    val searchDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    val density = LocalDensity.current
    val minSwipe = with(density) { 52.dp.toPx() }
    val flingSpeed = with(density) { 650.dp.toPx() }
    var settleRequest by remember { mutableIntStateOf(0) }
    val gestureScope = rememberCoroutineScope()
    var dragDeltas by remember { mutableStateOf<Channel<Float>?>(null) }
    var dragJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(tabIndex, settleRequest) {
        dragJob?.join()
        if (tabIndex < 0 || (pager.currentPage == tabIndex && abs(pager.currentPageOffsetFraction) < 0.001f)) {
            return@LaunchedEffect
        }
        withContext(ReaderGestureDurationScale) {
            pager.animateScrollToPage(tabIndex, animationSpec = readerTravelSpring)
        }
    }

    val searchSlide = remember { Animatable(if (searchOpen) 1f else 0f) }
    LaunchedEffect(searchOpen) {
        withContext(ReaderGestureDurationScale) {
            searchSlide.animateTo(if (searchOpen) 1f else 0f, readerTravelSpring)
        }
    }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize().then(
                if (searchOpen) Modifier.clearAndSetSemantics {} else Modifier,
            ).horizontalPageSwipe(
                lockCrossAxis = ui.miuixAppearance.pagerGesture == MiuixPagerGesture.CROSS_AXIS,
                enabled = ui.miuixAppearance.swipePages && tabIndex >= 0 && !ui.isPlayerOpen && ui.sheet == null &&
                    !ui.pasteOpen && !ui.storyDetail.isOpen && ui.novelbook.exploreExt == null,
                canStart = { delta ->
                    val next = if (delta * searchDirection < 0f) tabIndex + 1 else tabIndex - 1
                    dragDeltas == null && dragJob?.isActive != true &&
                        !pager.isScrollInProgress && next in readerTabs.indices
                },
                onDrag = { delta ->
                    val deltas = dragDeltas ?: Channel<Float>(Channel.UNLIMITED).also { channel ->
                        dragDeltas = channel
                        dragJob = gestureScope.launch {
                            pager.scroll(MutatePriority.UserInput) {
                                for (drag in channel) {
                                    val pageSize = pager.layoutInfo.pageSize.toFloat()
                                    if (pageSize <= 0f) continue
                                    val position = pager.currentPage + pager.currentPageOffsetFraction
                                    val lower = (tabIndex - 1).coerceAtLeast(0).toFloat()
                                    val upper = (tabIndex + 1).coerceAtMost(readerTabs.lastIndex).toFloat()
                                    val next = (position + drag / pageSize).coerceIn(lower, upper)
                                    scrollBy((next - position) * pageSize)
                                }
                            }
                        }
                    }
                    deltas.trySend(-delta * searchDirection)
                },
                onFinish = { distance, velocity ->
                    dragDeltas?.close()
                    dragDeltas = null
                    val threshold = maxOf(minSwipe, pager.layoutInfo.pageSize * 0.23f)
                    val fling = abs(distance) >= minSwipe / 2 && abs(velocity) >= flingSpeed && distance * velocity > 0f
                    if (abs(distance) >= threshold || fling) {
                        val step = if (distance * searchDirection < 0f) 1 else -1
                        readerTabs.getOrNull(tabIndex + step)?.let(vm::setTab)
                    }
                    settleRequest++
                },
            ),
            userScrollEnabled = false,
            beyondViewportPageCount = 1,
            key = { readerTabs[it].name },
        ) { index ->
            val tab = readerTabs[index]
            holder.SaveableStateProvider(tab.name) {
                when (tab) {
                    Tab.HOME -> HomeScreen(vm, ui)
                    Tab.LIBRARY -> LibraryScreen(vm, ui)
                    Tab.SETTINGS -> SettingsScreen(vm, ui)
                    Tab.SEARCH -> Unit
                }
            }
        }
        if (searchOpen || searchSlide.value > 0f) {
            Box(
                Modifier.fillMaxSize()
                    .then(if (searchOpen) Modifier else Modifier.clearAndSetSemantics {})
                    .graphicsLayer {
                        translationX = searchDirection * size.width * (1f - searchSlide.value.coerceIn(0f, 1f))
                        clip = true
                    }
                    .then(searchPreview)
                    .background(MiuixTheme.colorScheme.surface),
            ) {
                holder.SaveableStateProvider(Tab.SEARCH.name) {
                    SearchScreen(vm, ui, onBack = vm::goBack)
                }
            }
        }
    }
}

internal fun LayoutCoordinates.readerBounds(): Rect {
    val origin = positionInRoot()
    return Rect(origin.x, origin.y, origin.x + size.width, origin.y + size.height)
}

private fun interpolateBounds(from: Rect, to: Rect, fraction: Float): Rect = Rect(
    from.left + (to.left - from.left) * fraction,
    from.top + (to.top - from.top) * fraction,
    from.right + (to.right - from.right) * fraction,
    from.bottom + (to.bottom - from.bottom) * fraction,
)

private class PlayerPanelShape(private val bounds: Rect, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(bounds, CornerRadius(radius)))
}

@Composable
private fun ReaderPlayerLayer(vm: PlayerViewModel, ui: UiState, reveal: PlayerRevealState, backPreview: Modifier) {
    val story = ui.activeStory
    val open = ui.isPlayerOpen && story != null
    val density = LocalDensity.current
    var viewport by remember { mutableStateOf<Rect?>(null) }
    var fullCover by remember(story?.id) { mutableStateOf<Rect?>(null) }
    var fullLabels by remember(story?.id) { mutableStateOf<Rect?>(null) }
    val host = viewport
    val dock = reveal.dockBounds
    val frame = if (host != null && dock != null && reveal.fromDock) {
        Rect(dock.left - host.left, dock.top - host.top, dock.right - host.left, dock.bottom - host.top)
            .takeIf { it.width > 0f && it.height > 0f && it.top > 0f && it.top < host.height }
    } else null
    val travel = (frame?.top ?: host?.height ?: 0f).coerceAtLeast(1f)
    val dragging = reveal.dragging
    val dragAmount = (reveal.dragDistance / travel).coerceIn(0f, 1f)
    val dragFraction = if (reveal.draggingClosed) 1f - dragAmount else dragAmount.coerceAtMost(0.999f)
    val fraction = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open, dragging, reveal.released) {
        if (dragging) {
            fraction.stop()
        } else {
            if (reveal.released) {
                fraction.snapTo(dragFraction)
                reveal.released = false
            }
            withContext(ReaderGestureDurationScale) {
                fraction.animateTo(if (open) 1f else 0f, playerSettleSpring)
            }
        }
    }
    val progress = if (dragging || reveal.released) dragFraction else fraction.value.coerceIn(0f, 1f)
    LaunchedEffect(open, dragging, progress == 0f) {
        if (!open && !dragging && progress == 0f) reveal.fromDock = false
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { viewport = it.readerBounds() }) {
        if ((open || progress > 0f) && story != null) {
            val morphing = frame != null && host != null && progress < 1f
            val panelModifier = if (morphing && frame != null && host != null) {
                val bounds = interpolateBounds(frame, Rect(0f, 0f, host.width, host.height), progress)
                val corner = with(density) { 26.dp.toPx() } * (1f - progress)
                Modifier.graphicsLayer {
                    shape = PlayerPanelShape(bounds, corner)
                    clip = true
                }
            } else {
                Modifier.graphicsLayer { translationY = (1f - progress) * travel }
            }

            fun morphBounds(source: Rect?, destination: Rect?): Rect? {
                if (!morphing || source == null || host == null || dock?.contains(source.center) != true) return null
                val rect = interpolateBounds(source, destination ?: source, progress)
                return Rect(rect.left - host.left, rect.top - host.top, rect.right - host.left, rect.bottom - host.top)
            }
            val hero = morphBounds(reveal.dockCover, fullCover)
            val labels = morphBounds(reveal.dockLabels, fullLabels)
            val lyrics = if (ui.playerLayoutStyle == PlayerLayoutStyle.KARAOKE) !ui.isKaraoke else ui.isKaraoke
            val vinyl = !lyrics && ui.playerSeekStyle == PlayerSeekStyle.VINYL
            val revealContent = if (morphing) ((progress - 0.18f) / 0.64f).coerceIn(0f, 1f) else 1f
            // The moving artwork and labels own their pixels until they reach the full layout.
            val fullCoverAlpha = if (hero != null) 0f else 1f
            val fullLabelAlpha = if (labels != null) 0f else 1f

            Box(
                Modifier.fillMaxSize()
                    .then(if (open) Modifier else Modifier.clearAndSetSemantics {})
                    .then(panelModifier)
                    .then(backPreview)
                    .background(rememberPlayerBackdrop(story)),
            ) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = revealContent }) {
                    PlayerScreen(
                        vm,
                        ui,
                        Modifier.onGloballyPositioned { fullCover = it.readerBounds() }
                            .graphicsLayer { alpha = fullCoverAlpha },
                        Modifier.onGloballyPositioned { fullLabels = it.readerBounds() }
                            .graphicsLayer { alpha = fullLabelAlpha },
                        Modifier.graphicsLayer { alpha = fullCoverAlpha },
                        animateVinyl = hero == null,
                    )
                }
                if (hero != null) {
                    val vinylFraction = ((progress - 0.12f) / 0.78f).coerceIn(0f, 1f)
                    val corner = if (vinyl) {
                        val radius = with(density) { minOf(hero.width, hero.height).toDp() } / 2f
                        6.dp + (radius - 6.dp) * vinylFraction
                    } else {
                        (6f + (if (lyrics) 6f else 18f) * progress).dp
                    }
                    if (vinyl) {
                        val diameter = hero.width * (1f + (1f / 0.67f - 1f) * vinylFraction)
                        VinylPlatter(
                            Modifier.offset {
                                IntOffset(
                                    (hero.center.x - diameter / 2f).roundToInt(),
                                    (hero.center.y - diameter / 2f).roundToInt(),
                                )
                            }
                                .size(with(density) { diameter.toDp() })
                                .graphicsLayer { alpha = vinylFraction },
                        )
                    }
                    CoverArt(
                        story,
                        modifier = Modifier
                            .offset { IntOffset(hero.left.roundToInt(), hero.top.roundToInt()) }
                            .size(with(density) { hero.width.toDp() }, with(density) { hero.height.toDp() }),
                        corner = corner,
                        sizeHintPx = 640,
                    )
                }
                if (labels != null) {
                    val typography = MiuixTheme.textStyles
                    Column(
                        Modifier.offset { IntOffset(labels.left.roundToInt(), labels.top.roundToInt()) }
                            .width(with(density) { labels.width.toDp() })
                            .clearAndSetSemantics {},
                        verticalArrangement = Arrangement.spacedBy((3f * progress).dp),
                    ) {
                        Text(
                            story.title,
                            style = lerp(typography.body1, typography.title3, progress),
                            color = MiuixTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = if (progress < 0.78f) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
                            style = lerp(typography.footnote2, typography.body2, progress),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

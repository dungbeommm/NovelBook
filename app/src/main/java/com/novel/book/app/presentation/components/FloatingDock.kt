package com.novel.book.app.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import com.novel.book.app.model.Story
import com.novel.book.app.model.Tab
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.UiStyle
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.motion.MiniGestureState
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.WaterDropTabBar
import com.novel.book.app.presentation.motion.pressScale
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.motion.rememberMiniGestureState
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.UiStyleColors
import com.novel.book.app.presentation.theme.UiStyleConfig
import com.novel.book.app.presentation.theme.nbCardShape
import com.novel.book.app.presentation.theme.nbCardSurface
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Returns the bottom content padding (in dp) each main tab page should reserve
 * so scrollable lists clear the active [TaskbarStyle] and optional mini-player.
 */
fun dockBottomInsetDp(taskbarStyle: TaskbarStyle, hasMiniPlayer: Boolean): Int = when (taskbarStyle) {
    TaskbarStyle.FLOATING_PILL -> if (hasMiniPlayer) 188 else 100
    TaskbarStyle.PILL_CD -> 96
}

@Immutable
private data class DockTabItem(
    val tab: Tab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val TAB_HOME = DockTabItem(Tab.HOME, "Trang chủ", Icons.Filled.Home, Icons.Outlined.Home)
private val TAB_LIBRARY = DockTabItem(Tab.LIBRARY, "Thư viện", Icons.Filled.LibraryBooks, Icons.Outlined.LibraryBooks)
private val TAB_SEARCH = DockTabItem(Tab.SEARCH, "Tìm kiếm", Icons.Filled.Search, Icons.Outlined.Search)
private val TAB_SETTINGS = DockTabItem(Tab.SETTINGS, "Cài đặt", Icons.Filled.Settings, Icons.Outlined.Settings)

private val THREE_MAIN_TABS = listOf(TAB_HOME, TAB_LIBRARY, TAB_SEARCH)
private val FOUR_ALL_TABS = listOf(TAB_HOME, TAB_LIBRARY, TAB_SEARCH, TAB_SETTINGS)
private val DOCKED_LEFT_TABS = listOf(TAB_HOME, TAB_SEARCH)
private val DOCKED_RIGHT_TABS = listOf(TAB_LIBRARY, TAB_SETTINGS)

private val MINI_SWIPE_X_DP = 68.dp
private val MINI_MIN_DIST_DP = 18.dp
private val MINI_EXPAND_UP_DP = 32.dp
private val MINI_DISMISS_DOWN_DP = 52.dp
private val MINI_LOCK_DP = 6.dp
private const val MINI_FLICK_X = 850f
private const val MINI_FLICK_Y = 1100f

/**
 * Unified adaptive bottom navigation dock & mini-player supporting all 9 [TaskbarStyle]
 * variants and all 6 [UiStyle] design languages.
 */
@Composable
fun NbFloatingDock(
    vm: PlayerViewModel,
    ui: UiState,
    currentTab: Tab,
    pagerOffset: Float,
    isSettingsVisible: Boolean,
    onSelectTab: (Tab) -> Unit,
    onOpenEpubPicker: () -> Unit,
    onMiniBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val styleConfig = LocalUiStyleConfig.current
    val smooth = styleConfig.smoothAnimations && ui.smoothAnimations
    val active = ui.activeStory
    val hasMini = active != null &&
        active.id != placeholderStory.id &&
        ui.hiddenMiniPlayerStoryId != active.id

    var addMenuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(ui.isPlayerOpen, isSettingsVisible, ui.taskbarStyle) {
        addMenuOpen = false
    }

    val cfg = LocalConfiguration.current
    val uiScale = remember(cfg.screenWidthDp, cfg.screenHeightDp) {
        (((cfg.screenWidthDp / 411f) + (cfg.screenHeightDp / 891f)) / 2f).coerceIn(0.9f, 1.25f)
    }

    val handleTabClick: (Tab) -> Unit = { tab ->
        addMenuOpen = false
        onSelectTab(tab)
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        when (ui.taskbarStyle) {
            TaskbarStyle.FLOATING_PILL -> FloatingPillDock(
                vm = vm,
                ui = ui,
                active = active,
                hasMini = hasMini,
                currentTab = currentTab,
                pagerOffset = pagerOffset,
                isSettingsVisible = isSettingsVisible,
                uiScale = uiScale,
                smooth = smooth,
                onSelectTab = handleTabClick,
                onMiniBounds = onMiniBounds,
            )

            TaskbarStyle.PILL_CD -> PillCdDock(
                vm = vm,
                ui = ui,
                active = active,
                hasMini = hasMini,
                currentTab = currentTab,
                pagerOffset = pagerOffset,
                isSettingsVisible = isSettingsVisible,
                smooth = smooth,
                onSelectTab = handleTabClick,
                onMiniBounds = onMiniBounds,
            )

        }
    }
}

/* =========================================================================
   STYLE 1: FLOATING_PILL (Linked MiniPlayer + 3-Tab WaterDropTabBar)
   ========================================================================= */
@Composable
private fun FloatingPillDock(
    vm: PlayerViewModel,
    ui: UiState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    pagerOffset: Float,
    isSettingsVisible: Boolean,
    uiScale: Float,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val isFlat = false
    val bigCorner = if (isFlat) 12.dp else if (hasMini) 34.dp else 30.dp
    val linkCorner by animateDpAsState(
        targetValue = if (isFlat) 12.dp else if (hasMini && !isSettingsVisible) 16.dp else bigCorner,
        animationSpec = if (smooth) spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow) else snap(),
        label = "floatingDockLinkCorner",
    )
    val latestPagerOffset = rememberUpdatedState(pagerOffset)
    val positionProvider = remember {
        {
            val v = latestPagerOffset.value
            if (v.isFinite()) v else 0f
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = hasMini && active != null,
            enter = if (smooth) {
                fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                    expandVertically(
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                        expandFrom = Alignment.Bottom,
                    )
            } else {
                fadeIn(snap())
            },
            exit = if (smooth) {
                fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                    shrinkVertically(
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Bottom,
                    )
            } else {
                fadeOut(snap())
            },
        ) {
            if (active != null) {
                LinkedFullMiniPlayer(
                    vm = vm,
                    ui = ui,
                    story = active,
                    scale = uiScale,
                    shape = RoundedCornerShape(
                        topStart = bigCorner,
                        topEnd = bigCorner,
                        bottomStart = linkCorner,
                        bottomEnd = linkCorner,
                    ),
                    smooth = smooth,
                    onMiniBounds = onMiniBounds,
                )
            }
        }

        DockBarVisibility(visible = !isSettingsVisible, smooth = smooth) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (hasMini) Spacer(Modifier.height(5.dp))
                val dockShape = if (hasMini) {
                    RoundedCornerShape(
                        topStart = linkCorner,
                        topEnd = linkCorner,
                        bottomStart = bigCorner,
                        bottomEnd = bigCorner,
                    )
                } else {
                    RoundedCornerShape(bigCorner)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .widthIn(max = 420.dp)
                        .nbCardSurface(
                            shape = dockShape,
                            elevated = styleConfig.style != UiStyle.MD3,
                            containerColor = cs.surfaceContainer,
                        )
                        .clip(dockShape),
                ) {
                    WaterDropTabBar(
                        itemCount = THREE_MAIN_TABS.size,
                        selectedIndex = THREE_MAIN_TABS.indexOfFirst { it.tab == currentTab },
                        positionProvider = positionProvider,
                        blobColor = cs.primaryContainer,
                        blobWidth = 58.dp * uiScale,
                        blobHeight = 34.dp * uiScale,
                        blobShape = nbControlShape(50.dp),
                        smoothAnimations = smooth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 7.dp * uiScale),
                    ) {
                        THREE_MAIN_TABS.forEach { item ->
                            WaterDropTabSlot(
                                item = item,
                                selected = currentTab == item.tab,
                                scale = uiScale,
                                smooth = smooth,
                                onClick = { onSelectTab(item.tab) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.WaterDropTabSlot(
    item: DockTabItem,
    selected: Boolean,
    scale: Float,
    smooth: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val fg by animateColorAsState(
        targetValue = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
        animationSpec = if (smooth) tween(Motion.QuickFadeMs, easing = Motion.EnterEasing) else snap(),
        label = "waterDropTabFg",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) cs.primary else cs.onSurfaceVariant,
        animationSpec = if (smooth) tween(Motion.QuickFadeMs, easing = Motion.EnterEasing) else snap(),
        label = "waterDropTabLabel",
    )
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .weight(1f)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 58.dp * scale, height = 34.dp * scale)
                .clip(nbControlShape(50.dp))
                .indication(interaction, ripple()),
            contentAlignment = Alignment.Center,
        ) {
            DockTabIcon(
                item = item,
                selected = selected,
                tint = fg,
                iconSize = 22.dp * scale,
                smooth = smooth,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LinkedFullMiniPlayer(
    vm: PlayerViewModel,
    ui: UiState,
    story: Story,
    scale: Float,
    shape: RoundedCornerShape,
    smooth: Boolean,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val gesture = rememberMiniGestureState()

    Box(
        modifier = Modifier
            .fillMaxWidth(0.86f)
            .widthIn(max = 420.dp)
            .padding(top = 4.dp)
            .onGloballyPositioned {
                if (gesture.offsetX.value == 0f && gesture.offsetY.value == 0f) {
                    onMiniBounds(it.boundsInWindow())
                }
            }
            .graphicsLayer {
                val dx = gesture.offsetX.value
                val dy = gesture.offsetY.value
                translationX = dx
                translationY = dy
                val dropFade = if (dy > 0f) (1f - dy / (size.height * 2.1f)).coerceIn(0.18f, 1f) else 1f
                alpha = dropFade
                val s = if (dy < 0f) {
                    (1f + (-dy / 900f).coerceIn(0f, 0.03f))
                } else {
                    (1f - 0.05f * (1f - dropFade))
                }
                scaleX = s
                scaleY = s
            }
            .miniDockGestures(
                gesture = gesture,
                hasPrevChapter = ui.playback.hasPrevious,
                hasNextChapter = ui.playback.hasNext,
                onExpand = { vm.openPlayer(story) },
                onDismiss = { vm.hideMiniPlayer() },
                onPrevChapter = { vm.prevChapter() },
                onNextChapter = { vm.nextChapter() },
            )
            .nbCardSurface(
                shape = shape,
                elevated = true,
                containerColor = cs.surfaceContainerHigh,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .noGrayClick { vm.openPlayer(story) }
                .padding(horizontal = 10.dp, vertical = 9.dp * scale),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(58.dp * scale), contentAlignment = Alignment.Center) {
                LiveCircularProgressRing(vm, cs.surfaceVariant, cs.primary, strokeWidth = 3.5.dp)
                CoverArt(
                    colorHex = story.color,
                    imageUrl = story.coverUrl,
                    modifier = Modifier.size(48.dp * scale),
                    corner = Radii.xs,
                    sizeHintPx = 160,
                    fallbackKey = story.id,
                    shape = CircleShape,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val chapterLabel = ui.chapterTitle.ifBlank {
                    "Chương ${ui.chapterNumber}" + if (story.totalChapters > 0) "/${story.totalChapters}" else ""
                }
                if (smooth) {
                    Crossfade(
                        targetState = chapterLabel,
                        animationSpec = tween(Motion.ContentChangeMs, easing = Motion.EnterEasing),
                        label = "linkedMiniChapter",
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = chapterLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = { vm.prevChapter() },
                enabled = ui.playback.hasPrevious,
                modifier = Modifier.size(40.dp * scale),
            ) {
                Icon(
                    imageVector = Icons.Filled.FastRewind,
                    contentDescription = "Chương trước",
                    tint = if (ui.playback.hasPrevious) cs.onSurface else cs.onSurface.copy(alpha = 0.35f),
                    modifier = Modifier.size(24.dp * scale),
                )
            }
            Spacer(Modifier.width(2.dp))
            val playShape = nbControlShape(50.dp)
            val playInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(52.dp * scale)
                    .pressScale(playInteraction)
                    .nbPillButtonSurface(containerColor = cs.primary, shape = playShape)
                    .clip(playShape)
                    .selectable(
                        selected = ui.isPlaying,
                        interactionSource = playInteraction,
                        indication = ripple(color = cs.onPrimary),
                        onClick = { vm.togglePlay() },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (ui.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = cs.onPrimary,
                    )
                } else if (smooth) {
                    AnimatedContent(
                        targetState = ui.isPlaying,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)) +
                                fadeIn(tween(140))) togetherWith
                                (scaleOut(targetScale = 0.72f, animationSpec = tween(120)) + fadeOut(tween(120)))
                        },
                        label = "linkedMiniPlayIcon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playing) "Tạm dừng" else "Phát",
                            tint = cs.onPrimary,
                            modifier = Modifier.size(26.dp * scale),
                        )
                    }
                } else {
                    Icon(
                        imageVector = if (ui.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (ui.isPlaying) "Tạm dừng" else "Phát",
                        tint = cs.onPrimary,
                        modifier = Modifier.size(26.dp * scale),
                    )
                }
            }
            Spacer(Modifier.width(2.dp))
            IconButton(
                onClick = { vm.nextChapter() },
                enabled = ui.playback.hasNext,
                modifier = Modifier.size(40.dp * scale),
            ) {
                Icon(
                    imageVector = Icons.Filled.FastForward,
                    contentDescription = "Chương sau",
                    tint = if (ui.playback.hasNext) cs.onSurface else cs.onSurface.copy(alpha = 0.35f),
                    modifier = Modifier.size(24.dp * scale),
                )
            }
        }
    }
}

/* =========================================================================
   STYLE 2: PILL_CD (Left 3-tab frosted pill + Right 62dp Rotating CD)
   ========================================================================= */
@Composable
private fun PillCdDock(
    vm: PlayerViewModel,
    ui: UiState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    pagerOffset: Float,
    isSettingsVisible: Boolean,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val haptics = rememberHaptics()
    val cdGesture = rememberMiniGestureState()

    val outerShape = nbControlShape(31.dp)
    val pillShape = nbControlShape(26.dp)
    val latestPagerOffset = rememberUpdatedState(pagerOffset)
    val positionProvider = remember {
        {
            val v = latestPagerOffset.value
            if (v.isFinite()) v else 0f
        }
    }

    var cdAngle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(ui.isPlaying, smooth) {
        if (!ui.isPlaying || !smooth) return@LaunchedEffect
        var lastNs = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val dtSec = ((now - lastNs).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
                lastNs = now
                cdAngle = (cdAngle + dtSec * 40f) % 360f
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = !isSettingsVisible,
                modifier = Modifier.weight(1f),
                enter = slideInVertically(
                    animationSpec = if (smooth) tween(Motion.NavEnterMs, easing = Motion.EnterEasing) else snap(),
                ) { it } + fadeIn(
                    animationSpec = if (smooth) tween(Motion.NavFadeInMs, easing = Motion.EnterEasing) else snap(),
                ),
                exit = slideOutVertically(
                    animationSpec = if (smooth) tween(Motion.NavExitMs, easing = Motion.ExitEasing) else snap(),
                ) { it } + fadeOut(
                    animationSpec = if (smooth) tween(Motion.NavFadeOutMs, easing = Motion.ExitEasing) else snap(),
                ),
            ) {
                val barBg = if (false) {
                    cs.surfaceContainerHigh
                } else {
                    cs.surfaceContainerHigh.copy(alpha = 0.94f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .nbCardSurface(shape = outerShape, elevated = true, containerColor = barBg)
                        .clip(outerShape)
                        .padding(5.dp),
                ) {
                    var barWidthPx by remember { mutableIntStateOf(0) }
                    val density = LocalDensity.current
                    val selectedIdx = THREE_MAIN_TABS.indexOfFirst { it.tab == currentTab }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { barWidthPx = it.width },
                    ) {
                        if (barWidthPx > 0 && selectedIdx >= 0) {
                            val slotWidthDp = with(density) { (barWidthPx / 3f).toDp() }
                            Box(
                                modifier = Modifier
                                    .width(slotWidthDp)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        val continuous = positionProvider().coerceIn(0f, 2f)
                                        translationX = (barWidthPx / 3f) * continuous
                                    }
                                    .nbCardSurface(
                                        shape = pillShape,
                                        elevated = false,
                                        containerColor = cs.surfaceContainerLowest,
                                    ),
                            )
                        }

                        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            THREE_MAIN_TABS.forEach { item ->
                                val selected = currentTab == item.tab
                                val fg by animateColorAsState(
                                    targetValue = if (selected) cs.onSurface else cs.onSurfaceVariant,
                                    animationSpec = if (smooth) tween(220, easing = FastOutSlowInEasing) else snap(),
                                    label = "pillCdTabFg",
                                )
                                val interaction = remember { MutableInteractionSource() }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(pillShape)
                                        .selectable(
                                            selected = selected,
                                            interactionSource = interaction,
                                            indication = ripple(),
                                            role = Role.Tab,
                                            onClick = {
                                                haptics.tick()
                                                onSelectTab(item.tab)
                                            },
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    DockTabIcon(
                                        item = item,
                                        selected = selected,
                                        tint = fg,
                                        iconSize = 20.dp,
                                        scaleOnSelect = 1.05f,
                                        smooth = smooth,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 12.sp,
                                        color = fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !isSettingsVisible || hasMini,
                enter = if (smooth) {
                    scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) +
                        fadeIn(tween(220, easing = FastOutSlowInEasing))
                } else {
                    fadeIn(snap())
                },
                exit = if (smooth) {
                    scaleOut(targetScale = 0.8f, animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                        fadeOut(tween(160))
                } else {
                    fadeOut(snap())
                },
            ) {
                val hasActiveStory = active != null && active.id != placeholderStory.id
                val cdScale by animateFloatAsState(
                    targetValue = if (ui.isPlaying) 1.0f else 0.96f,
                    animationSpec = if (smooth) spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow) else snap(),
                    label = "pillCdPlayScale",
                )
                val cdShape = CircleShape
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .onGloballyPositioned {
                            if (cdGesture.offsetX.value == 0f && cdGesture.offsetY.value == 0f) {
                                onMiniBounds(it.boundsInWindow())
                            }
                        }
                        .graphicsLayer {
                            translationX = cdGesture.offsetX.value
                            translationY = cdGesture.offsetY.value
                            scaleX = cdScale
                            scaleY = cdScale
                        }
                        .miniDockGestures(
                            gesture = cdGesture,
                            hasPrevChapter = ui.playback.hasPrevious,
                            hasNextChapter = ui.playback.hasNext,
                            onExpand = {
                                if (hasActiveStory && active != null) vm.openPlayer(active)
                                else onSelectTab(Tab.LIBRARY)
                            },
                            onDismiss = { vm.hideMiniPlayer() },
                            onPrevChapter = { vm.prevChapter() },
                            onNextChapter = { vm.nextChapter() },
                        )
                        .nbCardSurface(
                            shape = cdShape,
                            elevated = true,
                            containerColor = cs.surfaceContainerLowest,
                        )
                        .clip(cdShape)
                        .noGrayClick {
                            haptics.tick()
                            if (hasActiveStory && active != null) vm.openPlayer(active)
                            else onSelectTab(Tab.LIBRARY)
                        }
                        .semantics {
                            contentDescription = if (hasActiveStory && active != null) {
                                "Mở trình phát: ${active.title}"
                            } else {
                                "Mở trình phát"
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (hasMini) {
                        LiveCircularProgressRing(
                            vm = vm,
                            trackColor = cs.outlineVariant.copy(alpha = 0.35f),
                            progressColor = cs.primary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.fillMaxSize().padding(2.dp),
                        )
                    } else {
                        Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                            drawArc(
                                color = cs.outlineVariant.copy(alpha = 0.35f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .graphicsLayer { rotationZ = cdAngle }
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (hasActiveStory && active != null) {
                            CoverArt(
                                colorHex = active.color,
                                imageUrl = active.coverUrl,
                                modifier = Modifier.fillMaxSize(),
                                corner = 25.dp,
                                sizeHintPx = 160,
                                fallbackKey = active.id,
                                shape = CircleShape,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(cs.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(Modifier.size(26.dp)) {
                                    val c = cs.onPrimaryContainer
                                    drawCircle(c, radius = size.minDimension * 0.44f, style = Stroke(2.dp.toPx()))
                                    drawCircle(c, radius = size.minDimension * 0.16f, style = Stroke(1.6.dp.toPx()))
                                }
                            }
                        }

                        // Center CD spindle hole
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(cs.surfaceContainerLowest)
                                .border(2.dp, cs.outlineVariant.copy(alpha = 0.66f), CircleShape),
                        )
                    }
                }
            }
        }
    }
}

/* =========================================================================
   STYLE 3: DOCKED_FAB (Full-width bottom bar + center raised '+' FAB)
   ========================================================================= */
@Composable
private fun DockedFabDock(
    vm: PlayerViewModel,
    ui: UiState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    isSettingsVisible: Boolean,
    addMenuOpen: Boolean,
    smooth: Boolean,
    onToggleAddMenu: () -> Unit,
    onDismissAddMenu: () -> Unit,
    onOpenEpubPicker: () -> Unit,
    onOpenPaste: () -> Unit,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasMini && active != null) {
            CompactMiniPlayerBar(
                vm = vm,
                ui = ui,
                story = active,
                smooth = smooth,
                onMiniBounds = onMiniBounds,
                modifier = Modifier.padding(bottom = if (isSettingsVisible) 10.dp else 8.dp),
            )
        }

        DockBarVisibility(visible = !isSettingsVisible, smooth = smooth) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                // Background bar spanning full width, leaving headroom for the raised FAB.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                        .nbDockedBarSurface(containerColor = cs.surfaceContainerLowest)
                        .navigationBarsPadding()
                        .height(64.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .navigationBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    DOCKED_LEFT_TABS.forEach { item ->
                        DockedPillTabSlot(
                            item = item,
                            selected = currentTab == item.tab,
                            smooth = smooth,
                            onClick = { onSelectTab(item.tab) },
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AddMenuPopup(
                                expanded = addMenuOpen,
                                alignEnd = false,
                                smooth = smooth,
                                onDismiss = onDismissAddMenu,
                                onImportEpub = onOpenEpubPicker,
                                onOpenPaste = onOpenPaste,
                            )
                            AddFabButton(
                                expanded = addMenuOpen,
                                size = 54.dp,
                                borderColor = cs.surfaceContainerLowest,
                                smooth = smooth,
                                onClick = {
                                    haptics.tap()
                                    onToggleAddMenu()
                                },
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Thêm",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    DOCKED_RIGHT_TABS.forEach { item ->
                        DockedPillTabSlot(
                            item = item,
                            selected = currentTab == item.tab,
                            smooth = smooth,
                            onClick = { onSelectTab(item.tab) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.DockedPillTabSlot(
    item: DockTabItem,
    selected: Boolean,
    smooth: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val pillBg by animateColorAsState(
        targetValue = if (selected) cs.primaryContainer else Color.Transparent,
        animationSpec = if (smooth) tween(Motion.StateChangeMs) else snap(),
        label = "dockedTabBg",
    )
    val iconColor = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant
    val labelColor = if (selected) cs.primary else cs.onSurfaceVariant
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .weight(1f)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 28.dp)
                .clip(nbControlShape(14.dp))
                .background(pillBg)
                .indication(interaction, ripple()),
            contentAlignment = Alignment.Center,
        ) {
            DockTabIcon(
                item = item,
                selected = selected,
                tint = iconColor,
                iconSize = 19.dp,
                smooth = smooth,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/* =========================================================================
   STYLE 4: EXPANDING_PILL (4-tab capsule where active expands with label)
   ========================================================================= */
@Composable
private fun ExpandingPillDock(
    vm: PlayerViewModel,
    ui: UiState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    isSettingsVisible: Boolean,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val outerShape = nbCardShape(30.dp)
    val itemShape = nbControlShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasMini && active != null) {
            CompactMiniPlayerBar(
                vm = vm,
                ui = ui,
                story = active,
                smooth = smooth,
                onMiniBounds = onMiniBounds,
                modifier = Modifier.padding(bottom = if (isSettingsVisible) 0.dp else 8.dp),
            )
        }

        DockBarVisibility(visible = !isSettingsVisible, smooth = smooth) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 390.dp)
                    .height(60.dp)
                    .nbCardSurface(
                        shape = outerShape,
                        elevated = true,
                        containerColor = cs.surfaceContainerLowest,
                    )
                    .clip(outerShape)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FOUR_ALL_TABS.forEach { item ->
                    val selected = currentTab == item.tab
                    val bg by animateColorAsState(
                        targetValue = if (selected) cs.primary else Color.Transparent,
                        animationSpec = if (smooth) tween(Motion.StateChangeMs) else snap(),
                        label = "expandingPillBg",
                    )
                    val fg = if (selected) cs.onPrimary else cs.onSurfaceVariant
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .then(
                                if (selected) {
                                    Modifier.nbPillButtonSurface(containerColor = bg, shape = itemShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clip(itemShape)
                            .selectable(
                                selected = selected,
                                interactionSource = interaction,
                                indication = ripple(color = if (selected) cs.onPrimary else cs.onSurface),
                                role = Role.Tab,
                                onClick = {
                                    haptics.tick()
                                    onSelectTab(item.tab)
                                },
                            )
                            .then(if (selected) Modifier.height(44.dp) else Modifier.size(44.dp))
                            .animateContentSize(
                                animationSpec = if (smooth) Motion.TabIndicatorSpringSize else snap(),
                            )
                            .then(if (selected) Modifier.padding(horizontal = 14.dp) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            DockTabIcon(
                                item = item,
                                selected = selected,
                                tint = fg,
                                iconSize = 20.dp,
                                scaleOnSelect = 1f,
                                smooth = smooth,
                            )
                            if (selected) {
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = item.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/* =========================================================================
   STYLE 5: NOTCHED_ACTIVE (26dp 4-tab bar + elevated -22dp active badge)
   ========================================================================= */
@Composable
private fun NotchedActiveDock(
    vm: PlayerViewModel,
    ui: UiState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    isSettingsVisible: Boolean,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val barShape = nbCardShape(26.dp)
    val badgeShape = nbControlShape(50.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasMini && active != null) {
            CompactMiniPlayerBar(
                vm = vm,
                ui = ui,
                story = active,
                smooth = smooth,
                onMiniBounds = onMiniBounds,
                modifier = Modifier.padding(bottom = if (isSettingsVisible) 0.dp else 4.dp),
            )
        }

        DockBarVisibility(visible = !isSettingsVisible, smooth = smooth) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(top = 20.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .nbCardSurface(
                            shape = barShape,
                            elevated = true,
                            containerColor = cs.surfaceContainerHigh,
                        ),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    FOUR_ALL_TABS.forEach { item ->
                        val selected = currentTab == item.tab
                        val badgeSize by animateDpAsState(
                            targetValue = if (selected) 48.dp else 36.dp,
                            animationSpec = if (smooth) Motion.TabIconSpringDp else snap(),
                            label = "notchedBadgeSize",
                        )
                        val liftOffset by animateDpAsState(
                            targetValue = if (selected) (-14).dp else 0.dp,
                            animationSpec = if (smooth) Motion.TabIndicatorSpringDp else snap(),
                            label = "notchedBadgeLift",
                        )
                        val interaction = remember { MutableInteractionSource() }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .selectable(
                                    selected = selected,
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        haptics.tick()
                                        onSelectTab(item.tab)
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(0, liftOffset.roundToPx()) }
                                    .size(badgeSize)
                                    .then(
                                        if (selected) {
                                            Modifier
                                                .nbPillButtonSurface(
                                                    containerColor = cs.primary,
                                                    borderColor = cs.surface,
                                                    shape = badgeShape,
                                                )
                                                .border(4.dp, cs.surface, badgeShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clip(badgeShape)
                                    .indication(interaction, ripple()),
                                contentAlignment = Alignment.Center,
                            ) {
                                DockTabIcon(
                                    item = item,
                                    selected = selected,
                                    tint = if (selected) cs.onPrimary else cs.onSurfaceVariant,
                                    iconSize = 20.dp,
                                    scaleOnSelect = 1.04f,
                                    smooth = smooth,
                                )
                            }
                            Text(
                                text = item.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) cs.primary else cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/* =========================================================================
   STYLE 6: SIDE_FAB_NOTCH (Left 4-tab bar + Right raised 56dp '+' FAB)
   ========================================================================= */
@Composable
private fun SideFabNotchDock(
    vm: PlayerViewModel,
    ui: UiState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    isSettingsVisible: Boolean,
    addMenuOpen: Boolean,
    smooth: Boolean,
    onToggleAddMenu: () -> Unit,
    onDismissAddMenu: () -> Unit,
    onOpenEpubPicker: () -> Unit,
    onOpenPaste: () -> Unit,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val barShape = nbCardShape(26.dp)
    val tabSlotShape = nbControlShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasMini && active != null) {
            CompactMiniPlayerBar(
                vm = vm,
                ui = ui,
                story = active,
                smooth = smooth,
                onMiniBounds = onMiniBounds,
                modifier = Modifier.padding(bottom = if (isSettingsVisible) 0.dp else 4.dp),
            )
        }

        DockBarVisibility(visible = !isSettingsVisible, smooth = smooth) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(top = 18.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .nbCardSurface(
                            shape = barShape,
                            elevated = true,
                            containerColor = cs.surfaceContainerLowest,
                        )
                        .padding(start = 10.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FOUR_ALL_TABS.forEach { item ->
                            val selected = currentTab == item.tab
                            val bg by animateColorAsState(
                                targetValue = if (selected) cs.primaryContainer else Color.Transparent,
                                animationSpec = if (smooth) tween(Motion.StateChangeMs) else snap(),
                                label = "sideFabTabBg",
                            )
                            val fg = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant
                            val interaction = remember { MutableInteractionSource() }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(tabSlotShape)
                                    .background(bg)
                                    .selectable(
                                        selected = selected,
                                        interactionSource = interaction,
                                        indication = ripple(),
                                        role = Role.Tab,
                                        onClick = {
                                            haptics.tick()
                                            onSelectTab(item.tab)
                                        },
                                    )
                                    .semantics { contentDescription = item.label },
                                contentAlignment = Alignment.Center,
                            ) {
                                DockTabIcon(
                                    item = item,
                                    selected = selected,
                                    tint = fg,
                                    iconSize = 20.dp,
                                    smooth = smooth,
                                )
                            }
                        }
                    }

                    // Spacer matching the floating right FAB footprint.
                    Spacer(Modifier.width(56.dp))
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 12.dp)
                        .offset(y = (-14).dp),
                ) {
                    AddMenuPopup(
                        expanded = addMenuOpen,
                        alignEnd = true,
                        smooth = smooth,
                        onDismiss = onDismissAddMenu,
                        onImportEpub = onOpenEpubPicker,
                        onOpenPaste = onOpenPaste,
                    )
                    AddFabButton(
                        expanded = addMenuOpen,
                        size = 56.dp,
                        borderColor = cs.surface,
                        smooth = smooth,
                        onClick = {
                            haptics.tap()
                            onToggleAddMenu()
                        },
                    )
                }
            }
        }
    }
}

/* =========================================================================
   STYLE 7: CONTRAST_CAPSULE (Inverse contrast 3-tab capsule + right 58dp '+')
   ========================================================================= */
@Composable
private fun ContrastCapsuleDock(
    vm: PlayerViewModel,
    ui: UiState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    isSettingsVisible: Boolean,
    addMenuOpen: Boolean,
    smooth: Boolean,
    onToggleAddMenu: () -> Unit,
    onDismissAddMenu: () -> Unit,
    onOpenEpubPicker: () -> Unit,
    onOpenPaste: () -> Unit,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val haptics = rememberHaptics()
    val capsuleShape = nbControlShape(29.dp)
    val fabShape = if (false) RoundedCornerShape(14.dp) else CircleShape

    val contrastBg = if (false) {
        if (styleConfig.isDark) Color(0xFFE2E8F0).copy(alpha = 0.88f)
        else Color(0xFF0F172A).copy(alpha = 0.72f)
    } else {
        cs.onSurface
    }
    val contrastFg = if (false) {
        if (styleConfig.isDark) Color(0xFF0F172A) else Color.White
    } else {
        cs.surface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasMini && active != null) {
            CompactMiniPlayerBar(
                vm = vm,
                ui = ui,
                story = active,
                smooth = smooth,
                onMiniBounds = onMiniBounds,
                modifier = Modifier.padding(bottom = if (isSettingsVisible) 0.dp else 8.dp),
            )
        }

        DockBarVisibility(visible = !isSettingsVisible, smooth = smooth) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 390.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .nbPillButtonSurface(
                            containerColor = contrastBg,
                            borderColor = if (false) {
                                Color.White.copy(alpha = 0.30f)
                            } else {
                                null
                            },
                            shape = capsuleShape,
                        )
                        .clip(capsuleShape)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    THREE_MAIN_TABS.forEach { item ->
                        val selected = currentTab == item.tab
                        val itemBg by animateColorAsState(
                            targetValue = if (selected) contrastFg else Color.Transparent,
                            animationSpec = if (smooth) tween(Motion.StateChangeMs) else snap(),
                            label = "contrastTabBg",
                        )
                        val itemFg = if (selected) contrastBg else contrastFg
                        val interaction = remember { MutableInteractionSource() }

                        Box(
                            modifier = Modifier
                                .then(if (selected) Modifier.weight(1f) else Modifier.width(48.dp))
                                .fillMaxHeight()
                                .clip(capsuleShape)
                                .background(itemBg)
                                .selectable(
                                    selected = selected,
                                    interactionSource = interaction,
                                    indication = ripple(color = itemFg),
                                    role = Role.Tab,
                                    onClick = {
                                        haptics.tick()
                                        onSelectTab(item.tab)
                                    },
                                )
                                .padding(horizontal = if (selected) 14.dp else 0.dp)
                                .animateContentSize(
                                    animationSpec = if (smooth) Motion.TabIndicatorSpringSize else snap(),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                DockTabIcon(
                                    item = item,
                                    selected = selected,
                                    tint = itemFg,
                                    iconSize = 20.dp,
                                    scaleOnSelect = 1f,
                                    smooth = smooth,
                                )
                                if (selected) {
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        text = item.label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = itemFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                Box {
                    AddMenuPopup(
                        expanded = addMenuOpen,
                        alignEnd = true,
                        smooth = smooth,
                        onDismiss = onDismissAddMenu,
                        onImportEpub = onOpenEpubPicker,
                        onOpenPaste = onOpenPaste,
                    )
                    AddFabButton(
                        expanded = addMenuOpen,
                        size = 58.dp,
                        containerColor = contrastBg,
                        contentColor = contrastFg,
                        borderColor = if (false) {
                            Color.White.copy(alpha = 0.28f)
                        } else {
                            null
                        },
                        shape = fabShape,
                        smooth = smooth,
                        onClick = {
                            haptics.tap()
                            onToggleAddMenu()
                        },
                    )
                }
            }
        }
    }
}

/* =========================================================================
   STYLE 8: WAVE_CRADLE (Concave cubic-Bezier wave bar cradling active tab)
   ========================================================================= */
@Composable
private fun WaveCradleDock(
    vm: PlayerViewModel,
    ui: UiState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    pagerOffset: Float,
    isSettingsVisible: Boolean,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val haptics = rememberHaptics()

    val tabCentersPx = remember { mutableStateListOf(0f, 0f, 0f, 0f) }
    var barWidthPx by remember { mutableIntStateOf(0) }

    val selectedIndex = FOUR_ALL_TABS.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0)
    val targetFractionIndex = remember(currentTab, pagerOffset, selectedIndex) {
        when {
            currentTab == Tab.SETTINGS -> 3f
            pagerOffset.isFinite() -> pagerOffset.coerceIn(0f, 2f)
            else -> selectedIndex.toFloat()
        }
    }

    val animatedIndex = remember { Animatable(targetFractionIndex) }
    LaunchedEffect(currentTab, smooth) {
        snapshotFlow { targetFractionIndex }.collect { target ->
            if (!smooth) {
                animatedIndex.snapTo(target)
            } else if (currentTab == Tab.SETTINGS || abs(animatedIndex.value - target) > 0.65f) {
                animatedIndex.animateTo(target, Motion.TabIndicatorSpring)
            } else {
                animatedIndex.snapTo(target)
            }
        }
    }

    val (waveFill, waveStroke, waveShadow) = resolveWaveColors(styleConfig, cs)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasMini && active != null) {
            CompactMiniPlayerBar(
                vm = vm,
                ui = ui,
                story = active,
                smooth = smooth,
                onMiniBounds = onMiniBounds,
                modifier = Modifier.padding(bottom = if (isSettingsVisible) 0.dp else 4.dp),
            )
        }

        DockBarVisibility(visible = !isSettingsVisible, smooth = smooth) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .height(86.dp)
                    .onSizeChanged { barWidthPx = it.width },
            ) {
                val wavePath = remember { Path() }
                val density = LocalDensity.current

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .align(Alignment.BottomCenter),
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@Canvas

                    val posIdx = animatedIndex.value.coerceIn(0f, 3f)
                    val cx = interpolateCenterX(posIdx, tabCentersPx, w)

                    val cornerR = if (false) 12.dp.toPx() else 22.dp.toPx()
                    val topY = 14.dp.toPx()
                    val dipY = 44.dp.toPx().coerceAtMost(h - 14.dp.toPx())
                    val cradleHalf = 44.dp.toPx()
                    val shoulderOffset = 28.dp.toPx()
                    val valleyOffset = 26.dp.toPx()

                    val leftEdge = cx - cradleHalf
                    val rightEdge = cx + cradleHalf

                    wavePath.rewind()
                    wavePath.moveTo(cornerR, topY)
                    if (leftEdge > cornerR) {
                        wavePath.lineTo(leftEdge, topY)
                    }
                    wavePath.cubicTo(
                        cx - shoulderOffset, topY,
                        cx - valleyOffset, dipY,
                        cx, dipY,
                    )
                    wavePath.cubicTo(
                        cx + valleyOffset, dipY,
                        cx + shoulderOffset, topY,
                        rightEdge.coerceAtMost(w - cornerR), topY,
                    )
                    wavePath.lineTo(w - cornerR, topY)
                    wavePath.quadraticTo(w, topY, w, topY + cornerR)
                    wavePath.lineTo(w, h - cornerR)
                    wavePath.quadraticTo(w, h, w - cornerR, h)
                    wavePath.lineTo(cornerR, h)
                    wavePath.quadraticTo(0f, h, 0f, h - cornerR)
                    wavePath.lineTo(0f, topY + cornerR)
                    wavePath.quadraticTo(0f, topY, cornerR, topY)
                    wavePath.close()

                    if (waveShadow != Color.Transparent) {
                        drawPath(
                            path = wavePath,
                            color = waveShadow,
                            style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round),
                        )
                    }
                    drawPath(path = wavePath, color = waveFill)
                    if (waveStroke != Color.Transparent) {
                        val strokeWidthPx = with(density) {
                            when (styleConfig.style) {
                                UiStyle.MINIMALIST -> 1.8.dp.toPx()
                                else -> 1.dp.toPx()
                            }
                        }
                        drawPath(
                            path = wavePath,
                            color = waveStroke,
                            style = Stroke(width = strokeWidthPx, join = StrokeJoin.Round),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    FOUR_ALL_TABS.forEachIndexed { index, item ->
                        val selected = currentTab == item.tab
                        val circleSize by animateDpAsState(
                            targetValue = if (selected) 48.dp else 32.dp,
                            animationSpec = if (smooth) Motion.TabIconSpringDp else snap(),
                            label = "waveCircleSize",
                        )
                        val circleLift by animateDpAsState(
                            targetValue = if (selected) (-12).dp else 0.dp,
                            animationSpec = if (smooth) Motion.TabIndicatorSpringDp else snap(),
                            label = "waveCircleLift",
                        )
                        val interaction = remember { MutableInteractionSource() }
                        val badgeShape = nbControlShape(50.dp)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .onGloballyPositioned { coords ->
                                    if (barWidthPx > 0) {
                                        tabCentersPx[index] = coords.positionInParent().x + coords.size.width / 2f
                                    }
                                }
                                .selectable(
                                    selected = selected,
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        haptics.tick()
                                        onSelectTab(item.tab)
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(0, circleLift.roundToPx()) }
                                    .size(circleSize)
                                    .then(
                                        if (selected) {
                                            Modifier.nbPillButtonSurface(
                                                containerColor = cs.primary,
                                                shape = badgeShape,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clip(badgeShape)
                                    .indication(interaction, ripple()),
                                contentAlignment = Alignment.Center,
                            ) {
                                DockTabIcon(
                                    item = item,
                                    selected = selected,
                                    tint = if (selected) cs.onPrimary else cs.onSurfaceVariant,
                                    iconSize = 20.dp,
                                    scaleOnSelect = 1.04f,
                                    smooth = smooth,
                                )
                            }
                            Spacer(Modifier.height(if (selected) 0.dp else 2.dp))
                            Text(
                                text = item.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) cs.onSurface else cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun interpolateCenterX(
    posIdx: Float,
    centers: List<Float>,
    totalWidth: Float,
): Float {
    val lo = posIdx.toInt().coerceIn(0, 3)
    val hi = (lo + 1).coerceIn(0, 3)
    val frac = (posIdx - lo).coerceIn(0f, 1f)
    val fallbackLo = totalWidth * (lo + 0.5f) / 4f
    val fallbackHi = totalWidth * (hi + 0.5f) / 4f
    val cLo = centers.getOrNull(lo)?.takeIf { it > 0f } ?: fallbackLo
    val cHi = centers.getOrNull(hi)?.takeIf { it > 0f } ?: fallbackHi
    return cLo + (cHi - cLo) * frac
}

private fun resolveWaveColors(
    config: UiStyleConfig,
    cs: androidx.compose.material3.ColorScheme,
): Triple<Color, Color, Color> {
    val isDark = config.isDark
    val amoled = config.amoledDark && isDark
    return when (config.style) {
        UiStyle.MD3 -> Triple(
            cs.surfaceContainerHigh,
            Color.Transparent,
            Color.Black.copy(alpha = if (isDark) 0.28f else 0.08f),
        )

        UiStyle.AQUAMORPHIC -> Triple(
            when {
                !isDark -> Color.White.copy(alpha = 0.94f)
                amoled -> UiStyleColors.Aquamorphic.AmoledCard
                else -> UiStyleColors.Aquamorphic.DarkCard
            },
            if (isDark) Color.White.copy(alpha = 0.10f) else UiStyleColors.Aquamorphic.LightBorder.copy(alpha = 0.06f),
            if (isDark) Color.Black.copy(alpha = 0.34f) else UiStyleColors.Aquamorphic.LightShadow.copy(alpha = 0.12f),
        )

        UiStyle.MINIMALIST -> Triple(
            when {
                !isDark -> UiStyleColors.Minimalist.LightCard
                amoled -> UiStyleColors.Minimalist.AmoledCard
                else -> UiStyleColors.Minimalist.DarkCard
            },
            if (isDark) UiStyleColors.Minimalist.DarkInk.copy(alpha = 0.34f) else UiStyleColors.Minimalist.LightInk,
            Color.Transparent,
        )
    }
}

/* =========================================================================
   STYLE 9: M3_STANDARD (Full-width Material 3 4-tab NavigationBar)
   ========================================================================= */
@Composable
private fun M3StandardDock(
    vm: PlayerViewModel,
    ui: UiState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    isSettingsVisible: Boolean,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val indicatorShape = nbControlShape(16.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasMini && active != null) {
            CompactMiniPlayerBar(
                vm = vm,
                ui = ui,
                story = active,
                smooth = smooth,
                onMiniBounds = onMiniBounds,
                modifier = Modifier.padding(bottom = if (isSettingsVisible) 10.dp else 8.dp),
            )
        }

        DockBarVisibility(visible = !isSettingsVisible, smooth = smooth) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nbDockedBarSurface(containerColor = cs.surfaceContainer)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .height(80.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FOUR_ALL_TABS.forEach { item ->
                        val selected = currentTab == item.tab
                        val indicatorColor by animateColorAsState(
                            targetValue = if (selected) cs.secondaryContainer else Color.Transparent,
                            animationSpec = if (smooth) tween(Motion.StateChangeMs) else snap(),
                            label = "m3StdIndicator",
                        )
                        val iconColor = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant
                        val labelColor = if (selected) cs.onSurface else cs.onSurfaceVariant
                        val interaction = remember { MutableInteractionSource() }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(
                                    selected = selected,
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        haptics.tick()
                                        onSelectTab(item.tab)
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 32.dp)
                                    .clip(indicatorShape)
                                    .background(indicatorColor)
                                    .indication(interaction, ripple()),
                                contentAlignment = Alignment.Center,
                            ) {
                                DockTabIcon(
                                    item = item,
                                    selected = selected,
                                    tint = iconColor,
                                    iconSize = 21.dp,
                                    scaleOnSelect = 1.04f,
                                    smooth = smooth,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = item.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/* =========================================================================
   SHARED HELPERS (CompactMiniPlayerBar, AddMenuPopup, DockTabIcon, Gestures)
   ========================================================================= */
@Composable
private fun CompactMiniPlayerBar(
    vm: PlayerViewModel,
    ui: UiState,
    story: Story,
    smooth: Boolean,
    onMiniBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val gesture = rememberMiniGestureState()
    val shape = nbCardShape(18.dp)

    Box(
        modifier = modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 420.dp)
            .onGloballyPositioned {
                if (gesture.offsetX.value == 0f && gesture.offsetY.value == 0f) {
                    onMiniBounds(it.boundsInWindow())
                }
            }
            .graphicsLayer {
                val dx = gesture.offsetX.value
                val dy = gesture.offsetY.value
                translationX = dx
                translationY = dy
                alpha = if (dy > 0f) (1f - dy / (size.height * 2.2f)).coerceIn(0.2f, 1f) else 1f
            }
            .miniDockGestures(
                gesture = gesture,
                hasPrevChapter = ui.playback.hasPrevious,
                hasNextChapter = ui.playback.hasNext,
                onExpand = { vm.openPlayer(story) },
                onDismiss = { vm.hideMiniPlayer() },
                onPrevChapter = { vm.prevChapter() },
                onNextChapter = { vm.nextChapter() },
            )
            .nbCardSurface(
                shape = shape,
                elevated = true,
                containerColor = cs.surfaceContainerHigh,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .noGrayClick { vm.openPlayer(story) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CoverArt(
                colorHex = story.color,
                imageUrl = story.coverUrl,
                modifier = Modifier.size(36.dp),
                corner = 18.dp,
                sizeHintPx = 128,
                fallbackKey = story.id,
                shape = CircleShape,
            )

            Column(Modifier.weight(1f)) {
                Text(
                    text = story.title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val chapterLabel = ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" }
                if (smooth) {
                    Crossfade(
                        targetState = chapterLabel,
                        animationSpec = tween(Motion.ContentChangeMs, easing = Motion.EnterEasing),
                        label = "compactMiniChapter",
                    ) { label ->
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = chapterLabel,
                        fontSize = 11.5.sp,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val playShape = nbControlShape(50.dp)
            val playInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .pressScale(playInteraction)
                    .nbPillButtonSurface(containerColor = cs.primary, shape = playShape)
                    .clip(playShape)
                    .selectable(
                        selected = ui.isPlaying,
                        interactionSource = playInteraction,
                        indication = ripple(color = cs.onPrimary),
                        onClick = { vm.togglePlay() },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (ui.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = cs.onPrimary,
                    )
                } else {
                    Icon(
                        imageVector = if (ui.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (ui.isPlaying) "Tạm dừng" else "Phát",
                        tint = cs.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AddFabButton(
    expanded: Boolean,
    size: Dp,
    smooth: Boolean,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    borderColor: Color? = null,
    shape: Shape = nbControlShape(50.dp),
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = if (smooth) Motion.TabIconSpring else snap(),
        label = "addFabRotation",
    )
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(size)
            .pressScale(interaction, down = 0.92f)
            .nbPillButtonSurface(
                containerColor = containerColor,
                borderColor = borderColor,
                shape = shape,
            )
            .then(
                if (borderColor != null) Modifier.border(4.dp, borderColor, shape) else Modifier,
            )
            .clip(shape)
            .selectable(
                selected = expanded,
                interactionSource = interaction,
                indication = ripple(color = contentColor),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = "Thêm truyện mới" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer { rotationZ = rotation },
        )
    }
}

@Composable
private fun AddMenuPopup(
    expanded: Boolean,
    alignEnd: Boolean,
    smooth: Boolean,
    onDismiss: () -> Unit,
    onImportEpub: () -> Unit,
    onOpenPaste: () -> Unit,
) {
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = expanded
    if (!visibleState.currentState && !visibleState.targetState) return

    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val gapPx = with(density) { 12.dp.roundToPx() }
    val edgePx = with(density) { 12.dp.roundToPx() }
    val positionProvider = remember(alignEnd, gapPx, edgePx) {
        AboveAnchorPositionProvider(alignEnd = alignEnd, verticalGapPx = gapPx, edgePaddingPx = edgePx)
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = if (smooth) {
                scaleIn(
                    initialScale = 0.90f,
                    animationSpec = tween(Motion.NavFadeInMs, easing = Motion.EnterEasing),
                ) + fadeIn(tween(Motion.NavFadeInMs))
            } else {
                fadeIn(snap())
            },
            exit = if (smooth) {
                scaleOut(
                    targetScale = 0.92f,
                    animationSpec = tween(150, easing = Motion.ExitEasing),
                ) + fadeOut(tween(150))
            } else {
                fadeOut(snap())
            },
        ) {
            val cardShape = nbCardShape(24.dp)
            val rowShape = nbCardShape(18.dp)
            val iconShape = nbControlShape(12.dp)

            Column(
                modifier = Modifier
                    .width(242.dp)
                    .nbCardSurface(
                        shape = cardShape,
                        elevated = true,
                        containerColor = cs.surfaceContainerHigh,
                    )
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AddMenuRow(
                    title = "Nhập tệp EPUB",
                    subtitle = "Mở sách .epub từ máy",
                    icon = Icons.Outlined.AutoStories,
                    iconBg = cs.primaryContainer,
                    iconTint = cs.onPrimaryContainer,
                    rowShape = rowShape,
                    iconShape = iconShape,
                    onClick = {
                        haptics.tap()
                        onImportEpub()
                    },
                )
                AddMenuRow(
                    title = "Thêm từ liên kết",
                    subtitle = "Dán URL truyện web",
                    icon = Icons.Outlined.Link,
                    iconBg = cs.secondaryContainer,
                    iconTint = cs.onSecondaryContainer,
                    rowShape = rowShape,
                    iconShape = iconShape,
                    onClick = {
                        haptics.tap()
                        onOpenPaste()
                    },
                )
            }
        }
    }
}

@Composable
private fun AddMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    rowShape: Shape,
    iconShape: Shape,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .nbCardSurface(
                shape = rowShape,
                elevated = false,
                containerColor = cs.surfaceContainerLow,
            )
            .clip(rowShape)
            .noGrayClick(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .nbPillButtonSurface(containerColor = iconBg, shape = iconShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private class AboveAnchorPositionProvider(
    private val alignEnd: Boolean,
    private val verticalGapPx: Int,
    private val edgePaddingPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val rawX = if (alignEnd) {
            anchorBounds.right - popupContentSize.width
        } else {
            anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
        }
        val maxX = (windowSize.width - popupContentSize.width - edgePaddingPx).coerceAtLeast(edgePaddingPx)
        val x = rawX.coerceIn(edgePaddingPx, maxX)
        val y = (anchorBounds.top - popupContentSize.height - verticalGapPx).coerceAtLeast(edgePaddingPx)
        return IntOffset(x, y)
    }
}

@Composable
private fun DockTabIcon(
    item: DockTabItem,
    selected: Boolean,
    tint: Color,
    iconSize: Dp = 21.dp,
    scaleOnSelect: Float = 1.08f,
    smooth: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) scaleOnSelect else 1f,
        animationSpec = if (smooth) Motion.TabIconSpring else snap(),
        label = "dockIconScale",
    )
    val blend by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (smooth) tween(Motion.QuickFadeMs, easing = Motion.EnterEasing) else snap(),
        label = "dockIconBlend",
    )
    Box(modifier = modifier.size(iconSize), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = item.unselectedIcon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    alpha = 1f - blend
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Icon(
            imageVector = item.selectedIcon,
            contentDescription = item.label,
            tint = tint,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    alpha = blend
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
    }
}

@Composable
private fun DockBarVisibility(
    visible: Boolean,
    smooth: Boolean,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = if (smooth) {
            slideInVertically(tween(Motion.NavEnterMs, easing = Motion.EnterEasing)) { it } +
                fadeIn(tween(Motion.NavFadeInMs, easing = Motion.EnterEasing)) +
                expandVertically(tween(Motion.NavEnterMs, easing = Motion.EnterEasing), expandFrom = Alignment.Bottom)
        } else {
            fadeIn(snap())
        },
        exit = if (smooth) {
            slideOutVertically(tween(Motion.NavExitMs, easing = Motion.ExitEasing)) { it } +
                fadeOut(tween(Motion.NavFadeOutMs, easing = Motion.ExitEasing)) +
                shrinkVertically(tween(Motion.NavExitMs, easing = Motion.ExitEasing), shrinkTowards = Alignment.Bottom)
        } else {
            fadeOut(snap())
        },
    ) {
        content()
    }
}

@Composable
private fun LiveCircularProgressRing(
    vm: PlayerViewModel,
    trackColor: Color,
    progressColor: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val liveProgress by vm.progressUi.collectAsStateSafe()
    Canvas(modifier) {
        val ringPx = strokeWidth.toPx()
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = ringPx, cap = StrokeCap.Round),
        )
        val progress = liveProgress.progress.coerceIn(0f, 1f)
        if (progress > 0f) {
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = ringPx, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun Modifier.nbDockedBarSurface(containerColor: Color): Modifier {
    val config = LocalUiStyleConfig.current
    val cs = MaterialTheme.colorScheme
    return when (config.style) {
        UiStyle.AQUAMORPHIC -> {
            val bg = when {
                !config.isDark -> Color.White.copy(alpha = 0.94f)
                config.amoledDark -> UiStyleColors.Aquamorphic.AmoledCard
                else -> UiStyleColors.Aquamorphic.DarkCard
            }
            val stroke = if (config.isDark) {
                Color.White.copy(alpha = 0.08f)
            } else {
                UiStyleColors.Aquamorphic.LightBorder.copy(alpha = 0.06f)
            }
            drawBehind {
                drawRect(bg)
                drawLine(stroke, Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
        }

        UiStyle.MD3 -> {
            val stroke = cs.outlineVariant.copy(alpha = 0.45f)
            drawBehind {
                drawRect(containerColor)
                drawLine(stroke, Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
        }

        UiStyle.MINIMALIST -> {
            drawBehind {
                drawRect(containerColor)
            }
        }
    }
}

/**
 * 4-direction axis-locked mini-player gestures matching MiniGestures.kt physics:
 * - Drag UP -> expand full Player
 * - Drag DOWN -> dismiss mini-player (keeps audio playing)
 * - Drag RIGHT / LEFT -> previous / next chapter (hard wall when unavailable)
 */
@Composable
private fun Modifier.miniDockGestures(
    gesture: MiniGestureState,
    hasPrevChapter: Boolean,
    hasNextChapter: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val canPrev by rememberUpdatedState(hasPrevChapter)
    val canNext by rememberUpdatedState(hasNextChapter)
    val expand by rememberUpdatedState(onExpand)
    val dismiss by rememberUpdatedState(onDismiss)
    val prevChapter by rememberUpdatedState(onPrevChapter)
    val nextChapter by rememberUpdatedState(onNextChapter)

    return pointerInput(Unit) {
        val tracker = VelocityTracker()
        var axis = 0
        var dxAcc = 0f
        var dyAcc = 0f
        var totX = 0f
        var totY = 0f
        var tickedY = false
        var lockSlop = 0f
        var swipeX = 0f
        var minDist = 0f
        var expandUp = 0f
        var dismissDown = 0f

        detectDragGestures(
            onDragStart = {
                tracker.resetTracking()
                axis = 0
                dxAcc = 0f
                dyAcc = 0f
                totX = 0f
                totY = 0f
                tickedY = false
                lockSlop = MINI_LOCK_DP.toPx()
                swipeX = MINI_SWIPE_X_DP.toPx()
                minDist = MINI_MIN_DIST_DP.toPx()
                expandUp = MINI_EXPAND_UP_DP.toPx()
                dismissDown = MINI_DISMISS_DOWN_DP.toPx()
            },
            onDragCancel = {
                axis = 0
                scope.launch { gesture.settleX() }
                scope.launch { gesture.settleY() }
            },
            onDragEnd = {
                val velocity = tracker.calculateVelocity()
                val lockedAxis = axis
                axis = 0

                if (lockedAxis == 1) {
                    val far = abs(dxAcc) >= swipeX
                    val flick = abs(dxAcc) >= minDist && abs(velocity.x) >= MINI_FLICK_X
                    val dir = if (!far && !flick) 0 else if (dxAcc > 0f) 1 else -1
                    val allowed = (dir == 1 && canPrev) || (dir == -1 && canNext)
                    if (allowed) {
                        haptics.tick()
                        if (dir == 1) prevChapter() else nextChapter()
                    }
                    scope.launch { gesture.settleX() }
                } else if (lockedAxis == 2) {
                    when {
                        dyAcc < -expandUp || (dyAcc < -minDist && velocity.y < -MINI_FLICK_Y) -> {
                            haptics.tick()
                            expand()
                            scope.launch { gesture.settleY() }
                        }

                        dyAcc > dismissDown || (dyAcc > minDist && velocity.y > MINI_FLICK_Y) -> {
                            haptics.tick()
                            dismiss()
                            scope.launch { gesture.resetNow() }
                        }

                        else -> {
                            scope.launch { gesture.settleY() }
                        }
                    }
                }
            },
        ) { change, amount ->
            change.consume()
            tracker.addPosition(change.uptimeMillis, change.position)
            totX += amount.x
            totY += amount.y

            if (axis == 0 && (abs(totX) >= lockSlop || abs(totY) >= lockSlop)) {
                if (abs(totX) >= abs(totY)) {
                    axis = 1
                    val preX = totX - amount.x
                    if ((preX > 0f && canPrev) || (preX < 0f && canNext)) dxAcc = preX
                } else {
                    axis = 2
                    dyAcc = totY - amount.y
                }
            }

            if (axis == 1) {
                val usable = if (amount.x > 0f) canPrev else canNext
                if (usable) {
                    dxAcc += amount.x
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        gesture.offsetX.snapTo(dxAcc)
                    }
                }
            } else if (axis == 2) {
                dyAcc += amount.y
                if (!tickedY && (dyAcc <= -expandUp || dyAcc >= dismissDown)) {
                    haptics.tick()
                    tickedY = true
                } else if (tickedY && dyAcc > -expandUp * 0.7f && dyAcc < dismissDown * 0.7f) {
                    tickedY = false
                }
                val visualY = if (dyAcc < 0f) {
                    dyAcc.coerceAtLeast(-56.dp.toPx())
                } else {
                    (dyAcc * 0.85f).coerceAtMost(96.dp.toPx())
                }
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    gesture.offsetY.snapTo(visualY)
                }
            }
        }
    }
}

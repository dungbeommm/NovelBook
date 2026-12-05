package com.novel.book.app.presentation.components
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawWithCache
import kotlin.math.sin
import kotlin.math.PI
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawWithContent

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.model.Story
import com.novel.book.app.model.Tab
import com.novel.book.app.model.TaskbarStyle
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.PlayerMorphState
import com.novel.book.app.presentation.motion.WaterDropTabBar
import com.novel.book.app.presentation.motion.miniPlayerGestures
import com.novel.book.app.presentation.motion.pressScale
import com.novel.book.app.presentation.motion.rampF
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.motion.rememberMiniGestureState
import android.os.Build
import com.novel.book.app.presentation.theme.LocalLiquidBackdrop
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.nbLiquidGlassBackdrop
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Returns the bottom content padding (in dp) each main tab page should reserve
 * so scrollable lists clear the active [TaskbarStyle] and optional mini-player.
 */
fun dockBottomInsetDp(taskbarStyle: TaskbarStyle, hasMiniPlayer: Boolean): Int = when (taskbarStyle) {
    TaskbarStyle.FLOATING_PILL -> if (hasMiniPlayer) 192 else 104
    TaskbarStyle.PILL_CD -> 100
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
private val THREE_MAIN_TABS = listOf(TAB_HOME, TAB_LIBRARY, TAB_SEARCH)
private val MINI_EQ_OFFSETS = floatArrayOf(0f, 1.9f, 3.6f)

/**
 * Clean, opaque M3 Expressive floating dock surface with crisp elevation shadow and
 * subtle hairline border — eliminates muddy text/cover bleed-through behind the bar.
 */
@Composable
private fun Modifier.dockCapsuleSurface(
    shape: Shape,
    containerColor: Color,
    elevation: Dp = 0.dp,
): Modifier {
    val config = LocalUiStyleConfig.current
    val backdrop = LocalLiquidBackdrop.current
    val isDark = config.isDark
    val hasBlur = backdrop != null && config.appBlurDp > 0 && Build.VERSION.SDK_INT >= 31
    return if (hasBlur) {
        this.nbLiquidGlassBackdrop(
            shape = shape,
            tint = containerColor.copy(alpha = if (isDark) 0.74f else 0.78f),
            blurRadius = config.appBlurDp.dp,
        )
    } else {
        this.background(containerColor, shape)
    }
}

/**
 * Subtle liquid-glass specular sheen gliding along the top edge above the active tab.
 * Read strictly in draw-phase (`drawWithContent`) for 0 recompositions at 120 Hz.
 */
@Composable
private fun Modifier.specularTabTopSheen(
    itemCount: Int,
    positionProvider: () -> Float,
    enabled: Boolean,
): Modifier {
    val config = LocalUiStyleConfig.current
    val backdrop = LocalLiquidBackdrop.current
    val hasBlur = enabled && backdrop != null && config.appBlurDp > 0 && Build.VERSION.SDK_INT >= 31
    if (!hasBlur || itemCount <= 0) return this
    val sheenColor = if (config.isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.82f)
    return this.drawWithCache {
        val w = size.width
        val span = if (w > 0f) (w / itemCount) * 0.72f else 1f
        val yPx = 1.dp.toPx()
        val strokePx = 1.5.dp.toPx()
        val sheenBrush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, sheenColor, Color.Transparent),
            startX = 0f,
            endX = span,
        )
        onDrawWithContent {
            drawContent()
            if (w > 0f) {
                val pos = positionProvider().coerceIn(0f, (itemCount - 1).toFloat())
                val centerX = w * (pos + 0.5f) / itemCount
                translate(left = centerX - span / 2f) {
                    drawLine(
                        brush = sheenBrush,
                        start = Offset(0f, yPx),
                        end = Offset(span, yPx),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/**
 * Unified adaptive bottom navigation dock & mini-player supporting [TaskbarStyle.FLOATING_PILL]
 * and [TaskbarStyle.PILL_CD] with:
 *  - Soft bottom atmospheric scrim so scrolling content never clashes behind the dock
 *  - Clean opaque M3 Expressive capsule surfaces (zero muddy bleed-through)
 *  - Zero-recomposition 120 Hz indicator & CD rotation
 *  - Direct 1:1 [PlayerMorphState] interactive drag-to-expand gestures
 */
@Composable
fun NbFloatingDock(
    vm: PlayerViewModel,
    ui: UiState,
    morph: PlayerMorphState,
    currentTab: Tab,
    pagerOffsetProvider: () -> Float,
    isSettingsVisible: Boolean,
    onSelectTab: (Tab) -> Unit,
    onOpenEpubPicker: () -> Unit,
    onMiniBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val smooth = styleConfig.smoothAnimations && ui.smoothAnimations
    val active = ui.activeStory
    val hasMini = active != null &&
        active.id != placeholderStory.id &&
        ui.hiddenMiniPlayerStoryId != active.id

    val cfg = LocalConfiguration.current
    val uiScale = remember(cfg.screenWidthDp, cfg.screenHeightDp) {
        (((cfg.screenWidthDp / 411f) + (cfg.screenHeightDp / 891f)) / 2f).coerceIn(0.9f, 1.25f)
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        when (ui.taskbarStyle) {
            TaskbarStyle.FLOATING_PILL -> FloatingPillDock(
                vm = vm,
                ui = ui,
                morph = morph,
                active = active,
                hasMini = hasMini,
                currentTab = currentTab,
                pagerOffsetProvider = pagerOffsetProvider,
                isSettingsVisible = isSettingsVisible,
                uiScale = uiScale,
                smooth = smooth,
                onSelectTab = onSelectTab,
                onMiniBounds = onMiniBounds,
            )

            TaskbarStyle.PILL_CD -> PillCdDock(
                vm = vm,
                ui = ui,
                morph = morph,
                active = active,
                hasMini = hasMini,
                currentTab = currentTab,
                pagerOffsetProvider = pagerOffsetProvider,
                isSettingsVisible = isSettingsVisible,
                smooth = smooth,
                onSelectTab = onSelectTab,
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
    morph: PlayerMorphState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    pagerOffsetProvider: () -> Float,
    isSettingsVisible: Boolean,
    uiScale: Float,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val bigCorner = if (hasMini) 32.dp else 30.dp
    val linkCorner by animateDpAsState(
        targetValue = if (hasMini && !isSettingsVisible) 16.dp else bigCorner,
        animationSpec = Motion.spatialDp(smooth),
        label = "floatingDockLinkCorner",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 12.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = hasMini && active != null,
            enter = Motion.expandFadeEnter(smooth = smooth, expandFrom = Alignment.Bottom),
            exit = Motion.shrinkFadeExit(smooth = smooth, shrinkTowards = Alignment.Bottom),
        ) {
            if (active != null) {
                LinkedFullMiniPlayer(
                    vm = vm,
                    ui = ui,
                    morph = morph,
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
                if (hasMini) Spacer(Modifier.height(6.dp))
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
                        .fillMaxWidth(0.88f)
                        .widthIn(max = 420.dp)
                        .dockCapsuleSurface(
                            shape = dockShape,
                            containerColor = cs.surfaceContainerHigh,
                            elevation = 0.dp,
                        )
                        .clip(dockShape)
                        .specularTabTopSheen(
                            itemCount = THREE_MAIN_TABS.size,
                            positionProvider = pagerOffsetProvider,
                            enabled = smooth,
                        ),
                ) {
                    val styleConfig = LocalUiStyleConfig.current
                    val mornyePillColor = if (styleConfig.isDark) {
                        Color.White.copy(alpha = 0.16f)
                    } else {
                        Color.White.copy(alpha = 0.78f)
                    }
                    WaterDropTabBar(
                        itemCount = THREE_MAIN_TABS.size,
                        selectedIndex = THREE_MAIN_TABS.indexOfFirst { it.tab == currentTab },
                        positionProvider = pagerOffsetProvider,
                        blobColor = if (styleConfig.isMornye) mornyePillColor else cs.secondaryContainer,
                        blobWidth = 64.dp * uiScale,
                        blobHeight = 34.dp * uiScale,
                        blobTopOffset = 2.dp,
                        blobShape = nbControlShape(50.dp),
                        smoothAnimations = smooth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp * uiScale),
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
    val styleConfig = LocalUiStyleConfig.current
    val haptics = rememberHaptics()
    val fg by animateColorAsState(
        targetValue = when {
            !selected -> cs.onSurfaceVariant
            styleConfig.isMornye -> cs.primary
            else -> cs.onSecondaryContainer
        },
        animationSpec = Motion.effectsColor(smooth),
        label = "waterDropTabFg",
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            !selected -> cs.onSurfaceVariant
            styleConfig.isMornye -> cs.primary
            else -> cs.onSurface
        },
        animationSpec = Motion.effectsColor(smooth),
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
                .size(width = 64.dp * scale, height = 34.dp * scale)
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
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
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
    morph: PlayerMorphState,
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
            .fillMaxWidth(0.88f)
            .widthIn(max = 420.dp)
            .padding(top = 4.dp)
            .onGloballyPositioned {
                if (morph.progress < 0.02f &&
                    gesture.offsetX.value == 0f &&
                    gesture.offsetY.value == 0f
                ) {
                    onMiniBounds(it.boundsInWindow())
                }
            }
            .graphicsLayer {
                val f = morph.progress.coerceIn(0f, 1f)
                val dx = gesture.offsetX.value
                val dy = gesture.offsetY.value
                translationX = dx
                translationY = dy
                val dropFade = if (dy > 0f) (1f - dy / (size.height * 2.1f)).coerceIn(0.18f, 1f) else 1f
                alpha = (1f - rampF(f, 0.02f, 0.18f)) * dropFade
                val s = (1f - 0.04f * f) * (1f - 0.05f * (1f - dropFade))
                scaleX = s
                scaleY = s
            }
            .miniPlayerGestures(
                morph = morph,
                gesture = gesture,
                hasPrevChapter = ui.playback.hasPrevious,
                hasNextChapter = ui.playback.hasNext,
                onExpand = { vm.openPlayer(story) },
                onDismiss = { vm.hideMiniPlayer() },
                onPrevChapter = { vm.prevChapter() },
                onNextChapter = { vm.nextChapter() },
            )
            .dockCapsuleSurface(
                shape = shape,
                containerColor = cs.surfaceContainerHigh,
                elevation = 10.dp,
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
            Box(Modifier.size(56.dp * scale), contentAlignment = Alignment.Center) {
                LiveCircularProgressRing(vm, cs.surfaceVariant, cs.primary, strokeWidth = 3.5.dp)
                CoverArt(
                    colorHex = story.color,
                    imageUrl = story.coverUrl,
                    modifier = Modifier.size(46.dp * scale),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    MiniEqualizerBars(
                        isPlaying = ui.isPlaying,
                        color = if (ui.isPlaying) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.45f),
                        smooth = smooth,
                    )
                    AnimatedContent(
                        targetState = chapterLabel,
                        modifier = Modifier.weight(1f),
                        transitionSpec = {
                            ContentTransform(
                                Motion.overlayScaleFadeEnter(smooth),
                                Motion.overlayScaleFadeExit(smooth),
                            )
                        },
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
                    .size(50.dp * scale)
                    .pressScale(playInteraction, down = 0.93f)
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
                } else {
                    AnimatedContent(
                        targetState = ui.isPlaying,
                        transitionSpec = { Motion.playPauseIconTransition(smooth) },
                        label = "linkedMiniPlayIcon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playing) "Tạm dừng" else "Phát",
                            tint = cs.onPrimary,
                            modifier = Modifier.size(26.dp * scale),
                        )
                    }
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
   STYLE 2: PILL_CD (Left 3-tab crisp M3 pill + Right 64dp Rotating CD)
   ========================================================================= */
@Composable
private fun PillCdDock(
    vm: PlayerViewModel,
    ui: UiState,
    morph: PlayerMorphState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    pagerOffsetProvider: () -> Float,
    isSettingsVisible: Boolean,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val cdGesture = rememberMiniGestureState()

    val barHeight = 64.dp
    val outerShape = CircleShape
    val pillShape = CircleShape

    // Zero-recomposition CD rotation: Animatable read ONLY inside graphicsLayer { rotationZ }.
    val cdRotation = remember { Animatable(0f) }
    LaunchedEffect(ui.isPlaying, smooth) {
        if (!ui.isPlaying || !smooth) {
            cdRotation.stop()
            return@LaunchedEffect
        }
        val cycleMs = 9_000
        while (isActive) {
            val current = cdRotation.value % 360f
            cdRotation.snapTo(current)
            val remaining = ((360f - current) / 360f).coerceIn(0.01f, 1f)
            val durationMs = (cycleMs * remaining).roundToInt().coerceAtLeast(32)
            cdRotation.animateTo(
                targetValue = 360f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
            cdRotation.snapTo(0f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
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
                enter = Motion.dockSlideEnter(smooth),
                exit = Motion.dockSlideExit(smooth),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .dockCapsuleSurface(
                            shape = outerShape,
                            containerColor = cs.surfaceContainerHigh,
                            elevation = 0.dp,
                        )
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
                                        val continuous = pagerOffsetProvider().coerceIn(0f, 2f)
                                        translationX = (barWidthPx / 3f) * continuous
                                        if (smooth) {
                                            val frac = continuous - floor(continuous)
                                            val midDist = (1f - abs(frac - 0.5f) * 2f).coerceIn(0f, 1f)
                                            scaleX = 1f + 0.12f * midDist
                                            scaleY = 1f - 0.04f * midDist
                                        }
                                    }
                                    .background(
                                        color = if (LocalUiStyleConfig.current.isMornye) {
                                            if (LocalUiStyleConfig.current.isDark) Color.White.copy(alpha = 0.16f)
                                            else Color.White.copy(alpha = 0.78f)
                                        } else {
                                            cs.secondaryContainer
                                        },
                                        shape = pillShape,
                                    ),
                            )
                        }

                        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            THREE_MAIN_TABS.forEach { item ->
                                val selected = currentTab == item.tab
                                val isMornye = LocalUiStyleConfig.current.isMornye
                                val fg by animateColorAsState(
                                    targetValue = when {
                                        !selected -> cs.onSurfaceVariant
                                        isMornye -> cs.primary
                                        else -> cs.onSecondaryContainer
                                    },
                                    animationSpec = Motion.effectsColor(smooth),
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
                                        iconSize = 21.dp,
                                        scaleOnSelect = 1.07f,
                                        smooth = smooth,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.label,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        lineHeight = 13.sp,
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
                enter = Motion.overlayScaleFadeEnter(smooth),
                exit = Motion.overlayScaleFadeExit(smooth),
            ) {
                val hasActiveStory = active != null && active.id != placeholderStory.id
                val cdScale by animateFloatAsState(
                    targetValue = if (ui.isPlaying) 1.0f else 0.96f,
                    animationSpec = Motion.spatialFloat(smooth),
                    label = "pillCdPlayScale",
                )
                val cdShape = CircleShape
                Box(
                    modifier = Modifier
                        .size(barHeight)
                        .onGloballyPositioned {
                            if (morph.progress < 0.02f &&
                                cdGesture.offsetX.value == 0f &&
                                cdGesture.offsetY.value == 0f
                            ) {
                                onMiniBounds(it.boundsInWindow())
                            }
                        }
                        .graphicsLayer {
                            translationX = cdGesture.offsetX.value
                            translationY = cdGesture.offsetY.value
                            scaleX = cdScale
                            scaleY = cdScale
                        }
                        .miniPlayerGestures(
                            morph = morph,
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
                        .dockCapsuleSurface(
                            shape = cdShape,
                            containerColor = cs.surfaceContainerHigh,
                            elevation = 10.dp,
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
                                "Mở tủ sách"
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (hasMini) {
                        LiveCircularProgressRing(
                            vm = vm,
                            trackColor = cs.outlineVariant.copy(alpha = 0.35f),
                            progressColor = cs.primary,
                            strokeWidth = 2.8.dp,
                            modifier = Modifier.fillMaxSize().padding(3.dp),
                        )
                    } else {
                        Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                            drawArc(
                                color = cs.primary.copy(alpha = 0.24f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .graphicsLayer {
                                if (hasActiveStory) rotationZ = cdRotation.value
                            }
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
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(cs.surfaceContainerHigh)
                                    .border(2.dp, cs.outlineVariant.copy(alpha = 0.66f), CircleShape),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(cs.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Headphones,
                                    contentDescription = null,
                                    tint = cs.onPrimaryContainer,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockTabIcon(
    item: DockTabItem,
    selected: Boolean,
    tint: Color,
    iconSize: Dp = 21.dp,
    scaleOnSelect: Float = 1.09f,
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
        animationSpec = Motion.effectsFastFloat(smooth),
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
        enter = Motion.dockSlideEnter(smooth),
        exit = Motion.dockSlideExit(smooth),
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
    val density = LocalDensity.current
    val stroke = remember(density, strokeWidth) {
        Stroke(width = with(density) { strokeWidth.toPx() }, cap = StrokeCap.Round)
    }
    Canvas(modifier) {
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            style = stroke,
        )
        val progress = liveProgress.progress.coerceIn(0f, 1f)
        if (progress > 0f) {
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = stroke,
            )
        }
    }
}

/**
 * Ultra-compact 3-bar live equalizer drawn strictly in draw-phase (0 recompositions/frame).
 * Smoothly settles into 3 resting dots when paused or reduced-motion is enabled.
 */
@Composable
private fun MiniEqualizerBars(
    isPlaying: Boolean,
    color: Color,
    smooth: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = remember { Animatable(0f) }
    val energy by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = Motion.effectsFloat(smooth),
        label = "miniEqEnergy",
    )
    LaunchedEffect(isPlaying, smooth) {
        if (!isPlaying || !smooth) {
            phase.stop()
            return@LaunchedEffect
        }
        val twoPi = (2.0 * PI).toFloat()
        while (isActive) {
            val current = phase.value % twoPi
            phase.snapTo(current)
            val remaining = ((twoPi - current) / twoPi).coerceIn(0.01f, 1f)
            val durationMs = (1_100f * remaining).roundToInt().coerceAtLeast(24)
            phase.animateTo(
                targetValue = twoPi,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
            phase.snapTo(0f)
        }
    }

    Canvas(modifier.size(width = 13.dp, height = 11.dp)) {
        val barCount = 3
        val gap = 2.dp.toPx()
        val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1.5f)
        val radius = CornerRadius(barW / 2f)
        val minH = barW
        val maxH = size.height
        val t = phase.value
        val offsets = MINI_EQ_OFFSETS

        for (i in 0 until barCount) {
            val wave = if (smooth) {
                (0.5f + 0.5f * sin(t + offsets[i]))
            } else {
                if (i == 1) 0.9f else 0.55f
            }
            val barH = minH + (maxH - minH) * (0.22f + 0.78f * wave) * energy
            val x = i * (barW + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, size.height - barH),
                size = Size(barW, barH),
                cornerRadius = radius,
            )
        }
    }
}

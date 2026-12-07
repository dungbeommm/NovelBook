package com.novel.book.app.presentation.components
import androidx.compose.ui.geometry.Size
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
import com.novel.book.app.presentation.motion.miniPlayerGestures
import com.novel.book.app.presentation.motion.pressScale
import com.novel.book.app.presentation.motion.rampF
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.motion.rememberMiniGestureState
import android.os.Build
import com.novel.book.app.presentation.theme.LocalLiquidBackdrop
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.nbLiquidGlassBackdrop
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

/**
 * Returns the bottom content padding (in dp) each main tab page should reserve
 * so scrollable lists clear the active [TaskbarStyle] and optional mini-player.
 */
fun dockBottomInsetDp(taskbarStyle: TaskbarStyle, hasMiniPlayer: Boolean): Int = when (taskbarStyle) {
    TaskbarStyle.FLOATING_PILL -> if (hasMiniPlayer) 156 else 78
    TaskbarStyle.PILL_CD -> 90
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
private val FLOATING_TABS = THREE_MAIN_TABS + TAB_SETTINGS

/** Uses the reader backdrop when blur is enabled or a solid surface otherwise. */
@Composable
private fun Modifier.dockCapsuleSurface(
    shape: Shape,
    containerColor: Color,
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

/** Floating Miuix navigation with mini-player or rotating-cover controls. */
@Composable
fun NbFloatingDock(
    vm: PlayerViewModel,
    ui: UiState,
    morph: PlayerMorphState,
    currentTab: Tab,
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
                isSettingsVisible = isSettingsVisible,
                smooth = smooth,
                onSelectTab = onSelectTab,
                onMiniBounds = onMiniBounds,
            )
        }
    }
}

/* =========================================================================
   STYLE 1: FLOATING_PILL (Linked MiniPlayer + Miuix navigation)
   ========================================================================= */
@Composable
private fun FloatingPillDock(
    vm: PlayerViewModel,
    ui: UiState,
    morph: PlayerMorphState,
    active: Story?,
    hasMini: Boolean,
    currentTab: Tab,
    uiScale: Float,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val pillShape = RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 8.dp),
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
                    shape = pillShape,
                    smooth = smooth,
                    onMiniBounds = onMiniBounds,
                )
            }
        }

        if (hasMini) Spacer(Modifier.height(5.dp))
        ReaderNavigationBar(
            currentTab = currentTab,
            tabs = FLOATING_TABS,
            smooth = smooth,
            onSelectTab = onSelectTab,
            modifier = Modifier.padding(horizontal = 18.dp).widthIn(max = 356.dp).fillMaxWidth(),
        )
    }
}

@Composable
private fun ReaderNavigationBar(
    currentTab: Tab,
    tabs: List<DockTabItem>,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val colors = MiuixTheme.colorScheme
    val dark = LocalUiStyleConfig.current.isDark
    val shape = CircleShape
    val selectedIndex = tabs.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0)
    val selectionPosition = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (smooth) Motion.SelectionSpring else snap(),
        label = "navigationSelection",
    )
    BoxWithConstraints(
        modifier = modifier
            .height(54.dp)
            .shadow(7.dp, shape, clip = false)
            .dockCapsuleSurface(shape, colors.surfaceContainer)
            .border(1.dp, colors.dividerLine.copy(alpha = if (dark) 0.62f else 0.28f), shape)
            .clip(shape)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        val slotWidth = maxWidth / tabs.size
        Box(
            Modifier
                .offset { IntOffset((slotWidth.toPx() * selectionPosition.value).roundToInt(), 0) }
                .width(slotWidth)
                .height(48.dp)
                .padding(horizontal = 2.dp, vertical = 2.dp)
                .background(colors.onSurfaceContainer.copy(alpha = if (dark) 0.16f else 0.075f), shape),
        )
        Row(Modifier.fillMaxWidth()) {
            tabs.forEach { item ->
                val selected = currentTab == item.tab
                val tint = colors.onSurfaceContainer.copy(alpha = if (selected) 1f else 0.65f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(shape)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = {
                                if (!selected) {
                                    haptics.tick()
                                    onSelectTab(item.tab)
                                }
                            },
                        ),
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MiuixIcon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(19.dp),
                    )
                    MiuixText(
                        text = item.label,
                        color = tint,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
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
    val cs = MiuixTheme.colorScheme
    val gesture = rememberMiniGestureState()

    Box(
        modifier = Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth(0.94f)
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
                containerColor = cs.surfaceContainer,
            )
            .border(1.dp, cs.dividerLine.copy(alpha = 0.38f), shape)
            .clip(shape),
    ) {
        Column(
            Modifier.fillMaxWidth().noGrayClick { vm.openPlayer(story) },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(
                    story = story,
                    modifier = Modifier.size(44.dp * scale),
                    corner = 11.dp,
                    sizeHintPx = 128,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    MiuixText(
                        text = story.title,
                        style = MiuixTheme.textStyles.headline2,
                        color = cs.onSurfaceContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val chapterLabel = ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" }
                    AnimatedContent(
                        targetState = chapterLabel,
                        transitionSpec = {
                            ContentTransform(
                                Motion.overlayScaleFadeEnter(smooth),
                                Motion.overlayScaleFadeExit(smooth),
                            )
                        },
                        label = "linkedMiniChapter",
                    ) { label ->
                        MiuixText(
                            text = label,
                            style = MiuixTheme.textStyles.footnote2,
                            color = cs.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                MiuixIconButton(
                    onClick = vm::prevChapter,
                    enabled = ui.playback.hasPrevious,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        Icons.Filled.FastRewind,
                        "Chương trước",
                        tint = if (ui.playback.hasPrevious) cs.onSurfaceContainer else cs.disabledOnSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                MiuixIconButton(
                    onClick = vm::togglePlay,
                    modifier = Modifier.size(46.dp),
                    backgroundColor = cs.onSurfaceContainer.copy(alpha = 0.065f),
                    cornerRadius = 17.dp,
                ) {
                    if (ui.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = cs.onSurfaceContainer,
                        )
                    } else {
                        AnimatedContent(
                            targetState = ui.isPlaying,
                            transitionSpec = { Motion.playPauseIconTransition(smooth) },
                            label = "linkedMiniPlayIcon",
                        ) { playing ->
                            Icon(
                                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (playing) "Tạm dừng" else "Phát",
                                tint = cs.onSurfaceContainer,
                                modifier = Modifier.size(25.dp),
                            )
                        }
                    }
                }
                MiuixIconButton(
                    onClick = vm::nextChapter,
                    enabled = ui.playback.hasNext,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        Icons.Filled.FastForward,
                        "Chương sau",
                        tint = if (ui.playback.hasNext) cs.onSurfaceContainer else cs.disabledOnSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            val progress by vm.progressUi.collectAsStateSafe()
            Canvas(Modifier.fillMaxWidth().height(2.dp)) {
                drawRect(cs.primary.copy(alpha = 0.14f))
                drawRect(cs.primary, size = Size(size.width * progress.progress.coerceIn(0f, 1f), size.height))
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
    isSettingsVisible: Boolean,
    smooth: Boolean,
    onSelectTab: (Tab) -> Unit,
    onMiniBounds: (Rect) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val cdGesture = rememberMiniGestureState()

    val barHeight = 64.dp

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
                ReaderNavigationBar(
                    currentTab = currentTab,
                    tabs = THREE_MAIN_TABS,
                    smooth = smooth,
                    onSelectTab = onSelectTab,
                )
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

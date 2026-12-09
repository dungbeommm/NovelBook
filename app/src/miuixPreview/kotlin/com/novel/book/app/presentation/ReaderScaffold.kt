package com.novel.book.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.ReaderFloatingMiniPlayer
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.readerMiniPlayerCorner
import com.novel.book.app.presentation.components.miniPlayerInset
import com.novel.book.app.presentation.components.readerNavigationItems
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val landscapeShortcuts = listOf(
    GlassNavigationItem(ReaderIcons.Recent, "Nghe gần đây", "Nghe gần đây"),
)

private val glassNavigationItems = readerNavigationItems.map { (_, item) ->
    GlassNavigationItem(icon = item.icon, label = item.label, contentDescription = item.label)
}
internal val landscapeNavigationItems = glassNavigationItems +
    GlassNavigationItem(ReaderIcons.Search, "Tìm kiếm", "Tìm kiếm")

internal val LocalReaderNavigationRail = staticCompositionLocalOf<GlassNavigationRailState?> { null }

@Composable
internal fun ReaderScaffold(
    vm: PlayerViewModel,
    ui: UiState,
    pager: PagerState,
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val backdrop = rememberLayerBackdrop().takeIf { isRuntimeShaderSupported() && ui.appBlur > 0 }
    val wide = useReaderWideLayout()
    // The rail stays in window coordinates while the pager draws and moves adjacent pages.
    val railBackdrop = if (wide && backdrop != null) rememberLayerBackdrop(backgroundColor = colors.surface) else null
    val rail = rememberGlassNavigationRailState()
    val railPadding = remember(wide, rail) { ReaderRailPadding(wide, rail) }
    val searchOpen = ui.currentTab == Tab.SEARCH
    val toggleSearch = { if (searchOpen) vm.goBack() else vm.setTab(Tab.SEARCH) }
    val dockMaterial = GlassNavigationBarDefaults.material()
    val miniPlayerGlass = if (backdrop != null) {
        Modifier.glassPanel(
            backdrop = backdrop,
            shape = GlassShape(readerMiniPlayerCorner(wide)),
            material = dockMaterial,
            shading = false,
            stroke = GlassNavigationBarDefaults.stroke(),
            shadow = GlassShadows.Float,
        )
    } else Modifier
    val playerColor = if (backdrop != null) Color.Transparent else colors.surfaceContainer
    Box(Modifier.fillMaxSize()) {
        if (railBackdrop != null) {
            Box(Modifier.matchParentSize().layerBackdrop(railBackdrop).background(colors.surface))
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                if (wide) {
                    Box(Modifier.fillMaxWidth().padding(railPadding)) {
                        NbFloatingDock(vm, ui, miniPlayerGlass, playerColor, maxWidth = 720.dp)
                    }
                } else {
                    NbFloatingDock(vm, ui, miniPlayerGlass, playerColor, navigationHandlesSwipe = true) {
                        ReaderGlassBottomNavigation(vm, pager, searchOpen, toggleSearch, backdrop, dockMaterial)
                    }
                }
            },
            snackbarHost = snackbarHost,
        ) { padding ->
            val bottomInset = padding.calculateBottomPadding()
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                        .background(colors.surface)
                        .padding(railPadding),
                ) {
                    val windowPadding = object : PaddingValues {
                        override fun calculateTopPadding(): Dp = 0.dp
                        override fun calculateBottomPadding(): Dp = 0.dp
                        override fun calculateLeftPadding(layoutDirection: LayoutDirection) =
                            padding.calculateLeftPadding(layoutDirection)
                        override fun calculateRightPadding(layoutDirection: LayoutDirection) =
                            padding.calculateRightPadding(layoutDirection)
                    }
                    CompositionLocalProvider(
                        LocalBottomBarInset provides (bottomInset + ui.miniPlayerInset(wide)),
                        LocalReaderNavigationRail provides rail.takeIf { wide },
                    ) {
                        content(windowPadding)
                    }
                }
                Box(Modifier.fillMaxSize().padding(railPadding)) {
                    ReaderFloatingMiniPlayer(vm, ui, bottomInset, miniPlayerGlass, playerColor)
                }
            }
        }
        if (wide) {
            val pagerIndicator by remember(rail) {
                derivedStateOf { !rail.expanded && rail.progress <= 0.001f }
            }
            GlassNavigationRail(
                items = landscapeNavigationItems,
                secondaryItems = landscapeShortcuts,
                selectedIndex = if (searchOpen) glassNavigationItems.size else pager.currentPage,
                indicatorColor = if (pagerIndicator) Color.Transparent else GlassNavigationBarDefaults.indicatorColor(),
                indicatorPressedColor = if (pagerIndicator) Color.Transparent else GlassNavigationBarDefaults.indicatorPressedColor(),
                onSelect = { index ->
                    when (index) {
                        glassNavigationItems.size -> toggleSearch()
                        landscapeNavigationItems.size -> vm.openSheet(RECENT_LISTENING_SHEET)
                        else -> vm.setTab(readerTabs[index])
                    }
                },
                backdrop = railBackdrop,
                state = rail,
                selectedColor = colors.primary,
                expandContentDescription = "Mở rộng thanh điều hướng",
                collapseContentDescription = "Thu gọn thanh điều hướng",
            )
            if (pagerIndicator) {
                CollapsedRailPagerIndicator(Modifier.matchParentSize(), rail, pager, searchOpen)
            }
        }
    }
}

@Composable
private fun CollapsedRailPagerIndicator(
    modifier: Modifier,
    rail: GlassNavigationRailState,
    pager: PagerState,
    searchOpen: Boolean,
) {
    val defaults = GlassNavigationBarDefaults
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MiuixTheme.textStyles.body1
    val indicatorColor = defaults.indicatorColor()
    // The Miuix capsule sizes its slots by the label width and reserves a leading toggle.
    val slotWeights = remember(measurer, density, labelStyle) {
        landscapeNavigationItems.map { item ->
            measurer.measure(item.label.orEmpty(), labelStyle).size.width.toFloat() +
                with(density) { (24.dp + defaults.IndicatorOverhang * 2).toPx() }
        }
    }
    val slotStarts = remember(slotWeights) { slotWeights.runningFold(0f) { start, width -> start + width } }
    val insets = WindowInsets.systemBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
    Box(modifier.windowInsetsPadding(insets).drawBehind {
        val start = (defaults.ContentPaddingHorizontal + GlassTopAppBarDefaults.ButtonSize).toPx()
        val available = rail.collapsedWidth.toPx() - start - 3.dp.toPx()
        if (available <= 0f) return@drawBehind
        val position = if (searchOpen) slotWeights.lastIndex.toFloat()
            else (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, readerTabs.lastIndex.toFloat())
        val first = position.toInt()
        val next = (first + 1).coerceAtMost(slotWeights.lastIndex)
        val fraction = position - first
        val scale = available / slotStarts.last()
        val overhang = defaults.IndicatorOverhang.toPx()
        val logicalLeft = rail.collapsedStart.toPx() + start - overhang +
            (slotStarts[first] + slotWeights[first] * fraction) * scale
        val width = (slotWeights[first] + (slotWeights[next] - slotWeights[first]) * fraction) * scale + 2 * overhang
        val left = if (layoutDirection == LayoutDirection.Ltr) logicalLeft else size.width - logicalLeft - width
        val verticalInset = defaults.IndicatorPaddingVertical.toPx()
        val top = GlassNavigationRailDefaults.CollapsedTop.toPx() + verticalInset
        val height = GlassNavigationRailDefaults.CollapsedHeight.toPx() - 2 * verticalInset
        drawRoundRect(indicatorColor, Offset(left, top), Size(width, height), CornerRadius(height / 2))
    })
}

private class ReaderRailPadding(
    private val wide: Boolean,
    private val rail: GlassNavigationRailState,
) : PaddingValues {
    override fun calculateTopPadding(): Dp = 0.dp
    override fun calculateBottomPadding(): Dp = 0.dp

    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
        if (layoutDirection == LayoutDirection.Ltr) start() else 0.dp

    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
        if (layoutDirection == LayoutDirection.Rtl) start() else 0.dp

    private fun start(): Dp = if (wide) {
        (GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) * rail.progress
    } else 0.dp
}

@Composable
private fun ReaderGlassBottomNavigation(
    vm: PlayerViewModel,
    pager: PagerState,
    searchOpen: Boolean,
    toggleSearch: () -> Unit,
    backdrop: Backdrop?,
    material: GlassMaterial,
) {
    val colors = MiuixTheme.colorScheme
    val defaults = GlassNavigationBarDefaults
    val indicator = defaults.indicatorColor()
    var pressingBar by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(defaults.ActionSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassNavigationBar(
            items = glassNavigationItems,
            selectedIndex = pager.currentPage,
            onSelect = { vm.setTab(readerTabs[it]) },
            backdrop = backdrop,
            material = material,
            selectedColor = if (searchOpen) colors.onBackground else colors.primary,
            indicatorColor = Color.Transparent,
            indicatorPressedColor = if (searchOpen) Color.Transparent else defaults.indicatorPressedColor(),
            defaultWindowInsetsPadding = false,
            modifier = Modifier.weight(1f)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        pressingBar = true
                        try {
                            while (awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }) {
                                // Observe only. The Miuix bar still owns press and drag selection.
                            }
                        } finally {
                            pressingBar = false
                        }
                    }
                }
                .drawWithContent {
                    drawContent()
                    if (!searchOpen && !pressingBar) {
                        // Read the same frame position as the page, without another animation.
                        val position = pager.currentPage + pager.currentPageOffsetFraction
                        val inset = defaults.ContentPaddingHorizontal.toPx()
                        val overhang = defaults.IndicatorOverhang.toPx()
                        val verticalInset = defaults.IndicatorPaddingVertical.toPx()
                        val slot = (size.width - 2 * inset) / glassNavigationItems.size
                        if (slot > 0 && size.height > 2 * verticalInset) {
                            val start = inset - overhang + slot * position.coerceIn(0f, glassNavigationItems.lastIndex.toFloat())
                            val width = slot + 2 * overhang
                            val left = if (layoutDirection == LayoutDirection.Ltr) start else size.width - start - width
                            val height = size.height - 2 * verticalInset
                            drawRoundRect(indicator, Offset(left, verticalInset), Size(width, height), CornerRadius(height / 2))
                        }
                    }
                },
        )
        GlassIconButton(
            onClick = toggleSearch,
            size = defaults.Height,
            backdrop = backdrop,
            fill = colors.surfaceContainer,
            material = material,
        ) {
            Icon(
                if (searchOpen) ReaderIcons.Back else ReaderIcons.Search,
                contentDescription = if (searchOpen) "Thoát tìm kiếm" else "Tìm kiếm",
                tint = colors.onSurface,
            )
        }
    }
}

package com.novel.book.app.presentation

import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.ReaderFloatingMiniPlayer
import com.novel.book.app.presentation.components.MiniDockContent
import com.novel.book.app.presentation.components.sessionDockInset
import com.novel.book.app.presentation.components.ReaderWallpaperLayer
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import com.novel.book.app.presentation.components.rememberSessionVisibility
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.readerNavigationItems
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.KyantBottomDock
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val landscapeShortcuts = listOf(
    GlassNavigationItem(ReaderIcons.Recent, "Nghe gần đây", "Nghe gần đây"),
)

private fun glassNavigationItems(videoUnlocked: Boolean, tabs: List<Tab> = readerTabs(videoUnlocked)) = readerNavigationItems(videoUnlocked, tabs).map { (_, item) ->
    GlassNavigationItem(icon = item.icon, label = item.label, contentDescription = item.label)
}
private val searchNavigationItem = GlassNavigationItem(ReaderIcons.Search, "Tìm kiếm", "Tìm kiếm")
// Header title matching does not expose navigation destinations.
internal val landscapeNavigationItems = glassNavigationItems(false) + searchNavigationItem

internal val LocalReaderNavigationRail = staticCompositionLocalOf<GlassNavigationRailState?> { null }
internal val LocalReaderPageHorizontalInsets = staticCompositionLocalOf<WindowInsets?> { null }

@Composable
@RequiresApi(33)
internal fun GlassReaderScaffold(
    vm: PlayerViewModel,
    ui: UiState,
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    navigationVisible: Boolean,
    dockVisible: Boolean,
    snackbarHost: @Composable () -> Unit,
    dockSearch: ReaderDockSearchAction,
    miniContent: MiniDockContent? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val tabs = LocalReaderTabs.current ?: readerTabs(ui.videoUnlocked)
    val navItems = remember(tabs) { glassNavigationItems(ui.videoUnlocked, tabs) }
    val railItems = remember(navItems, dockSearch.visible, dockSearch.open, dockSearch.description) {
        if (dockSearch.visible) navItems + GlassNavigationItem(
            if (dockSearch.open) ReaderIcons.Back else ReaderIcons.Search,
            dockSearch.description, dockSearch.description,
        ) else navItems
    }
    val backdrop = rememberLayerBackdrop().takeIf { LocalReaderBlurEnabled.current && isRuntimeShaderSupported() }
    val wide = useReaderWideLayout()
    val pageSurface = if (wide) wallpaperSurfaceColor(colors.surface) else colors.surface
    val rail = rememberGlassNavigationRailState()
    val showRail = wide && navigationVisible
    val railPadding = remember(showRail, rail) { ReaderRailPadding(showRail, rail) }
    val safeInsets = WindowInsets.systemBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val pageInsets = remember(safeInsets, railPadding) {
        object : WindowInsets {
            override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int =
                safeInsets.getLeft(density, layoutDirection) +
                    with(density) { railPadding.calculateLeftPadding(layoutDirection).roundToPx() }

            override fun getRight(density: Density, layoutDirection: LayoutDirection): Int =
                safeInsets.getRight(density, layoutDirection) +
                    with(density) { railPadding.calculateRightPadding(layoutDirection).roundToPx() }

            override fun getTop(density: Density): Int = 0
            override fun getBottom(density: Density): Int = 0
        }
    }
    val searchOpen = ui.currentTab == Tab.SEARCH
    val dockMaterial = GlassNavigationBarDefaults.material()
    // All three players use this one surface. Only Miuix needs its native
    // shading pass enabled here; Liquid and Frosted already select their
    // own optics through LocalGlassRenderer.
    val shadeMiuix = LocalGlassRenderer.current == GlassRenderer.Miuix
    val miniPlayerGlass = if (backdrop != null) {
        Modifier.glassPanel(
            backdrop = backdrop,
            shape = GlassNavigationBarDefaults.shape(),
            material = dockMaterial,
            shading = shadeMiuix,
            stroke = GlassNavigationBarDefaults.stroke(),
            shadow = GlassShadows.Float,
        )
    } else Modifier
    val movingSurface: (@Composable (Dp, Float) -> Modifier)? = if (backdrop == null) null else { corner, p ->
        val shape = top.yukonga.miuix.kmp.material.GlassShape(corner)
        val highlight = playerSheetBarAlpha(p)
        Modifier.glassShadow(shape, GlassShadows.Float, highlight)
            .glassPanel(
                backdrop = backdrop, shape = shape, material = dockMaterial,
                shading = shadeMiuix, shadow = null, stroke = null,
            )
            .edgeStroke(shape, GlassNavigationBarDefaults.stroke(), 1f - p)
    }
    val readerMotion = LocalPlayerReveal.current?.motion
    val musicMotion = LocalMusicReveal.current?.motion
    androidx.compose.runtime.DisposableEffect(readerMotion, musicMotion, movingSurface) {
        readerMotion?.material = movingSurface
        musicMotion?.material = movingSurface
        onDispose {
            readerMotion?.material = null
            musicMotion?.material = null
        }
    }
    val miniPlayerVisibility = rememberSessionVisibility(ui, dockVisible && miniContent != null)
    val playerColor = if (backdrop != null) Color.Transparent else colors.surfaceContainer
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = pageSurface,
            bottomBar = {
                if (wide) {
                    Box(Modifier.fillMaxWidth().padding(railPadding)) {
                        NbFloatingDock(vm, ui, miniPlayerGlass, playerColor, miniPlayerVisibility = miniPlayerVisibility,
                            maxWidth = 720.dp, miniContent = miniContent)
                    }
                } else {
                    NbFloatingDock(
                        vm, ui, miniPlayerGlass, playerColor,
                        navigationHandlesSwipe = true,
                        navigationVisible = dockVisible,
                        miniPlayerVisibility = miniPlayerVisibility,
                        miniContent = miniContent,
                    ) {
                        ReaderGlassBottomNavigation(
                            selectedPage, onSelectPage, searchOpen, dockSearch.onClick, backdrop, dockMaterial, dockVisible,
                            videoUnlocked = ui.videoUnlocked, searchActionVisible = dockSearch.visible,
                            searchActionOpen = dockSearch.open, searchDescription = dockSearch.description,
                            searchActionEnabled = dockSearch.enabled,
                        )
                    }
                }
            },
            snackbarHost = snackbarHost,
        ) { padding ->
            val bottomInset = padding.calculateBottomPadding()
            val sessionInset = if (miniContent != null) ui.sessionDockInset(wide) else 0.dp
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                        .background(pageSurface),
                ) {
                    // Record the fixed wallpaper behind the rail and the page's safe insets.
                    if (wide && backdrop != null) ReaderWallpaperLayer(trackPagerMotion = false)
                    val windowPadding = object : PaddingValues {
                        override fun calculateTopPadding(): Dp = 0.dp
                        override fun calculateBottomPadding(): Dp = 0.dp
                        override fun calculateLeftPadding(layoutDirection: LayoutDirection) =
                            padding.calculateLeftPadding(layoutDirection)
                        override fun calculateRightPadding(layoutDirection: LayoutDirection) =
                            padding.calculateRightPadding(layoutDirection)
                    }
                    CompositionLocalProvider(
                        LocalBottomBarInset provides (bottomInset + sessionInset),
                        LocalReaderNavigationRail provides rail.takeIf { showRail },
                        LocalDockRailFraction provides { if (showRail) rail.progress else 0f },
                        LocalReaderPageHorizontalInsets provides pageInsets.takeIf { wide },
                    ) {
                        // The page records a full-width backdrop before applying the rail and safe insets.
                        Box(Modifier.fillMaxSize()) {
                            content(if (wide) PaddingValues(0.dp) else windowPadding)
                        }
                    }
                }
                Box(Modifier.fillMaxSize().padding(railPadding)) {
                    ReaderFloatingMiniPlayer(ui, bottomInset, miniPlayerGlass, playerColor, miniPlayerVisibility,
                        miniContent = miniContent)
                }
            }
        }
        if (showRail) {
            GlassNavigationRail(
                modifier = Modifier.navigationMotion(rail = true),
                items = railItems,
                secondaryItems = landscapeShortcuts,
                selectedIndex = if (searchOpen && dockSearch.visible) navItems.size else selectedPage,
                onSelect = { index ->
                    when {
                        index == railItems.size -> vm.openSheet(RECENT_LISTENING_SHEET)
                        dockSearch.visible && index == navItems.size -> if (dockSearch.enabled) dockSearch.onClick() else Unit
                        index in navItems.indices -> onSelectPage(index)
                    }
                },
                backdrop = backdrop,
                state = rail,
                expandContentDescription = "Mở rộng thanh điều hướng",
                collapseContentDescription = "Thu gọn thanh điều hướng",
            )
        }
    }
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
internal fun ReaderGlassBottomNavigation(
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    searchOpen: Boolean,
    toggleSearch: () -> Unit,
    backdrop: Backdrop?,
    material: GlassMaterial,
    visible: Boolean,
    videoUnlocked: Boolean = false,
    searchActionVisible: Boolean = true,
    searchActionOpen: Boolean = searchOpen,
    searchDescription: String = if (searchActionOpen) "Thoát tìm kiếm" else "Tìm kiếm",
    searchActionEnabled: Boolean = true,
) {
    val tabs = LocalReaderTabs.current ?: readerTabs(videoUnlocked)
    val navItems = remember(tabs) { glassNavigationItems(videoUnlocked, tabs) }
    val colors = MiuixTheme.colorScheme
    val defaults = GlassNavigationBarDefaults
    val renderer = LocalGlassRenderer.current
    if (renderer == GlassRenderer.Kyant && backdrop != null) {
        KyantBottomDock(
            items = navItems,
            selectedIndex = selectedPage,
            onSelect = onSelectPage,
            backdrop = backdrop,
            searchIcon = if (searchActionOpen) ReaderIcons.Back else ReaderIcons.Search,
            searchDescription = searchDescription,
            searchOpen = searchOpen,
            onSearch = toggleSearch,
            visible = visible,
            searchVisible = searchActionVisible,
            searchEnabled = searchActionEnabled,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    GlassNavigationBar(
        items = navItems,
        selectedIndex = selectedPage,
        visible = visible,
        onSelect = onSelectPage,
        backdrop = backdrop,
        material = material,
        indicatorColor = if (searchOpen) Color.Transparent else defaults.indicatorColor(),
        indicatorPressedColor = if (searchOpen) Color.Transparent else defaults.indicatorPressedColor(),
        defaultWindowInsetsPadding = false,
        modifier = Modifier.fillMaxWidth(),
        trailingAction = if (searchActionVisible) {
            {
                GlassIconButton(
                    onClick = { if (searchActionEnabled) toggleSearch() },
                    modifier = if (searchActionEnabled) Modifier else Modifier.clearAndSetSemantics { disabled() },
                    size = defaults.Height,
                    backdrop = backdrop,
                    fill = colors.surfaceContainer,
                    material = material,
                    shading = renderer == GlassRenderer.Miuix,
                ) {
                    Icon(
                        if (searchActionOpen) ReaderIcons.Back else ReaderIcons.Search,
                        contentDescription = searchDescription,
                        tint = colors.onSurface,
                    )
                }
            }
        } else null,
    )
}

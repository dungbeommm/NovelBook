package com.novel.book.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.graphics.Color
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalCanvasSource
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.novel.book.app.presentation.components.readerMiniPlayerCorner
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.ReaderFloatingMiniPlayer
import com.novel.book.app.presentation.components.rememberMiniPlayerVisibility
import com.novel.book.app.presentation.components.miniPlayerInset
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.readerNavigationItems
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Icon
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ReaderScaffold(
    vm: PlayerViewModel,
    ui: UiState,
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    navigationVisible: Boolean,
    dockVisible: Boolean = navigationVisible,
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderScaffold(vm, ui, selectedPage, onSelectPage, navigationVisible, dockVisible, snackbarHost, content)
        return
    }
    val wide = useReaderWideLayout()
    val surface = MiuixTheme.colorScheme.surface
    val pageSurface = if (wide) wallpaperSurfaceColor(surface) else surface
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val miniPlayerVisibility = rememberMiniPlayerVisibility(ui, dockVisible)
    val dockHeight = 54.dp
    val prismal = usePrismalGlass()
    val capturePrismal = prismal && LocalReaderBlurEnabled.current
    val prismalLayer = if (capturePrismal) rememberPrismalGlassLayer() else null
    val fallbackBackdrop = if (prismal) rememberPrismalCanvasSource { drawRect(surface) } else null
    val prismalBackdrop = prismalLayer ?: fallbackBackdrop
    val chromeColor = MiuixTheme.colorScheme.surfaceContainer
    val dockColor = if (prismalBackdrop != null) Color.Transparent else standardChromeColor(chromeColor)
    val prismalMini = if (prismalBackdrop != null) {
        Modifier.prismalReaderPanel(prismalBackdrop, readerMiniPlayerCorner(wide), chromeColor, 0.46f)
    } else Modifier
    val searchOpen = ui.currentTab == Tab.SEARCH
    val toggleSearch = { if (searchOpen) vm.goBack() else vm.setTab(Tab.SEARCH) }
    Row(Modifier.fillMaxSize()) {
        if (wide && navigationVisible) {
            NavigationRail(expanded = windowWidth >= 1200.dp, color = pageSurface) {
                readerNavigationItems.forEachIndexed { index, (_, item) ->
                    NavigationRailItem(
                        selected = !searchOpen && selectedPage == index,
                        icon = item.icon,
                        label = item.label,
                        onClick = { onSelectPage(index) },
                    )
                }
                NavigationRailItem(
                    selected = searchOpen,
                    icon = ReaderIcons.Search,
                    label = "Tìm kiếm",
                    onClick = toggleSearch,
                )
                NavigationRailItem(
                    selected = false,
                    icon = ReaderIcons.Recent,
                    label = "Nghe gần đây",
                    onClick = { vm.openSheet(RECENT_LISTENING_SHEET) },
                )
            }
        }
        Box(Modifier.weight(1f)) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = pageSurface,
                bottomBar = {
                    if (wide) {
                        NbFloatingDock(vm, ui, fixedPlayerModifier = prismalMini, fixedPlayerColor = dockColor, miniPlayerVisibility = miniPlayerVisibility, maxWidth = 720.dp)
                    } else {
                        NbFloatingDock(
                            vm, ui,
                            fixedPlayerModifier = prismalMini,
                            fixedPlayerColor = dockColor,
                            navigationHandlesSwipe = prismal,
                            navigationVisible = dockVisible,
                            miniPlayerVisibility = miniPlayerVisibility,
                        ) {
                            if (prismalBackdrop != null) {
                                PrismalReaderBottomNavigation(
                                    prismalBackdrop, selectedPage, searchOpen, dockVisible,
                                    ui.smoothAnimations, onSelectPage, toggleSearch,
                                )
                            } else Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // The modifier on FloatingNavigationBar applies inside its Column.
                                Box(Modifier.weight(1f, fill = false).width(IntrinsicSize.Max)) {
                                    FloatingNavigationBar(
                                        defaultWindowInsetsPadding = false,
                                        modifier = Modifier.height(dockHeight),
                                        color = dockColor,
                                        horizontalOutSidePadding = 0.dp,
                                    ) {
                                        readerNavigationItems.forEachIndexed { index, (_, item) ->
                                            FloatingNavigationBarItem(
                                                selected = !searchOpen && selectedPage == index,
                                                icon = item.icon,
                                                label = item.label,
                                                onClick = { onSelectPage(index) },
                                            )
                                        }
                                    }
                                }
                                FloatingToolbar(
                                    color = dockColor,
                                    cornerRadius = dockHeight / 2,
                                    outSidePadding = PaddingValues(0.dp),
                                ) {
                                    IconButton(onClick = toggleSearch, minWidth = dockHeight, minHeight = dockHeight) {
                                        Icon(
                                            if (searchOpen) ReaderIcons.Back else ReaderIcons.Search,
                                            if (searchOpen) "Thoát tìm kiếm" else "Tìm kiếm",
                                            tint = MiuixTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                snackbarHost = snackbarHost,
            ) { padding ->
                val direction = LocalLayoutDirection.current
                Box(Modifier.fillMaxSize()) {
                    val bottomInset = padding.calculateBottomPadding()
                    CompositionLocalProvider(
                        LocalBottomBarInset provides (bottomInset + ui.miniPlayerInset(wide)),
                        LocalPrismalChromeBackdrop provides prismalBackdrop,
                    ) {
                        val pagePadding = PaddingValues(
                            start = if (wide) 0.dp else padding.calculateStartPadding(direction),
                            end = padding.calculateEndPadding(direction),
                        )
                        if (prismalLayer != null) {
                            Box(Modifier.fillMaxSize().prismalGlassLayer(prismalLayer).background(surface)) {
                                content(pagePadding)
                            }
                        } else content(pagePadding)
                    }
                    ReaderFloatingMiniPlayer(vm, ui, bottomInset, surfaceModifier = prismalMini,
                        color = dockColor, visibilityModifier = miniPlayerVisibility)
                }
            }
        }
    }
}

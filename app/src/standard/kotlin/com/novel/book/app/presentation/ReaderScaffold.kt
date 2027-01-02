package com.novel.book.app.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.ReaderFloatingMiniPlayer
import com.novel.book.app.presentation.components.MiniDockContent
import com.novel.book.app.presentation.components.sessionDockInset
import com.novel.book.app.presentation.components.rememberSessionVisibility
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
import top.yukonga.miuix.kmp.glass.GlassMotion

@Composable
internal fun ReaderScaffold(
    vm: PlayerViewModel,
    ui: UiState,
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    navigationVisible: Boolean,
    dockVisible: Boolean = navigationVisible,
    snackbarHost: @Composable () -> Unit,
    dockSearch: ReaderDockSearchAction,
    miniContent: MiniDockContent? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderScaffold(vm, ui, selectedPage, onSelectPage, navigationVisible, dockVisible, snackbarHost,
            dockSearch, miniContent, content)
        return
    }
    val navigationItems = readerNavigationItems(ui.videoUnlocked, LocalReaderTabs.current ?: readerTabs(ui.videoUnlocked))
    val wide = useReaderWideLayout()
    val showRail = wide && navigationVisible
    val surface = MiuixTheme.colorScheme.surface
    val pageSurface = if (wide) wallpaperSurfaceColor(surface) else surface
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val miniPlayerVisibility = rememberSessionVisibility(ui, dockVisible && miniContent != null)
    val dockHeight = 54.dp
    val dockColor = standardChromeColor(MiuixTheme.colorScheme.surfaceContainer)
    val searchOpen = ui.currentTab == Tab.SEARCH
    // Preserve the outgoing icon/label while the ordinary toolbar shrinks.
    var retainedSearch by remember { mutableStateOf(dockSearch) }
    SideEffect { if (dockSearch.visible) retainedSearch = dockSearch }
    val displayedSearch = if (dockSearch.visible) dockSearch else retainedSearch
    Row(Modifier.fillMaxSize()) {
        if (showRail) {
            NavigationRail(modifier = Modifier.navigationMotion(rail = true), expanded = windowWidth >= 1200.dp, color = pageSurface) {
                navigationItems.forEachIndexed { index, (_, item) ->
                    NavigationRailItem(
                        selected = !searchOpen && selectedPage == index,
                        icon = item.icon,
                        label = item.label,
                        onClick = { onSelectPage(index) },
                    )
                }
                if (dockSearch.visible) NavigationRailItem(
                    selected = searchOpen,
                    icon = if (dockSearch.open) ReaderIcons.Back else ReaderIcons.Search,
                    label = dockSearch.description,
                    onClick = { if (dockSearch.enabled) dockSearch.onClick() },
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
                        NbFloatingDock(vm, ui, fixedPlayerColor = dockColor, miniPlayerVisibility = miniPlayerVisibility, maxWidth = 720.dp,
                            miniContent = miniContent)
                    } else {
                        NbFloatingDock(
                            vm, ui,
                            fixedPlayerColor = dockColor,
                            navigationVisible = dockVisible,
                            miniPlayerVisibility = miniPlayerVisibility,
                            miniContent = miniContent,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Let the normal native bar claim the space released by the
                                // trailing toolbar (including its animated gap).
                                Box(Modifier.weight(1f)) {
                                    FloatingNavigationBar(
                                        defaultWindowInsetsPadding = false,
                                        modifier = Modifier.fillMaxWidth().height(dockHeight),
                                        color = dockColor,
                                        horizontalOutSidePadding = 0.dp,
                                    ) {
                                        // Miuix spaces direct children at a fixed interval. Share the
                                        // actual inner width as the search toolbar enters or leaves.
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            navigationItems.forEachIndexed { index, (_, item) ->
                                                FloatingNavigationBarItem(
                                                    modifier = Modifier.weight(1f),
                                                    selected = !searchOpen && selectedPage == index,
                                                    icon = item.icon,
                                                    label = item.label.replace(' ', '\u00A0'),
                                                    onClick = { onSelectPage(index) },
                                                )
                                            }
                                        }
                                    }
                                }
                                AnimatedVisibility(
                                    visible = dockSearch.visible,
                                    enter = if (ui.smoothAnimations)
                                        expandHorizontally(GlassMotion.navShowHide(), Alignment.End) + fadeIn(GlassMotion.navShowHide())
                                        else EnterTransition.None,
                                    exit = if (ui.smoothAnimations)
                                        shrinkHorizontally(GlassMotion.navShowHide(), Alignment.End) + fadeOut(GlassMotion.navShowHide())
                                        else ExitTransition.None,
                                ) {
                                    Box(Modifier.padding(start = 12.dp)) {
                                        FloatingToolbar(
                                            color = dockColor,
                                            cornerRadius = dockHeight / 2,
                                            outSidePadding = PaddingValues(0.dp),
                                        ) {
                                            IconButton(onClick = dockSearch.onClick, enabled = dockSearch.visible && dockSearch.enabled,
                                                minWidth = dockHeight, minHeight = dockHeight) {
                                                Icon(
                                                    if (displayedSearch.open) ReaderIcons.Back else ReaderIcons.Search,
                                                    displayedSearch.description,
                                                    tint = MiuixTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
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
                    val sessionInset = if (miniContent != null) ui.sessionDockInset(wide) else 0.dp
                    CompositionLocalProvider(LocalBottomBarInset provides (bottomInset + sessionInset),
                        LocalDockRailFraction provides { if (showRail) 1f else 0f }) {
                        content(PaddingValues(
                            start = if (wide) 0.dp else padding.calculateStartPadding(direction),
                            end = padding.calculateEndPadding(direction),
                        ))
                    }
                    ReaderFloatingMiniPlayer(ui, bottomInset, color = dockColor, visibilityModifier = miniPlayerVisibility,
                        miniContent = miniContent)
                }
            }
        }
    }
}

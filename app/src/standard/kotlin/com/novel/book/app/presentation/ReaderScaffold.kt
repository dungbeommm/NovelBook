package com.novel.book.app.presentation

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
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
import com.novel.book.app.presentation.components.miniPlayerInset
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.readerNavigationItems
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import com.novel.book.app.presentation.components.ReaderDivider
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ReaderScaffold(
    vm: PlayerViewModel,
    ui: UiState,
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderScaffold(vm, ui, selectedPage, onSelectPage, snackbarHost, content)
        return
    }
    val wide = useReaderWideLayout()
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val dockHeight = 54.dp
    val dockColor = MiuixTheme.colorScheme.surfaceContainer
    val searchOpen = ui.currentTab == Tab.SEARCH
    val toggleSearch = { if (searchOpen) vm.goBack() else vm.setTab(Tab.SEARCH) }
    Row(Modifier.fillMaxSize()) {
        if (wide) {
            NavigationRail(expanded = windowWidth >= 1200.dp) {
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
                ReaderDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                NavigationRailItem(
                    selected = false,
                    icon = ReaderIcons.Recent,
                    label = "Nghe gần đây",
                    onClick = { vm.openSheet(RECENT_LISTENING_SHEET) },
                )
            }
        }
        Box(
            Modifier.weight(1f).then(
                if (wide) Modifier.windowInsetsPadding(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.End),
                ) else Modifier,
            ),
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    if (wide) {
                        NbFloatingDock(vm, ui, fixedPlayerColor = dockColor, maxWidth = 720.dp)
                    } else {
                        NbFloatingDock(vm, ui, fixedPlayerColor = dockColor) {
                            Row(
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
                    CompositionLocalProvider(LocalBottomBarInset provides (bottomInset + ui.miniPlayerInset(wide))) {
                        content(PaddingValues(
                            start = if (wide) 0.dp else padding.calculateStartPadding(direction),
                            end = padding.calculateEndPadding(direction),
                        ))
                    }
                    ReaderFloatingMiniPlayer(vm, ui, bottomInset, color = dockColor)
                }
            }
        }
    }
}

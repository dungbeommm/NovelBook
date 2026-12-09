package com.novel.book.app.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.ReaderFloatingMiniPlayer
import com.novel.book.app.presentation.components.miniPlayerInset
import com.novel.book.app.presentation.components.readerMiniPlayerCorner
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.readerNavigationItems
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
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
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderScaffold(vm, ui, selectedPage, snackbarHost, content)
        return
    }
    val wide = useReaderWideLayout()
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val playerShadow = Modifier.standardDockShadow(readerMiniPlayerCorner(wide))
    val dockColor = MiuixTheme.colorScheme.surfaceContainer
    val searchOpen = ui.currentTab == Tab.SEARCH
    val toggleSearch = { if (searchOpen) vm.goBack() else vm.setTab(Tab.SEARCH) }
    Row(Modifier.fillMaxSize()) {
        if (wide) {
            NavigationRail(expanded = windowWidth >= 1200.dp) {
                readerNavigationItems.forEachIndexed { index, (tab, item) ->
                    NavigationRailItem(
                        selected = !searchOpen && selectedPage == index,
                        icon = item.icon,
                        label = item.label,
                        onClick = { vm.setTab(tab) },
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
                        NbFloatingDock(vm, ui, fixedPlayerModifier = playerShadow, fixedPlayerColor = dockColor, maxWidth = 720.dp)
                    } else {
                        NbFloatingDock(vm, ui, fixedPlayerModifier = playerShadow, fixedPlayerColor = dockColor) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // The modifier on FloatingNavigationBar applies inside its Column.
                                Box(Modifier.weight(1f)) {
                                    FloatingNavigationBar(
                                        defaultWindowInsetsPadding = false,
                                        horizontalAlignment = Alignment.End,
                                        color = dockColor,
                                        horizontalOutSidePadding = 0.dp,
                                    ) {
                                        readerNavigationItems.forEachIndexed { index, (tab, item) ->
                                            FloatingNavigationBarItem(
                                                selected = !searchOpen && selectedPage == index,
                                                icon = item.icon,
                                                label = item.label,
                                                onClick = { vm.setTab(tab) },
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = toggleSearch,
                                    modifier = Modifier.standardDockShadow(27.dp),
                                    minWidth = 54.dp,
                                    minHeight = 54.dp,
                                    backgroundColor = dockColor,
                                ) {
                                    Icon(
                                        if (searchOpen) ReaderIcons.Back else ReaderIcons.Search,
                                        if (searchOpen) "Thoát tìm kiếm" else "Tìm kiếm",
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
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
                    ReaderFloatingMiniPlayer(vm, ui, bottomInset, playerShadow, dockColor, drawToolbarShadow = false)
                }
            }
        }
    }
}

private fun Modifier.standardDockShadow(corner: Dp): Modifier = dropShadow(
    shape = RoundedCornerShape(corner),
    shadow = Shadow(radius = 10.dp, color = Color.Black, alpha = 0.2f),
)

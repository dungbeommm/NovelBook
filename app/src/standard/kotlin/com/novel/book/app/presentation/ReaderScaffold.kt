package com.novel.book.app.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.ReaderFloatingMiniPlayer
import com.novel.book.app.presentation.components.miniPlayerInset
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.readerNavigationItems
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ReaderScaffold(
    vm: PlayerViewModel,
    ui: UiState,
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NbFloatingDock(vm, ui) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FloatingNavigationBar(
                        modifier = Modifier.weight(1f),
                        defaultWindowInsetsPadding = false,
                        horizontalOutSidePadding = 0.dp,
                    ) {
                        readerNavigationItems.forEach { (tab, item) ->
                            FloatingNavigationBarItem(
                                selected = ui.currentTab == tab,
                                icon = item.icon,
                                label = item.label,
                                onClick = { vm.setTab(tab) },
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (ui.currentTab == Tab.SEARCH) vm.goBack() else vm.setTab(Tab.SEARCH) },
                        minWidth = 54.dp,
                        minHeight = 54.dp,
                        backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                    ) {
                        Icon(
                            if (ui.currentTab == Tab.SEARCH) ReaderIcons.Back else ReaderIcons.Search,
                            if (ui.currentTab == Tab.SEARCH) "Thoát tìm kiếm" else "Tìm kiếm",
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        snackbarHost = snackbarHost,
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            val bottomInset = padding.calculateBottomPadding()
            CompositionLocalProvider(LocalBottomBarInset provides (bottomInset + ui.miniPlayerInset())) {
                content(PaddingValues(
                    start = padding.calculateStartPadding(LocalLayoutDirection.current),
                    end = padding.calculateEndPadding(LocalLayoutDirection.current),
                ))
            }
            ReaderFloatingMiniPlayer(vm, ui, bottomInset)
        }
    }
}

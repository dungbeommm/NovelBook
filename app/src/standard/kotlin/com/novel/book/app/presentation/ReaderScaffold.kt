package com.novel.book.app.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.readerNavigationItems
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold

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
                FloatingNavigationBar(
                    defaultWindowInsetsPadding = false,
                    horizontalOutSidePadding = 0.dp,
                ) {
                    readerNavigationItems.forEach { (tab, item) ->
                        FloatingNavigationBarItem(
                            selected = ui.currentTab == tab,
                            icon = item.icon,
                            label = item.label,
                            onClick = { if (tab != ui.currentTab) vm.setTab(tab) },
                        )
                    }
                }
            }
        },
        snackbarHost = snackbarHost,
    ) { padding ->
        CompositionLocalProvider(LocalBottomBarInset provides padding.calculateBottomPadding()) {
            content(PaddingValues(
                start = padding.calculateStartPadding(LocalLayoutDirection.current),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(LocalLayoutDirection.current),
            ))
        }
    }
}

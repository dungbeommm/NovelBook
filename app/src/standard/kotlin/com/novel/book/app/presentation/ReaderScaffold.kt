package com.novel.book.app.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
                FloatingNavigationBar {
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
        content = content,
    )
}

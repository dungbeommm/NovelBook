package com.novel.book.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.ReaderMiniPlayerCorner
import com.novel.book.app.presentation.components.readerNavigationItems
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val glassNavigationItems = readerNavigationItems.map { (_, item) ->
    GlassNavigationItem(icon = item.icon, label = item.label, contentDescription = item.label)
}

@Composable
internal fun ReaderScaffold(
    vm: PlayerViewModel,
    ui: UiState,
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val backdrop = rememberLayerBackdrop()
    val glass = isRuntimeShaderSupported() && ui.appBlur > 0
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NbFloatingDock(
                vm = vm,
                ui = ui,
                miniPlayerColor = if (glass) Color.Transparent else colors.surfaceContainer,
                miniPlayerModifier = if (glass) {
                    Modifier.glassPanel(
                        backdrop = backdrop,
                        shape = GlassShape(ReaderMiniPlayerCorner),
                        material = GlassNavigationBarDefaults.material(),
                        stroke = GlassNavigationBarDefaults.stroke(),
                    )
                } else {
                    Modifier
                },
            ) {
                GlassNavigationBar(
                    items = glassNavigationItems,
                    selectedColor = colors.primary,
                    selectedIndex = readerNavigationItems.indexOfFirst { it.first == ui.currentTab }.coerceAtLeast(0),
                    onSelect = { vm.setTab(readerNavigationItems[it].first) },
                    backdrop = if (glass) backdrop else null,
                    defaultWindowInsetsPadding = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        snackbarHost = snackbarHost,
    ) { padding ->
        val direction = LocalLayoutDirection.current
        Box(
            Modifier.fillMaxSize()
                .then(if (glass) Modifier.layerBackdrop(backdrop) else Modifier)
                .background(colors.surface),
        ) {
            CompositionLocalProvider(LocalBottomBarInset provides padding.calculateBottomPadding()) {
                content(
                    PaddingValues(
                        start = padding.calculateStartPadding(direction),
                        top = padding.calculateTopPadding(),
                        end = padding.calculateEndPadding(direction),
                    ),
                )
            }
        }
    }
}

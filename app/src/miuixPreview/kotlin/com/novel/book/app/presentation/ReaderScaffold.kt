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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMiniPlayerCorner
import com.novel.book.app.presentation.components.readerNavigationItems
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassMaterial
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
    val searchOpen = ui.currentTab == Tab.SEARCH
    val navTab = if (searchOpen) ui.tabHistory.lastOrNull { it != Tab.SEARCH } else ui.currentTab
    val miniPlayerTint = colors.surfaceContainer.copy(
        alpha = if (colors.surface.luminance() < 0.5f) 0.82f else 0.74f,
    )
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
                        material = GlassMaterial(
                            blurRadius = 24.dp,
                            first = GlassColorLayer(miniPlayerTint, GlassColorBlendMode.SrcOver),
                        ),
                        stroke = GlassNavigationBarDefaults.stroke(),
                    )
                } else {
                    Modifier
                },
            ) {
                GlassNavigationBar(
                    items = glassNavigationItems,
                    selectedColor = if (searchOpen) colors.onBackground else colors.primary,
                    indicatorColor = if (searchOpen) Color.Transparent else GlassNavigationBarDefaults.indicatorColor(),
                    selectedIndex = readerNavigationItems.indexOfFirst { it.first == navTab }.coerceAtLeast(0),
                    onSelect = { index ->
                        val tab = readerNavigationItems[index].first
                        if (tab != ui.currentTab) vm.setTab(tab)
                    },
                    backdrop = if (glass) backdrop else null,
                    defaultWindowInsetsPadding = false,
                    modifier = Modifier.fillMaxWidth(),
                    trailingAction = {
                        GlassIconButton(
                            onClick = { if (searchOpen) vm.goBack() else vm.setTab(Tab.SEARCH) },
                            size = GlassNavigationBarDefaults.Height,
                            backdrop = if (glass) backdrop else null,
                            fill = colors.surfaceContainer,
                            material = GlassNavigationBarDefaults.material(),
                        ) {
                            Icon(
                                ReaderIcons.Search,
                                contentDescription = if (searchOpen) "Đóng tìm kiếm" else "Tìm kiếm",
                                tint = if (searchOpen) colors.primary else colors.onSurface,
                            )
                        }
                    },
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

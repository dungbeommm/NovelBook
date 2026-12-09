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
import com.novel.book.app.model.Tab
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.ReaderFloatingMiniPlayer
import com.novel.book.app.presentation.components.miniPlayerInset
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
import top.yukonga.miuix.kmp.material.GlassShadows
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
    val dockMaterial = GlassNavigationBarDefaults.material()
    val miniPlayerGlass = if (glass) {
        Modifier.glassPanel(
            backdrop = backdrop,
            shape = GlassShape(ReaderMiniPlayerCorner),
            material = dockMaterial,
            shading = false,
            stroke = GlassNavigationBarDefaults.stroke(),
            shadow = GlassShadows.Float,
        )
    } else Modifier
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NbFloatingDock(
                vm = vm,
                ui = ui,
                fixedPlayerColor = if (glass) Color.Transparent else colors.surfaceContainer,
                fixedPlayerModifier = miniPlayerGlass,
                navigationHandlesSwipe = true,
            ) {
                GlassNavigationBar(
                    items = glassNavigationItems,
                    material = dockMaterial,
                    selectedColor = if (searchOpen) colors.onBackground else colors.primary,
                    indicatorColor = if (searchOpen) Color.Transparent else GlassNavigationBarDefaults.indicatorColor(),
                    selectedIndex = readerNavigationItems.indexOfFirst { it.first == navTab }.coerceAtLeast(0),
                    onSelect = { index ->
                        val tab = readerNavigationItems[index].first
                        vm.setTab(tab)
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
                            material = dockMaterial,
                        ) {
                            Icon(
                                if (searchOpen) ReaderIcons.Back else ReaderIcons.Search,
                                contentDescription = if (searchOpen) "Thoát tìm kiếm" else "Tìm kiếm",
                                tint = colors.onSurface,
                            )
                        }
                    },
                )
            }
        },
        snackbarHost = snackbarHost,
    ) { padding ->
        val direction = LocalLayoutDirection.current
        Box(Modifier.fillMaxSize()) {
            val bottomInset = padding.calculateBottomPadding()
            Box(
                Modifier.fillMaxSize()
                    .then(if (glass) Modifier.layerBackdrop(backdrop) else Modifier)
                    .background(colors.surface),
            ) {
                CompositionLocalProvider(LocalBottomBarInset provides (bottomInset + ui.miniPlayerInset())) {
                    content(
                        PaddingValues(
                            start = padding.calculateStartPadding(direction),
                            end = padding.calculateEndPadding(direction),
                        ),
                    )
                }
            }
            ReaderFloatingMiniPlayer(
                vm = vm,
                ui = ui,
                bottomInset = bottomInset,
                color = if (glass) Color.Transparent else colors.surfaceContainer,
                surfaceModifier = miniPlayerGlass,
            )
        }
    }
}

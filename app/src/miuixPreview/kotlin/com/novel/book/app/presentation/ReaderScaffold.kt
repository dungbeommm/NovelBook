package com.novel.book.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.NbFloatingDock
import com.novel.book.app.presentation.components.readerNavigationItems
import component.liquid.IosLiquidGlassNavigationBar
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
                    Modifier.textureBlur(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(CardDefaults.CornerRadius),
                        blurRadius = 25f,
                        colors = BlurDefaults.blurColors(
                            blendColors = listOf(BlendColorEntry(colors.surfaceContainer.copy(alpha = 0.66f))),
                        ),
                    )
                } else {
                    Modifier
                },
            ) {
                IosLiquidGlassNavigationBar(
                    items = readerNavigationItems.map { it.second },
                    selectedIndex = readerNavigationItems.indexOfFirst { it.first == ui.currentTab }.coerceAtLeast(0),
                    onItemClick = { vm.setTab(readerNavigationItems[it].first) },
                    backdrop = if (glass) backdrop else null,
                    isBlurActive = glass,
                    modifier = Modifier.widthIn(max = 440.dp),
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

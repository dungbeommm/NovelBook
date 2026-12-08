package com.novel.book.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.readerSheetBackground
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassPopup
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val LocalOverlayBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
private val LocalRootPageMenus =
    staticCompositionLocalOf<MutableMap<Any, @Composable BoxScope.() -> Unit>?> { null }

private class ReaderPopupAnchor {
    var bounds = Rect.Zero
}

@Composable
internal fun ReaderOverlayHost(blurEnabled: Boolean = true, content: @Composable () -> Unit) {
    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = if (blurEnabled && isRuntimeShaderSupported()) {
        rememberLayerBackdrop(backgroundColor = surfaceColor)
    } else null
    val menus = remember { mutableStateMapOf<Any, @Composable BoxScope.() -> Unit>() }
    CompositionLocalProvider(
        LocalOverlayBackdrop provides backdrop,
        LocalHeaderBackdrop provides backdrop,
        LocalPageMenus provides menus,
        LocalRootPageMenus provides menus,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize().then(if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop))
                        .background(surfaceColor),
                ) { content() }
                menus.forEach { (anchor, menu) -> key(anchor) { menu(this) } }
            }
        }
    }
}

@Composable
internal fun ReaderDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showValue: Boolean = true,
    summary: String? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
) {
    GlassDropdownPreference(
        title = title,
        items = items,
        selectedIndex = selectedIndex,
        onSelectedIndexChange = onSelectedIndexChange,
        backdrop = LocalOverlayBackdrop.current,
        modifier = modifier,
        enabled = enabled,
        showValue = showValue,
        summary = summary,
        insideMargin = insideMargin,
    )
}

@Composable
internal fun ReaderDialog(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    summary: String? = null,
    content: @Composable () -> Unit,
) {
    GlassDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        backdrop = LocalOverlayBackdrop.current,
        content = content,
    )
}

@Composable
internal fun ReaderBottomSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    insideMargin: DpSize = BottomSheetDefaults.insideMargin,
    defaultWindowInsetsPadding: Boolean = true,
    sheetMaxWidth: Dp = BottomSheetDefaults.maxWidth,
    translucent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val surface = readerSheetBackground()
    val baseMaterial = GlassMaterials.dialogGlass(surface.luminance() < 0.5f)
    val material = remember(baseMaterial, surface, translucent) {
        if (translucent) baseMaterial else baseMaterial.copy(
            third = GlassColorLayer(surface.copy(alpha = 0.94f), GlassColorBlendMode.SrcOver),
        )
    }
    GlassBottomSheet(
        show = show,
        title = title,
        startAction = startAction,
        onDismissRequest = onDismissRequest,
        backdrop = LocalOverlayBackdrop.current,
        insideMargin = insideMargin,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        sheetMaxWidth = sheetMaxWidth,
        containerColor = surface,
        material = material,
    ) { content() }
}

@Composable
internal fun ReaderAnchoredPopup(
    show: Boolean,
    onDismissRequest: () -> Unit,
    maxHeight: Dp,
    minWidth: Dp = 200.dp,
    sampleBackdrop: Boolean = true,
    anchor: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val menus = LocalRootPageMenus.current ?: LocalPageMenus.current
    val rootBackdrop = LocalOverlayBackdrop.current
    val backdrop = if (sampleBackdrop) rootBackdrop else null
    val position = remember { ReaderPopupAnchor() }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var opened by remember { mutableStateOf(false) }
    Box(Modifier.onGloballyPositioned { position.bounds = it.boundsInWindow() }) { anchor() }
    LaunchedEffect(show) {
        if (show && position.bounds != Rect.Zero) {
            bounds = position.bounds
            opened = true
        }
    }
    if (!opened) return
    val popup by rememberUpdatedState<@Composable BoxScope.() -> Unit> {
        GlassPopup(
            show = show && bounds != Rect.Zero,
            onDismissRequest = onDismissRequest,
            anchorBounds = bounds,
            backdrop = backdrop,
            sizing = GlassPopupSizing(minWidth = minWidth, maxWidth = maxOf(minWidth, 288.dp), maxHeight = maxHeight),
            content = content,
        )
    }
    DisposableEffect(menus, position) {
        menus[position] = { popup() }
        onDispose { menus.remove(position) }
    }
}

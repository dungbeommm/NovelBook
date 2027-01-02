package com.novel.book.app.presentation

import androidx.annotation.RequiresApi
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.LocalSearchSheetBackdrop
import com.novel.book.app.presentation.components.readerSheetBackground
import com.novel.book.app.presentation.components.ReaderMenuAction
import com.novel.book.app.presentation.components.ReaderBasicComponent as BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import com.novel.book.app.presentation.components.LocalInsideReaderMaterial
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
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.LocalModalSurfaceBackdrop
import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopup
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

internal val LocalOverlayBackdrop = staticCompositionLocalOf<Backdrop?> { null }
internal val LocalRootPageMenus =
    staticCompositionLocalOf<MutableMap<Any, @Composable BoxScope.() -> Unit>?> { null }

private class ReaderPopupAnchor {
    var bounds = Rect.Zero
}

@Composable
@RequiresApi(33)
internal fun GlassReaderOverlayHost(
    blurEnabled: Boolean,
    overlayTheme: @Composable (@Composable () -> Unit) -> Unit,
    externalBackdrop: Backdrop? = null,
    content: @Composable () -> Unit,
) {
    val surfaceColor = MiuixTheme.colorScheme.surface
    // Native AndroidView content cannot be recorded in a Compose layer. A caller
    // may provide a frozen, independent window sample instead (browser).
    val capture = if (externalBackdrop == null && blurEnabled && isRuntimeShaderSupported()) {
        rememberLayerBackdrop(backgroundColor = surfaceColor)
    } else null
    val backdrop = externalBackdrop ?: capture
    val menus = remember { mutableStateMapOf<Any, @Composable BoxScope.() -> Unit>() }
    CompositionLocalProvider(
        LocalOverlayBackdrop provides backdrop,
        LocalHeaderBackdrop provides backdrop,
        LocalPageMenus provides menus,
        LocalRootPageMenus provides menus,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            popupHost = { overlayTheme { MiuixPopupHost() } },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize().then(if (capture == null) Modifier else Modifier.layerBackdrop(capture))
                        .background(surfaceColor),
                ) { content() }
                val menuScope = this
                overlayTheme {
                    menus.forEach { (anchor, menu) -> key(anchor) { menu(menuScope) } }
                }
            }
        }
    }
}

// A dropdown may extend above its sheet or outside a dialog. Sample the full
// host first, then the empty modal surface, never the controls or popup itself.
@Composable
internal fun rememberDropdownBackdrop(): Backdrop? {
    val scene = LocalOverlayBackdrop.current
    if (!LocalModalGlassContent.current) return LocalPageWallpaperBackdrop.current ?: scene
    val surface = LocalModalSurfaceBackdrop.current ?: return scene
    if (scene == null || scene === surface) return scene
    return remember(scene, surface) {
        object : Backdrop by scene {
            override val isCoordinatesDependent = true

            override fun DrawScope.drawBackdrop(
                density: Density,
                coordinates: LayoutCoordinates?,
                layerBlock: (GraphicsLayerScope.() -> Unit)?,
                downscaleFactor: Float,
            ) {
                with(scene) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
                with(surface) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
            }
        }
    }
}

@Composable
@RequiresApi(33)
internal fun GlassReaderDropdownPreference(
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
        backdrop = rememberDropdownBackdrop(),
        modifier = modifier,
        enabled = enabled,
        showValue = showValue,
        summary = summary,
        insideMargin = insideMargin,
    )
}

@Composable
@RequiresApi(33)
internal fun GlassReaderSourceDropdownPreference(title: String, options: List<ReaderMenuAction>, enabled: Boolean) {
    val open = remember { mutableStateOf(false) }
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    val anchor = rememberGlassPopupAnchor()
    val backdrop = rememberDropdownBackdrop()
    val selected = options.firstOrNull { it.selected }
    val colors = MiuixTheme.colorScheme
    val actionColor = if (enabled) colors.onSurfaceVariantActions else colors.disabledOnSecondaryVariant
    LaunchedEffect(enabled) {
        if (!enabled) open.value = false
    }
    BasicComponent(
        title = title,
        modifier = Modifier.onGloballyPositioned { rowBounds = it.boundsInWindow() },
        enabled = enabled,
        onClick = { open.value = true },
        role = Role.DropdownList,
        holdDownState = open.value,
        endActions = {
            Row(Modifier.glassPopupAnchorValue(anchor), verticalAlignment = Alignment.CenterVertically) {
                selected?.let {
                    Text(
                        it.title,
                        modifier = Modifier.padding(end = 8.dp).weight(1f, fill = false),
                        style = MiuixTheme.textStyles.body2,
                        color = actionColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
    )
    PopupLayout(
        visible = open,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = fadeOut(),
    ) {
        Box(Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                show = open.value,
                onDismissRequest = { open.value = false },
                anchorBounds = rowBounds,
                anchor = anchor,
                backdrop = backdrop,
                sizing = GlassPopupSizing(maxHeight = 432.dp),
            ) {
                options.forEach { option ->
                    PopupSourceRow(option, onClick = {
                        open.value = false
                        option.onClick()
                    })
                }
            }
        }
    }
}

@Composable
@RequiresApi(33)
internal fun GlassReaderDialog(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    summary: String? = null,
    content: @Composable () -> Unit,
) {
    val backdrop = if (LocalModalGlassContent.current) LocalModalSurfaceBackdrop.current else LocalOverlayBackdrop.current
    GlassDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        content = { CompositionLocalProvider(LocalInsideReaderMaterial provides false, LocalPageWallpaperBackdrop provides LocalModalSurfaceBackdrop.current, content = content) },
    )
}

@Composable
@RequiresApi(33)
internal fun GlassReaderBottomSheet(
    scrollBody: Boolean,
    progressiveHeader: Boolean,
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    insideMargin: DpSize = BottomSheetDefaults.insideMargin,
    defaultWindowInsetsPadding: Boolean = true,
    sheetMaxWidth: Dp = BottomSheetDefaults.maxWidth,
    modifier: Modifier = Modifier,
    enableNestedScroll: Boolean = true,
    endAction: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val backdrop = if (LocalModalGlassContent.current) LocalModalSurfaceBackdrop.current else LocalOverlayBackdrop.current
    var session by remember { mutableStateOf(0) }
    val scroll = androidx.compose.runtime.key(session, title) { androidx.compose.foundation.rememberScrollState() }
    val offset: () -> Float = remember(scroll) { { scroll.value.toFloat() } }
    GlassBottomSheet(
        progressiveBlur = progressiveHeader,
        scrollOffset = if (scrollBody) offset else null,
        onDismissFinished = { session++ },
        show = show,
        enableNestedScroll = enableNestedScroll,
        modifier = modifier,
        title = title,
        startAction = startAction,
        endAction = endAction,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        insideMargin = insideMargin,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        sheetMaxWidth = sheetMaxWidth,
        containerColor = readerSheetBackground(),
        renderInRootScaffold = true,
    ) { headerPadding ->
        CompositionLocalProvider(
            LocalSearchSheetBackdrop provides LocalModalSurfaceBackdrop.current,
            LocalInsideReaderMaterial provides false,
            LocalPageWallpaperBackdrop provides LocalModalSurfaceBackdrop.current,
            LocalSheetScroll provides if (scrollBody) Modifier.verticalScroll(scroll).padding(headerPadding) else null,
        ) {
            Box(if (scrollBody) Modifier else Modifier.padding(headerPadding)) { content() }
        }
    }
}

@Composable
@RequiresApi(33)
internal fun GlassReaderHeaderPopup(
    show: Boolean,
    onShowChange: (Boolean) -> Unit,
    maxHeight: Dp,
    minWidth: Dp,
    enabled: Boolean,
    icon: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val anchor = rememberGlassPopupAnchor()
    val menus = LocalRootPageMenus.current ?: LocalPageMenus.current
    val backdrop = LocalHeaderBackdrop.current ?: LocalOverlayBackdrop.current
    GlassReaderHeaderButton(
        onClick = { onShowChange(!show) },
        enabled = enabled,
        modifier = Modifier.glassPopupAnchor(
            anchor,
            cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
            floating = true,
        ),
    ) {
        Box(Modifier.glassPopupAnchorContent(anchor)) { icon() }
    }

    // Keep the same popup in the root host through both halves of the transform.
    val popup by rememberUpdatedState<@Composable BoxScope.() -> Unit> {
        GlassTransformPopup(
            show = show,
            onDismissRequest = { onShowChange(false) },
            anchor = anchor,
            anchorContent = icon,
            backdrop = backdrop,
            sizing = GlassPopupSizing(minWidth = minWidth, maxWidth = maxOf(minWidth, 288.dp), maxHeight = maxHeight),
        ) {
            content()
        }
    }
    DisposableEffect(menus, anchor) {
        menus[anchor] = { popup() }
        onDispose { menus.remove(anchor) }
    }
}

@Composable
@RequiresApi(33)
internal fun GlassReaderAnchoredPopup(
    show: Boolean,
    onDismissRequest: () -> Unit,
    maxHeight: Dp,
    minWidth: Dp = 200.dp,
    sampleBackdrop: Boolean = true,
    anchor: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val menus = LocalRootPageMenus.current ?: LocalPageMenus.current
    val rootBackdrop = if (LocalModalGlassContent.current) LocalModalSurfaceBackdrop.current else LocalOverlayBackdrop.current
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
            content = { CompositionLocalProvider(LocalInsideReaderMaterial provides false, LocalPageWallpaperBackdrop provides LocalModalSurfaceBackdrop.current, content = content) },
        )
    }
    DisposableEffect(menus, position) {
        menus[position] = { popup() }
        onDispose { menus.remove(position) }
    }
}

internal val LocalSheetScroll = androidx.compose.runtime.staticCompositionLocalOf<Modifier?> { null }

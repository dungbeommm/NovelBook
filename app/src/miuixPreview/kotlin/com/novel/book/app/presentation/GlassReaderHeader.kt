package com.novel.book.app.presentation

import com.novel.book.app.presentation.components.LocalFixedWallpaperBackdrop
import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import com.novel.book.app.presentation.components.ReaderWallpaperLayer
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import com.novel.book.app.presentation.motion.LocalHapticConfig

internal val LocalPageMenus =
    staticCompositionLocalOf<MutableMap<Any, @Composable BoxScope.() -> Unit>> { error("A page menu requires ReaderPageBackdrop") }

internal val LocalHeaderBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
@RequiresApi(33)
internal fun GlassReaderPageBackdrop(
    captureHeader: Boolean,
    reuseWallpaperBackdrop: Boolean,
    content: @Composable (Modifier) -> Unit,
) {
    val scrollFeedback = LocalMiuixAppearance.current.scrollEndHaptic && LocalHapticConfig.current.enabled
    val surface = MiuixTheme.colorScheme.surface
    val wallpaper = LocalReaderWallpaper.current
    val sharedWallpaperBackdrop = if (reuseWallpaperBackdrop) LocalFixedWallpaperBackdrop.current else null
    val pageWallpaperBackdrop = if (sharedWallpaperBackdrop == null && wallpaper?.background != null && wallpaper.useShader) {
        rememberLayerBackdrop()
    } else null
    val wallpaperBackdrop = sharedWallpaperBackdrop ?: pageWallpaperBackdrop
    var listCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val underlay: DrawScope.() -> Unit = {
        val coordinates = listCoordinates?.takeIf { it.isAttached }
        if (coordinates != null && wallpaperBackdrop != null) {
            val scope = this
            with(wallpaperBackdrop) { drawBackdrop(density = scope, coordinates = coordinates) }
        }
    }
    val backdrop = if (captureHeader && LocalReaderBlurEnabled.current && isRuntimeShaderSupported()) {
        rememberLayerBackdrop(backgroundColor = surface, onDrawUnderlay = underlay.takeIf { wallpaperBackdrop != null })
    } else null
    val menus = remember { mutableStateMapOf<Any, @Composable BoxScope.() -> Unit>() }
    CompositionLocalProvider(
        LocalHeaderBackdrop provides backdrop,
        LocalPageWallpaperBackdrop provides wallpaperBackdrop,
        LocalPageMenus provides menus,
    ) {
        val scene = when {
            backdrop == null -> Modifier.background(wallpaperSurfaceColor(surface))
            wallpaperBackdrop != null -> Modifier.onGloballyPositioned { listCoordinates = it }.layerBackdrop(backdrop)
            else -> Modifier.layerBackdrop(backdrop)
        }
        Box(Modifier.fillMaxSize()) {
            ReaderWallpaperLayer(if (pageWallpaperBackdrop == null) Modifier else Modifier.layerBackdrop(pageWallpaperBackdrop))
            content((if (scrollFeedback) scene.scrollEndHaptic() else scene).clipToBounds())
            menus.forEach { (anchor, menu) -> key(anchor) { menu(this) } }
        }
    }
}

@Composable
@RequiresApi(33)
internal fun readerTopNavigationHeightWithGlass(): Dp {
    if (LocalReaderNavigationRail.current?.expanded != false) return 0.dp
    val insets = WindowInsets.systemBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
    return with(LocalDensity.current) {
        insets.getTop(this).toDp()
    } + GlassNavigationRailDefaults.CollapsedTop * 2 + GlassNavigationRailDefaults.CollapsedHeight
}

@Composable
@RequiresApi(33)
internal fun GlassReaderTopAppBar(
    title: String,
    expandable: Boolean = true,
    color: Color = MiuixTheme.colorScheme.surface,
    scrollBehavior: ScrollBehavior? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    hideTitleWithTopNavigation: Boolean = false,
    retainGlassStyle: Boolean = false,
    bottomContent: @Composable () -> Unit = {},
) {
    val spacedActions: @Composable RowScope.() -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
    val wide = useReaderWideLayout()
    val rail = LocalReaderNavigationRail.current
    val sharesNavigationRow = rail != null &&
        (hideTitleWithTopNavigation || landscapeNavigationItems.any { it.label == title })
    val headerTitle = if (sharesNavigationRow && rail?.expanded == false) "" else title
    val navigationClearance = if (rail != null && !sharesNavigationRow) {
        (GlassNavigationRailDefaults.CollapsedTop + GlassNavigationRailDefaults.CollapsedHeight) * (1f - rail.progress)
    } else 0.dp
    val topInsets = if (rail != null) WindowInsets.systemBars.union(WindowInsets.captionBar) else WindowInsets.statusBars
    val statusInsets = topInsets.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
    val backdrop = LocalHeaderBackdrop.current
    if (backdrop != null || retainGlassStyle) {
        GlassTopAppBar(
            modifier = Modifier.padding(top = navigationClearance),
            contentModifier = Modifier.windowInsetsPadding(statusInsets),
            title = headerTitle,
            expandable = expandable && !wide,
            progressiveBlur = backdrop != null,
            backdrop = backdrop,
            bandBrush = GlassTopAppBarDefaults.bandBrush(color),
            bandOverhang = if (wide) 4.dp else GlassTopAppBarDefaults.BandOverhang,
            backgroundAlpha = { if (wide) 0.74f else 1f },
            scrollBehavior = scrollBehavior,
            defaultWindowInsetsPadding = false,
            navigationIcon = navigationIcon,
            actions = spacedActions,
            bottomContent = bottomContent,
        )
    } else {
        TopAppBar(
            modifier = Modifier.padding(top = navigationClearance).background(color).windowInsetsPadding(statusInsets),
            title = headerTitle,
            color = color,
            expandable = expandable && !wide,
            defaultWindowInsetsPadding = false,
            scrollBehavior = scrollBehavior,
            navigationIcon = navigationIcon,
            actions = spacedActions,
            bottomContent = bottomContent,
        )
    }
}


@Composable
@RequiresApi(33)
internal fun GlassReaderOverflowMenu(
    description: String,
    show: Boolean,
    onShowChange: (Boolean) -> Unit,
    actions: List<ReaderMenuAction>,
    triggerIcon: ImageVector = ReaderIcons.More,
    inlineTrigger: Boolean = false,
    triggerSize: Dp? = null,
) {
    val anchor = rememberGlassPopupAnchor()
    val rootMenus = LocalRootPageMenus.current
    val menus = rootMenus ?: LocalPageMenus.current
    val backdrop = if (inlineTrigger) LocalPageWallpaperBackdrop.current ?: LocalOverlayBackdrop.current
        else LocalHeaderBackdrop.current ?: LocalOverlayBackdrop.current
    val icon: @Composable () -> Unit = {
        if (inlineTrigger) {
            Row { DropdownArrowEndAction(actionColor = MiuixTheme.colorScheme.onSurfaceVariantSummary) }
        } else {
            Icon(triggerIcon, description, modifier = if (triggerSize != null) Modifier.size(16.dp) else Modifier)
        }
    }
    val buttonSize = triggerSize ?: GlassTopAppBarDefaults.ButtonSize
    val buttonModifier = Modifier.glassPopupAnchor(
        anchor,
        cornerRadius = buttonSize / 2,
        floating = !inlineTrigger,
    )
    val buttonIcon: @Composable () -> Unit = {
        Box(Modifier.glassPopupAnchorContent(anchor)) { icon() }
    }
    if (inlineTrigger) {
        Box(modifier = buttonModifier) { buttonIcon() }
    } else {
        GlassIconButton(
            onClick = { onShowChange(!show) },
            modifier = buttonModifier,
            size = buttonSize,
            content = buttonIcon,
        )
    }
    val hasGroupedMenu = remember(actions) { actions.any { it.children.isNotEmpty() } }
    val popup by rememberUpdatedState<@Composable BoxScope.() -> Unit> {
        if (hasGroupedMenu && actions.any { group -> group.children.any { it.customIcon != null } }) {
            GlassSourcePopup(
                show = show,
                onDismissRequest = { onShowChange(false) },
                anchor = anchor,
                anchorContent = icon,
                actions = actions,
                backdrop = backdrop,
            )
        } else if (hasGroupedMenu) {
            GlassIconDropdownMenu(
                show = show,
                onDismissRequest = { onShowChange(false) },
                anchor = anchor,
                anchorContent = icon,
                entries = listOf(DropdownEntry(actions.map { it.toDropdownItem {} })),
                backdrop = backdrop,
                sizing = GlassPopupSizing(maxHeight = 340.dp),
                collapseOnSelection = true,
            )
        } else {
            GlassTransformPopup(
                show = show,
                onDismissRequest = { onShowChange(false) },
                anchor = anchor,
                anchorContent = icon,
                backdrop = backdrop,
                sizing = GlassPopupSizing(maxHeight = 240.dp),
            ) {
                actions.forEach { action ->
                    GlassPopupItem(
                        text = action.title,
                        icon = action.icon,
                        selected = action.selected,
                        onClick = {
                            onShowChange(false)
                            action.onClick()
                        },
                    )
                }
            }
        }
    }
    DisposableEffect(menus, anchor) {
        menus[anchor] = { popup() }
        onDispose { menus.remove(anchor) }
    }
}

package com.novel.book.app.presentation

import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import com.novel.book.app.presentation.components.ReaderWallpaperLayer
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.annotation.RequiresApi
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassCompactTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import com.novel.book.app.presentation.motion.LocalHapticConfig

internal val LocalPageMenus =
    staticCompositionLocalOf<MutableMap<Any, @Composable BoxScope.() -> Unit>> { error("A page menu requires ReaderPageBackdrop") }

internal val LocalHeaderBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Composable
@RequiresApi(33)
internal fun GlassReaderPageBackdrop(
    captureHeader: Boolean,
    content: @Composable (Modifier) -> Unit,
) = GlassReaderPageBackdrop(captureHeader, trackPagerMotion = true, content = content)

@Composable
@RequiresApi(33)
internal fun GlassReaderPageBackdrop(
    captureHeader: Boolean,
    trackPagerMotion: Boolean,
    content: @Composable (Modifier) -> Unit,
) {
    val scrollFeedback = LocalMiuixAppearance.current.scrollEndHaptic && LocalHapticConfig.current.enabled
    val surface = MiuixTheme.colorScheme.surface
    val wallpaper = LocalReaderWallpaper.current
    val wallpaperBackdrop = if (wallpaper?.background != null && wallpaper.useShader) {
        rememberLayerBackdrop()
    } else null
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
        val pageInsets = LocalReaderPageHorizontalInsets.current
        val pageModifier = if (pageInsets == null) scene else scene.windowInsetsPadding(pageInsets)
        Box(Modifier.fillMaxSize()) {
            ReaderWallpaperLayer(if (wallpaperBackdrop == null) Modifier else Modifier.layerBackdrop(wallpaperBackdrop), trackPagerMotion)
            content((if (scrollFeedback) pageModifier.scrollEndHaptic() else pageModifier).clipToBounds())
            menus.forEach { (anchor, menu) -> key(anchor) { menu(this) } }
        }
    }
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
    titleAlpha: () -> Float = { 1f },
    backgroundAlpha: () -> Float = { 1f },
    contentScrolled: Boolean? = null,
    clipToPageInsets: Boolean = false,
    expandedContent: (@Composable () -> Unit)? = null,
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
    val contentModifier = if (wide) {
        val safeInsets = WindowInsets.systemBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
        val horizontalInsets = LocalReaderPageHorizontalInsets.current ?: safeInsets.only(WindowInsetsSides.Horizontal)
        Modifier.windowInsetsPadding(horizontalInsets).windowInsetsPadding(safeInsets.only(WindowInsetsSides.Top))
    } else {
        Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top))
    }
    // Content padding alone does not constrain the blur band or the opaque fallback.
    val pageInsets = LocalReaderPageHorizontalInsets.current
    val headerClip = if (clipToPageInsets && pageInsets != null && rail != null) {
        Modifier.drawWithContent {
            if (rail.progress <= 0f) drawContent()
            else clipRect(
                left = pageInsets.getLeft(this, layoutDirection).toFloat(),
                right = size.width - pageInsets.getRight(this, layoutDirection),
            ) { this@drawWithContent.drawContent() }
        }
    } else Modifier
    val backdrop = LocalHeaderBackdrop.current
    val blurMode = if (LocalReaderBlurEnabled.current) LocalMiuixAppearance.current.backdropBlur else MiuixBackdropBlur.OFF
    val blurOff = blurMode == MiuixBackdropBlur.OFF
    val scrolled by remember(scrollBehavior, contentScrolled) {
        derivedStateOf {
            contentScrolled ?: (scrollBehavior?.state?.let { it.contentOffset < -1f || it.overscrollOffset < -1f } ?: true)
        }
    }
    if (backdrop != null || blurOff) {
        val gaussian = blurMode == MiuixBackdropBlur.GAUSSIAN
        val bandColor = if (wide) MiuixTheme.colorScheme.surface else color
        val bandBrush = remember(bandColor, gaussian) {
            if (gaussian) SolidColor(Color.Transparent) else GlassTopAppBarDefaults.bandBrush(bandColor)
        }
        val centerObstructionStart = if (!sharesNavigationRow && rail != null && !rail.expanded && rail.collapsedWidth > 0.dp) {
            rail.collapsedStart
        } else {
            Dp.Unspecified
        }
        Box(headerClip) {
            if (gaussian && backdrop != null) {
                val surface = MiuixTheme.colorScheme.surface
                // Keep the Gaussian sample visible with a half-opacity surface tint.
                val blurColors = BlurDefaults.blurColors(
                    blendColors = listOf(BlendColorEntry(surface.copy(alpha = 0.50f))),
                )
                Box(
                    Modifier.matchParentSize().graphicsLayer { this.alpha = backgroundAlpha().coerceIn(0f, 1f) }.textureBlur(
                        backdrop = backdrop,
                        shape = RectangleShape,
                        blurRadius = 10f,
                        colors = blurColors,
                    ),
                )
            }
            GlassTopAppBar(
                contentModifier = contentModifier,
                title = title,
                isContentScrolled = scrolled,
                expandable = expandable && !wide,
                progressiveBlur = blurMode == MiuixBackdropBlur.PROGRESSIVE,
                backdrop = backdrop,
                bandBrush = bandBrush,
                scrollBehavior = scrollBehavior,
                titleAlpha = { titleAlpha() * (if (sharesNavigationRow) rail?.progress ?: 1f else 1f) },
                backgroundAlpha = backgroundAlpha,
                centerObstructionStart = centerObstructionStart,
                defaultWindowInsetsPadding = false,
                navigationIcon = navigationIcon,
                actions = spacedActions,
                expandedContent = expandedContent,
                bottomContent = bottomContent,
            )
        }
    } else {
        val barColor = color.copy(alpha = color.alpha * backgroundAlpha().coerceIn(0f, 1f))
        if (expandedContent != null) {
            GlassCompactTopAppBar(
                title = title,
                modifier = headerClip.background(barColor).then(contentModifier),
                titleColor = MiuixTheme.colorScheme.onSurface,
                titleAlpha = titleAlpha,
                subtitle = "",
                scrollBehavior = scrollBehavior,
                defaultWindowInsetsPadding = false,
                navigationIcon = navigationIcon,
                actions = spacedActions,
                bottomContent = bottomContent,
                expandedContent = expandedContent,
                titleObstructionStart = { Dp.Unspecified },
                titleStartProgress = { 0f },
            )
            return
        }
        TopAppBar(
            modifier = headerClip.background(barColor).then(contentModifier),
            title = if (sharesNavigationRow && rail?.expanded == false) "" else title,
            color = barColor,
            titleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = titleAlpha().coerceIn(0f, 1f)),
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
    val modalInline = inlineTrigger && LocalModalGlassContent.current && actions.any { it.children.isNotEmpty() }
    val backdrop = if (modalInline) rememberDropdownBackdrop()
        else if (inlineTrigger) LocalPageWallpaperBackdrop.current ?: LocalOverlayBackdrop.current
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
            onClick = { onShowChange(true) },
            modifier = buttonModifier,
            size = buttonSize,
            content = buttonIcon,
        )
    }
    val hasGroupedMenu = remember(actions) { actions.any { it.children.isNotEmpty() } }
    val popup: @Composable BoxScope.() -> Unit = {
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
    if (modalInline) {
        // Match GlassReaderDropdownPreference's native modal host; a root-page
        // menu would sit under the sheet instead of above it.
        val visible = remember { mutableStateOf(show) }
        LaunchedEffect(show) { visible.value = show }
        PopupLayout(
            visible = visible,
            enableWindowDim = false,
            enableBackHandler = false,
            enterTransition = EnterTransition.None,
            exitTransition = fadeOut(),
        ) {
            Box(Modifier.fillMaxSize()) { popup() }
        }
    } else {
        // Publish the lifted popup after successful composition, like the pinned
        // Miuix example's TopLayerState / TopLayerEntry. The host keeps its anchor
        // identity and exit animation while receiving the current show/content.
        val entry = remember { mutableStateOf<@Composable BoxScope.() -> Unit>({}) }
        SideEffect { entry.value = popup }
        DisposableEffect(menus, anchor) {
            menus[anchor] = { entry.value(this) }
            onDispose { menus.remove(anchor) }
        }
    }
}

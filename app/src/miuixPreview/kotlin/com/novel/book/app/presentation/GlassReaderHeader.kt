package com.novel.book.app.presentation

import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderMenuAction
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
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
internal fun GlassReaderPageBackdrop(content: @Composable (Modifier) -> Unit) {
    val scrollFeedback = LocalMiuixAppearance.current.scrollEndHaptic && LocalHapticConfig.current.enabled
    val surface = MiuixTheme.colorScheme.surface
    val backdrop = if (LocalReaderBlurEnabled.current && isRuntimeShaderSupported()) {
        rememberLayerBackdrop(backgroundColor = surface)
    } else {
        null
    }
    val menus = remember { mutableStateMapOf<Any, @Composable BoxScope.() -> Unit>() }
    CompositionLocalProvider(LocalHeaderBackdrop provides backdrop, LocalPageMenus provides menus) {
        val scene = if (backdrop == null) Modifier.background(surface) else Modifier.layerBackdrop(backdrop)
        Box(Modifier.fillMaxSize()) {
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
    if (backdrop != null) {
        GlassTopAppBar(
            modifier = Modifier.padding(top = navigationClearance),
            contentModifier = Modifier.windowInsetsPadding(statusInsets),
            title = headerTitle,
            expandable = expandable && !wide,
            progressiveBlur = true,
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
    val backdrop = if (rootMenus == null) LocalHeaderBackdrop.current else LocalOverlayBackdrop.current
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
    val hasMenuIcons = remember(actions) {
        actions.any { action ->
            action.icon != null || action.customIcon != null ||
                action.children.any { it.icon != null || it.customIcon != null }
        }
    }
    var expandedGroupIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(show) {
        if (show) expandedGroupIndex = null
    }
    val dismiss = remember(onShowChange) { { onShowChange(false) } }
    val groupedSizing = remember { GlassPopupSizing(maxHeight = 340.dp) }
    val popup by rememberUpdatedState<@Composable BoxScope.() -> Unit> {
        if (hasGroupedMenu && hasMenuIcons) {
            GlassTransformPopup(
                show = show,
                onDismissRequest = dismiss,
                anchor = anchor,
                anchorContent = icon,
                backdrop = backdrop,
                sizing = groupedSizing,
            ) {
                actions.forEachIndexed { index, action ->
                    key(action.title) {
                        GlassGroupedMenuSection(
                            action = action,
                            showTopDivider = index > 0,
                            expanded = expandedGroupIndex == index,
                            onToggleExpand = {
                                expandedGroupIndex = if (expandedGroupIndex == index) null else index
                            },
                            onDismiss = dismiss,
                        )
                    }
                }
            }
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

private val GlassGroupExpandEnter = expandVertically(
    animationSpec = spring(dampingRatio = 0.88f, stiffness = 520f),
    expandFrom = Alignment.Top,
) + fadeIn(tween(150, easing = FastOutSlowInEasing))

private val GlassGroupExpandExit = shrinkVertically(
    animationSpec = spring(dampingRatio = 0.92f, stiffness = 580f),
    shrinkTowards = Alignment.Top,
) + fadeOut(tween(100))

private val GlassChevronSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 520f)

@Composable
private fun GlassGroupedMenuSection(
    action: ReaderMenuAction,
    showTopDivider: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    if (showTopDivider) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(0.5.dp)
                .background(cs.dividerLine.copy(alpha = 0.55f)),
        )
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) -90f else 0f,
        animationSpec = GlassChevronSpring,
        label = "glassMenuChevron",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (action.children.isNotEmpty()) {
                    onToggleExpand()
                } else {
                    onDismiss()
                    action.onClick()
                }
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            action.customIcon != null -> {
                action.customIcon.invoke(Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
            }
            action.icon != null -> {
                Icon(
                    action.icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = cs.onSurface,
                )
                Spacer(Modifier.width(12.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = action.title,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!action.summary.isNullOrBlank() && !expanded) {
                Text(
                    text = action.summary,
                    style = MiuixTheme.textStyles.body2,
                    color = cs.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (action.children.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Icon(
                ReaderIcons.ChevronForward,
                contentDescription = null,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
                tint = cs.onSurfaceVariantActions,
            )
        }
    }
    if (action.children.isNotEmpty()) {
        AnimatedVisibility(
            visible = expanded,
            enter = GlassGroupExpandEnter,
            exit = GlassGroupExpandExit,
            label = "glassMenuGroupExpand",
        ) {
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(0.5.dp)
                        .background(cs.dividerLine.copy(alpha = 0.45f)),
                )
                action.children.forEach { child ->
                    key(child.title) {
                        GlassGroupedChildRow(child = child, onDismiss = onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassGroupedChildRow(
    child: ReaderMenuAction,
    onDismiss: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onDismiss()
                child.onClick()
            }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            child.customIcon != null -> {
                child.customIcon.invoke(Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
            }
            child.icon != null -> {
                Icon(
                    child.icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = if (child.selected) cs.primary else cs.onSurface,
                )
                Spacer(Modifier.width(12.dp))
            }
        }
        Text(
            text = child.title,
            style = MiuixTheme.textStyles.body1,
            fontWeight = if (child.selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (child.selected) cs.primary else cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (child.selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                ReaderIcons.Ok,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = cs.primary,
            )
        }
    }
}

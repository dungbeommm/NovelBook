package com.novel.book.app.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import com.styropyr0.prismal.components.PrismalGlassToggle
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.preference.SwitchPreference
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderBasicComponent
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.readerNavigationItems
import com.novel.book.app.presentation.motion.LocalHapticConfig
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.components.LocalPrismalBottomTabHighlightedIndex
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import com.styropyr0.prismal.components.PrismalGlassButton
import com.styropyr0.prismal.components.PrismalGlassMenu
import com.styropyr0.prismal.components.PrismalGlassMenuItem
import com.styropyr0.prismal.components.prismalMenuAnchor
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.prismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalCanvasSource
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Inline surfaces only sample the wallpaper/background sibling. Chrome and
// separate-window menus may sample the page; never feed the page into itself.
internal val LocalPrismalPageBackdrop = staticCompositionLocalOf<PrismalBackdrop?> { null }
internal val LocalPrismalChromeBackdrop = staticCompositionLocalOf<PrismalBackdrop?> { null }

@Composable
internal fun prismalInlineBackdrop(): PrismalBackdrop {
    val color = MiuixTheme.colorScheme.surface
    val fallback = rememberPrismalCanvasSource { drawRect(color) }
    return LocalPrismalPageBackdrop.current ?: fallback
}

@Composable
internal fun Modifier.prismalReaderPanel(
    backdrop: PrismalBackdrop,
    corner: Dp,
    tint: Color,
    opacity: Float,
): Modifier {
    backdrop.readSamplingState()
    val density = LocalDensity.current
    return drawPrismalGlass(
        backdrop = backdrop,
        shape = { PrismalRoundedRectangle(corner) },
        effects = prismalGlassEffects(density, luminance = tint.luminance()),
        onDrawSurface = { drawRect(tint.copy(alpha = opacity.coerceIn(0f, 1f))) },
        depthShadow = null,
    )
}

@Composable
internal fun PrismalReaderScene(
    modifier: Modifier,
    background: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val surface = MiuixTheme.colorScheme.background
    val capture = rememberPrismalGlassLayer()
    val blur = LocalReaderBlurEnabled.current
    val fallback = rememberPrismalCanvasSource { drawRect(surface) }
    Box(modifier.background(surface)) {
        Box(Modifier.matchParentSize().then(if (blur) Modifier.prismalGlassLayer(capture) else Modifier)) {
            background()
        }
        CompositionLocalProvider(LocalPrismalPageBackdrop provides if (blur) capture else fallback) {
            // Keep page contents legible over artwork, but retain real glass on panels.
            Box(Modifier.matchParentSize().background(surface.copy(alpha = 0.72f)))
            Box(Modifier.fillMaxSize()) { content() }
        }
    }
}

@Composable
internal fun PrismalReaderHeaderButton(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val palette = MiuixTheme.colorScheme
    val backdrop = prismalInlineBackdrop()
    backdrop.readSamplingState()
    PrismalGlassButton(
        onClick = { if (enabled) onClick() },
        backdrop = backdrop,
        modifier = if (enabled) modifier.size(44.dp) else modifier.size(44.dp).alpha(0.42f)
            .clearAndSetSemantics { disabled() },
        isInteractive = enabled,
        surfaceColor = palette.surfaceContainer.copy(alpha = 0.36f),
        height = null,
        contentPadding = PaddingValues(0.dp),
        hapticFeedback = LocalHapticConfig.current.enabled,
    ) { content() }
}

@Composable
internal fun PrismalReaderBottomNavigation(
    backdrop: PrismalBackdrop,
    selectedPage: Int,
    searchOpen: Boolean,
    visible: Boolean,
    smooth: Boolean,
    onSelectPage: (Int) -> Unit,
    toggleSearch: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val searchIndex = readerNavigationItems.size
    val active = if (searchOpen) searchIndex else selectedPage.coerceIn(0, searchIndex - 1)
    val activeState = rememberUpdatedState(active)
    val selectState = rememberUpdatedState(onSelectPage)
    val searchState = rememberUpdatedState(toggleSearch)
    val searchOpenState = rememberUpdatedState(searchOpen)
    val select: (Int) -> Unit = remember {
        { index ->
            if (index == searchIndex) {
                if (!searchOpenState.value) searchState.value()
            } else selectState.value(index)
        }
    }
    val selected: () -> Int = remember { { activeState.value } }
    backdrop.readSamplingState()
    AnimatedVisibility(
        visible = visible,
        enter = if (smooth) fadeIn() + expandVertically() else EnterTransition.None,
        exit = if (smooth) fadeOut() + shrinkVertically() else ExitTransition.None,
    ) {
        PrismalGlassBottomTabs(
            selectedTabIndex = selected,
            onTabSelected = select,
            backdrop = backdrop,
            tabsCount = searchIndex + 1,
            modifier = Modifier.fillMaxWidth().height(58.dp),
            tintDropletContent = false,
            dropletContentTint = colors.primary,
            adaptiveLuminance = true,
            luminance = { colors.surface.luminance() },
            hapticFeedback = LocalHapticConfig.current.enabled,
        ) {
            readerNavigationItems.forEachIndexed { index, (_, item) ->
                val highlighted = LocalPrismalBottomTabHighlightedIndex.current() == index
                val tint = if (highlighted) colors.primary else colors.onSurface
                PrismalGlassBottomTab(
                    onClick = { if (visible) select(index) },
                    modifier = Modifier.semantics { this.selected = active == index },
                ) {
                    Icon(item.icon, item.label, modifier = Modifier.size(23.dp), tint = tint)
                    Text(item.label, style = MiuixTheme.textStyles.footnote2, color = tint, maxLines = 1)
                }
            }
            val highlighted = LocalPrismalBottomTabHighlightedIndex.current() == searchIndex
            val tint = if (highlighted) colors.primary else colors.onSurface
            PrismalGlassBottomTab(
                onClick = { if (visible) { if (searchOpen) toggleSearch() else select(searchIndex) } },
                modifier = Modifier.semantics { this.selected = active == searchIndex },
            ) {
                Icon(if (searchOpen) ReaderIcons.Back else ReaderIcons.Search, if (searchOpen) "Thoát tìm kiếm" else "Tìm kiếm",
                    modifier = Modifier.size(23.dp), tint = tint)
                Text("Tìm kiếm", style = MiuixTheme.textStyles.footnote2, color = tint, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun PrismalReaderDropdownPreference(
    backdrop: PrismalBackdrop,
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    showValue: Boolean,
    summary: String?,
    insideMargin: PaddingValues,
) {
    var expanded by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val colors = MiuixTheme.colorScheme
    ReaderBasicComponent(
        modifier = modifier.prismalMenuAnchor { bounds = it },
        title = title,
        summary = summary,
        enabled = enabled,
        insideMargin = insideMargin,
        endActions = if (showValue) ({ Text(items.getOrNull(selectedIndex).orEmpty(), color = colors.onSurfaceSecondary) }) else null,
        onClick = { if (enabled) expanded = true },
    )
    PrismalGlassMenu(
        expanded = expanded && enabled,
        onDismissRequest = { expanded = false },
        anchorBounds = bounds,
        backdrop = backdrop,
        width = 230.dp,
        surfaceColor = colors.surfaceContainer.copy(alpha = 0.82f),
    ) {
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
            items.forEachIndexed { index, text ->
                PrismalGlassMenuItem(
                    text = text,
                    selected = index == selectedIndex,
                    textColor = colors.onSurface,
                    selectedColor = colors.primary,
                    onClick = {
                        expanded = false
                        onSelectedIndexChange(index)
                    },
                )
            }
        }
    }
}

// Use the real draggable Prismal switch for ordinary preference rows. Keep the
// stock disabled control and custom trailing-action rows unchanged.
@Composable
internal fun ReaderPrismalSwitchPreference(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    startAction: @Composable (() -> Unit)? = null,
) {
    if (!usePrismalGlass() || !enabled) {
        SwitchPreference(
            title = title, checked = checked, onCheckedChange = onCheckedChange,
            modifier = modifier, summary = summary, enabled = enabled,
            insideMargin = insideMargin, startAction = startAction,
        )
        return
    }
    val colors = MiuixTheme.colorScheme
    val backdrop = prismalInlineBackdrop()
    ReaderBasicComponent(
        title = title, summary = summary, modifier = modifier, insideMargin = insideMargin,
        startAction = startAction,
        onClick = { onCheckedChange(!checked) },
        role = Role.Switch,
        endActions = {
            PrismalGlassToggle(
                selected = { checked },
                onSelect = onCheckedChange,
                backdrop = backdrop,
                adaptiveLuminance = true,
                luminance = { colors.surface.luminance() },
                accentColor = colors.primary,
                hapticFeedback = LocalHapticConfig.current.enabled,
            )
        },
    )
}

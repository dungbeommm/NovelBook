package com.novel.book.app.presentation

import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import com.novel.book.app.presentation.motion.LocalHapticConfig

@Composable
internal fun ReaderPageBackdrop(content: @Composable (Modifier) -> Unit) {
    if (useMiuixGlass()) {
        GlassReaderPageBackdrop(content)
        return
    }
    val scrollFeedback = LocalMiuixAppearance.current.scrollEndHaptic && LocalHapticConfig.current.enabled
    val scene = Modifier.background(wallpaperSurfaceColor(MiuixTheme.colorScheme.surface))
    content(if (scrollFeedback) scene.scrollEndHaptic() else scene)
}

@Composable
internal fun readerTopNavigationHeight(): Dp =
    if (useMiuixGlass()) readerTopNavigationHeightWithGlass() else 0.dp

@Composable
internal fun ReaderTopAppBar(
    title: String,
    expandable: Boolean = true,
    color: Color = MiuixTheme.colorScheme.surface,
    scrollBehavior: ScrollBehavior? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    hideTitleWithTopNavigation: Boolean = false,
    bottomContent: @Composable () -> Unit = {},
) {
    if (useMiuixGlass()) {
        GlassReaderTopAppBar(
            title,
            expandable,
            color,
            scrollBehavior,
            navigationIcon,
            actions,
            hideTitleWithTopNavigation,
            bottomContent,
        )
        return
    }
    val spacedActions: @Composable RowScope.() -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
    val useExpandedTitle = expandable && !useReaderWideLayout()
    val statusInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
    TopAppBar(
        modifier = Modifier.background(color).windowInsetsPadding(statusInsets),
        title = title,
        color = color,
        expandable = useExpandedTitle,
        defaultWindowInsetsPadding = false,
        scrollBehavior = scrollBehavior,
        navigationIcon = navigationIcon,
        actions = spacedActions,
        bottomContent = bottomContent,
    )
}

package com.novel.book.app.presentation

import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import androidx.compose.runtime.CompositionLocalProvider
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.novel.book.app.presentation.components.ReaderWallpaperLayer
import com.novel.book.app.presentation.components.wallpaperSurfaceColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.glass.GlassCompactTopAppBar
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import com.novel.book.app.presentation.motion.LocalHapticConfig

@Composable
internal fun ReaderPageBackdrop(
    captureHeader: Boolean = true,
    content: @Composable (Modifier) -> Unit,
) = ReaderPageBackdrop(captureHeader, trackPagerMotion = true, content = content)

@Composable
internal fun ReaderPageBackdrop(
    captureHeader: Boolean = true,
    trackPagerMotion: Boolean,
    content: @Composable (Modifier) -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderPageBackdrop(captureHeader, trackPagerMotion, content)
        return
    }
    val scrollFeedback = LocalMiuixAppearance.current.scrollEndHaptic && LocalHapticConfig.current.enabled
    val scene = Modifier.background(wallpaperSurfaceColor(MiuixTheme.colorScheme.surface))
    val page = if (scrollFeedback) scene.scrollEndHaptic() else scene
    val wallpaper = LocalReaderWallpaper.current
    if (wallpaper?.background != null) {
        val pageCapture = if (wallpaper.useShader) rememberLayerBackdrop() else null
        Box(Modifier.fillMaxSize()) {
            ReaderWallpaperLayer(if (pageCapture == null) Modifier else Modifier.layerBackdrop(pageCapture), trackPagerMotion)
            CompositionLocalProvider(LocalPageWallpaperBackdrop provides pageCapture) { content(page) }
        }
    } else content(page)
}

@Composable
internal fun ReaderTopAppBar(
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
    if (useMiuixGlass()) {
        GlassReaderTopAppBar(
            title,
            expandable,
            color,
            scrollBehavior,
            navigationIcon,
            actions,
            hideTitleWithTopNavigation,
            titleAlpha = titleAlpha,
            backgroundAlpha = backgroundAlpha,
            contentScrolled = contentScrolled,
            clipToPageInsets = clipToPageInsets,
            expandedContent = expandedContent,
            bottomContent = bottomContent,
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
    val barColor = color.copy(alpha = color.alpha * backgroundAlpha().coerceIn(0f, 1f))
    val headerBackground = Modifier.background(barColor)
    if (expandedContent != null) {
        GlassCompactTopAppBar(
            title = title,
            modifier = headerBackground.windowInsetsPadding(statusInsets),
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
        modifier = headerBackground.windowInsetsPadding(statusInsets),
        title = title,
        color = barColor,
        titleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = titleAlpha().coerceIn(0f, 1f)),
        expandable = useExpandedTitle,
        defaultWindowInsetsPadding = false,
        scrollBehavior = scrollBehavior,
        navigationIcon = navigationIcon,
        actions = spacedActions,
        bottomContent = bottomContent,
    )
}

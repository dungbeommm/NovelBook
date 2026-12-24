package com.novel.book.app.presentation

import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import androidx.compose.runtime.CompositionLocalProvider
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import com.styropyr0.prismal.sources.prismalGlassLayer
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
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import com.novel.book.app.presentation.motion.LocalHapticConfig

@Composable
internal fun ReaderPageBackdrop(
    captureHeader: Boolean = true,
    content: @Composable (Modifier) -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderPageBackdrop(captureHeader, content)
        return
    }
    val scrollFeedback = LocalMiuixAppearance.current.scrollEndHaptic && LocalHapticConfig.current.enabled
    val scene = Modifier.background(wallpaperSurfaceColor(MiuixTheme.colorScheme.surface))
    val page = if (scrollFeedback) scene.scrollEndHaptic() else scene
    val wallpaper = LocalReaderWallpaper.current
    if (usePrismalGlass()) {
        val sample = LocalReaderBlurEnabled.current
        val prismalSource = if (sample) rememberPrismalGlassLayer() else null
        val pageCapture = if (wallpaper?.background != null && wallpaper.useShader) rememberLayerBackdrop() else null
        Box(Modifier.fillMaxSize()) {
            // Only the wallpaper is the inline source, never the controls above it.
            Box(Modifier.matchParentSize()
                .then(if (prismalSource != null) Modifier.prismalGlassLayer(prismalSource) else Modifier)
                .background(MiuixTheme.colorScheme.surface)) {
                ReaderWallpaperLayer(if (pageCapture == null) Modifier else Modifier.layerBackdrop(pageCapture))
            }
            CompositionLocalProvider(
                LocalPageWallpaperBackdrop provides pageCapture,
                LocalPrismalPageBackdrop provides prismalSource,
            ) { content(page) }
        }
    } else if (wallpaper?.background != null) {
        val pageCapture = if (wallpaper.useShader) rememberLayerBackdrop() else null
        Box(Modifier.fillMaxSize()) {
            ReaderWallpaperLayer(if (pageCapture == null) Modifier else Modifier.layerBackdrop(pageCapture))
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
    val hasWallpaper = LocalReaderWallpaper.current?.background != null
    val prismal = usePrismalGlass()
    val headerBackground = if (prismal) {
        Modifier.prismalReaderPanel(prismalInlineBackdrop(), 0.dp, color, 0.74f)
    } else if (hasWallpaper) {
        val tint = color.copy(alpha = color.alpha * StandardWallpaperChromeOpacity)
        Modifier.drawWithCache {
            val fadeStart = (size.height - 18.dp.toPx()).coerceAtLeast(0f) / size.height.coerceAtLeast(1f)
            val brush = Brush.verticalGradient(
                0f to tint,
                fadeStart to tint,
                1f to tint.copy(alpha = 0f),
            )
            onDrawBehind { drawRect(brush) }
        }
    } else {
        Modifier.background(color)
    }
    TopAppBar(
        modifier = headerBackground.windowInsetsPadding(statusInsets),
        title = title,
        color = if (hasWallpaper || prismal) Color.Transparent else color,
        expandable = useExpandedTitle,
        defaultWindowInsetsPadding = false,
        scrollBehavior = scrollBehavior,
        navigationIcon = navigationIcon,
        actions = spacedActions,
        bottomContent = bottomContent,
    )
}

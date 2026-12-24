package com.novel.book.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.LocalReaderWallpaper
import com.novel.book.app.presentation.components.ReaderIconButton as IconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal const val StandardWallpaperChromeOpacity = 0.80f

@Composable
internal fun standardChromeColor(color: Color): Color =
    if (LocalReaderWallpaper.current?.background != null) {
        color.copy(alpha = color.alpha * StandardWallpaperChromeOpacity)
    } else color

@Composable
internal fun ReaderGlassScene(
    modifier: Modifier,
    background: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    if (usePrismalGlass()) {
        PrismalReaderScene(modifier, background, content)
        return
    }
    if (useMiuixGlass()) {
        GlassReaderScene(modifier, background, content)
        return
    }
    val surface = MiuixTheme.colorScheme.background
    Box(modifier.background(surface)) {
        Box(Modifier.matchParentSize()) { background() }
        Box(Modifier.matchParentSize().background(surface.copy(alpha = 0.90f)))
        content()
    }
}

@Composable
internal fun Modifier.readerGlassPanel(
    corner: Dp,
    fill: Color = MiuixTheme.colorScheme.surface,
    tintOpacity: Float = 0.70f,
): Modifier = if (usePrismalGlass()) {
    prismalReaderPanel(prismalInlineBackdrop(), corner, fill, tintOpacity)
} else if (useMiuixGlass()) {
    readerGlassPanelWithGlass(corner, fill, tintOpacity)
} else {
    clip(RoundedCornerShape(corner)).background(fill.copy(alpha = tintOpacity))
}

@Composable
internal fun ReaderGlassHeaderButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (usePrismalGlass()) {
        PrismalReaderHeaderButton(onClick, enabled, modifier, content)
        return
    }
    if (useMiuixGlass()) {
        GlassReaderHeaderButton(onClick, enabled, modifier, content)
        return
    }
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        minWidth = 44.dp,
        minHeight = 44.dp,
        backgroundColor = standardChromeColor(MiuixTheme.colorScheme.surfaceContainer),
    ) { content() }
}

@Composable
internal fun ReaderForegroundArtwork(
    modifier: Modifier,
    background: Brush,
    tint: Color,
    content: @Composable (Modifier) -> Unit,
) {
    if (useMiuixGlass()) {
        GlassReaderForegroundArtwork(modifier, background, tint, content)
        return
    }
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        content(Modifier)
    }
}

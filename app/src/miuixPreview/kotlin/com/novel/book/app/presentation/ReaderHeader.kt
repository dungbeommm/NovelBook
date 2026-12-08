package com.novel.book.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val LocalHeaderBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
internal fun ReaderPageBackdrop(content: @Composable (Modifier) -> Unit) {
    val surface = MiuixTheme.colorScheme.surface
    val backdrop = if (LocalReaderBlurEnabled.current && isRuntimeShaderSupported()) {
        rememberLayerBackdrop(backgroundColor = surface)
    } else {
        null
    }
    CompositionLocalProvider(LocalHeaderBackdrop provides backdrop) {
        val scene = if (backdrop == null) Modifier.background(surface) else Modifier.layerBackdrop(backdrop)
        content(scene.clipToBounds())
    }
}

@Composable
internal fun ReaderTopAppBar(
    title: String,
    expandable: Boolean = true,
    color: Color = MiuixTheme.colorScheme.surface,
    scrollBehavior: ScrollBehavior? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    val statusInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
    val backdrop = LocalHeaderBackdrop.current
    if (backdrop != null) {
        GlassTopAppBar(
            contentModifier = Modifier.windowInsetsPadding(statusInsets),
            title = title,
            expandable = expandable,
            progressiveBlur = true,
            backdrop = backdrop,
            bandBrush = GlassTopAppBarDefaults.bandBrush(color),
            scrollBehavior = scrollBehavior,
            defaultWindowInsetsPadding = false,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    } else {
        TopAppBar(
            modifier = Modifier.background(color).windowInsetsPadding(statusInsets),
            title = title,
            color = color,
            expandable = expandable,
            defaultWindowInsetsPadding = false,
            scrollBehavior = scrollBehavior,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    }
}

package com.novel.book.app.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import com.novel.book.app.presentation.useGlassCards
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassActionBar
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.LocalModalGlassContent
import top.yukonga.miuix.kmp.glass.LocalModalSurfaceBackdrop
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Immutable
internal data class ReaderGlassAction(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val contentDescription: String = label,
)

internal data class ReaderActionBarCapture(val backdrop: Backdrop?, val modifier: Modifier)

/**
 * Like GlassReaderPageBackdrop, record the content and its wallpaper underlay.
 * Apply this modifier to the list/grid sibling of the bar, NEVER their shared parent:
 * Kyant/Frosted reject sampling an ancestor layer to avoid a self-capture cycle.
 */
@Composable
internal fun rememberReaderActionBarCapture(enabled: Boolean = true): ReaderActionBarCapture {
    val renderGlass = enabled && useGlassCards() && isRuntimeShaderSupported()
    if (!renderGlass) return ReaderActionBarCapture(null, Modifier)
    val surface = MiuixTheme.colorScheme.surface
    val wallpaper = LocalPageWallpaperBackdrop.current ?: LocalFixedWallpaperBackdrop.current
    var listCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val underlay: DrawScope.() -> Unit = {
        val coordinates = listCoordinates?.takeIf { it.isAttached }
        if (coordinates != null && wallpaper != null) {
            val scope = this
            with(wallpaper) { drawBackdrop(density = scope, coordinates = coordinates) }
        }
    }
    val capture = rememberLayerBackdrop(
        backgroundColor = surface,
        onDrawUnderlay = underlay.takeIf { wallpaper != null },
    )
    val modifier = if (wallpaper != null) {
        Modifier.onGloballyPositioned { listCoordinates = it }.layerBackdrop(capture)
    } else Modifier.layerBackdrop(capture)
    return ReaderActionBarCapture(capture, modifier)
}

/** Shared adapter to the upstream contextual capsule, not a navigation selector. */
@Composable
internal fun ReaderGlassActionBar(
    items: List<ReaderGlassAction>,
    onAction: (Int) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    enterDelayMillis: Long = 0L,
    defaultWindowInsetsPadding: Boolean = true,
    explicitBackdrop: Backdrop? = null,
) {
    val renderGlass = useGlassCards() && isRuntimeShaderSupported()
    val fallback = rememberSolidMaterialBackdrop(MiuixTheme.colorScheme.surface)
    val live = if (LocalModalGlassContent.current) LocalModalSurfaceBackdrop.current
        else explicitBackdrop ?: LocalPageWallpaperBackdrop.current ?: LocalFixedWallpaperBackdrop.current
    val shadeMiuix = renderGlass && LocalGlassRenderer.current == GlassRenderer.Miuix
    val navigationItems = remember(items) {
        items.map { GlassNavigationItem(icon = it.icon, label = it.label, contentDescription = it.contentDescription) }
    }
    GlassActionBar(
        items = navigationItems,
        onAction = { index -> if (visible && items.getOrNull(index)?.enabled == true) onAction(index) },
        backdrop = if (renderGlass) live ?: fallback else null,
        modifier = modifier,
        visible = visible,
        enterDelayMillis = enterDelayMillis,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        stroke = if (renderGlass) GlassNavigationBarDefaults.stroke() else null,
        material = if (renderGlass) GlassNavigationBarDefaults.material() else null,
        shadow = if (renderGlass) GlassShadows.Float else null,
        enabledItems = items.map { it.enabled },
        shading = shadeMiuix,
    )
}

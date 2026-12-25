package com.novel.book.app.presentation

import androidx.annotation.RequiresApi
import com.novel.book.app.presentation.components.LocalPageWallpaperBackdrop
import com.novel.book.app.presentation.components.LocalFixedWallpaperBackdrop
import com.novel.book.app.presentation.components.rememberSolidMaterialBackdrop
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val LocalSceneBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
@RequiresApi(33)
internal fun GlassReaderScene(
    modifier: Modifier,
    background: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val surface = MiuixTheme.colorScheme.background
    val backdrop = if (LocalReaderBlurEnabled.current && isRuntimeShaderSupported()) {
        rememberLayerBackdrop(backgroundColor = surface)
    } else null
    Box(modifier.background(surface)) {
        Box(Modifier.matchParentSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
            background()
        }
        CompositionLocalProvider(LocalSceneBackdrop provides backdrop) {
            Box(Modifier.matchParentSize().readerGlassPanelWithGlass(0.dp, surface, tintOpacity = 0.78f))
            Box(Modifier.fillMaxSize()) { content() }
        }
    }
}

@Composable
@RequiresApi(33)
internal fun Modifier.readerGlassPanelWithGlass(
    corner: Dp,
    fill: Color = MiuixTheme.colorScheme.surface,
    tintOpacity: Float = 0.70f,
): Modifier {
    val backdrop = LocalSceneBackdrop.current
    val fallbackShape = RoundedCornerShape(corner)
    if (backdrop == null) return clip(fallbackShape).background(fill.copy(alpha = tintOpacity))
    val material = remember(fill, tintOpacity) {
        GlassMaterials.dialogGlass(fill.luminance() < 0.5f).copy(
            third = GlassColorLayer(fill.copy(alpha = tintOpacity), GlassColorBlendMode.SrcOver),
        )
    }
    return glassPanel(
        backdrop = backdrop,
        shape = GlassShape(corner),
        material = material,
        stroke = if (corner > 0.dp) GlassNavigationBarDefaults.stroke() else null,
        shadow = null,
        shading = false,
    )
}

@Composable
@RequiresApi(33)
internal fun GlassReaderHeaderButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Inline/header actions also honor the active renderer without sampling
    // a containing card. HeaderContext still takes precedence for a true top bar.
    val fallback = rememberSolidMaterialBackdrop(MiuixTheme.colorScheme.surface)
    val safeBackdrop = LocalPageWallpaperBackdrop.current ?: LocalFixedWallpaperBackdrop.current ?: fallback
    GlassIconButton(
        onClick = { if (enabled) onClick() },
        backdrop = safeBackdrop,
        shading = LocalGlassRenderer.current == GlassRenderer.Miuix,
        modifier = if (enabled) modifier else modifier.alpha(0.42f).clearAndSetSemantics { disabled() },
    ) { content() }
}

@Composable
@RequiresApi(33)
internal fun GlassReaderForegroundArtwork(
    modifier: Modifier,
    background: Brush,
    tint: Color,
    content: @Composable (Modifier) -> Unit,
) {
    val backdrop = if (LocalReaderBlurEnabled.current && isRuntimeShaderSupported()) {
        rememberLayerBackdrop()
    } else null
    Box(modifier, contentAlignment = Alignment.Center) {
        val source = if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop)
        Box(Modifier.matchParentSize().then(source).background(background))
        val foreground = if (backdrop == null) Modifier else Modifier.textureBlur(
            backdrop = backdrop,
            shape = RoundedCornerShape(0.dp),
            blurRadiusX = 34f,
            blurRadiusY = 34f,
            colors = BlurDefaults.blurColors(
                blendColors = listOf(BlendColorEntry(tint.copy(alpha = 0.66f), BlurBlendMode.SrcOver)),
            ),
            contentBlendMode = BlendMode.DstIn,
        )
        content(foreground)
    }
}

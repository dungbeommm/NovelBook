// NovelBook integration of Kyant0/AndroidLiquidGlass (Backdrop 2.0.2, Apache-2.0).
// Miuix component implementation and material definitions remain upstream rc06.
package top.yukonga.miuix.kmp.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop as KyantBackdrop
import com.kyant.backdrop.BackdropEffectScope as KyantEffectScope
import com.kyant.backdrop.drawBackdrop as drawKyantBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.opacity
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.highlight.Highlight
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.internal.GLASS_COLOR_BLEND_SHADER
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.ShaderBrushCache
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.material.drawGlassMask

/** The app selects a renderer without replacing the widgets that use it. */
enum class GlassRenderer { Miuix, Kyant }

/** Composition-scoped instead of a process-wide switch, including dialog windows. */
val LocalGlassRenderer = staticCompositionLocalOf { GlassRenderer.Miuix }

/**
 * The existing Miuix capture is a pixel source, not a second rendering effect.
 * Kyant's recorder requests full-resolution pixels from the same source.
 * In addition to Miuix's recording-time cycle guard, reject ancestor capture
 * coordinates since Kyant does not have Miuix's internal observer scope.
 */
@Immutable
private class MiuixSourceAdapter(private val source: Backdrop) : KyantBackdrop {
    override val isCoordinatesDependent: Boolean get() = source.isCoordinatesDependent

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        if (isCoordinatesDependent && coordinates?.isAttached != true) return
        val capture = source.backdropCoordinates
        if (capture != null) {
            if (!capture.isAttached) return
            var ancestor = coordinates
            while (ancestor != null && ancestor.isAttached) {
                if (ancestor === capture) return
                ancestor = ancestor.parentLayoutCoordinates
            }
        }
        with(source) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor = 1f) }
    }
}

/**
 * Use the actual AndroidLiquidGlass drawBackdrop API, shader lens, blur and
 * highlight. Preserve Miuix's theme-specific ordered colour blend shader,
 * continuous corner mask and animated edge stroke rather than making a
 * parallel component system. The Kyant recipe is scoped to this renderer.
 */
@Composable
internal fun Modifier.kyantGlass(
    backdrop: Backdrop,
    shape: GlassShape,
    style: GlassStyle,
    alpha: Float,
    tint: Color,
    material: GlassMaterial?,
    underlayMaterial: GlassMaterial?,
    stroke: EdgeStroke?,
    strokeProvider: (() -> EdgeStroke?)?,
    shading: Boolean,
): Modifier {
    val source = remember(backdrop) { MiuixSourceAdapter(backdrop) }
    val activeStroke = rememberUpdatedState(stroke)
    val dynamicStroke = rememberUpdatedState(strokeProvider)
    val maskCache = remember { ShaderBrushCache() }
    val edgeCache = remember { ShaderBrushCache() }

    // Use Kyant's SDF lens, including bars and menus that suppress the stock
    // Miuix optical shader (shading=false). Bound the blur so real background
    // detail is still visible at the refracted edge, as in Kyant's examples.
    val effects: KyantEffectScope.() -> Unit = remember(shape, style, material, underlayMaterial, shading, alpha) {
        render@{
            if (!size.isSpecified || size.minDimension <= 1f) return@render
            val stockBlur = material?.blurRadius?.value ?: (style.blur.small / GlassDefaults.SourceDensity)
            val blurRadius = stockBlur.coerceIn(2f, if (shading) 8f else 10f).dp.toPx()
            val rimHeight = (style.edge.width / GlassDefaults.SourceDensity)
                .coerceIn(6f, 16f).dp.toPx().coerceAtMost(size.minDimension / 2f)
            val lensAmount = (style.edge.thickness / GlassDefaults.SourceDensity)
                .coerceIn(12f, 30f).dp.toPx()
            colorControls(
                brightness = style.blend.brightness.coerceIn(-0.12f, 0.12f),
                saturation = style.blend.saturation.coerceIn(1f, 1.6f),
            )
            blur(blurRadius)
            padding = maxOf(padding, blurRadius + rimHeight)
            lens(
                refractionHeight = rimHeight,
                refractionAmount = lensAmount,
                depthEffect = shading,
                chromaticAberration = true,
            )
            underlayMaterial?.let { materialColors(it, 1f, "MiuixKyantUnderlay") }
            material?.let { materialColors(it, 1f, "MiuixKyantMaterial") }
            if (alpha < 1f) opacity(alpha.coerceIn(0f, 1f))
        }
    }
    val front: DrawScope.() -> Unit = remember(shape, alpha) {
        {
            val current = dynamicStroke.value?.invoke() ?: activeStroke.value
            if (current != null) drawEdgeStroke(shape, current, alpha, brushCache = edgeCache)
            if (shape.requiresContinuousMask(size, this)) drawGlassMask(shape, brushCache = maskCache)
        }
    }
    val surface: DrawScope.() -> Unit = remember(material, tint, style, alpha) {
        {
            if (material == null) {
                val color = if (tint.isSpecified) tint else style.inner.tint
                val strength = if (tint.isSpecified) tint.alpha else style.inner.tintStrength
                drawRect(color.copy(alpha = (strength * style.inner.alpha * alpha).coerceIn(0f, 1f)))
            }
        }
    }
    // Miuix calls glassShadow separately and owns its animated stroke. Avoid
    // doubling either; Kyant's optical highlight is used when no stroke exists.
    return drawKyantBackdrop(
        backdrop = source,
        shape = { shape },
        effects = effects,
        shadow = null,
        highlight = if (stroke == null && strokeProvider == null) ({ Highlight.Default.copy(alpha = alpha.coerceIn(0f, 1f)) }) else null,
        onDrawSurface = surface,
        onDrawFront = front,
    )
}

/** The original Miuix color blend shader, hosted by Kyant's runtime shader API. */
private fun KyantEffectScope.materialColors(material: GlassMaterial, alpha: Float, key: String) {
    val layers = listOfNotNull(material.first, material.second, material.third)
    runtimeShaderEffect(key, GLASS_COLOR_BLEND_SHADER, "child") {
        for (index in 0..2) {
            val color = layers.getOrNull(index)?.color
            if (color == null) {
                setFloatUniform("in_blend$index", 0f, 0f, 0f, 0f)
            } else {
                setFloatUniform("in_blend$index", color.red, color.green, color.blue, color.alpha * alpha)
            }
        }
        fun mode(index: Int): Float = when (layers.getOrNull(index)?.mode) {
            GlassColorBlendMode.PlusDarker -> 1f
            GlassColorBlendMode.PlusLighter -> 2f
            GlassColorBlendMode.SoftLight -> 3f
            GlassColorBlendMode.HardLight -> 4f
            GlassColorBlendMode.Overlay -> 5f
            GlassColorBlendMode.Luminosity -> 6f
            GlassColorBlendMode.ColorDodge -> 7f
            GlassColorBlendMode.ColorBurn -> 8f
            else -> 0f
        }
        setFloatUniform("in_blendMode", mode(0), mode(1), mode(2), layers.size.toFloat())
    }
}

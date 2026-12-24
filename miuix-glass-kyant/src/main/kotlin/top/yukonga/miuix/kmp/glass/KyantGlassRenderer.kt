// NovelBook integration of Kyant0/AndroidLiquidGlass (Backdrop 2.0.2, Apache-2.0).
// Miuix component implementation and material definitions remain upstream rc06.
package top.yukonga.miuix.kmp.glass

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.kyant.backdrop.drawPlainBackdrop
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import kotlin.math.atan2
import kotlin.math.PI
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop as KyantBackdrop
import com.kyant.backdrop.BackdropEffectScope as KyantEffectScope
import com.kyant.backdrop.drawBackdrop as drawKyantBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.highlight.Highlight
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.ShaderBrushCache
import top.yukonga.miuix.kmp.material.drawGlassMask
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The app selects a renderer without replacing the widgets that use it. */
enum class GlassRenderer { Miuix, Frosted, Kyant }

/** Composition-scoped instead of a process-wide switch, including dialog windows. */
val LocalGlassRenderer = staticCompositionLocalOf { GlassRenderer.Miuix }

/** Optional render-frame observer for debug instrumentation. Unset in ordinary app sessions. */
object GlassRendererDiagnostics {
    @Volatile var onFrame: ((GlassRenderer) -> Unit)? = null
    @Volatile var onDockAccent: ((Color) -> Unit)? = null
    @Volatile var onSharedLiquidSheet: ((Float, Float, Float, Float) -> Unit)? = null
}

/**
 * The existing Miuix capture is a pixel source, not a second rendering effect.
 * Kyant's recorder requests full-resolution pixels from the same source.
 * In addition to Miuix's recording-time cycle guard, reject ancestor capture
 * coordinates since Kyant does not have Miuix's internal observer scope.
 */
@Immutable
internal class MiuixSourceAdapter(private val source: Backdrop) : KyantBackdrop {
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
 * Use Kyant's own material recipe rather than Miuix's multi-layer colour
 * treatment (which obscured the refraction in #103). Keep Miuix layout,
 * clip/mask, shadows and gestures, and use its theme only as a tint source.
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
    sharedLiquidOptics: Boolean = false,
): Modifier {
    val source = remember(backdrop) { MiuixSourceAdapter(backdrop) }
    val activeStroke = rememberUpdatedState(stroke)
    val dynamicStroke = rememberUpdatedState(strokeProvider)
    val maskCache = remember { ShaderBrushCache() }
    val inModal = LocalModalGlassContent.current
    val baseTuning = LocalGlassTuning.current
    val tuning = if (inModal) baseTuning.modalInnerTuning() else baseTuning
    val colors = MiuixTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    // The sheet explicitly opts into the same optics and live tuning as
    // ordinary Liquid cards. The independent inner-modal recipe is unchanged.
    val popup = !sharedLiquidOptics && (material?.blurRadius?.value ?: 0f) >= 45f
    val baseRecipe = liquidOptics(tuning, dark, popup)
    val recipe = if (inModal) baseRecipe.copy(tintOpacity = (0.56f + baseTuning.opacity * 0.002f).coerceIn(0.56f, 0.94f)) else baseRecipe
    if (sharedLiquidOptics && !inModal) {
        GlassRendererDiagnostics.onSharedLiquidSheet?.invoke(recipe.blurDp, recipe.lensHeightDp, recipe.lensAmountDp, recipe.tintOpacity)
    }
    val semanticTint = material?.third?.takeIf { it.mode == top.yukonga.miuix.kmp.material.GlassColorBlendMode.SrcOver }?.color
    val fill = liquidTint(tuning, recipe, alpha, tint, semanticTint)

    val effects: KyantEffectScope.() -> Unit = remember(recipe, alpha, tuning) {
        { applyLiquidOptics(recipe, tuning, alpha) }
    }
    val front: DrawScope.() -> Unit = remember(shape) {
        {
            if (shape.requiresContinuousMask(size, this)) drawGlassMask(shape, brushCache = maskCache)
            GlassRendererDiagnostics.onFrame?.invoke(GlassRenderer.Kyant)
        }
    }
    val surface: DrawScope.() -> Unit = remember(fill) { { drawRect(fill) } }
    // Always use Kyant's directional highlight in this mode, translating the
    // Miuix stroke's live primary light direction rather than stacking two rims.
    val highlight: () -> Highlight? = remember(alpha, tuning) {
        {
            val current = dynamicStroke.value?.invoke() ?: activeStroke.value
            val light = current?.primary
            val angle = light?.let {
                (atan2(it.y - 0.7f, it.x - 0.5f) * (180f / PI.toFloat()))
            } ?: 45f
            liquidHighlight(tuning, alpha, light?.color ?: Color.White, angle)
        }
    }
    return drawKyantBackdrop(
        backdrop = source,
        shape = { shape },
        effects = effects,
        shadow = null,
        highlight = highlight,
        onDrawSurface = surface,
        onDrawFront = front,
    )
}

/**
 * True frosted material: the same independent Miuix source, captured by
 * Kyant's real blur-only renderer. No lens, chromatic dispersion or highlight.
 * Single tint is drawn separately even if the GPU blur is unavailable.
 */
@Composable
fun Modifier.frostedBackdropMaterial(
    backdrop: Backdrop,
    shape: Shape,
    radius: Dp,
    tint: Color,
): Modifier {
    val inModal = LocalModalGlassContent.current
    val safe = if (inModal) LocalModalSurfaceBackdrop.current else backdrop
    if (safe == null) return this.background(modalFallbackColor(tint.copy(alpha = 1f)), shape)
    val source = remember(safe) { MiuixSourceAdapter(safe) }
    val innerTint = if (inModal) tint.copy(alpha = (0.60f + tint.alpha * 0.36f).coerceIn(0.60f, 0.94f)) else tint
    val saturation = LocalGlassTuning.current.saturation / 100f
    val effects: KyantEffectScope.() -> Unit = remember(radius, saturation) {
        { colorControls(saturation = saturation); blur(radius.toPx().coerceAtLeast(0f)) }
    }
    val fill: DrawScope.() -> Unit = remember(innerTint) { { drawRect(innerTint) } }
    return drawPlainBackdrop(
        backdrop = source,
        shape = { shape },
        effects = effects,
        onDrawSurface = fill,
        onDrawFront = { GlassRendererDiagnostics.onFrame?.invoke(GlassRenderer.Frosted) },
    )
}

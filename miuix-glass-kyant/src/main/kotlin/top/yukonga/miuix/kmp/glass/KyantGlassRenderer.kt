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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.kyant.backdrop.drawPlainBackdrop
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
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
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.opacity
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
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
): Modifier {
    val source = remember(backdrop) { MiuixSourceAdapter(backdrop) }
    val activeStroke = rememberUpdatedState(stroke)
    val dynamicStroke = rememberUpdatedState(strokeProvider)
    val maskCache = remember { ShaderBrushCache() }
    val tuning = LocalGlassTuning.current
    val colors = MiuixTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    // Follow Kyant's LiquidButton / LiquidBottomTabs: vibrancy -> blur -> lens,
    // transparent single fill plus directional optical highlight.
    val popup = (material?.blurRadius?.value ?: 0f) >= 45f
    val baseRecipe = when {
        popup -> KyantOptics(8f, 24f, 32f, if (dark) 0.55f else 0.50f)
        shading -> KyantOptics(2f, 12f, 24f, if (dark) 0.27f else 0.22f)
        else -> KyantOptics(4f, 24f, 32f, if (dark) 0.30f else 0.22f)
    }
    val recipe = baseRecipe.copy(
        blurDp = baseRecipe.blurDp * tuning.blur / 100f,
        lensHeightDp = baseRecipe.lensHeightDp * tuning.depth / 100f,
        lensAmountDp = baseRecipe.lensAmountDp * tuning.refraction / 100f,
        tintOpacity = (baseRecipe.tintOpacity * tuning.opacity / 100f).coerceIn(0f, 1f),
    )
    val neutral = lerp(if (dark) Color(0xFF121212) else Color(0xFFFAFAFA), colors.surfaceContainerHigh, 0.24f)
    val semanticTint = material?.third?.takeIf { it.mode == top.yukonga.miuix.kmp.material.GlassColorBlendMode.SrcOver }?.color
    val tintBase = tuning.tintColor ?: if (tint.isSpecified) tint.copy(alpha = 1f) else if (semanticTint != null) {
        lerp(neutral, semanticTint.copy(alpha = 1f), 0.45f)
    } else neutral
    val fill = tintBase.copy(alpha = (recipe.tintOpacity * alpha.coerceIn(0f, 1f)).coerceIn(0f, 1f))

    val effects: KyantEffectScope.() -> Unit = remember(recipe, alpha, tuning) {
        render@{
            if (!size.isSpecified || size.minDimension <= 1f) return@render
            val blurRadius = recipe.blurDp.dp.toPx()
            val rimHeight = recipe.lensHeightDp.dp.toPx().coerceAtMost(size.minDimension / 2f)
            colorControls(saturation = 1.5f * tuning.saturation / 100f)
            blur(blurRadius)
            padding = maxOf(padding, blurRadius + rimHeight)
            lens(
                refractionHeight = rimHeight,
                refractionAmount = recipe.lensAmountDp.dp.toPx(),
                depthEffect = tuning.depth > 0,
                chromaticAberration = tuning.dispersion,
            )
            if (alpha < 1f) opacity(alpha.coerceIn(0f, 1f))
        }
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
            if (tuning.edge == 0 || tuning.light == 0) null else Highlight(
                width = 1.05.dp * (tuning.edge / 100f),
                blurRadius = 0.50.dp * (tuning.edgeBlur / 100f),
                alpha = (alpha * tuning.light / 100f).coerceIn(0f, 1f),
                style = HighlightStyle.Default(
                    color = (tuning.rimColor ?: light?.color ?: Color.White).copy(alpha = (0.88f * tuning.light / 100f).coerceIn(0f, 1f)),
                    angle = angle + tuning.angle,
                    falloff = 1.2f * tuning.falloff / 100f,
                ),
            )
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

@Immutable
private data class KyantOptics(
    val blurDp: Float,
    val lensHeightDp: Float,
    val lensAmountDp: Float,
    val tintOpacity: Float,
)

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
    val source = remember(backdrop) { MiuixSourceAdapter(backdrop) }
    val saturation = LocalGlassTuning.current.saturation / 100f
    val effects: KyantEffectScope.() -> Unit = remember(radius, saturation) {
        { colorControls(saturation = saturation); blur(radius.toPx().coerceAtLeast(0f)) }
    }
    val fill: DrawScope.() -> Unit = remember(tint) { { drawRect(tint) } }
    return drawPlainBackdrop(
        backdrop = source,
        shape = { shape },
        effects = effects,
        onDrawSurface = fill,
        onDrawFront = { GlassRendererDiagnostics.onFrame?.invoke(GlassRenderer.Frosted) },
    )
}

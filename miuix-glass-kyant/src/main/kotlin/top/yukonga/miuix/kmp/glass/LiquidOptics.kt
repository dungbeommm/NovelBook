package top.yukonga.miuix.kmp.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.opacity
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The card, toolbar and native Kyant dock share this exact material.
 * A larger modal has its own readability base, but uses the same tuning.
 * The source dock's selection deformation remains a separate interaction. */
@Immutable
internal data class LiquidOptics(
    val blurDp: Float,
    val lensHeightDp: Float,
    val lensAmountDp: Float,
    val tintOpacity: Float,
)

internal fun liquidOptics(tuning: GlassTuning, dark: Boolean, modal: Boolean = false): LiquidOptics {
    val base = if (modal) LiquidOptics(8f, 24f, 32f, if (dark) 0.55f else 0.50f)
        else LiquidOptics(2f, 12f, 24f, if (dark) 0.27f else 0.22f)
    return base.copy(
        blurDp = base.blurDp * tuning.blur / 100f,
        lensHeightDp = base.lensHeightDp * tuning.depth / 100f,
        lensAmountDp = base.lensAmountDp * tuning.refraction / 100f,
        tintOpacity = (base.tintOpacity * tuning.opacity / 100f).coerceIn(0f, 1f),
    )
}

@Composable
internal fun liquidTint(
    tuning: GlassTuning,
    optics: LiquidOptics,
    alpha: Float = 1f,
    tint: Color = Color.Unspecified,
    materialTint: Color? = MiuixTheme.colorScheme.surfaceContainer,
): Color {
    val colors = MiuixTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val neutral = lerp(if (dark) Color(0xFF121212) else Color(0xFFFAFAFA), colors.surfaceContainerHigh, 0.24f)
    val color = tuning.tintColor ?: when {
        tint.isSpecified -> tint.copy(alpha = 1f)
        materialTint != null -> lerp(neutral, materialTint.copy(alpha = 1f), 0.45f)
        else -> neutral
    }
    return color.copy(alpha = (optics.tintOpacity * alpha.coerceIn(0f, 1f)).coerceIn(0f, 1f))
}

internal fun BackdropEffectScope.applyLiquidOptics(
    optics: LiquidOptics,
    tuning: GlassTuning,
    alpha: Float = 1f,
    lensProgress: Float = 1f,
    heightMultiplier: Float = 1f,
    amountMultiplier: Float = 1f,
    withBlur: Boolean = true,
) {
    if (!size.isSpecified || size.minDimension <= 1f) return
    val radius = if (withBlur) optics.blurDp.dp.toPx() else 0f
    val rim = (optics.lensHeightDp.dp.toPx() * lensProgress * heightMultiplier).coerceAtMost(size.minDimension / 2f)
    if (withBlur) {
        colorControls(saturation = 1.5f * tuning.saturation / 100f)
        blur(radius)
    }
    padding = maxOf(padding, radius + rim)
    lens(
        refractionHeight = rim,
        refractionAmount = optics.lensAmountDp.dp.toPx() * lensProgress * amountMultiplier,
        depthEffect = tuning.depth > 0,
        chromaticAberration = tuning.dispersion,
    )
    if (alpha < 1f) opacity(alpha.coerceIn(0f, 1f))
}

internal fun liquidHighlight(
    tuning: GlassTuning,
    alpha: Float = 1f,
    lightColor: Color = Color.White,
    lightAngle: Float = 45f,
): Highlight? = if (tuning.edge == 0 || tuning.light == 0) null else Highlight(
    width = 1.05.dp * (tuning.edge / 100f),
    blurRadius = 0.50.dp * (tuning.edgeBlur / 100f),
    alpha = (alpha * tuning.light / 100f).coerceIn(0f, 1f),
    style = HighlightStyle.Default(
        color = (tuning.rimColor ?: lightColor).copy(alpha = (0.88f * tuning.light / 100f).coerceIn(0f, 1f)),
        angle = lightAngle + tuning.angle,
        falloff = 1.2f * tuning.falloff / 100f,
    ),
)

// NovelBook modal integration of the Miuix and Kyant material paths.
package top.yukonga.miuix.kmp.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Leave the geometry, gestures and modal host in Miuix, but give the outer
 * panel the same material selection as the rest of NovelBook.
 *
 * Miuix: the native thin-glass recipe used by Reader's cards, with a single
 * semitransparent theme layer and full rim/refraction. Frosted and Liquid:
 * retain a large-panel blur hint for their respective native renderers;
 * the dispatcher consumes a single tint, not the original Miuix blend stack.
 */
@Composable
internal fun modalPanelMaterial(native: GlassMaterial): GlassMaterial {
    val renderer = LocalGlassRenderer.current
    val colors = MiuixTheme.colorScheme
    val tint = colors.surfaceContainer
    val dark = colors.surface.luminance() < 0.5f
    return remember(renderer, native, tint, dark) {
        val base = when (renderer) {
            GlassRenderer.Miuix -> GlassMaterials.puredThinGlass(dark)
            GlassRenderer.Frosted, GlassRenderer.Kyant -> native
        }
        base.copy(
            third = GlassColorLayer(tint.copy(alpha = 0.43f), GlassColorBlendMode.SrcOver),
        )
    }
}

/** Avoid painting a second opaque theme surface over a live panel's header. */
@Composable
internal fun modalHeaderTint(fallback: Color, live: Boolean): Color = if (live) {
    (LocalGlassTuning.current.tintColor ?: MiuixTheme.colorScheme.surfaceContainer).copy(alpha = 1f)
} else {
    fallback
}


/**
 * No scene sampling when app blur is disabled or unsupported. Keep a stable
 * opaque, readable panel instead of inventing a blur. The active mode's
 * chosen tint may softly tone the fallback, but not erase the text contrast.
 */
@Composable
internal fun modalFallbackColor(base: Color): Color {
    val colors = MiuixTheme.colorScheme
    val renderer = LocalGlassRenderer.current
    val tuning = LocalGlassTuning.current
    val chosen = tuning.tintColor ?: when (renderer) {
        GlassRenderer.Miuix -> base
        GlassRenderer.Frosted -> colors.surfaceContainerHigh
        GlassRenderer.Kyant -> colors.surfaceContainer
    }
    val textLuminance = colors.onSurface.luminance()
    var factor = when (renderer) {
        GlassRenderer.Miuix -> 0.28f
        GlassRenderer.Frosted -> 0.22f
        GlassRenderer.Kyant -> 0.18f
    }
    if (renderer != GlassRenderer.Frosted) factor *= (tuning.opacity / 100f).coerceIn(0f, 1f)
    repeat(6) {
        val candidate = lerp(base, chosen.copy(alpha = base.alpha), factor)
        val luma = candidate.luminance()
        val ratio = (maxOf(luma, textLuminance) + 0.05f) / (minOf(luma, textLuminance) + 0.05f)
        if (ratio >= 4.5f) return candidate
        factor *= 0.5f
    }
    return base
}

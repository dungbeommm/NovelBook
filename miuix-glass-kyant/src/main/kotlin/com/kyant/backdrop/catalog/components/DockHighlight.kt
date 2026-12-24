package com.kyant.backdrop.catalog.components

import androidx.compose.ui.graphics.Color
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import top.yukonga.miuix.kmp.glass.GlassTuning

internal fun dockHighlight(tuning: GlassTuning, progress: Float): Highlight? {
    if (tuning.edge <= 0 || tuning.light <= 0) return null
    val base = Highlight.Default
    val style = base.style as? HighlightStyle.Default ?: HighlightStyle.Default()
    return base.copy(
        width = base.width * (tuning.edge / 100f),
        blurRadius = base.blurRadius * (tuning.edgeBlur / 100f),
        alpha = (progress * tuning.light / 100f).coerceIn(0f, 1f),
        style = style.copy(color = tuning.edgeColor?.let { Color(it) } ?: style.color,
            angle = style.angle + tuning.angle, falloff = style.falloff * tuning.falloff / 100f),
    )
}

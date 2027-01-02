package com.novel.book.app.presentation.components

// Adapted from Melox PlayerFeatures.barProgress, Inefy-03/Melox ed483a6 (GPL-3.0).
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.squircle.addSquircleRect
import top.yukonga.miuix.kmp.squircle.isSquircleEnabled
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun Modifier.miniBarProgress(corner: androidx.compose.ui.unit.Dp? = null, fraction: () -> Float): Modifier {
    val reveal = com.novel.book.app.presentation.LocalPlayerReveal.current
    if (corner == null && reveal != null) {
        val current = androidx.compose.runtime.rememberUpdatedState(fraction)
        androidx.compose.runtime.DisposableEffect(reveal) {
            val read = { current.value() }
            reveal.motion.bar = read
            onDispose { if (reveal.motion.bar === read) reveal.motion.bar = null }
        }
    }
    val tint = MiuixTheme.colorScheme.primary
    val squircle = isSquircleEnabled()
    return drawWithCache {
        val height = 2.dp.toPx()
        val top = size.height - height
        val outline = Path().apply {
            addSquircleRect(size.width, size.height, corner?.toPx() ?: (size.minDimension / 2), squircleEnabled = squircle)
        }
        val slice = Path().apply { addRect(Rect(0f, top, size.width, top + .25f)) }
        val bounds = Path.combine(PathOperation.Intersect, outline, slice).getBounds()
        onDrawWithContent {
            drawContent()
            val progress = fraction().coerceIn(0f, 1f)
            if (progress > 0f && bounds.width > 0f) {
                val radius = height / 2
                val cap = bounds.left + (bounds.width * progress).coerceAtLeast(radius).coerceAtMost(bounds.width)
                clipPath(outline) {
                    drawRoundRect(tint, Offset(-radius, top), Size(cap + height, height), CornerRadius(radius))
                }
            }
        }
    }
}

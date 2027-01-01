// Adapted from Melox ed483a6, PlayerSheetGeometry/Renderer/Transition (GPL-3.0).
package com.novel.book.app.presentation

import androidx.compose.runtime.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import com.novel.book.app.presentation.melox.*

internal fun playerSheetMiniContentAlpha(p: Float) = 1f - easeOutCubic((p / .3f).coerceIn(0f, 1f))
internal fun playerSheetContentAlpha(p: Float) = easeInCubic(((p - .1f) / .5f).coerceIn(0f, 1f))
internal fun playerSheetBackgroundAlpha(p: Float) = easeInCubic((p / .2f).coerceIn(0f, 1f))

// Melox assumes equal aspect ratios. NovelBook also accepts rectangular covers.
internal fun sheetArtworkFrame(source: Rect, target: Rect, progress: Float, landscape: Boolean): Rect {
    val path = sharedArtworkRect(source, target, progress, landscape)
    val bounds = sharedContainerRect(source, target, progress)
    if (landscape) return bounds
    return bounds.translate(path.center - bounds.center)
}

internal fun playerNavigationOffset(source: Rect, target: Rect, progress: Float): Float {
    if (source.isEmpty || target.isEmpty) return 0f
    return sharedContainerRect(source, target, progress).bottom - source.bottom
}

internal fun sharedMiniPlayerControlsTranslationX(source: Rect, animated: Rect, controls: Rect): Float {
    val rightInset = source.right - controls.right
    return animated.right - rightInset - controls.width - controls.left
}

internal fun playerSheetDragTarget(velocityY: Float, progress: Float, travel: Float,
    originOpen: Boolean, density: Float, start: Float): Boolean {
    if (velocityY <= -125f * density) return true
    if (velocityY >= 125f * density) return false
    val movement = (progress - start) * travel
    val distance = if (originOpen) -movement else movement
    return if (distance >= minOf(56f * density, travel)) !originOpen else originOpen
}

internal class DockMotion {
    var layer by mutableStateOf<GraphicsLayer?>(null)
    var target by mutableStateOf<Rect?>(null)
    var progress by mutableStateOf<() -> Float>({ 0f })
    var start = 0f
    var travel = 1f
}

internal val LocalMusicReveal = staticCompositionLocalOf<PlayerRevealState?> { null }

@Composable
internal fun Modifier.navigationMotion(rail: Boolean = false): Modifier {
    val reader = LocalPlayerReveal.current
    val music = LocalMusicReveal.current
    return layout { measurable, constraints ->
        val bar = measurable.measure(constraints)
        layout(bar.width, bar.height) {
            val centerY = (coordinates?.positionInRoot()?.y ?: 0f) + bar.height / 2f
            bar.placeWithLayer(0, 0) {
                val active = music?.takeIf { it.fromDock && it.motion.progress() > 0f } ?: reader
                val source = active?.dockBounds
                val target = active?.motion?.target
                translationX = 0f
                translationY = 0f
                if (active != null && active.fromDock && source != null && target != null) {
                    val p = active.motion.progress()
                    when {
                        rail -> translationX = -size.width * p
                        centerY < target.center.y -> translationY = -size.height * p
                        else -> translationY = playerNavigationOffset(source, target, p)
                    }
                }
            }
        }
    }
}

// Record only the row, never the glass backdrop. Its bounds stay in root coordinates.
@Composable
internal fun Modifier.captureMiniContent(reveal: PlayerRevealState?): Modifier {
    if (reveal == null) return this
    val layer = rememberGraphicsLayer()
    DisposableEffect(layer, reveal) {
        reveal.motion.layer = layer
        onDispose { if (reveal.motion.layer === layer) reveal.motion.layer = null }
    }
    return drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        if (!reveal.fromDock || reveal.motion.target == null || reveal.motion.progress() <= .001f) drawLayer(layer)
    }
}

internal fun Modifier.sheetHandoff(reveal: PlayerRevealState, panel: PlayerPanelState,
    host: Rect?, sharedCover: Boolean): Modifier {
    val source = panel.frame ?: return this
    if (host == null) return this
    return graphicsLayer { alpha = playerSheetMiniContentAlpha(panel.progress()) }.drawWithContent {
        val p = panel.progress()
        val layer = reveal.motion.layer ?: return@drawWithContent
        if (p <= .001f || p >= .3f || layer.size.width == 0) return@drawWithContent
        val animated = sharedContainerRect(source, Rect(0f, 0f, size.width, size.height), p)
        val art = reveal.dockCover?.translate(-host.topLeft)
        val split = reveal.dockLabels?.right?.minus(host.left) ?: art?.right ?: source.right
        val buttons = Rect(split, source.top, source.right, source.bottom)
        val dx = sharedMiniPlayerControlsTranslationX(source, animated, buttons)
        translate(source.left, animated.top) {
            if (reveal.roundDock) {
                if (!sharedCover) drawLayer(layer)
            } else {
                val left = if (sharedCover && art != null) art.right - source.left else 0f
                val right = split - source.left
                if (right > left) clipRect(left = left, right = right) { drawLayer(layer) }
                translate(dx, 0f) { clipRect(left = right) { drawLayer(layer) } }
            }
        }
    }
}

// Adapted from Melox ed483a6, PlayerSheetGeometry/Renderer/Transition (GPL-3.0).
package com.novel.book.app.presentation

import androidx.compose.runtime.*
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.glass.GlassMotion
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
import androidx.compose.ui.graphics.drawscope.scale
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

internal fun islandOffset(source: Rect, window: Rect, progress: Float, right: Boolean): Float {
    val panel = sharedContainerRect(source, window, progress)
    return if (right) panel.right - source.right else panel.left - source.left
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

internal enum class PlayerInputOwner { MINI, FULL, NONE }

internal fun playerSheetInputOwner(targetOpen: Boolean, dragging: Boolean, fromMini: Boolean,
    progress: Float, ready: Boolean) = when {
    dragging -> if (fromMini) PlayerInputOwner.MINI else PlayerInputOwner.FULL
    !targetOpen && progress <= .2f -> PlayerInputOwner.MINI
    ready || targetOpen && progress >= 1f -> PlayerInputOwner.FULL
    else -> PlayerInputOwner.NONE
}

internal fun androidx.compose.ui.layout.LayoutCoordinates.dockSourceBounds(): Rect {
    val start = localToRoot(androidx.compose.ui.geometry.Offset.Zero)
    val end = localToRoot(androidx.compose.ui.geometry.Offset(size.width.toFloat(), size.height.toFloat()))
    return Rect(start, end)
}

internal data class SheetSource(val panel: Rect, val cover: Rect?, val labels: Rect?, val round: Boolean)

internal class PlayerSheetTransitionState {
    var frozen by mutableStateOf<SheetSource?>(null)
    var generation by mutableStateOf<RecordingGeneration?>(null)
    var atFull by mutableStateOf(false)
    var ready by mutableStateOf(false)
    var opened by mutableStateOf(false)
    var bar by mutableStateOf<(() -> Float)?>(null)
    var material by mutableStateOf<(@Composable (Dp, Float) -> Modifier)?>(null)
    var prepared by mutableStateOf(false)
    var color by mutableStateOf(androidx.compose.ui.graphics.Color.Transparent)
    fun displayed() = progress().coerceIn(0f, 1f)

    fun freeze(reveal: PlayerRevealState) {
        if (frozen != null) return
        val bounds = reveal.dockBounds ?: return
        frozen = SheetSource(bounds, reveal.dockCover, reveal.dockLabels, reveal.roundDock)
    }

    var miniSize by mutableStateOf(IntSize.Zero)
    var layer by mutableStateOf<GraphicsLayer?>(null)
    var target by mutableStateOf<Rect?>(null)
    var progress by mutableStateOf<() -> Float>({ 0f })
    var start = 0f
    var travel = 1f
}

internal fun PlayerRevealState.inputOwner() = playerSheetInputOwner(motion.opened, dragging,
    !draggingClosed, motion.displayed(), motion.ready)

internal fun playerSheetBarAlpha(p: Float) = 1f - easeOutCubic((p / .2f).coerceIn(0f, 1f))

internal val LocalMusicReveal = staticCompositionLocalOf<PlayerRevealState?> { null }

@Composable
internal fun Modifier.navigationMotion(rail: Boolean = false, visible: Boolean = true, smooth: Boolean = true): Modifier {
    val reader = LocalPlayerReveal.current
    val music = LocalMusicReveal.current
    val transition = updateTransition(visible, label = "floatingBottomBar")
    val offset by transition.animateFloat(
        transitionSpec = { if (smooth) GlassMotion.springOf<Float>(.82f, .3f) else androidx.compose.animation.core.snap() },
        label = "bottomBarOffset",
    ) { if (it) 0f else 15f }
    return zIndex(if (visible) 0f else -1f).layout { measurable, constraints ->
        val bar = measurable.measure(constraints)
        val fraction = (1f - offset / 15f).coerceIn(0f, 1f)
        val reserved = (bar.height * fraction).roundToInt()
        layout(bar.width, reserved) {
            val centerY = (coordinates?.positionInRoot()?.y ?: 0f) + bar.height / 2f
            bar.placeRelativeWithLayer(0, reserved - bar.height) {
                val active = music?.takeIf { it.fromDock && it.motion.progress() > 0f } ?: reader
                val source = active?.motion?.frozen?.panel ?: active?.dockBounds
                val target = active?.motion?.target
                translationX = 0f
                translationY = offset.dp.toPx()
                if (active != null && active.fromDock && source != null && target != null) {
                    val p = active.motion.displayed()
                    when {
                        rail -> translationX = -size.width * p
                        centerY < target.center.y -> translationY = -size.height * p
                        else -> translationY += playerNavigationOffset(source, target, p)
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
        onDispose {
            if (reveal.motion.layer === layer) {
                reveal.motion.layer = null
                reveal.motion.miniSize = IntSize.Zero
            }
        }
    }
    return drawWithContent {
        val generation = reveal.motion.generation
        layer.record { this@drawWithContent.drawContent() }
        if (generation != null && layer.size.width > 0 && layer.size.height > 0) generation.miniRecorded = true
        reveal.motion.miniSize = layer.size
        drawLayer(layer)
    }
}

internal fun Modifier.sheetHandoff(reveal: PlayerRevealState, panel: PlayerPanelState,
    host: Rect?, sharedCover: Boolean): Modifier {
    val source = panel.frame ?: return this
    if (host == null) return this
    return graphicsLayer { alpha = playerSheetMiniContentAlpha(reveal.motion.displayed()) }.drawWithContent {
        val p = reveal.motion.displayed()
        val layer = reveal.motion.layer ?: return@drawWithContent
        if (p <= .001f || p >= .3f || layer.size.width == 0) return@drawWithContent
        val animated = sharedContainerRect(source, Rect(0f, 0f, size.width, size.height), p)
        val snapshot = reveal.motion.frozen
        val art = (snapshot?.cover ?: reveal.dockCover)?.translate(-host.topLeft)
        val split = (snapshot?.labels ?: reveal.dockLabels)?.right?.minus(host.left) ?: art?.right ?: source.right
        val buttons = Rect(split, source.top, source.right, source.bottom)
        val dx = sharedMiniPlayerControlsTranslationX(source, animated, buttons)
        val sx = source.width / layer.size.width
        val sy = source.height / layer.size.height.coerceAtLeast(1)
        fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRow() {
            scale(sx, sy, androidx.compose.ui.geometry.Offset.Zero) { drawLayer(layer) }
        }
        translate(source.left, animated.top) {
            if (snapshot?.round ?: reveal.roundDock) {
                if (!sharedCover) drawRow()
            } else {
                val left = if (sharedCover && art != null) art.right - source.left else 0f
                val right = split - source.left
                if (right > left) clipRect(left = left, right = right) { drawRow() }
                translate(dx, 0f) { clipRect(left = right) { drawRow() } }
            }
        }
    }
}

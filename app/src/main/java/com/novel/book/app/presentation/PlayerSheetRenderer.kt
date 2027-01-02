// Adapted from Inefy-03/Melox ed483a6, PlayerSheetRenderer and PlaybackHosts (GPL-3.0).
package com.novel.book.app.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.*
import androidx.compose.ui.unit.*
import com.novel.book.app.presentation.components.miniBarProgress
import com.novel.book.app.presentation.melox.sharedContainerRect
import kotlin.math.roundToInt

internal enum class SheetPart { BACKGROUND, CONTENT, ART }

internal class RecordingGeneration(val window: IntSize) {
    var miniRecorded by mutableStateOf(false)
    private var recorded by mutableIntStateOf(0)
    fun mark(part: SheetPart, measured: IntSize) {
        if (measured.width <= 0 || measured.height <= 0 || part != SheetPart.ART && measured != window) return
        val mask = 1 shl part.ordinal
        if (recorded and mask == 0) recorded = recorded or mask
    }
    fun ready(shared: Boolean): Boolean {
        val required = if (shared) 7 else 3
        return recorded and required == required
    }
}

internal class SheetRecording(
    val host: Rect, val generation: RecordingGeneration,
    val background: GraphicsLayer, val content: GraphicsLayer, val artwork: GraphicsLayer,
) {
    var artOrigin by mutableStateOf(Offset.Zero)
    var residentY = 0
    var target: Rect? = null
    fun rootBounds(coords: LayoutCoordinates) = coords.readerBounds().translate(Offset(0f, -residentY.toFloat()))
}

internal val LocalSheetRecording = compositionLocalOf<SheetRecording?> { null }

@Composable
internal fun Modifier.recordSheet(part: SheetPart): Modifier {
    val frames = LocalSheetRecording.current ?: return this
    val layer = when (part) {
        SheetPart.BACKGROUND -> frames.background
        SheetPart.CONTENT -> frames.content
        SheetPart.ART -> frames.artwork
    }
    return drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        frames.generation.mark(part, layer.size)
    }
}

@Composable
private fun MovingMaterial(motion: PlayerSheetTransitionState, source: Rect, window: Rect, bar: Boolean) {
    val p by remember(motion, bar) { derivedStateOf { motion.displayed().coerceAtMost(if (bar) .3f else .2f) } }
    if (p <= .001f || p >= (if (bar) .3f else .2f)) return
    val bounds = sharedContainerRect(source, window, p)
    val radius = source.height * .5f * (1f - p)
    val corner = with(androidx.compose.ui.platform.LocalDensity.current) { radius.toDp() }
    val frame = Modifier.layout { child, constraints ->
        val item = child.measure(Constraints.fixed(bounds.width.roundToInt(), bounds.height.roundToInt()))
        layout(constraints.maxWidth, constraints.maxHeight) {
            item.placeWithLayer(0, 0) {
                translationX = bounds.left
                translationY = bounds.top
                alpha = if (bar) playerSheetMiniContentAlpha(p) else playerSheetBarAlpha(p)
            }
        }
    }
    if (bar) {
        val value = motion.bar ?: return
        Spacer(frame.miniBarProgress(corner, value))
    } else {
        val shape = RoundedCornerShape(corner)
        val glass = motion.material
        Spacer(frame.then(if (glass != null) glass(corner)
            else Modifier.shadow(4.dp, shape).background(motion.color, shape)))
    }
}

// The resident layout stays at full size. Only the recorded layers follow the panel.
@Composable
internal fun PlayerSheetContentOverlay(
    reveal: PlayerRevealState, panel: PlayerPanelState, host: Rect?,
    shared: Boolean, immersive: Boolean, mediaKey: Any? = null, content: @Composable BoxScope.() -> Unit,
) {
    val source = panel.frame
    val motion = reveal.motion
    val active = source != null && host != null && panel.morphing
    val background = rememberGraphicsLayer()
    val foreground = rememberGraphicsLayer()
    val art = rememberGraphicsLayer()
    val frames = remember(active, host, source, mediaKey, shared, immersive) {
        if (active) SheetRecording(
            host, RecordingGeneration(IntSize(host.width.roundToInt(), host.height.roundToInt())),
            background, foreground, art) else null
    }
    val window = host?.let { Rect(Offset.Zero, it.size) }
    if (frames != null) {
        DisposableEffect(frames) {
            motion.generation = frames.generation
            onDispose { if (motion.generation === frames.generation) motion.generation = null }
        }
    }
    val ready = frames != null && motion.generation === frames.generation && frames.generation.ready(shared) &&
        frames.generation.miniRecorded && motion.miniSize.width > 0 && motion.miniSize.height > 0
    SideEffect {
        motion.ready = ready
        if (!active) motion.atFull = panel.visible
    }
    if (source != null && window != null && active) MovingMaterial(motion, source, window, false)
    Box(Modifier.fillMaxSize().graphicsLayer {
        playerPanelMotion(source, host, if (active) motion.displayed() else panel.progress(), panel.travel)
    }) {
        CompositionLocalProvider(LocalSheetRecording provides frames) {
            Box(Modifier.fillMaxSize().layout { measurable, constraints ->
                val child = measurable.measure(constraints)
                layout(child.width, child.height) {
                    val mini = frames != null && ready && reveal.inputOwner() == PlayerInputOwner.MINI
                    val y = if (mini) child.height else 0
                    frames?.residentY = y
                    child.place(0, y)
                }
            }, content = content)
        }
        if (frames != null && source != null && window != null && (ready || motion.atFull)) {
            if (!immersive) Spacer(Modifier.matchParentSize().sheetHandoff(reveal, panel, host, shared))
            Canvas(Modifier.matchParentSize()) {
                val p = motion.displayed()
                val bounds = sharedContainerRect(source, window, p)
                val scale = bounds.width / window.width
                withTransform({
                    translate(bounds.left, bounds.top)
                    scale(scale, scale, Offset.Zero)
                }) {
                    background.alpha = playerSheetBackgroundAlpha(p)
                    drawLayer(background)
                    if (p > .1f) {
                        foreground.alpha = playerSheetContentAlpha(p)
                        drawLayer(foreground)
                    }
                }
                if (shared && p > .001f) withTransform({
                    translate(frames.artOrigin.x, frames.artOrigin.y)
                }) { drawLayer(art) }
            }
            if (immersive) Spacer(Modifier.matchParentSize().sheetHandoff(reveal, panel, host, shared))
        }
    }
    if (source != null && window != null && active) MovingMaterial(motion, source, window, true)
}

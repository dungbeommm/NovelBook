package com.novel.book.app.video

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderPageGutter
import com.novel.book.app.presentation.readerBounds
import com.novel.book.app.presentation.playerSettleSpring
import com.novel.book.app.presentation.interpolateBounds
import com.novel.book.app.presentation.PlayerPanelShape
import com.novel.book.app.presentation.ReaderGestureDurationScale
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal fun videoFrameKey(state: VideoState): String =
    "${state.source}/${state.film?.title?.id}/${state.episode?.id}/${state.stream}"

internal val LocalVideoReveal = staticCompositionLocalOf<VideoRevealState?> { null }

internal enum class VideoRevealMode { OPEN, MINIMIZE }

internal class VideoRevealState {
    var viewport by mutableStateOf<Rect?>(null)
    var dock by mutableStateOf<Rect?>(null)
    var artwork by mutableStateOf<Rect?>(null)
    var playButton by mutableStateOf<Rect?>(null)
    var mode by mutableStateOf<VideoRevealMode?>(null)
        private set
    var frame by mutableStateOf<ImageBitmap?>(null)
        private set
    private var drag by mutableFloatStateOf(0f)
    private var settling by mutableStateOf(false)
    private val springPosition = Animatable(0f)
    private var generation = 0
    val morphing get() = mode == VideoRevealMode.OPEN || mode == VideoRevealMode.MINIMIZE
    val progress get() = if (settling) springPosition.value.coerceIn(0f, 1f) else drag

    private fun travel(): Float = ((dock?.top ?: viewport?.bottom ?: 1f) - (viewport?.top ?: 0f)).coerceAtLeast(1f)

    fun update(next: VideoRevealMode, distance: Float, snapshot: ImageBitmap?) {
        if (mode == null) frame = snapshot
        mode = next
        settling = false
        drag = videoRevealFraction(distance, travel())
    }

    suspend fun finish(commit: Boolean, velocity: Float, action: () -> Unit) {
        if (mode == null) {
            if (commit) action()
            return
        }
        val token = generation
        try {
            springPosition.snapTo(drag)
            settling = true
            val initialVelocity = videoRevealVelocity(velocity, travel())
            // Identical responsive settle to ReaderPlayerLayer.
            withContext(ReaderGestureDurationScale) {
                springPosition.animateTo(if (commit) 1f else 0f, playerSettleSpring, initialVelocity = initialVelocity)
            }
            if (commit && generation == token) action()
        } finally {
            if (generation == token) reset()
        }
    }

    fun reset() {
        generation++
        mode = null
        frame = null
        settling = false
        drag = 0f
    }
}

private fun VideoRevealState.expandedFraction(): Float =
    videoExpandedRevealFraction(progress, mode == VideoRevealMode.MINIMIZE)

private fun VideoRevealState.localDock(density: Density): Rect? {
    val viewport = viewport ?: return null
    val bounds = dock ?: with(density) {
        Rect(viewport.left + 16.dp.toPx(), viewport.bottom - 88.dp.toPx(),
            viewport.right - 16.dp.toPx(), viewport.bottom - 36.dp.toPx())
    }
    return Rect(bounds.left - viewport.left, bounds.top - viewport.top,
        bounds.right - viewport.left, bounds.bottom - viewport.top)
}

/** Same measured and rounded panel clip as the native audio ReaderPlayerLayer.
 * Applied to the actual VideoStage; there is no second page or glass capture. */
@Composable
internal fun Modifier.videoStageRevealMotion(reveal: VideoRevealState?): Modifier {
    if (reveal == null) return this
    val density = LocalDensity.current
    return graphicsLayer {
        val dock = reveal.localDock(density)
        val viewport = reveal.viewport
        if (reveal.morphing && dock != null && viewport != null) {
            val p = reveal.expandedFraction()
            val panel = interpolateBounds(dock, Rect(0f, 0f, viewport.width, viewport.height), p)
            shape = PlayerPanelShape(panel, 26.dp.toPx() * (1f - p))
            clip = true
        } else {
            clip = false
        }
    }
}

internal fun VideoRevealState.sceneAlpha(): Float =
    if (morphing) (expandedFraction() / .30f).coerceIn(0f, 1f) else 1f

internal fun VideoRevealState.controlAlpha(): Float =
    if (morphing) ((expandedFraction() - 0.18f) / 0.64f).coerceIn(0f, 1f) else 1f

internal enum class FilmControl { HEADER, TRANSPORT, FOOTER }

/** All three groups follow the same spring as the frame. Positions are evaluated
 * in the draw layer so a drag never remeasures the controls or restarts their gestures. */
@Composable
internal fun Modifier.filmControlMotion(reveal: VideoRevealState?, group: FilmControl): Modifier {
    if (reveal == null) return this
    val density = LocalDensity.current
    return graphicsLayer {
        val viewport = reveal.viewport
        val dock = reveal.localDock(density)
        if (!reveal.morphing || viewport == null || dock == null) return@graphicsLayer
        val collapse = 1f - reveal.expandedFraction()
        val center = group == FilmControl.TRANSPORT
        val button = if (center) reveal.playButton else null
        val x = button?.let { it.center.x - viewport.left } ?: dock.center.x
        val y = button?.let { it.center.y - viewport.top } ?: dock.center.y
        val startY = when (group) {
            FilmControl.HEADER -> size.height / 2f
            FilmControl.TRANSPORT -> viewport.height / 2f
            FilmControl.FOOTER -> viewport.height - size.height / 2f
        }
        translationX = (x - viewport.width / 2f) * collapse
        translationY = (y - startY) * collapse
        val targetScale = if (center) .58f else (dock.width / viewport.width.coerceAtLeast(1f) * .8f).coerceIn(.35f, .85f)
        scaleX = 1f - (1f - targetScale) * collapse
        scaleY = scaleX
        alpha = if (center) ((1f - collapse) / .46f).coerceIn(0f, 1f) else reveal.controlAlpha()
    }
}

/** A single stable cached frame is the hero; the actual SurfaceView is not
 * transformed by the gesture. The stage's own wallpaper and native controls
 * remain in composition with the audio-style reveal opacity. */
@Composable
internal fun VideoRevealHero(reveal: VideoRevealState, state: VideoState, edgeToEdge: Boolean) {
    val viewport = reveal.viewport ?: return
    val density = LocalDensity.current
    val start = reveal.localDock(density) ?: return
    val title = state.film?.title ?: return
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    val estimatedTarget = if (edgeToEdge) {
        val (width, height) = fittedVideoSize(viewport.width, viewport.height, state.videoAspect)
        val left = (viewport.width - width) / 2f
        val top = (viewport.height - height) / 2f
        Rect(left, top, left + width, top + height)
    } else with(density) {
        val left = (insets.calculateLeftPadding(layoutDirection) + ReaderPageGutter).toPx()
        val top = (insets.calculateTopPadding() + ReaderPageGutter).toPx()
        val right = viewport.width - (insets.calculateRightPadding(layoutDirection) + ReaderPageGutter).toPx()
        val bottom = viewport.height - (insets.calculateBottomPadding() + ReaderPageGutter).toPx()
        val (width, height) = fittedVideoSize(right - left, bottom - top, state.videoAspect)
        val cx = (left + right) / 2f
        val cy = (top + bottom) / 2f
        Rect(cx - width / 2f, cy - height / 2f, cx + width / 2f, cy + height / 2f)
    }
    val p = reveal.expandedFraction()
    fun local(rect: Rect) = Rect(rect.left - viewport.left, rect.top - viewport.top,
        rect.right - viewport.left, rect.bottom - viewport.top)
    var media by remember(viewport) { mutableStateOf<Rect?>(null) }
    Box(Modifier.fillMaxSize()) {
        if (!edgeToEdge) BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(ReaderPageGutter)) {
            val (width, height) = fittedVideoSize(maxWidth.value, maxHeight.value, state.videoAspect)
            Box(Modifier.align(Alignment.Center).size(width.dp, height.dp)
                .onGloballyPositioned { media = local(it.readerBounds()) })
        }
        val thumb = reveal.artwork?.let(::local) ?: start
        val target = if (edgeToEdge) estimatedTarget else media ?: estimatedTarget
        val image = interpolateBounds(thumb, target, p)
        Box(with(density) {
            Modifier.absoluteOffset { IntOffset(image.left.roundToInt(), image.top.roundToInt()) }
                .size(image.width.coerceAtLeast(1f).toDp(), image.height.coerceAtLeast(1f).toDp())
        }.clip(RoundedCornerShape(6.dp * (1f - p))), contentAlignment = Alignment.Center) {
            val snapshot = reveal.frame
            if (snapshot != null) {
                Image(snapshot, contentDescription = null, Modifier.matchParentSize(), contentScale = ContentScale.Fit)
            } else {
                VideoCover(title, Modifier.matchParentSize(), contentScale = ContentScale.Fit)
            }
        }
    }
}

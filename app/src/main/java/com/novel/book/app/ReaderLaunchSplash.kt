package com.novel.book.app

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

internal val LocalHomeLaunchReady = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }
internal val LocalHomeLaunchFallback = staticCompositionLocalOf { false }
internal val LocalQuickStartEntranceReady = staticCompositionLocalOf { true }

internal const val IntroMillis = 4_400
private const val FadeMillis = 300
private val LaunchInk = Color(0xFF101010)

@Composable
internal fun ReaderLaunchSplash(
    platformReleased: Boolean,
    settingsLoaded: Boolean,
    readyToReveal: Boolean,
    smoothAnimations: Boolean,
    onFinished: () -> Unit,
) {
    val systemAnimations = remember { ValueAnimator.areAnimatorsEnabled() }
    val animate = smoothAnimations && systemAnimations
    var elapsed by remember { mutableFloatStateOf(0f) }
    val fade = remember { Animatable(1f) }
    var platformFallback by remember { mutableStateOf(false) }
    var introFinished by remember { mutableStateOf(false) }
    val canAnimate = settingsLoaded && (platformReleased || platformFallback)

    LaunchedEffect(platformReleased) {
        if (!platformReleased) {
            delay(1_000)
            platformFallback = true
        }
    }
    LaunchedEffect(canAnimate, animate) {
        if (canAnimate && !introFinished) {
            if (animate) {
                // Frame timestamps preserve the approved timeline even at 0.5x animator scale.
                val start = withFrameNanos { it }
                while (elapsed < 3500f) {
                    elapsed = withFrameNanos { (it - start) / 1_000_000f }
                }
                // The finished mark is static. No frame loop while waiting for Home.
                delay((IntroMillis - elapsed.toLong()).coerceAtLeast(0L))
            }
            elapsed = IntroMillis.toFloat()
            introFinished = true
        }
    }
    LaunchedEffect(readyToReveal, introFinished, animate) {
        if (!readyToReveal) fade.snapTo(1f)
        if (readyToReveal && introFinished) {
            withFrameNanos { }
            if (animate) fade.animateTo(0f, tween(FadeMillis))
            onFinished()
        }
    }

    BackHandler { }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(Color.White)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // The reference is 720 x 1560, with a 150 px book before the lift.
        val unit = minOf(maxWidth / 360f, maxHeight / 390f, 1.5.dp)
        val vector = ImageVector.vectorResource(R.drawable.novelbook_launch_mark)
        val book = remember(vector) { InkBook(vector) }
        Canvas(Modifier.size(unit * 135f).graphicsLayer {
            val lift = splashEase(elapsed, 2500f, 2980f)
            scaleX = 1f + .08f * lift
            scaleY = scaleX
            translationY = -(unit * (26f + 3f * lift)).toPx()
        }) {
            drawIntoCanvas { book.draw(it.nativeCanvas, size.width, elapsed) }
        }
        BasicText(
            "NovelBook",
            Modifier.offset(y = unit * 38f).graphicsLayer {
                val shown = splashEase(elapsed, 3000f, 3500f)
                alpha = shown
                translationY = (1f - shown) * (unit * 12f).toPx()
            },
            style = TextStyle(color = LaunchInk, fontSize = with(LocalDensity.current) { (unit * 22f).toSp() }),
        )
    }
}

// The two closed contours are taken directly from the launcher vector in their original order.
internal class InkBook(vector: ImageVector) {
    private val width = vector.viewportWidth
    private val logo = PathParser().addPathNodes((vector.root[0] as VectorPath).pathData).toPath().asAndroidPath()
    private val bounds = RectF().also { logo.computeBounds(it, true) }
    private val pages = PathMeasure(logo, false).let { measure ->
        List(2) { index ->
            if (index == 1) check(measure.nextContour())
            val page = Path()
            check(measure.getSegment(0f, measure.length, page, true))
            page.close()
            PathMeasure(page, true)
        }
    }
    private val segment = Path()
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = LaunchInk.toArgb()
        strokeWidth = 1.15f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun draw(canvas: android.graphics.Canvas, side: Float, ms: Float) {
        val save = canvas.save()
        canvas.scale(side / width, side / width)
        val fill = splashEase(ms, 1720f, 2480f)
        if (fill < 1f) {
            ink.style = Paint.Style.STROKE
            ink.alpha = 255
            stroke(canvas, pages[0], splashEase(ms, 0f, 850f))
            stroke(canvas, pages[1], splashEase(ms, 850f, 1660f))
        }
        if (fill > 0f) {
            ink.style = Paint.Style.FILL
            ink.alpha = 255
            if (fill < 1f) canvas.clipRect(bounds.left, bounds.bottom - bounds.height() * fill, bounds.right, bounds.bottom)
            canvas.drawPath(logo, ink)
        }
        canvas.restoreToCount(save)
    }

    private fun stroke(canvas: android.graphics.Canvas, page: PathMeasure, fraction: Float) {
        if (fraction <= 0f) return
        segment.rewind()
        if (page.getSegment(0f, page.length * fraction, segment, true)) canvas.drawPath(segment, ink)
    }
}

private fun splashEase(progress: Float, start: Float, end: Float): Float {
    val fraction = ((progress - start) / (end - start)).coerceIn(0f, 1f)
    return fraction * fraction * (3f - 2f * fraction)
}

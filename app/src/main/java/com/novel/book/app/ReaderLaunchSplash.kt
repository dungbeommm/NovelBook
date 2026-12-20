package com.novel.book.app

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

internal val LocalHomeLaunchReady = staticCompositionLocalOf<(() -> Unit)?> { null }
internal val LocalHomeLaunchFallback = staticCompositionLocalOf { false }
internal val LocalQuickStartEntranceReady = staticCompositionLocalOf { true }

private const val IntroMillis = 420
private const val OpenMillis = 540
private val LaunchInk = Color(0xFF101010)

@Composable
internal fun ReaderLaunchSplash(
    platformReleased: Boolean,
    readyToReveal: Boolean,
    smoothAnimations: Boolean,
    onFinished: () -> Unit,
) {
    val systemAnimations = remember { ValueAnimator.areAnimatorsEnabled() }
    val animate = smoothAnimations && systemAnimations
    val intro = remember { Animatable(0f) }
    val opening = remember { Animatable(0f) }
    var platformFallback by remember { mutableStateOf(false) }
    var introFinished by remember { mutableStateOf(false) }
    val canAnimate = platformReleased || platformFallback

    LaunchedEffect(platformReleased) {
        if (!platformReleased) {
            delay(1_000)
            platformFallback = true
        }
    }
    LaunchedEffect(canAnimate, animate) {
        if (canAnimate && !introFinished) {
            if (animate) intro.animateTo(1f, tween(IntroMillis, easing = LinearEasing))
            else intro.snapTo(1f)
            introFinished = true
        }
    }
    LaunchedEffect(readyToReveal, introFinished, animate) {
        if (readyToReveal && introFinished) {
            withFrameNanos { }
            if (animate) opening.animateTo(1f, tween(OpenMillis, easing = LinearEasing))
            onFinished()
        }
    }

    BackHandler { }
    Box(
        Modifier.fillMaxSize()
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
        Canvas(Modifier.fillMaxSize()) {
            val opened = splashEase(opening.value, 0.10f, 0.94f)
            if (opened == 0f) {
                drawRect(Color.White)
                return@Canvas
            }
            if (opened == 1f) return@Canvas
            val width = size.width * opened
            val height = size.height * opened
            val corner = CornerRadius(20.dp.toPx() * (1f - opened))
            val page = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(
                            left = center.x - width / 2,
                            top = center.y - height / 2,
                            right = center.x + width / 2,
                            bottom = center.y + height / 2,
                        ),
                        cornerRadius = corner,
                    ),
                )
            }
            clipPath(page, ClipOp.Difference) { drawRect(Color.White) }
        }
        val mark = painterResource(R.drawable.novelbook_launch_mark)
        for (leftPage in listOf(true, false)) {
            val direction = if (leftPage) -1f else 1f
            Image(
                painter = mark,
                contentDescription = null,
                colorFilter = ColorFilter.tint(LaunchInk),
                modifier = Modifier.size(128.dp)
                    .graphicsLayer {
                        val entrance = splashEase(intro.value, 0f, .75f)
                        val spread = splashEase(opening.value, 0f, .72f)
                        scaleX = .82f + .18f * entrance + 2.3f * spread
                        scaleY = scaleX
                        rotationY = direction * 53f * spread
                        cameraDistance = 384.dp.toPx()
                        translationX = direction * 34.dp.toPx() * spread
                        translationY = -18.dp.toPx() * entrance * (1f - spread)
                        alpha = 1f - splashEase(opening.value, .38f, .76f)
                    }
                    .drawWithContent {
                        val fold = size.width / 2
                        if (leftPage) clipRect(right = fold) { this@drawWithContent.drawContent() }
                        else clipRect(left = fold) { this@drawWithContent.drawContent() }
                    },
            )
        }
        BasicText(
            "NovelBook",
            Modifier.offset(y = 43.dp).graphicsLayer {
                val shown = splashEase(intro.value, .04f, 1f)
                alpha = shown * (1f - splashEase(opening.value, 0f, .28f))
                translationY = (1f - shown) * 6.dp.toPx()
            },
            style = TextStyle(color = LaunchInk, fontSize = 24.sp),
        )
    }
}

private fun splashEase(progress: Float, start: Float, end: Float): Float {
    val fraction = ((progress - start) / (end - start)).coerceIn(0f, 1f)
    return fraction * fraction * (3f - 2f * fraction)
}

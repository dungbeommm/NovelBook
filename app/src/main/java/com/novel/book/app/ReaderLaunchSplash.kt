package com.novel.book.app

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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

private const val IntroMillis = 1_200
private const val FadeMillis = 300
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
    val fade = remember { Animatable(1f) }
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
            if (animate) fade.animateTo(0f, tween(FadeMillis))
            onFinished()
        }
    }

    BackHandler { }
    Box(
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
        Image(
            painter = painterResource(R.drawable.novelbook_launch_mark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(LaunchInk),
            modifier = Modifier.size(128.dp).graphicsLayer {
                val entrance = splashEase(intro.value, 0f, .33f)
                val lift = splashEase(intro.value, .15f, .54f)
                scaleX = .82f + .18f * entrance
                scaleY = scaleX
                translationY = -18.dp.toPx() * lift
            },
        )
        BasicText(
            "NovelBook",
            Modifier.offset(y = 43.dp).graphicsLayer {
                val shown = splashEase(intro.value, .26f, .64f)
                alpha = shown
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

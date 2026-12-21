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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

internal val LocalHomeLaunchReady = staticCompositionLocalOf<(() -> Unit)?> { null }
internal val LocalHomeLaunchFallback = staticCompositionLocalOf { false }
internal val LocalQuickStartEntranceReady = staticCompositionLocalOf { true }

private const val LogoOpeningMillis = 280
private const val FadeStartMillis = 580
private const val FadeDurationMillis = 250
private val LaunchBackground = Color.White
private val LaunchInk = Color(0xFF101010)

@Composable
internal fun ReaderLaunchSplash(
    platformReleased: Boolean,
    readyToReveal: Boolean,
    smoothAnimations: Boolean,
    onLogoOpened: () -> Unit,
    onFinished: () -> Unit,
) {
    val systemAnimations = remember { ValueAnimator.areAnimatorsEnabled() }
    val animate = smoothAnimations && systemAnimations
    val timeline = remember { Animatable(0f) }
    val revealReady by rememberUpdatedState(readyToReveal)
    val showContent by rememberUpdatedState(onLogoOpened)
    val finish by rememberUpdatedState(onFinished)
    var platformFallback by remember { mutableStateOf(false) }
    val canAnimate = platformReleased || platformFallback

    LaunchedEffect(platformReleased) {
        if (!platformReleased) {
            delay(1_000)
            platformFallback = true
        }
    }
    LaunchedEffect(canAnimate, animate) {
        if (!canAnimate) return@LaunchedEffect
        val logoOpened = LogoOpeningMillis.toFloat()
        val fadeStart = FadeStartMillis.toFloat()
        if (animate && timeline.value < logoOpened) {
            timeline.animateTo(
                logoOpened,
                tween((logoOpened - timeline.value).toInt(), easing = LinearEasing),
            )
        }
        withFrameNanos { }
        showContent()
        if (animate && timeline.value < fadeStart) {
            timeline.animateTo(
                fadeStart,
                tween((fadeStart - timeline.value).toInt(), easing = LinearEasing),
            )
        } else {
            timeline.snapTo(fadeStart)
        }
        snapshotFlow { revealReady }.first { it }
        withFrameNanos { }
        if (animate) {
            timeline.animateTo(
                fadeStart + FadeDurationMillis,
                tween(FadeDurationMillis, easing = LinearEasing),
            )
        }
        finish()
    }

    BackHandler { }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .graphicsLayer {
                alpha = 1f - splashEase(
                    timeline.value,
                    FadeStartMillis.toFloat(),
                    (FadeStartMillis + FadeDurationMillis).toFloat(),
                )
            }
            .background(LaunchBackground)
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
        val screenHeight = maxHeight
        val mark = painterResource(R.drawable.novelbook_launch_mark)
        Box(
            Modifier.offset(y = screenHeight * -.02f - 4.dp).size(128.dp).graphicsLayer {
                val shown = splashEase(timeline.value, 20f, LogoOpeningMillis.toFloat())
                val zoom = 1f + .15f * splashEase(timeline.value, 250f, 800f)
                scaleX = (.93f + .07f * shown) * zoom
                scaleY = scaleX
                alpha = shown
            },
        ) {
            for (leftPage in listOf(true, false)) {
                Image(
                    painter = mark,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(LaunchInk),
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer {
                            val shown = splashEase(timeline.value, 20f, LogoOpeningMillis.toFloat())
                            transformOrigin = TransformOrigin(if (leftPage) 52f / 108f else 56f / 108f, .5f)
                            scaleX = .22f + .78f * shown
                        }
                        .drawWithContent {
                            val fold = size.width / 2
                            if (leftPage) clipRect(right = fold) { this@drawWithContent.drawContent() }
                            else clipRect(left = fold) { this@drawWithContent.drawContent() }
                        },
                )
            }
        }
        BasicText(
            "NovelBook",
            Modifier.offset(y = screenHeight * .062f - 9.dp).graphicsLayer {
                alpha = splashEase(timeline.value, 20f, LogoOpeningMillis.toFloat())
                translationY = (screenHeight * (34f / 1560f)).toPx() *
                    splashEase(timeline.value, 250f, 820f)
            },
            style = TextStyle(color = LaunchInk, fontSize = 24.sp),
        )
    }
}

private fun splashEase(progress: Float, start: Float, end: Float): Float {
    val fraction = ((progress - start) / (end - start)).coerceIn(0f, 1f)
    return fraction * fraction * (3f - 2f * fraction)
}

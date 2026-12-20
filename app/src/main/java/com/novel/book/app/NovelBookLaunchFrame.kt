package com.novel.book.app

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun NovelBookLaunchFrame(
    enabled: Boolean,
    ready: Boolean,
    smoothAnimations: Boolean,
    onFinished: () -> Unit,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(enabled) }
    val motion = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    var introFinished by remember { mutableStateOf(!enabled) }
    val systemMotion = remember { ValueAnimator.areAnimatorsEnabled() }

    LaunchedEffect(enabled) {
        if (enabled) {
            if (systemMotion && (!ready || smoothAnimations)) {
                motion.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
            } else {
                motion.snapTo(1f)
            }
            introFinished = true
        }
    }
    LaunchedEffect(ready, introFinished) {
        if (visible && ready && introFinished) {
            // Let the destination draw beneath the splash before revealing it.
            withFrameNanos { }
            withFrameNanos { }
            if (smoothAnimations && systemMotion) fade.animateTo(0f, tween(140))
            visible = false
            onFinished()
        }
    }
    Box(Modifier.fillMaxSize()) {
        content()
        BackHandler(enabled = visible) { }
        if (visible) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = fade.value }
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
                    val progress = motion.value
                    drawRect(Color(0xFF16465A))
                    val start = 90.dp.toPx()
                    val w = start + (size.width * 1.12f - start) * progress
                    val h = start + (size.height * 1.12f - start) * progress
                    val topLeft = Offset((size.width - w) / 2, (size.height - h) / 2)
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF187F75), Color(0xFF154760)),
                            start = topLeft,
                            end = topLeft + Offset(w, h * 0.76f),
                        ),
                        topLeft = topLeft,
                        size = Size(w, h),
                        cornerRadius = CornerRadius(22.dp.toPx()),
                    )
                }
                Image(
                    painter = painterResource(R.drawable.novelbook_launch_mark),
                    contentDescription = null,
                    modifier = Modifier.size(136.dp).graphicsLayer {
                        val progress = motion.value
                        scaleX = 0.48f + 0.52f * progress
                        scaleY = scaleX
                        translationY = -30.dp.toPx() * progress
                    },
                )
                Text(
                    text = "NovelBook",
                    fontSize = 28.sp,
                    color = Color(0xFFFAF8F1),
                    modifier = Modifier.offset(y = 48.dp).graphicsLayer {
                        alpha = ((motion.value - 0.62f) / 0.38f).coerceIn(0f, 1f)
                    },
                )
            }
        }
    }
}

@Composable
internal fun NovelBookLogo(modifier: Modifier, tint: Color) {
    Image(
        painter = painterResource(R.drawable.novelbook_launch_mark),
        contentDescription = null,
        modifier = modifier,
        colorFilter = ColorFilter.tint(tint),
    )
}

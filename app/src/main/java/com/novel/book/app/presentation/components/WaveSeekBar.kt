/*
 * WaveSeekBar -- thanh tua dạng sóng.
 *
 * Pha sóng chỉ được đọc trong draw phase, vì vậy animation không recompose hay
 * remeasure cây Player. Khi tạm dừng coroutine dừng hẳn; khi phát, vòng lặp nối
 * 2π về 0 (cùng một hình) nên không có khung hình bị cắt.
 */
package com.novel.book.app.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.rememberHaptics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val WAVE_HAPTIC_SEGMENTS = 36

@Composable
fun WaveSeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    activeColor: Color,
    inactiveColor: Color,
    thumbColor: Color,
    modifier: Modifier = Modifier,
    animate: Boolean = false,
    waveLength: Dp = 22.dp,
    amplitude: Dp = 3.dp,
    stroke: Dp = 4.dp,
    thumbRadius: Dp = 7.dp,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val v = value.coerceIn(0f, 1f)
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val onChange by rememberUpdatedState(onValueChange)
    val onFinished by rememberUpdatedState(onValueChangeFinished)
    val currentHaptics by rememberUpdatedState(haptics)

    val phase = remember { Animatable(0f) }
    val path = remember { Path() }
    val amplitudePx = remember(density, amplitude) { with(density) { amplitude.toPx() } }
    val waveLengthPx = remember(density, waveLength) {
        with(density) { waveLength.toPx() }.coerceAtLeast(1f)
    }
    val strokePx = remember(density, stroke) { with(density) { stroke.toPx() } }
    val waveStroke = remember(strokePx) {
        Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    val thumbRadiusPx = remember(density, thumbRadius) { with(density) { thumbRadius.toPx() } }
    val padPx = remember(thumbRadiusPx, strokePx) { maxOf(thumbRadiusPx * 1.4f, strokePx) }
    val minimumStepPx = remember(density) { with(density) { 2.dp.toPx() }.coerceAtLeast(3f) }

    var isDragging by remember { mutableStateOf(false) }
    var lastBucket by remember { mutableIntStateOf((v * WAVE_HAPTIC_SEGMENTS).roundToInt()) }
    if (!isDragging) {
        lastBucket = (v * WAVE_HAPTIC_SEGMENTS).roundToInt()
    }

    val animatedThumbRadiusPx by animateFloatAsState(
        targetValue = if (isDragging) thumbRadiusPx * 1.36f else thumbRadiusPx,
        animationSpec = Motion.PressSpring,
        label = "waveThumbRadius",
    )

    LaunchedEffect(animate) {
        if (!animate) {
            phase.stop()
            return@LaunchedEffect
        }
        val twoPi = (2.0 * PI).toFloat()
        while (isActive) {
            val current = phase.value % twoPi
            phase.snapTo(current)
            val remainingFraction = ((twoPi - current) / twoPi).coerceIn(0.01f, 1f)
            val durationMs = (Motion.WaveCycleMs * remainingFraction).roundToInt().coerceAtLeast(16)
            phase.animateTo(
                targetValue = twoPi,
                animationSpec = tween(durationMs, easing = LinearEasing),
            )
            // 2π và 0 cho đúng cùng vị trí sóng nên bước nối này không nhìn thấy.
            phase.snapTo(0f)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .pointerInput(enabled, padPx) {
                if (!enabled) return@pointerInput

                fun xToFraction(x: Float): Float {
                    val trackW = (size.width - padPx * 2f).coerceAtLeast(1f)
                    return ((x - padPx) / trackW).coerceIn(0f, 1f)
                }

                fun emitSeek(x: Float, isTap: Boolean) {
                    val next = xToFraction(x)
                    val bucket = (next * WAVE_HAPTIC_SEGMENTS).roundToInt()
                    if (bucket != lastBucket) {
                        lastBucket = bucket
                        currentHaptics.sliderTick()
                    } else if (isTap) {
                        currentHaptics.tick()
                    }
                    onChange(next)
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    val startX = down.position.x
                    val startY = down.position.y
                    var dragStarted = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!dragStarted) {
                                emitSeek(change.position.x, isTap = true)
                            } else {
                                currentHaptics.snap()
                            }
                            isDragging = false
                            onFinished?.invoke()
                            break
                        }
                        if (change.isConsumed) {
                            isDragging = false
                            break
                        }
                        val dx = change.position.x - startX
                        val dy = change.position.y - startY
                        if (!dragStarted) {
                            if (abs(dx) > slop && abs(dx) >= abs(dy)) {
                                dragStarted = true
                                isDragging = true
                                change.consume()
                                emitSeek(change.position.x, isTap = false)
                            } else if (abs(dy) > slop && abs(dy) > abs(dx)) {
                                break
                            }
                        } else {
                            change.consume()
                            emitSeek(change.position.x, isTap = false)
                        }
                    }
                    isDragging = false
                }
            },
    ) {
        val w = size.width
        val cy = size.height / 2f
        val trackStart = padPx.coerceAtMost(w / 2f)
        val trackEnd = (w - padPx).coerceAtLeast(trackStart)
        val trackW = (trackEnd - trackStart).coerceAtLeast(1f)
        val activeEnd = trackStart + trackW * v
        val activeLen = (activeEnd - trackStart).coerceAtLeast(0f)
        val livePhase = phase.value

        path.rewind()
        path.moveTo(trackStart, cy)
        if (activeLen > 0.5f) {
            var x = trackStart
            // Tối đa khoảng 180 đoạn cho phần active. Trên tablet/1440p cách cũ có
            // thể tính sin và nối Path hơn 500 lần mỗi frame ở 120 Hz.
            val stepPx = maxOf(minimumStepPx, activeLen / 180f)
            while (x < activeEnd) {
                val fade = ((activeEnd - x) / (waveLengthPx * 0.6f)).coerceIn(0f, 1f)
                val y = cy + amplitudePx * fade *
                    sin(((x - trackStart) / waveLengthPx) * 2.0 * PI + livePhase).toFloat()
                path.lineTo(x, y)
                x += stepPx
            }
            path.lineTo(activeEnd, cy)
        }
        drawPath(
            path = path,
            color = activeColor,
            style = waveStroke,
        )

        if (activeEnd < trackEnd) {
            drawLine(
                color = inactiveColor,
                start = Offset(activeEnd, cy),
                end = Offset(trackEnd, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(
            color = thumbColor,
            radius = animatedThumbRadiusPx,
            center = Offset(activeEnd, cy),
        )
    }
}

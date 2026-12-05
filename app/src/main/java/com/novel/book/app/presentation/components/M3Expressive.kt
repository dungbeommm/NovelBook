package com.novel.book.app.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import kotlin.math.abs
import kotlin.math.roundToInt

private fun snapSliderValue(
    fraction: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
): Float {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
    val clamped = fraction.coerceIn(0f, 1f)
    val finalFrac = if (steps > 0) {
        val intervals = steps + 1
        (clamped * intervals).roundToInt().coerceIn(0, intervals) / intervals.toFloat()
    } else {
        clamped
    }
    return (valueRange.start + finalFrac * span).coerceIn(valueRange.start, valueRange.endInclusive)
}

private fun sliderFraction(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
): Float {
    val span = valueRange.endInclusive - valueRange.start
    if (span <= 0f) return 0f
    return ((value - valueRange.start) / span).coerceIn(0f, 1f)
}

private fun sliderBucket(
    fraction: Float,
    steps: Int,
): Int {
    val segments = if (steps > 0) steps + 1 else 20
    return (fraction.coerceIn(0f, 1f) * segments).roundToInt()
}

/**
 * Adaptive Mornye 5.4 / Material 3 Expressive slider:
 *  - Split active/inactive rounded tracks separated by a crisp gap around a tall vertical pill handle
 *  - Signature Mornye 5.4 glass-lens thumb expansion while holding/dragging
 *  - Stop dots, style-aware spring feedback, haptics, and reduced-motion support.
 */
@Composable
fun M3ExpressiveSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val smooth = styleConfig.smoothAnimations
    val isMornye = styleConfig.isMornye
    val isDark = styleConfig.isDark
    val haptics = rememberHaptics()
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentHaptics by rememberUpdatedState(haptics)

    val targetFraction = sliderFraction(value, valueRange)
    var isDragging by remember { mutableStateOf(false) }
    var lastBucket by remember { mutableIntStateOf(sliderBucket(targetFraction, steps)) }
    if (!isDragging) {
        lastBucket = sliderBucket(targetFraction, steps)
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (isDragging || !smooth) snap() else Motion.SpatialFast,
        label = "m3ExpressiveSliderFrac",
    )
    val dragProgress by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = Motion.controlThumbSpring(styleConfig.style, smooth),
        label = "m3ExpressiveSliderDrag",
    )

    val activeTrackColor = cs.primary
    val inactiveTrackColor = if (isMornye) {
        cs.onSurface.copy(alpha = if (isDark) 0.14f else 0.10f)
    } else {
        cs.secondaryContainer
    }
    val activeDotColor = cs.onPrimary.copy(alpha = 0.8f)
    val inactiveDotColor = cs.primary.copy(alpha = 0.6f)
    val trackPath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .semantics {
                if (!enabled) disabled()
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = value.coerceIn(valueRange.start, valueRange.endInclusive),
                    range = valueRange,
                    steps = steps,
                )
                setProgress { targetValue ->
                    if (!enabled) return@setProgress false
                    val clamped = targetValue.coerceIn(valueRange.start, valueRange.endInclusive)
                    val snapped = snapSliderValue(sliderFraction(clamped, valueRange), valueRange, steps)
                    currentOnValueChange(snapped)
                    currentOnFinished?.invoke()
                    true
                }
            }
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                val maxHandleHalfPx = 2.75.dp.toPx()

                fun xToFraction(x: Float): Float {
                    val travel = (size.width - maxHandleHalfPx * 2f).coerceAtLeast(1f)
                    return ((x - maxHandleHalfPx) / travel).coerceIn(0f, 1f)
                }

                fun commitX(x: Float, fireTickDirectly: Boolean) {
                    val rawFrac = xToFraction(x)
                    val snapped = snapSliderValue(rawFrac, valueRange, steps)
                    val snappedFrac = sliderFraction(snapped, valueRange)
                    val nextBucket = sliderBucket(snappedFrac, steps)
                    if (nextBucket != lastBucket) {
                        lastBucket = nextBucket
                        currentHaptics.sliderTick()
                    } else if (fireTickDirectly) {
                        currentHaptics.sliderTick()
                    }
                    currentOnValueChange(snapped)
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
                                commitX(change.position.x, fireTickDirectly = true)
                            } else {
                                currentHaptics.snap()
                            }
                            isDragging = false
                            currentOnFinished?.invoke()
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
                                commitX(change.position.x, fireTickDirectly = false)
                            } else if (abs(dy) > slop && abs(dy) > abs(dx)) {
                                break
                            }
                        } else {
                            change.consume()
                            commitX(change.position.x, fireTickDirectly = false)
                        }
                    }
                    isDragging = false
                }
            },
    ) {
        val w = size.width
        val cy = size.height / 2f
        val trackHeightPx = if (isMornye) 10.dp.toPx() else 12.dp.toPx()
        val trackTop = cy - trackHeightPx / 2f
        val trackBottom = cy + trackHeightPx / 2f
        val outerRadiusPx = trackHeightPx / 2f
        val innerCornerPx = 4.dp.toPx()
        val gapPx = if (isMornye) lerp(6.dp.toPx(), 10.dp.toPx(), dragProgress) else 7.dp.toPx()

        val handleWidthPx = if (isMornye) {
            lerp(5.dp.toPx(), 18.dp.toPx(), dragProgress)
        } else {
            lerp(4.dp.toPx(), 5.5.dp.toPx(), dragProgress)
        }
        val handleHeightPx = if (isMornye) {
            lerp(28.dp.toPx(), 34.dp.toPx(), dragProgress)
        } else {
            lerp(32.dp.toPx(), 36.dp.toPx(), dragProgress)
        }
        val maxHandleHalfPx = 9.dp.toPx()
        val handleCenterX = lerp(maxHandleHalfPx, (w - maxHandleHalfPx).coerceAtLeast(maxHandleHalfPx), animatedFraction)

        val activeRight = (handleCenterX - gapPx).coerceAtLeast(0f)
        if (activeRight > 1f) {
            val rightCorner = minOf(innerCornerPx, activeRight / 2f)
            val leftCorner = minOf(outerRadiusPx, activeRight / 2f)
            trackPath.rewind()
            trackPath.addRoundRect(
                RoundRect(
                    left = 0f,
                    top = trackTop,
                    right = activeRight,
                    bottom = trackBottom,
                    topLeftCornerRadius = CornerRadius(leftCorner),
                    topRightCornerRadius = CornerRadius(rightCorner),
                    bottomRightCornerRadius = CornerRadius(rightCorner),
                    bottomLeftCornerRadius = CornerRadius(leftCorner),
                ),
            )
            drawPath(trackPath, color = activeTrackColor)
        }

        val inactiveLeft = (handleCenterX + gapPx).coerceAtMost(w)
        val inactiveWidth = w - inactiveLeft
        if (inactiveWidth > 1f) {
            val leftCorner = minOf(innerCornerPx, inactiveWidth / 2f)
            val rightCorner = minOf(outerRadiusPx, inactiveWidth / 2f)
            trackPath.rewind()
            trackPath.addRoundRect(
                RoundRect(
                    left = inactiveLeft,
                    top = trackTop,
                    right = w,
                    bottom = trackBottom,
                    topLeftCornerRadius = CornerRadius(leftCorner),
                    topRightCornerRadius = CornerRadius(rightCorner),
                    bottomRightCornerRadius = CornerRadius(rightCorner),
                    bottomLeftCornerRadius = CornerRadius(leftCorner),
                ),
            )
            drawPath(trackPath, color = inactiveTrackColor)
        }

        val dotRadiusPx = 1.75.dp.toPx()
        val dotGapGuardPx = gapPx + 1.5.dp.toPx()
        if (steps in 1..15) {
            val intervals = steps + 1
            val dotInset = outerRadiusPx
            for (i in 0..intervals) {
                val sf = i.toFloat() / intervals.toFloat()
                val dotX = lerp(dotInset, (w - dotInset).coerceAtLeast(dotInset), sf)
                if (abs(dotX - handleCenterX) >= dotGapGuardPx) {
                    drawCircle(
                        color = if (dotX < handleCenterX) activeDotColor else inactiveDotColor,
                        radius = dotRadiusPx,
                        center = Offset(dotX, cy),
                    )
                }
            }
        } else {
            val endDotX = (w - outerRadiusPx).coerceAtLeast(outerRadiusPx)
            if (endDotX - handleCenterX >= dotGapGuardPx) {
                drawCircle(
                    color = inactiveDotColor,
                    radius = dotRadiusPx,
                    center = Offset(endDotX, cy),
                )
            }
        }

        val thumbTopLeft = Offset(handleCenterX - handleWidthPx / 2f, cy - handleHeightPx / 2f)
        val thumbSize = Size(handleWidthPx, handleHeightPx)
        val thumbCorner = CornerRadius(handleWidthPx / 2f)

        if (isMornye && dragProgress > 0.05f) {
            // Mornye 5.4 signature: thumb turns to translucent Liquid Glass while held/dragged.
            val glassFill = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (if (isDark) 0.34f else 0.78f) * dragProgress),
                    activeTrackColor.copy(alpha = 0.24f * dragProgress),
                ),
                startY = thumbTopLeft.y,
                endY = thumbTopLeft.y + handleHeightPx,
            )
            drawRoundRect(
                color = activeTrackColor.copy(alpha = (1f - dragProgress * 0.72f).coerceIn(0.18f, 1f)),
                topLeft = thumbTopLeft,
                size = thumbSize,
                cornerRadius = thumbCorner,
            )
            drawRoundRect(
                brush = glassFill,
                topLeft = thumbTopLeft,
                size = thumbSize,
                cornerRadius = thumbCorner,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = (if (isDark) 0.55f else 0.90f) * dragProgress),
                topLeft = thumbTopLeft,
                size = thumbSize,
                cornerRadius = thumbCorner,
                style = Stroke(width = 1.25.dp.toPx()),
            )
        } else {
            drawRoundRect(
                color = activeTrackColor,
                topLeft = thumbTopLeft,
                size = thumbSize,
                cornerRadius = thumbCorner,
            )
        }
    }
}

/**
 * Adaptive Mornye 5.4 / Material 3 Expressive switch:
 *  - 52dp x 32dp track, spring thumb sizing & travel, critically-damped color springs
 *  - In Mornye style, holding the switch morphs the thumb into an elongated translucent glass lens.
 */
@Composable
fun M3ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    showCheck: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val smooth = styleConfig.smoothAnimations
    val isMornye = styleConfig.isMornye
    val isDark = styleConfig.isDark
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val trackColor by animateColorAsState(
        targetValue = if (checked) cs.primary else if (isMornye) cs.onSurface.copy(alpha = if (isDark) 0.16f else 0.12f) else cs.surfaceContainerHighest,
        animationSpec = Motion.effectsColor(smooth),
        label = "m3SwitchTrack",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isMornye -> Color.Transparent
            checked -> cs.primary
            else -> cs.outline
        },
        animationSpec = Motion.effectsColor(smooth),
        label = "m3SwitchBorder",
    )
    val thumbColor by animateColorAsState(
        targetValue = when {
            isMornye -> Color.White
            checked -> cs.onPrimary
            else -> cs.outline
        },
        animationSpec = Motion.effectsColor(smooth),
        label = "m3SwitchThumbColor",
    )
    val thumbDiameter by animateDpAsState(
        targetValue = when {
            isMornye && pressed && enabled -> 28.dp
            isMornye -> 26.dp
            pressed && enabled -> 28.dp
            checked -> 24.dp
            else -> 16.dp
        },
        animationSpec = Motion.controlThumbSpringDp(styleConfig.style, smooth),
        label = "m3SwitchThumbSize",
    )
    val pressProgress by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = Motion.controlThumbSpring(styleConfig.style, smooth),
        label = "m3SwitchPressProgress",
    )
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = Motion.controlThumbSpring(styleConfig.style, smooth),
        label = "m3SwitchThumbProgress",
    )
    val checkPath = remember { Path() }
    val checkColor = cs.primary

    Canvas(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = { next ->
                    haptics.tick()
                    onCheckedChange(next)
                },
            ),
    ) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(h / 2f)
        val strokePx = 2.dp.toPx()

        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = corner,
        )
        if (borderColor != Color.Transparent) {
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(w - strokePx, h - strokePx),
                cornerRadius = CornerRadius((h - strokePx) / 2f),
                style = Stroke(width = strokePx),
            )
        }

        val thumbCenterX = lerp(16.dp.toPx(), w - 16.dp.toPx(), thumbProgress)
        val thumbRadiusPx = thumbDiameter.toPx() / 2f
        val cy = h / 2f

        if (isMornye && pressProgress > 0.05f) {
            // Mornye 5.4 glass-lens thumb expansion while held
            val pillW = thumbDiameter.toPx() + 8.dp.toPx() * pressProgress
            val pillH = thumbDiameter.toPx()
            val clampedCx = thumbCenterX.coerceIn(pillW / 2f + 2.dp.toPx(), w - pillW / 2f - 2.dp.toPx())
            val tl = Offset(clampedCx - pillW / 2f, cy - pillH / 2f)
            val cr = CornerRadius(pillH / 2f)
            drawRoundRect(
                color = thumbColor.copy(alpha = lerp(1f, 0.34f, pressProgress)),
                topLeft = tl,
                size = Size(pillW, pillH),
                cornerRadius = cr,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.85f * pressProgress),
                topLeft = tl,
                size = Size(pillW, pillH),
                cornerRadius = cr,
                style = Stroke(width = 1.25.dp.toPx()),
            )
        } else {
            drawCircle(
                color = thumbColor,
                radius = thumbRadiusPx,
                center = Offset(thumbCenterX, cy),
            )
        }

        if (!isMornye && showCheck && thumbProgress > 0.45f) {
            val r = thumbRadiusPx * 0.56f
            checkPath.rewind()
            checkPath.moveTo(thumbCenterX - r * 0.72f, cy + r * 0.04f)
            checkPath.lineTo(thumbCenterX - r * 0.16f, cy + r * 0.58f)
            checkPath.lineTo(thumbCenterX + r * 0.76f, cy - r * 0.48f)
            drawPath(
                path = checkPath,
                color = checkColor.copy(alpha = ((thumbProgress - 0.45f) / 0.55f).coerceIn(0f, 1f)),
                style = Stroke(
                    width = 1.9.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

package com.novel.book.app.presentation.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.BackPreviewStyle
import com.novel.book.app.presentation.MiuixAppearance
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

// Melox's cross-activity drag curve, minimum scale, and screen-edge margin.
private val aospTravel = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
private const val aospMinScale = 0.9f
private val aospCornerShapes = Array(33) { RoundedCornerShape(it.dp) }

// Scale the midpoint while preserving the start, end, and a continuous settle.
internal fun miuixBackTravel(progress: Float, followPercent: Int): Float {
    val travel = progress.coerceIn(0f, 1f)
    val adjustment = (followPercent.coerceIn(MiuixAppearance.backFollowRange) - 100) / 50f
    return travel + adjustment * travel * (1f - travel)
}

internal fun GraphicsLayerScope.applyReaderBackPose(
    style: BackPreviewStyle,
    progress: Float,
    rtl: Boolean,
    fromRight: Boolean,
    touchDeltaY: Float,
    covered: Boolean = false,
    settled: Float = 0f,
    cornerClip: Boolean = true,
    miuixFollowPercent: Int = 100,
) {
    val travel = progress.coerceIn(0f, 1f)
    val direction = if (rtl) -1f else 1f
    translationX = 0f
    translationY = 0f
    scaleX = 1f
    scaleY = 1f
    alpha = 1f
    shape = RectangleShape
    clip = false

    when (style) {
        BackPreviewStyle.MIUIX -> {
            translationX = (direction * size.width *
                if (covered) -(1f - travel) * 0.25f else miuixBackTravel(travel, miuixFollowPercent))
                .roundToInt().toFloat()
            if (covered) alpha = 0.9f + 0.1f * travel
        }
        BackPreviewStyle.AOSP -> {
            if (size.width <= 0f || size.height <= 0f) return
            val curved = aospTravel.transform(travel)
            val scale = 1f - (1f - aospMinScale) * curved * (1f - settled)
            scaleX = (scale * size.width).roundToInt() / size.width
            scaleY = scaleX
            val margin = 8.dp.toPx()
            val hugMax = (size.width * (1f - aospMinScale) / 2f - margin).coerceAtLeast(0f)
            val drift = 96.dp.toPx()
            val shiftX = if (covered) {
                -(1f - settled) * drift
            } else {
                (if (fromRight) 0f else curved * hugMax) + settled * drift
            }
            val horizontalInset = size.width * (1f - scaleX) / 2f
            translationX = (shiftX + horizontalInset).roundToInt() - horizontalInset
            val ratio = (abs(touchDeltaY) / (size.height / 2f)).coerceAtMost(1f)
            val damped = 1f - (1f - ratio) * (1f - ratio)
            val maxShift = (size.height * (1f - scaleY) / 2f - margin).coerceAtLeast(0f)
            translationY = maxShift * damped * touchDeltaY.sign
            if (!covered) {
                if (cornerClip) {
                    shape = aospCornerShapes[(32f * curved * (1f - settled)).roundToInt().coerceIn(0, 32)]
                    clip = true
                }
                alpha = (1f - settled * 4f).coerceAtLeast(0f)
            }
        }
        BackPreviewStyle.OFF -> Unit
    }
}

internal fun readerPageOffsetFraction(
    style: BackPreviewStyle,
    relativeDepth: Float,
    rtl: Boolean,
): Float {
    val direction = if (rtl) -1f else 1f
    val fraction = when {
        style == BackPreviewStyle.OFF -> 0f
        relativeDepth <= 0f -> (-relativeDepth).coerceAtMost(1f)
        style == BackPreviewStyle.AOSP -> -0.30f * relativeDepth.coerceAtMost(1f)
        else -> -0.25f * relativeDepth.coerceAtMost(1f)
    }
    return direction * fraction
}

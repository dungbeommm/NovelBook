package com.novel.book.app.presentation.motion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import kotlin.math.abs

/**
 * Scale ở draw phase: giữ chuyển động mượt ở 120 Hz nhưng không tạo RenderNode/graphicsLayer
 * thường trực và không remeasure/recompose theo từng frame.
 */
fun Modifier.renderScale(
    pivotFractionX: Float = 0.5f,
    pivotFractionY: Float = 0.5f,
    scaleProvider: () -> Float,
): Modifier = drawWithContent {
    val value = scaleProvider()
    if (abs(value - 1f) < 0.0001f) {
        drawContent()
    } else {
        scale(
            scaleX = value,
            scaleY = value,
            pivot = Offset(size.width * pivotFractionX, size.height * pivotFractionY),
        ) {
            this@drawWithContent.drawContent()
        }
    }
}

/** Tactile style-aware press feedback used by buttons, pills, and cards. */
@Composable
fun Modifier.pressScale(interactionSource: MutableInteractionSource, down: Float = 0.965f): Modifier {
    val config = LocalUiStyleConfig.current
    val pressed = interactionSource.collectIsPressedAsState()
    val animatedScale = animateFloatAsState(
        targetValue = if (pressed.value) down else 1f,
        animationSpec = Motion.pressSpring(config.style, config.smoothAnimations),
        label = "pressScale",
    )
    return renderScale { animatedScale.value }
}

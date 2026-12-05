package com.novel.book.app.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import com.novel.book.app.model.UiStyle
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.renderScale
import com.novel.book.app.presentation.theme.LocalUiStyleConfig

/**
 * Vùng bấm không vẽ lớp indication hình chữ nhật mặc định.
 * Dùng lò xo nhấn thích ứng phong cách (Mornye Apple HIG / M3 Expressive) ở draw phase
 * để mọi thẻ/nút có cảm giác phản hồi mượt mà không remeasure danh sách.
 */
fun Modifier.noGrayClick(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val config = LocalUiStyleConfig.current
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState()
    val pressedScale = if (config.style == UiStyle.MORNYE) 0.976f else 0.968f
    val animatedScale = animateFloatAsState(
        targetValue = if (enabled && pressed.value) pressedScale else 1f,
        animationSpec = Motion.pressSpring(config.style, config.smoothAnimations),
        label = "surfacePress",
    )
    renderScale { animatedScale.value }.clickable(
        enabled = enabled,
        interactionSource = interaction,
        indication = null,
        onClick = onClick,
    )
}

/**
 * Long-press variant for library cards with unified style-aware press spring.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.noGrayCombinedClick(
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier = composed {
    val config = LocalUiStyleConfig.current
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState()
    val pressedScale = if (config.style == UiStyle.MORNYE) 0.968f else 0.958f
    val animatedScale = animateFloatAsState(
        targetValue = if (enabled && pressed.value) pressedScale else 1f,
        animationSpec = Motion.pressSpring(config.style, config.smoothAnimations),
        label = "surfaceCombinedPress",
    )
    renderScale { animatedScale.value }.combinedClickable(
        enabled = enabled,
        interactionSource = interaction,
        indication = null,
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

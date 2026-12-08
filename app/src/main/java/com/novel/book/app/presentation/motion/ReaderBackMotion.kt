package com.novel.book.app.presentation.motion

import androidx.compose.ui.graphics.GraphicsLayerScope

internal fun GraphicsLayerScope.applyMiuixBackSlide(
    relativeDepth: Float,
    rtl: Boolean,
) {
    val direction = if (rtl) -1f else 1f
    val slide = if (relativeDepth <= 0f) -relativeDepth else -relativeDepth * 0.25f
    translationX = direction * size.width * slide
}

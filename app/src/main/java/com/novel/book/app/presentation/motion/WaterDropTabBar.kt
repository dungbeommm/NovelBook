package com.novel.book.app.presentation.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import kotlin.math.abs

/**
 * 120 Hz fluid Liquid Glass / water-drop tab indicator. Position and liquid stretch
 * are computed strictly in the render layer (`graphicsLayer`) so tab transitions never
 * remeasure or recompose the navigation bar.
 */
@Composable
fun WaterDropTabBar(
    itemCount: Int,
    selectedIndex: Int,
    positionProvider: (() -> Float)? = null,
    blobColor: Color,
    modifier: Modifier = Modifier,
    blobWidth: Dp = 64.dp,
    blobHeight: Dp = 34.dp,
    blobTopOffset: Dp = 2.dp,
    blobShape: Shape = RoundedCornerShape(50),
    blobBorderColor: Color? = null,
    smoothAnimations: Boolean = LocalUiStyleConfig.current.smoothAnimations,
    content: @Composable RowScope.() -> Unit,
) {
    val styleConfig = LocalUiStyleConfig.current
    var width by remember { mutableIntStateOf(0) }
    var initialized by remember { mutableStateOf(false) }
    val indicatorX = remember { Animatable(0f) }
    val density = LocalDensity.current
    val blobWidthPx = with(density) { blobWidth.toPx() }
    val targetX = if (selectedIndex in 0 until itemCount && width > 0) {
        width * (selectedIndex + 0.5f) / itemCount - blobWidthPx / 2f
    } else {
        null
    }

    LaunchedEffect(targetX, positionProvider, smoothAnimations, styleConfig.style) {
        if (positionProvider != null) return@LaunchedEffect
        targetX ?: return@LaunchedEffect
        if (!initialized || !smoothAnimations) {
            indicatorX.snapTo(targetX)
            initialized = true
        } else {
            indicatorX.animateTo(targetX, Motion.tabIndicatorSpring(styleConfig.style, true))
        }
    }

    Box(modifier.onSizeChanged { width = it.width }) {
        if (targetX != null || positionProvider != null) {
            val borderMod = if (blobBorderColor != null) {
                Modifier.border(1.dp, blobBorderColor, blobShape)
            } else {
                Modifier
            }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(0, with(density) { blobTopOffset.roundToPx() }) }
                    .size(blobWidth, blobHeight)
                    .graphicsLayer {
                        val continuous = positionProvider?.invoke()
                        if (continuous != null && continuous.isFinite() && itemCount > 0 && width > 0) {
                            val clamped = continuous.coerceIn(0f, (itemCount - 1).toFloat())
                            translationX = width * (clamped + 0.5f) / itemCount - blobWidthPx / 2f
                            if (smoothAnimations) {
                                // Fluid liquid stretch peaking smoothly at the midpoint between tabs.
                                val frac = clamped - kotlin.math.floor(clamped)
                                val midDist = (1f - abs(frac - 0.5f) * 2f).coerceIn(0f, 1f)
                                val stretchX = if (styleConfig.isMornye) 0.26f else 0.22f
                                val squeezeY = if (styleConfig.isMornye) 0.08f else 0.06f
                                scaleX = 1f + stretchX * midDist
                                scaleY = 1f - squeezeY * midDist
                            }
                            alpha = if (selectedIndex < 0) 0f else 1f
                        } else {
                            translationX = indicatorX.value
                            alpha = if (selectedIndex < 0) 0f else 1f
                        }
                    }
                    .background(blobColor, blobShape)
                    .then(borderMod),
            )
        }
        Row(Modifier.fillMaxWidth(), content = content)
    }
}

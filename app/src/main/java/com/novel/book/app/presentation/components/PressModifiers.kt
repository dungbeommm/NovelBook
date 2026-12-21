package com.novel.book.app.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import com.novel.book.app.presentation.motion.Motion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import top.yukonga.miuix.kmp.glass.glassPress

/**
 * Pure `Modifier.Node` tactile press-scale element:
 *  - ZERO `composed {}` sub-compositions
 *  - ZERO `LaunchedEffect` / `MutableInteractionSource` allocated per list row during scrolling
 *  - Allocates an animation coroutine ONLY for the single item the user actually presses.
 */
private data class TactilePressScaleElement(
    val enabled: Boolean,
    val downScale: Float,
) : ModifierNodeElement<TactilePressScaleNode>() {
    override fun create(): TactilePressScaleNode = TactilePressScaleNode(enabled, downScale)

    override fun update(node: TactilePressScaleNode) {
        node.enabled = enabled
        node.downScale = downScale
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "tactilePressScale"
        properties["enabled"] = enabled
        properties["downScale"] = downScale
    }
}

private class TactilePressScaleNode(
    var enabled: Boolean,
    var downScale: Float,
) : Modifier.Node(), PointerInputModifierNode, DrawModifierNode {
    private var currentScale = 1f
    private var anim: Animatable<Float, *>? = null
    private var animJob: Job? = null

    private fun animateTo(target: Float) {
        if (!isAttached) return
        val a = anim ?: Animatable(currentScale).also { anim = it }
        animJob?.cancel()
        animJob = coroutineScope.launch {
            a.animateTo(target, Motion.PressSpring) {
                currentScale = value
                invalidateDraw()
            }
        }
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (!enabled || pass != PointerEventPass.Initial) return
        when (pointerEvent.type) {
            PointerEventType.Press -> animateTo(downScale)
            PointerEventType.Release, PointerEventType.Exit -> {
                if (currentScale != 1f || animJob?.isActive == true) {
                    animateTo(1f)
                }
            }
        }
    }

    override fun onCancelPointerInput() {
        if (currentScale != 1f || animJob?.isActive == true) {
            animateTo(1f)
        }
    }

    override fun onDetach() {
        animJob?.cancel()
        animJob = null
        currentScale = 1f
    }

    override fun ContentDrawScope.draw() {
        val s = currentScale
        if (abs(s - 1f) < 0.0005f) {
            drawContent()
        } else {
            scale(scaleX = s, scaleY = s, pivot = Offset(size.width * 0.5f, size.height * 0.5f)) {
                this@draw.drawContent()
            }
        }
    }
}

/**
 * Vùng bấm siêu nhẹ không vẽ nền xám mặc định và dùng `Modifier.Node` thuần
 * (0 coroutine, 0 Animatable khi cuộn danh sách dài).
 */
fun Modifier.noGrayClick(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = this
    .then(TactilePressScaleElement(enabled = enabled, downScale = 0.968f))
    .clickable(
        enabled = enabled,
        interactionSource = null,
        indication = null,
        onClick = onClick,
    )

/**
 * Long-press variant for library cards using zero-overhead `Modifier.Node` press spring.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.noGrayCombinedClick(
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier = this
    .then(TactilePressScaleElement(enabled = enabled, downScale = 0.958f))
    .combinedClickable(
        enabled = enabled,
        interactionSource = null,
        indication = null,
        onClick = onClick,
        onLongClick = onLongClick,
    )

@Composable
internal fun Modifier.readerPressClick(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return glassPress(source, enabled).clickable(
        interactionSource = source,
        enabled = enabled,
        onClickLabel = onClickLabel,
        onClick = onClick,
    )
}

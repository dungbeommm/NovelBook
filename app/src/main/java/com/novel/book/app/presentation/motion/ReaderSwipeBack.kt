package com.novel.book.app.presentation.motion

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
internal fun Modifier.readerSwipeBack(
    enabled: Boolean,
    onBack: () -> Unit,
    onProgress: (Float) -> Unit = {},
    onCancel: () -> Unit = {},
): Modifier {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    val back by rememberUpdatedState(onBack)
    val progress by rememberUpdatedState(onProgress)
    val cancel by rememberUpdatedState(onCancel)
    return pointerInput(enabled, direction) {
        if (!enabled) return@pointerInput
        val systemEdge = 22.dp.toPx()
        val minDistance = 48.dp.toPx()
        val flickVelocity = 550.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.position.x < systemEdge || down.position.x > size.width - systemEdge) {
                return@awaitEachGesture
            }
            val velocity = VelocityTracker()
            velocity.addPosition(down.uptimeMillis, down.position)
            var claimed = false
            var committed = false
            try {
                while (true) {
                    // Let a nested horizontal scroller claim its gesture before the page does.
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.singleOrNull() ?: break
                    if (change.id != down.id) break
                    val delta = change.position - down.position
                    val distance = delta.x * direction
                    velocity.addPosition(change.uptimeMillis, change.position)
                    if (!change.pressed) {
                        if (claimed && (distance >= minDistance ||
                                (distance >= minDistance / 2 && velocity.calculateVelocity().x * direction >= flickVelocity))
                        ) {
                            committed = true
                            back()
                        }
                        break
                    }
                    if (change.isConsumed) break
                    if (!claimed) {
                        val slop = viewConfiguration.touchSlop
                        if (abs(delta.y) > slop && abs(delta.y) > abs(delta.x)) break
                        if (distance < -slop) break
                        if (distance < slop || distance <= abs(delta.y)) continue
                        claimed = true
                    }
                    progress((distance / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                    change.consume()
                }
            } finally {
                if (claimed && !committed) cancel()
            }
        }
    }
}

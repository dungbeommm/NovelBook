package com.novel.book.app.presentation.motion

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
internal fun Modifier.horizontalPageSwipe(
    enabled: Boolean,
    lockCrossAxis: Boolean = true,
    canStart: (Float) -> Boolean = { true },
    onDrag: (Float) -> Unit,
    onFinish: (distance: Float, velocity: Float) -> Unit,
): Modifier {
    val allowStart by rememberUpdatedState(canStart)
    val drag by rememberUpdatedState(onDrag)
    val finish by rememberUpdatedState(onFinish)
    return pointerInput(enabled, lockCrossAxis) {
        if (!enabled) return@pointerInput
        val edge = 22.dp.toPx()
        awaitEachGesture {
            // System back owns the edges. Descendant lists and carousels receive Main first.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
            if (down.position.x < edge || down.position.x > size.width - edge) {
                return@awaitEachGesture
            }
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            var distance = 0f
            var claimed = false
            var completed = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.singleOrNull()
                    if (change == null || change.id != down.id || change.isConsumed) break
                    tracker.addPosition(change.uptimeMillis, change.position)
                    if (!change.pressed) {
                        completed = true
                        break
                    }
                    val total = change.position - down.position
                    val dx = change.position.x - change.previousPosition.x
                    if (!claimed) {
                        val slop = viewConfiguration.touchSlop
                        if (abs(total.y) >= slop && (lockCrossAxis || abs(total.y) >= abs(total.x))) break
                        val axisRatio = if (lockCrossAxis) 1.35f else 1f
                        if (abs(total.x) < slop || abs(total.x) < abs(total.y) * axisRatio) continue
                        if (!allowStart(total.x)) break
                        claimed = true
                        distance = total.x
                        drag(total.x)
                    } else {
                        distance += dx
                        drag(dx)
                    }
                    change.consume()
                }
            } finally {
                if (claimed) {
                    finish(if (completed) distance else 0f, if (completed) tracker.calculateVelocity().x else 0f)
                }
            }
        }
    }
}

@Composable
internal fun Modifier.readerSwipeBack(enabled: Boolean, onBack: () -> Unit): Modifier {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val distanceThreshold = with(LocalDensity.current) { 72.dp.toPx() }
    return horizontalPageSwipe(
        enabled = enabled,
        canStart = { it * direction > 0f },
        onDrag = {},
        onFinish = { distance, _ -> if (distance * direction >= distanceThreshold) onBack() },
    )
}

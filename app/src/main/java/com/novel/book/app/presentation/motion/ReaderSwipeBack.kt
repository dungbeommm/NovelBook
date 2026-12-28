package com.novel.book.app.presentation.motion

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
internal fun Modifier.readerSwipeBack(
    enabled: Boolean,
    onBack: () -> Unit,
    onStart: (Offset) -> Unit = {},
    onProgress: (Float, Offset) -> Unit = { _, _ -> },
    onCancel: () -> Unit = {},
): Modifier {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    val start by rememberUpdatedState(onStart)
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
                    // Give descendants priority until navigation has claimed the pointer.
                    val event = awaitPointerEvent(if (claimed) PointerEventPass.Initial else PointerEventPass.Final)
                    val change = event.changes.singleOrNull() ?: break
                    if (change.id != down.id) break
                    if (!claimed && change.pressed && change.positionChangeIgnoreConsumed() == Offset.Zero) continue
                    if (change.isConsumed) break
                    val delta = change.position - down.position
                    val distance = delta.x * direction
                    velocity.addPosition(change.uptimeMillis, change.position)
                    if (!change.pressed) {
                        if (claimed && (distance >= minDistance ||
                                (distance >= minDistance / 2 && velocity.calculateVelocity().x * direction >= flickVelocity))
                        ) {
                            change.consume()
                            progress((distance / size.width.coerceAtLeast(1)).coerceIn(0f, 1f), change.position)
                            committed = true
                            back()
                        }
                        break
                    }
                    if (!claimed) {
                        val slop = viewConfiguration.touchSlop
                        if (abs(delta.y) > slop && abs(delta.y) > abs(delta.x)) break
                        if (distance < -slop) break
                        if (distance < slop || distance <= abs(delta.y)) continue
                        claimed = true
                        start(down.position)
                    }
                    progress((distance / size.width.coerceAtLeast(1)).coerceIn(0f, 1f), change.position)
                    change.consume()
                }
            } finally {
                if (claimed && !committed) cancel()
            }
        }
    }
}

/**
 * Resolves an adjacent page from the tab selected at pointer-down. A boundary
 * is deliberately not a gesture target: the existing back handler (or the
 * system edge handler) remains free to own the whole gesture.
 */
internal fun adjacentReaderTab(index: Int, count: Int, towardPrevious: Boolean): Int? =
    if (index !in 0 until count) null
    else (index + if (towardPrevious) -1 else 1).takeIf { it in 0 until count }

/**
 * Use the same horizontal slop, edge reservation and release thresholds as
 * readerSwipeBack. The content's descendants get Main-pass priority (sliders,
 * horizontal lists and covers); only an eligible adjacent tab claims the
 * gesture before an ancestor back handler. Selection occurs once on release.
 */
@Composable
internal fun Modifier.readerTabSwipe(
    selectedIndex: Int,
    tabCount: Int,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit,
): Modifier {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    val index by rememberUpdatedState(selectedIndex)
    val count by rememberUpdatedState(tabCount)
    val select by rememberUpdatedState(onSelect)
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
            val initialIndex = index
            val initialCount = count
            if (initialCount < 2 || initialIndex !in 0 until initialCount) return@awaitEachGesture
            val velocity = VelocityTracker()
            velocity.addPosition(down.uptimeMillis, down.position)
            var target: Int? = null
            var swipeSign = 0f
            while (true) {
                val event = awaitPointerEvent(if (target != null) PointerEventPass.Initial else PointerEventPass.Main)
                val change = event.changes.singleOrNull() ?: break
                if (change.id != down.id || change.isConsumed || index != initialIndex || count != initialCount) break
                if (target == null && change.pressed && change.positionChangeIgnoreConsumed() == Offset.Zero) continue
                val delta = change.position - down.position
                val logicalX = delta.x * direction
                velocity.addPosition(change.uptimeMillis, change.position)
                if (!change.pressed) {
                    val destination = target ?: break
                    val distance = logicalX * swipeSign
                    if (distance >= minDistance ||
                        (distance >= minDistance / 2 && velocity.calculateVelocity().x * direction * swipeSign >= flickVelocity)
                    ) {
                        change.consume()
                        select(destination)
                    }
                    break
                }
                if (target == null) {
                    val slop = viewConfiguration.touchSlop
                    if (abs(delta.y) > slop && abs(delta.y) > abs(delta.x)) break
                    if (abs(logicalX) < slop || abs(logicalX) <= abs(delta.y)) continue
                    // Capture the direction and page only once. At the first
                    // tab, a back-direction drag never consumes a pointer.
                    swipeSign = if (logicalX > 0f) 1f else -1f
                    target = adjacentReaderTab(initialIndex, initialCount, towardPrevious = swipeSign > 0f) ?: break
                }
                change.consume()
            }
        }
    }
}

/*
 * MiniGestures.kt -- bộ cử chỉ 4 hướng có khoá trục cho mini-player (ArchiveTune physics):
 *   - Vuốt LÊN   -> kéo tấm player mở lên 1:1 theo ngón tay + bảo toàn vận tốc khi thả.
 *   - Vuốt XUỐNG -> cất thẻ mini đi, âm thanh vẫn chạy bình thường.
 *   - Vuốt PHẢI  -> lùi một chương (tường cứng nếu không có chương trước).
 *   - Vuốt TRÁI  -> sang chương tiếp theo (tường cứng nếu không có chương sau).
 */
package com.novel.book.app.presentation.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

private val SWIPE_DP = 72.dp
private const val FLICK_X = 900f
private val MIN_DIST_DP = 18.dp
private val DISMISS_DP = 64.dp
private const val FLICK_Y = 1150f
private val LOCK_DP = 6.dp

/** Độ lệch hiện tại của thẻ mini (px), dùng chung cho gesture và phần vẽ. */
class MiniGestureState internal constructor(
    val offsetX: Animatable<Float, AnimationVector1D>,
    val offsetY: Animatable<Float, AnimationVector1D>,
) {
    internal var smoothAnimations: Boolean = true

    suspend fun settleX() {
        if (!smoothAnimations) offsetX.snapTo(0f)
        else offsetX.animateTo(0f, Motion.GestureSettle)
    }

    suspend fun settleY() {
        if (!smoothAnimations) offsetY.snapTo(0f)
        else offsetY.animateTo(0f, Motion.SwipeSettle)
    }

    suspend fun resetNow() {
        offsetX.snapTo(0f)
        offsetY.snapTo(0f)
    }
}

@Composable
fun rememberMiniGestureState(): MiniGestureState {
    val state = remember { MiniGestureState(Animatable(0f), Animatable(0f)) }
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    SideEffect { state.smoothAnimations = smooth }
    return state
}

/**
 * Gắn bộ cử chỉ 4 hướng lên thẻ mini-player, kết nối trực tiếp vào [PlayerMorphState]
 * để vuốt lên kéo tấm player mở theo tay 1:1 và bảo toàn vận tốc khi thả.
 */
@Composable
fun Modifier.miniPlayerGestures(
    morph: PlayerMorphState,
    gesture: MiniGestureState,
    hasPrevChapter: Boolean,
    hasNextChapter: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val canPrev by rememberUpdatedState(hasPrevChapter)
    val canNext by rememberUpdatedState(hasNextChapter)
    val expand by rememberUpdatedState(onExpand)
    val dismiss by rememberUpdatedState(onDismiss)
    val prevChapter by rememberUpdatedState(onPrevChapter)
    val nextChapter by rememberUpdatedState(onNextChapter)

    return this.pointerInput(morph, gesture) {
        val tracker = VelocityTracker()
        var axis = 0
        var dxAcc = 0f
        var dyAcc = 0f
        var tickedY = false
        var totX = 0f
        var totY = 0f
        var rawX = 0f
        var rawY = 0f
        var lockSlop = 0f
        var swipeX = 0f
        var minDist = 0f
        var dismissY = 0f
        var hostH = 2000f

        detectDragGestures(
            onDragStart = {
                tracker.resetTracking()
                axis = 0
                dxAcc = 0f
                dyAcc = 0f
                totX = 0f
                totY = 0f
                rawX = 0f
                rawY = 0f
                tickedY = false
                lockSlop = LOCK_DP.toPx()
                swipeX = SWIPE_DP.toPx()
                minDist = MIN_DIST_DP.toPx()
                dismissY = DISMISS_DP.toPx()
                hostH = morph.hostHeightPx
            },
            onDragCancel = {
                axis = 0
                morph.dragging = false
                scope.launch { gesture.settleX() }
                scope.launch { gesture.settleY() }
                scope.launch { morph.settle(0f) }
            },
            onDragEnd = {
                val v = tracker.calculateVelocity()
                val lockedAxis = axis
                axis = 0
                morph.dragging = false

                if (lockedAxis == 1) {
                    val far = abs(dxAcc) >= swipeX
                    val flick = abs(dxAcc) >= minDist && abs(v.x) >= FLICK_X
                    val dir = if (!far && !flick) 0 else if (dxAcc > 0f) 1 else -1
                    val allowed = (dir == 1 && canPrev) || (dir == -1 && canNext)
                    if (allowed) {
                        haptics.tick()
                        if (dir == 1) prevChapter() else nextChapter()
                    }
                    scope.launch { gesture.settleX() }
                } else if (lockedAxis == 2) {
                    val progressVelocity = (-v.y / hostH).coerceIn(-6f, 6f)
                    when {
                        morph.progress > 0.18f || v.y < -FLICK_Y -> {
                            haptics.tick()
                            expand()
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                morph.settle(1f, initialVelocity = progressVelocity)
                            }
                            scope.launch { gesture.settleY() }
                        }
                        dyAcc > dismissY || (dyAcc > minDist && v.y > FLICK_Y) -> {
                            haptics.tick()
                            dismiss()
                            scope.launch { gesture.resetNow() }
                            scope.launch { morph.snapTo(0f) }
                        }
                        else -> {
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                morph.settle(0f, initialVelocity = progressVelocity)
                            }
                            scope.launch { gesture.settleY() }
                        }
                    }
                }
            },
        ) { change, amount ->
            change.consume()
            rawX += amount.x
            rawY += amount.y
            tracker.addPosition(change.uptimeMillis, androidx.compose.ui.geometry.Offset(rawX, rawY))

            totX += amount.x
            totY += amount.y
            if (axis == 0 && (abs(totX) >= lockSlop || abs(totY) >= lockSlop)) {
                if (abs(totX) >= abs(totY)) {
                    axis = 1
                    val preX = totX - amount.x
                    val seedOk = if (preX > 0f) canPrev else canNext
                    if (seedOk) dxAcc = preX
                } else {
                    axis = 2
                    morph.dragging = true
                    dyAcc = totY - amount.y
                }
            }

            if (axis == 1) {
                val usable = if (amount.x > 0f) canPrev else canNext
                if (usable) {
                    dxAcc += amount.x
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        gesture.offsetX.snapTo(dxAcc)
                    }
                }
            } else if (axis == 2) {
                dyAcc += amount.y
                if (!tickedY && morph.progress <= 0.001f && dyAcc >= dismissY) {
                    haptics.tick()
                    tickedY = true
                } else if (tickedY && dyAcc < dismissY * 0.8f) {
                    tickedY = false
                }
                val dy = amount.y
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    if (dy < 0f) {
                        if (gesture.offsetY.value > 0f) {
                            gesture.offsetY.snapTo((gesture.offsetY.value + dy).coerceAtLeast(0f))
                        } else {
                            morph.snapTo(morph.progress - dy / hostH)
                        }
                    } else {
                        if (morph.progress > 0.001f) {
                            morph.snapTo(morph.progress - dy / hostH)
                        } else {
                            gesture.offsetY.snapTo(gesture.offsetY.value + dy * 0.85f)
                        }
                    }
                }
            }
        }
    }
}

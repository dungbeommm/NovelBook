/*
 * PlayerMorph.kt -- tấm player trượt lên/xuống giữa mini-player và toàn màn hình.
 *
 * Nguyên lý thiết kế (Mornye 5.4 + Material 3 Expressive):
 *  - Đo nội dung ĐÚNG MỘT LẦN ở kích thước toàn màn hình, chỉ trượt bằng Modifier.offset {}.
 *  - CoroutineStart.UNDISPATCHED để kéo bám ngón tay 1:1 ngay trong cùng frame.
 *  - Bàn giao cuộn -> kéo (nested scroll) liền mạch từ danh sách karaoke xuống đóng player.
 *  - Bo góc trên mượt dần về 0dp ở 28% cuối hành trình, không giật tắt đột ngột.
 *  - Lò xo thích ứng theo phong cách đang chọn (Apple HIG spring ở Mornye / Expressive ở MD3).
 *  - Tôn trọng reduced-motion (`smoothAnimations = false`) bằng `snapTo`.
 */
package com.novel.book.app.presentation.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.UiStyle
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Ngưỡng thả tay: dưới mức này thì thu về mini, trên thì bung lại full. */
private const val COLLAPSE_BELOW = 0.58f

/** Vận tốc vuốt xuống (px/s) đủ mạnh để đóng ngay dù chưa qua ngưỡng. */
private const val FLING_DOWN = 1050f

/** Trạng thái dùng chung. Mini-player và player cùng đọc/ghi vào đây. */
class PlayerMorphState internal constructor(
    internal val anim: Animatable<Float, AnimationVector1D>,
) {
    /** Ô mini-player đang nằm ở đâu trên màn hình (toạ độ cửa sổ, px). */
    var miniBounds by mutableStateOf(Rect.Zero)

    /** Góc trên-trái của vùng chứa (toạ độ cửa sổ). */
    var hostOrigin by mutableStateOf(Offset.Zero)

    /** Kích thước vùng chứa (px). Dùng để quy đổi px -> tỉ lệ tiến trình. */
    var hostSize by mutableStateOf(IntSize.Zero)

    /** Đang có ngón tay điều khiển -> tạm khoá animation tự động. */
    var dragging by mutableStateOf(false)

    /** Bật/tắt chuyển động mượt theo cài đặt người dùng. */
    internal var smoothAnimations: Boolean = true

    /** Phong cách giao diện đang hoạt động để chọn lò xo tương ứng. */
    internal var uiStyle: UiStyle = UiStyle.MIUIX

    /** Gọi đúng một lần khi tấm vừa khớp trọn vào full màn hình (để rung nhẹ). */
    internal var onSnapFull: (() -> Unit)? = null

    /** 0 = đang là mini-player, 1 = đã bung full màn hình. */
    val progress: Float get() = anim.value

    /** Chiều cao vùng chứa, có chặn dưới để không bao giờ chia cho 0. */
    internal val hostHeightPx: Float
        get() = if (hostSize.height > 0) hostSize.height.toFloat() else 2000f

    suspend fun snapTo(value: Float) = anim.snapTo(value.coerceIn(0f, 1f))

    suspend fun settle(target: Float, initialVelocity: Float = 0f) {
        val clamped = target.coerceIn(0f, 1f)
        if (!smoothAnimations) {
            anim.snapTo(clamped)
            if (clamped >= 0.999f) onSnapFull?.invoke()
            return
        }
        anim.animateTo(
            targetValue = clamped,
            animationSpec = Motion.morphSpring(uiStyle),
            initialVelocity = initialVelocity.coerceIn(-6f, 6f),
        )
        if (clamped >= 0.999f) onSnapFull?.invoke()
    }
}

@Composable
fun rememberPlayerMorphState(open: Boolean): PlayerMorphState {
    val state = remember { PlayerMorphState(Animatable(if (open) 1f else 0f)) }
    val haptics = rememberHaptics()
    val styleConfig = LocalUiStyleConfig.current
    SideEffect {
        state.onSnapFull = { haptics.snap() }
        state.smoothAnimations = styleConfig.smoothAnimations
        state.uiStyle = styleConfig.style
    }
    LaunchedEffect(open) {
        val desired = if (open) 1f else 0f
        if (!state.dragging && kotlin.math.abs(state.anim.targetValue - desired) > 0.001f) {
            state.settle(desired)
        }
    }
    return state
}

/**
 * Tấm player. Đặt ở lớp trên cùng, phủ toàn màn hình. Khi [state] ở mức 0 thì tấm
 * nằm trọn bên dưới cạnh dưới màn hình và không vẽ gì cả.
 */
@Composable
fun PlayerMorphHost(
    state: PlayerMorphState,
    surfaceColor: Color,
    collapsedColor: Color = surfaceColor,
    collapsedCorner: Float = 34f,
    collapsedShadow: Float = 0f,
    onCollapse: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val collapseNow by rememberUpdatedState(onCollapse)

    val finish: (Float) -> Unit = { velocityDown ->
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val progressVelocity = (-velocityDown / state.hostHeightPx).coerceIn(-6f, 6f)
            if (velocityDown > FLING_DOWN ||
                (velocityDown > -FLING_DOWN && state.progress < COLLAPSE_BELOW)
            ) {
                collapseNow()
                state.settle(0f, progressVelocity)
            } else {
                state.settle(1f, progressVelocity)
            }
        }
    }
    val finishRef by rememberUpdatedState(finish)

    val handover = remember(state) {
        object : NestedScrollConnection {
            var atTop = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f) {
                    if (state.dragging && state.progress < 0.999f) {
                        val next = (state.progress - available.y / state.hostHeightPx).coerceIn(0f, 1f)
                        scope.launch(start = CoroutineStart.UNDISPATCHED) { state.snapTo(next) }
                        if (next >= 0.999f) {
                            atTop = false
                            state.dragging = false
                        }
                        return Offset(0f, available.y)
                    }
                    atTop = false
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!atTop) atTop = consumed.y >= -0.5f && available.y > 0f
                if (!atTop || available.y <= 0f) return Offset.Zero
                state.dragging = true
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    state.snapTo(state.progress - available.y / state.hostHeightPx)
                }
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!atTop) return Velocity.Zero
                atTop = false
                state.dragging = false
                finishRef(available.y)
                return available
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                atTop = false
                return Velocity.Zero
            }
        }
    }

    // Quantized rounded-top shape cache (17 steps) so smooth corner un-rounding near full-screen
    // produces zero frame-to-frame jitter while avoiding unbounded allocations.
    val cornerShapes = remember(collapsedCorner) {
        Array(17) { step ->
            val r = (collapsedCorner * (step / 16f)).dp
            RoundedCornerShape(topStart = r, topEnd = r, bottomStart = 0.dp, bottomEnd = 0.dp)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                state.hostOrigin = it.positionInWindow()
                state.hostSize = it.size
            },
    ) {
        val dragEnabled by remember {
            derivedStateOf { state.progress > 0.999f || state.dragging }
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = state.progress.coerceIn(0f, 1f)
                    translationY = (1f - p) * state.hostHeightPx
                    alpha = if (p <= 0.001f) 0f else 1f
                    val cornerFactor = 1f - rampF(p, 0.72f, 1f)
                    val step = (cornerFactor * 16f).roundToInt().coerceIn(0, 16)
                    val inFlight = p > 0.001f && step > 0
                    if (inFlight) {
                        shape = cornerShapes[step]
                        clip = true
                    } else {
                        clip = false
                    }
                    shadowElevation = if (inFlight && collapsedShadow > 0f) {
                        collapsedShadow.dp.toPx() * (1f - p)
                    } else {
                        0f
                    }
                    compositingStrategy = CompositingStrategy.Auto
                }
                .drawBehind {
                    val p = state.progress.coerceIn(0f, 1f)
                    if (p > 0.001f) {
                        drawRect(lerp(collapsedColor, surfaceColor, rampF(p, 0f, 0.28f)))
                    }
                }
                .nestedScroll(handover)
                .draggable(
                    state = rememberDraggableState { delta ->
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            state.snapTo(state.progress - delta / state.hostHeightPx)
                        }
                    },
                    orientation = Orientation.Vertical,
                    enabled = dragEnabled,
                    onDragStarted = { state.dragging = true },
                    onDragStopped = { velocity ->
                        state.dragging = false
                        finish(velocity)
                    },
                ),
        ) {
            Box(Modifier.fillMaxSize()) {
                content()
            }
        }
    }
}

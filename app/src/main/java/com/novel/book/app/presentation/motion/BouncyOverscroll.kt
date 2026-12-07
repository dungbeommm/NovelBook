/*
 * BouncyOverscroll.kt -- Hiệu ứng kéo tiêu đề nảy đàn hồi siêu nhẹ 120 Hz.
 *
 * Tối ưu hiệu năng tuyệt đối cho cuộn danh sách (LazyColumn / LazyVerticalGrid):
 *  - Trong lúc ngón tay kéo: cập nhật trực tiếp `mutableFloatStateOf` (0 coroutine/frame).
 *  - Chỉ tạo 1 coroutine lò xo duy nhất khi thả tay (`onPreFling` / `onPostFling`).
 *  - Không tạo `graphicsLayer` thường trực trên toàn màn hình khi đứng yên (`pullPx == 0f`):
 *    tránh invalidate `layerBackdrop` blur mỗi frame cuộn thường.
 */
package com.novel.book.app.presentation.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** Lò xo nảy đàn hồi đặc trưng cho tiêu đề khi thả tay sau khi kéo quá đầu trang. */
val BouncyTitleSpring: SpringSpec<Float> = spring(
    dampingRatio = 0.72f,
    stiffness = 460f,
)

@Stable
class BouncyOverscrollState internal constructor(
    internal val scope: CoroutineScope,
    internal val maxPullPx: Float,
    internal val enabled: () -> Boolean,
) {
    internal var rawPullPx: Float = 0f
    private var settleJob: Job? = null

    /** Độ lệch kéo hiện tại (px): > 0 khi kéo xuống đầu trang, < 0 khi kéo lên cuối trang. */
    var pullPx: Float by mutableFloatStateOf(0f)
        private set

    internal fun rubberBand(raw: Float): Float {
        if (raw == 0f || maxPullPx <= 0f) return 0f
        val a = abs(raw)
        return sign(raw) * maxPullPx * (1f - 1f / (1f + a / maxPullPx))
    }

    /** Cập nhật đồng bộ 0-coroutine khi đang kéo ngón tay. */
    internal fun updatePullSync(nextRaw: Float) {
        settleJob?.cancel()
        settleJob = null
        rawPullPx = nextRaw
        pullPx = rubberBand(nextRaw)
    }

    /** Chỉ khởi chạy 1 coroutine lò xo duy nhất khi người dùng thả tay. */
    internal fun release(velocityY: Float = 0f) {
        if (rawPullPx == 0f && abs(pullPx) < 0.5f) return
        val start = pullPx
        rawPullPx = 0f
        settleJob?.cancel()
        if (!enabled() || abs(start) < 0.5f) {
            pullPx = 0f
            return
        }
        settleJob = scope.launch {
            val anim = Animatable(start)
            try {
                anim.animateTo(
                    targetValue = 0f,
                    animationSpec = BouncyTitleSpring,
                    initialVelocity = (velocityY * 0.22f).coerceIn(-1600f, 1600f),
                ) {
                    pullPx = value
                }
            } finally {
                pullPx = 0f
            }
        }
    }
}

val LocalBouncyOverscrollState = staticCompositionLocalOf<BouncyOverscrollState?> { null }

@Composable
fun rememberBouncyOverscrollState(): BouncyOverscrollState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val maxPullPx = with(density) { 124.dp.toPx() }
    val enabledRef = remember(smooth) { { smooth } }
    return remember(scope, maxPullPx) {
        BouncyOverscrollState(
            scope = scope,
            maxPullPx = maxPullPx,
            enabled = enabledRef,
        )
    }
}

/**
 * Bọc danh sách cuộn để tạo hiệu ứng kéo nảy đàn hồi ở cả hai đầu với chi phí gần như 0
 * khi đang cuộn bình thường (`pullPx == 0f`).
 */
@Composable
fun BouncyOverscrollContainer(
    modifier: Modifier = Modifier,
    state: BouncyOverscrollState = rememberBouncyOverscrollState(),
    content: @Composable BoxScope.() -> Unit,
) {
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val connection = remember(state, smooth) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!smooth || source != NestedScrollSource.UserInput) return Offset.Zero
                val dy = available.y
                if (dy == 0f || state.rawPullPx == 0f) return Offset.Zero
                if (state.rawPullPx > 0f && dy < 0f) {
                    val consumedY = if (state.rawPullPx + dy < 0f) -state.rawPullPx else dy
                    state.updatePullSync((state.rawPullPx + dy).coerceAtLeast(0f))
                    return Offset(0f, consumedY)
                }
                if (state.rawPullPx < 0f && dy > 0f) {
                    val consumedY = if (state.rawPullPx + dy > 0f) -state.rawPullPx else dy
                    state.updatePullSync((state.rawPullPx + dy).coerceAtMost(0f))
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!smooth || source != NestedScrollSource.UserInput) return Offset.Zero
                val dy = available.y
                if (abs(dy) < 0.25f) return Offset.Zero
                state.updatePullSync(state.rawPullPx + dy)
                return Offset(0f, dy)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.rawPullPx != 0f || abs(state.pullPx) > 0.5f) {
                    state.release(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (state.rawPullPx != 0f || abs(state.pullPx) > 0.5f) {
                    state.release(available.y)
                }
                return Velocity.Zero
            }
        }
    }

    CompositionLocalProvider(LocalBouncyOverscrollState provides state) {
        Box(
            modifier = modifier
                .nestedScroll(connection)
                .drawWithContent {
                    val p = state.pullPx
                    if (abs(p) < 0.25f) {
                        drawContent()
                    } else {
                        translate(top = p * 0.44f) {
                            this@drawWithContent.drawContent()
                        }
                    }
                },
            content = content,
        )
    }
}

/**
 * Hiệu ứng kéo tiêu đề nảy ở draw phase (không tạo RenderNode/graphicsLayer khi đứng yên).
 */
@Composable
fun Modifier.bouncyTitleHeader(
    pivotX: Float = 0f,
    maxScaleBoost: Float = 0.12f,
): Modifier {
    val state = LocalBouncyOverscrollState.current ?: return this
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    if (!smooth) return this
    return this.drawWithContent {
        val pull = state.pullPx
        if (abs(pull) < 0.25f) {
            drawContent()
        } else {
            val normalized = (pull / state.maxPullPx).coerceIn(-0.25f, 1.25f)
            val s = if (normalized > 0f) {
                1f + maxScaleBoost * normalized
            } else {
                1f + (maxScaleBoost * 0.35f) * normalized
            }
            translate(top = pull * 0.18f) {
                scale(
                    scaleX = s,
                    scaleY = s,
                    pivot = Offset(size.width * pivotX, size.height * 0.5f),
                ) {
                    this@drawWithContent.drawContent()
                }
            }
        }
    }
}

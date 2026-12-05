/*
 * Motion.kt -- Hệ thống chuyển động hợp nhất chuẩn Mornye 5.4 & Material 3 Expressive.
 *
 * Hai bộ vật lý chuyển động theo phong cách đang chọn:
 *  1. Mornye (Apple HIG Liquid Glass):
 *     - Lò xo Apple-style sắc gọn, triệt tiêu dao động thừa (dampingRatio 0.86..0.92),
 *       điều hướng đẩy/trượt thẻ (push/pop parallax) và thanh kính lỏng lướt tức thì.
 *  2. Material 3 Expressive:
 *     - Spatial springs đàn hồi tự nhiên (dampingRatio 0.66..0.86) + Fade-Through chuẩn M3E.
 *  - Effects springs: tắt dao động hoàn toàn (DampingRatioNoBouncy = 1.0) cho alpha và màu sắc.
 *  - Reduced motion: mọi helper nhận `smooth` để chuyển sang `snap()` đồng bộ trên toàn app.
 */
package com.novel.book.app.presentation.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.novel.book.app.model.UiStyle

object Motion {
    // ---- Mornye 5.4 Apple-style Liquid Glass Springs ----

    /** Lò xo không gian chuẩn Apple HIG: mượt, dứt khoát, không overshoot thừa. */
    val MornyeSpatial: SpringSpec<Float> = spring(
        dampingRatio = 0.92f,
        stiffness = 420f,
    )

    val MornyeSpatialIntOffset: SpringSpec<IntOffset> = spring(
        dampingRatio = 0.92f,
        stiffness = 420f,
    )

    /** Lò xo thống nhất cho viên kính lỏng tab bar, switch/slider glass thumb. */
    val MornyeGlassSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 560f,
    )

    val MornyeGlassSpringDp: SpringSpec<Dp> = spring(
        dampingRatio = 0.86f,
        stiffness = 560f,
    )

    /** Phản hồi chạm sắc nét kiểu Apple HIG cho thẻ và nút. */
    val MornyePressSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.84f,
        stiffness = 880f,
    )

    // ---- M3 Expressive Spatial Springs (vị trí, kích thước, scale, morph) ----

    val SpatialFast: SpringSpec<Float> = spring(
        dampingRatio = 0.78f,
        stiffness = 1100f,
    )

    val SpatialDefault: SpringSpec<Float> = spring(
        dampingRatio = 0.82f,
        stiffness = 460f,
    )

    val SpatialSlow: SpringSpec<Float> = spring(
        dampingRatio = 0.85f,
        stiffness = 280f,
    )

    val SpatialFastDp: SpringSpec<Dp> = spring(
        dampingRatio = 0.78f,
        stiffness = 1100f,
    )

    val SpatialDefaultDp: SpringSpec<Dp> = spring(
        dampingRatio = 0.82f,
        stiffness = 460f,
    )

    val SpatialDefaultIntOffset: SpringSpec<IntOffset> = spring(
        dampingRatio = 0.86f,
        stiffness = 460f,
    )

    val SpatialDefaultIntSize: SpringSpec<IntSize> = spring(
        dampingRatio = 0.84f,
        stiffness = 440f,
    )

    val ListPlacementSpring: SpringSpec<IntOffset> = spring(
        dampingRatio = 0.84f,
        stiffness = 420f,
    )

    val ExpressiveBounce: SpringSpec<Float> = spring(
        dampingRatio = 0.66f,
        stiffness = 540f,
    )

    val ExpressiveBounceDp: SpringSpec<Dp> = spring(
        dampingRatio = 0.66f,
        stiffness = 540f,
    )

    // ---- M3 Expressive Effects Springs (alpha, màu sắc — không overshoot) ----

    val EffectsFast: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 2600f,
    )

    val EffectsDefault: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1300f,
    )

    val EffectsSlow: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 480f,
    )

    val EffectsColorFast: SpringSpec<Color> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1800f,
    )

    val EffectsColorDefault: SpringSpec<Color> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1050f,
    )

    val EffectsColorSlow: SpringSpec<Color> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 340f,
    )

    // ---- Semantic aliases dùng thống nhất toàn ứng dụng ----

    /** Tấm player lớn: mượt, có trọng lượng tự nhiên, bảo toàn vận tốc khi vuốt thả. */
    val MorphSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 340f,
    )

    val SwipeSettle: SpringSpec<Float> = spring(
        dampingRatio = 0.84f,
        stiffness = 360f,
    )

    /** Phản hồi nhấn mềm, đàn hồi nhẹ chuẩn M3 Expressive. */
    val Bouncy: SpringSpec<Float> = spring(
        dampingRatio = 0.68f,
        stiffness = 620f,
    )

    const val NavEnterMs = 260
    const val NavExitMs = 200
    const val NavFadeInMs = 160
    const val NavFadeOutMs = 120
    const val QuickFadeMs = 150
    const val StateChangeMs = 180
    const val ContentChangeMs = 220
    const val ColorChangeMs = 360
    const val WaveCycleMs = 2400

    // M3 Emphasized Decelerate / Accelerate curves
    val EnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val ExitEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    val TabIndicatorSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.80f,
        stiffness = 640f,
    )

    val TabIndicatorSpringDp: SpringSpec<Dp> = spring(
        dampingRatio = 0.80f,
        stiffness = 640f,
    )

    val TabIndicatorSpringSize: SpringSpec<IntSize> = SpatialDefaultIntSize

    /** Pager navigation phản hồi tức thì, mượt liền mạch, không có đuôi trễ. */
    val TabPageSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.88f,
        stiffness = 720f,
    )

    val TabIconSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.66f,
        stiffness = 560f,
    )

    val TabIconSpringDp: SpringSpec<Dp> = spring(
        dampingRatio = 0.66f,
        stiffness = 560f,
    )

    /** Phản hồi chạm thống nhất cho mọi thẻ, nút, hàng danh sách. */
    val PressSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.74f,
        stiffness = 820f,
    )

    val GestureSettle: SpringSpec<Float> = spring(
        dampingRatio = 0.84f,
        stiffness = 380f,
    )

    val SelectionSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.76f,
        stiffness = 480f,
    )

    // ---- Style-aware & Reduced-motion spec selectors ----

    fun morphSpring(style: UiStyle = UiStyle.MORNYE): AnimationSpec<Float> = when (style) {
        UiStyle.MORNYE -> MornyeSpatial
        UiStyle.MD3, UiStyle.MINIMALIST -> MorphSpring
    }

    fun tabIndicatorSpring(style: UiStyle = UiStyle.MORNYE, smooth: Boolean = true): FiniteAnimationSpec<Float> {
        if (!smooth) return snap()
        return when (style) {
            UiStyle.MORNYE -> MornyeGlassSpring
            UiStyle.MD3, UiStyle.MINIMALIST -> TabIndicatorSpring
        }
    }

    fun pressSpring(style: UiStyle = UiStyle.MORNYE, smooth: Boolean = true): FiniteAnimationSpec<Float> {
        if (!smooth) return snap()
        return when (style) {
            UiStyle.MORNYE -> MornyePressSpring
            UiStyle.MD3, UiStyle.MINIMALIST -> PressSpring
        }
    }

    fun controlThumbSpring(style: UiStyle = UiStyle.MORNYE, smooth: Boolean = true): FiniteAnimationSpec<Float> {
        if (!smooth) return snap()
        return when (style) {
            UiStyle.MORNYE -> MornyeGlassSpring
            UiStyle.MD3, UiStyle.MINIMALIST -> ExpressiveBounce
        }
    }

    fun controlThumbSpringDp(style: UiStyle = UiStyle.MORNYE, smooth: Boolean = true): FiniteAnimationSpec<Dp> {
        if (!smooth) return snap()
        return when (style) {
            UiStyle.MORNYE -> MornyeGlassSpringDp
            UiStyle.MD3, UiStyle.MINIMALIST -> ExpressiveBounceDp
        }
    }

    fun spatialFloat(smooth: Boolean): FiniteAnimationSpec<Float> =
        if (smooth) SpatialDefault else snap()

    fun spatialFastFloat(smooth: Boolean): FiniteAnimationSpec<Float> =
        if (smooth) SpatialFast else snap()

    fun spatialDp(smooth: Boolean): FiniteAnimationSpec<Dp> =
        if (smooth) SpatialDefaultDp else snap()

    fun spatialSize(smooth: Boolean): FiniteAnimationSpec<IntSize> =
        if (smooth) SpatialDefaultIntSize else snap()

    fun effectsFloat(smooth: Boolean): FiniteAnimationSpec<Float> =
        if (smooth) EffectsDefault else snap()

    fun effectsFastFloat(smooth: Boolean): FiniteAnimationSpec<Float> =
        if (smooth) EffectsFast else snap()

    fun effectsColor(smooth: Boolean): FiniteAnimationSpec<Color> =
        if (smooth) EffectsColorDefault else snap()

    fun effectsColorSlow(smooth: Boolean): FiniteAnimationSpec<Color> =
        if (smooth) EffectsColorSlow else snap()

    // ---- Unified Transitions cho mọi trang con, dock, sheet & overlay ----

    fun sharedAxisXEnter(forward: Boolean = true, smooth: Boolean = true): EnterTransition {
        if (!smooth) return fadeIn(snap())
        return slideInHorizontally(animationSpec = SpatialDefaultIntOffset) { width ->
            if (forward) (width * 0.22f).toInt() else -(width * 0.14f).toInt()
        } + fadeIn(animationSpec = EffectsDefault)
    }

    fun sharedAxisXExit(forward: Boolean = true, smooth: Boolean = true): ExitTransition {
        if (!smooth) return fadeOut(snap())
        return slideOutHorizontally(animationSpec = SpatialDefaultIntOffset) { width ->
            if (forward) -(width * 0.10f).toInt() else (width * 0.22f).toInt()
        } + fadeOut(animationSpec = EffectsFast)
    }

    /**
     * Parallax Shared-Axis X transform cho AnimatedContent (Material 3 Expressive).
     */
    fun sharedAxisXTransform(forward: Boolean = true, smooth: Boolean = true): ContentTransform {
        if (!smooth) return fadeIn(snap()) togetherWith fadeOut(snap())
        val enter = slideInHorizontally(animationSpec = SpatialDefaultIntOffset) { width ->
            if (forward) (width * 0.14f).toInt() else -(width * 0.08f).toInt()
        } + scaleIn(
            initialScale = 0.975f,
            animationSpec = SpatialDefault,
        ) + fadeIn(animationSpec = EffectsDefault)

        val exit = slideOutHorizontally(animationSpec = SpatialDefaultIntOffset) { width ->
            if (forward) -(width * 0.06f).toInt() else (width * 0.14f).toInt()
        } + scaleOut(
            targetScale = 0.98f,
            animationSpec = SpatialFast,
        ) + fadeOut(animationSpec = EffectsFast)

        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            targetContentZIndex = if (forward) 1f else 0f,
        )
    }

    /**
     * Style-aware page push/pop transform (Mornye 5.4):
     *  - `MORNYE`: Apple HIG parallax push/pop trên lò xo `MornyeSpatialIntOffset`, sắc nét không bật ngược.
     *  - `MD3` / `MINIMALIST`: M3 Expressive Shared-Axis X.
     */
    fun pageTransition(
        forward: Boolean = true,
        smooth: Boolean = true,
        style: UiStyle = UiStyle.MORNYE,
    ): ContentTransform {
        if (!smooth) return fadeIn(snap()) togetherWith fadeOut(snap())
        if (style != UiStyle.MORNYE) return sharedAxisXTransform(forward = forward, smooth = true)

        val enter = slideInHorizontally(animationSpec = MornyeSpatialIntOffset) { width ->
            if (forward) (width * 0.28f).toInt() else -(width * 0.14f).toInt()
        } + fadeIn(animationSpec = EffectsDefault)

        val exit = slideOutHorizontally(animationSpec = MornyeSpatialIntOffset) { width ->
            if (forward) -(width * 0.12f).toInt() else (width * 0.28f).toInt()
        } + fadeOut(animationSpec = EffectsFast)

        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            targetContentZIndex = if (forward) 1f else 0f,
        )
    }

    fun overlayScaleFadeEnter(smooth: Boolean = true): EnterTransition {
        if (!smooth) return fadeIn(snap())
        return scaleIn(initialScale = 0.94f, animationSpec = SpatialDefault) +
            fadeIn(animationSpec = EffectsDefault)
    }

    fun overlayScaleFadeExit(smooth: Boolean = true): ExitTransition {
        if (!smooth) return fadeOut(snap())
        return scaleOut(targetScale = 0.94f, animationSpec = SpatialFast) +
            fadeOut(animationSpec = EffectsFast)
    }

    fun expandFadeEnter(
        smooth: Boolean = true,
        expandFrom: Alignment.Vertical = Alignment.Top,
    ): EnterTransition {
        if (!smooth) return fadeIn(snap())
        return expandVertically(
            animationSpec = SpatialDefaultIntSize,
            expandFrom = expandFrom,
        ) + fadeIn(animationSpec = EffectsDefault)
    }

    fun shrinkFadeExit(
        smooth: Boolean = true,
        shrinkTowards: Alignment.Vertical = Alignment.Top,
    ): ExitTransition {
        if (!smooth) return fadeOut(snap())
        return shrinkVertically(
            animationSpec = SpatialDefaultIntSize,
            shrinkTowards = shrinkTowards,
        ) + fadeOut(animationSpec = EffectsFast)
    }

    fun dockSlideEnter(smooth: Boolean = true): EnterTransition {
        if (!smooth) return fadeIn(snap())
        return slideInVertically(animationSpec = SpatialDefaultIntOffset) { it } +
            expandVertically(animationSpec = SpatialDefaultIntSize, expandFrom = Alignment.Bottom) +
            fadeIn(animationSpec = EffectsDefault)
    }

    fun dockSlideExit(smooth: Boolean = true): ExitTransition {
        if (!smooth) return fadeOut(snap())
        return slideOutVertically(animationSpec = SpatialDefaultIntOffset) { it } +
            shrinkVertically(animationSpec = SpatialDefaultIntSize, shrinkTowards = Alignment.Bottom) +
            fadeOut(animationSpec = EffectsFast)
    }

    /**
     * Mornye 5.4 / Material 3 Expressive Fade-Through dùng thống nhất cho tab, bộ lọc,
     * chế độ Karaoke, Cài đặt và màn Chi tiết truyện.
     */
    fun pageFadeThroughEnter(
        smooth: Boolean = true,
        style: UiStyle = UiStyle.MD3,
    ): EnterTransition {
        if (!smooth) return fadeIn(snap())
        return if (style == UiStyle.MORNYE) {
            fadeIn(animationSpec = EffectsDefault) +
                scaleIn(initialScale = 0.986f, animationSpec = MornyeSpatial)
        } else {
            fadeIn(animationSpec = EffectsDefault) +
                scaleIn(initialScale = 0.962f, animationSpec = SpatialDefault)
        }
    }

    fun pageFadeThroughExit(
        smooth: Boolean = true,
        style: UiStyle = UiStyle.MD3,
    ): ExitTransition {
        if (!smooth) return fadeOut(snap())
        return if (style == UiStyle.MORNYE) {
            fadeOut(animationSpec = EffectsFast) +
                scaleOut(targetScale = 0.992f, animationSpec = MornyeSpatial)
        } else {
            fadeOut(animationSpec = EffectsFast) +
                scaleOut(targetScale = 0.985f, animationSpec = SpatialFast)
        }
    }

    fun tabFadeThroughTransform(
        smooth: Boolean = true,
        style: UiStyle = UiStyle.MD3,
    ): ContentTransform {
        if (!smooth) return fadeIn(snap()) togetherWith fadeOut(snap())
        return ContentTransform(
            targetContentEnter = pageFadeThroughEnter(smooth = true, style = style),
            initialContentExit = pageFadeThroughExit(smooth = true, style = style),
        )
    }

    /** Chuyển cảnh mở/đóng màn Chi tiết truyện theo phong cách đang chọn. */
    fun storyDetailEnter(smooth: Boolean = true, style: UiStyle = UiStyle.MORNYE): EnterTransition {
        if (!smooth) return fadeIn(snap())
        return if (style == UiStyle.MORNYE) {
            slideInHorizontally(animationSpec = MornyeSpatialIntOffset) { (it * 0.22f).toInt() } +
                scaleIn(initialScale = 0.98f, animationSpec = MornyeSpatial) +
                fadeIn(animationSpec = EffectsDefault)
        } else {
            pageFadeThroughEnter(smooth = true, style = style)
        }
    }

    fun storyDetailExit(smooth: Boolean = true, style: UiStyle = UiStyle.MORNYE): ExitTransition {
        if (!smooth) return fadeOut(snap())
        return if (style == UiStyle.MORNYE) {
            slideOutHorizontally(animationSpec = MornyeSpatialIntOffset) { (it * 0.22f).toInt() } +
                scaleOut(targetScale = 0.98f, animationSpec = MornyeSpatial) +
                fadeOut(animationSpec = EffectsFast)
        } else {
            pageFadeThroughExit(smooth = true, style = style)
        }
    }

    /** Chuyển đổi biểu tượng Play/Pause đồng nhất giữa MiniPlayer, PlayerScreen và KaraokeView. */
    fun playPauseIconTransition(smooth: Boolean = true): ContentTransform {
        if (!smooth) return fadeIn(snap()) togetherWith fadeOut(snap())
        return (scaleIn(initialScale = 0.76f, animationSpec = ExpressiveBounce) +
            fadeIn(animationSpec = EffectsFast)) togetherWith
            (scaleOut(targetScale = 0.76f, animationSpec = SpatialFast) +
                fadeOut(animationSpec = EffectsFast))
    }
}

fun lerpF(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

fun rampF(value: Float, from: Float, to: Float): Float =
    if (to <= from) 0f else ((value - from) / (to - from)).coerceIn(0f, 1f)

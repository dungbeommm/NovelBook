/*
 * Motion.kt -- Hệ thống chuyển động gọn nhẹ chuẩn Material 3 Expressive & Miuix.
 */
package com.novel.book.app.presentation.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntSize

object Motion {

    val SpatialFast: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 780f,
    )

    val SpatialDefaultIntSize: SpringSpec<IntSize> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 560f,
    )

    val ExpressiveBounce: SpringSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 620f,
    )

    val EffectsFast: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1400f,
    )

    val EffectsDefault: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 900f,
    )

    val EnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

    /** Phản hồi chạm êm tay, đàn hồi vừa phải không rung (0.78 / 700). */
    val PressSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.78f,
        stiffness = 700f,
    )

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

    /** Chuyển đổi biểu tượng Play/Pause đồng nhất giữa MiniPlayer, PlayerScreen và KaraokeView. */
    fun playPauseIconTransition(smooth: Boolean = true): ContentTransform {
        if (!smooth) return fadeIn(snap()) togetherWith fadeOut(snap())
        return (scaleIn(initialScale = 0.76f, animationSpec = ExpressiveBounce) +
            fadeIn(animationSpec = EffectsFast)) togetherWith
            (scaleOut(targetScale = 0.76f, animationSpec = SpatialFast) +
                fadeOut(animationSpec = EffectsFast))
    }
}

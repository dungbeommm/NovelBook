package com.novel.book.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.UiStyle

/**
 * Playful shape language for the app's Material theme: rounder and roomier
 * than stock Material 3 defaults so every default-shaped surface (buttons,
 * dialogs, chips, cards) already reads friendlier without a per-component
 * override.
 */
val PlayfulShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val LiquidGlassShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val ClayShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

private val FlatShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

private val AquamorphicShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

private val MinimalistShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** Returns the Material [Shapes] scale aligned with [style]. */
fun shapesForStyle(style: UiStyle): Shapes = when (style) {
    UiStyle.MD3 -> PlayfulShapes
    UiStyle.AQUAMORPHIC -> AquamorphicShapes
    UiStyle.MINIMALIST -> MinimalistShapes
}

/** Maps a requested card corner radius onto [style]'s geometry language. */
fun cardCornerForStyle(style: UiStyle, defaultCorner: Dp = 20.dp): Dp = when (style) {
    UiStyle.MINIMALIST -> minOf(defaultCorner, 18.dp)
    UiStyle.MD3, UiStyle.AQUAMORPHIC -> defaultCorner
}

/** Maps a requested pill/chip/button corner radius onto [style]'s geometry language. */
fun controlCornerForStyle(style: UiStyle, defaultCorner: Dp = 50.dp): Dp = when (style) {
    UiStyle.MD3, UiStyle.AQUAMORPHIC, UiStyle.MINIMALIST -> defaultCorner
}

/**
 * Signature asymmetric "tucked corner" shape used for hero cover art and the
 * player's primary action — one corner stays tight while the rest stay
 * roomy, giving the app a distinct, hand-drawn silhouette instead of a
 * uniform rounded rectangle.
 */
fun tuckedCornerShape(radius: Dp, tuck: Dp = radius * 0.32f): Shape = RoundedCornerShape(
    topStart = radius,
    topEnd = radius,
    bottomEnd = tuck,
    bottomStart = radius,
)


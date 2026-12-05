package com.novel.book.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.model.UiStyle

/**
 * Material 3 Expressive shape scale: generous, friendly radii that stay
 * cohesive across cards, dialogs, chips, and bottom sheets.
 */
val PlayfulShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Mornye 5.4 / Apple HIG continuous-feel shape scale: sleek, disciplined radii
 * keeping content cards crisp while floating chrome uses full-pill geometry.
 */
private val MornyeShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
    UiStyle.MORNYE -> MornyeShapes
    UiStyle.MD3 -> PlayfulShapes
    UiStyle.MINIMALIST -> MinimalistShapes
}

/** Maps a requested card corner radius onto [style]'s geometry language. */
fun cardCornerForStyle(style: UiStyle, defaultCorner: Dp = 20.dp): Dp = when (style) {
    UiStyle.MORNYE -> minOf(defaultCorner, 22.dp)
    UiStyle.MINIMALIST -> minOf(defaultCorner, 18.dp)
    UiStyle.MD3 -> defaultCorner
}

/** Maps a requested pill/chip/button corner radius onto [style]'s geometry language. */
fun controlCornerForStyle(style: UiStyle, defaultCorner: Dp = 50.dp): Dp = when (style) {
    UiStyle.MORNYE, UiStyle.MD3, UiStyle.MINIMALIST -> defaultCorner
}

/**
 * Signature asymmetric "tucked corner" shape used for hero cover art and
 * expressive accents.
 */
fun tuckedCornerShape(radius: Dp, tuck: Dp = radius * 0.32f): Shape = RoundedCornerShape(
    topStart = radius,
    topEnd = radius,
    bottomEnd = tuck,
    bottomStart = radius,
)

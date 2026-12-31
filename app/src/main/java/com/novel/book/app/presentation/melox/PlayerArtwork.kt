// Adapted from Inefy-03/Melox, PlayerArtwork.kt @ 7bb07d1 (GPL-3.0). See third_party/melox.
package com.novel.book.app.presentation.melox
import android.graphics.Bitmap
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.*
import kotlin.math.*

internal data class ArtworkBlend(
    // Observe changing fade weights only inside artwork consumers, not the player host.
    val frames: () -> List<WeightedCrossfadeFrame<Bitmap>>,
    val currentBitmap: Bitmap?,
    val flipState: ArtworkFlipState<Bitmap>? = null,
    val isPlaceholder: Boolean = false,
)

internal fun ArtworkTransitionState<Bitmap>.toArtworkBlend(): ArtworkBlend = ArtworkBlend(
    frames = { frames },
    currentBitmap = currentValue,
    flipState = flipState,
    isPlaceholder = isPlaceholderArtwork,
)

// This stateless comparison must not occupy a Compose remembered-lambda slot.
private val sameArtworkBitmap: (Bitmap, Bitmap) -> Boolean = { first, second -> first === second }

@Composable
internal fun rememberArtworkBlend(
    targetBitmap: Bitmap?,
    animate: Boolean,
    durationMillis: Int = PLAYER_TRACK_ARTWORK_CROSSFADE_DURATION_MILLIS,
    contentKey: Any? = targetBitmap,
    sameContentDurationMillis: Int? = null,
    transitionDirection: Int = 1,
    flipAnimationEnabled: Boolean = false,
    targetReady: Boolean = true,
    easing: Easing = PLAYER_TRACK_ARTWORK_CROSSFADE_EASING,
): ArtworkBlend {
    val target = rememberReadyArtworkTarget(targetBitmap, contentKey, targetReady)
    if (flipAnimationEnabled) {
        val flip = rememberArtworkFlipState(
            target = target,
            requestedContentKey = contentKey,
            targetReady = targetReady,
            animate = animate,
            direction = transitionDirection,
            durationMillis = durationMillis,
        )
        val visible = flip.visibleValue
        return ArtworkBlend(
            frames = {
                if (flip.isRunning) emptyList()
                else listOfNotNull(visible?.let { WeightedCrossfadeFrame(it, 1f) })
            },
            currentBitmap = visible,
            flipState = flip.takeIf { it.isRunning },
        )
    }
    val fade = rememberArtworkCrossfadeState(
        target = target,
        animate = animate,
        durationMillis = durationMillis,
        sameContentDurationMillis = sameContentDurationMillis,
        easing = easing,
        sameValue = sameArtworkBitmap,
    )
    return ArtworkBlend(frames = { fade.frames }, currentBitmap = fade.currentValue)
}

internal fun portraitLyricsArtworkFrame(artwork: Rect, target: Rect, progress: Float): Rect {
    if (artwork.isEmpty || target.isEmpty || progress <= 0f) return artwork
    val scale = minOf(target.width / artwork.width, target.height / artwork.height, 1f)
    val halfWidth = artwork.width * scale / 2f
    val halfHeight = artwork.height * scale / 2f
    return sharedContainerRect(
        artwork,
        Rect(
            target.center.x - halfWidth,
            target.center.y - halfHeight,
            target.center.x + halfWidth,
            target.center.y + halfHeight,
        ),
        progress,
    )
}


internal fun sharedArtworkRect(
    source: Rect,
    target: Rect,
    progress: Float,
    trackContainerEdges: Boolean = false,
): Rect {
    val fraction = progress.coerceIn(0f, 1f)
    val centerX = lerp(source.center.x, target.center.x, easeOutCubic(fraction))
    val verticalFraction = lerp(
        easeInCubic(fraction),
        fraction,
        PLAYER_ARTWORK_VERTICAL_LINEAR_WEIGHT,
    )
    val centerY = lerp(source.center.y, target.center.y, verticalFraction)
    val sourceWidth = source.width.coerceAtLeast(1f)
    val targetWidth = target.width.coerceAtLeast(sourceWidth)
    val scale = lerp(1f, targetWidth / sourceWidth, fraction)
    val width = sourceWidth * scale
    val height = source.height.coerceAtLeast(1f) * scale
    if (trackContainerEdges) {
        // Container position plus interpolated insets reduces to edge interpolation
        // because both use the same sheet progress. Keep the existing size clock.
        val left = lerp(source.left, target.left, fraction)
        val top = lerp(source.top, target.top, fraction)
        return Rect(left, top, left + width, top + height)
    }
    return Rect(
        left = centerX - width / 2f,
        top = centerY - height / 2f,
        right = centerX + width / 2f,
        bottom = centerY + height / 2f,
    )
}


internal fun fittedArtworkRect(
    bounds: Rect,
    bitmapWidth: Int,
    bitmapHeight: Int,
): Rect {
    val width = bitmapWidth.coerceAtLeast(1).toFloat()
    val height = bitmapHeight.coerceAtLeast(1).toFloat()
    val scale = minOf(bounds.width / width, bounds.height / height)
    val fittedWidth = width * scale
    val fittedHeight = height * scale
    return Rect(
        left = bounds.center.x - fittedWidth / 2f,
        top = bounds.center.y - fittedHeight / 2f,
        right = bounds.center.x + fittedWidth / 2f,
        bottom = bounds.center.y + fittedHeight / 2f,
    )
}


internal fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)


internal fun easeInCubic(value: Float): Float {
    val clamped = value.coerceIn(0f, 1f)
    return clamped * clamped * clamped
}


internal fun easeOutCubic(value: Float): Float {
    val clamped = value.coerceIn(0f, 1f)
    val inverse = 1f - clamped
    return 1f - inverse * inverse * inverse
}

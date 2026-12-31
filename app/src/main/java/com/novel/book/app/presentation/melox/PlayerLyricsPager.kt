// Adapted from Inefy-03/Melox, PlayerLyricsPager.kt @ 7bb07d1 (GPL-3.0). See third_party/melox.
package com.novel.book.app.presentation.melox
import androidx.compose.animation.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp

internal const val PLAYER_TRACK_ARTWORK_CROSSFADE_DURATION_MILLIS = 400
internal val PLAYER_TRACK_ARTWORK_CROSSFADE_EASING = androidx.compose.animation.core.FastOutSlowInEasing
internal const val PLAYBACK_BACKGROUND_TRANSITION_DURATION_MILLIS = 400
internal const val PLAYER_ARTWORK_VERTICAL_LINEAR_WEIGHT = 0.4f

internal fun sharedContainerRect(
    source: Rect,
    target: Rect,
    progress: Float,
): Rect {
    val fraction = progress.coerceIn(0f, 1f)
    return Rect(
        left = lerp(source.left, target.left, fraction),
        top = lerp(source.top, target.top, fraction),
        right = lerp(source.right, target.right, fraction),
        bottom = lerp(source.bottom, target.bottom, fraction),
    )
}

internal fun Modifier.expandLeftForMarquee(extra: Dp): Modifier = layout { measurable, constraints ->
    val extraPx = extra.roundToPx()
    val expandedConstraints = constraints.copy(
        minWidth = constraints.minWidth + extraPx,
        maxWidth = constraints.maxWidth + extraPx,
    )
    val placeable = measurable.measure(expandedConstraints)
    layout(constraints.maxWidth, placeable.height) {
        placeable.placeRelative(-extraPx, 0)
    }
}

@Composable
internal fun rememberRetainedLyricDocument(lyrics: LyricsUiState): LyricsUiState.Available? {
    var retained by remember { mutableStateOf<LyricsUiState.Available?>(null) }
    val available = when (lyrics) {
        is LyricsUiState.Available -> lyrics
        LyricsUiState.Loading -> retained
        LyricsUiState.Unavailable -> null
    }
    SideEffect { retained = available }
    return available
}

/** Empty lyric documents use the same placeholder as an absent document. */
internal fun lyricPagePresentation(lyrics: LyricsUiState.Available?): LyricsUiState =
    lyrics?.takeIf { available ->
        available.document.lines.any { !it.isBackground && it.displayText.isNotBlank() }
    } ?: LyricsUiState.Unavailable

// Identity intentionally distinguishes a fresh entrance after a rapid reversal.
internal class LyricContentFrame(val lyrics: LyricsUiState, val annotationsVisible: Boolean)

@Composable
internal fun rememberLyricContentFrame(lyrics: LyricsUiState, annotationsVisible: Boolean): LyricContentFrame =
    remember(lyrics, annotationsVisible) { LyricContentFrame(lyrics, annotationsVisible) }

@Composable
internal fun LyricContentTransition(
    lyrics: LyricsUiState,
    modifier: Modifier = Modifier,
    annotationsVisible: Boolean = false,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable (LyricsUiState, Boolean, Boolean) -> Unit,
) {
    val target = rememberLyricContentFrame(lyrics, annotationsVisible)
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        contentAlignment = contentAlignment,
        transitionSpec = {
            val enter = lyricContentEnterSpec(fromEmpty = initialState.lyrics == LyricsUiState.Loading)
            ((fadeIn(enter) + scaleIn(enter, LYRIC_CONTENT_MIN_SCALE))
                togetherWith (fadeOut(lyricContentExitSpec()) +
                    scaleOut(lyricContentExitSpec(), LYRIC_CONTENT_MIN_SCALE))).using(null)
        },
        label = "lyricContent",
    ) { frame -> content(frame.lyrics, frame.annotationsVisible, frame === target) }
}

@Composable
internal fun rememberLyricFrameColor(
    liveColor: Color,
    immersiveColor: Color?,
    currentFrame: Boolean,
): Color {
    if (immersiveColor == null) return liveColor
    var retainedColor by remember { mutableStateOf(immersiveColor) }
    if (!currentFrame) return retainedColor
    SideEffect { retainedColor = immersiveColor }
    return immersiveColor
}

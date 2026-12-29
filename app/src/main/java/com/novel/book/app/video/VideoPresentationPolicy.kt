package com.novel.book.app.video

import com.novel.book.app.model.Tab
import kotlin.math.roundToInt

internal fun revealVideoMiniOnTabEntry(previous: Tab, current: Tab): Boolean =
    previous != Tab.VIDEO && current == Tab.VIDEO

internal fun validVideoAspect(ratio: Float): Float =
    if (ratio.isFinite() && ratio > 0f) ratio else 16f / 9f

/** Media FIT bounds; never stretch a portrait/landscape stream to the window. */
internal fun fittedVideoSize(width: Float, height: Float, ratio: Float): Pair<Float, Float> {
    if (width <= 0f || height <= 0f) return 0f to 0f
    val aspect = validVideoAspect(ratio)
    val fittedHeight = minOf(height, width / aspect)
    return (fittedHeight * aspect).coerceAtMost(width) to fittedHeight
}

/** Audio dock's distance/flick thresholds, in logical pixels supplied by the caller. */
internal enum class VideoMiniSwipe { NONE, OPEN, MINIMIZE }

internal fun videoMiniSwipe(
    distance: Float, velocity: Float, threshold: Float, flickDistance: Float, flickSpeed: Float, expanded: Boolean,
): VideoMiniSwipe = when {
    !expanded && (distance <= -threshold || (distance <= -flickDistance && velocity <= -flickSpeed)) -> VideoMiniSwipe.OPEN
    expanded && (distance >= threshold || (distance >= flickDistance && velocity >= flickSpeed)) -> VideoMiniSwipe.MINIMIZE
    else -> VideoMiniSwipe.NONE
}

internal fun videoHeaderEpisodeLabel(title: String, episode: String, index: Int): String =
    episode.takeIf { it.isNotBlank() && it != title }
        ?: "Tập ${(index + 1).coerceAtLeast(1)}"


/** Finger travel normalized to the measured dock-to-viewport distance. */
internal fun videoRevealFraction(distance: Float, travel: Float): Float =
    (distance / travel.coerceAtLeast(1f)).coerceIn(0f, 1f)

internal fun videoRevealVelocity(velocity: Float, travel: Float): Float =
    (velocity / travel.coerceAtLeast(1f)).coerceIn(-8f, 8f)

internal fun videoExpandedRevealFraction(progress: Float, minimizing: Boolean): Float =
    if (minimizing) 1f - progress.coerceIn(0f, 1f) else progress.coerceIn(0f, 1f)

internal const val VIDEO_JUMP_SECONDS = 15

/** Relative seek on the actual playhead, even when several taps precede the next UI tick. */
internal fun videoJumpTarget(position: Long, duration: Long, forward: Boolean): Long? {
    if (duration <= 0L) return null
    val current = position.coerceIn(0L, duration)
    val step = VIDEO_JUMP_SECONDS * 1000L
    return if (forward) current + minOf(step, duration - current) else (current - step).coerceAtLeast(0L)
}

internal fun videoDragLevel(initial: Float, travel: Float, height: Int): Float =
    (initial - travel / (height.coerceAtLeast(1) * 0.75f)).coerceIn(0f, 1f)

internal data class MediaLevel(
    val minimum: Int = 0,
    val maximum: Int = 0,
    val index: Int = 0,
    val muted: Boolean = false,
    val fixed: Boolean = false,
) {
    val adjustable get() = !fixed && maximum > minimum
    val silent get() = muted || index <= minimum
    val fraction: Float get() = if (silent || maximum <= minimum) 0f
        else ((index - minimum).toFloat() / (maximum - minimum)).coerceIn(0f, 1f)

    fun indexFor(value: Float): Int = if (!adjustable || !value.isFinite()) index
        else minimum + (value.coerceIn(0f, 1f) * (maximum - minimum)).roundToInt()
}

internal data class VideoGestureOptions(
    val brightness: Boolean = true,
    val volume: Boolean = true,
    val holdSpeed: Boolean = true,
    val autoPip: Boolean = false,
    val alwaysFullscreen: Boolean = false,
)

internal fun shouldAutoPip(enabled: Boolean, playing: Boolean, hidden: Boolean, failed: Boolean) =
    enabled && playing && !hidden && !failed

internal fun pipAspect(ratio: Float) = validVideoAspect(ratio).coerceIn(0.42f, 2.38f)

internal fun filmTrackLabel(label: String?, language: String?, fallback: String): String {
    fun usable(value: String?) = value?.trim()?.takeIf { it.isNotEmpty() && !it.equals("und", ignoreCase = true) }
    val display = usable(label)
    if (display != null && !display.equals(language, ignoreCase = true)) return display
    val code = usable(language) ?: return fallback
    val locale = java.util.Locale.forLanguageTag(code)
    return locale.getDisplayLanguage(java.util.Locale.forLanguageTag("vi"))
        .takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercaseChar() } ?: code
}

internal data class VideoGlassSampling(val maxEdge: Int, val intervalMs: Long)

// Smaller copies keep the pixel budget close to the original 384 px at 4 Hz.
// Paused seeks and transitions retain detail; a blurred sheet needs fewer updates.
internal fun videoGlassSampling(continuous: Boolean, sheet: Boolean): VideoGlassSampling = when {
    !continuous -> VideoGlassSampling(384, 0L)
    sheet -> VideoGlassSampling(224, 200L)
    else -> VideoGlassSampling(216, 80L)
}

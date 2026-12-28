package com.novel.book.app.video

import com.novel.book.app.model.Tab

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

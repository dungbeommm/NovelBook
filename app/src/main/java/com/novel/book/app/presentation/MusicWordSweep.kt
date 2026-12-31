package com.novel.book.app.presentation

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection

internal data class WordInterval(val start: Long, val end: Long, val first: Int, val limit: Int)

internal class LyricSweep(val text: String, val words: List<WordInterval>, val nativeTiming: Boolean = true) {
    val timed get() = words.isNotEmpty()

    // Fractional text offset, independent of the current line wrapping and font size.
    fun current(position: Long): WordInterval? {
        val index = words.binarySearchBy(position) { it.start }
        return words.getOrNull(if (index < 0) -index - 2 else index)
    }

    fun cursor(position: Long): Float {
        val word = current(position) ?: return 0f
        val fraction = ((position - word.start).toFloat() / (word.end - word.start)).coerceIn(0f, 1f)
        return word.first + (word.limit - word.first) * fraction
    }
}

private val stamp = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")

internal fun lyricSweep(raw: String, lineStart: Long, lineEnd: Long, estimate: Boolean = false): LyricSweep {
    val words = mutableListOf<WordInterval>()
    val text = StringBuilder()
    var start = lineStart
    var offset = 0
    fun appendUntil(limit: Int, end: Long) {
        val first = text.length
        text.append(raw, offset, limit)
        if (text.length > first && start >= 0 && (words.lastOrNull()?.start ?: -1) < start) {
            words += WordInterval(start, end.coerceAtLeast(start + 1), first, text.length)
        }
    }
    for (mark in stamp.findAll(raw)) {
        val (m, s, f) = mark.destructured
        val time = m.toLong() * 60000 + s.toLong() * 1000 + f.padEnd(3, '0').toLong()
        appendUntil(mark.range.first, time)
        offset = mark.range.last + 1
        start = time
    }
    if (offset == 0) {
        if (!estimate || lineStart < 0 || raw.isBlank()) return LyricSweep(raw, emptyList())
        // For line-only lyrics, distribute the interval by visible text length.
        val duration = if (lineEnd > lineStart) lineEnd - lineStart else 3500L
        return LyricSweep(raw, listOf(WordInterval(lineStart, lineStart + duration, 0, raw.length)), nativeTiming = false)
    }
    appendUntil(raw.length, if (lineEnd > start) lineEnd else start + 700)
    return LyricSweep(text.toString(), words)
}

private class MovingGlyph(
    val row: Int, val bounds: Rect, val slice: LyricRasterSlice,
    val pulse: PreparedLyricGlyphPulse?, val glow: LyricGlyphGlow?,
)

private class LyricInk(val raster: LyricTextRaster, val glyphs: List<MovingGlyph>)

private fun prepareInk(line: LyricSweep, layout: TextLayoutResult, color: Color): LyricInk? {
    if (line.text.length > 1024 || layout.layoutInput.text.text != line.text) return null
    val input = layout.layoutInput
    val raster = prepareLyricTextRaster(layout, color, input.density, input.layoutDirection, 4L * 1024 * 1024) ?: return null
    val glyphs = mutableListOf<MovingGlyph>()
    var budget = 2L * 1024 * 1024
    val effectScale = with(input.density) { input.style.fontSize.toPx() / 72f }.coerceIn(.5f, 2f)
    for (word in line.words) {
        val content = line.text.substring(word.first, word.limit)
        val duration = word.end - word.start
        val ranges = lyricGraphemeRanges(content).filterNot { content[it.first].isWhitespace() }
        val effects = lyricWordEffects(content, duration, line.nativeTiming, ranges)
        val radius = wordMotion(.5f, duration).glowRadius * effectScale
        ranges.forEachIndexed { index, range ->
            val first = word.first + range.first
            val row = layout.getLineForOffset(first)
            val box = layout.getBoundingBox(first)
            val bounds = Rect(box.left, layout.getLineTop(row), box.right, layout.getLineBottom(row))
            val slice = raster.slice(bounds) ?: return@forEachIndexed
            val pulse = if (effects.scale) PreparedLyricGlyphPulse(word.start, word.end, index, ranges.size) else null
            val glow = if (effects.glow) prepareLyricGlyphGlow(raster, bounds, radius, color, budget) else null
            budget -= glow?.byteCount ?: 0L
            glyphs += MovingGlyph(row, bounds, slice, pulse, glow)
        }
    }
    return if (glyphs.isEmpty()) null else LyricInk(raster, glyphs)
}

@Composable
internal fun SweepingLyric(
    line: LyricSweep, style: TextStyle, modifier: Modifier, color: Color, position: () -> Long,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val ink = remember(layout, line, color) { layout?.let { prepareInk(line, it, color) } }
    BasicText(line.text, modifier = modifier
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            val result = layout ?: return@drawWithContent drawContent()
            if (line.text.isEmpty()) return@drawWithContent
            val now = position()
            val cursor = line.cursor(now)
            val index = cursor.toInt().coerceIn(line.text.indices)
            val row = result.getLineForOffset(index)
            val top = result.getLineTop(row)
            val bottom = result.getLineBottom(row)
            val box = result.getBoundingBox(index)
            val rtl = result.getBidiRunDirection(index) == ResolvedTextDirection.Rtl
            val x = if (rtl) box.right - box.width * (cursor - index) else box.left + box.width * (cursor - index)
            val left = result.getLineLeft(row)
            val right = result.getLineRight(row)
            val fade = lyricFadeBounds(left, right, x, lyricForegroundFadeWidthPx(style.fontSize.toPx()))
            if (ink == null) drawText(result, color) else for (glyph in ink.glyphs) {
                val progress = when {
                    glyph.row < row || cursor >= line.text.length -> 1f
                    glyph.row > row || cursor <= 0f -> 0f
                    else -> lyricGlyphRevealProgress(glyph.bounds.left, glyph.bounds.right, fade)
                        .let { if (rtl) 1f - it else it }
                }
                val pulse = glyph.pulse
                val strength = pulse?.valueAt(now) ?: 0f
                val offset = Offset(0f, lyricRevealFloatOffset(progress))
                val pivot = Offset(glyph.bounds.center.x, glyph.bounds.bottom)
                scale(pulse?.scale(strength) ?: 1f, pivot) {
                    if (pulse != null && strength > .001f) {
                        glyph.glow?.draw(this, offset, pulse.glowAlpha(strength))
                    }
                    ink.raster.draw(this, offset, glyph.slice, 1f)
                }
            }
            // Only the unrevealed ink is dimmed. The halo is drawn behind the sharp glyph.
            val dim = Color.Black.copy(alpha = .4f)
            if (cursor <= 0f) drawRect(dim, blendMode = BlendMode.DstIn)
            else if (cursor < line.text.length) {
                if (bottom < size.height) drawRect(dim, Offset(0f, bottom),
                    Size(size.width, size.height - bottom), blendMode = BlendMode.DstIn)
                val brush = Brush.horizontalGradient(
                    if (rtl) listOf(dim, Color.Black) else listOf(Color.Black, dim),
                    fade.startX, maxOf(fade.startX + .01f, fade.endX))
                drawRect(brush, Offset(0f, top), Size(size.width, bottom - top), blendMode = BlendMode.DstIn)
            }
        }, style = style, onTextLayout = { layout = it })
}

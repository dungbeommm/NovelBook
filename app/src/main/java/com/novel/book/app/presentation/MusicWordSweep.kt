package com.novel.book.app.presentation

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection

internal data class WordInterval(val start: Long, val end: Long, val first: Int, val limit: Int)

internal class LyricSweep(val text: String, private val words: List<WordInterval>) {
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
        return LyricSweep(raw, listOf(WordInterval(lineStart, lineStart + duration, 0, raw.length)))
    }
    appendUntil(raw.length, if (lineEnd > start) lineEnd else start + 700)
    return LyricSweep(text.toString(), words)
}

@Composable
internal fun SweepingLyric(
    line: LyricSweep, style: TextStyle, modifier: Modifier, color: Color, position: () -> Long,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    BasicText(line.text, modifier = modifier.drawWithContent {
        val result = layout ?: return@drawWithContent drawContent()
        if (line.text.isEmpty()) return@drawWithContent
        val now = position()
        val cursor = line.cursor(now)
        if (cursor <= 0f) return@drawWithContent drawContent()
        if (cursor >= line.text.length) {
            drawText(result, color)
            return@drawWithContent
        }
        val index = cursor.toInt()
        val row = result.getLineForOffset(index)
        val top = result.getLineTop(row)
        val box = result.getBoundingBox(index)
        val rtl = result.getBidiRunDirection(index) == ResolvedTextDirection.Rtl
        val x = if (rtl) box.right - box.width * (cursor - index) else box.left + box.width * (cursor - index)
        val feather = style.fontSize.toPx() * .35f
        val transparent = color.copy(alpha = 0f)
        val brush = Brush.horizontalGradient(
            if (rtl) listOf(transparent, color) else listOf(color, transparent), x - feather, x + feather,
        )
        val bottom = result.getLineBottom(row)
        fun paint() {
            drawContent()
            if (row > 0) clipRect(bottom = top) { drawText(result, color) }
            clipRect(top = top, bottom = bottom) { drawText(result, brush) }
        }
        val word = line.current(now)
        if (word == null || word.end - word.start < 1000 || now >= word.end ||
            result.getLineForOffset(word.first) != row || result.getLineForOffset(word.limit - 1) != row) {
            paint()
        } else {
            val first = result.getBoundingBox(word.first)
            val last = result.getBoundingBox(word.limit - 1)
            val left = minOf(first.left, last.left)
            val right = maxOf(first.right, last.right)
            val strength = kotlin.math.sin(Math.PI * (now - word.start) / (word.end - word.start)).toFloat()
            clipRect(left, top, right, bottom, ClipOp.Difference) { paint() }
            translate(top = -4f * strength) {
                scale(1f + .035f * strength, Offset((left + right) / 2, (top + bottom) / 2)) {
                    clipRect(left, top, right, bottom) { paint() }
                }
            }
        }
    }, style = style.copy(color = color.copy(alpha = .4f)), onTextLayout = { layout = it })
}

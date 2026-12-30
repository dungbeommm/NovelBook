// Adapted from Melox LyricsView, LyricRenderGeometry and LyricTextRaster.
// Inefy-03 and contributors, GPL-3.0. See third_party/melox/LICENSE and README.md.
package com.novel.book.app.presentation

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.cos
import java.text.BreakIterator
import java.util.Locale

internal data class LyricRasterSlice(val offset: IntOffset, val size: IntSize)

/** A shaped paragraph drawn once; fractional translation filters its fixed glyph coverage. */
internal class LyricTextRaster(
    val image: ImageBitmap,
    val padding: Int,
    private val bakedColor: Color,
) {
    // Share a single filter across all slices while an opaque foreground changes.
    private var tintColor = bakedColor
    private var filter: ColorFilter? = null

    fun tint(color: Color): ColorFilter? {
        if (color == bakedColor) return null
        if (color != tintColor) {
            filter = ColorFilter.tint(color)
            tintColor = color
        }
        return filter
    }

    val byteCount: Long get() = image.width.toLong() * image.height * 4L

    fun slice(bounds: Rect): LyricRasterSlice? {
        val start = (bounds.left + padding).roundToInt().coerceIn(0, image.width)
        val end = (bounds.right + padding).roundToInt().coerceIn(start, image.width)
        val top = (bounds.top + padding).roundToInt().coerceIn(0, image.height)
        val bottom = (bounds.bottom + padding).roundToInt().coerceIn(top, image.height)
        if (end <= start || bottom <= top) return null
        return LyricRasterSlice(IntOffset(start, top), IntSize(end - start, bottom - top))
    }

    fun draw(scope: DrawScope, position: Offset, slice: LyricRasterSlice, alpha: Float, color: Color = bakedColor) {
        with(scope) {
            translate(position.x + slice.offset.x - padding, position.y + slice.offset.y - padding) {
                drawImage(
                    image = image,
                    srcOffset = slice.offset,
                    srcSize = slice.size,
                    dstSize = slice.size,
                    colorFilter = tint(color),
                    alpha = alpha,
                    filterQuality = FilterQuality.Low,
                )
            }
        }
    }
}

internal fun prepareLyricTextRaster(
    layout: TextLayoutResult,
    color: Color,
    density: Density,
    layoutDirection: LayoutDirection,
    maxBytes: Long,
): LyricTextRaster? {
    // The foreground needs ink overhang only; glow allocates its own expanded coverage.
    val lineHeight = (0 until layout.lineCount).maxOfOrNull {
        layout.getLineBottom(it) - layout.getLineTop(it)
    } ?: layout.size.height.toFloat()
    val overhang = (0 until layout.lineCount).maxOfOrNull {
        maxOf(-layout.getLineLeft(it), layout.getLineRight(it) - layout.size.width, 0f)
    } ?: 0f
    val padding = ceil(lineHeight * 0.12f + 2f + overhang).toInt()
    val width = layout.size.width + padding * 2
    val height = layout.size.height + padding * 2
    if (width <= 0 || height <= 0 || width > 4096 || height > 4096 ||
        width.toLong() * height * 4L > maxBytes
    ) return null
    val image = ImageBitmap(width, height)
    CanvasDrawScope().draw(density, layoutDirection, Canvas(image), Size(width.toFloat(), height.toFloat())) {
        drawText(layout, color = color, topLeft = Offset(padding.toFloat(), padding.toFloat()), shadow = Shadow.None)
    }
    return LyricTextRaster(image, padding, color)
}

internal class LyricGlyphGlow(val image: ImageBitmap, private val offset: Offset, private val tint: ColorFilter) {
    val byteCount: Long get() = image.width.toLong() * image.height * 4L
    fun draw(scope: DrawScope, position: Offset, alpha: Float, overrideTint: ColorFilter? = null) {
        with(scope) {
            translate(position.x + offset.x, position.y + offset.y) {
                drawImage(image, alpha = alpha, colorFilter = overrideTint ?: tint, filterQuality = FilterQuality.Low)
            }
        }
    }
}

internal fun prepareLyricGlyphGlow(
    raster: LyricTextRaster,
    bounds: Rect,
    radiusPx: Float,
    color: Color,
    maxBytes: Long,
): LyricGlyphGlow? {
    if (radiusPx <= 0f) return null
    val start = (bounds.left + raster.padding).roundToInt().coerceIn(0, raster.image.width)
    val end = (bounds.right + raster.padding).roundToInt().coerceIn(start, raster.image.width)
    val top = (bounds.top + raster.padding).roundToInt().coerceIn(0, raster.image.height)
    val bottom = (bounds.bottom + raster.padding).roundToInt().coerceIn(top, raster.image.height)
    val blurOutset = ceil(radiusPx * 3f).toInt()
    if (end <= start || bottom <= top || (end - start + blurOutset * 2L) *
        (bottom - top + blurOutset * 2L) * 4L > maxBytes
    ) return null
    val original = raster.image.asAndroidBitmap()
    val slice = Bitmap.createBitmap(original, start, top, end - start, bottom - top)
    val offset = IntArray(2)
    val coverage = slice.extractAlpha(android.graphics.Paint().apply {
        maskFilter = BlurMaskFilter(radiusPx, BlurMaskFilter.Blur.NORMAL)
    }, offset)
    if (slice !== original) slice.recycle()
    return LyricGlyphGlow(coverage.asImageBitmap(),
        Offset((start - raster.padding + offset[0]).toFloat(), (top - raster.padding + offset[1]).toFloat()),
        ColorFilter.tint(color))
}

internal const val LYRIC_FLOAT_MAX_OFFSET_PX = 4f
internal data class WordMotion(
    val scale: Float,
    val offsetYPx: Float,
    val glowRadius: Float,
    val glowAlpha: Float = 0f,
)

private fun characterPulseDuration(wordDurationMs: Long, characterCount: Int): Float {
    val windowFraction = if (characterCount <= 10) 0.68f else 4f / (characterCount + 3)
    return wordDurationMs.coerceAtLeast(0L) * windowFraction
}

private fun characterPulseStart(
    wordStartTimeMs: Long, wordEndTimeMs: Long, characterIndex: Int, characterCount: Int, duration: Float,
): Float {
    val boundedCharacterCount = characterCount.coerceAtLeast(1)
    val characterRatio = if (boundedCharacterCount > 1) {
        characterIndex.coerceIn(0, boundedCharacterCount - 1).toFloat() /
            (boundedCharacterCount - 1)
    } else {
        0.5f
    }
    val latestStartTimeMs = wordEndTimeMs - duration
    return wordStartTimeMs + (latestStartTimeMs - wordStartTimeMs) * characterRatio
}

/** Prepare timing and amplitudes once; drawing only needs the current pulse value. */
internal class PreparedLyricGlyphPulse(
    private val wordStartTimeMs: Long,
    wordEndTimeMs: Long,
    characterIndex: Int,
    characterCount: Int,
) {
    private val animationDuration = characterPulseDuration(wordEndTimeMs - wordStartTimeMs, characterCount)
    private val animationStart = characterPulseStart(
        wordStartTimeMs, wordEndTimeMs, characterIndex, characterCount, animationDuration,
    )
    private val intensity = lyricPulseIntensity(wordEndTimeMs - wordStartTimeMs)
    private val scaleAmplitude = 0.06f + 0.06f * intensity
    private val glowAmplitude = 0.42f + 0.2f * intensity

    fun valueAt(positionMs: Long): Float {
        val progress = if (animationDuration <= 0f) {
            if (positionMs >= wordStartTimeMs) 1f else 0f
        } else {
            ((positionMs - animationStart) / animationDuration).coerceIn(0f, 1f)
        }
        return sin(progress * Math.PI).toFloat().let { it * it }
    }

    fun scale(pulse: Float): Float = 1f + scaleAmplitude * pulse
    fun glowAlpha(pulse: Float): Float = glowAmplitude * pulse
}

internal fun wordMotion(
    progress: Float,
    durationMs: Long,
): WordMotion {
    val boundedProgress = progress.coerceIn(0f, 1f)
    val intensity = lyricPulseIntensity(durationMs)
    val pulse = sin(boundedProgress * Math.PI).toFloat().let { it * it }
    return WordMotion(
        scale = 1f + (0.06f + 0.06f * intensity) * pulse,
        offsetYPx = -LYRIC_FLOAT_MAX_OFFSET_PX *
            (1f - cos(boundedProgress * Math.PI).toFloat()) / 2f,
        glowRadius = 7f + 5f * intensity,
        glowAlpha = (0.42f + 0.2f * intensity) * pulse,
    )
}

private fun lyricPulseIntensity(durationMs: Long): Float {
    val durationRatio = ((durationMs - 1_000L) / 2_000f).coerceIn(0f, 1f)
    return durationRatio * durationRatio * (3f - 2f * durationRatio)
}

internal fun lyricForegroundFadeWidthPx(fontSizePx: Float): Float = fontSizePx.coerceIn(1f, 36f)
internal data class LyricFadeBounds(val startX: Float, val endX: Float)
internal fun lyricGlyphRevealProgress(left: Float, right: Float, fade: LyricFadeBounds): Float {
    val width = (right - left).coerceAtLeast(0f)
    val fadeWidth = (fade.endX - fade.startX).coerceAtLeast(0f)
    if (width + fadeWidth <= 0f) return if (fade.startX >= right) 1f else 0f
    return ((fade.endX - left) / (width + fadeWidth)).coerceIn(0f, 1f)
}

internal fun lyricRevealFloatOffset(progress: Float): Float =
    -LYRIC_FLOAT_MAX_OFFSET_PX * (1f - cos(progress.coerceIn(0f, 1f) * Math.PI).toFloat()) / 2f

internal fun lyricFadeBounds(minX: Float, maxX: Float, pixelPosition: Float, fadeWidthPx: Float): LyricFadeBounds {
    val width = maxX - minX
    if (width <= 0f) return LyricFadeBounds(minX, minX)
    val fadeWidth = fadeWidthPx.coerceIn(0f, width)
    val progress = ((pixelPosition - minX) / width).coerceIn(0f, 1f)
    val end = (width + fadeWidth) * progress
    return LyricFadeBounds(minX + (end - fadeWidth).coerceIn(0f, width),
        minX + end.coerceIn(0f, width))
}

internal data class LyricWordEffects(val glow: Boolean, val scale: Boolean)

internal fun lyricWordEffects(
    content: String,
    durationMs: Long,
    hasNativeWordTiming: Boolean = true,
    graphemes: List<IntRange>? = null,
): LyricWordEffects {
    if (!hasNativeWordTiming || durationMs < 1_000L) return LyricWordEffects(false, false)
    val visible = (graphemes ?: lyricGraphemeRanges(content)).map { content.substring(it) }.filter { grapheme ->
        grapheme.codePoints().anyMatch { code ->
            !Character.isWhitespace(code) && Character.getType(code) !in punctuationTypes
        }
    }
    if (visible.isEmpty()) return LyricWordEffects(false, false)
    val cjk = visible.all { grapheme ->
        grapheme.codePoints().allMatch { code ->
            code in 0x3400..0x4DBF || code in 0x4E00..0x9FFF ||
                code in 0xF900..0xFAFF || code in 0x20000..0x323AF ||
                Character.getType(code) == Character.NON_SPACING_MARK.toInt()
        }
    }
    val eligible = cjk || durationMs.toDouble() / visible.size > 200.0
    return LyricWordEffects(glow = eligible, scale = eligible)
}

private val punctuationTypes = setOf(
    Character.CONNECTOR_PUNCTUATION.toInt(), Character.DASH_PUNCTUATION.toInt(),
    Character.START_PUNCTUATION.toInt(), Character.END_PUNCTUATION.toInt(),
    Character.INITIAL_QUOTE_PUNCTUATION.toInt(), Character.FINAL_QUOTE_PUNCTUATION.toInt(),
    Character.OTHER_PUNCTUATION.toInt(),
)

internal fun lyricGraphemeRanges(content: String): List<IntRange> = buildList {
    val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
    iterator.setText(content)
    var start = iterator.first()
    var next = iterator.next()
    while (next != BreakIterator.DONE) {
        add(start until next)
        start = next
        next = iterator.next()
    }
}

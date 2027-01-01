// Adapted from Inefy-03/Melox ui/PlayerFeatures.kt @ d19d5a1 (GPL-3.0). See third_party/melox.
package com.novel.book.app.presentation.melox

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.*

internal enum class SpectrumStyle { OFF, BARS, WAVE }

internal class SpectrumMotion {
    val targets = FloatArray(Spectrum.Bands)
    val bars = FloatArray(Spectrum.Bands)
    val wave = FloatArray(Spectrum.Bands / 2)
    private val boundaries = intArrayOf(0, 29, 74, Spectrum.Bands)
    private val attack = floatArrayOf(.038f, .045f, .05f)
    private val release = floatArrayOf(.24f, .26f, .21f)
    var frame by mutableIntStateOf(0)

    private var transitionSeconds = 0f

    fun beginTransition() {
        transitionSeconds = 0f
    }

    fun decay(seconds: Float, style: SpectrumStyle) {
        val values = if (style == SpectrumStyle.BARS) bars else wave
        val remaining = (1f - seconds / .4f).coerceAtLeast(0f)
        val factor = (1f - transitionSeconds / .4f).coerceAtLeast(.0001f)
        val ratio = remaining / factor
        for (i in values.indices) values[i] *= ratio * ratio
        transitionSeconds = seconds
        frame++
    }

    fun advance(seconds: Float, style: SpectrumStyle) {
        // Ease the response of both rising and falling bands after a discontinuity.
        transitionSeconds += seconds
        val t = (transitionSeconds / .18f).coerceAtMost(1f)
        val blend = t * t * (3f - 2f * t)
        val step = seconds * blend
        if (style == SpectrumStyle.BARS) {
            // 40–250 Hz, 250–4000 Hz, then the upper octave bands.
            for (band in 0..2) {
                val first = boundaries[band]
                val end = boundaries[band + 1]
                val rise = 1f - exp(-step / attack[band])
                val fall = 1f - exp(-step / release[band])
                for (i in first until end) {
                    val delta = targets[i] - bars[i]
                    bars[i] += delta * if (delta > 0) rise else fall
                }
            }
        } else {
            smoothWave(step)
        }
        frame++
    }

    private fun smoothWave(seconds: Float) {
        val rise = 1f - exp(-seconds / .040f)
        val fall = 1f - exp(-seconds / .190f)
        for (i in wave.indices) {
            val left = targets[2 * i]
            val right = targets[2 * i + 1]
            val mean = (left + right) * .5f
            val delta = .6f * maxOf(left, right) + .4f * mean - wave[i]
            wave[i] += delta * if (delta > 0) rise else fall
        }
    }
}

internal fun spectrumBarCount(width: Dp): Int =
    ((width.value / (4.2f * 8)).roundToInt() * 8).coerceIn(64, 288)

internal fun spectrumWaveCount(width: Dp): Int {
    val points = if (width <= 400.dp) width.value / 10f else 40f + (width.value - 400f) / 27f
    return ((points / 4f).roundToInt() * 4).coerceIn(32, 72)
}

// Harmonic slopes for equally spaced Hermite samples. Flatten only at extrema or plateaus.
internal fun waveSlope(before: Float, after: Float): Float =
    if (before * after <= 0f) 0f else 2f * before * after / (before + after)

internal fun spectrumStartInset(
    layout: PlayerLayout,
    width: Float,
    immersiveArtwork: Boolean,
): Float = if (layout == PlayerLayout.COMPACT_LANDSCAPE && immersiveArtwork) width * .48f else 0f

// Linear interpolation keeps every sample between its neighbors and preserves both endpoints.
internal class SpectrumMapping(sourceCount: Int, count: Int) {
    private val lower = IntArray(count)
    private val weights = FloatArray(count)
    private val values = FloatArray(count)

    init {
        for (i in values.indices) {
            val position = i * (sourceCount - 1).toFloat() / (count - 1)
            lower[i] = position.toInt().coerceAtMost(sourceCount - 2)
            weights[i] = position - lower[i]
        }
    }

    fun sample(source: FloatArray): FloatArray {
        for (i in values.indices) {
            val j = lower[i]
            values[i] = source[j] + (source[j + 1] - source[j]) * weights[i]
        }
        return values
    }
}

private fun DrawScope.drawSpectrumWave(path: Path, points: FloatArray, height: Float, brush: Brush) {
    val bottom = size.height
    val step = size.width / (points.size - 1)
    path.reset()
    path.moveTo(0f, bottom)
    var y = bottom - points[0] * height
    path.lineTo(0f, y)
    var slope = (points[1] - points[0]) * height
    for (i in 1 until points.size) {
        val delta = points[i] - points[i - 1]
        val nextSlope = if (i == points.lastIndex) delta * height
            else waveSlope(delta, points[i + 1] - points[i]) * height
        val next = bottom - points[i] * height
        val x = i * step
        path.cubicTo(
            x - 2f * step / 3f, y - slope / 3f,
            x - step / 3f, next + nextSlope / 3f,
            x, next,
        )
        y = next
        slope = nextSlope
    }
    path.lineTo(size.width, bottom)
    path.close()
    drawPath(path, brush)
}

@Composable
internal fun spectrumModifier(
    style: SpectrumStyle,
    active: Boolean,
    playing: Boolean,
    discontinuity: Long,
    color: Color,
    safeStart: Dp,
    safeEnd: Dp,
    verticalInsets: Dp,
    immersiveArtwork: Boolean,
): Modifier {
    if (!active || style == SpectrumStyle.OFF) return Modifier
    val analyzer = remember { Spectrum() }
    val motion = remember(style) { SpectrumMotion() }
    // Keep receiving flushes and prebuffered PCM while paused, without running the FFT.
    DisposableEffect(analyzer) {
        Spectrum.active = analyzer
        onDispose { if (Spectrum.active === analyzer) Spectrum.active = null }
    }
    LaunchedEffect(playing, style, discontinuity) {
        if (!playing) {
            if (motion.frame == 0) return@LaunchedEffect
            delay(120)
            motion.beginTransition()
            val start = withFrameNanos { it }
            var elapsed = 0f
            while (elapsed < .4f) {
                elapsed = (withFrameNanos { it } - start) / 1e9f
                motion.decay(elapsed, style)
            }
            return@LaunchedEffect
        }
        val baseline = analyzer.sequence()
        launch(Dispatchers.Default) {
            while (isActive) {
                analyzer.analyze(wave = style == SpectrumStyle.WAVE)
                delay(25)
            }
        }
        var generation: Long? = null
        var last = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val seconds = ((now - last) / 1e9f).coerceIn(0f, .05f)
            last = now
            val current = analyzer.read(motion.targets, baseline) ?: continue
            if (generation != current) {
                generation = current
                motion.beginTransition()
            }
            motion.advance(seconds, style)
        }
    }
    return Modifier.drawWithCache {
        val path = Path()
        val layout = playerLayout(size.width.toDp() - safeStart - safeEnd, size.height.toDp() - verticalInsets)
        val rtl = layoutDirection == LayoutDirection.Rtl
        val start = spectrumStartInset(layout, size.width, immersiveArtwork)
        val available = size.width - start
        val wave = style == SpectrumStyle.WAVE
        val count = if (wave) spectrumWaveCount(available.toDp()) else spectrumBarCount(available.toDp())
        val mapping = SpectrumMapping(if (wave) motion.wave.size else motion.bars.size, count)
        val spacing = available / count
        val width = spacing * .68f
        val maxHeight = 44.dp.toPx()
        val brush = SolidColor(color.copy(alpha = .36f))
        onDrawWithContent {
            drawContent()
            if (motion.frame == 0 || available <= 0f) return@onDrawWithContent
            inset(left = if (rtl) 0f else start, right = if (rtl) start else 0f, top = 0f, bottom = 0f) {
                clipRect {
                    if (wave) {
                        drawSpectrumWave(path, mapping.sample(motion.wave), maxHeight, brush)
                    } else {
                        mapping.sample(motion.bars).forEachIndexed { i, level ->
                            val height = level * maxHeight
                            if (height > 0f) {
                                val radius = minOf(width / 2, height)
                                drawRoundRect(
                                    brush = brush,
                                    topLeft = Offset((i + .5f) * spacing - width / 2, size.height - height),
                                    size = Size(width, height + radius),
                                    cornerRadius = CornerRadius(radius),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

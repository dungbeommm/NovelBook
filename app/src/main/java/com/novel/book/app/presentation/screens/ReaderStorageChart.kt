// Storage focus/scrub and animated leader adapted from KeiHome CacheStorageChart.kt,
// commit 5e0064454393c543d2232ff72e0e9f8d1f359f7a (Apache-2.0).
package com.novel.book.app.presentation.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import kotlin.math.abs
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class ReaderStorageBand(val label: String, val description: String, val bytes: Long)

private val StorageBandColors = listOf(
    Color(0xFFCA9404),
    Color(0xFF7258C9),
    Color(0xFF1D6DDA),
    Color(0xFFC3326C),
    Color(0xFF128873),
    Color(0xFFD57412),
    Color(0xFF4C82A2),
)

private const val MIN_VISIBLE_BAND_RATIO = 0.036f

private data class StorageBand(val index: Int, val top: Float, val bottom: Float) {
    val centerY: Float get() = (top + bottom) / 2f
}

private data class StorageCylinderMetrics(
    val left: Float,
    val right: Float,
    val width: Float,
    val bodyTop: Float,
    val bodyBottom: Float,
    val ellipseHeight: Float,
    val bands: List<StorageBand>,
) {
    fun indexAt(y: Float): Int? {
        val first = bands.firstOrNull() ?: return null
        // The uppermost coloured cap is visible above its band's body.
        if (y in (first.top - ellipseHeight / 2f)..first.top) return first.index
        return bands.firstOrNull { y.coerceAtMost(bodyBottom) in it.top..it.bottom }?.index
    }
}

private enum class ScrubAxis { UNDECIDED, VERTICAL, HORIZONTAL }

// KeiHome's minimum-visible-band stack, kept within NovelBook's existing
// cylinder dimensions. One geometry is shared by drawing, hit tests and leader.
private fun computeStorageCylinderMetrics(
    fractions: List<Float>,
    size: IntSize,
    maxCapHeight: Float,
): StorageCylinderMetrics {
    if (size.width <= 0 || size.height <= 0) {
        return StorageCylinderMetrics(0f, 0f, 0f, 0f, 0f, 0f, emptyList())
    }
    val width = size.width * 0.76f
    val left = (size.width - width) / 2f
    val ellipseHeight = minOf(maxCapHeight, width * 0.24f, size.height.toFloat())
    val bodyTop = ellipseHeight / 2f
    val bodyBottom = size.height - ellipseHeight / 2f
    val bodyHeight = (bodyBottom - bodyTop).coerceAtLeast(0f)
    val positive = fractions.mapIndexedNotNull { index, value ->
        val clamped = value.coerceIn(0f, 1f)
        if (clamped > 0f) index to clamped else null
    }
    if (positive.isEmpty() || bodyHeight <= 0f) {
        return StorageCylinderMetrics(left, left + width, width, bodyTop, bodyBottom, ellipseHeight, emptyList())
    }
    val rawTotal = positive.sumOf { it.second.toDouble() }.toFloat().coerceAtMost(1f)
    val usedHeight = (bodyHeight * rawTotal).coerceAtMost(bodyHeight)
    val minBand = minOf(width * MIN_VISIBLE_BAND_RATIO, usedHeight / positive.size)
    val extraHeight = (usedHeight - minBand * positive.size).coerceAtLeast(0f)
    val weightSum = positive.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(1e-6f)
    var cursor = (bodyBottom - usedHeight).coerceAtLeast(bodyTop)
    val bands = positive.mapIndexed { pos, (index, weight) ->
        val h = if (pos == positive.lastIndex) (bodyBottom - cursor).coerceAtLeast(0f)
        else minBand + extraHeight * (weight / weightSum)
        StorageBand(index = index, top = cursor, bottom = (cursor + h).coerceAtMost(bodyBottom))
            .also { cursor = it.bottom }
    }.filter { it.bottom > it.top }
    return StorageCylinderMetrics(left, left + width, width, bodyTop, bodyBottom, ellipseHeight, bands)
}

@Composable
internal fun ReaderStorageChart(
    entries: List<ReaderStorageBand>,
    threshold: Long,
    measured: Boolean,
    onSelect: (Int) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val dark = LocalUiStyleConfig.current.isDark
    val haptics = rememberHaptics()
    val total = entries.sumOf { it.bytes }
    // Above the reminder threshold the whole cylinder shows the measured breakdown.
    val capacity = maxOf(total, threshold, 1L).toDouble()
    val bytes = entries.map { it.bytes }
    var focusIndex by remember(bytes, threshold, measured) { mutableIntStateOf(-1) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var cylinderOrigin by remember { mutableStateOf(Offset.Zero) }
    var cylinderSize by remember { mutableStateOf(IntSize.Zero) }
    val legendDotCenters = remember { mutableStateMapOf<Int, Offset>() }
    val leaderProgress = remember { Animatable(0f) }
    val focusAlphas = entries.mapIndexed { index, _ ->
        key(index) {
            animateFloatAsState(
                targetValue = if (focusIndex < 0 || focusIndex == index) 1f else if (dark) 0.22f else 0.16f,
                animationSpec = tween(140),
                label = "storageFocusAlpha",
            )
        }
    }
    val fractions = entries.mapIndexed { index, entry ->
        key(index) {
            animateFloatAsState(
                targetValue = if (measured) (entry.bytes / capacity).toFloat() else 0f,
                animationSpec = tween(720),
                label = "Storage band",
            )
        }
    }
    val bandColors = if (dark) StorageBandColors.map { lerp(it, Color.White, 0.18f) } else StorageBandColors
    val track = colors.surfaceContainerHighest
    val graphDescription = if (measured) {
        "${formatByteSize(total)} đã dùng. Ngưỡng nhắc ${formatByteSize(threshold)}."
    } else {
        "Đang đo dung lượng"
    }
    val maxCapHeight = with(LocalDensity.current) { 20.dp.toPx() }
    // Read the animated geometry, not final percentages, so the touch target
    // matches the visible band even during the original 720ms fill.
    val metrics = computeStorageCylinderMetrics(fractions.map { it.value }, cylinderSize, maxCapHeight)
    val hitMetrics by rememberUpdatedState(metrics)
    val onFocus by rememberUpdatedState<(Int) -> Unit>({ index ->
        if (index != focusIndex) {
            focusIndex = index
            if (index >= 0) haptics.sliderTick()
        }
    })
    LaunchedEffect(focusIndex >= 0) {
        if (focusIndex < 0) leaderProgress.animateTo(0f, tween(100))
        else leaderProgress.animateTo(1f, tween(150))
    }
    Box(Modifier.fillMaxWidth().onGloballyPositioned { rootOrigin = it.positionInRoot() }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(
                Modifier.weight(0.36f).height(316.dp)
                    .onSizeChanged { cylinderSize = it }
                    .onGloballyPositioned { cylinderOrigin = it.positionInRoot() }
                    .semantics {
                        contentDescription = graphDescription
                        entries.getOrNull(focusIndex)?.let { stateDescription = it.label }
                    }
                    .pointerInput(bytes, threshold, measured, cylinderSize) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val hit = hitMetrics
                            val capAllowance = hit.ellipseHeight / 2f
                            val inCylinder = measured && hit.bands.isNotEmpty() &&
                                down.position.x in hit.left..hit.right &&
                                down.position.y in (hit.bodyTop - capAllowance)..(hit.bodyBottom + capAllowance)
                            if (!inCylinder) return@awaitEachGesture

                            // Do not steal scrolling from the empty chamber or loading state.
                            val first = hit.indexAt(down.position.y) ?: return@awaitEachGesture
                            onFocus(first)
                            var drag = Offset.Zero
                            var axis = ScrubAxis.UNDECIDED
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed || (change.isConsumed && axis != ScrubAxis.VERTICAL)) break
                                    drag += change.position - change.previousPosition
                                    if (axis == ScrubAxis.UNDECIDED && maxOf(abs(drag.x), abs(drag.y)) > viewConfiguration.touchSlop) {
                                        axis = if (abs(drag.y) > abs(drag.x)) ScrubAxis.VERTICAL else ScrubAxis.HORIZONTAL
                                    }
                                    when (axis) {
                                        ScrubAxis.VERTICAL -> {
                                            val current = hitMetrics
                                            if (current.bands.isNotEmpty()) {
                                                current.indexAt(change.position.y.coerceIn(current.bodyTop, current.bodyBottom))
                                                    ?.let(onFocus)
                                            }
                                            change.consume()
                                        }
                                        ScrubAxis.HORIZONTAL -> onFocus(-1)
                                        ScrubAxis.UNDECIDED -> Unit
                                    }
                                }
                            } finally {
                                onFocus(-1)
                            }
                        }
                    },
            ) {
                val current = metrics
                if (current.width <= 0f) return@Canvas
                val left = current.left
                val width = current.width
                val capHeight = current.ellipseHeight
                val top = current.bodyTop
                val bottom = current.bodyBottom
                fun oval(centerY: Float, color: Color, alpha: Float = 1f) {
                    drawOval(color.copy(alpha = alpha), Offset(left, centerY - capHeight / 2f), Size(width, capHeight))
                }
                fun cylinderBody(from: Float, to: Float, color: Color, alpha: Float = 1f) {
                    val brush = Brush.horizontalGradient(
                        colors = listOf(lerp(color, Color.White, 0.10f), color, lerp(color, Color.Black, 0.12f))
                            .map { it.copy(alpha = alpha) },
                        startX = left,
                        endX = left + width,
                    )
                    drawRect(brush, Offset(left, from), Size(width, to - from))
                }
                oval(bottom, track)
                cylinderBody(top, bottom, track)
                oval(top, lerp(track, colors.onSurface, 0.06f))
                // Same original NovelBook palette and cylinder gradients, with
                // KeiHome's band locations and per-band focus alpha.
                current.bands.asReversed().forEach { band ->
                    val color = bandColors[band.index]
                    val alpha = focusAlphas[band.index].value
                    oval(band.bottom, lerp(color, Color.Black, 0.08f), alpha)
                    cylinderBody(band.top, band.bottom, color, alpha)
                    oval(band.top, lerp(color, Color.White, 0.14f), alpha)
                }
            }
            Column(Modifier.weight(0.64f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                entries.forEachIndexed { index, entry ->
                    val managesModels = index == 1
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .alpha(focusAlphas[index].value)
                            .clickable(role = Role.Button, onClick = { onSelect(index) })
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier.size(8.dp)
                                .onGloballyPositioned { coords ->
                                    legendDotCenters[index] = coords.positionInRoot() +
                                        Offset(coords.size.width / 2f, coords.size.height / 2f)
                                }
                                .background(bandColors[index], CircleShape),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(entry.label, color = colors.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
                            Text(if (measured) formatByteSize(entry.bytes) else "—", style = MiuixTheme.textStyles.body1)
                        }
                        Icon(
                            if (managesModels) ReaderIcons.ChevronForward else ReaderIcons.InfoFill,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = colors.onSurfaceVariantActions,
                        )
                    }
                }
            }
        }

        // KeiHome's two-stage animated elbow over the existing legend gap.
        Canvas(Modifier.matchParentSize()) {
            val active = focusIndex
            val progress = leaderProgress.value
            val band = metrics.bands.firstOrNull { it.index == active } ?: return@Canvas
            val dot = legendDotCenters[active]?.minus(rootOrigin) ?: return@Canvas
            if (progress <= 0f) return@Canvas
            val cylinderOffset = cylinderOrigin - rootOrigin
            val start = Offset(cylinderOffset.x + metrics.right, cylinderOffset.y + band.centerY)
            val end = Offset(dot.x - 7.dp.toPx(), dot.y)
            if (end.x <= start.x) return@Canvas
            val elbow = Offset(x = (end.x - 18.dp.toPx()).coerceAtLeast(start.x + 8.dp.toPx()).coerceAtMost(end.x), y = end.y)
            val color = bandColors[active]
            val stroke = 1.5.dp.toPx()
            val diagonal = (progress / 0.72f).coerceIn(0f, 1f)
            val horizontal = ((progress - 0.72f) / 0.28f).coerceIn(0f, 1f)
            drawLine(color, start, lerp(start, elbow, diagonal), strokeWidth = stroke, cap = StrokeCap.Round)
            if (diagonal >= 1f) {
                drawLine(color, elbow, lerp(elbow, end, horizontal), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

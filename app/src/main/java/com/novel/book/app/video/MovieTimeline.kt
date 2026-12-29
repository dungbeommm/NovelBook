package com.novel.book.app.video

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.collectAsStateSafe
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class ScrubPreview(
    val fraction: Float,
    val duration: Long,
    val finger: Offset,
    val divisor: Int,
)

@Composable
internal fun MovieTimeline(
    vm: VideoViewModel, state: VideoState, adjusting: (Boolean) -> Unit, modifier: Modifier,
) {
    val clock by vm.time.collectAsStateSafe()
    val key = videoFrameKey(state)
    var preview by remember(key, state.player) { mutableStateOf<ScrubPreview?>(null) }
    val drag = preview
    val duration = drag?.duration ?: clock.duration.coerceAtLeast(0L)
    val current = if (drag == null) clock.position.coerceIn(0L, duration) else scrubPosition(duration, drag.fraction)
    val fraction = drag?.fraction ?: (current.toFloat() / duration.coerceAtLeast(1L))
    val canSeek = duration > 0L && state.player?.isCurrentMediaItemSeekable == true
    val ink = movieInk()
    val displayDensity = LocalDensity.current
    val style = MiuixTheme.textStyles.footnote1.copy(
        fontFeatureSettings = "tnum", fontSize = 12.sp,
    )
    val measurer = rememberTextMeasurer()
    // Keep the duration's hour field throughout the drag. Only the trailing clock needs a sign.
    val elapsed = movieClockLabel(current, duration)
    val remaining = if (duration > 0L) "−" + movieClockLabel(duration - current, duration) else "–:––"
    val (elapsedWidth, remainingWidth) = remember(duration, style, measurer, displayDensity) {
        val template = movieClockLabel(duration, duration)
        fun width(label: String) = with(displayDensity) {
            measurer.measure(label, style = style, maxLines = 1).size.width.toDp()
        }
        width(template) to width("−" + template)
    }
    val latestDuration by rememberUpdatedState(duration)
    val latestAdjust by rememberUpdatedState(adjusting)
    val height by animateDpAsState(if (drag == null) 5.dp else 9.dp, label = "Seek thickness")
    var trackSize by remember { mutableStateOf(IntSize.Zero) }
    var windowTop by remember { mutableFloatStateOf(0f) }
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(modifier.height(40.dp)) {
        val showRemaining = maxWidth >= elapsedWidth + remainingWidth + 112.dp
        val showElapsed = maxWidth >= elapsedWidth + 96.dp
        Box(Modifier.matchParentSize().movieGlass(20.dp))
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showElapsed) Text(elapsed, Modifier.width(elapsedWidth), style = style, color = ink,
                textAlign = TextAlign.Start, maxLines = 1, softWrap = false)
            Box(Modifier.weight(1f).fillMaxHeight().onGloballyPositioned {
                trackSize = it.size
                windowTop = it.positionInWindow().y
            }) {
                val input = if (!canSeek) Modifier else Modifier.semantics {
                    contentDescription = "Vị trí phát"
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    setProgress { target ->
                        vm.seek(scrubPosition(duration, target))
                        true
                    }
                }.pointerInput(key, state.player) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val width = size.width.coerceAtLeast(1).toFloat()
                        val length = latestDuration
                        var value = (down.position.x / width).coerceIn(0f, 1f)
                        var previousX = down.position.x
                        var target: Long? = null
                        preview = ScrubPreview(value, length, down.position, 1)
                        latestAdjust(true)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.singleOrNull { it.id == down.id } ?: break
                                if (change.isConsumed || event.changes.size > 1) break
                                val point = change.position
                                val divisor = scrubDivisor((down.position.y - point.y) / displayDensity.density)
                                value = scrubFraction(value, point.x - previousX, width, divisor)
                                previousX = point.x
                                val released = change.changedToUp()
                                change.consume()
                                if (released) {
                                    target = scrubPosition(length, value)
                                    break
                                }
                                preview = ScrubPreview(value, length, point, divisor)
                            }
                        } finally {
                            preview = null
                            latestAdjust(false)
                        }
                        // Cancellation, a second pointer or a source change must never commit.
                        target?.let(vm::seek)
                    }
                }
                Canvas(Modifier.matchParentSize().then(input)) {
                    val h = height.toPx()
                    val start = Offset(0f, (size.height - h) / 2f)
                    drawRoundRect(ink.copy(alpha = .36f), start, Size(size.width, h), CornerRadius(h / 2))
                    drawRoundRect(ink, start, Size(size.width * fraction, h), CornerRadius(h / 2))
                }
                if (drag != null) {
                    val suffix = if (drag.divisor == 1) "" else "  ·  1/${drag.divisor}×"
                    Text(elapsed + suffix,
                        Modifier.align(Alignment.TopStart).onSizeChanged { bubbleSize = it }
                            .absoluteOffset {
                                val x = (drag.finger.x - bubbleSize.width / 2f).roundToInt()
                                    .coerceIn(0, (trackSize.width - bubbleSize.width).coerceAtLeast(0))
                                val y = minOf(-8.dp.toPx(), drag.finger.y - 36.dp.toPx()) - bubbleSize.height
                                IntOffset(x, y.coerceAtLeast(8.dp.toPx() - windowTop).roundToInt())
                            }
                            .movieGlass(16.dp).padding(horizontal = 10.dp, vertical = 5.dp),
                        style = style, color = ink, maxLines = 1, softWrap = false)
                }
            }
            if (showRemaining) Text(remaining,
                Modifier.width(remainingWidth), style = style, color = ink, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        }
    }
}

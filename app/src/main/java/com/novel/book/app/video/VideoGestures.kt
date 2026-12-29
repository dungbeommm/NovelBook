package com.novel.book.app.video

import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** A window override needs no system settings permission. Release it on minimize, PiP or close. */
@Composable
internal fun MovieGestures(
    modifier: Modifier, vm: VideoViewModel, state: VideoState, full: Boolean,
    onMinimize: (() -> Unit)?, frame: () -> ImageBitmap?, onTap: () -> Unit,
    onJump: (Boolean) -> Unit, feedback: (String?) -> Unit,
) {
    val window = LocalActivity.current?.window
    val original = remember(window) { window?.attributes?.screenBrightness ?: -1f }
    var brightness by remember(window) { mutableFloatStateOf(original) }
    LaunchedEffect(window) {
        if (window != null && original < 0f) {
            val resolver = window.context.contentResolver
            val level = withContext(Dispatchers.IO) {
                try {
                    Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
                } catch (_: SecurityException) { .5f }
            }
            if (brightness < 0f) brightness = level.coerceIn(.02f, 1f)
        }
    }
    DisposableEffect(window) {
        onDispose {
            if (window != null && brightness >= 0f && window.attributes.screenBrightness != original) {
                window.attributes = window.attributes.apply { screenBrightness = original }
            }
        }
    }
    val currentTap by rememberUpdatedState(onTap)
    val currentJump by rememberUpdatedState(onJump)
    val hint by rememberUpdatedState(feedback)
    val current by rememberUpdatedState(state)
    val reveal = LocalVideoReveal.current
    val taps = Modifier.pointerInput(vm, state.player, state.episode?.id) {
        var holding = false
        fun release() {
            if (holding) {
                holding = false
                vm.holdSpeed(false)
                hint(null)
            }
        }
        try {
            detectTapGestures(
                onTap = { currentTap() },
                onDoubleTap = { currentJump(it.x >= size.width / 2f) },
                onLongPress = {
                    if (current.playing) {
                        holding = true
                        vm.holdSpeed(true)
                        hint("Tốc độ 2×")
                    }
                },
                onPress = { try { tryAwaitRelease() } finally { release() } },
            )
        } finally { release() }
    }
    // One tap detector across the video. Child drags consume only their own vertical gesture.
    Row(modifier.then(taps).semantics {
        contentDescription = "Điều khiển phim"
        onClick("Ẩn hoặc hiện điều khiển") { currentTap(); true }
    }) {
        fun Modifier.levelGesture(left: Boolean) = pointerInput(left, window) {
            var start = 0f
            var travel = 0f
            detectVerticalDragGestures(
                onDragStart = {
                    start = if (left) brightness.takeIf { it >= 0f } ?: .5f else current.movieVolume
                    travel = 0f
                },
                onDragEnd = { hint(null) },
                onDragCancel = { hint(null) },
            ) { change, delta ->
                change.consume()
                travel += delta
                val level = videoDragLevel(start, travel, size.height)
                if (left && window != null) {
                    val value = level.coerceAtLeast(.02f)
                    if (brightness != value) {
                        brightness = value
                        window.attributes = window.attributes.apply { screenBrightness = value }
                    }
                    hint("Độ sáng  ${(value * 100).roundToInt()}%")
                } else if (!left) {
                    vm.movieVolume(level)
                    hint("Âm lượng  ${(level * 100).roundToInt()}%")
                }
            }
        }
        Spacer(Modifier.weight(1f).fillMaxHeight().levelGesture(true))
        Spacer(Modifier.weight(1f).fillMaxHeight()
            .videoDockSwipe(enabled = !full && onMinimize != null && reveal?.mode != VideoRevealMode.OPEN,
                onMinimize = onMinimize, snapshot = frame))
        Spacer(Modifier.weight(1f).fillMaxHeight().levelGesture(false))
    }
}

package com.novel.book.app.video

import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.novel.book.app.presentation.collectAsStateSafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** A window override needs no system settings permission. Release it on minimize, PiP or close. */
@Composable
internal fun MovieGestures(
    modifier: Modifier, vm: VideoViewModel, state: VideoState, options: VideoGestureOptions,
    onTap: () -> Unit, onToggle: () -> Unit,
    lastJump: MovieJump?,
    onJump: (Boolean) -> Unit, feedback: (String?) -> Unit,
) {
    val activity = LocalActivity.current
    val window = activity?.window
    val volume by vm.deviceVolume.state.collectAsStateSafe()
    DisposableEffect(activity) {
        val previous = activity?.volumeControlStream
        activity?.volumeControlStream = AudioManager.STREAM_MUSIC
        onDispose {
            if (activity != null && previous != null) activity.volumeControlStream = previous
        }
    }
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
    val currentToggle by rememberUpdatedState(onToggle)
    val recentJump by rememberUpdatedState(lastJump)
    val hint by rememberUpdatedState(feedback)
    val current by rememberUpdatedState(state)
    var changingVolume by remember { mutableStateOf(false) }
    LaunchedEffect(changingVolume, volume) {
        if (changingVolume) hint("Âm lượng  ${(volume.fraction * 100).roundToInt()}%")
    }
    val taps = Modifier.pointerInput(vm, state.player, state.episode?.id, options.holdSpeed) {
        var holding = false
        fun release() {
            if (holding) {
                holding = false
                vm.holdSpeed(false)
                hint(null)
            }
        }
        coroutineScope {
            // After the first pair, each extra tap on the same side seeks immediately.
            // A new pair must start and end in the same zone.
            var pending: Job? = null
            var first: MovieTapZone? = null
            val timeout = viewConfiguration.doubleTapTimeoutMillis
            try {
                detectTapGestures(
                    onTap = { position ->
                        val zone = movieTapZone(position.x, size.width)
                        val forward = zone == MovieTapZone.RIGHT
                        val repeat = zone != MovieTapZone.CENTER &&
                            recentJump?.continues(forward, SystemClock.uptimeMillis()) == true
                        pending?.cancel()
                        if (repeat || first == zone) {
                            first = null
                            if (zone == MovieTapZone.CENTER) currentToggle() else currentJump(forward)
                        } else {
                            first = zone
                            pending = launch {
                                delay(timeout)
                                first = null
                                currentTap()
                            }
                        }
                    },
                    onLongPress = if (!options.holdSpeed) null else { _ ->
                        if (current.playing) {
                            holding = true
                            vm.holdSpeed(true)
                            hint("Tốc độ 2×")
                        }
                    },
                    onPress = { try { tryAwaitRelease() } finally { release() } },
                )
            } finally {
                pending?.cancel()
                release()
            }
        }
    }
    // One tap detector across the video. Child drags consume only their own vertical gesture.
    Row(modifier.then(taps).semantics {
        contentDescription = "Điều khiển phim"
        onClick("Ẩn hoặc hiện điều khiển") { currentTap(); true }
    }) {
        fun Modifier.levelGesture(left: Boolean) = pointerInput(left, window) {
            var start = 0f
            var travel = 0f
            fun stop() {
                if (!left) changingVolume = false
                hint(null)
            }
            detectVerticalDragGestures(
                onDragStart = {
                    start = if (left) brightness.takeIf { it >= 0f } ?: .5f else volume.fraction
                    if (!left) changingVolume = true
                    travel = 0f
                },
                onDragEnd = { stop() },
                onDragCancel = { stop() },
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
                    vm.deviceVolume.set(level)
                }
            }
        }
        val side = Modifier.weight(.3f).fillMaxHeight()
        Spacer(if (options.brightness) side.levelGesture(true) else side)
        Spacer(Modifier.weight(.4f).fillMaxHeight())
        Spacer(if (options.volume && volume.adjustable) side.levelGesture(false) else side)
    }
}

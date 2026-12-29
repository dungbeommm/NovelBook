package com.novel.book.app.video

import android.media.AudioManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Media volume belongs to the current Android output route, not the ExoPlayer instance. */
internal class VideoDeviceVolume(private val audio: AudioManager?, scope: CoroutineScope) {
    private val stream = AudioManager.STREAM_MUSIC
    private val values = MutableStateFlow(MediaLevel())
    val state = values.asStateFlow()
    private sealed interface Command {
        data class Set(val fraction: Float) : Command
        data object ToggleMute : Command
    }
    private val changes = Channel<Command>(Channel.CONFLATED)

    init {
        // Android exposes no public per-stream change listener on all supported versions.
        // Read back hardware keys and route changes only while the stage is observing.
        scope.launch(Dispatchers.IO) {
            values.subscriptionCount.map { it > 0 }.distinctUntilChanged().collectLatest { observing ->
                if (!observing) {
                    changes.tryReceive()
                    return@collectLatest
                }
                values.value = readLevel()
                while (isActive) {
                    val command = withTimeoutOrNull(300L) { changes.receive() }
                    if (command != null) applyCommand(command)
                    values.value = readLevel()
                }
            }
        }
    }

    fun set(fraction: Float) {
        if (state.value.adjustable && fraction.isFinite()) changes.trySend(Command.Set(fraction))
    }

    fun toggleMute() {
        if (state.value.adjustable) changes.trySend(Command.ToggleMute)
    }

    private fun readLevel(): MediaLevel {
        val manager = audio ?: return MediaLevel()
        return try {
            val min = if (Build.VERSION.SDK_INT >= 28) manager.getStreamMinVolume(stream) else 0
            MediaLevel(min, manager.getStreamMaxVolume(stream), manager.getStreamVolume(stream),
                manager.isStreamMute(stream), manager.isVolumeFixed)
        } catch (_: RuntimeException) {
            MediaLevel()
        }
    }

    private fun applyCommand(command: Command) {
        val manager = audio ?: return
        val actual = readLevel()
        if (!actual.adjustable) return
        try {
            when (command) {
                is Command.Set -> {
                    val index = actual.indexFor(command.fraction)
                    if (index != actual.index || actual.muted && index > actual.minimum) {
                        manager.setStreamVolume(stream, index, 0)
                    }
                }
                Command.ToggleMute -> {
                    val direction = if (actual.silent) AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE
                    manager.adjustStreamVolume(stream, direction, 0)
                    // Android restores its own last audible level. At a true zero, start
                    // at the first audible step instead of guessing a previous route's gain.
                    if (actual.silent && manager.getStreamVolume(stream) <= actual.minimum &&
                        !manager.isStreamMute(stream)) {
                        manager.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, 0)
                    }
                }
            }
        } catch (_: RuntimeException) {
            // A policy change or disconnected route can reject a write. Read back the real level.
        }
    }
}

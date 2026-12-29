package com.novel.book.app.video

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Playback preferences survive episode, route and Activity changes. Only the playback
 * ViewModel initializes this store. No disk or preference reads on the Compose thread. */
internal class VideoGestureSettings(app: Application, scope: CoroutineScope) {
    private val options = MutableStateFlow(VideoGestureOptions())
    val state = options.asStateFlow()
    private val changes = Channel<(VideoGestureOptions) -> VideoGestureOptions>(Channel.UNLIMITED)

    init {
        scope.launch(Dispatchers.IO) {
            val prefs = runCatching { app.getSharedPreferences("video_gestures", Context.MODE_PRIVATE) }.getOrNull()
            if (prefs != null) {
                options.value = runCatching {
                    VideoGestureOptions(
                        prefs.getBoolean("brightness", true),
                        prefs.getBoolean("volume", true),
                        prefs.getBoolean("hold_speed", true),
                        prefs.getBoolean("auto_pip", false),
                        prefs.getBoolean("always_fullscreen", false),
                        prefs.getBoolean("auto_landscape", false),
                    )
                }.getOrDefault(VideoGestureOptions())
            }
            for (change in changes) {
                val updated = change(options.value)
                options.value = updated
                runCatching {
                    prefs?.edit()?.putBoolean("brightness", updated.brightness)
                        ?.putBoolean("volume", updated.volume)
                        ?.putBoolean("hold_speed", updated.holdSpeed)
                        ?.putBoolean("auto_pip", updated.autoPip)
                        ?.putBoolean("always_fullscreen", updated.alwaysFullscreen)
                        ?.putBoolean("auto_landscape", updated.autoLandscape)?.apply()
                }
            }
        }
    }

    fun autoLandscape(enabled: Boolean) { changes.trySend { it.copy(autoLandscape = enabled) } }
    fun alwaysFullscreen(enabled: Boolean) { changes.trySend { it.copy(alwaysFullscreen = enabled) } }
    fun autoPip(enabled: Boolean) { changes.trySend { it.copy(autoPip = enabled) } }
    fun brightness(enabled: Boolean) { changes.trySend { it.copy(brightness = enabled) } }
    fun volume(enabled: Boolean) { changes.trySend { it.copy(volume = enabled) } }
    fun holdSpeed(enabled: Boolean) { changes.trySend { it.copy(holdSpeed = enabled) } }
}

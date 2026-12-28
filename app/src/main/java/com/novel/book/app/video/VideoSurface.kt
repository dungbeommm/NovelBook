package com.novel.book.app.video

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/** The engine belongs to VideoViewModel. Expanded and compact hosts may
 * attach a surface, but neither creates/prepares/releases that engine. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class VideoSurfaceHost {
    var view by mutableStateOf<PlayerView?>(null)
        private set
    private data class Frame(val key: String, val image: ImageBitmap)
    private var frame by mutableStateOf<Frame?>(null)

    fun frameFor(key: String): ImageBitmap? = frame?.takeIf { it.key == key }?.image
    fun cacheFrame(key: String, image: ImageBitmap) { frame = Frame(key, image) }
    fun clearFrame() { frame = null }

    fun attach(target: PlayerView, player: Player?) {
        val previous = view
        if (previous === target) {
            if (target.player !== player) target.player = player
            return
        }
        // Attach the new surface before detaching the old one when possible.
        if (player != null && previous?.player === player) {
            PlayerView.switchTargetView(player, previous, target)
        } else {
            previous?.player = null
            target.player = player
        }
        view = target
    }

    fun detach(target: PlayerView) {
        target.player = null
        if (view === target) view = null
    }
}

@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun VideoPlayerSurface(host: VideoSurfaceHost, player: Player?, modifier: Modifier) {
    AndroidView(
        factory = { context: Context ->
            PlayerView(context).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                isClickable = false
                isFocusable = false
            }
        },
        update = { host.attach(it, player) },
        onRelease = { host.detach(it) },
        modifier = modifier,
    )
}

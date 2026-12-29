package com.novel.book.app.video

import android.content.Context
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.novel.book.app.R

/** The engine belongs to VideoViewModel. Expanded and compact hosts may
 * attach a surface, but neither creates/prepares/releases that engine. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class VideoSurfaceHost {
    var view by mutableStateOf<PlayerView?>(null)
        private set
    private var renderedView by mutableStateOf<PlayerView?>(null)
    private var listenedPlayer: Player? = null
    private var firstFrameListener: Player.Listener? = null
    fun rendered(target: PlayerView?): Boolean = target != null && renderedView === target
    private fun removeFrameListener() {
        firstFrameListener?.let { listenedPlayer?.removeListener(it) }
        firstFrameListener = null
        listenedPlayer = null
    }
    private data class Frame(val key: String, val image: ImageBitmap)
    private var frame by mutableStateOf<Frame?>(null)

    fun frameFor(key: String): ImageBitmap? = frame?.takeIf { it.key == key }?.image
    fun cacheFrame(key: String, image: ImageBitmap) { frame = Frame(key, image) }
    fun clearFrame() { frame = null }

    fun attach(target: PlayerView, player: Player?) {
        val previous = view
        if (previous === target && target.player === player) return
        removeFrameListener()
        renderedView = null
        view = target
        if (player != null) {
            val listener = object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    if (view === target && target.player === player) renderedView = target
                }
            }
            listenedPlayer = player
            firstFrameListener = listener
            player.addListener(listener)
        }
        // Attach the new surface before detaching the old one when possible.
        if (player != null && previous !== target && previous?.player === player) {
            PlayerView.switchTargetView(player, previous, target)
        } else {
            if (previous !== target) previous?.player = null
            target.player = player
        }
    }

    fun detach(target: PlayerView) {
        if (view === target) {
            removeFrameListener()
            renderedView = null
            view = null
        }
        target.player = null
    }

}

@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun VideoPlayerSurface(
    host: VideoSurfaceHost, player: Player?, modifier: Modifier,
    mini: Boolean = false,
    placeholder: (@Composable BoxScope.() -> Unit)? = null,
) {
    var target by remember { mutableStateOf<PlayerView?>(null) }
    Box(modifier) {
        AndroidView(
            factory = { context: Context ->
                // Only the dock must composite with clipped, animated glass layers.
                // Full screen and PiP keep Media3's default SurfaceView.
                val playerView = if (mini) {
                    LayoutInflater.from(context).inflate(
                        R.layout.video_mini_player, FrameLayout(context), false,
                    ) as PlayerView
                } else PlayerView(context)
                playerView.apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    isClickable = false
                    isFocusable = false
                    target = this
                }
            },
            update = { host.attach(it, player) },
            onRelease = { host.detach(it) },
            modifier = Modifier.matchParentSize(),
        )
        // Hold the exact cached frame/cover until this target actually renders.
        // A paused stream can safely retain the snapshot until playback resumes.
        if (!host.rendered(target)) placeholder?.invoke(this)
    }
}

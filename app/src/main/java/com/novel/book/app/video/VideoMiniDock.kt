package com.novel.book.app.video

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderIconButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPlayPauseButton
import com.novel.book.app.presentation.components.miniPlayerHeight
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Reuse the audio player's vertical drag conventions: up expands, down
 * pauses and hides. This is separate from long-press positioning of the dock. */
@Composable
internal fun Modifier.videoDockSwipe(
    enabled: Boolean, onOpen: (() -> Unit)? = null, onHide: (() -> Unit)? = null,
): Modifier {
    val density = LocalDensity.current
    val threshold = with(density) { 32.dp.toPx() }
    val flickDistance = with(density) { 10.dp.toPx() }
    val flickSpeed = with(density) { 600.dp.toPx() }
    var distance by remember { mutableFloatStateOf(0f) }
    return draggable(
        state = rememberDraggableState { distance += it },
        orientation = Orientation.Vertical,
        enabled = enabled,
        onDragStarted = { distance = 0f },
        onDragStopped = { velocity ->
            if (enabled) when (videoMiniSwipe(distance, velocity, threshold, flickDistance, flickSpeed)) {
                VideoMiniSwipe.OPEN -> onOpen?.invoke()
                VideoMiniSwipe.HIDE -> onHide?.invoke()
                VideoMiniSwipe.NONE -> Unit
            }
            distance = 0f
        },
    )
}

/** Native mini-player content using the existing reading dock's artwork,
 * typography, icon controls, touch sizes and compact layout. Its outer
 * card/toolbar and position come from NbFloatingDock/ReaderFloatingMiniPlayer. */
@Composable
internal fun VideoMiniDock(
    vm: VideoViewModel, state: VideoState, ui: UiState, host: VideoSurfaceHost,
    wide: Boolean, compact: Boolean, interactive: Boolean,
) {
    val film = state.film ?: return
    val episode = state.episode ?: return
    val colors = MiuixTheme.colorScheme
    val height = miniPlayerHeight(wide)
    // Match the audio artwork height and allow only the extra width of a 16:9 frame.
    // Together with the native 8.dp vertical inset this fits the shared dock shell.
    val artHeight = if (compact) (if (wide) 36.dp else 30.dp) else (if (wide) 44.dp else 36.dp)
    val artWidth = artHeight * (16f / 9f)
    val artwork: @Composable () -> Unit = {
        Box(Modifier.size(width = artWidth, height = artHeight).clip(RoundedCornerShape(if (compact) 8.dp else 6.dp)),
            contentAlignment = Alignment.Center) {
            if (state.player != null && state.error == null) {
                VideoPlayerSurface(host, state.player, Modifier.matchParentSize())
            }
            if (state.player == null || state.error != null || state.waiting) {
                VideoCover(
                    film.title,
                    Modifier.matchParentSize().background(colors.surfaceContainer),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
    val playPause: @Composable () -> Unit = {
        if (state.error != null) {
            ReaderIconButton(onClick = vm::retry, enabled = interactive, minWidth = 44.dp, minHeight = 44.dp) {
                Icon(ReaderIcons.Refresh, "Thử lại", Modifier.size(22.dp), tint = colors.onSurfaceContainer)
            }
        } else {
            ReaderPlayPauseButton(
                playing = state.playing, buffering = state.waiting, smooth = ui.smoothAnimations,
                size = 44.dp, iconSize = if (compact) 22.dp else 24.dp,
                tint = colors.onSurfaceContainer, enabled = interactive,
                onClick = vm::toggle,
            )
        }
    }
    val hide: @Composable () -> Unit = {
        ReaderIconButton(onClick = vm::hideMiniPlayer, enabled = interactive,
            minWidth = 44.dp, minHeight = 44.dp) {
            Icon(ReaderIcons.Close1, "Tạm dừng và ẩn phim", Modifier.size(22.dp), tint = colors.onSurfaceContainer)
        }
    }

    if (compact) {
        Row(Modifier.fillMaxWidth().heightIn(min = height)
            .videoDockSwipe(interactive, vm::expand, vm::hideMiniPlayer).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ReaderIconButton(onClick = vm::expand, enabled = interactive, minWidth = 44.dp, minHeight = 44.dp) {
                artwork()
            }
            playPause()
            hide()
        }
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = height)
            .videoDockSwipe(interactive, vm::expand, vm::hideMiniPlayer)
            .padding(start = if (wide) 16.dp else 12.dp, end = if (wide) 10.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f)
                .clickable(enabled = interactive, onClickLabel = "Mở trình phát phim", onClick = vm::expand)
                .padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                artwork()
                Column(Modifier.weight(1f)) {
                    Text(film.title.name, style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceContainer, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (state.error != null) "Không phát được phim" else episode.name,
                        style = MiuixTheme.textStyles.footnote1, color = colors.onSurfaceContainer.copy(alpha = 0.74f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            playPause()
            hide()
        }
    }
}

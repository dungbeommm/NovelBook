package com.novel.book.app.video

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.components.ReaderIconButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPlayPauseButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
    val height = if (wide) 64.dp else 52.dp
    val artSize = if (compact) (if (wide) 36.dp else 30.dp) else (if (wide) 44.dp else 36.dp)
    val artwork: @Composable () -> Unit = {
        Box(Modifier.size(artSize).clip(RoundedCornerShape(if (compact) 8.dp else 6.dp)),
            contentAlignment = Alignment.Center) {
            if (state.player != null && state.error == null) {
                VideoPlayerSurface(host, state.player, Modifier.matchParentSize())
            }
            if (state.player == null || state.error != null || state.waiting) {
                if (film.title.coverUrl.isNotBlank()) {
                    VideoCover(film.title, Modifier.matchParentSize())
                } else {
                    Icon(ReaderIcons.Movie, "Phim", Modifier.size(24.dp), tint = colors.onSurfaceContainer)
                }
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
        Row(Modifier.fillMaxWidth().heightIn(min = height).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ReaderIconButton(onClick = vm::expand, enabled = interactive, minWidth = 44.dp, minHeight = 44.dp) {
                artwork()
            }
            playPause()
            hide()
        }
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = height)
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

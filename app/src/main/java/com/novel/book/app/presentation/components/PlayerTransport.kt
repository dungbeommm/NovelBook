// Controls adapted from Melox PlayerDetails.kt and PlayerTrackSkipButton.kt @ 7bb07d1 (GPL-3.0).
package com.novel.book.app.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.scale
import com.novel.book.app.presentation.melox.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.R
import com.novel.book.app.presentation.motion.Motion
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults

@Composable
internal fun ReaderPlayPauseButton(
    playing: Boolean,
    buffering: Boolean,
    smooth: Boolean,
    size: Dp,
    iconSize: Dp,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    TransportButton(size, smooth, enabled = enabled, onClick = onClick) {
        ReaderPlayPauseIcon(playing, buffering, smooth, iconSize, tint, describeAction = true)
    }
}

@Composable
internal fun ReaderPlayPauseIcon(
    playing: Boolean,
    buffering: Boolean,
    smooth: Boolean,
    iconSize: Dp,
    tint: Color,
    describeAction: Boolean = false,
) {
    if (buffering) {
        CircularProgressIndicator(
            modifier = Modifier.size((iconSize * 0.75f).coerceAtMost(28.dp)),
            strokeWidth = 2.dp,
            colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = tint),
        )
    } else {
        AnimatedContent(
            targetState = playing,
            transitionSpec = { if (smooth) playerControlIconTransition() else Motion.playPauseIconTransition(false) },
            label = "playerPlayPause",
        ) { isPlaying ->
            Icon(
                if (isPlaying) ReaderIcons.MusicPause else ReaderIcons.MusicPlay,
                if (describeAction) if (isPlaying) "Tạm dừng" else "Phát" else null,
                tint = tint,
                modifier = Modifier.size(iconSize).scale(playPauseVisualScale(isPlaying)),
            )
        }
    }
}

internal class SkipFeedback {
    val back = TrackSkipIconMotion()
    val forward = TrackSkipIconMotion()
    class Request(val previous: Boolean, val before: Any?)
    var pending by mutableStateOf<Request?>(null)
    var backJob: Job? = null
    var forwardJob: Job? = null

    fun click(previous: Boolean, before: Any?, action: () -> Unit): () -> Unit = {
        pending = Request(previous, before)
        action()
    }
}

// Commands may be ignored by the media controller. Wait for the committed item.
@Composable
internal fun rememberSkipFeedback(item: Any?, smooth: Boolean, ready: Boolean = true, failed: Boolean = false): SkipFeedback {
    val state = remember(smooth) { SkipFeedback() }
    val scope = rememberCoroutineScope()
    val request = state.pending
    androidx.compose.runtime.DisposableEffect(state) {
        onDispose {
            state.backJob?.cancel()
            state.forwardJob?.cancel()
        }
    }
    LaunchedEffect(request) {
        if (request != null) {
            delay(5000)
            if (state.pending === request) state.pending = null
        }
    }
    LaunchedEffect(request, item, ready, failed) {
        if (request == null) return@LaunchedEffect
        if (!smooth || failed) state.pending = null
        else if (ready && item != null && item != request.before) {
            state.pending = null
            if (request.previous) {
                state.backJob?.cancel()
                state.backJob = scope.launch { state.back.play() }
            } else {
                state.forwardJob?.cancel()
                state.forwardJob = scope.launch { state.forward.play() }
            }
        }
    }
    return state
}

@Composable
internal fun ReaderChapterSkipIcon(
    previous: Boolean,
    size: Dp,
    tint: Color,
    contentDescription: String? = null,
    feedback: SkipFeedback? = null,
) {
    val bar = if (previous) R.drawable.melox_player_previous_bar else R.drawable.melox_player_next_bar
    val triangle = if (previous) R.drawable.melox_player_previous_triangle else R.drawable.melox_player_next_triangle
    val motion = if (previous) feedback?.back else feedback?.forward
    val direction = if (previous) -1f else 1f
    Box(Modifier.size(size).graphicsLayer {
        scaleX = TRACK_SKIP_VISUAL_SCALE * (motion?.scale?.value ?: 1f)
        scaleY = scaleX
    }) {
        Icon(painterResource(triangle), contentDescription, Modifier.fillMaxSize().graphicsLayer {
            translationX = direction * TRACK_SKIP_TRIANGLE_TRAVEL * this.size.width / 24f * (motion?.triangle?.value ?: 0f)
        }, tint)
        Icon(painterResource(bar), null, Modifier.fillMaxSize().graphicsLayer {
            scaleY = motion?.barHeight?.value ?: 1f
            translationX = direction * TRACK_SKIP_BAR_TRAVEL * this.size.width / 24f * (motion?.bar?.value ?: 0f)
        }, tint)
    }
}

@Composable
internal fun TransportButton(
    size: Dp,
    smooth: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val press = rememberPlayerControlPressFeedback(smooth && enabled)
    Box(
        Modifier.size(size).then(press.modifier).clip(CircleShape).clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer {
                scaleX = if (smooth) press.scale.value else 1f
                scaleY = if (smooth) press.scale.value else 1f
            },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

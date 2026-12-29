package com.novel.book.app.video

import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.readerBounds
import com.novel.book.app.presentation.components.ReaderIconButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPlayPauseButton
import com.novel.book.app.presentation.components.ReaderSessionMiniPlayer
import com.novel.book.app.presentation.components.miniPlayerSwipeUp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The full stage yields to brightness/volume and timeline drags consumed by children. */
@Composable
internal fun Modifier.videoDockSwipe(
    enabled: Boolean, onMinimize: () -> Unit,
    snapshot: () -> androidx.compose.ui.graphics.ImageBitmap?,
): Modifier {
    val reveal = LocalVideoReveal.current
    val scope = rememberCoroutineScope()
    val minimize by rememberUpdatedState(onMinimize)
    val frame by rememberUpdatedState(snapshot)
    var settlingJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(reveal) {
        onDispose {
            settlingJob?.cancel()
            if (reveal?.mode == VideoRevealMode.MINIMIZE) reveal.reset()
        }
    }
    return pointerInput(enabled, reveal) {
        if (!enabled) return@pointerInput
        var distance = 0f
        val velocity = VelocityTracker()
        fun finish(cancel: Boolean) {
            val speed = if (cancel) 0f else velocity.calculateVelocity().y
            val commit = !cancel && videoMiniSwipe(distance, speed, 42.dp.toPx(), 12.dp.toPx(),
                600.dp.toPx(), expanded = true) == VideoMiniSwipe.MINIMIZE
            settlingJob = scope.launch {
                if (reveal != null) reveal.finish(commit, speed, minimize)
                else if (commit) minimize()
            }
            distance = 0f
        }
        detectVerticalDragGestures(
            onDragStart = {
                settlingJob?.cancel()
                reveal?.reset()
                distance = 0f
                velocity.resetTracking()
            },
            onDragCancel = { finish(cancel = true) },
            onDragEnd = { finish(cancel = false) },
        ) { change, delta ->
            change.consume()
            velocity.addPosition(change.uptimeMillis, change.position)
            distance = (distance + delta).coerceAtLeast(0f)
            if (distance > 0f || reveal?.mode != null) {
                reveal?.update(VideoRevealMode.MINIMIZE, distance, frame())
            }
        }
    }
}

/** Native mini-player content using the existing reading dock's artwork,
 * typography, icon controls, touch sizes and compact layout. Its outer
 * card/toolbar and position come from NbFloatingDock/ReaderFloatingMiniPlayer. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun VideoMiniDock(
    vm: VideoViewModel, state: VideoState, ui: UiState, host: VideoSurfaceHost,
    wide: Boolean, compact: Boolean, interactive: Boolean, openEpisodes: () -> Unit,
) {
    val film = state.film ?: return
    val episode = state.episode ?: return
    val colors = MiuixTheme.colorScheme
    val reveal = LocalVideoReveal.current
    val scope = rememberCoroutineScope()
    val frameKey = videoFrameKey(state)
    var settle by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(reveal) {
        onDispose {
            settle?.cancel()
            if (reveal?.mode == VideoRevealMode.OPEN) reveal.reset()
        }
    }
    val openAnimated = {
        if (reveal == null) vm.expand()
        else if (reveal.mode == null) {
            reveal.update(VideoRevealMode.OPEN, 0f, host.frameFor(frameKey))
            settle = scope.launch { reveal.finish(true, 0f, vm::expand) }
        }
        Unit
    }
    val currentView = host.view
    val morph = reveal?.morphing == true
    // Capture once for the reveal if this episode has no cached frame.
    // Wait for the new target instead of copying an empty surface during attach.
    val rendered = host.rendered(currentView)
    LaunchedEffect(currentView, frameKey, state.waiting, state.player, morph, rendered) {
        if (morph || !rendered || state.waiting || state.player == null || host.frameFor(frameKey) != null) {
            return@LaunchedEffect
        }
        val texture = currentView?.videoSurfaceView as? TextureView ?: return@LaunchedEffect
        val image = withTimeoutOrNull(500) { copyMiniFrame(texture) } ?: return@LaunchedEffect
        if (host.rendered(currentView) && host.frameFor(frameKey) == null) host.cacheFrame(frameKey, image)
    }
    ReaderSessionMiniPlayer(
        sessionKey = "${state.source}/${film.title.id}",
        title = film.title.name, subtitle = if (state.error != null) "Không phát được phim" else episode.name,
        wide = wide, compact = compact, interactive = interactive && !morph, smooth = ui.smoothAnimations,
        openLabel = "Mở trình phát phim", open = openAnimated,
        previous = { vm.play(state.index - 1) }, next = { vm.play(state.index + 1) },
        canGoBack = state.index > 0, canGoForward = state.index < film.episodes.lastIndex,
        listLabel = "Danh sách tập", previousLabel = "Tập trước", nextLabel = "Tập sau", openList = openEpisodes, listEnabled = film.episodes.isNotEmpty(),
        // Keep the gesture receiver enabled throughout an opening drag, even
        // though the other mini controls are inactive while the hero owns it.
        revealModifier = Modifier.onGloballyPositioned {
            if (reveal?.mode != VideoRevealMode.OPEN) reveal?.dock = it.readerBounds()
        }.miniPlayerSwipeUp(
            enabled = interactive,
            onStart = { settle?.cancel(); reveal?.reset() },
            onDistance = { distance ->
                if (distance > 0f || reveal?.mode == VideoRevealMode.OPEN) {
                    reveal?.update(VideoRevealMode.OPEN, distance, host.frameFor(frameKey))
                }
            },
            onRelease = { open, velocity ->
                if (reveal == null) {
                    if (open) vm.expand()
                } else settle = scope.launch { reveal.finish(open, -velocity, vm::expand) }
            },
        ),
        artwork = { modifier, height, corner ->
            // Compact native audio has four controls. Fit the wide video frame
            // inside the same first slot rather than widening the dock.
            val width = (height * (16f / 9f)).let { if (compact && !wide) it.coerceAtMost(44.dp) else it }
            val artHeight = width / (16f / 9f)
            Box(Modifier.size(width = width, height = artHeight).onGloballyPositioned {
                if (reveal?.mode != VideoRevealMode.OPEN) reveal?.artwork = it.readerBounds()
            }.then(modifier).clip(RoundedCornerShape(corner)), contentAlignment = Alignment.Center) {
                // The stage paints the only moving frame while morphing. This
                // mounted shell records the destination geometry, not another image.
                if (!morph) {
                    val placeholder: @Composable BoxScope.() -> Unit = {
                        val snapshot = host.frameFor(frameKey)
                        if (snapshot != null) Image(snapshot, null, Modifier.matchParentSize(), contentScale = ContentScale.Fit)
                        else VideoCover(film.title, Modifier.matchParentSize().background(colors.surfaceContainer), contentScale = ContentScale.Fit)
                    }
                    if (state.player != null && state.error == null) {
                        VideoPlayerSurface(host, state.player, Modifier.matchParentSize(), mini = true, placeholder = placeholder)
                    } else placeholder()
                }
            }
        },
        mainAction = { iconSize ->
            Box(Modifier.onGloballyPositioned {
                if (reveal?.mode != VideoRevealMode.OPEN) reveal?.playButton = it.readerBounds()
            }) {
                if (state.error != null) {
                    ReaderIconButton(onClick = vm::retry, enabled = interactive && !morph, minWidth = 44.dp, minHeight = 44.dp) {
                        Icon(ReaderIcons.Refresh, "Thử lại", Modifier.size(22.dp), tint = colors.onSurfaceContainer)
                    }
                } else ReaderPlayPauseButton(playing = state.playing, buffering = state.waiting,
                    smooth = ui.smoothAnimations, size = 44.dp, iconSize = iconSize,
                    tint = colors.onSurfaceContainer, enabled = interactive && !morph, onClick = vm::toggle)
            }
        },
    )
}

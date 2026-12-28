package com.novel.book.app.video

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.readerBounds
import com.novel.book.app.presentation.components.ReaderIconButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPlayPauseButton
import com.novel.book.app.presentation.components.miniPlayerHeight
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import android.view.SurfaceView
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Reuse the audio player's vertical drag conventions: up expands, down
 * pauses and hides. This is separate from long-press positioning of the dock. */
@Composable
internal fun Modifier.videoDockSwipe(
    enabled: Boolean, onOpen: (() -> Unit)? = null, onHide: (() -> Unit)? = null,
    snapshot: (() -> androidx.compose.ui.graphics.ImageBitmap?)? = null,
): Modifier {
    val reveal = LocalVideoReveal.current
    val scope = rememberCoroutineScope()
    val open by rememberUpdatedState(onOpen)
    val hide by rememberUpdatedState(onHide)
    val frame by rememberUpdatedState(snapshot)
    val stage = onOpen == null
    val density = LocalDensity.current
    val threshold = with(density) { (if (stage) 42.dp else 32.dp).toPx() }
    val flickDistance = with(density) { (if (stage) 12.dp else 10.dp).toPx() }
    val flickSpeed = with(density) { 600.dp.toPx() }
    val hideTravel = with(density) { 84.dp.toPx() }
    var settlingJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(reveal) {
        onDispose {
            settlingJob?.cancel()
            reveal?.reset()
        }
    }
    return (if (stage) this else onGloballyPositioned { if (reveal?.mode == null) reveal?.dock = it.readerBounds() })
        .pointerInput(enabled, stage, reveal, threshold, flickDistance, flickSpeed, hideTravel) {
            if (!enabled) return@pointerInput
            var distance = 0f
            var direction = 0
            val velocity = VelocityTracker()
            fun finish(cancel: Boolean) {
                val speed = if (cancel) 0f else velocity.calculateVelocity().y
                val action = if (cancel) VideoMiniSwipe.NONE
                    else videoMiniSwipe(distance, speed, threshold, flickDistance, flickSpeed)
                val commit = when (action) {
                    VideoMiniSwipe.OPEN -> !stage && open != null
                    VideoMiniSwipe.HIDE -> hide != null
                    VideoMiniSwipe.NONE -> false
                }
                val callback = when (action) {
                    VideoMiniSwipe.OPEN -> open
                    VideoMiniSwipe.HIDE -> hide
                    VideoMiniSwipe.NONE -> null
                }
                val towardEnd = if (!stage && direction < 0) -speed else speed
                settlingJob = scope.launch {
                    if (reveal != null) reveal.finish(commit, towardEnd, hideTravel) { callback?.invoke() }
                    else if (commit) callback?.invoke()
                }
                distance = 0f
            }
            detectVerticalDragGestures(
                onDragStart = {
                    settlingJob?.cancel()
                    reveal?.reset()
                    distance = 0f
                    direction = if (stage) 1 else 0
                    velocity.resetTracking()
                },
                onDragCancel = { finish(cancel = true) },
                onDragEnd = { finish(cancel = false) },
                onVerticalDrag = { change, delta ->
                    change.consume()
                    velocity.addPosition(change.uptimeMillis, change.position)
                    if (direction == 0 && delta != 0f) direction = if (delta < 0f) -1 else 1
                    distance = if (direction < 0) (distance + delta).coerceAtMost(0f) else (distance + delta).coerceAtLeast(0f)
                    if (distance == 0f && reveal?.mode == null) return@detectVerticalDragGestures
                    val mode = when {
                        stage -> VideoRevealMode.MINIMIZE
                        direction < 0 -> VideoRevealMode.OPEN
                        else -> VideoRevealMode.HIDE
                    }
                    reveal?.update(mode, kotlin.math.abs(distance), hideTravel, frame?.invoke())
                },
            )
        }
}

/** Native mini-player content using the existing reading dock's artwork,
 * typography, icon controls, touch sizes and compact layout. Its outer
 * card/toolbar and position come from NbFloatingDock/ReaderFloatingMiniPlayer. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun VideoMiniDock(
    vm: VideoViewModel, state: VideoState, ui: UiState, host: VideoSurfaceHost,
    wide: Boolean, compact: Boolean, interactive: Boolean,
) {
    val film = state.film ?: return
    val episode = state.episode ?: return
    val colors = MiuixTheme.colorScheme
    val height = miniPlayerHeight(wide)
    val reveal = LocalVideoReveal.current
    val scope = rememberCoroutineScope()
    val hideTravel = with(LocalDensity.current) { 84.dp.toPx() }
    val frameKey = videoFrameKey(state)
    val openAnimated = {
        if (reveal == null) vm.expand()
        else if (reveal.mode == null) {
            reveal.update(VideoRevealMode.OPEN, 0f, hideTravel, host.frameFor(frameKey))
            scope.launch { reveal.finish(true, 0f, hideTravel, vm::expand) }
        }
        Unit
    }
    val currentView = host.view
    val hidePreview = reveal?.mode == VideoRevealMode.HIDE
    // One bounded snapshot for the hero; not a new polling loop.
    LaunchedEffect(currentView, frameKey, state.waiting, state.player, hidePreview) {
        if (hidePreview || state.waiting || state.player == null || host.frameFor(frameKey) != null) return@LaunchedEffect
        val surface = currentView?.videoSurfaceView as? SurfaceView ?: return@LaunchedEffect
        withTimeoutOrNull(500) { copyVideoFrame(surface) }?.let { host.cacheFrame(frameKey, it) }
    }
    // Match the audio artwork height and allow only the extra width of a 16:9 frame.
    // Together with the native 8.dp vertical inset this fits the shared dock shell.
    val artHeight = if (compact) (if (wide) 36.dp else 30.dp) else (if (wide) 44.dp else 36.dp)
    val artWidth = artHeight * (16f / 9f)
    val artwork: @Composable () -> Unit = {
        Box(Modifier.size(width = artWidth, height = artHeight).onGloballyPositioned { if (reveal?.mode == null) reveal?.artwork = it.readerBounds() }.clip(RoundedCornerShape(if (compact) 8.dp else 6.dp)),
            contentAlignment = Alignment.Center) {
            if (!hidePreview && state.player != null && state.error == null) {
                VideoPlayerSurface(host, state.player, Modifier.matchParentSize())
            }
            val snapshot = reveal?.frame
            if (hidePreview && snapshot != null) {
                Image(snapshot, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Fit)
            } else if (hidePreview || state.player == null || state.error != null || state.waiting) {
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
            .videoDockSwipe(interactive, vm::expand, vm::hideMiniPlayer, snapshot = { host.frameFor(frameKey) }).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ReaderIconButton(onClick = openAnimated, enabled = interactive, minWidth = 44.dp, minHeight = 44.dp) {
                artwork()
            }
            playPause()
            hide()
        }
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = height)
            .videoDockSwipe(interactive, vm::expand, vm::hideMiniPlayer, snapshot = { host.frameFor(frameKey) })
            .padding(start = if (wide) 16.dp else 12.dp, end = if (wide) 10.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f)
                .clickable(enabled = interactive, onClickLabel = "Mở trình phát phim", onClick = openAnimated)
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

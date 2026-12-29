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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.readerBounds
import com.novel.book.app.presentation.components.ReaderIconButton
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPlayPauseButton
import com.novel.book.app.presentation.components.ReaderSessionMiniPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Same one-way audio gestures: mini swipe up opens; expanded swipe down minimizes. */
@Composable
internal fun Modifier.videoDockSwipe(
    enabled: Boolean, onOpen: (() -> Unit)? = null, onMinimize: (() -> Unit)? = null,
    snapshot: (() -> androidx.compose.ui.graphics.ImageBitmap?)? = null,
): Modifier {
    val reveal = LocalVideoReveal.current
    val scope = rememberCoroutineScope()
    val open by rememberUpdatedState(onOpen)
    val minimize by rememberUpdatedState(onMinimize)
    val frame by rememberUpdatedState(snapshot)
    val stage = onOpen == null
    val density = LocalDensity.current
    val threshold = with(density) { (if (stage) 42.dp else 32.dp).toPx() }
    val flickDistance = with(density) { (if (stage) 12.dp else 10.dp).toPx() }
    val flickSpeed = with(density) { 600.dp.toPx() }
    var settlingJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(reveal) {
        onDispose {
            settlingJob?.cancel()
            reveal?.reset()
        }
    }
    return (if (stage) this else onGloballyPositioned { if (reveal?.mode != VideoRevealMode.OPEN) reveal?.dock = it.readerBounds() })
        .pointerInput(enabled, stage, reveal, threshold, flickDistance, flickSpeed) {
            if (!enabled) return@pointerInput
            var distance = 0f
            var direction = 0
            val velocity = VelocityTracker()
            fun finish(cancel: Boolean) {
                val speed = if (cancel) 0f else velocity.calculateVelocity().y
                val action = if (cancel) VideoMiniSwipe.NONE
                    else videoMiniSwipe(distance, speed, threshold, flickDistance, flickSpeed, expanded = stage)
                val commit = when (action) {
                    VideoMiniSwipe.OPEN -> !stage && open != null
                    VideoMiniSwipe.MINIMIZE -> stage && minimize != null
                    VideoMiniSwipe.NONE -> false
                }
                val callback = when (action) {
                    VideoMiniSwipe.OPEN -> open
                    VideoMiniSwipe.MINIMIZE -> minimize
                    VideoMiniSwipe.NONE -> null
                }
                val towardEnd = if (!stage) -speed else speed
                settlingJob = scope.launch {
                    if (reveal != null) reveal.finish(commit, towardEnd) { callback?.invoke() }
                    else if (commit) callback?.invoke()
                }
                distance = 0f
            }
            detectVerticalDragGestures(
                onDragStart = {
                    settlingJob?.cancel()
                    reveal?.reset()
                    distance = 0f
                    direction = if (stage) 1 else -1
                    velocity.resetTracking()
                },
                onDragCancel = { finish(cancel = true) },
                onDragEnd = { finish(cancel = false) },
                onVerticalDrag = { change, delta ->
                    change.consume()
                    velocity.addPosition(change.uptimeMillis, change.position)
                    distance = if (direction < 0) (distance + delta).coerceAtMost(0f) else (distance + delta).coerceAtLeast(0f)
                    if (distance == 0f && reveal?.mode == null) return@detectVerticalDragGestures
                    val mode = if (stage) VideoRevealMode.MINIMIZE else VideoRevealMode.OPEN
                    reveal?.update(mode, kotlin.math.abs(distance), frame?.invoke())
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
    wide: Boolean, compact: Boolean, interactive: Boolean, openEpisodes: () -> Unit,
) {
    val film = state.film ?: return
    val episode = state.episode ?: return
    val colors = MiuixTheme.colorScheme
    val reveal = LocalVideoReveal.current
    val scope = rememberCoroutineScope()
    val frameKey = videoFrameKey(state)
    val openAnimated = {
        if (reveal == null) vm.expand()
        else if (reveal.mode == null) {
            reveal.update(VideoRevealMode.OPEN, 0f, host.frameFor(frameKey))
            scope.launch { reveal.finish(true, 0f, vm::expand) }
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
        revealModifier = Modifier.videoDockSwipe(interactive, onOpen = vm::expand, snapshot = { host.frameFor(frameKey) }),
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

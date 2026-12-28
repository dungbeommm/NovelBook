package com.novel.book.app.video

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import com.novel.book.app.model.PlayerBackdropStyle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import com.novel.book.app.presentation.LocalHeaderBackdrop
import com.novel.book.app.presentation.LocalReaderBlurEnabled
import com.novel.book.app.presentation.ReaderGlassHeaderButton
import com.novel.book.app.presentation.ReaderTopAppBar
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.*
import com.novel.book.app.presentation.screens.ReaderDockButton
import com.novel.book.app.presentation.screens.ReaderHudDock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.FitToScreen
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun VideoStage(
    vm: VideoViewModel, state: VideoState, pip: Boolean, full: Boolean, supportsPip: Boolean,
    onBack: () -> Unit, onFullscreen: () -> Unit, onRotate: () -> Unit, onPip: () -> Unit,
    surfaceHost: VideoSurfaceHost,
    artwork: Bitmap?,
    backdropStyle: PlayerBackdropStyle,
    modifier: Modifier = Modifier.fillMaxSize(),
    onMinimize: (() -> Unit)? = null,
) {
    val episode = state.episode ?: return
    val reveal = LocalVideoReveal.current
    val preview = reveal?.morphing == true
    var controls by remember(episode.id) { mutableStateOf(true) }
    var settings by remember { mutableStateOf(false) }
    var pending by remember(episode.id) { mutableStateOf<Float?>(null) }
    val clock by vm.time.collectAsStateSafe()
    LaunchedEffect(controls, state.playing, settings, pending != null, state.waiting, pip) {
        if (controls && !settings && pending == null && state.playing && !state.waiting && !pip) {
            delay(3500)
            controls = false
        }
    }
    val visible = !pip && !settings && (controls || !state.playing || state.error != null)
    // One transition owns both controls. A late/failed copy or a hide request
    // must not switch their glass material to a differently tinted fallback
    // while the header/dock are still animating out.
    val controlsTransition = updateTransition(visible, label = "Video controls")
    val glass = useMiuixGlass() && LocalReaderBlurEnabled.current && isRuntimeShaderSupported()
    val work = videoBackdropWork(
        glass, pip, controlsTransition.currentState, controlsTransition.targetState,
        settings, state.error != null, state.player != null && !state.waiting,
    )
    val view = surfaceHost.view
    val frameKey = videoFrameKey(state)
    val frame = surfaceHost.frameFor(frameKey)
    val scope = rememberCoroutineScope()

    // A paused seek (or layout change) needs one fresh frame. Playing captures
    // update periodically, but no capture is started during an exit or while
    // the video is not ready, the UI is hidden, or the app is in PiP.
    val pausedPosition = if (state.playing) null else clock.position
    LaunchedEffect(work.capture, preview, view, episode.id, state.player, state.stream, state.playing, pausedPosition, full, state.waiting) {
        if (preview || (!work.capture && (pip || full || state.waiting || state.player == null || frame != null))) return@LaunchedEffect
        val surface = view?.videoSurfaceView as? SurfaceView ?: return@LaunchedEffect
        var pausedFailures = 0
        while (true) {
            val next = withTimeoutOrNull(500) { copyVideoFrame(surface) }
            if (next != null) {
                surfaceHost.cacheFrame(frameKey, next)
                if (!state.playing || !work.capture) break
            } else if ((!state.playing || !work.capture) && ++pausedFailures >= 3) break
            delay(250)
        }
    }
    // The normal player shares the app's actual fixed cover backdrop or
    // wallpaper. Fullscreen/PiP deliberately remain black and aspect-FIT.
    // Record precisely that independent background and the small cached frame
    // for the material; the real SurfaceView is a sibling, never copied with controls.
    val cinema = full || pip
    val background = if (cinema) Color.Black else MiuixTheme.colorScheme.surface
    val backdrop = if (glass) rememberLayerBackdrop(backgroundColor = background) else null
    val mediaContainer = Modifier.fillMaxSize().then(
        if (cinema) Modifier else Modifier.safeDrawingPadding().padding(ReaderPageGutter),
    )
    CompositionLocalProvider(LocalHeaderBackdrop provides if (work.render) backdrop else null) {
        Box(modifier.videoStageRevealMotion(reveal).background(background)) {
        Box(
            Modifier.matchParentSize()
                .then(if (work.render && backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .background(background),
        ) {
            if (!cinema) {
                if (artwork != null) {
                    PlayerBackdrop(artwork = artwork, style = backdropStyle, animate = false,
                        flowPlaying = false, modifier = Modifier.matchParentSize())
                } else ReaderWallpaperLayer()
            }
            if (!preview && work.render && backdrop != null) {
                BoxWithConstraints(mediaContainer) {
                    frame?.let {
                        Image(it, contentDescription = null, modifier = videoMediaBounds(cinema, state.videoAspect),
                            contentScale = ContentScale.Fit)
                    }
                }
            }
        }
        if (preview && reveal != null) {
            VideoRevealHero(reveal, state)
        } else BoxWithConstraints(mediaContainer) {
            VideoPlayerSurface(surfaceHost, state.player, videoMediaBounds(cinema, state.videoAspect)) {
                if (frame != null) Image(frame, contentDescription = null, modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Fit)
                else if (!cinema) state.film?.title?.let { VideoCover(it, Modifier.matchParentSize(), contentScale = ContentScale.Fit) }
            }
        }
        if (pip) return@Box
        Box(Modifier.matchParentSize()
            .videoDockSwipe(enabled = !full && !pip && onMinimize != null && reveal?.mode != VideoRevealMode.OPEN, onMinimize = onMinimize, snapshot = { surfaceHost.frameFor(frameKey) })
            .clickable(onClickLabel = "Ẩn hoặc hiện điều khiển") { controls = !controls })
        if (!preview && state.waiting) CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), size = 32.dp)
        if (!preview) state.error?.let { error ->
            ReaderDialog(show = true, title = "Không phát được video", summary = error, onDismissRequest = onBack) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReaderTextButton("Đóng", onBack, Modifier.weight(1f))
                    ReaderTextButton("Thử lại", vm::retry, Modifier.weight(1f))
                }
            }
        }
        controlsTransition.AnimatedVisibility(visible = { it }, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).graphicsLayer { alpha = reveal?.controlAlpha() ?: 1f }) {
            ReaderTopAppBar(
                title = state.film?.title?.name?.takeIf { it.isNotBlank() } ?: "Phim",
                expandable = false,
                navigationIcon = {
                    ReaderGlassHeaderButton(onClick = onBack) { Icon(ReaderIcons.Close1, "Đóng hẳn phim") }
                },
                bottomContent = {
                    Text(videoHeaderEpisodeLabel(state.film?.title?.name.orEmpty(), episode.name, state.index),
                        modifier = Modifier.fillMaxWidth().padding(start = ReaderPageGutter, end = ReaderPageGutter, bottom = 8.dp),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                actions = {
                    onMinimize?.let { minimize ->
                        ReaderGlassHeaderButton(onClick = {
                            if (reveal == null || full || pip) minimize()
                            else if (reveal.mode == null) {
                                reveal.update(VideoRevealMode.MINIMIZE, 0f, frame)
                                scope.launch { reveal.finish(true, 0f, minimize) }
                            }
                        }) { Icon(ReaderIcons.ArrowDown, "Thu gọn trình phát") }
                    }
                    ReaderGlassHeaderButton(onClick = onFullscreen) {
                        Icon(remember(full) {
                            (if (full) MiuixIcons.Symbol.FitToScreen else MiuixIcons.Symbol.FullScreen).toImageVector()
                        }, if (full) "Thu nhỏ" else "Toàn màn hình")
                    }
                },
            )
        }
        controlsTransition.AnimatedVisibility(visible = { it }, modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = reveal?.controlAlpha() ?: 1f },
            enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
            ReaderHudDock {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                    val canSeek = clock.duration > 0 && state.player?.isCurrentMediaItemSeekable == true
                    val fraction = pending ?: if (canSeek) (clock.position.toFloat() / clock.duration).coerceIn(0f, 1f) else 0f
                    Text(timestamp(pending?.let { (it * clock.duration).toLong() } ?: clock.position) +
                        " / " + timestamp(clock.duration), modifier = Modifier.align(Alignment.CenterHorizontally),
                        style = MiuixTheme.textStyles.footnote1)
                    if (canSeek) Slider(
                        value = fraction, onValueChange = { pending = it },
                        onValueChangeFinished = {
                            pending?.let { vm.seek((it * clock.duration).toLong()) }
                            pending = null
                        }, height = 22.dp, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth()) {
                        ReaderDockButton(ReaderIcons.ChevronBackward, "Tập trước", { vm.play(state.index - 1) },
                            Modifier.weight(1f), enabled = state.index > 0)
                        ReaderDockButton(if (state.playing) ReaderIcons.Pause else ReaderIcons.Play,
                            if (state.playing) "Tạm dừng" else "Phát", vm::toggle, Modifier.weight(1f),
                            enabled = state.player != null)
                        ReaderDockButton(ReaderIcons.ChevronForward, "Tập sau", { vm.play(state.index + 1) },
                            Modifier.weight(1f), enabled = state.index < (state.film?.episodes?.lastIndex ?: 0))
                        ReaderDockButton(ReaderIcons.RotateLeft, "Xoay màn hình", onRotate, Modifier.weight(1f))
                        ReaderDockButton(ReaderIcons.Tune, "Tùy chọn phát", { settings = true }, Modifier.weight(1f))
                    }
                }
            }
        }
        if (!preview && settings && state.error == null) ReaderBottomSheet(show = true, onDismissRequest = { settings = false }, title = "Tùy chọn phát") {
            PlayerSheetColumn {
                PlayerSheetCard {
                    if (state.streams.size > 1) ReaderDropdownPreference("Luồng phát", state.streams, state.stream, vm::stream)
                    if (state.video.size > 1) TrackPicker("Chất lượng", "Tự động", state.video, !state.manualVideo) {
                        vm.track(C.TRACK_TYPE_VIDEO, it)
                    }
                    if (state.audio.isNotEmpty()) TrackPicker("Âm thanh", "Mặc định", state.audio) {
                        vm.track(C.TRACK_TYPE_AUDIO, it)
                    }
                    if (state.subtitles.isNotEmpty()) TrackPicker("Phụ đề", "Tắt", state.subtitles) {
                        vm.track(C.TRACK_TYPE_TEXT, it)
                    }
                    val speeds = listOf(.5f, .75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
                    ReaderDropdownPreference("Tốc độ", speeds.map { "$it×" },
                        speeds.indexOf(state.speed).coerceAtLeast(0), { vm.speed(speeds[it]) })
                    SwitchPreference(title = "Tự phát tập tiếp", checked = state.autoNext, onCheckedChange = vm::toggleNext)
                    if (supportsPip && state.player != null) ReaderArrowPreference(title = "Cửa sổ nổi (PiP)",
                        onClick = { settings = false; onPip() })
                }
            }
        }
    }
    }
}

private fun BoxWithConstraintsScope.videoMediaBounds(cinema: Boolean, ratio: Float): Modifier {
    if (cinema) return Modifier.fillMaxSize()
    val (width, height) = fittedVideoSize(maxWidth.value, maxHeight.value, ratio)
    return Modifier.align(Alignment.Center).size(width.dp, height.dp)
}

internal suspend fun copyVideoFrame(surface: SurfaceView): ImageBitmap? {
    if (surface.width <= 0 || surface.height <= 0 || !surface.holder.surface.isValid) return null
    val scale = (384f / maxOf(surface.width, surface.height)).coerceAtMost(1f)
    val bitmap = Bitmap.createBitmap((surface.width * scale).roundToInt().coerceAtLeast(1),
        (surface.height * scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    return suspendCancellableCoroutine { continuation ->
        try {
            PixelCopy.request(surface, bitmap, { result ->
                if (result == PixelCopy.SUCCESS && continuation.isActive) {
                    continuation.resume(bitmap.asImageBitmap())
                } else {
                    bitmap.recycle()
                    if (continuation.isActive) continuation.resume(null)
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: RuntimeException) {
            bitmap.recycle()
            if (continuation.isActive) continuation.resume(null)
        }
    }
}

@Composable
private fun TrackPicker(
    title: String, first: String, items: List<TrackOption>, automatic: Boolean = false,
    select: (TrackOption?) -> Unit,
) {
    ReaderDropdownPreference(title, listOf(first) + items.map { it.label },
        if (automatic) 0 else 1 + items.indexOfFirst { it.selected }, { select(items.getOrNull(it - 1)) })
}

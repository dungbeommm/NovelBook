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
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import com.novel.book.app.model.PlayerBackdropStyle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import com.novel.book.app.presentation.LocalHeaderBackdrop
import com.novel.book.app.presentation.LocalOverlayBackdrop
import com.novel.book.app.presentation.LocalReaderBlurEnabled
import com.novel.book.app.presentation.useMiuixGlass
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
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
    smooth: Boolean,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val episode = state.episode ?: return
    val options by vm.gestureSettings.state.collectAsStateSafe()
    val reveal = LocalVideoReveal.current
    val preview = reveal?.morphing == true
    var controls by remember(episode.id) { mutableStateOf(true) }
    var settings by remember { mutableStateOf(false) }
    var episodes by remember { mutableStateOf(false) }
    var adjusting by remember { mutableStateOf(false) }
    var interaction by remember { mutableIntStateOf(0) }
    var gesture by remember(episode.id, pip) { mutableStateOf<String?>(null) }
    var jumpLabel by remember(episode.id, pip) { mutableStateOf<String?>(null) }
    val touch = { interaction += 1 }
    val jump: (Boolean) -> Unit = { forward ->
        touch()
        jumpLabel = if (!vm.jump(forward)) "Không thể tua luồng này"
            else if (forward) "+10 giây" else "−10 giây"
    }
    LaunchedEffect(interaction, jumpLabel) {
        if (jumpLabel != null) {
            delay(750)
            jumpLabel = null
        }
    }
    LaunchedEffect(pip) {
        if (pip) {
            settings = false
            episodes = false
        }
    }
    val sheet = settings || episodes
    val busy = adjusting || gesture != null || sheet || pip || preview || state.waiting
    LaunchedEffect(controls, state.playing, busy, interaction, episode.id) {
        if (controls && !busy && state.playing) {
            delay(3500)
            controls = false
        }
    }
    val visible = !pip && !sheet && (controls || !state.playing || state.error != null)
    // One transition owns both controls. A late/failed copy or a hide request
    // must not switch their glass material to a differently tinted fallback
    // while the header/dock are still animating out.
    val controlsTransition = updateTransition(visible, label = "Video controls")
    val glass = useMiuixGlass() && LocalReaderBlurEnabled.current && isRuntimeShaderSupported()
    val work = videoBackdropWork(
        glass, pip, controlsTransition.currentState, controlsTransition.targetState,
        sheet, state.error != null, state.player != null && !state.waiting,
    )
    val view = surfaceHost.view
    val frameKey = videoFrameKey(state)
    val frame = surfaceHost.frameFor(frameKey)
    val scope = rememberCoroutineScope()

    // A paused seek (or layout change) needs one fresh frame. Playing captures
    // update periodically, but no capture is started during an exit or while
    // the video is not ready, the UI is hidden, or the app is in PiP.
    val pausedPosition = if (state.playing) null else vm.time.collectAsStateSafe().value.position
    LaunchedEffect(work.capture, preview, view, episode.id, state.player, state.stream, state.playing, pausedPosition, full, state.waiting) {
        if (preview || (!work.capture && (pip || state.waiting || state.player == null || frame != null))) return@LaunchedEffect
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
    // SurfaceView can punch a transparent hole in the window recording. Feed both
    // the sheet and its inner cards from the independent, opaque Compose scene.
    CompositionLocalProvider(
        LocalHeaderBackdrop provides if (work.render) backdrop else null,
        LocalOverlayBackdrop provides if (work.render) backdrop else null,
    ) {
        // Child sliders and side gestures consume their drags first. A downward drag
        // over the center (including the play button) can minimize in either layout.
        Box(modifier.videoStageRevealMotion(reveal).videoDockSwipe(
            enabled = !pip && !sheet && state.error == null && reveal?.mode != VideoRevealMode.OPEN,
            onMinimize = onMinimize, snapshot = { surfaceHost.frameFor(frameKey) },
        )) {
        Box(
            Modifier.matchParentSize()
                .then(if (preview && reveal != null) Modifier.graphicsLayer {
                    // Reveal the real mini labels and controls behind the moving frame.
                    alpha = reveal.sceneAlpha()
                } else Modifier)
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
                        Image(it, contentDescription = null, modifier = videoMediaBounds(cinema, state.videoAspect)
                            .then(if (sheet) Modifier.blur(20.dp) else Modifier),
                            contentScale = ContentScale.Fit)
                    }
                }
                if (sheet) {
                    Spacer(Modifier.matchParentSize().background(MiuixTheme.colorScheme.surface.copy(alpha = .42f)))
                }
            }
        }
        if (preview && reveal != null) {
            VideoRevealHero(reveal, state, full)
        } else BoxWithConstraints(mediaContainer) {
            VideoPlayerSurface(surfaceHost, state.player, videoMediaBounds(cinema, state.videoAspect)) {
                if (frame != null) Image(frame, contentDescription = null, modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Fit)
                else if (!cinema) state.film?.title?.let { VideoCover(it, Modifier.matchParentSize(), contentScale = ContentScale.Fit) }
            }
        }
        if (pip) return@Box
        MovieGestures(
            Modifier.matchParentSize(), vm, state, options,
            onTap = { controls = !controls; touch() }, onJump = jump,
            feedback = { gesture = it },
        )
        if (!preview) state.error?.let { error ->
            ReaderDialog(show = true, title = "Không phát được phim", summary = error, onDismissRequest = onBack) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReaderTextButton("Đóng", onBack, Modifier.weight(1f))
                    ReaderTextButton("Thử lại", vm::retry, Modifier.weight(1f))
                }
            }
        }
        val chrome = Modifier.graphicsLayer { alpha = reveal?.controlAlpha() ?: 1f }
        val adjust: (Boolean) -> Unit = { adjusting = it; touch() }
        val safe = Modifier.safeDrawingPadding().padding(horizontal = ReaderPageGutter, vertical = 10.dp)
        controlsTransition.AnimatedVisibility(visible = { it }, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.matchParentSize().then(chrome)) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                Color.Black.copy(alpha = .34f), Color.Black.copy(alpha = .14f), Color.Black.copy(alpha = .48f),
            ))))
        }
        controlsTransition.AnimatedVisibility(visible = { it }, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).filmControlMotion(reveal, FilmControl.HEADER).then(safe)) {
            MovieHeader(vm, full, onMinimize = {
                if (reveal == null) onMinimize()
                else if (reveal.mode == null) {
                    reveal.update(VideoRevealMode.MINIMIZE, 0f, frame)
                    scope.launch { reveal.finish(true, 0f, onMinimize) }
                }
            }, onPip = onPip.takeIf { supportsPip && state.player != null },
                onFullscreen = onFullscreen, onInteraction = touch, adjusting = adjust)
        }
        if (!state.waiting && state.error == null) {
            controlsTransition.AnimatedVisibility(visible = { it }, enter = fadeIn(), exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center).filmControlMotion(reveal, FilmControl.TRANSPORT)) {
                MovieTransport(state, jump, smooth) { touch(); vm.toggle() }
            }
        } else if (state.waiting && !preview) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), size = 32.dp)
        }
        controlsTransition.AnimatedVisibility(visible = { it },
            modifier = Modifier.align(Alignment.BottomCenter).filmControlMotion(reveal, FilmControl.FOOTER).then(safe),
            enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 }) {
            MovieFooter(vm, state, full, onRotate, onSettings = { settings = true },
                onEpisodes = { episodes = true }, onInteraction = touch, adjusting = adjust)
        }
        (gesture ?: jumpLabel)?.let { label ->
            Text(label, Modifier.align(Alignment.Center).offset(y = (-64).dp)
                .movieGlass(18.dp).padding(horizontal = 16.dp, vertical = 7.dp),
                color = Color.White, style = MiuixTheme.textStyles.footnote1)
        }
        VideoEpisodePicker(state, show = !preview && episodes && state.error == null,
            dismiss = { episodes = false }) { index ->
            if (index != state.index) vm.play(index)
        }
        if (!preview && settings && state.error == null) ReaderBottomSheet(show = true, onDismissRequest = { settings = false }, title = "Tùy chọn phát") {
            PlayerSheetColumn {
                PlayerSheetCard {
                    if (state.streams.size > 1) ReaderDropdownPreference("Luồng phát", state.streams, state.stream, vm::stream)
                    if (state.video.size > 1) TrackPicker("Chất lượng", "Tự động", state.video, !state.manualVideo) {
                        vm.track(C.TRACK_TYPE_VIDEO, it)
                    }
                    if (state.audio.isNotEmpty()) TrackPicker("Rãnh âm thanh", "Mặc định", state.audio) {
                        vm.track(C.TRACK_TYPE_AUDIO, it)
                    }
                    if (state.subtitles.isNotEmpty()) TrackPicker("Phụ đề", "Tắt", state.subtitles) {
                        vm.track(C.TRACK_TYPE_TEXT, it)
                    }
                    val speeds = listOf(.5f, .75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
                    ReaderDropdownPreference("Tốc độ phát", speeds.map { it.toString().removeSuffix(".0") + "×" },
                        speeds.indexOf(state.speed).coerceAtLeast(0), { vm.speed(speeds[it]) })
                    SwitchPreference(title = "Tự phát tập tiếp theo", checked = state.autoNext, onCheckedChange = vm::toggleNext)
                }
                PlayerSheetCard {
                    SwitchPreference(title = "Luôn mở phim toàn màn hình", checked = options.alwaysFullscreen,
                        onCheckedChange = vm.gestureSettings::alwaysFullscreen)
                    if (supportsPip) SwitchPreference(title = "Tự mở cửa sổ nổi (PiP) khi rời ứng dụng",
                        checked = options.autoPip, onCheckedChange = vm.gestureSettings::autoPip)
                }
                PlayerSheetCard {
                    SwitchPreference(title = "Vuốt bên trái để chỉnh độ sáng", checked = options.brightness,
                        onCheckedChange = vm.gestureSettings::brightness)
                    SwitchPreference(title = "Vuốt bên phải để chỉnh âm lượng", checked = options.volume,
                        onCheckedChange = vm.gestureSettings::volume)
                    SwitchPreference(title = "Nhấn giữ để phát 2×", checked = options.holdSpeed,
                        onCheckedChange = vm.gestureSettings::holdSpeed)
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

package com.novel.book.app.video

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.ui.PlayerView
import com.novel.book.app.presentation.ReaderBottomSheet
import com.novel.book.app.presentation.ReaderDialog
import com.novel.book.app.presentation.ReaderDropdownPreference
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.*
import com.novel.book.app.presentation.screens.ReaderDockButton
import com.novel.book.app.presentation.screens.ReaderHudDock
import kotlinx.coroutines.delay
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
) {
    val episode = state.episode ?: return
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
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { context -> PlayerView(context).apply { useController = false } },
            update = { if (it.player !== state.player) it.player = state.player },
            onRelease = { it.player = null },
            modifier = if (full || pip) Modifier.fillMaxSize() else Modifier.fillMaxSize().safeDrawingPadding(),
        )
        if (pip) return@Box
        Box(Modifier.matchParentSize().clickable(onClickLabel = "Ẩn hoặc hiện điều khiển") { controls = !controls })
        if (state.waiting) CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), size = 32.dp)
        state.error?.let { error ->
            ReaderDialog(show = true, title = "Không phát được video", summary = error, onDismissRequest = onBack) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReaderTextButton("Đóng", onBack, Modifier.weight(1f))
                    ReaderTextButton("Thử lại", vm::retry, Modifier.weight(1f))
                }
            }
        }
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)) {
            Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .58f))
                .statusBarsPadding().displayCutoutPadding().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderTextButton("Đóng", onBack, minWidth = 48.dp)
                Text(episode.name, modifier = Modifier.weight(1f), color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MiuixTheme.textStyles.body2)
                ReaderTextButton(if (full) "Thu nhỏ" else "Toàn màn hình", onFullscreen, minWidth = 56.dp)
            }
        }
        AnimatedVisibility(visible = visible, modifier = Modifier.align(Alignment.BottomCenter),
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
        if (settings && state.error == null) ReaderBottomSheet(show = true, onDismissRequest = { settings = false }, title = "Tùy chọn phát") {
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

@Composable
private fun TrackPicker(
    title: String, first: String, items: List<TrackOption>, automatic: Boolean = false,
    select: (TrackOption?) -> Unit,
) {
    ReaderDropdownPreference(title, listOf(first) + items.map { it.label },
        if (automatic) 0 else 1 + items.indexOfFirst { it.selected }, { select(items.getOrNull(it - 1)) })
}

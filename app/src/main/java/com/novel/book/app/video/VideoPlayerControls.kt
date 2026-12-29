package com.novel.book.app.video

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.LocalHeaderBackdrop
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.ReaderIcons
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.FitToScreen
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.SmallWindow
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.symbol.toImageVector

/** The backdrop is sampled from the independent film layer, never from another control. */
@Composable
internal fun Modifier.movieGlass(radius: Dp = 24.dp): Modifier {
    val source = LocalHeaderBackdrop.current
    val lens = if (source != null) Modifier.glassPanel(
        backdrop = source, shape = GlassShape(radius), shadow = null, shading = true,
    ) else Modifier
    return then(lens).clip(CircleShape)
        .background(Color.Black.copy(alpha = if (source == null) 0.56f else 0.35f))
        .border(0.8.dp, Color.White.copy(alpha = 0.32f), CircleShape)
}

@Composable
private fun Control(
    label: String, action: () -> Unit, diameter: Dp = 48.dp,
    enabled: Boolean = true, glass: Boolean = true, content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.09f else 1f, label = "Film button")
    Box(
        Modifier.size(diameter).graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = if (enabled) 1f else 0.42f
        }.then(if (glass) Modifier.movieGlass(diameter / 2) else Modifier)
            .clip(CircleShape)
            .background(if (pressed) Color.White.copy(alpha = .21f) else Color.Transparent)
            .semantics { contentDescription = label }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled,
                role = Role.Button, onClick = action),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun Symbol(icon: ImageVector) = Icon(icon, null, Modifier.size(22.dp), tint = Color.White)

@Composable
internal fun MovieHeader(
    vm: VideoViewModel, state: VideoState, full: Boolean, onClose: () -> Unit, onMinimize: (() -> Unit)?,
    onPip: (() -> Unit)?, onFullscreen: () -> Unit, onInteraction: () -> Unit, adjusting: (Boolean) -> Unit,
) {
    var previous by remember { mutableFloatStateOf(1f) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val available = maxWidth
        val compact = available < 360.dp
        val size = if (compact) 40.dp else 48.dp
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Control("Đóng hẳn phim", onClose, size) { Symbol(ReaderIcons.Close1) }
            Row(Modifier.movieGlass(size / 2)) {
                if (onMinimize != null) Control("Thu gọn trình phát", onMinimize, size, glass = false) {
                    Symbol(ReaderIcons.ArrowDown)
                }
                if (onPip != null) Control("Cửa sổ nổi", onPip, size, glass = false) {
                    Symbol(remember { MiuixIcons.Symbol.SmallWindow.toImageVector() })
                }
                Control(if (full) "Thoát toàn màn hình" else "Toàn màn hình", onFullscreen, size, glass = false) {
                    Symbol(remember(full) {
                        (if (full) MiuixIcons.Symbol.FitToScreen else MiuixIcons.Symbol.FullScreen).toImageVector()
                    })
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.movieGlass(size / 2), verticalAlignment = Alignment.CenterVertically) {
                if (available >= 340.dp) {
                    Spacer(Modifier.width(14.dp))
                    MovieTrack("Âm lượng phim", state.movieVolume, Modifier.width(if (available >= 500.dp) 126.dp else 64.dp),
                        onValue = vm::movieVolume, onFinish = {}, adjusting = adjusting)
                }
                val muted = state.movieVolume == 0f
                Control(if (muted) "Bật âm thanh" else "Tắt âm thanh", {
                    onInteraction()
                    if (!muted) previous = state.movieVolume
                    vm.movieVolume(if (muted) previous else 0f)
                }, size, glass = false) {
                    Symbol(if (muted) ReaderIcons.Speaker else ReaderIcons.VolumeUp)
                    if (muted) Canvas(Modifier.size(24.dp)) {
                        drawLine(Color.White, Offset(2f, 2f), Offset(this.size.width, this.size.height), 2.dp.toPx())
                    }
                }
            }
        }
    }
}

@Composable
internal fun MovieTransport(state: VideoState, onJump: (Boolean) -> Unit, toggle: () -> Unit) {
    val canSeek = state.player?.isCurrentMediaItemSeekable == true
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        JumpButton(false, canSeek, onJump)
        Control(if (state.playing) "Tạm dừng" else "Phát", toggle, 76.dp, enabled = state.player != null) {
            Canvas(Modifier.size(32.dp)) {
                val w = size.width
                val h = size.height
                if (state.playing) {
                    for (x in listOf(.17f, .59f)) drawRoundRect(Color.White, Offset(w * x, h * .06f),
                        Size(w * .24f, h * .88f), CornerRadius(w * .065f))
                } else {
                    val play = Path().apply {
                        moveTo(w * .2f, h * .06f)
                        lineTo(w * .92f, h * .5f)
                        lineTo(w * .2f, h * .94f)
                        close()
                    }
                    drawPath(play, Color.White)
                }
            }
        }
        JumpButton(true, canSeek, onJump)
    }
}

@Composable
private fun JumpButton(forward: Boolean, enabled: Boolean, jump: (Boolean) -> Unit) {
    Control(if (forward) "Tua tới 10 giây" else "Lùi 10 giây", { jump(forward) }, 54.dp, enabled) {
        Canvas(Modifier.size(30.dp).graphicsLayer { scaleX = if (forward) 1f else -1f }) {
            val w = size.width
            val stroke = 2.dp.toPx()
            drawArc(Color.White, -48f, 310f, false, topLeft = Offset(w * .08f, w * .12f),
                size = Size(w * .84f, w * .84f), style = Stroke(stroke, cap = StrokeCap.Round))
            drawPath(Path().apply {
                moveTo(w * .38f, 0f)
                lineTo(w * .61f, w * .105f)
                lineTo(w * .40f, w * .25f)
                close()
            }, Color.White)
        }
        Text("10", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun MovieFooter(
    vm: VideoViewModel, state: VideoState, full: Boolean, onRotate: () -> Unit, onSettings: () -> Unit,
    onEpisodes: () -> Unit, onInteraction: () -> Unit, adjusting: (Boolean) -> Unit,
) {
    val film = state.film
    val index = state.index
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                if (!full && film != null) {
                    Text(film.title.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold, color = Color.White, fontSize = 17.sp)
                    Text(videoHeaderEpisodeLabel(film.title.name, state.episode?.name.orEmpty(), index),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White, fontSize = 13.sp)
                }
            }
            if (film != null && film.episodes.size > 1) {
                Row(Modifier.movieGlass()) {
                    Control("Tập trước", { vm.play(index - 1) }, enabled = index > 0, glass = false) {
                        Symbol(ReaderIcons.PreviousPlayback)
                    }
                    Control("Danh sách tập", onEpisodes, glass = false) { Symbol(ReaderIcons.Playlist) }
                    Control("Tập sau", { vm.play(index + 1) }, enabled = index < film.episodes.lastIndex, glass = false) {
                        Symbol(ReaderIcons.NextPlayback)
                    }
                }
            }
            Control("Xoay màn hình", { onInteraction(); onRotate() }) { Symbol(ReaderIcons.RotateLeft) }
            Control("Tùy chọn phát", onSettings) { Symbol(ReaderIcons.Tune) }
        }
        MovieTimeline(vm, state, adjusting)
    }
}

@Composable
private fun MovieTimeline(vm: VideoViewModel, state: VideoState, adjusting: (Boolean) -> Unit) {
    val clock by vm.time.collectAsStateSafe()
    var pending by remember(state.episode?.id) { mutableStateOf<Float?>(null) }
    val duration = clock.duration
    val current = pending?.let { (it * duration).toLong() } ?: clock.position
    val canSeek = duration > 0 && state.player?.isCurrentMediaItemSeekable == true
    Row(Modifier.fillMaxWidth().movieGlass().padding(horizontal = 16.dp).heightIn(min = 46.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(timestamp(current), fontSize = 12.sp, maxLines = 1, color = Color.White)
        if (canSeek) {
            MovieTrack("Vị trí phát", pending ?: (current.toFloat() / duration), Modifier.weight(1f),
                onValue = { pending = it }, onFinish = { fraction ->
                    pending = null
                    if (fraction != null) vm.seek((duration * fraction).toLong())
                }, adjusting = adjusting)
        } else Spacer(Modifier.weight(1f))
        Text(if (duration > 0) "−" + timestamp(duration - current) else "–:––",
            fontSize = 12.sp, maxLines = 1, color = Color.White)
    }
}

@Composable
private fun MovieTrack(
    label: String, fraction: Float, modifier: Modifier, onValue: (Float) -> Unit,
    onFinish: (Float?) -> Unit, adjusting: (Boolean) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    val height by animateDpAsState(if (dragging) 12.dp else 6.dp, label = "Film scrub")
    val update by rememberUpdatedState(onValue)
    val finish by rememberUpdatedState(onFinish)
    val interaction by rememberUpdatedState(adjusting)
    val value = fraction.coerceIn(0f, 1f)
    Canvas(modifier.height(44.dp).semantics {
        contentDescription = label
        progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
        setProgress {
            val target = it.coerceIn(0f, 1f)
            update(target)
            finish(target)
            true
        }
    }.pointerInput(label) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            dragging = true
            interaction(true)
            var committed: Float? = null
            try {
                val width = size.width.coerceAtLeast(1).toFloat()
                update((down.position.x / width).coerceIn(0f, 1f))
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    val target = (change.position.x / width).coerceIn(0f, 1f)
                    if (change.changedToUp()) {
                        committed = target
                        change.consume()
                        break
                    }
                    change.consume()
                    update(target)
                }
            } finally {
                dragging = false
                interaction(false)
                finish(committed)
            }
        }
    }) {
        val h = height.toPx()
        val start = Offset(0f, (size.height - h) / 2f)
        drawRoundRect(Color.White.copy(alpha = .36f), start, Size(size.width, h), CornerRadius(h / 2))
        drawRoundRect(Color.White, start, Size(size.width * value, h), CornerRadius(h / 2))
    }
}

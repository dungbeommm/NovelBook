package com.novel.book.app.video

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import com.novel.book.app.presentation.components.ReaderChapterSkipIcon
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderPlayPauseIcon
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.FitToScreen
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.SmallWindow
import top.yukonga.miuix.kmp.icon.symbol.VolumeOff
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The backdrop is sampled from the independent film layer, never from another control. */
@Composable
internal fun Modifier.movieGlass(radius: Dp = 24.dp): Modifier {
    val source = LocalHeaderBackdrop.current
    if (source == null) return clip(CircleShape).background(Color.Black.copy(alpha = .56f))
    return glassPanel(
        backdrop = source,
        shape = GlassShape(radius),
        material = GlassTopAppBarDefaults.buttonMaterial(),
        stroke = GlassTopAppBarDefaults.buttonStroke(),
        shading = LocalGlassRenderer.current == GlassRenderer.Miuix,
    ).clip(CircleShape)
}

// Match the toolbar's foreground on frosted surfaces, which can be nearly opaque.
@Composable
internal fun movieInk(): Color =
    if (LocalHeaderBackdrop.current != null && LocalGlassRenderer.current == GlassRenderer.Frosted)
        MiuixTheme.colorScheme.onSurface else Color.White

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
            .background(if (pressed) GlassTopAppBarDefaults.buttonPressedOverlay() else Color.Transparent)
            .semantics { contentDescription = label }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled,
                role = Role.Button, onClick = action),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun Symbol(icon: ImageVector) = Icon(icon, null, Modifier.size(22.dp), tint = movieInk())

@Composable
internal fun MovieHeader(
    vm: VideoViewModel, full: Boolean, portrait: Boolean, onRotate: () -> Unit, onMinimize: () -> Unit,
    onPip: (() -> Unit)?, onFullscreen: () -> Unit, onInteraction: () -> Unit, adjusting: (Boolean) -> Unit,
) {
    val volume by vm.deviceVolume.state.collectAsStateSafe()
    var expanded by remember(portrait, volume.adjustable) { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var interaction by remember { mutableIntStateOf(0) }
    LaunchedEffect(expanded, dragging, interaction) {
        if (expanded && !dragging) {
            delay(2500)
            expanded = false
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val available = maxWidth
        val size = when {
            portrait && available >= 260.dp -> 48.dp
            available < 360.dp -> 40.dp
            else -> 48.dp
        }
        val groupWidth = size * (if (onPip == null) 2 else 3)
        val sliderWidth = if (portrait) (available - size * 2 - 30.dp).coerceIn(0.dp, 156.dp)
            else if (available >= 500.dp) 126.dp else 64.dp
        val canExpand = portrait && volume.adjustable && sliderWidth >= 48.dp
        val showTrack = if (portrait) expanded && canExpand else volume.adjustable && available >= 280.dp
        val fitsBoth = available >= size * 2 + groupWidth + sliderWidth + 36.dp
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Control("Thu gọn trình phát", onMinimize, size) { Symbol(ReaderIcons.Close1) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !portrait || !showTrack || fitsBoth,
                    enter = fadeIn(tween(160)), exit = fadeOut(tween(90)),
                ) {
                    Row(Modifier.movieGlass(size / 2)) {
                        if (onPip != null) Control("Cửa sổ nổi (PiP)", onPip, size, glass = false) {
                            Symbol(remember { MiuixIcons.Symbol.SmallWindow.toImageVector() })
                        }
                        Control(if (full) "Thoát toàn màn hình" else "Toàn màn hình", onFullscreen, size, glass = false) {
                            Symbol(remember(full) {
                                (if (full) MiuixIcons.Symbol.FitToScreen else MiuixIcons.Symbol.FullScreen).toImageVector()
                            })
                        }
                        if (portrait) Control("Xoay màn hình", { onInteraction(); onRotate() }, size, glass = false) {
                            Symbol(ReaderIcons.RotateLeft)
                        }
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.CenterEnd).movieGlass(size / 2),
            verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(
                visible = showTrack,
                enter = expandHorizontally(tween(230), expandFrom = Alignment.End) + fadeIn(),
                exit = shrinkHorizontally(tween(180), shrinkTowards = Alignment.End) + fadeOut(tween(120)),
            ) {
                MovieTrack("Âm lượng thiết bị", volume.fraction,
                    Modifier.padding(start = 14.dp).width(sliderWidth),
                    onValue = vm.deviceVolume::set, onFinish = { it?.let(vm.deviceVolume::set) },
                    adjusting = { dragging = it; adjusting(it) })
            }
            val open = canExpand && !expanded
            val label = when {
                open -> "Chỉnh âm lượng thiết bị"
                volume.silent -> "Bật âm thanh"
                else -> "Tắt âm thanh"
            }
            Control(label, {
                onInteraction()
                interaction++
                if (open) expanded = true else vm.deviceVolume.toggleMute()
            }, size, enabled = volume.adjustable, glass = false) {
                Symbol(if (volume.silent) remember { MiuixIcons.Symbol.VolumeOff.toImageVector() }
                    else ReaderIcons.VolumeUp)
            }
        }
    }
}

@Composable
internal fun MovieTransport(state: VideoState, onJump: (Boolean) -> Unit, smooth: Boolean, portrait: Boolean, toggle: () -> Unit) {
    val canSeek = state.player?.isCurrentMediaItemSeekable == true
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (portrait) 30.dp else 24.dp)) {
        JumpButton(false, canSeek, onJump)
        Control(if (state.playing) "Tạm dừng" else "Phát", toggle, if (portrait) 80.dp else 76.dp, enabled = state.player != null) {
            ReaderPlayPauseIcon(playing = state.playing, buffering = false, smooth = smooth,
                iconSize = 36.dp, tint = movieInk())
        }
        JumpButton(true, canSeek, onJump)
    }
}

@Composable
private fun JumpButton(forward: Boolean, enabled: Boolean, jump: (Boolean) -> Unit) {
    Control(if (forward) "Tua tới 10 giây" else "Lùi 10 giây", { jump(forward) }, 54.dp, enabled) {
        val ink = movieInk()
        Canvas(Modifier.size(30.dp).graphicsLayer { scaleX = if (forward) 1f else -1f }) {
            val w = size.width
            val stroke = 2.dp.toPx()
            drawArc(ink, -48f, 310f, false, topLeft = Offset(w * .08f, w * .12f),
                size = Size(w * .84f, w * .84f), style = Stroke(stroke, cap = StrokeCap.Round))
            drawPath(Path().apply {
                moveTo(w * .38f, 0f)
                lineTo(w * .61f, w * .105f)
                lineTo(w * .40f, w * .25f)
                close()
            }, ink)
        }
        Text("10", color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun MovieFooter(
    vm: VideoViewModel, state: VideoState, full: Boolean, portrait: Boolean, onRotate: () -> Unit, onSettings: () -> Unit,
    onEpisodes: () -> Unit, onInteraction: () -> Unit, adjusting: (Boolean) -> Unit,
) {
    val film = state.film
    val index = state.index
    val size = if (portrait) 44.dp else 48.dp
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                if ((portrait || !full) && film != null) {
                    Text(film.title.name, maxLines = if (portrait) 2 else 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold, color = Color.White, fontSize = 17.sp)
                    Text(videoHeaderEpisodeLabel(film.title.name, state.episode?.name.orEmpty(), index),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White, fontSize = 13.sp)
                }
            }
            if (film != null && film.episodes.size > 1) {
                Row(Modifier.movieGlass(size / 2)) {
                    Control("Tập trước", { vm.play(index - 1) }, size, enabled = index > 0, glass = false) {
                        ReaderChapterSkipIcon(previous = true, size = 18.dp, tint = movieInk())
                    }
                    Control("Danh sách tập", onEpisodes, size, glass = false) { Symbol(ReaderIcons.Playlist) }
                    Control("Tập sau", { vm.play(index + 1) }, size, enabled = index < film.episodes.lastIndex, glass = false) {
                        ReaderChapterSkipIcon(previous = false, size = 18.dp, tint = movieInk())
                    }
                }
            }
            if (!portrait) Control("Xoay màn hình", { onInteraction(); onRotate() }) { Symbol(ReaderIcons.RotateLeft) }
            Control("Tùy chọn phát", onSettings, size) { Symbol(if (portrait) ReaderIcons.More else ReaderIcons.Tune) }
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
        Text(timestamp(current), fontSize = 12.sp, maxLines = 1, color = movieInk())
        if (canSeek) {
            MovieTrack("Vị trí phát", pending ?: (current.toFloat() / duration), Modifier.weight(1f),
                onValue = { pending = it }, onFinish = { fraction ->
                    pending = null
                    if (fraction != null) vm.seek((duration * fraction).toLong())
                }, adjusting = adjusting)
        } else Spacer(Modifier.weight(1f))
        Text(if (duration > 0) "−" + timestamp(duration - current) else "–:––",
            fontSize = 12.sp, maxLines = 1, color = movieInk())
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
    val ink = movieInk()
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
        drawRoundRect(ink.copy(alpha = .36f), start, Size(size.width, h), CornerRadius(h / 2))
        drawRoundRect(ink, start, Size(size.width * value, h), CornerRadius(h / 2))
    }
}

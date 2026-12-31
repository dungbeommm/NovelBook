package com.novel.book.app.video

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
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
import com.novel.book.app.presentation.components.rememberSkipFeedback
import com.novel.book.app.presentation.melox.rememberPlayerControlPressFeedback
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
import top.yukonga.miuix.kmp.icon.symbol.FastForward
import top.yukonga.miuix.kmp.icon.symbol.Rewind
import top.yukonga.miuix.kmp.icon.symbol.FitToScreen
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.SmallWindow
import top.yukonga.miuix.kmp.icon.symbol.MediaMuted
import top.yukonga.miuix.kmp.icon.symbol.VolumeLow
import top.yukonga.miuix.kmp.icon.symbol.VolumeHigh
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
    label: String, action: () -> Unit, diameter: Dp = 48.dp, width: Dp = diameter,
    enabled: Boolean = true, glass: Boolean = true, transport: Boolean? = null, content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = rememberPlayerControlPressFeedback(transport == true && enabled)
    val scale by animateFloatAsState(if (pressed && transport == null) 1.09f else 1f, label = "Film button")
    Box(
        Modifier.size(width, diameter).then(if (transport == true) press.modifier else Modifier).graphicsLayer {
            scaleX = if (transport == true) press.scale.value else scale
            scaleY = scaleX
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
private fun Symbol(icon: ImageVector) = Icon(icon, null, Modifier.size(20.dp), tint = movieInk())

/** Observe the same down at the stage and at the volume capsule. Let the
 * original target keep the event, including when the user taps another button. */
internal class MovieVolumePanel {
    var expanded by mutableStateOf(false)
    private var inside = false
    var dismissedByTouch = false
        private set

    fun observeStage(modifier: Modifier) = modifier.pointerInput(this@MovieVolumePanel) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            inside = false
            dismissedByTouch = false
            awaitPointerEvent(PointerEventPass.Final)
            if (expanded && !inside) {
                expanded = false
                dismissedByTouch = true
            }
        }
    }

    fun observeCapsule(modifier: Modifier) = modifier.pointerInput(this@MovieVolumePanel) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            inside = true
        }
    }
}

@Composable
private fun MovieCaption(state: VideoState, onDetail: () -> Unit, modifier: Modifier = Modifier) {
    val film = state.film ?: return
    Column(modifier.wrapContentWidth(Alignment.Start).heightIn(min = 40.dp).clickable(
        role = Role.Button, onClickLabel = "Chi tiết phim", onClick = onDetail,
    ), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Center) {
        Text(film.title.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.SemiBold, color = Color.White, fontSize = 15.sp)
        Text(videoHeaderEpisodeLabel(film.title.name, state.episode?.name.orEmpty(), state.index),
            maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White.copy(alpha = .85f), fontSize = 12.sp)
    }
}

@Composable
internal fun MovieHeader(
    vm: VideoViewModel, full: Boolean, panel: MovieVolumePanel,
    onEpisodes: () -> Unit, onSettings: () -> Unit, onPip: (() -> Unit)?, onFullscreen: () -> Unit,
    onInteraction: () -> Unit, adjusting: (Boolean) -> Unit,
) {
    val volume by vm.deviceVolume.state.collectAsStateSafe()
    var dragging by remember { mutableStateOf(false) }
    var interaction by remember { mutableIntStateOf(0) }
    LaunchedEffect(panel, panel.expanded, dragging, interaction, volume.adjustable) {
        if (panel.expanded && !dragging) {
            if (volume.adjustable) delay(2500)
            panel.expanded = false
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val size = 40.dp
        val leftWidth = size * (if (onPip == null) 3 else 4) + 8.dp
        val sliderWidth = (maxWidth - size * 2 - 24.dp).coerceIn(0.dp, 156.dp)
        val canExpand = volume.adjustable && sliderWidth >= 48.dp
        val showTrack = panel.expanded && canExpand
        val rightWidth = if (showTrack) sliderWidth + 14.dp + size else size
        val showActions = !showTrack || maxWidth >= leftWidth + rightWidth + 8.dp
        Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Control("Danh sách tập", onEpisodes, size) { Symbol(ReaderIcons.Playlist) }
            androidx.compose.animation.AnimatedVisibility(
                visible = showActions,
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
                    Control("Tùy chọn phát", onSettings, size, glass = false) { Symbol(ReaderIcons.Tune) }
                }
            }
        }
        Row(panel.observeCapsule(Modifier.align(Alignment.CenterEnd)).movieGlass(size / 2),
            verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(
                visible = showTrack,
                enter = expandHorizontally(tween(230), expandFrom = Alignment.End) + fadeIn(),
                exit = shrinkHorizontally(tween(180), shrinkTowards = Alignment.End) + fadeOut(tween(120)),
            ) {
                VolumeTrack("Âm lượng thiết bị", volume.fraction,
                    Modifier.padding(start = 14.dp).width(sliderWidth),
                    onValue = vm.deviceVolume::set, onFinish = { it?.let(vm.deviceVolume::set) },
                    adjusting = { dragging = it; adjusting(it) })
            }
            val open = canExpand && !panel.expanded
            val label = when {
                open -> "Chỉnh âm lượng thiết bị"
                volume.silent -> "Bật âm thanh"
                else -> "Tắt âm thanh"
            }
            Control(label, {
                onInteraction()
                interaction++
                if (open) panel.expanded = true else vm.deviceVolume.toggleMute()
            }, size, enabled = volume.adjustable, glass = false) {
                Crossfade(targetState = volume.speaker(), animationSpec = tween(150), label = "Movie volume") { speaker ->
                    Symbol(remember(speaker) {
                        when (speaker) {
                            MovieSpeaker.MUTED -> MiuixIcons.Symbol.MediaMuted
                            MovieSpeaker.LOW -> MiuixIcons.Symbol.VolumeLow
                            MovieSpeaker.HIGH -> MiuixIcons.Symbol.VolumeHigh
                        }.toImageVector()
                    })
                }
            }
        }
    }
}

@Composable
private fun MoviePlayPause(state: VideoState, smooth: Boolean, toggle: () -> Unit, size: Dp, center: Boolean) {
    Control(if (state.playing) "Tạm dừng" else "Phát", toggle, size, width = if (center) size else 36.dp,
        enabled = state.player != null, glass = center, transport = smooth) {
        ReaderPlayPauseIcon(playing = state.playing, buffering = state.waiting, smooth = smooth,
            iconSize = if (center) 32.dp else 16.dp, tint = movieInk())
    }
}

@Composable
internal fun MovieTransport(state: VideoState, onJump: (Boolean) -> Unit, smooth: Boolean, portrait: Boolean, toggle: () -> Unit) {
    val canSeek = state.player?.isCurrentMediaItemSeekable == true
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (portrait) 24.dp else 20.dp)) {
        JumpButton(false, canSeek, onJump)
        MoviePlayPause(state, smooth, toggle, 68.dp, center = true)
        JumpButton(true, canSeek, onJump)
    }
}

@Composable
private fun JumpButton(forward: Boolean, enabled: Boolean, jump: (Boolean) -> Unit) {
    val label = if (forward) "Tua tới $VIDEO_JUMP_SECONDS giây" else "Lùi $VIDEO_JUMP_SECONDS giây"
    Control(label, { jump(forward) }, 46.dp, enabled = enabled) {
        val icon = remember(forward) {
            (if (forward) MiuixIcons.Symbol.FastForward else MiuixIcons.Symbol.Rewind).toImageVector()
        }
        Icon(icon, null, Modifier.size(26.dp), tint = movieInk())
    }
}

@Composable
internal fun BoxScope.MovieJumpFeedback(jump: MovieJump) {
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(jump) {
        pulse.snapTo(0f)
        pulse.animateTo(1f, tween(480))
    }
    val icon = remember(jump.forward) {
        (if (jump.forward) MiuixIcons.Symbol.FastForward else MiuixIcons.Symbol.Rewind).toImageVector()
    }
    val label = (if (jump.forward) "+" else "−") + (jump.steps * VIDEO_JUMP_SECONDS) + " giây"
    Box(Modifier.align(if (jump.forward) Alignment.CenterEnd else Alignment.CenterStart)
        .fillMaxWidth(.30f).fillMaxHeight(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().clipToBounds()) {
            drawCircle(Color.White.copy(alpha = .21f * (1f - pulse.value)),
                radius = size.width * (.1f + pulse.value * .7f))
        }
        Column(Modifier.offset(y = (-64).dp).background(Color.Black.copy(alpha = .48f),
            RoundedCornerShape(18.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(22.dp), tint = Color.White)
            Text(label, color = Color.White, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
internal fun MovieFooter(
    vm: VideoViewModel, state: VideoState, portrait: Boolean, smooth: Boolean, toggle: () -> Unit,
    onRotate: () -> Unit, onDetail: () -> Unit, adjusting: (Boolean) -> Unit,
) {
    val index = state.index
    val count = state.film?.episodes?.size ?: 0
    val feedback = rememberSkipFeedback(index, smooth, state.player != null && !state.waiting, state.error != null)
    val actions: @Composable () -> Unit = {
        val size = 40.dp
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.movieGlass(size / 2).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Control("Tập trước", feedback.click(true, index) { vm.play(index - 1) }, size, width = 36.dp, enabled = index > 0, glass = false, transport = smooth) {
                    ReaderChapterSkipIcon(previous = true, size = 13.dp, tint = movieInk(), feedback = feedback)
                }
                MoviePlayPause(state, smooth, toggle, size, center = false)
                Control("Tập sau", feedback.click(false, index) { vm.play(index + 1) }, size, width = 36.dp, enabled = index < count - 1, glass = false, transport = smooth) {
                    ReaderChapterSkipIcon(previous = false, size = 13.dp, tint = movieInk(), feedback = feedback)
                }
            }
            Control("Xoay màn hình", onRotate, size) { Symbol(ReaderIcons.RotateLeft) }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = portrait || maxWidth < 480.dp
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MovieCaption(state, onDetail, Modifier.weight(1f))
                if (stack) actions()
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MovieTimeline(vm, state, adjusting, Modifier.weight(1f))
                if (!stack) actions()
            }
        }
    }
}

@Composable
private fun VolumeTrack(
    label: String, fraction: Float, modifier: Modifier, onValue: (Float) -> Unit,
    onFinish: (Float?) -> Unit, adjusting: (Boolean) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    val height by animateDpAsState(if (dragging) 9.dp else 5.dp, label = "Film scrub")
    val update by rememberUpdatedState(onValue)
    val finish by rememberUpdatedState(onFinish)
    val interaction by rememberUpdatedState(adjusting)
    val value = fraction.coerceIn(0f, 1f)
    val ink = movieInk()
    Canvas(modifier.height(40.dp).semantics {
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

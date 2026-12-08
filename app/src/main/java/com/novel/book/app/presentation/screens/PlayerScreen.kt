package com.novel.book.app.presentation.screens
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.R
import com.novel.book.app.model.PlayerLayoutStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.ReaderFontFamily
import com.novel.book.app.model.SleepMode
import com.novel.book.app.model.Story
import com.novel.book.app.presentation.LocalPlayerReveal
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.components.noGrayCombinedClick
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.UiPerformancePolicy
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.openSettingsRoute
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.rememberCoverSeedColor
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup

private fun fmtMs(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    val hours = seconds / 3600
    val minutes = (seconds / 60 % 60).toString().padStart(2, '0')
    val remainder = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:$minutes:$remainder" else "$minutes:$remainder"
}

private fun ReaderFontFamily.toComposeFontFamily(): FontFamily = when (this) {
    ReaderFontFamily.SYSTEM -> FontFamily.Default
    ReaderFontFamily.SERIF -> FontFamily.Serif
    ReaderFontFamily.SANS -> FontFamily.SansSerif
}

@Composable
internal fun rememberPlayerBackdrop(story: Story): Brush {
    val colors = MiuixTheme.colorScheme
    val dark = LocalUiStyleConfig.current.isDark
    val seed = rememberCoverSeedColor(story.coverUrl, colors.primary)
    return remember(colors.surface, colors.primaryContainer, seed, dark) {
        Brush.verticalGradient(
            listOf(
                lerp(colors.surface, seed, if (dark) 0.24f else 0.22f),
                lerp(colors.surface, colors.primaryContainer, if (dark) 0.20f else 0.16f),
                colors.surface,
            ),
        )
    }
}

@Composable
internal fun PlayerScreen(
    vm: PlayerViewModel,
    ui: UiState,
    dockArtwork: Modifier,
    dockLabels: Modifier,
    dockPlatter: Modifier,
    animateVinyl: Boolean,
) {
    val story = ui.activeStory ?: return
    val lyrics = if (ui.playerLayoutStyle == PlayerLayoutStyle.KARAOKE) !ui.isKaraoke else ui.isKaraoke

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pullDownPlayer(vm, ui.isPlayerOpen && ui.sheet == null)
            .statusBarsPadding().displayCutoutPadding().navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val wide = maxWidth > maxHeight && maxWidth >= 600.dp
        val compactControls = maxHeight < 620.dp
        Column(
            Modifier.widthIn(max = if (wide) 960.dp else 580.dp)
                .fillMaxSize().padding(horizontal = 24.dp),
        ) {
            PlaybackStatusNotices(ui = ui, onRetry = vm::togglePlay)

            if (wide) {
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerModeTransition(
                        vm, ui, story, lyrics, Modifier.weight(1f).fillMaxHeight(),
                        dockArtwork, dockLabels, dockPlatter, animateVinyl,
                    )
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        ImmersivePlayerControls(vm, ui, lyrics, compact = true)
                    }
                }
            } else {
                PlayerModeTransition(
                    vm, ui, story, lyrics, Modifier.weight(1f).fillMaxWidth(),
                    dockArtwork, dockLabels, dockPlatter, animateVinyl,
                )
                ImmersivePlayerControls(vm, ui, lyrics, compact = compactControls)
            }
        }
    }
}

@Composable
private fun Modifier.pullDownPlayer(vm: PlayerViewModel, enabled: Boolean): Modifier {
    val reveal = LocalPlayerReveal.current
    val threshold = with(LocalDensity.current) { 42.dp.toPx() }
    val flickDistance = with(LocalDensity.current) { 12.dp.toPx() }
    val flickSpeed = with(LocalDensity.current) { 600.dp.toPx() }
    var distance by remember { mutableFloatStateOf(0f) }

    fun move(delta: Float): Float {
        val previous = distance
        distance = (previous + delta).coerceAtLeast(0f)
        if (distance > 0f && reveal != null) {
            reveal.fromDock = reveal.dockBounds != null
            reveal.draggingClosed = true
            reveal.dragDistance = distance
            reveal.released = false
            reveal.dragging = true
        } else if (reveal?.draggingClosed == true && reveal.dragging) {
            reveal.dragDistance = 0f
        }
        return distance - previous
    }

    fun finish(velocity: Float) {
        if (distance >= threshold || (distance >= flickDistance && velocity >= flickSpeed)) vm.closePlayer()
        if (reveal?.draggingClosed == true && reveal.dragging) {
            reveal.released = true
            reveal.dragging = false
        }
        distance = 0f
    }

    val scrollConnection = remember(vm, reveal, enabled, threshold, flickDistance, flickSpeed) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (enabled && source == NestedScrollSource.UserInput && distance > 0f) {
                    Offset(0f, move(available.y))
                } else Offset.Zero

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (enabled && source == NestedScrollSource.UserInput && available.y > 0f) {
                    Offset(0f, move(available.y))
                } else Offset.Zero

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (reveal?.draggingClosed != true || !reveal.dragging) return Velocity.Zero
                finish(available.y)
                return Velocity(0f, available.y)
            }
        }
    }

    return nestedScroll(scrollConnection).draggable(
        state = rememberDraggableState { move(it) },
        orientation = Orientation.Vertical,
        enabled = enabled,
        onDragStopped = { finish(it) },
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun PlayerModeTransition(
    vm: PlayerViewModel,
    ui: UiState,
    story: Story,
    lyrics: Boolean,
    modifier: Modifier,
    dockArtwork: Modifier,
    dockLabels: Modifier,
    dockPlatter: Modifier,
    animateVinyl: Boolean,
) {
    if (!ui.smoothAnimations) {
        PlayerModeContent(vm, ui, story, lyrics, modifier, dockArtwork, dockLabels, dockPlatter, animateVinyl)
        return
    }

    SharedTransitionLayout(modifier) {
        val sharedScope = this
        AnimatedContent(
            targetState = lyrics,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeIn(tween(230, delayMillis = 40)) togetherWith fadeOut(tween(150)) },
            label = "playerCoverAndLyrics",
        ) { showLyrics ->
            val visibility = this
            with(sharedScope) {
                val artwork = Modifier.sharedBounds(
                    rememberSharedContentState("player-cover-${story.id}"),
                    animatedVisibilityScope = visibility,
                    zIndexInOverlay = 1f,
                )
                val title = Modifier.sharedBounds(
                    rememberSharedContentState("player-title-${story.id}"),
                    animatedVisibilityScope = visibility,
                    resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                )
                PlayerModeContent(vm, ui, story, showLyrics, Modifier.fillMaxSize(), artwork.then(dockArtwork), title.then(dockLabels), dockPlatter, animateVinyl)
            }
        }
    }
}

@Composable
private fun PlayerModeContent(
    vm: PlayerViewModel,
    ui: UiState,
    story: Story,
    lyrics: Boolean,
    modifier: Modifier,
    sharedArtwork: Modifier,
    sharedTitle: Modifier,
    platterModifier: Modifier,
    animateVinyl: Boolean,
) {
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (lyrics) {
                CoverArt(
                    story,
                    modifier = Modifier.size(56.dp).then(sharedArtwork).clip(nbControlShape(12.dp))
                        .clickable { vm.openStoryDetail(story) },
                    corner = 12.dp,
                    sizeHintPx = 640,
                )
                PlayerTitle(vm, ui, story, Modifier.weight(1f).then(sharedTitle))
            }
            Box(
                modifier = if (lyrics) Modifier else Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                MiuixIconButton(onClick = vm::closePlayer, modifier = Modifier.size(44.dp)) {
                    MiuixIcon(ReaderIcons.PageDown, "Thu nhỏ trình phát", Modifier.size(24.dp))
                }
            }
        }

        if (lyrics) {
            KaraokeLyricsList(
                vm = vm,
                ui = ui,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                onActiveLineClick = vm::togglePlay,
            )
        } else {
            val vinyl = ui.playerSeekStyle == PlayerSeekStyle.VINYL
            val compact = ui.playerLayoutStyle == PlayerLayoutStyle.NIGHT
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                val artWidth = minOf(
                    maxWidth * if (compact) 0.72f else 0.92f,
                    maxHeight * if (vinyl) 1f else 0.74f,
                    if (vinyl) 390.dp else 320.dp,
                )
                if (artWidth > 0.dp) {
                    if (vinyl) {
                        VinylDiscArtwork(
                            story = story,
                            isRotating = animateVinyl && ui.isPlaying && ui.smoothAnimations,
                            sharedArtwork = sharedArtwork,
                            platterModifier = platterModifier,
                            modifier = Modifier.size(artWidth).clickable(onClick = vm::togglePlay),
                        )
                    } else {
                        val shape = nbControlShape(24.dp)
                        CoverArt(
                            story,
                            modifier = Modifier.size(artWidth, artWidth / 0.74f).then(sharedArtwork)
                                .shadow(12.dp, shape).clip(shape).clickable(onClick = vm::togglePlay),
                            corner = 24.dp,
                            sizeHintPx = 640,
                        )
                    }
                }
            }
            PlayerTitle(
                vm, ui, story,
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp).then(sharedTitle),
            )
        }
    }
}

@Composable
private fun PlayerTitle(vm: PlayerViewModel, ui: UiState, story: Story, modifier: Modifier) {
    Column(
        modifier.clickable { vm.openStoryDetail(story) },
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            story.title,
            style = MiuixTheme.textStyles.title3,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ImmersivePlayerControls(vm: PlayerViewModel, ui: UiState, lyrics: Boolean, compact: Boolean) {
    val colors = MiuixTheme.colorScheme
    val sleepActive = ui.sleepTimer != null || ui.sleepMode != SleepMode.OFF

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIconButton(onClick = vm::toggleKaraoke) {
            MiuixIcon(
                if (lyrics) ReaderIcons.Book else ReaderIcons.Notes,
                if (lyrics) "Hiện bìa truyện" else "Hiện lời truyện",
                tint = if (lyrics) colors.primary else colors.onSurface.copy(alpha = 0.72f),
            )
        }
        MiuixIconButton(onClick = { vm.openSheet("voice") }) {
            MiuixIcon(ReaderIcons.Microphone, "Chọn giọng đọc", tint = colors.onSurface.copy(alpha = 0.72f))
        }
    }

    PlayerProgressSection(vm, ui)

    PlayerTransportRow(
        vm = vm,
        ui = ui,
        compact = compact,
        modifier = Modifier.padding(top = if (compact) 4.dp else 12.dp),
    )

    Row(
        Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 14.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerLoopButton(ui.loop, vm::toggleLoop)
        PlayerAction(ReaderIcons.SpeedConversion, "Âm thanh và tốc độ", active = abs(ui.speed - 1f) > 0.02f) {
            vm.openSheet("speed")
        }
        PlayerAction(ReaderIcons.Sleep, "Hẹn giờ ngủ", active = sleepActive) { vm.openSheet("sleep") }
        PlayerAction(ReaderIcons.Playlist, "Danh sách chương") { vm.openSheet("chapters") }
        PlayerAction(ReaderIcons.More, "Tuỳ chọn trình phát") { vm.openSheet("player_options") }
    }
}

@Composable
private fun PlayerAction(
    icon: ImageVector,
    description: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    MiuixIconButton(onClick = onClick) {
        MiuixIcon(
            icon,
            description,
            tint = if (active) colors.primary else colors.onSurface.copy(alpha = 0.72f),
            modifier = Modifier.size(23.dp),
        )
    }
}

@Composable
private fun KaraokeLyricsList(
    vm: PlayerViewModel,
    ui: UiState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    onActiveLineClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val fontFamily = remember(ui.readerFontFamily) { ui.readerFontFamily.toComposeFontFamily() }
    val lines = ui.sentences.ifEmpty {
        when {
            ui.isBuffering -> listOf("Đang tải lời truyện…")
            else -> listOf(ui.chapterLoadError ?: "Không có nội dung chương")
        }
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (ui.karaokeAutoScroll) {
            (ui.activeSentenceIndex - 1).coerceIn(0, lines.lastIndex)
        } else 0,
    )

    LaunchedEffect(ui.activeSentenceIndex, ui.isPlaying, ui.karaokeAutoScroll) {
        if (!ui.karaokeAutoScroll || !ui.isPlaying) return@LaunchedEffect
        val target = ui.activeSentenceIndex
        if (target !in lines.indices) return@LaunchedEffect
        if (listState.isScrollInProgress) return@LaunchedEffect
        val viewport = listState.layoutInfo.viewportSize.height
        val anchor = if (viewport > 0) -(viewport * 0.23f).toInt() else 0
        UiPerformancePolicy.karaokePreJumpIndex(
            target = target,
            firstVisible = listState.firstVisibleItemIndex,
        )?.let { preJump ->
            listState.scrollToItem(preJump)
        }
        listState.animateScrollToItem(target, anchor)
    }

    val context = LocalContext.current
    val haptics = rememberHaptics()
    var menuSentenceIndex by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(lines, key = { i, _ -> i }, contentType = { _, _ -> "archive_lyric" }) { i, line ->
            val distance = abs(i - ui.activeSentenceIndex)
            val active = distance == 0
            val smooth = styleConfig.smoothAnimations
            val targetAlpha = when (distance) {
                0 -> 1f
                1 -> 0.75f
                2 -> 0.64f
                else -> 0.56f
            }
            val lineColor by animateColorAsState(
                targetValue = cs.onSurface.copy(alpha = targetAlpha),
                animationSpec = Motion.effectsColor(smooth),
                label = "karaokeLineColor",
            )

            Box(Modifier.fillMaxWidth()) {
                Text(
                    text = line,
                    modifier = Modifier.fillMaxWidth()
                        .clip(nbControlShape(16.dp))
                        .background(if (active) cs.onSurface.copy(alpha = 0.055f) else Color.Transparent)
                        .noGrayCombinedClick(
                            onClick = {
                                if (active) onActiveLineClick() else vm.seekToSentence(i)
                            },
                            onLongClick = {
                                haptics.tick()
                                menuSentenceIndex = i
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    fontFamily = fontFamily,
                    fontSize = ui.karaokeFontSize.sp,
                    lineHeight = (ui.karaokeFontSize * 1.44f).sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = lineColor,
                )

                WindowListPopup(
                    onDismissRequest = { menuSentenceIndex = null },
                    show = menuSentenceIndex == i,
                    enableWindowDim = false,
                    maxHeight = 200.dp,
                ) {
                    ListPopupColumn {
                        BasicComponent(
                            title = "Đọc từ câu này",
                            onClick = {
                                menuSentenceIndex = null
                                vm.seekToSentence(i)
                            },
                            startAction = { Icon(ReaderIcons.Play, null, Modifier.size(18.dp)) },
                        )
                        BasicComponent(
                            title = "Sao chép câu",
                            onClick = {
                                menuSentenceIndex = null
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Câu truyện", line))
                                Toast.makeText(context, "Đã sao chép câu", Toast.LENGTH_SHORT).show()
                            },
                            startAction = { Icon(ReaderIcons.Copy, null, Modifier.size(18.dp)) },
                        )
                        BasicComponent(
                            title = "Sửa phát âm",
                            onClick = {
                                menuSentenceIndex = null
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Câu cần sửa phát âm", line))
                                Toast.makeText(context, "Đã sao chép câu — mở Quy tắc phát âm", Toast.LENGTH_SHORT).show()
                                vm.closePlayer()
                                vm.openSettingsRoute(SettingsRoute.PRONUNCIATION)
                            },
                            startAction = { Icon(ReaderIcons.Microphone, null, Modifier.size(18.dp)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberVinylRotationAngle(
    isPlaying: Boolean,
    cycleDurationMs: Int = 12_000,
): State<Float> {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying, cycleDurationMs) {
        if (!isPlaying) {
            rotation.stop()
            return@LaunchedEffect
        }
        while (isActive) {
            val current = rotation.value % 360f
            rotation.snapTo(current)
            val remaining = ((360f - current) / 360f).coerceIn(0.01f, 1f)
            val durationMs = (cycleDurationMs * remaining).roundToInt().coerceAtLeast(32)
            rotation.animateTo(
                targetValue = 360f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
            rotation.snapTo(0f)
        }
    }
    return rotation.asState()
}

private val VINYL_GROOVE_FACTORS = listOf(0.93f, 0.87f, 0.81f, 0.75f)

@Composable
internal fun VinylPlatter(modifier: Modifier) {
    val colors = MiuixTheme.colorScheme
    Canvas(
        modifier
            .shadow(14.dp, CircleShape)
            .background(Color(0xFF151519), CircleShape),
    ) {
        val radius = size.minDimension / 2f
        val groove = Stroke(width = 1.dp.toPx())
        VINYL_GROOVE_FACTORS.forEach { factor ->
            drawCircle(Color.White.copy(alpha = 0.09f), radius = radius * factor, style = groove)
        }
        drawCircle(colors.primary.copy(alpha = 0.24f), radius = radius * 0.69f, style = groove)
    }
}

@Composable
private fun VinylDiscArtwork(
    story: Story,
    isRotating: Boolean,
    sharedArtwork: Modifier,
    platterModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val angle = rememberVinylRotationAngle(isRotating)
    Box(modifier, contentAlignment = Alignment.Center) {
        VinylPlatter(Modifier.fillMaxSize().then(platterModifier))

        CoverArt(
            colorHex = story.color,
            imageUrl = story.coverUrl,
            modifier = Modifier.fillMaxSize(0.67f).then(sharedArtwork)
                .graphicsLayer {
                    rotationZ = angle.value
                    shape = CircleShape
                    clip = true
                },
            corner = 200.dp,
            label = null,
            sizeHintPx = 640,
            fallbackKey = story.id,
            shape = CircleShape,
        )
        Box(
            Modifier.size(14.dp).then(platterModifier)
                .background(colors.surface, CircleShape)
                .padding(3.dp)
                .background(Color(0xFF151519), CircleShape),
        )
    }
}

@Composable
private fun PlaybackStatusNotices(
    ui: UiState,
    onRetry: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    AnimatedVisibility(
        visible = ui.chapterLoadError != null || !ui.ttsFallbackReason.isNullOrBlank(),
        enter = Motion.expandFadeEnter(smooth),
        exit = Motion.shrinkFadeExit(smooth),
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ui.chapterLoadError?.let { message ->
                Surface(
                    shape = nbControlShape(12.dp),
                    color = cs.errorContainer.copy(alpha = 0.88f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .noGrayClick(onClick = onRetry),
                ) {
                    Text(
                        text = "$message · Chạm để thử lại",
                        color = cs.onErrorContainer,
                        style = MiuixTheme.textStyles.body2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
            ui.ttsFallbackReason?.takeIf { it.isNotBlank() && ui.chapterLoadError == null }?.let { reason ->
                Text(
                    text = reason,
                    color = cs.error,
                    style = MiuixTheme.textStyles.footnote2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayerProgressSection(vm: PlayerViewModel, ui: UiState) {
    val liveProgress by vm.progressUi.collectAsStateSafe()
    val duration = liveProgress.durationMs
    var preview by remember(ui.activeStory?.id, ui.chapterNumber) { mutableStateOf<Float?>(null) }
    val shownProgress = (preview ?: liveProgress.progress).coerceIn(0f, 1f)
    val position = preview?.let { (it.toDouble() * duration).toLong() } ?: liveProgress.positionMs
    val tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.60f)

    Box(Modifier.fillMaxWidth()) {
        HyperProgressBar(
            progress = shownProgress,
            enabled = duration > 0L,
            seeking = preview != null,
            smoothAnimations = ui.smoothAnimations,
            gestureKey = ui.activeStory?.id to ui.chapterNumber,
            onPreview = { preview = it },
            onSeek = vm::seekTo,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 23.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val timeStyle = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum")
            Text(fmtMs(position), style = timeStyle, color = tint)
            Text(
                if (duration > 0L) fmtMs(duration) else "–:–",
                style = timeStyle,
                color = tint,
            )
        }
    }
}

/** Thumb-free progress track inspired by the fullscreen player in Melox. */
@Composable
private fun HyperProgressBar(
    progress: Float,
    enabled: Boolean,
    seeking: Boolean,
    smoothAnimations: Boolean,
    gestureKey: Any,
    onPreview: (Float?) -> Unit,
    onSeek: (Float) -> Unit,
) {
    val currentProgress by rememberUpdatedState(progress)
    val preview by rememberUpdatedState(onPreview)
    val seek by rememberUpdatedState(onSeek)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.60f)
    val trackHeight by animateDpAsState(
        targetValue = if (seeking) 12.dp else 6.dp,
        animationSpec = if (smoothAnimations) spring(0.85f, 550f) else snap(),
        label = "playerTrackHeight",
    )

    Canvas(
        Modifier.fillMaxWidth().height(24.dp)
            .semantics {
                contentDescription = "Tiến trình phát"
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                if (enabled) {
                    setProgress {
                        seek(it.coerceIn(0f, 1f))
                        true
                    }
                }
            }
            .pointerInput(enabled, rtl, gestureKey) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val width = size.width.coerceAtLeast(1).toFloat()
                    val direction = if (rtl) -1f else 1f
                    val start = currentProgress
                    var dragging = false
                    down.consume()
                    preview(start)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                            val distance = change.position - down.position
                            if (!dragging && abs(distance.y) > abs(distance.x) &&
                                abs(distance.y) >= viewConfiguration.touchSlop
                            ) break
                            dragging = dragging || abs(distance.x) >= viewConfiguration.touchSlop
                            val target = (start + direction * distance.x / width).coerceIn(0f, 1f)
                            if (!change.pressed) {
                                if (dragging) {
                                    seek(target)
                                } else if (change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) {
                                    val fraction = (down.position.x / width).coerceIn(0f, 1f)
                                    seek(if (rtl) 1f - fraction else fraction)
                                }
                                change.consume()
                                break
                            }
                            if (dragging) {
                                preview(target)
                                change.consume()
                            }
                        }
                    } finally {
                        preview(null)
                    }
                }
            },
    ) {
        val height = trackHeight.roundToPx().toFloat().coerceAtMost(size.width)
        val top = ((size.height - height) / 2f).roundToInt().toFloat()
        val corner = CornerRadius(height / 2f)
        val fillWidth = height + (size.width - height) * progress
        drawRoundRect(tint.copy(alpha = tint.alpha * 0.30f), Offset(0f, top), Size(size.width, height), corner)
        drawRoundRect(
            color = if (enabled) tint else tint.copy(alpha = tint.alpha * 0.6f),
            topLeft = Offset(if (rtl) size.width - fillWidth else 0f, top),
            size = Size(fillWidth, height),
            cornerRadius = corner,
        )
    }
}

@Composable
private fun PlayerLoopButton(loop: Boolean, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    MiuixIconButton(onClick = onClick) {
        MiuixIcon(
            painterResource(if (loop) R.drawable.melox_player_repeat_one else R.drawable.melox_player_repeat_all),
            if (loop) "Tắt lặp chương" else "Lặp chương",
            modifier = Modifier.size(23.dp),
            tint = if (loop) colors.primary else colors.onSurface.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun PlayerTransportRow(
    vm: PlayerViewModel,
    ui: UiState,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChapterSkipButton(true, ui.playback.hasPrevious, ui.smoothAnimations, vm::prevChapter)

        TransportButton(if (compact) 60.dp else 76.dp, ui.smoothAnimations, onClick = vm::togglePlay) {
            if (ui.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.dp,
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = colors.onSurface),
                )
            } else {
                AnimatedContent(
                    targetState = ui.isPlaying,
                    transitionSpec = { Motion.playPauseIconTransition(ui.smoothAnimations) },
                    label = "playerPlayPause",
                ) { playing ->
                    MiuixIcon(
                        painterResource(if (playing) R.drawable.melox_player_pause else R.drawable.melox_player_play),
                        if (playing) "Tạm dừng" else "Phát",
                        tint = colors.onSurface,
                        modifier = Modifier.size(if (compact) 32.dp else 40.dp),
                    )
                }
            }
        }

        ChapterSkipButton(false, ui.playback.hasNext, ui.smoothAnimations, vm::nextChapter)
    }
}

@Composable
private fun ChapterSkipButton(previous: Boolean, enabled: Boolean, smooth: Boolean, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val bar = if (previous) R.drawable.melox_player_previous_bar else R.drawable.melox_player_next_bar
    val triangle = if (previous) R.drawable.melox_player_previous_triangle else R.drawable.melox_player_next_triangle
    val tint = if (enabled) colors.onSurface else colors.disabledOnSurface
    TransportButton(54.dp, smooth, enabled, onClick) {
        Box(Modifier.size(25.dp)) {
            MiuixIcon(painterResource(bar), null, Modifier.fillMaxSize(), tint)
            MiuixIcon(
                painterResource(triangle),
                if (previous) "Chương trước" else "Chương sau",
                Modifier.fillMaxSize(),
                tint,
            )
        }
    }
}

@Composable
private fun TransportButton(
    size: Dp,
    smooth: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (smooth && enabled && pressed) 0.94f else 1f,
        animationSpec = if (smooth) tween(130) else snap(),
        label = "playerTransportPress",
    )
    Box(
        Modifier.size(size).clip(CircleShape).clickable(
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
                scaleX = scale
                scaleY = scale
            },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

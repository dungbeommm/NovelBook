package com.novel.book.app.presentation.screens
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.model.PlayerLayoutStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.ReaderFontFamily
import com.novel.book.app.model.SleepMode
import com.novel.book.app.model.Story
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup

private fun fmtMs(ms: Long): String {
    val sec = (ms / 1000).toInt().coerceAtLeast(0)
    return "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"
}

private fun ReaderFontFamily.toComposeFontFamily(): FontFamily = when (this) {
    ReaderFontFamily.SYSTEM -> FontFamily.Default
    ReaderFontFamily.SERIF -> FontFamily.Serif
    ReaderFontFamily.SANS -> FontFamily.SansSerif
}

@Composable
fun PlayerScreen(vm: PlayerViewModel, ui: UiState) {
    val story = ui.activeStory ?: return
    val colors = MiuixTheme.colorScheme
    val dark = LocalUiStyleConfig.current.isDark
    val seed = rememberCoverSeedColor(story.coverUrl, colors.primary)
    val backdrop = remember(colors.surface, colors.primaryContainer, seed, dark) {
        Brush.verticalGradient(
            listOf(
                lerp(colors.surface, seed, if (dark) 0.18f else 0.25f),
                lerp(colors.surface, colors.primaryContainer, if (dark) 0.23f else 0.43f),
                lerp(colors.surface, seed, if (dark) 0.13f else 0.17f),
            ),
        )
    }

    val lyrics = if (ui.playerLayoutStyle == PlayerLayoutStyle.KARAOKE) !ui.isKaraoke else ui.isKaraoke
    val compactCover = ui.playerLayoutStyle == PlayerLayoutStyle.NIGHT
    val body: @Composable (Modifier) -> Unit = { modifier ->
        if (lyrics) {
            KaraokeLyricsList(
                vm = vm,
                ui = ui,
                modifier = modifier,
                contentPadding = PaddingValues(top = 14.dp, bottom = 20.dp),
                onActiveLineClick = vm::togglePlay,
            )
        } else {
            BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
                val artSize = minOf(
                    maxWidth * (if (compactCover) 0.70f else 0.92f),
                    maxHeight * 0.90f,
                    if (compactCover) 280.dp else 440.dp,
                )
                if (artSize > 0.dp) InteractiveArtworkStage(vm, story, ui, artSize)
            }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(backdrop)
            .statusBarsPadding().displayCutoutPadding().navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val wide = maxWidth > maxHeight && maxWidth >= 600.dp
        val compactControls = maxHeight < 620.dp
        Column(
            Modifier.widthIn(max = if (wide) 960.dp else 580.dp)
                .fillMaxSize().padding(horizontal = 24.dp),
        ) {
            ImmersivePlayerHeader(vm, ui, story)
            PlaybackStatusNotices(ui = ui, onRetry = vm::togglePlay)

            if (wide) {
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    body(Modifier.weight(1f).fillMaxHeight())
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        ImmersivePlayerControls(vm, ui, lyrics, compact = true)
                    }
                }
            } else {
                body(Modifier.weight(1f).fillMaxWidth())
                ImmersivePlayerControls(vm, ui, lyrics, compact = compactControls)
            }
        }
    }
}

@Composable
private fun ImmersivePlayerHeader(vm: PlayerViewModel, ui: UiState, story: Story) {
    val threshold = with(LocalDensity.current) { 36.dp.toPx() }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    Row(
        modifier = Modifier.fillMaxWidth()
            .draggable(
                state = rememberDraggableState { dragDistance += it },
                orientation = Orientation.Vertical,
                onDragStarted = { dragDistance = 0f },
                onDragStopped = {
                    if (dragDistance > threshold) vm.closePlayer()
                    dragDistance = 0f
                },
            )
            .padding(top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CoverArt(story, modifier = Modifier.size(52.dp), corner = 9.dp, sizeHintPx = 160)
        Column(Modifier.weight(1f).clickable { vm.openStoryDetail(story) }) {
            Text(
                story.title,
                style = MiuixTheme.textStyles.title3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.70f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MiuixIconButton(onClick = vm::closePlayer) {
            MiuixIcon(ReaderIcons.ArrowDown, "Thu nhỏ trình phát")
        }
    }
}

@Composable
private fun ImmersivePlayerControls(vm: PlayerViewModel, ui: UiState, lyrics: Boolean, compact: Boolean) {
    val colors = MiuixTheme.colorScheme
    val sleepActive = ui.sleepTimer != null || ui.sleepMode != SleepMode.OFF
    var showMenu by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIconButton(onClick = vm::toggleKaraoke) {
            MiuixIcon(
                ReaderIcons.Notes,
                if (lyrics) "Hiện bìa truyện" else "Hiện lời truyện",
                tint = if (lyrics) colors.primary else colors.onSurface.copy(alpha = 0.72f),
            )
        }
        MiuixIconButton(onClick = { vm.openSheet("voice") }) {
            MiuixIcon(ReaderIcons.Microphone, "Chọn giọng đọc", tint = colors.onSurface.copy(alpha = 0.72f))
        }
    }

    PlayerProgressSection(vm)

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
        PlayerAction(ReaderIcons.Cycle, "Lặp chương", active = ui.loop, onClick = vm::toggleLoop)
        PlayerAction(ReaderIcons.PlaybackSpeed, "Tốc độ đọc", active = abs(ui.speed - 1f) > 0.02f) {
            vm.openSheet("speed")
        }
        PlayerAction(ReaderIcons.Tune, "Âm thanh và lời truyện") { vm.openSheet("audio") }
        PlayerAction(ReaderIcons.ListView, "Danh sách chương") { vm.openSheet("chapters") }
        Box {
            PlayerAction(ReaderIcons.More, "Tuỳ chọn trình phát", active = sleepActive) { showMenu = true }
            WindowListPopup(
                show = showMenu,
                onDismissRequest = { showMenu = false },
                enableWindowDim = false,
            ) {
                BasicComponent(title = "Hẹn giờ", onClick = {
                    showMenu = false
                    vm.openSheet("sleep")
                })
                BasicComponent(title = "Nghe lại", onClick = {
                    showMenu = false
                    vm.replay()
                })
            }
        }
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
    val listState = rememberLazyListState()

    LaunchedEffect(ui.activeSentenceIndex, ui.isPlaying, ui.karaokeAutoScroll) {
        if (!ui.karaokeAutoScroll || !ui.isPlaying) return@LaunchedEffect
        val target = ui.activeSentenceIndex
        if (target !in lines.indices) return@LaunchedEffect
        if (listState.isScrollInProgress) return@LaunchedEffect
        val viewport = listState.layoutInfo.viewportSize.height
        val anchor = if (viewport > 0) -(viewport * 0.34f).toInt() else -180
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
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        itemsIndexed(lines, key = { i, _ -> i }, contentType = { _, _ -> "archive_lyric" }) { i, line ->
            val distance = abs(i - ui.activeSentenceIndex)
            val active = distance == 0
            val smooth = styleConfig.smoothAnimations
            val targetAlpha = when (distance) {
                0 -> 1f
                1 -> 0.65f
                2 -> 0.50f
                else -> 0.40f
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
                        .noGrayCombinedClick(
                            onClick = {
                                if (active) onActiveLineClick() else vm.seekToSentence(i)
                            },
                            onLongClick = {
                                haptics.tick()
                                menuSentenceIndex = i
                            },
                        )
                        .padding(vertical = 10.dp),
                    fontFamily = fontFamily,
                    fontSize = ui.karaokeFontSize.sp,
                    lineHeight = (ui.karaokeFontSize * 1.35f).sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = lineColor,
                )

                WindowListPopup(
                    onDismissRequest = { menuSentenceIndex = null },
                    show = menuSentenceIndex == i,
                    enableWindowDim = false,
                ) {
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

@Composable
private fun InteractiveArtworkStage(
    vm: PlayerViewModel,
    story: Story,
    ui: UiState,
    artSize: Dp,
) {
    Card(
        modifier = Modifier.size(artSize),
        insideMargin = PaddingValues(0.dp),
        onClick = vm::togglePlay,
    ) {
        if (ui.playerSeekStyle == PlayerSeekStyle.VINYL) {
            VinylDiscArtwork(
                vm = vm,
                story = story,
                modifier = Modifier.fillMaxSize(),
                isPlaying = ui.isPlaying,
            )
        } else {
            CoverArt(story, modifier = Modifier.fillMaxSize(), corner = 0.dp, sizeHintPx = 640)
        }
    }
}

private val VINYL_GROOVE_FACTORS = listOf(0.93f, 0.87f, 0.81f, 0.75f)

@Composable
private fun VinylProgressRing(
    vm: PlayerViewModel,
    trackColor: Color,
    progressColor: Color,
    modifier: Modifier = Modifier,
) {
    val liveProgress by vm.progressUi.collectAsStateSafe()
    val density = LocalDensity.current
    val strokePx = remember(density) { with(density) { 4.dp.toPx() } }
    val stroke = remember(strokePx) { Stroke(width = strokePx, cap = StrokeCap.Round) }

    Canvas(modifier) {
        val inset = strokePx / 2f
        val arcSize = size.copy(width = size.width - strokePx, height = size.height - strokePx)
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = stroke,
        )
        val p = liveProgress.progress.coerceIn(0f, 1f)
        if (p > 0f) {
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * p,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = stroke,
            )
        }
    }
}

@Composable
private fun VinylDiscArtwork(
    vm: PlayerViewModel,
    story: Story,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val cs = MiuixTheme.colorScheme
    val angleState = rememberVinylRotationAngle(isPlaying = isPlaying, cycleDurationMs = 12_000)
    val density = LocalDensity.current
    val grooveStroke = remember(density) { Stroke(width = with(density) { 1.2.dp.toPx() }) }
    val accentGrooveStroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // Outer circular progress track around the vinyl disc
        VinylProgressRing(
            vm = vm,
            trackColor = cs.surfaceVariant.copy(alpha = 0.65f),
            progressColor = cs.primary,
            modifier = Modifier.fillMaxSize(),
        )

        // Spinning dark vinyl platter + grooves + circular center cover art + spindle hole
        Box(
            modifier = Modifier
                .fillMaxSize(0.92f)
                .graphicsLayer { rotationZ = angleState.value }
                .clip(CircleShape)
                .background(Color(0xFF141418)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                val grooveColor = Color.White.copy(alpha = 0.08f)
                VINYL_GROOVE_FACTORS.forEach { factor ->
                    drawCircle(
                        color = grooveColor,
                        radius = radius * factor,
                        center = center,
                        style = grooveStroke,
                    )
                }
                drawCircle(
                    color = cs.primary.copy(alpha = 0.28f),
                    radius = radius * 0.69f,
                    center = center,
                    style = accentGrooveStroke,
                )
            }

            CoverArt(
                colorHex = story.color,
                imageUrl = story.coverUrl,
                modifier = Modifier.fillMaxSize(0.66f),
                corner = 200.dp,
                label = null,
                sizeHintPx = 600,
                fallbackKey = story.id,
                shape = CircleShape,
            )

            // Vinyl center spindle ring & hole
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1C1C22).copy(alpha = 0.92f))
                    .border(2.dp, cs.surface.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(cs.surface),
                )
            }
        }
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
private fun PlayerProgressSection(
    vm: PlayerViewModel,
) {
    val cs = MiuixTheme.colorScheme
    val liveProgress by vm.progressUi.collectAsStateSafe()
    var dragValue by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(dragValue) {
        val v = dragValue ?: return@LaunchedEffect
        // The upstream slider's accessibility action calls onValueChange without a finish event.
        delay(600)
        vm.seekTo(v)
        if (dragValue == v) dragValue = null
    }

    val currentProgress = (dragValue ?: liveProgress.progress).coerceIn(0f, 1f)
    val durationMs = liveProgress.durationMs.coerceAtLeast(1L)
    val shownPosMs = if (dragValue != null) (currentProgress * durationMs).toLong() else liveProgress.positionMs

    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Slider(
            value = currentProgress,
            onValueChange = { dragValue = it },
            onValueChangeFinished = {
                dragValue?.let(vm::seekTo)
                dragValue = null
            },
            modifier = Modifier.fillMaxWidth(),
            height = 18.dp,
            colors = SliderDefaults.sliderColors(
                foregroundColor = cs.onSurface.copy(alpha = 0.70f),
                backgroundColor = cs.onSurface.copy(alpha = 0.19f),
                thumbColor = cs.onSurface,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val tint = cs.onSurface.copy(alpha = 0.68f)
            Text(fmtMs(shownPosMs), style = MiuixTheme.textStyles.body2, color = tint)
            Text(fmtMs(durationMs), style = MiuixTheme.textStyles.body2, color = tint)
        }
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
        MiuixIconButton(onClick = vm::prevChapter, enabled = ui.playback.hasPrevious, modifier = Modifier.size(54.dp)) {
            MiuixIcon(
                ReaderIcons.JumpPrevious,
                "Chương trước",
                tint = if (ui.playback.hasPrevious) colors.onSurface else colors.disabledOnSurface,
                modifier = Modifier.size(28.dp),
            )
        }
        MiuixIconButton(onClick = vm::togglePlay, modifier = Modifier.size(if (compact) 60.dp else 76.dp)) {
            if (ui.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(30.dp),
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
                        if (playing) ReaderIcons.Pause else ReaderIcons.Play,
                        if (playing) "Tạm dừng" else "Phát",
                        tint = colors.onSurface,
                        modifier = Modifier.size(if (compact) 36.dp else 44.dp),
                    )
                }
            }
        }
        MiuixIconButton(onClick = vm::nextChapter, enabled = ui.playback.hasNext, modifier = Modifier.size(54.dp)) {
            MiuixIcon(
                ReaderIcons.JumpNext,
                "Chương sau",
                tint = if (ui.playback.hasNext) colors.onSurface else colors.disabledOnSurface,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

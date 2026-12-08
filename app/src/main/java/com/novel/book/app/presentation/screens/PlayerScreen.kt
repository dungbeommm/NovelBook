package com.novel.book.app.presentation.screens
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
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
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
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
                lerp(colors.surface, seed, if (dark) 0.24f else 0.22f),
                lerp(colors.surface, colors.primaryContainer, if (dark) 0.20f else 0.16f),
                colors.surface,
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
                contentPadding = PaddingValues(top = 24.dp, bottom = 28.dp),
                onActiveLineClick = vm::togglePlay,
            )
        } else {
            Column(
                modifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val artSize = minOf(
                        maxWidth * (if (compactCover) 0.70f else 0.94f),
                        maxHeight,
                        if (compactCover) 280.dp else 440.dp,
                    )
                    if (artSize > 0.dp) InteractiveArtworkStage(vm, story, ui, artSize)
                }
                PlayerTitle(
                    vm = vm,
                    ui = ui,
                    story = story,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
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
            ImmersivePlayerHeader(vm, ui, story, showCover = lyrics)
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
private fun ImmersivePlayerHeader(vm: PlayerViewModel, ui: UiState, story: Story, showCover: Boolean) {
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
            .padding(top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showCover) {
            CoverArt(
                story,
                modifier = Modifier.size(60.dp).clip(nbControlShape(14.dp))
                    .clickable { vm.openStoryDetail(story) },
                corner = 14.dp,
                sizeHintPx = 192,
            )
            PlayerTitle(vm, ui, story, Modifier.weight(1f))
        } else {
            Spacer(Modifier.weight(1f))
        }
        MiuixIconButton(onClick = vm::closePlayer, modifier = Modifier.size(44.dp)) {
            MiuixIcon(ReaderIcons.PageDown, "Thu nhỏ trình phát", Modifier.size(24.dp))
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
            ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
            style = MiuixTheme.textStyles.title3,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            story.title,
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
                ReaderIcons.Notes,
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
        PlayerAction(ReaderIcons.Refresh, "Lặp chương", active = ui.loop, onClick = vm::toggleLoop)
        PlayerAction(ReaderIcons.SpeedConversion, "Tốc độ đọc", active = abs(ui.speed - 1f) > 0.02f) {
            vm.openSheet("speed")
        }
        PlayerAction(ReaderIcons.Tune, "Âm thanh và lời truyện") { vm.openSheet("audio") }
        PlayerAction(ReaderIcons.Playlist, "Danh sách chương") { vm.openSheet("chapters") }
        PlayerAction(ReaderIcons.More, "Tuỳ chọn trình phát", active = sleepActive) {
            vm.openSheet("player_options")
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
private fun PlayerProgressSection(vm: PlayerViewModel, ui: UiState) {
    val liveProgress by vm.progressUi.collectAsStateSafe()
    val duration = liveProgress.durationMs
    var preview by remember(ui.activeStory?.id, ui.chapterNumber) { mutableStateOf<Float?>(null) }
    val shownProgress = (preview ?: liveProgress.progress).coerceIn(0f, 1f)
    val position = preview?.let { (it.toDouble() * duration).toLong() } ?: liveProgress.positionMs
    val tint = MiuixTheme.colorScheme.onSurfaceVariantSummary

    Column(Modifier.fillMaxWidth()) {
        HyperProgressBar(
            progress = shownProgress,
            enabled = duration > 0L,
            seeking = preview != null,
            smoothAnimations = ui.smoothAnimations,
            gestureKey = ui.activeStory?.id to ui.chapterNumber,
            onPreview = { preview = it },
            onSeek = vm::seekTo,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmtMs(position), style = MiuixTheme.textStyles.footnote1, color = tint)
            Text(
                if (duration > 0L) fmtMs(duration) else "–:–",
                style = MiuixTheme.textStyles.footnote1,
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
    val tint = MiuixTheme.colorScheme.onSurface
    val trackHeight by animateDpAsState(
        targetValue = if (seeking) 12.dp else 6.dp,
        animationSpec = if (smoothAnimations) tween(160) else snap(),
        label = "playerTrackHeight",
    )

    Canvas(
        Modifier.fillMaxWidth().height(36.dp)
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
        val height = trackHeight.toPx().coerceAtMost(size.width)
        val top = (size.height - height) / 2f
        val corner = CornerRadius(height / 2f)
        val fillWidth = height + (size.width - height) * progress
        drawRoundRect(tint.copy(alpha = 0.25f), Offset(0f, top), Size(size.width, height), corner)
        if (enabled) {
            drawRoundRect(
                color = tint.copy(alpha = if (seeking) 0.90f else 0.76f),
                topLeft = Offset(if (rtl) size.width - fillWidth else 0f, top),
                size = Size(fillWidth, height),
                cornerRadius = corner,
            )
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
                ReaderIcons.PreviousPlayback,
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
                ReaderIcons.NextPlayback,
                "Chương sau",
                tint = if (ui.playback.hasNext) colors.onSurface else colors.disabledOnSurface,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

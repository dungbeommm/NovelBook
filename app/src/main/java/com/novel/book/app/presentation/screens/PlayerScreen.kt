package com.novel.book.app.presentation.screens
import com.novel.book.app.presentation.components.readerPressClick
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.LocalReaderMessage
import com.novel.book.app.R
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.SleepMode
import com.novel.book.app.model.Story
import com.novel.book.app.presentation.LocalPlayerReveal
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.SleepTimerAction
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.components.ReaderGlassAction
import com.novel.book.app.presentation.components.ReaderGlassActionBar
import com.novel.book.app.presentation.components.ReaderPlayPauseButton
import com.novel.book.app.presentation.components.ReaderChapterSkipIcon
import com.novel.book.app.presentation.components.TransportButton
import com.novel.book.app.presentation.components.SkipFeedback
import com.novel.book.app.presentation.components.rememberSkipFeedback
import com.novel.book.app.presentation.components.noGrayClick
import com.novel.book.app.presentation.components.noGrayCombinedClick
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.UiPerformancePolicy
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.openSettingsRoute
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.presentation.useReaderWideLayout
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.rememberCoverSeedColor
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private fun fmtMs(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    val hours = seconds / 3600
    val minutes = (seconds / 60 % 60).toString().padStart(2, '0')
    val remainder = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:$minutes:$remainder" else "$minutes:$remainder"
}

@Composable
internal fun rememberPlayerBackdropColors(story: Story): List<Color> {
    val colors = MiuixTheme.colorScheme
    val dark = LocalUiStyleConfig.current.isDark
    val seed = rememberCoverSeedColor(story.coverUrl, colors.primary)
    return remember(colors.surface, colors.primaryContainer, seed, dark) {
        listOf(
            lerp(colors.surface, seed, if (dark) 0.24f else 0.22f),
            lerp(colors.surface, colors.primaryContainer, if (dark) 0.20f else 0.16f),
            colors.surface,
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
    selectedSentenceIndex: Int?,
    onSelectSentence: (Int?) -> Unit,
    actionBarBackdrop: Backdrop?,
) {
    val story = ui.activeStory ?: return
    val lyrics = ui.isKaraoke
    val wide = useReaderWideLayout()
    LaunchedEffect(lyrics, ui.isPlayerOpen, ui.sheet, ui.standaloneSettingsRoute) {
        if (!lyrics || !ui.isPlayerOpen || ui.sheet != null || ui.standaloneSettingsRoute != null) {
            onSelectSentence(null)
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pullDownPlayer(ui.isPlayerOpen && ui.sheet == null) { vm.closePlayer() }
            .statusBarsPadding().displayCutoutPadding().navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val compactControls = maxHeight < 620.dp
        Column(
            Modifier.widthIn(max = if (wide) 960.dp else 580.dp)
                .fillMaxSize().padding(horizontal = if (wide) 16.dp else 24.dp),
        ) {
            if (wide) {
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        PlayerPlaybackStatus(ui)
                        AnimatedContent(
                            targetState = lyrics,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            transitionSpec = {
                                if (ui.smoothAnimations) fadeIn(tween(180)) togetherWith fadeOut(tween(130))
                                else EnterTransition.None togetherWith ExitTransition.None
                            },
                            label = "landscapePlayerArtwork",
                        ) { showLyrics ->
                            if (showLyrics) {
                                KaraokeLyricsList(
                                    vm, ui, Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                                    onActiveLineClick = vm::togglePlay,
                                    selectedSentenceIndex = selectedSentenceIndex,
                                    onSelectSentence = onSelectSentence,
                                    actionBarBackdrop = actionBarBackdrop,
                                )
                            } else {
                                PlayerModeContent(
                                    vm, ui, story, false, Modifier.fillMaxSize(),
                                    dockArtwork, dockLabels, dockPlatter, animateVinyl, showTitle = false,
                                )
                            }
                        }
                    }
                    BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                        val controlHeight = maxHeight
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .heightIn(min = controlHeight)
                                .padding(top = 8.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PlayerTitle(vm, ui, story, Modifier.weight(1f).then(dockLabels))
                                    PlayerVoiceButton(vm)
                                    PlayerLyricsToggle(vm, lyrics)
                                }
                                PlaybackStatusNotices(ui = ui, onRetry = vm::togglePlay)
                            }
                            ImmersivePlayerControls(vm, ui, lyrics, compact = compactControls, inLandscape = true)
                        }
                    }
                }
            } else {
                PlayerPlaybackStatus(ui)
                PlaybackStatusNotices(ui = ui, onRetry = vm::togglePlay)
                PlayerModeTransition(
                    vm, ui, story, lyrics, Modifier.weight(1f).fillMaxWidth(),
                    dockArtwork, dockLabels, dockPlatter, animateVinyl,
                    selectedSentenceIndex, onSelectSentence, actionBarBackdrop,
                )
                ImmersivePlayerControls(vm, ui, lyrics, compact = compactControls)
            }
        }
    }
}

@Composable
private fun PlayerPlaybackStatus(ui: UiState) {
    val status = when {
        ui.isBuffering -> "Đang tải"
        ui.isPlaying -> "Đang phát"
        else -> "Đang tạm dừng"
    }
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            status,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MiuixTheme.textStyles.title4,
            color = MiuixTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun Modifier.pullDownPlayer(enabled: Boolean, onClose: () -> Unit): Modifier {
    val close by rememberUpdatedState(onClose)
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
        if (distance >= threshold || (distance >= flickDistance && velocity >= flickSpeed)) close()
        if (reveal?.draggingClosed == true && reveal.dragging) {
            reveal.releaseVelocityPx = velocity
            reveal.released = true
            reveal.dragging = false
        }
        distance = 0f
    }

    val scrollConnection = remember(reveal, enabled, threshold, flickDistance, flickSpeed) {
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
    selectedSentenceIndex: Int?,
    onSelectSentence: (Int?) -> Unit,
    actionBarBackdrop: Backdrop?,
) {
    if (!ui.smoothAnimations) {
        PlayerModeContent(vm, ui, story, lyrics, modifier, dockArtwork, dockLabels, dockPlatter, animateVinyl,
            selectedSentenceIndex = selectedSentenceIndex, onSelectSentence = onSelectSentence,
            actionBarBackdrop = actionBarBackdrop)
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
                PlayerModeContent(vm, ui, story, showLyrics, Modifier.fillMaxSize(), artwork.then(dockArtwork), title.then(dockLabels), dockPlatter, animateVinyl,
                    selectedSentenceIndex = selectedSentenceIndex, onSelectSentence = onSelectSentence,
                    actionBarBackdrop = actionBarBackdrop)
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
    showTitle: Boolean = true,
    selectedSentenceIndex: Int? = null,
    onSelectSentence: (Int?) -> Unit = {},
    actionBarBackdrop: Backdrop? = null,
) {
    Column(modifier) {
        if (lyrics) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CoverArt(
                    story,
                    modifier = Modifier.size(56.dp).then(sharedArtwork).clip(nbControlShape(12.dp))
                        .readerPressClick { vm.openStoryDetail(story) },
                    corner = 12.dp,
                    sizeHintPx = 640,
                )
                PlayerTitle(vm, ui, story, Modifier.weight(1f).then(sharedTitle))
            }
            KaraokeLyricsList(
                vm = vm,
                ui = ui,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                onActiveLineClick = vm::togglePlay,
                selectedSentenceIndex = selectedSentenceIndex,
                onSelectSentence = onSelectSentence,
                actionBarBackdrop = actionBarBackdrop,
            )
        } else {
            val vinyl = ui.playerSeekStyle == PlayerSeekStyle.VINYL
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                val artWidth = minOf(
                    maxWidth * 0.92f,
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
                            modifier = Modifier.size(artWidth).readerPressClick(onClick = vm::togglePlay),
                        )
                    } else {
                        val shape = nbControlShape(24.dp)
                        CoverArt(
                            story,
                            modifier = Modifier.size(artWidth, artWidth / 0.74f).then(sharedArtwork)
                                .shadow(12.dp, shape).clip(shape).readerPressClick(onClick = vm::togglePlay),
                            corner = 24.dp,
                            sizeHintPx = 640,
                        )
                    }
                }
            }
            if (showTitle) {
                PlayerTitle(
                    vm, ui, story,
                    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp).then(sharedTitle),
                )
            }
        }
    }
}

@Composable
private fun PlayerTitle(vm: PlayerViewModel, ui: UiState, story: Story, modifier: Modifier) {
    Column(
        modifier.readerPressClick { vm.openStoryDetail(story) },
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            story.title,
            style = MiuixTheme.textStyles.title3,
            color = MiuixTheme.colorScheme.onSurface,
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
private fun ImmersivePlayerControls(
    vm: PlayerViewModel,
    ui: UiState,
    lyrics: Boolean,
    compact: Boolean,
    inLandscape: Boolean = false,
) {
    val sleepActive = ui.sleepTimer != null || ui.sleepMode != SleepMode.OFF

    if (!inLandscape) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerLyricsToggle(vm, lyrics)
            PlayerVoiceButton(vm)
        }
    }

    PlayerProgressSection(vm, ui)

    PlayerTransportRow(
        vm = vm,
        ui = ui,
        compact = compact,
        inLandscape = inLandscape,
        modifier = Modifier.padding(top = if (inLandscape) 0.dp else if (compact) 4.dp else 12.dp),
    )

    Row(
        Modifier.fillMaxWidth().padding(top = if (inLandscape) 0.dp else if (compact) 4.dp else 14.dp, bottom = 6.dp),
        horizontalArrangement = if (inLandscape) Arrangement.SpaceEvenly else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerLoopButton(ui.loop, vm::toggleLoop)
        SleepTimerAction(vm.countdown, if (sleepActive) MiuixTheme.colorScheme.primary
            else MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f)) { vm.openSheet("sleep") }
        PlayerAction(ReaderIcons.Audio, "Âm thanh", active = abs(ui.speed - 1f) > 0.02f) {
            vm.openSheet("speed")
        }
        PlayerAction(ReaderIcons.Book, "Chuyển sang đọc chữ", onClick = vm::openTextReader)
        PlayerAction(ReaderIcons.Playlist, "Danh sách chương") { vm.openSheet("chapters") }
        PlayerAction(ReaderIcons.More, "Tuỳ chọn trình phát") { vm.openSheet("player_options") }
    }
}

@Composable
private fun PlayerVoiceButton(vm: PlayerViewModel) {
    MiuixIconButton(onClick = { vm.openSheet("voice") }) {
        MiuixIcon(
            ReaderIcons.Microphone,
            "Chọn giọng đọc",
            tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun PlayerLyricsToggle(vm: PlayerViewModel, lyrics: Boolean) {
    val colors = MiuixTheme.colorScheme
    MiuixIconButton(onClick = vm::toggleKaraoke) {
        MiuixIcon(
            if (lyrics) ReaderIcons.Book else ReaderIcons.Notes,
            if (lyrics) "Hiện bìa truyện" else "Hiện lời truyện",
            tint = if (lyrics) colors.primary else colors.onSurface.copy(alpha = 0.72f),
        )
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
            modifier = Modifier.size(28.dp),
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
    selectedSentenceIndex: Int?,
    onSelectSentence: (Int?) -> Unit,
    actionBarBackdrop: Backdrop?,
) {
    val cs = MiuixTheme.colorScheme
    val selectedIndex = selectedSentenceIndex?.takeIf { it in ui.sentences.indices }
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

    LaunchedEffect(ui.activeSentenceIndex, ui.isPlaying, ui.karaokeAutoScroll, selectedIndex) {
        if (selectedIndex != null || !ui.karaokeAutoScroll || !ui.isPlaying) return@LaunchedEffect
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
    val showMessage = LocalReaderMessage.current
    val haptics = rememberHaptics()
    val lineShape = nbControlShape(16.dp)
    val activeBgColor = remember(cs.onSurface) { cs.onSurface.copy(alpha = 0.055f) }
    val fontSizeSp = ui.karaokeFontSize.sp
    val lineHeightSp = (ui.karaokeFontSize * 1.44f).sp

    // The action bar takes space inside the lyric pane, so it never covers
    // the transport buttons or scrubber below it (or beside it in landscape).
    Column(modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(lines, key = { i, _ -> i }, contentType = { _, _ -> "archive_lyric" }) { i, line ->
                val distance = abs(i - ui.activeSentenceIndex)
                val active = distance == 0
                val isSelected = selectedIndex == i
                val lineAlpha = when {
                    isSelected || distance == 0 -> 1f
                    distance == 1 -> 0.75f
                    distance == 2 -> 0.64f
                    else -> 0.56f
                }
                Text(
                    text = line,
                    modifier = Modifier.fillMaxWidth()
                        .clip(lineShape)
                        .background(if (isSelected) cs.primary.copy(alpha = 0.12f)
                            else if (active) activeBgColor else Color.Transparent)
                        .semantics { selected = isSelected }
                        .noGrayCombinedClick(
                            onClick = {
                                if (selectedIndex != null) onSelectSentence(null)
                                else if (active) onActiveLineClick() else vm.seekToSentence(i)
                            },
                            onLongClick = {
                                if (i in ui.sentences.indices) {
                                    haptics.tick()
                                    onSelectSentence(i)
                                }
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .graphicsLayer { alpha = lineAlpha },
                    fontSize = fontSizeSp,
                    lineHeight = lineHeightSp,
                    fontWeight = if (active || isSelected) FontWeight.Medium else FontWeight.Normal,
                    color = cs.onSurface,
                )
            }
        }
        ReaderGlassActionBar(
            items = listOf(
                ReaderGlassAction(ReaderIcons.PlayFill, "Đọc từ đây", contentDescription = "Đọc từ câu này"),
                ReaderGlassAction(ReaderIcons.Copy, "Sao chép", contentDescription = "Sao chép câu"),
                ReaderGlassAction(ReaderIcons.Microphone, "Sửa phát âm"),
                ReaderGlassAction(ReaderIcons.Close1, "Hủy", contentDescription = "Hủy chọn câu"),
            ),
            modifier = Modifier.fillMaxWidth(),
            visible = selectedIndex != null && ui.isPlayerOpen && ui.sheet == null && ui.standaloneSettingsRoute == null,
            defaultWindowInsetsPadding = false,
            explicitBackdrop = actionBarBackdrop,
            onAction = { action ->
                selectedIndex?.let { i ->
                    val line = ui.sentences.getOrNull(i)
                    onSelectSentence(null)
                    if (line != null) {
                        when (action) {
                            0 -> vm.seekToSentence(i)
                            1 -> {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Câu truyện", line))
                                showMessage("Đã sao chép câu", false)
                            }
                            2 -> {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Câu cần sửa phát âm", line))
                                showMessage("Đã sao chép câu. Hãy thêm câu vào Quy tắc phát âm.", false)
                                vm.openSettingsRoute(SettingsRoute.PRONUNCIATION)
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun rememberVinylRotationAngle(
    isPlaying: Boolean,
    cycleDurationMs: Int = 12_000,
): State<Float> {
    val rotation = remember { Animatable(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(isPlaying, cycleDurationMs, lifecycle) {
        if (!isPlaying) {
            rotation.stop()
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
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
    }
    return rotation.asState()
}

private val VINYL_GROOVE_FACTORS = listOf(0.93f, 0.87f, 0.81f, 0.75f)

private val VINYL_GROOVE_COLOR = Color(0x17FFFFFF)

@Composable
internal fun VinylPlatter(modifier: Modifier) {
    val primaryGroove = MiuixTheme.colorScheme.primary.copy(alpha = 0.24f)
    Box(
        modifier
            .shadow(14.dp, CircleShape)
            .background(Color(0xFF151519), CircleShape)
            .drawWithCache {
                val radius = size.minDimension / 2f
                val groove = Stroke(width = 1.dp.toPx())
                onDrawBehind {
                    VINYL_GROOVE_FACTORS.forEach { factor ->
                        drawCircle(VINYL_GROOVE_COLOR, radius = radius * factor, style = groove)
                    }
                    drawCircle(primaryGroove, radius = radius * 0.69f, style = groove)
                }
            },
    )
}

@Composable
private fun VinylDiscArtwork(
    story: Story,
    isRotating: Boolean,
    sharedArtwork: Modifier,
    platterModifier: Modifier,
    modifier: Modifier = Modifier,
) {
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
internal fun HyperProgressBar(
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
            modifier = Modifier.size(28.dp),
            tint = if (loop) colors.primary else colors.onSurface.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun PlayerTransportRow(
    vm: PlayerViewModel,
    ui: UiState,
    compact: Boolean,
    inLandscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val skipSize = if (inLandscape) 46.dp else 54.dp
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val feedback = rememberSkipFeedback(ui.chapterNumber, ui.smoothAnimations, !ui.isBuffering, ui.chapterLoadError != null)
        ChapterSkipButton(true, ui.playback.hasPrevious, ui.smoothAnimations, skipSize, feedback, ui.chapterNumber, vm::prevChapter)

        ReaderPlayPauseButton(
            playing = ui.isPlaying,
            buffering = ui.isBuffering,
            smooth = ui.smoothAnimations,
            size = if (inLandscape && compact) 54.dp else if (compact) 60.dp else 76.dp,
            iconSize = if (compact) 32.dp else 40.dp,
            tint = MiuixTheme.colorScheme.onSurface,
            onClick = vm::togglePlay,
        )

        ChapterSkipButton(false, ui.playback.hasNext, ui.smoothAnimations, skipSize, feedback, ui.chapterNumber, vm::nextChapter)
    }
}

@Composable
private fun ChapterSkipButton(previous: Boolean, enabled: Boolean, smooth: Boolean, size: Dp, feedback: SkipFeedback, item: Any, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val tint = if (enabled) colors.onSurface else colors.disabledOnSurface
    TransportButton(size, smooth, enabled, feedback.click(previous, item, onClick)) {
        ReaderChapterSkipIcon(previous, 25.dp, tint, if (previous) "Chương trước" else "Chương sau", feedback)
    }
}

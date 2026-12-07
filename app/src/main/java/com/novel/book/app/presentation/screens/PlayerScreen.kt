package com.novel.book.app.presentation.screens
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawWithCache
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.PI
import com.novel.book.app.presentation.openSettingsRoute
import com.novel.book.app.presentation.components.noGrayCombinedClick
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ContentCopy
import android.widget.Toast
import android.content.Context
import android.content.ClipboardManager
import android.content.ClipData
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subject
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.os.Build
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.novel.book.app.model.PlayerLayoutStyle
import com.novel.book.app.model.PlayerSeekStyle
import com.novel.book.app.model.ReaderFontFamily
import com.novel.book.app.presentation.openStoryDetail
import com.novel.book.app.model.SleepMode
import com.novel.book.app.model.Story
import com.novel.book.app.presentation.PlayerViewModel
import com.novel.book.app.presentation.UiState
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.components.CoverArt
import com.novel.book.app.presentation.components.M3ExpressiveSlider
import com.novel.book.app.presentation.components.Radii
import com.novel.book.app.presentation.components.WaveSeekBar
import com.novel.book.app.presentation.components.noGrayClick
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import com.novel.book.app.presentation.motion.pressScale
import com.novel.book.app.presentation.motion.Motion
import com.novel.book.app.presentation.motion.UiPerformancePolicy
import com.novel.book.app.presentation.motion.rememberHaptics
import com.novel.book.app.presentation.motion.renderScale
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import com.novel.book.app.presentation.theme.hex
import com.novel.book.app.presentation.theme.nbAppBackground
import com.novel.book.app.presentation.theme.nbControlShape
import com.novel.book.app.presentation.theme.nbPillButtonSurface
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import com.novel.book.app.presentation.theme.rememberCoverSeedColor
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private fun fmtMs(ms: Long): String {
    val sec = (ms / 1000).toInt().coerceAtLeast(0)
    return "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"
}

private fun ReaderFontFamily.toComposeFontFamily(): FontFamily = when (this) {
    ReaderFontFamily.SYSTEM -> FontFamily.Default
    ReaderFontFamily.SERIF -> FontFamily.Serif
    ReaderFontFamily.SANS -> FontFamily.SansSerif
}

/**
 * Full-screen audio player supporting [PlayerLayoutStyle] (`FULL`, `KARAOKE`, `NIGHT`)
 * and [PlayerSeekStyle] (`WAVE`, `LINEAR`, `VINYL`), preserving cover palette backdrop,
 * pull-down collapse via [PlayerMorphHost], tap-cover play/pause, swipe-cover chapter skip,
 * and karaoke reading controls.
 */
@Composable
fun PlayerScreen(vm: PlayerViewModel, ui: UiState) {
    val story = ui.activeStory ?: return
    val styleConfig = LocalUiStyleConfig.current
    val baseScheme = MaterialTheme.colorScheme
    val isClassicMinimal = ui.playerLayoutStyle == PlayerLayoutStyle.NIGHT
    val isNightLayout = false
    val activeScheme = baseScheme

    MaterialTheme(colorScheme = activeScheme) {
        val cs = MaterialTheme.colorScheme
        val tintTarget = rememberCoverSeedColor(
            imageUrl = story.coverUrl.ifBlank { null },
            fallback = hex(story.color),
        )
        val tint by animateColorAsState(
            targetValue = tintTarget,
            animationSpec = Motion.effectsColorSlow(styleConfig.smoothAnimations),
            label = "playerAmbientTint",
        )
        val rootBackdropModifier = Modifier.fillMaxSize().nbAppBackground()

        Box(rootBackdropModifier) {
            if (ui.playerBlur > 0 && story.coverUrl.isNotBlank()) {
                val backgroundAlpha = (0.08f + ui.playerBlur * 0.0032f).coerceIn(0.08f, 0.30f)
                val blurDp = (ui.playerBlur * 0.45f).coerceIn(8f, 28f).dp
                CoverArt(
                    colorHex = story.color,
                    imageUrl = story.coverUrl,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(blurDp) else Modifier)
                        .graphicsLayer {
                            alpha = backgroundAlpha
                            scaleX = 1.14f
                            scaleY = 1.14f
                        },
                    corner = 0.dp,
                    label = null,
                    sizeHintPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 128 else 72,
                    fallbackKey = story.id,
                    shape = RoundedCornerShape(0.dp),
                )
            }
            PlayerMeshBackdrop(
                primaryTint = tint,
                secondaryTint = cs.primary,
                tertiaryTint = cs.tertiary,
                surfaceColor = cs.surface,
                animate = ui.isPlaying && styleConfig.smoothAnimations,
                isDark = styleConfig.isDark,
                modifier = Modifier.fillMaxSize(),
            )
            if (isNightLayout) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x550B0704)),
                )
            }

            AnimatedContent(
                targetState = Pair(ui.isKaraoke, ui.playerLayoutStyle),
                transitionSpec = { Motion.tabFadeThroughTransform(styleConfig.smoothAnimations, styleConfig.style) },
                label = "playerModeTransition",
            ) { (karaoke, layoutStyle) ->
                if (karaoke) {
                    KaraokeView(vm, ui, story = story, isNight = isNightLayout)
                } else {
                    when (layoutStyle) {
                        PlayerLayoutStyle.KARAOKE -> KaraokeLayoutPlayerView(vm, ui, story = story)
                        PlayerLayoutStyle.FULL -> CoverLayoutPlayerView(vm, ui, story = story, isNight = false, isClassicMinimal = false)
                        PlayerLayoutStyle.NIGHT -> CoverLayoutPlayerView(vm, ui, story = story, isNight = false, isClassicMinimal = true)
                    }
                }
            }
        }
    }
}

/**
 * Dynamic 3-orb ambient mesh gradient driven purely in draw-phase (0 recompositions/frame).
 * Gently breathes while playing and rests softly when paused or reduced-motion is active.
 */
@Composable
private fun PlayerMeshBackdrop(
    primaryTint: Color,
    secondaryTint: Color,
    tertiaryTint: Color,
    surfaceColor: Color,
    animate: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = remember { Animatable(0f) }
    LaunchedEffect(animate) {
        if (!animate) {
            phase.stop()
            return@LaunchedEffect
        }
        val twoPi = (2.0 * PI).toFloat()
        while (isActive) {
            val current = phase.value % twoPi
            phase.snapTo(current)
            val remaining = ((twoPi - current) / twoPi).coerceIn(0.01f, 1f)
            val durationMs = (18_000f * remaining).roundToInt().coerceAtLeast(32)
            phase.animateTo(
                targetValue = twoPi,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
            phase.snapTo(0f)
        }
    }

    val topAlpha = if (isDark) 0.34f else 0.26f
    val midAlpha = if (isDark) 0.22f else 0.18f
    val lowAlpha = if (isDark) 0.16f else 0.12f

    Box(
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val maxDim = maxOf(w, h).coerceAtLeast(1f)
            val r1 = maxDim * 0.62f
            val r2 = maxDim * 0.56f
            val r3 = maxDim * 0.52f
            val orb1Brush = Brush.radialGradient(
                colors = listOf(primaryTint.copy(alpha = topAlpha), Color.Transparent),
                center = Offset.Zero,
                radius = r1,
            )
            val orb2Brush = Brush.radialGradient(
                colors = listOf(secondaryTint.copy(alpha = midAlpha), Color.Transparent),
                center = Offset.Zero,
                radius = r2,
            )
            val orb3Brush = Brush.radialGradient(
                colors = listOf(tertiaryTint.copy(alpha = lowAlpha), Color.Transparent),
                center = Offset.Zero,
                radius = r3,
            )
            val veilBrush = Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.55f to surfaceColor.copy(alpha = 0.28f),
                1.0f to surfaceColor.copy(alpha = 0.72f),
            )
            onDrawBehind {
                if (w <= 0f || h <= 0f) return@onDrawBehind
                val t = phase.value
                translate(
                    left = w * (0.22f + 0.12f * cos(t)),
                    top = h * (0.16f + 0.06f * sin(t)),
                ) {
                    drawCircle(brush = orb1Brush, radius = r1, center = Offset.Zero)
                }
                translate(
                    left = w * (0.78f + 0.10f * sin(t * 0.9f)),
                    top = h * (0.34f + 0.08f * cos(t * 0.8f)),
                ) {
                    drawCircle(brush = orb2Brush, radius = r2, center = Offset.Zero)
                }
                translate(
                    left = w * (0.50f + 0.14f * cos(t + 1.8f)),
                    top = h * (0.72f + 0.07f * sin(t + 1.2f)),
                ) {
                    drawCircle(brush = orb3Brush, radius = r3, center = Offset.Zero)
                }
                drawRect(veilBrush)
            }
        },
    )
}

@Composable
private fun CoverLayoutPlayerView(
    vm: PlayerViewModel,
    ui: UiState,
    story: Story,
    isNight: Boolean,
    isClassicMinimal: Boolean = false,
) {
    val st = story
    val cs = MaterialTheme.colorScheme
    val chapterName = ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" }
    val supporting = if (st.author.isNotBlank()) st.author else st.title

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isTightViewport = maxHeight < 580.dp
        val scrollState = rememberScrollState()
        Column(
            Modifier
                .fillMaxSize()
                .then(if (isTightViewport) Modifier.verticalScroll(scrollState) else Modifier)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
        PlayerHeaderBar(
            title = if (isNight) "Chế độ ban đêm" else "Đang phát",
            subtitle = st.title,
            onCollapse = vm::closePlayer,
            trailingStatus = if (isClassicMinimal) null else formatProviderStatus(ui),
            onOpenDetail = { vm.openStoryDetail(st) },
        )

        PlaybackStatusNotices(ui = ui, onRetry = vm::togglePlay)

        if (isTightViewport) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                val artSize = minOf(this@BoxWithConstraints.maxWidth * 0.52f, 200.dp).coerceAtLeast(120.dp)
                InteractiveArtworkStage(
                    vm = vm,
                    story = st,
                    ui = ui,
                    isNight = isNight,
                    artSize = artSize,
                )
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 120.dp)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                val artSize = if (isClassicMinimal) {
                    minOf(maxWidth * 0.84f, maxHeight * 0.90f, 320.dp)
                } else {
                    minOf(maxWidth * 0.88f, maxHeight * 0.94f, 340.dp)
                }
                InteractiveArtworkStage(
                    vm = vm,
                    story = st,
                    ui = ui,
                    isNight = isNight,
                    artSize = artSize,
                )
            }
        }

        TitleAndQuickVoicesRow(
            chapterName = chapterName,
            supporting = supporting,
            prefetchStatus = if (isClassicMinimal) "" else ui.prefetchStatus,
            onOpenVoice = { vm.openSheet("voice") },
            onOpenAudio = { vm.openSheet("audio") },
        )

        if (isNight && (ui.sleepTimer != null || ui.sleepMode != SleepMode.OFF)) {
            NightSleepActiveBanner(
                ui = ui,
                onClick = { vm.openSheet("sleep") },
            )
        }

        PlayerProgressSection(
            vm = vm,
            seekStyle = ui.playerSeekStyle,
            animateWave = ui.isPlaying,
        )

        PlayerTransportRow(
            vm = vm,
            ui = ui,
            oversized = isNight,
            modifier = Modifier.padding(top = if (isNight) 10.dp else 6.dp),
        )

        Spacer(Modifier.height(if (isNight) 16.dp else 14.dp))

        if (isClassicMinimal) {
            ThreePillBottomBar(vm = vm, ui = ui)
        } else {
            PlayerQuickPillsRow(vm = vm, ui = ui, oversized = isNight)
        }
        }
    }
}

@Composable
private fun KaraokeLayoutPlayerView(vm: PlayerViewModel, ui: UiState, story: Story) {
    val st = story
    val cs = MaterialTheme.colorScheme
    val chapterName = ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" }
    val coverCorner = rememberCoverCornerDp().coerceAtMost(14.dp)

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(bottom = 16.dp),
    ) {
        // Compact header strip with mini cover & title + Voice / Audio quick buttons
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerIconPillButton(
                icon = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Đóng",
                size = 42.dp,
                shape = CircleShape,
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer,
                onClick = vm::closePlayer,
            )
            Spacer(Modifier.width(10.dp))

            if (ui.playerSeekStyle == PlayerSeekStyle.VINYL) {
                MiniVinylArtwork(
                    vm = vm,
                    story = st,
                    isPlaying = ui.isPlaying,
                    size = 46.dp,
                    modifier = Modifier.noGrayClick { vm.togglePlay() },
                )
            } else {
                CoverArt(
                    colorHex = st.color,
                    imageUrl = st.coverUrl,
                    modifier = Modifier
                        .size(46.dp)
                        .noGrayClick { vm.togglePlay() },
                    corner = coverCorner,
                    sizeHintPx = 160,
                    fallbackKey = st.id,
                    shape = RoundedCornerShape(coverCorner),
                )
            }

            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = chapterName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaLine = buildString {
                    append(st.title)
                    formatProviderStatus(ui)?.let { status ->
                        append(" · ")
                        append(status)
                    }
                }
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            PlayerIconPillButton(
                icon = Icons.Outlined.Mic,
                contentDescription = "Chọn giọng đọc",
                size = 38.dp,
                shape = nbControlShape(12.dp),
                onClick = { vm.openSheet("voice") },
            )
            Spacer(Modifier.width(6.dp))
            PlayerIconPillButton(
                icon = Icons.Outlined.MoreVert,
                contentDescription = "Thêm",
                size = 38.dp,
                shape = nbControlShape(12.dp),
                onClick = { vm.openSheet("audio") },
            )
        }

        PlaybackStatusNotices(ui = ui, onRetry = vm::togglePlay)

        // Expanded interactive Karaoke lyric view taking primary vertical space automatically
        KaraokeLyricsList(
            vm = vm,
            ui = ui,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 24.dp, bottom = 36.dp),
            onActiveLineClick = { vm.togglePlay() },
        )

        PlayerProgressSection(
            vm = vm,
            seekStyle = ui.playerSeekStyle,
            animateWave = ui.isPlaying,
        )

        PlayerTransportRow(
            vm = vm,
            ui = ui,
            oversized = false,
            compact = true,
            modifier = Modifier.padding(top = 4.dp),
        )

        Spacer(Modifier.height(10.dp))

        PlayerQuickPillsRow(vm = vm, ui = ui, oversized = false)
    }
}

@Composable
private fun KaraokeView(
    vm: PlayerViewModel,
    ui: UiState,
    story: Story,
    isNight: Boolean,
) {
    val st = story
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    var chromeVisible by remember { mutableStateOf(true) }
    val chromeAlpha by animateFloatAsState(
        targetValue = if (chromeVisible) 1f else 0f,
        animationSpec = Motion.effectsFloat(styleConfig.smoothAnimations),
        label = "karaokeChrome",
    )

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(bottom = 16.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 4.dp)
                .graphicsLayer { alpha = chromeAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerIconPillButton(
                icon = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Đóng lời truyện",
                size = 44.dp,
                shape = CircleShape,
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer,
                onClick = { if (chromeVisible) vm.toggleKaraoke() else chromeVisible = true },
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    st.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PlayerIconPillButton(
                icon = Icons.Outlined.Tune,
                contentDescription = "Tuỳ chỉnh chữ & phát",
                size = 40.dp,
                shape = nbControlShape(13.dp),
                onClick = { if (chromeVisible) vm.openSheet("audio") else chromeVisible = true },
            )
        }

        KaraokeLyricsList(
            vm = vm,
            ui = ui,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 120.dp, bottom = 168.dp),
            onActiveLineClick = { chromeVisible = !chromeVisible },
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = chromeAlpha },
            shape = nbControlShape(28.dp),
            color = if (isNight) cs.surfaceContainer else cs.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 0.dp,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (ui.playerSeekStyle == PlayerSeekStyle.VINYL) {
                    MiniVinylArtwork(vm = vm, story = st, isPlaying = ui.isPlaying, size = 58.dp)
                } else {
                    Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                        KaraokeProgressRing(vm, cs.surfaceVariant, cs.primary)
                        CoverArt(
                            st.color,
                            st.coverUrl,
                            Modifier.size(50.dp),
                            Radii.xs,
                            sizeHintPx = 160,
                            fallbackKey = st.id,
                            shape = CircleShape,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        st.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        ui.chapterTitle.ifBlank { "Chương ${ui.chapterNumber}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PlayerIconPillButton(
                    icon = Icons.Filled.FastRewind,
                    contentDescription = "Chương trước",
                    size = 42.dp,
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                    contentColor = cs.onSurface,
                    enabled = ui.playback.hasPrevious,
                    onClick = { if (chromeVisible) vm.prevChapter() else chromeVisible = true },
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(cs.primary)
                        .noGrayClick { if (chromeVisible) vm.togglePlay() else chromeVisible = true },
                    contentAlignment = Alignment.Center,
                ) {
                    if (ui.isBuffering) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = cs.onPrimary)
                    } else {
                        AnimatedContent(
                            targetState = ui.isPlaying,
                            transitionSpec = { Motion.playPauseIconTransition(styleConfig.smoothAnimations) },
                            label = "karaokePlayPause",
                        ) { playing ->
                            Icon(
                                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playing) "Tạm dừng" else "Phát",
                                tint = cs.onPrimary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
                PlayerIconPillButton(
                    icon = Icons.Filled.FastForward,
                    contentDescription = "Chương sau",
                    size = 42.dp,
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                    contentColor = cs.onSurface,
                    enabled = ui.playback.hasNext,
                    onClick = { if (chromeVisible) vm.nextChapter() else chromeVisible = true },
                )
            }
        }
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
    val cs = MaterialTheme.colorScheme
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
            // Depth-focus dimming (Apple Music / Mornye style): fades smoothly with distance.
            val targetAlpha = when (distance) {
                0 -> 1f
                1 -> 0.56f
                2 -> 0.34f
                else -> 0.20f
            }
            val targetScale = when (distance) {
                0 -> 1.015f
                1 -> 0.975f
                else -> 0.955f
            }
            val lineColor by animateColorAsState(
                targetValue = cs.onSurface.copy(alpha = targetAlpha),
                animationSpec = Motion.effectsColor(smooth),
                label = "karaokeLineColor",
            )
            val rowBg by animateColorAsState(
                targetValue = if (active) cs.primaryContainer.copy(alpha = 0.26f) else cs.primaryContainer.copy(alpha = 0f),
                animationSpec = Motion.effectsColor(smooth),
                label = "karaokeRowBg",
            )
            val indicatorColor by animateColorAsState(
                targetValue = if (active) cs.primary else cs.primary.copy(alpha = 0f),
                animationSpec = Motion.effectsColor(smooth),
                label = "karaokeIndicatorColor",
            )
            val lineScale = animateFloatAsState(
                targetValue = targetScale,
                animationSpec = if (smooth) Motion.SelectionSpring else snap(),
                label = "karaokeLineScale",
            )

            Box(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .renderScale(pivotFractionX = 0f) { lineScale.value }
                        .clip(RoundedCornerShape(18.dp))
                        .background(rowBg)
                        .noGrayCombinedClick(
                            onClick = {
                                if (active) onActiveLineClick()
                                else vm.seekToSentence(i)
                            },
                            onLongClick = {
                                haptics.tick()
                                menuSentenceIndex = i
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .width(4.dp)
                            .height(32.dp)
                            .clip(CircleShape)
                            .background(indicatorColor),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = line,
                        modifier = Modifier.weight(1f),
                        fontFamily = fontFamily,
                        fontSize = ui.karaokeFontSize.sp,
                        lineHeight = (ui.karaokeFontSize * 1.38f).sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = lineColor,
                    )
                }

                DropdownMenu(
                    expanded = menuSentenceIndex == i,
                    onDismissRequest = { menuSentenceIndex = null },
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp)) },
                        text = { Text("Đọc từ câu này") },
                        onClick = {
                            menuSentenceIndex = null
                            vm.seekToSentence(i)
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp)) },
                        text = { Text("Sao chép câu") },
                        onClick = {
                            menuSentenceIndex = null
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Câu truyện", line))
                            Toast.makeText(context, "Đã sao chép câu", Toast.LENGTH_SHORT).show()
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Outlined.RecordVoiceOver, null, Modifier.size(18.dp)) },
                        text = { Text("Sửa phát âm") },
                        onClick = {
                            menuSentenceIndex = null
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Câu cần sửa phát âm", line))
                            Toast.makeText(context, "Đã sao chép câu — mở Quy tắc phát âm", Toast.LENGTH_SHORT).show()
                            vm.closePlayer()
                            vm.openSettingsRoute(SettingsRoute.PRONUNCIATION)
                        },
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
    isNight: Boolean,
    artSize: Dp,
) {
    val haptics = rememberHaptics()
    val styleConfig = LocalUiStyleConfig.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 64.dp.toPx() } }

    val canPrev by rememberUpdatedState(ui.playback.hasPrevious)
    val canNext by rememberUpdatedState(ui.playback.hasNext)
    val dragX = remember { Animatable(0f) }

    val playScale by animateFloatAsState(
        targetValue = if (ui.isPlaying) 1f else 0.93f,
        animationSpec = if (styleConfig.smoothAnimations) Motion.ExpressiveBounce else snap(),
        label = "coverPlayScale",
    )
    val coverShadowDp by animateDpAsState(
        targetValue = if (ui.isPlaying) 18.dp else 4.dp,
        animationSpec = Motion.spatialDp(styleConfig.smoothAnimations),
        label = "coverPlayShadow",
    )
    val coverCornerForShadow = rememberCoverCornerDp()
    val coverShadowShape = remember(ui.playerSeekStyle, coverCornerForShadow) {
        if (ui.playerSeekStyle == PlayerSeekStyle.VINYL) CircleShape
        else RoundedCornerShape(coverCornerForShadow)
    }

    val artworkGestureModifier = Modifier
        .size(artSize)
        .pointerInput(Unit) {
            var accumulatedDx = 0f
            detectHorizontalDragGestures(
                onDragStart = {
                    accumulatedDx = 0f
                },
                onDragCancel = {
                    scope.launch { dragX.animateTo(0f, Motion.GestureSettle) }
                },
                onDragEnd = {
                    when {
                        accumulatedDx > swipeThresholdPx && canPrev -> {
                            haptics.swipe()
                            vm.prevChapter()
                        }
                        accumulatedDx < -swipeThresholdPx && canNext -> {
                            haptics.swipe()
                            vm.nextChapter()
                        }
                    }
                    scope.launch { dragX.animateTo(0f, Motion.GestureSettle) }
                },
            ) { change, dragAmount ->
                change.consume()
                val resisted = when {
                    accumulatedDx + dragAmount > 0f && !canPrev -> dragAmount * 0.2f
                    accumulatedDx + dragAmount < 0f && !canNext -> dragAmount * 0.2f
                    else -> dragAmount * 0.85f
                }
                accumulatedDx = (accumulatedDx + resisted).coerceIn(-swipeThresholdPx * 1.8f, swipeThresholdPx * 1.8f)
                scope.launch(start = CoroutineStart.UNDISPATCHED) { dragX.snapTo(accumulatedDx) }
            }
        }
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
                haptics.tap()
                vm.togglePlay()
            },
        )
        .graphicsLayer {
            val dx = dragX.value
            translationX = dx
            // Subtle physical tilt while dragging horizontally to skip chapters.
            rotationZ = ((dx / swipeThresholdPx.coerceAtLeast(1f)).coerceIn(-1.4f, 1.4f)) * 2.4f
            scaleX = playScale
            scaleY = playScale
            shadowElevation = coverShadowDp.toPx()
            shape = coverShadowShape
            clip = false
            alpha = if (isNight) 0.90f else 1f
        }

    if (ui.playerSeekStyle == PlayerSeekStyle.VINYL) {
        VinylDiscArtwork(
            vm = vm,
            story = story,
            isPlaying = ui.isPlaying && styleConfig.smoothAnimations,
            modifier = artworkGestureModifier,
        )
    } else {
        val coverCorner = rememberCoverCornerDp()
        val coverShape = RoundedCornerShape(coverCorner)
        CoverArt(
            colorHex = story.color,
            imageUrl = story.coverUrl,
            modifier = artworkGestureModifier,
            corner = coverCorner,
            label = story.title,
            sizeHintPx = 900,
            fallbackKey = story.id,
            shape = coverShape,
        )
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
    val cs = MaterialTheme.colorScheme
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
private fun MiniVinylArtwork(
    vm: PlayerViewModel,
    story: Story,
    isPlaying: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val angleState = rememberVinylRotationAngle(
        isPlaying = isPlaying && styleConfig.smoothAnimations,
        cycleDurationMs = 9_000,
    )

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        KaraokeProgressRing(vm, cs.surfaceVariant, cs.primary)
        Box(
            modifier = Modifier
                .size(size * 0.82f)
                .graphicsLayer { rotationZ = angleState.value }
                .clip(CircleShape)
                .background(Color(0xFF151519)),
            contentAlignment = Alignment.Center,
        ) {
            CoverArt(
                colorHex = story.color,
                imageUrl = story.coverUrl,
                modifier = Modifier.size(size * 0.62f),
                corner = size,
                sizeHintPx = 140,
                fallbackKey = story.id,
                shape = CircleShape,
            )
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(cs.surface),
            )
        }
    }
}

@Composable
private fun PlayerHeaderBar(
    title: String,
    subtitle: String,
    onCollapse: () -> Unit,
    trailingStatus: String?,
    onOpenDetail: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerIconPillButton(
            icon = Icons.Filled.KeyboardArrowDown,
            contentDescription = "Đóng",
            size = 44.dp,
            shape = CircleShape,
            containerColor = cs.primaryContainer,
            contentColor = cs.onPrimaryContainer,
            onClick = onCollapse,
        )
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .then(if (onOpenDetail != null) Modifier.noGrayClick(onClick = onOpenDetail) else Modifier)
                .padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MiuixText(
                title,
                style = MiuixTheme.textStyles.headline1,
                color = cs.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MiuixText(
                subtitle,
                style = MiuixTheme.textStyles.body2,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (trailingStatus != null) {
                Spacer(Modifier.height(2.dp))
                MiuixText(
                    text = trailingStatus,
                    style = MiuixTheme.textStyles.footnote2,
                    color = cs.primary.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(44.dp))
    }
}

@Composable
private fun PlaybackStatusNotices(
    ui: UiState,
    onRetry: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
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
                        style = MaterialTheme.typography.bodySmall,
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
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TitleAndQuickVoicesRow(
    chapterName: String,
    supporting: String,
    prefetchStatus: String?,
    onOpenVoice: () -> Unit,
    onOpenAudio: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                chapterName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                supporting,
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!prefetchStatus.isNullOrBlank()) {
                Text(
                    text = prefetchStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        PlayerIconPillButton(
            icon = Icons.Outlined.Mic,
            contentDescription = "Chọn giọng đọc",
            size = 42.dp,
            shape = nbControlShape(14.dp),
            onClick = onOpenVoice,
        )
        Spacer(Modifier.width(6.dp))
        PlayerIconPillButton(
            icon = Icons.Outlined.MoreVert,
            contentDescription = "Điều khiển phát",
            size = 42.dp,
            shape = nbControlShape(14.dp),
            onClick = onOpenAudio,
        )
    }
}

@Composable
private fun NightSleepActiveBanner(
    ui: UiState,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val label = when {
        ui.sleepTimer != null -> "Hẹn giờ ngủ · Còn ${ui.sleepTimer} phút"
        ui.sleepMode == SleepMode.END_SENTENCE -> "Hẹn giờ ngủ · Dừng cuối câu"
        ui.sleepMode == SleepMode.END_CHAPTER -> "Hẹn giờ ngủ · Dừng cuối chương"
        else -> return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .nbPillButtonSurface(
                containerColor = cs.primaryContainer,
                borderColor = cs.primary.copy(alpha = 0.35f),
                shape = nbControlShape(14.dp),
            )
            .clip(nbControlShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.Bedtime, null, Modifier.size(16.dp), tint = cs.onPrimaryContainer)
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = cs.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerProgressSection(
    vm: PlayerViewModel,
    seekStyle: PlayerSeekStyle,
    animateWave: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val liveProgress by vm.progressUi.collectAsStateSafe()
    var dragValue by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(dragValue) {
        val v = dragValue ?: return@LaunchedEffect
        delay(220)
        vm.seekTo(v)
        if (dragValue == v) dragValue = null
    }

    val currentProgress = (dragValue ?: liveProgress.progress).coerceIn(0f, 1f)
    val durationMs = liveProgress.durationMs.coerceAtLeast(1L)
    val shownPosMs = if (dragValue != null) (currentProgress * durationMs).roundToInt().toLong() else liveProgress.positionMs

    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        when (seekStyle) {
            PlayerSeekStyle.WAVE -> {
                WaveSeekBar(
                    value = currentProgress,
                    onValueChange = { dragValue = it },
                    activeColor = cs.primary,
                    inactiveColor = cs.surfaceVariant,
                    thumbColor = cs.primary,
                    animate = animateWave,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            PlayerSeekStyle.LINEAR,
            PlayerSeekStyle.VINYL -> {
                M3ExpressiveSlider(
                    value = currentProgress,
                    onValueChange = { dragValue = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val speedState by vm.contentUi.collectAsStateSafe()
        val voiceBadgeLabel = remember(speedState.speed, speedState.selectedVoice) {
            val spd = String.format(Locale.US, "%.2gx", speedState.speed)
            val engine = speedState.selectedVoice.substringBefore(":").ifBlank { "AI TTS" }.uppercase(Locale.US)
            "$engine · $spd"
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(fmtMs(shownPosMs), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(cs.onSurface.copy(alpha = 0.08f))
                    .noGrayClick { vm.openSheet("voice") }
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = voiceBadgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(fmtMs(durationMs), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlayerTransportRow(
    vm: PlayerViewModel,
    ui: UiState,
    oversized: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val styleConfig = LocalUiStyleConfig.current
    val sideSize = when {
        oversized -> 54.dp
        compact -> 44.dp
        else -> 48.dp
    }
    val skipSize = when {
        oversized -> 62.dp
        compact -> 50.dp
        else -> 56.dp
    }
    val playSize = when {
        oversized -> 92.dp
        compact -> 72.dp
        else -> 84.dp
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerIconPillButton(
            icon = Icons.Filled.Replay,
            contentDescription = "Nghe lại",
            size = sideSize,
            shape = nbControlShape(16.dp),
            onClick = vm::replay,
        )
        PlayerIconPillButton(
            icon = Icons.Filled.FastRewind,
            contentDescription = "Chương trước",
            size = skipSize,
            iconSize = if (oversized) 24.dp else 20.dp,
            shape = nbControlShape(16.dp),
            enabled = ui.playback.hasPrevious,
            onClick = vm::prevChapter,
        )

        val playInteraction = remember { MutableInteractionSource() }
        val playCorner by animateDpAsState(
            targetValue = if (ui.isPlaying) 22.dp else playSize / 2,
            animationSpec = if (styleConfig.smoothAnimations) Motion.ExpressiveBounceDp else snap(),
            label = "mainPlayCornerMorph",
        )
        val playShape = RoundedCornerShape(playCorner)
        FloatingActionButton(
            onClick = vm::togglePlay,
            interactionSource = playInteraction,
            containerColor = cs.primary,
            contentColor = cs.onPrimary,
            shape = playShape,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
            modifier = Modifier
                .size(playSize)
                .pressScale(playInteraction, down = 0.92f)
                .nbPillButtonSurface(containerColor = cs.primary, shape = playShape),
        ) {
            if (ui.isBuffering) {
                CircularProgressIndicator(
                    Modifier.size(if (oversized) 34.dp else 30.dp),
                    color = cs.onPrimary,
                    strokeWidth = 3.dp,
                )
            } else {
                AnimatedContent(
                    targetState = ui.isPlaying,
                    transitionSpec = { Motion.playPauseIconTransition(styleConfig.smoothAnimations) },
                    label = "mainPlayPause",
                ) { playing ->
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = when {
                            ui.chapterLoadError != null -> "Thử tải lại chương"
                            playing -> "Tạm dừng"
                            else -> "Phát"
                        },
                        modifier = Modifier.size(if (oversized) 38.dp else 34.dp),
                    )
                }
            }
        }

        PlayerIconPillButton(
            icon = Icons.Filled.FastForward,
            contentDescription = "Chương sau",
            size = skipSize,
            iconSize = if (oversized) 24.dp else 20.dp,
            shape = nbControlShape(16.dp),
            enabled = ui.playback.hasNext,
            onClick = vm::nextChapter,
        )
        PlayerIconPillButton(
            icon = Icons.Filled.Repeat,
            contentDescription = "Lặp",
            size = sideSize,
            shape = nbControlShape(16.dp),
            containerColor = if (ui.loop) cs.primaryContainer else cs.secondaryContainer,
            contentColor = if (ui.loop) cs.onPrimaryContainer else cs.onSecondaryContainer,
            onClick = vm::toggleLoop,
        )
    }
}

@Composable
private fun PlayerQuickPillsRow(
    vm: PlayerViewModel,
    ui: UiState,
    oversized: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val speedLabel = remember(ui.speed) { String.format(Locale.US, "%.1fx", ui.speed) }
    val sleepActive = ui.sleepTimer != null || ui.sleepMode != SleepMode.OFF
    val sleepLabel = when {
        ui.sleepTimer != null -> "${ui.sleepTimer}p"
        ui.sleepMode == SleepMode.END_SENTENCE -> "1 câu"
        ui.sleepMode == SleepMode.END_CHAPTER -> "Hết ch."
        else -> "Hẹn giờ"
    }
    val pillHeight = if (oversized) 58.dp else 54.dp

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuickBottomPill(
            icon = Icons.Outlined.Subject,
            label = "Karaoke",
            active = ui.isKaraoke,
            height = pillHeight,
            onClick = vm::toggleKaraoke,
        )
        QuickBottomPill(
            icon = Icons.Outlined.Speed,
            label = speedLabel,
            active = abs(ui.speed - 1.0f) > 0.02f,
            height = pillHeight,
            onClick = { vm.openSheet("speed") },
        )
        QuickBottomPill(
            icon = if (sleepActive) Icons.Filled.Bedtime else Icons.Outlined.Bedtime,
            label = sleepLabel,
            active = sleepActive,
            height = pillHeight,
            onClick = { vm.openSheet("sleep") },
        )
        QuickBottomPill(
            icon = Icons.AutoMirrored.Filled.List,
            label = "Chương",
            active = false,
            height = pillHeight,
            onClick = { vm.openSheet("chapters") },
        )
        QuickBottomPill(
            icon = Icons.Outlined.Tune,
            label = "Thêm",
            active = false,
            height = pillHeight,
            onClick = { vm.openSheet("audio") },
        )
    }
}

@Composable
private fun ThreePillBottomBar(
    vm: PlayerViewModel,
    ui: UiState,
) {
    val cs = MaterialTheme.colorScheme
    val shape = nbControlShape(18.dp)
    val speedActive = abs(ui.speed - 1.0f) > 0.02f
    val speedLabel = remember(ui.speed) {
        if (abs(ui.speed - 1.0f) <= 0.02f) "1x"
        else String.format(Locale.US, "%.1fx", ui.speed)
    }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
                .nbPillButtonSurface(containerColor = cs.secondaryContainer, shape = shape)
                .clip(shape)
                .noGrayClick { vm.openSheet("chapters") }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.List,
                contentDescription = null,
                tint = cs.onSecondaryContainer,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Danh sách",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = cs.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(
            modifier = Modifier
                .widthIn(min = 62.dp)
                .heightIn(min = 52.dp)
                .nbPillButtonSurface(
                    containerColor = if (speedActive) cs.primaryContainer else cs.secondaryContainer,
                    borderColor = if (speedActive) cs.primary.copy(alpha = 0.45f) else null,
                    shape = shape,
                )
                .clip(shape)
                .noGrayClick { vm.openSheet("speed") }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val fg = if (speedActive) cs.onPrimaryContainer else cs.onSecondaryContainer
            Icon(
                Icons.Outlined.Speed,
                contentDescription = "Tốc độ đọc",
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                speedLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
                .nbPillButtonSurface(
                    containerColor = if (ui.isKaraoke) cs.primaryContainer else cs.secondaryContainer,
                    borderColor = if (ui.isKaraoke) cs.primary.copy(alpha = 0.45f) else null,
                    shape = shape,
                )
                .clip(shape)
                .noGrayClick(onClick = vm::toggleKaraoke)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val fg = if (ui.isKaraoke) cs.onPrimaryContainer else cs.onSecondaryContainer
            Icon(
                Icons.Outlined.Subject,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Lời truyện",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RowScope.QuickBottomPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    height: Dp,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val smooth = LocalUiStyleConfig.current.smoothAnimations
    val shape = nbControlShape(17.dp)
    val bg by animateColorAsState(
        targetValue = if (active) cs.primaryContainer else cs.secondaryContainer,
        animationSpec = Motion.effectsColor(smooth),
        label = "quickPillBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) cs.onPrimaryContainer else cs.onSecondaryContainer,
        animationSpec = Motion.effectsColor(smooth),
        label = "quickPillFg",
    )

    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = height)
            .nbPillButtonSurface(
                containerColor = bg,
                borderColor = if (active) cs.primary.copy(alpha = 0.45f) else null,
                shape = shape,
            )
            .clip(shape)
            .noGrayClick(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(19.dp), tint = fg)
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerIconPillButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    iconSize: Dp = 21.dp,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.36f
    val bg = if (containerColor == Color.Transparent) Color.Transparent else containerColor
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha }
            .then(
                if (bg != Color.Transparent) {
                    Modifier.nbPillButtonSurface(containerColor = bg, shape = shape)
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .noGrayClick(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = contentColor, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun KaraokeProgressRing(
    vm: PlayerViewModel,
    trackColor: Color,
    progressColor: Color,
) {
    val progress by vm.progressUi.collectAsStateSafe()
    val density = LocalDensity.current
    val strokePx = remember(density) { with(density) { 4.dp.toPx() } }
    val stroke = remember(strokePx) { Stroke(width = strokePx, cap = StrokeCap.Round) }
    Canvas(Modifier.fillMaxSize()) {
        drawArc(trackColor, -90f, 360f, false, style = stroke)
        val value = progress.progress.coerceIn(0f, 1f)
        if (value > 0f) {
            drawArc(progressColor, -90f, 360f * value, false, style = stroke)
        }
    }
}

private fun formatProviderStatus(ui: UiState): String? {
    val provider = ui.ttsProvider.trim()
    if (provider.isBlank()) return null
    val latency = ui.ttsLatencyMs?.let { " · ${it}ms" }.orEmpty()
    return "$provider$latency"
}

package com.novel.book.app.presentation

import com.novel.book.app.presentation.melox.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.novel.book.app.R
import com.novel.book.app.presentation.screens.HyperProgressBar
import com.novel.book.app.presentation.screens.pullDownPlayer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import android.graphics.Bitmap
import com.novel.book.app.presentation.theme.PlayerFlowTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.offset
import kotlin.math.roundToInt
import androidx.media3.common.Player
import com.novel.book.app.presentation.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun parseLrc(raw: String): List<Pair<Long, String>> {
    val time = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    return raw.lineSequence().flatMap { line ->
        val words = line.substringAfterLast(']').trim()
        time.findAll(line).map { match ->
            val (m,s,f) = match.destructured
            (m.toLong()*60000 + s.toLong()*1000 + f.padEnd(3,'0').toLong()) to words
        }
    }.filter { it.second.isNotEmpty() }.sortedBy { it.first }.toList()
}

internal fun musicTime(ms: Long) = "${ms / 60000}:" + (ms / 1000 % 60).toString().padStart(2,'0')

private fun lyricOffset(raw: String): Long = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    .find(raw)?.groupValues?.get(1)?.toLongOrNull()?.coerceIn(-600_000, 600_000) ?: 0L

internal fun parseMusicLyrics(raw: String, annotations: MusicLyricAnnotations? = null): List<Pair<Long, String>> {
    if (raw.trimStart().startsWith("<") && raw.contains("<tt")) return parseTtml(raw, annotations)
    val lrc = parseLrc(raw)
    if (lrc.isNotEmpty()) {
        val offset = lyricOffset(raw)
        return lrc.map { (time, line) -> (time - offset).coerceAtLeast(0) to line }
    }
    val cue = Regex("""(?m)^\s*(?:(\d+):)?(\d{2}):(\d{2})[.,](\d{3})\s+-->[^\r\n]*""")
    val subtitles = raw.replace("\r\n", "\n").split(Regex("""\n[ \t]*\n""")).mapNotNull { block ->
        val match = cue.find(block) ?: return@mapNotNull null
        val (hour, minute, second, millis) = match.destructured
        val time = (hour.toLongOrNull() ?: 0) * 3_600_000 + minute.toLong() * 60_000 +
            second.toLong() * 1000 + millis.toLong()
        val line = block.substring(match.range.last + 1).replace(Regex("<[^>]+>"), "").trim()
        line.takeIf(String::isNotBlank)?.let { time to it }
    }.sortedBy { it.first }
    return subtitles.ifEmpty { raw.lineSequence().map(String::trim).filter(String::isNotBlank).map { -1L to it }.toList() }
}

@Composable
internal fun MusicPlayer(music: LocalMusic, ui: UiState, artwork: Bitmap?, dark: Boolean?, sheetDark: Boolean?) {
    val song = music.current ?: return
    val reveal = music.reveal
    var viewport by remember { mutableStateOf<Rect?>(null) }
    val host = viewport
    val panel = rememberPlayerPanel(host, reveal, music.expanded, ui)
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                music.importLyrics(song, uri)
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                music.error = "Không đọc được tệp lời bài hát"
            }
        }
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) { music.selectLyricsFolder(uri) }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { viewport = it.readerBounds() }) {
        if (!panel.visible) return@Box
        CompositionLocalProvider(LocalPlayerReveal provides reveal) {
            PlayerFlowTheme(ui.colorMode, dark) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    playerPanelMotion(panel.frame, host, panel.progress(), panel.travel)
                }) {
                    Spacer(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures {} })
                    MusicContent(song, music, ui, panel, host, artwork, dark ?: true)
                }
            }
        }
    }
    if (music.expanded && music.pane.isNotEmpty()) PlayerFlowTheme(ui.colorMode, sheetDark) {
        MusicSheets(music, song,
            pick = { picker.launch(arrayOf("*/*")) },
            chooseFolder = { folder.launch(null) },
            restore = { scope.launch { music.restoreLyrics(song) } })
    }
}

@Composable
private fun MusicContent(song: Song, music: LocalMusic, ui: UiState, panel: PlayerPanelState, host: Rect?, artwork: Bitmap?, dark: Boolean) {
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { 2 }
    val reveal = music.reveal
    val look = music.appearance
    val immersive = look.cover == MusicCover.IMMERSIVE
    val density = androidx.compose.ui.platform.LocalDensity.current
    val layout = with(density) { playerLayout((host?.width ?: 0f).toDp(), (host?.height ?: 0f).toDp()) }
    val portrait = layout == PlayerLayout.PORTRAIT
    val wide = layout == PlayerLayout.WIDE_TWO_PANE
    var slot by remember(layout) { mutableStateOf<Rect?>(null) }
    var thumbnail by remember(layout) { mutableStateOf<Rect?>(null) }
    var labels by remember(layout) { mutableStateOf<Rect?>(null) }
    val morph = panel.morphing && host != null
    val showCover = morph && reveal.dockCover != null
    val showLabels = morph && reveal.dockLabels != null
    val lyricProgress = { if (portrait) (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f) else 0f }
    val forcedDark = dark.takeUnless { look.immersive == com.novel.book.app.model.DynamicFlowColorMode.ADAPTIVE }
    val backdrops = rememberImmersiveArtworkBackdrops(dark, forcedDark, look.immersiveRectangular)
    LaunchedEffect(immersive, artwork, backdrops) {
        if (immersive && artwork != null) backdrops.prepare(artwork)
    }
    val blend = rememberArtworkBlend(artwork, ui.smoothAnimations,
        transitionDirection = music.transitionDirection, flipAnimationEnabled = look.flip && !immersive,
        targetReady = !immersive || artwork == null || backdrops.preparedPalette(artwork) != null)
    val art = MusicArt(blend, look.cover == MusicCover.CIRCLE)
    val image = blend.currentBitmap
    val cover = slot?.takeUnless { it.isEmpty }?.let { bounds ->
        val side = minOf(bounds.width, bounds.height)
        val square = Rect(bounds.center.x - side/2, bounds.center.y - side/2,
            bounds.center.x + side/2, bounds.center.y + side/2)
        if (look.cover == MusicCover.NORMAL && look.rectangular && image != null)
            fittedArtworkRect(square, image.width, image.height) else square
    }
    val useImmersive = immersive && image != null && host != null
    if (!useImmersive) {
        PlayerBackdrop(artwork, music.musicBackdropStyle, ui.smoothAnimations, music.playing,
            modifier = Modifier.fillMaxSize())
    } else {
        val bounds = slot?.translate(-host.topLeft) ?: Rect.Zero
        val frame = immersiveArtworkFrame(Rect(androidx.compose.ui.geometry.Offset.Zero, host.size), bounds, layout)
        val placement = rememberUpdatedState(ImmersiveCoverLayout(
            IntSize(host.width.roundToInt(), host.height.roundToInt()), frame, frame,
            immersiveRasterGeometry(host.size, frame, with(density) { 44.dp.toPx() }),
            if (portrait) thumbnail?.translate(-host.topLeft) ?: Rect.Zero else Rect.Zero,
        ))
        ImmersivePlayerArtwork(placement, blend, backdrops, lyricsVisibility = lyricProgress,
            showBackdrop = true, showArtwork = { !showCover }, modifier = Modifier.fillMaxSize())
    }
    fun page(index: Int) {
        if (!portrait) pager.requestScrollToPage(index)
        else scope.launch { if (ui.smoothAnimations) pager.animateScrollToPage(index) else pager.scrollToPage(index) }
    }
    BackHandler(music.expanded && music.pane.isEmpty() && !music.queueVisible && music.actionSong == null) {
        if (!wide && pager.currentPage == 1) page(0) else music.expanded = false
    }
    val header: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Spacer(Modifier.size(56.dp).onGloballyPositioned { thumbnail = it.readerBounds() })
            val coverInset = with(density) { 68.dp.roundToPx() }
            @Composable
            fun titleModifier() = Modifier.fillMaxWidth().playerHeaderMarquee(ui.smoothAnimations) { width, text ->
                playerLyricsHeaderTextOffset(width, text, coverInset, lyricProgress(), 1f)
            }
            Column(Modifier.layout { child, bounds ->
                val inset = (coverInset * lyricProgress()).roundToInt().coerceAtMost(bounds.maxWidth)
                val content = child.measure(bounds.offset(horizontal = -inset))
                layout(content.width + inset, content.height) { content.placeRelative(inset, 0) }
            }.onGloballyPositioned { labels = it.readerBounds() }
                .graphicsLayer { alpha = if (showLabels) 0f else 1f }
                .pointerInput(music) {
                    detectTapGestures(onTap = { music.expanded = false }, onDoubleTap = { music.toggle() },
                        onLongPress = { music.pane = "Lời bài hát" })
                }) {
                Text(song.title, titleModifier(), style = MiuixTheme.textStyles.title3, maxLines = 1)
                Text(song.artist, titleModifier(), style = MiuixTheme.textStyles.body2, maxLines = 1,
                    color = colors.onSurface.copy(alpha = .65f))
            }
        }
    }
    val artworkPane: @Composable (Modifier) -> Unit = { modifier ->
        BoxWithConstraints(modifier) {
            val width = maxWidth
            val height = maxHeight
            key(song.id) {
                val samples = music.lyricClock.collectAsState()
                val controls by remember(samples) { derivedStateOf { samples.value.withoutPosition() } }
                PortraitArtworkWithLyrics(
                    lyrics = music.lyricState, playback = controls, enabled = music.showArtworkLyrics,
                    lyricTextSizeSp = music.previewSize, showReadings = music.showReadings, active = music.expanded && (!portrait || pager.currentPage == 0),
                    showTranslation = true, centerLyrics = true, animationMode = music.animationMode(ui.smoothAnimations),
                    lyricBlurEnabled = music.lyricBlur, lyricFontWeight = music.lyricWeight,
                    contentWidth = width, preferredArtworkSize = minOf(width, height), color = colors.onSurface,
                    modifier = Modifier.fillMaxSize(), playbackSample = { samples.value },
                    artworkContent = { available ->
                        Spacer(Modifier.fillMaxWidth().height(available).onGloballyPositioned {
                            // The pager translates the slot. Keep the cover's resting X during swipes.
                            val measured = it.readerBounds()
                            slot = if (portrait && host != null) measured.translate(
                                androidx.compose.ui.geometry.Offset(host.center.x - measured.center.x, 0f)) else measured
                        }.readerPressClick(onClick = { if (!wide) page(if (pager.currentPage == 0) 1 else 0) }))
                    })
            }
        }
    }
    val controls: @Composable (Boolean) -> Unit = { compact ->
        MusicSeek(music, song, ui.smoothAnimations)
        MusicControls(music, ui, compact)
    }
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer {
        alpha = if (panel.frame == null) 1f else ((panel.progress() - .18f) / .64f).coerceIn(0f, 1f)
    }.pullDownPlayer(music.expanded && music.pane.isEmpty()) { music.expanded = false }
        .safeDrawingPadding(), contentAlignment = Alignment.Center) {
        val compact = maxHeight < 546.dp
        val duration = if (ui.smoothAnimations) 340 else 0
        when (layout) {
            PlayerLayout.COMPACT_LANDSCAPE -> CompactLandscapePlayerLayout(
                pagerState = pager, lyricsPagingEnabled = true, immersiveMode = immersive,
                chromeVerticalInset = 0.dp, modifier = Modifier.fillMaxSize(),
                artworkContent = { artworkPane(Modifier.size(it)) },
                headerContent = { width, _ -> Box(Modifier.width(width)) { header() } },
                lyricsToggleContent = { showing, enabled, toggle ->
                    if (enabled) ReaderIconButton(onClick = toggle) {
                        Icon(ReaderIcons.EditSubtitle, if (showing) "Hiện điều khiển" else "Hiện lời bài hát")
                    }
                },
                lyricsContent = { _, _, _, offset, active -> MusicLyrics(song, music, ui, active, offset) },
                controlsContent = { _, width -> Column(Modifier.width(width)) { controls(true) } },
            )
            PlayerLayout.WIDE_TWO_PANE -> {
                val left = landscapePlayerPlaybackPaneWidth(maxWidth)
                val right = landscapePlayerLyricsPaneWidth(maxWidth)
                val gap = landscapePlayerPaneSpacing(maxWidth)
                Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(left).fillMaxHeight().padding(vertical = 12.dp)) {
                        artworkPane(Modifier.weight(1f).fillMaxWidth())
                        header()
                        Spacer(Modifier.height(12.dp))
                        controls(compact)
                    }
                    Spacer(Modifier.width(gap))
                    Box(Modifier.width(right).fillMaxHeight().padding(horizontal = PLAYER_WIDE_LYRICS_CONTENT_SIDE_INSET)) {
                        MusicLyrics(song, music, ui, true)
                    }
                }
            }
            PlayerLayout.PORTRAIT -> Column(Modifier.width(playerContentWidth(maxWidth, PLAYER_PORTRAIT_CONTENT_MAX_WIDTH))
                .fillMaxHeight()) {
                Box(Modifier.padding(vertical = 10.dp)) { header() }
                HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { index ->
                    if (index == 0) artworkPane(Modifier.fillMaxSize())
                    else MusicLyrics(song, music, ui, pager.currentPage == 1 || pager.isScrollInProgress)
                }
                AnimatedVisibility(!music.hideControlsOnLyrics || pager.currentPage == 0,
                    enter = expandVertically(tween(duration), expandFrom = Alignment.Top) + fadeIn(tween(duration)),
                    exit = shrinkVertically(tween(duration), shrinkTowards = Alignment.Top) + fadeOut(tween(duration))) {
                    Column(Modifier.fillMaxWidth()) { controls(compact) }
                }
            }
        }
    }
    if (host != null && !showCover && !useImmersive && cover != null) {
        PlayerMorphOverlay(song = song, chapterTitle = song.artist, host = host, musicArt = art,
            dockCover = if (portrait && thumbnail != null) portraitLyricsArtworkFrame(cover, thumbnail!!, 1f) else cover, fullCover = cover, dockLabels = null, fullLabels = null,
            lyrics = true, vinyl = false, readProgress = { 1f - lyricProgress() })
    }
    if (host != null && (showCover || showLabels)) {
        PlayerMorphOverlay(song = song, chapterTitle = song.artist, host = host, musicArt = art,
            dockCover = if (showCover) reveal.dockCover else null,
            fullCover = if (portrait && pager.currentPage == 1) thumbnail else cover,
            dockLabels = if (showLabels) reveal.dockLabels else null, fullLabels = labels,
            lyrics = false, vinyl = false, roundDock = reveal.roundDock, readProgress = panel.progress)
    }
}

@Composable
private fun MusicControls(music: LocalMusic, ui: UiState, compact: Boolean) {
    val tint = MiuixTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().padding(vertical = if (compact) 0.dp else 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        TransportButton(52.dp, ui.smoothAnimations, onClick = music::previous) {
            ReaderChapterSkipIcon(true, 25.dp, tint, "Bài trước")
        }
        ReaderPlayPauseButton(music.playing, false, ui.smoothAnimations, if (compact) 56.dp else 76.dp,
            38.dp, tint, onClick = music::toggle)
        TransportButton(52.dp, ui.smoothAnimations, onClick = music::next) {
            ReaderChapterSkipIcon(false, 25.dp, tint, "Bài tiếp")
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = if (compact) 0.dp else 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween) {
        ReaderIconButton(onClick = music::cycle) {
            when {
                music.shuffle -> ShuffleIcon("Ngẫu nhiên")
                else -> {
                    val one = music.repeat == Player.REPEAT_MODE_ONE
                    Icon(painterResource(if (one) R.drawable.melox_player_repeat_one else R.drawable.melox_player_repeat_all),
                        if (one) "Lặp một bài" else if (music.repeat == Player.REPEAT_MODE_OFF) "Tuần tự" else "Lặp tất cả", Modifier.size(26.dp),
                        if (music.repeat == Player.REPEAT_MODE_OFF) tint.copy(alpha = .6f) else tint)
                }
            }
        }
        SleepTimerAction(music.countdown, tint.copy(alpha = .8f)) { music.pane = "Hẹn giờ" }
        listOf("Âm thanh" to ReaderIcons.Audio,
            "Hàng đợi" to ReaderIcons.Playlist, "Tùy chọn" to ReaderIcons.More).forEach { (name, icon) ->
            ReaderIconButton(onClick = {
                when (name) {
                    "Hàng đợi" -> music.queueVisible = true
                    "Tùy chọn" -> music.actionSong = music.current
                    else -> music.pane = name
                }
            }) {
                Icon(icon, name, tint = tint.copy(alpha = .8f))
            }
        }
    }
}

@Composable
internal fun ShuffleIcon(label: String) {
    Icon(painterResource(R.drawable.music_shuffle), label, Modifier.size(23.dp), MiuixTheme.colorScheme.onSurface)
}

@Composable
private fun MusicLyrics(song: Song, music: LocalMusic, ui: UiState, visible: Boolean,
    offset: androidx.compose.ui.unit.Dp = 0.dp) = key(song.id) {
    val colors = MiuixTheme.colorScheme
    val state = music.lyricState
    val document = compactLyricsDocument(state, song.id)
    val pickFile = { music.pane = "Lời bài hát" }
    var browse by remember { mutableStateOf<LyricBrowseAnchor?>(null) }
    var resume by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        if (document != null) {
            val samples = music.lyricClock.collectAsState()
            val annotations = rememberLyricAnnotations(document)
            LyricsView(
                document = document, positionMs = { samples.value.positionMs },
                positionUpdateElapsedRealtimeMs = { samples.value.positionUpdateElapsedRealtimeMs },
                playbackSample = { samples.value }, playbackIteration = 0, playbackSpeed = music.speed,
                previewPositionMs = { null }, isPlaying = music.playing,
                onSeek = { music.seek((it + music.lyricDelay).coerceAtLeast(0)) },
                contentWidth = width, lyricFontScale = music.lyricSize / LYRIC_PRIMARY_FONT_SIZE_SP,
                lyricFontWeight = music.lyricWeight, lyricAnimationMode = music.animationMode(ui.smoothAnimations),
                lyricBlurEnabled = music.lyricBlur, centerLyrics = music.lyricAlign == 2,
                centerOffsetY = offset, showLyricsTranslation = true, showBottomFade = true,
                resumeFollowRequestKey = resume, seekRequestKey = 0, seekPositionMs = 0,
                emphasisColor = colors.onSurface, modifier = Modifier.fillMaxSize(), active = visible && music.expanded,
                playerActive = music.expanded, positionDiscontinuityRevision = music.discontinuity,
                showLyricsRomanization = music.showReadings, annotations = annotations,
                onBrowseAnchorChange = { browse = it },
                alignmentOverride = when (music.lyricAlign) {
                    1 -> LyricAlignment.START
                    2 -> LyricAlignment.CENTER
                    3 -> LyricAlignment.END
                    else -> null
                },
            )
        } else if (state == LyricsUiState.Unavailable) {
            val lines = music.fallbackLyrics
            if (lines.isNotEmpty()) {
                val list = androidx.compose.foundation.lazy.rememberLazyListState()
                LaunchedEffect(lines, visible, music.lyricDelay) {
                    if (visible && lines.first().first >= 0) {
                        var last = -1
                        while (true) {
                            val result = lines.binarySearchBy(music.position - music.lyricDelay) { it.first }
                            val index = if (result < 0) -result - 2 else result
                            if (index >= 0 && last != index) list.animateScrollToItem(index)
                            last = index
                            delay(250)
                        }
                    }
                }
                LazyColumn(Modifier.fillMaxSize(), state = list) {
                    itemsIndexed(lines) { _, line ->
                        Text(line.second, Modifier.fillMaxWidth().readerPressClick(enabled = line.first >= 0,
                            onClick = { music.seek((line.first + music.lyricDelay).coerceAtLeast(0)) }).padding(vertical = 14.dp),
                            fontSize = music.lyricSize.sp, lineHeight = (music.lyricSize * 1.2f).sp)
                    }
                }
            } else if (music.hideControlsOnLyrics) Text("Chưa có lời bài hát", Modifier.align(Alignment.Center))
            else ReaderBasicComponent(title = "Thêm lời bài hát", summary = "LRC, SPL, TTML, SRT, VTT hoặc TXT", onClick = pickFile)
        }
        if (!music.hideControlsOnLyrics) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween) {
            ReaderIconButton(onClick = pickFile, backgroundColor = Color.Transparent) {
                Icon(ReaderIcons.EditSubtitle, "Cài đặt lời bài hát", Modifier.size(24.dp), tint = colors.onSurface.copy(alpha = .78f))
            }
            if (browse != null) ReaderIconButton(onClick = { resume++ }) {
                Icon(painterResource(R.drawable.music_locate), "Về dòng đang hát", Modifier.size(24.dp))
            }
        }
    }
}

internal fun timedLyricWords(text: String): List<Pair<Long, String>> {
    val marks = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""").findAll(text).toList()
    if (marks.isEmpty()) return listOf(-1L to text)
    return buildList {
        if (marks.first().range.first > 0) add(-1L to text.substring(0, marks.first().range.first))
        marks.forEachIndexed { index, mark ->
            val (minutes, seconds, fraction) = mark.destructured
            val start = mark.range.last + 1
            val end = marks.getOrNull(index + 1)?.range?.first ?: text.length
            if (end > start) add((minutes.toLong() * 60000 + seconds.toLong() * 1000 +
                fraction.padEnd(3, '0').toLong()) to text.substring(start, end))
        }
    }
}

@Composable
private fun MusicSeek(music: LocalMusic, song: Song, smooth: Boolean) {
    var position by remember(song.id) { mutableLongStateOf(0L) }
    var drag by remember(song.id) { mutableStateOf<Float?>(null) }
    LaunchedEffect(song.id) { while(true) { position=music.position; delay(500) } }
    val duration = music.duration.coerceAtLeast(1L)
    val value=drag ?: (position.toFloat()/duration).coerceIn(0f,1f)
    HyperProgressBar(value, music.duration > 0, drag != null, smooth, song.id,
        onPreview = { drag = it },
        onSeek = { position = (it * duration).toLong(); music.seek(position); drag = null })
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        Text(musicTime((value*duration).toLong()),style=MiuixTheme.textStyles.footnote2)
        Text(musicTime(duration), style = MiuixTheme.textStyles.footnote2)
    }
}

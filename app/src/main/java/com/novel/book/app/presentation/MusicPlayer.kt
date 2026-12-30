package com.novel.book.app.presentation

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.novel.book.app.R
import com.novel.book.app.presentation.screens.HyperProgressBar
import com.novel.book.app.presentation.screens.pullDownPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.BasicText
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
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
                    PlayerBackdrop(artwork, music.musicBackdropStyle, ui.smoothAnimations, music.playing,
                        modifier = Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures {} })
                    MusicContent(song, music, ui, panel, host)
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
private fun MusicContent(song: Song, music: LocalMusic, ui: UiState, panel: PlayerPanelState, host: Rect?) {
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { 2 }
    val reveal = music.reveal
    var pageBounds by remember { mutableStateOf<Rect?>(null) }
    var artSlot by remember { mutableStateOf(IntSize.Zero) }
    var thumbnail by remember { mutableStateOf<Rect?>(null) }
    val cover = pageBounds?.let { page ->
        val side = minOf(artSlot.width, artSlot.height).toFloat()
        val x = page.center.x - side / 2f
        val y = page.top + (artSlot.height - side) / 2f
        if (side > 0f) Rect(x, y, x + side, y + side) else null
    }
    val lyricProgress = { (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f) }
    var labels by remember { mutableStateOf<Rect?>(null) }
    val morph = panel.morphing && host != null
    val showCover = morph && reveal.dockCover != null
    val showLabels = morph && reveal.dockLabels != null
    var raw by remember(song.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(song.id, music.lyricsFolder, music.lyricRevision, music.preferTtml, music.preferFolder) { raw = music.lyrics(song) }
    val parsed by key(song.id) { produceState(emptyList<Pair<Long, String>>() to MusicLyricAnnotations(), raw) {
        val source = raw.orEmpty()
        value = withContext(Dispatchers.Default) {
            val annotations = MusicLyricAnnotations()
            parseMusicLyrics(source, annotations) to annotations
        }
    } }
    val (lines, annotations) = parsed
    val offset = remember(raw) { lyricOffset(raw.orEmpty()) }
    fun page(index: Int) {
        scope.launch { if (ui.smoothAnimations) pager.animateScrollToPage(index) else pager.scrollToPage(index) }
    }
    BackHandler(music.expanded && music.pane.isEmpty() && !music.queueVisible && music.actionSong == null) {
        if (pager.currentPage == 1) page(0) else music.expanded = false
    }
    Column(Modifier.fillMaxSize().graphicsLayer {
        alpha = if (panel.frame == null) 1f else ((panel.progress() - .18f) / .64f).coerceIn(0f, 1f)
    }.pullDownPlayer(music.expanded && music.pane.isEmpty()) { music.expanded = false }
        .safeDrawingPadding()) {
        Box(Modifier.padding(horizontal = 30.dp, vertical = 10.dp).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Spacer(Modifier.size(56.dp).onGloballyPositioned { thumbnail = it.readerBounds() })
            Column(Modifier.layout { child, bounds ->
                val inset = (68.dp.roundToPx() * lyricProgress()).roundToInt().coerceAtMost(bounds.maxWidth)
                val content = child.measure(bounds.offset(horizontal = -inset))
                layout(content.width + inset, content.height) { content.placeRelative(inset, 0) }
            }
            .onGloballyPositioned { labels = it.readerBounds() }
            .graphicsLayer { alpha = if (showLabels) 0f else 1f }
            .then(if (music.hideControlsOnLyrics && pager.currentPage == 1) {
                Modifier.pointerInput(music) {
                    detectTapGestures(onTap = { music.expanded = false }, onDoubleTap = { music.toggle() },
                        onLongPress = { music.pane = "Lời bài hát" })
                }
            } else Modifier.readerPressClick(onClick = { music.expanded = false }))) {
            Text(song.title, style = MiuixTheme.textStyles.title3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = MiuixTheme.textStyles.body2, maxLines = 1,
                overflow = TextOverflow.Ellipsis, color = colors.onSurface.copy(alpha = .65f))
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 30.dp)) {
            val compact = maxHeight < 470.dp
            val landscape = maxWidth > maxHeight && maxWidth >= 480.dp
            val showControls = !music.hideControlsOnLyrics || pager.currentPage == 0
            val controlsWidth = maxWidth * .5f
            val duration = if (ui.smoothAnimations) 340 else 0
            val pages: @Composable (Modifier) -> Unit = { modifier ->
                HorizontalPager(pager, modifier.onGloballyPositioned { pageBounds = it.readerBounds() },
                    beyondViewportPageCount = 1) { index ->
                    Column(Modifier.fillMaxSize()) {
                        if (index == 1) {
                            MusicLyrics(song.id, lines, annotations, offset, music, ui.smoothAnimations,
                                pager.currentPage == 1 || pager.isScrollInProgress) {
                                music.pane = "Lời bài hát"
                            }
                        } else {
                            Box(Modifier.fillMaxWidth().weight(1f).onSizeChanged { artSlot = it },
                                contentAlignment = Alignment.Center) {
                                Spacer(Modifier.aspectRatio(1f).readerPressClick(onClick = { page(1) }))
                            }
                            if (music.showArtworkLyrics) MusicPreview(music, lines, compact) { page(1) }
                        }
                    }
                }
            }
            val controls: @Composable ColumnScope.() -> Unit = {
                MusicSeek(music, song, ui.smoothAnimations)
                MusicControls(music, ui, compact)
            }
            if (landscape) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    pages(Modifier.weight(1f).fillMaxHeight())
                    val width by animateDpAsState(if (showControls) controlsWidth else 0.dp,
                        tween(duration), label = "music controls width")
                    if (width > 0.dp) Box(Modifier.width(width).then(Modifier.graphicsLayer { clip = true })) {
                        Column(Modifier.requiredWidth(controlsWidth).padding(start = 24.dp)
                            .verticalScroll(rememberScrollState()), content = controls)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    pages(Modifier.weight(1f).fillMaxWidth())
                    AnimatedVisibility(visible = showControls,
                        enter = expandVertically(tween(duration), expandFrom = Alignment.Top) + fadeIn(tween(duration)),
                        exit = shrinkVertically(tween(duration), shrinkTowards = Alignment.Top) + fadeOut(tween(duration))) {
                        Column(Modifier.fillMaxWidth(), content = controls)
                    }
                }
            }
        }
    }
    // Keep a single cover outside the scrolling pages. Both endpoints are in root coordinates.
    if (host != null && !showCover && cover != null && thumbnail != null) {
        PlayerMorphOverlay(song = song, chapterTitle = song.artist, host = host,
            dockCover = thumbnail, fullCover = cover, dockLabels = null, fullLabels = null,
            lyrics = true, vinyl = false, readProgress = { 1f - lyricProgress() })
    }
    if (host != null && (showCover || showLabels)) {
        PlayerMorphOverlay(song = song, chapterTitle = song.artist, host = host,
            dockCover = if (showCover) reveal.dockCover else null,
            fullCover = if (pager.currentPage == 1) thumbnail else cover,
            dockLabels = if (showLabels) reveal.dockLabels else null, fullLabels = labels,
            lyrics = false, vinyl = false, roundDock = reveal.roundDock, readProgress = panel.progress)
    }

}

@Composable
private fun MusicPreview(music: LocalMusic, lines: List<Pair<Long, String>>, compact: Boolean, onClick: () -> Unit) {
    var active by remember(lines) { mutableIntStateOf(0) }
    LaunchedEffect(lines) {
        if (lines.isEmpty() || lines.first().first < 0) return@LaunchedEffect
        while (true) {
            val index = lines.binarySearchBy(music.position - music.lyricDelay) { it.first }
            active = if (index < 0) (-index - 2).coerceAtLeast(0) else index
            delay(200)
        }
    }
    Column(Modifier.fillMaxWidth().readerPressClick(onClick = onClick).padding(vertical = if (compact) 4.dp else 14.dp)) {
        val count = if (compact) 1 else 3
        val start = (active - count / 2).coerceIn(0, (lines.size - count).coerceAtLeast(0))
        if (lines.isEmpty()) Text("Thêm lời bài hát", style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface.copy(alpha = .6f))
        for (i in start until minOf(start + count, lines.size)) {
            val text = remember(lines[i]) { timedLyricWords(lines[i].second).joinToString("") { it.second } }
            Text(text, style = MiuixTheme.textStyles.body2, fontSize = music.previewSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = if (i == active) 1f else .5f))
        }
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
private fun MusicLyrics(
    songId: String,
    lyrics: List<Pair<Long, String>>,
    annotations: MusicLyricAnnotations,
    offsetMs: Long,
    music: LocalMusic,
    animate: Boolean,
    visible: Boolean,
    pickFile: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    if (lyrics.isEmpty()) {
        if (music.hideControlsOnLyrics) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Chưa có lời bài hát", color = colors.onSurface.copy(alpha = .6f))
        } else ReaderBasicComponent(title = "Thêm lời bài hát", summary = "LRC, TTML, SRT, VTT hoặc TXT", onClick = pickFile)
        return
    }
    val list = remember(songId, lyrics) { LazyListState() }
    val timed = remember(lyrics) { lyrics.first().first >= 0 }
    var active by remember(songId, lyrics) { mutableIntStateOf(-1) }
    val playbackTime = remember(songId, lyrics) { mutableLongStateOf(0L) }
    var follow by remember(songId, lyrics) { mutableStateOf(true) }
    val userDragging by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(userDragging) { if (userDragging) follow = false }
    LaunchedEffect(follow, list.isScrollInProgress, timed) {
        if (timed && !follow && !list.isScrollInProgress) {
            delay(5000)
            follow = true
        }
    }
    val hasWordTimes = remember(lyrics) { lyrics.any { it.second.contains('<') } }
    val estimate = music.wordMode == 2 || (music.wordMode == 1 && hasWordTimes)
    LaunchedEffect(timed, lyrics, songId, animate, music.playing, estimate, visible) {
        if (!visible || !timed) return@LaunchedEffect
        while (true) {
            val position = music.position - music.lyricDelay
            playbackTime.longValue = position
            var index = lyrics.binarySearch { it.first.compareTo(position) }
            if (index < 0) index = -index - 2
            while (index >= 0 && index < lyrics.lastIndex && lyrics[index + 1].first <= position) index++
            active = index
            if (animate && music.playing && music.wordMode != 3 && (estimate || lyrics.getOrNull(index)?.second?.contains('<') == true)) {
                withFrameNanos { }
            } else delay(if (music.playing) 60L else 180L)
        }
    }
    val viewportHeight by remember(list) { derivedStateOf { list.layoutInfo.viewportSize.height } }
    LaunchedEffect(active, follow, userDragging, animate, music.lyricSize, viewportHeight, music.speed) {
        if (!follow || active !in lyrics.indices || userDragging || viewportHeight == 0) return@LaunchedEffect
        if (list.layoutInfo.visibleItemsInfo.none { it.index == active }) list.scrollToItem(active)
        val layout = list.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.index == active } ?: return@LaunchedEffect
        val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
        val distance = item.offset + item.size / 2f - center
        val gap = lyrics.getOrNull(active + 1)?.first?.minus(lyrics[active].first)
        val tempo = if (gap != null && gap > 0) (1000f * music.speed / gap).coerceAtLeast(1f) else 1f
        if (animate) list.animateScrollBy(distance, spring(dampingRatio = 1f, stiffness = (80f * tempo * tempo).coerceAtMost(1200f)))
        else list.scrollBy(distance)
    }
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(vertical = if (timed) maxHeight * .49f else 10.dp),
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(
                            0f to Color.Transparent, .16f to Color.Black, .82f to Color.Black, 1f to Color.Transparent,
                        ), blendMode = BlendMode.DstIn)
                    },
            ) {
                itemsIndexed(lyrics) { index, line ->
                    val focused = !timed || index == active
                    val distance = kotlin.math.abs(index - active)
                    val blur by animateFloatAsState(
                        if (animate && music.lyricBlur && timed && follow && active >= 0) 3f * distance else 0f,
                        tween(if (animate) 300 else 0), label = "lyric blur",
                    )
                    val emphasis by animateFloatAsState(if (focused) 1f else 0f,
                        tween(if (animate) 300 else 0), label = "lyric focus")
                    val sweep = remember(lyrics, index, offsetMs, estimate) {
                        lyricSweep(line.second, line.first + offsetMs,
                            (lyrics.getOrNull(index + 1)?.first ?: -1L) + offsetMs, estimate)
                    }
                    val modifier = Modifier.fillMaxWidth().readerPressClick(enabled = timed, onClick = {
                        music.seek((line.first + music.lyricDelay).coerceAtLeast(0))
                        follow = true
                    }).padding(vertical = 15.dp).graphicsLayer {
                        alpha = if (follow) .4f + emphasis * .6f else .82f + emphasis * .18f
                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                            renderEffect = if (!focused && blur > 0f) BlurEffect(blur, blur, TileMode.Clamp) else null
                        }
                    }
                    val style = MiuixTheme.textStyles.title3.copy(
                        fontSize = music.lyricSize.sp, lineHeight = (music.lyricSize * 1.18f).sp,
                        fontWeight = FontWeight(music.lyricWeight), color = colors.onSurface,
                        textAlign = when (music.lyricAlign) {
                            1 -> TextAlign.Left
                            2 -> TextAlign.Center
                            3 -> TextAlign.Right
                            else -> if (line in annotations.alternate) TextAlign.End else TextAlign.Start
                        },
                    )
                    Column(modifier) {
                        if (music.showReadings) annotations.readings[line]?.let { reading ->
                            Text(reading, Modifier.fillMaxWidth(), textAlign = style.textAlign,
                                fontSize = (music.lyricSize * .55f).sp, lineHeight = (music.lyricSize * .7f).sp,
                                color = colors.onSurface.copy(alpha = .72f))
                        }
                        if (timed && focused && sweep.timed && music.wordMode != 3 && animate) {
                            SweepingLyric(sweep, style, Modifier.fillMaxWidth(), colors.onSurface) { playbackTime.longValue + offsetMs }
                        } else BasicText(sweep.text, Modifier.fillMaxWidth(), style)
                    }
                }
            }
            if (!music.hideControlsOnLyrics) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                ReaderIconButton(onClick = pickFile, backgroundColor = Color.Transparent) {
                    Icon(ReaderIcons.EditSubtitle, "Cài đặt lời bài hát", Modifier.size(24.dp),
                        tint = colors.onSurface.copy(alpha = .78f))
                }
                if (timed && !follow) ReaderIconButton(onClick = { follow = true }) {
                    Icon(ReaderIcons.SoundWave, "Về dòng đang hát")
                }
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

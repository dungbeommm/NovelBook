package com.novel.book.app.presentation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicText
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.presentation.theme.PlayerFlowTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.novel.book.app.presentation.components.*
import com.novel.book.app.presentation.motion.HapticSlider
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

internal fun parseMusicLyrics(raw: String): List<Pair<Long, String>> {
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
internal fun MusicPlayer(music: LocalMusic, ui: UiState) {
    val song = music.current ?: return
    val height = LocalWindowInfo.current.containerSize.height.coerceAtLeast(1)
    val opening = music.draggingOpen
    var drag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val target = when {
        opening -> (music.openingDrag / height).coerceIn(0f, 1f)
        dragging -> (1f - drag / height).coerceIn(0f, 1f)
        music.expanded -> 1f
        else -> 0f
    }
    val animated = animateFloatAsState(target,
        animationSpec = if (opening || dragging || !ui.smoothAnimations) snap() else spring(dampingRatio = 1f),
        label = "music player position")
    val visible by remember(animated) { derivedStateOf { animated.value > 0.001f } }
    val artwork = rememberPlayerBackdropArtwork(song.id, song.artwork, null, visible)
    val dark = when (ui.playerBackdropStyle) {
        PlayerBackdropStyle.DYNAMIC_FLOW -> artwork?.isDarkFlowArtwork()
        PlayerBackdropStyle.BLURRED -> true
    }
    val scope = rememberCoroutineScope()
    var rawLyrics by remember(song.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(song.id, music.expanded) {
        if (music.expanded) rawLyrics = music.lyrics(song)
    }
    val lyrics = remember(rawLyrics) { parseMusicLyrics(rawLyrics.orEmpty()) }
    val lyricOffsetMs = remember(rawLyrics) { lyricOffset(rawLyrics.orEmpty()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try { rawLyrics = music.importLyrics(song, uri) }
            catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                music.error = "Không đọc được tệp lời bài hát"
            }
        }
    }
    fun close() { if (music.pane.isNotEmpty()) music.pane="" else music.expanded=false }
    BackHandler(music.expanded, onBack = ::close)
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    if (visible || music.expanded) {
        PlayerFlowTheme(ui.colorMode, dark) {
            val colors = MiuixTheme.colorScheme
            Box(Modifier.fillMaxSize().graphicsLayer { translationY = size.height * (1f - animated.value.coerceIn(0f, 1f)) }) {
                PlayerBackdrop(artwork, ui.playerBackdropStyle, ui.smoothAnimations, music.playing,
                    modifier = Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures {} })
                Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=22.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    val dismissGesture = Modifier.draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { drag = (drag + it).coerceAtLeast(0f) },
                        enabled = music.expanded && music.pane.isEmpty(),
                        onDragStarted = { drag = 0f; dragging = true },
                        onDragStopped = { speed ->
                            if (drag > threshold || (drag > threshold / 4 && speed > threshold * 8)) close()
                            dragging = false
                        },
                    )
                    Row(Modifier.fillMaxWidth().then(dismissGesture),verticalAlignment=Alignment.CenterVertically) {
                        ReaderIconButton(onClick=::close) { Icon(ReaderIcons.ArrowDown,"Thu nhỏ") }
                        Box(Modifier.weight(1f),contentAlignment=Alignment.Center) {
                            Text(music.pane.ifEmpty { if(music.playing) "Đang phát" else "Đang tạm dừng" })
                        }
                        ReaderIconButton(onClick={music.pane="Hàng đợi"}) { Icon(ReaderIcons.More,"Hàng đợi") }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                        when(music.pane) {
                            "Hàng đợi" -> LazyColumn(Modifier.fillMaxSize()) {
                                itemsIndexed(music.queue) { _, item ->
                                    ReaderBasicComponent(title=item.title,summary=item.artist,
                                        startAction={AlbumArt(item,Modifier.padding(end=10.dp).size(42.dp))},
                                        onClick={music.play(item,music.queue)})
                                }
                            }
                            "Hẹn giờ" -> LazyColumn {
                                itemsIndexed(listOf(0,15,30,45,60,90)) { _, minutes ->
                                    ReaderBasicComponent(title=if(minutes==0) "Tắt hẹn giờ" else "$minutes phút",
                                        onClick={music.sleep(minutes);music.pane=""})
                                }
                            }
                            "Lời bài hát" -> MusicLyrics(song.id, lyrics, lyricOffsetMs, music, ui.smoothAnimations) {
                                picker.launch(arrayOf("*/*"))
                            }
                            else -> AlbumArt(song, Modifier.padding(10.dp).aspectRatio(1f).then(dismissGesture), 26.dp)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top=12.dp),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(song.title,style=MiuixTheme.textStyles.title4,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(song.artist,color=colors.onSurfaceVariantSummary,maxLines=1)
                        }
                        ReaderIconButton(onClick={ music.toggleSaved(song,true) }) {
                            Text(if(song.id in music.favorites) "♥" else "♡",style=MiuixTheme.textStyles.title4,color=colors.primary)
                        }
                    }
                    MusicSeek(music,song)
                    Row(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalArrangement=Arrangement.SpaceBetween,
                        verticalAlignment=Alignment.CenterVertically) {
                        ReaderIconButton(onClick=music::shuffleQueue) {
                            Icon(ReaderIcons.Sort1,"Trộn bài",tint=if(music.shuffle) colors.primary else colors.onSurface)
                        }
                        ReaderIconButton(onClick=music::previous) { Icon(ReaderIcons.MusicPrevious,"Bài trước") }
                        Box(Modifier.size(64.dp).background(colors.primary,CircleShape),contentAlignment=Alignment.Center) {
                            MusicPlayButton(music, Modifier.size(64.dp), 30.dp, colors.onPrimary)
                        }
                        ReaderIconButton(onClick=music::next) { Icon(ReaderIcons.MusicNext,"Bài tiếp") }
                        ReaderIconButton(onClick=music::cycle) {
                            if(music.repeat==Player.REPEAT_MODE_ONE) Text("↻ 1",color=colors.primary)
                            else Icon(ReaderIcons.Cycle,"Lặp lại",tint=if(music.repeat==Player.REPEAT_MODE_ALL) colors.primary else colors.onSurface)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical=14.dp),horizontalArrangement=Arrangement.SpaceAround) {
                        listOf("Lời bài hát" to ReaderIcons.Notes,"Hẹn giờ" to ReaderIcons.Timer,"Hàng đợi" to ReaderIcons.Playlist).forEach { (name,icon) ->
                            Column(Modifier.readerPressClick(onClick={music.pane=if(music.pane==name) "" else name}).padding(6.dp),
                                horizontalAlignment=Alignment.CenterHorizontally) {
                                Icon(icon,null,tint=if(music.pane==name) colors.primary else colors.onSurface)
                                Text(if(name=="Hẹn giờ" && music.timerMinutes>0) "${music.timerMinutes} phút" else name,
                                    style=MiuixTheme.textStyles.footnote2)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MusicPlayButton(music: LocalMusic, modifier: Modifier, size: androidx.compose.ui.unit.Dp, tint: Color, enabled: Boolean = true) {
    ReaderIconButton(onClick = music::toggle, modifier = modifier, enabled = enabled) {
        Icon(if (music.playing) ReaderIcons.MusicPause else ReaderIcons.MusicPlay,
            if (music.playing) "Tạm dừng" else "Phát", Modifier.size(size), tint = tint)
    }
}

@Composable
private fun MusicLyrics(
    songId: String,
    lyrics: List<Pair<Long, String>>,
    offsetMs: Long,
    music: LocalMusic,
    animate: Boolean,
    pickFile: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    if (lyrics.isEmpty()) {
        ReaderBasicComponent(title = "Thêm lời bài hát", summary = "LRC, SRT, VTT hoặc TXT", onClick = pickFile)
        return
    }
    val list = remember(songId) { LazyListState() }
    val timed = remember(lyrics) { lyrics.first().first >= 0 }
    var active by remember(songId, lyrics) { mutableIntStateOf(-1) }
    val playbackTime = remember(songId, lyrics) { mutableLongStateOf(0L) }
    var follow by remember(songId, lyrics) { mutableStateOf(true) }
    val userDragging by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(userDragging) { if (userDragging) follow = false }
    LaunchedEffect(timed, lyrics, songId) {
        if (!timed) return@LaunchedEffect
        while (true) {
            val position = music.position
            playbackTime.longValue = position
            var index = lyrics.binarySearch { it.first.compareTo(position) }
            if (index < 0) index = -index - 2
            while (index >= 0 && index < lyrics.lastIndex && lyrics[index + 1].first <= position) index++
            active = index
            delay(if (music.playing) 100L else 250L)
        }
    }
    LaunchedEffect(active, follow, userDragging, animate) {
        if (!follow || active < 0 || userDragging) return@LaunchedEffect
        if (list.layoutInfo.visibleItemsInfo.none { it.index == active }) list.scrollToItem(active)
        val layout = list.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.index == active } ?: return@LaunchedEffect
        val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
        val distance = item.offset + item.size / 2f - center
        if (animate) list.animateScrollBy(distance) else list.scrollBy(distance)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (timed && !follow) ReaderIconButton(onClick = { follow = true }) {
                Icon(ReaderIcons.SoundWave, "Về dòng đang hát")
            }
            ReaderIconButton(onClick = pickFile) { Icon(ReaderIcons.Folder, "Đổi tệp lời bài hát") }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(vertical = if (timed) maxHeight * .34f else 10.dp),
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(
                            0f to Color.Transparent, .12f to Color.Black, .88f to Color.Black, 1f to Color.Transparent,
                        ), blendMode = BlendMode.DstIn)
                    },
            ) {
                itemsIndexed(lyrics) { index, line ->
                    val focused = !timed || index == active
                    val blur by animateDpAsState(
                        if (timed && follow && active >= 0 && kotlin.math.abs(index - active) > 1) 1.5.dp else 0.dp,
                        label = "lyric blur",
                    )
                    val words = remember(line.second) { timedLyricWords(line.second) }
                    val foreground = colors.onSurface
                    val textColor = foreground.copy(alpha = if (focused) 1f else .56f)
                    val text = if (words.size == 1 && words.first().first < 0) {
                        buildAnnotatedString { append(line.second) }
                    } else {
                        val position = if (timed && focused) playbackTime.longValue + offsetMs else 0L
                        buildAnnotatedString {
                            words.forEach { (start, word) ->
                                val wordColor = if (focused && timed && start > position) foreground.copy(alpha = .48f) else textColor
                                withStyle(SpanStyle(color = wordColor)) { append(word) }
                            }
                        }
                    }
                    BasicText(
                        text, modifier = Modifier.fillMaxWidth().readerPressClick(enabled = timed, onClick = {
                            music.seek(line.first)
                            follow = true
                        }).padding(vertical = 12.dp).blur(blur),
                        style = MiuixTheme.textStyles.title3.copy(
                            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium, color = textColor,
                        ),
                    )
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
private fun MusicSeek(music: LocalMusic,song: Song) {
    var position by remember(song.id) { mutableLongStateOf(0L) }
    var drag by remember(song.id) { mutableStateOf<Float?>(null) }
    LaunchedEffect(song.id) { while(true) { position=music.position; delay(500) } }
    val duration = music.duration.coerceAtLeast(1L)
    val value=drag ?: (position.toFloat()/duration).coerceIn(0f,1f)
    HapticSlider(value,{drag=it},Modifier.fillMaxWidth(),onValueChangeFinished={
        drag?.let { position=(it*duration).toLong();music.seek(position) }
        drag=null
    })
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        Text(musicTime((value*duration).toLong()),style=MiuixTheme.textStyles.footnote2)
        Text(musicTime(duration), style = MiuixTheme.textStyles.footnote2)
    }
}

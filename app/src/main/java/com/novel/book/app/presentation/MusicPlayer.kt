package com.novel.book.app.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.Player
import com.novel.book.app.presentation.components.*
import com.novel.book.app.presentation.motion.HapticSlider
import com.novel.book.app.presentation.theme.rememberCoverSeedColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

private fun clock(ms: Long) = "${ms/60000}:" + (ms/1000%60).toString().padStart(2,'0')

@Composable
internal fun MusicPlayer(music: LocalMusic) {
    val song = music.current ?: return
    if (!music.expanded) return
    val colors = MiuixTheme.colorScheme
    val seed = rememberCoverSeedColor(song.artwork, colors.primary)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var lyrics by remember(song.id) { mutableStateOf(emptyList<Pair<Long,String>>()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val rows = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val chars = CharArray(256_000)
                        var n = 0
                        while (n < chars.size) {
                            val size = reader.read(chars,n,chars.size-n)
                            if (size <= 0) break
                            n += size
                        }
                        parseLrc(String(chars,0,n))
                    }
                }.getOrNull()
            }
            if (!rows.isNullOrEmpty()) lyrics = rows else music.error = "Không đọc được lời bài hát LRC"
        }
    }
    fun close() { if (music.pane.isNotEmpty()) music.pane="" else music.expanded=false }
    Dialog(onDismissRequest=::close,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            lerp(colors.surface,seed,.32f),colors.surface,lerp(colors.surface,seed,.15f))))
            .safeDrawingPadding().padding(horizontal=22.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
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
                    "Lời bài hát" -> Column {
                        ReaderBasicComponent(title="Chọn tệp .lrc",onClick={picker.launch(arrayOf("*/*"))})
                        val list = rememberLazyListState()
                        var active by remember { mutableIntStateOf(-1) }
                        LaunchedEffect(lyrics, song.id) {
                            while(true) {
                                val index = lyrics.indexOfLast { it.first <= music.position }
                                if(index != active) {
                                    active=index
                                    if(index>=0) list.animateScrollToItem((index-2).coerceAtLeast(0))
                                }
                                delay(300)
                            }
                        }
                        LazyColumn(state=list) {
                            itemsIndexed(lyrics) { i,line ->
                                Text(line.second,Modifier.padding(vertical=8.dp),style=MiuixTheme.textStyles.title4,
                                    color=if(i==active) colors.primary else colors.onSurfaceVariantSummary)
                            }
                        }
                    }
                    else -> AlbumArt(song,Modifier.padding(10.dp).aspectRatio(1f).pointerInput(song.id) {
                        var dy=0f
                        detectVerticalDragGestures(onDragStart={dy=0f},onDragEnd={if(dy>72.dp.toPx())close()}) { _,d -> dy+=d }
                    },26.dp)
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
                ReaderIconButton(onClick=music::previous) { Icon(ReaderIcons.PreviousPlayback,"Bài trước") }
                Box(Modifier.size(64.dp).background(colors.primary,CircleShape),contentAlignment=Alignment.Center) {
                    ReaderPlayPauseButton(playing=music.playing,buffering=false,smooth=true,size=64.dp,iconSize=30.dp,
                        tint=colors.onPrimary,onClick=music::toggle)
                }
                ReaderIconButton(onClick=music::next) { Icon(ReaderIcons.NextPlayback,"Bài tiếp") }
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

@Composable
private fun MusicSeek(music: LocalMusic,song: Song) {
    var position by remember(song.id) { mutableLongStateOf(0L) }
    var drag by remember(song.id) { mutableStateOf<Float?>(null) }
    LaunchedEffect(song.id) { while(true) { position=music.position; delay(500) } }
    val duration=song.duration.coerceAtLeast(1L)
    val value=drag ?: (position.toFloat()/duration).coerceIn(0f,1f)
    HapticSlider(value,{drag=it},Modifier.fillMaxWidth(),onValueChangeFinished={
        drag?.let { position=(it*duration).toLong();music.seek(position) }
        drag=null
    })
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        Text(clock((value*duration).toLong()),style=MiuixTheme.textStyles.footnote2)
        Text(clock(duration),style=MiuixTheme.textStyles.footnote2)
    }
}

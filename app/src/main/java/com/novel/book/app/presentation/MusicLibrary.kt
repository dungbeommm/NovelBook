package com.novel.book.app.presentation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import com.novel.book.app.presentation.components.*
import com.novel.book.app.video.VideoViewModel
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.basic.verticalScrollBar
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MusicEffects(vm: PlayerViewModel, video: VideoViewModel) {
    val music = vm.music
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    val playback by video.state.collectAsStateSafe()
    LaunchedEffect(playback.playing) { if (playback.playing) music.pause() }
    LaunchedEffect(music.error) {
        music.error?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        music.error = null
    }
    DisposableEffect(music, lifecycle, video) {
        music.beforePlay = {
            if (vm.currentUi().isPlaying || vm.currentUi().isBuffering) vm.pauseFromMedia()
            video.pauseForReaderAudio()
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) music.refresh()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            music.beforePlay = null
        }
    }
}

@Composable
internal fun MusicActions(music: LocalMusic) {
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), music::importAudio)
    ReaderGlassHeaderButton(onClick = { pickAudio.launch(arrayOf("*/*")) }) { Icon(ReaderIcons.Folder,"Thêm tệp nhạc") }
    ReaderGlassHeaderButton(onClick = { music.refresh() }) { Icon(ReaderIcons.Refresh,"Quét lại nhạc") }
}

@Composable
internal fun AlbumArt(song: Song, modifier: Modifier, corner: androidx.compose.ui.unit.Dp = 10.dp) {
    val colors = MiuixTheme.colorScheme
    Box(modifier.clip(RoundedCornerShape(corner)).background(colors.primary.copy(alpha=.12f)),
        contentAlignment = Alignment.Center) {
        Icon(ReaderIcons.Audio,null,Modifier.fillMaxSize(.42f),tint=colors.primary)
        AsyncImage(model = song.artwork, contentDescription = null, modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun RecentMusic(music: LocalMusic) {
    LazyRow(contentPadding = PaddingValues(horizontal = ReaderPageGutter),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(music.recent, key = { it.id }) { song ->
            Column(Modifier.width(108.dp).readerPressClick(onClick = { music.play(song, music.recent) })) {
                AlbumArt(song,Modifier.size(108.dp),14.dp)
                Text(song.title, Modifier.padding(top=6.dp),maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun MusicMini(music: LocalMusic, ui: UiState, wide: Boolean, compact: Boolean, interactive: Boolean) {
    val song = music.current ?: return
    val openPlayer = { music.pane = ""; music.expanded = true }
    ReaderSessionMiniPlayer(sessionKey = song.id, title = song.title, subtitle = song.artist, wide = wide,
        compact = compact, interactive = interactive, smooth = ui.smoothAnimations, openLabel = "Mở nhạc",
        open = openPlayer, previous = music::previous, next = music::next,
        revealModifier = Modifier.miniPlayerSwipeUp(
            enabled = interactive && !music.expanded,
            onStart = { music.draggingOpen = true; music.openingDrag = 0f },
            onDistance = { music.openingDrag = it },
            onRelease = { open, _ ->
                if (open) openPlayer()
                music.draggingOpen = false
                music.openingDrag = 0f
            },
        ),
        canGoBack = music.queue.isNotEmpty(),canGoForward = music.queue.size > 1,
        previousLabel = "Bài trước", nextLabel = "Bài tiếp",listLabel = "Hàng đợi", trailingNext = true,
        openList = { music.pane = "Hàng đợi"; music.expanded = true },
        artwork = { modifier, size, corner -> AlbumArt(song, modifier.size(size), corner) },
        mainAction = { size ->
            MusicPlayButton(music, Modifier.size(44.dp), size, MiuixTheme.colorScheme.onSurface, interactive)
        })
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun MusicLibrary(music: LocalMusic, padding: PaddingValues, scroll: ScrollBehavior, activePage: Boolean) {
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { music.refresh() }
    var tab by remember { mutableIntStateOf(0) }
    var group by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf<Song?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var sortField by rememberSaveable { mutableIntStateOf(0) }
    var descending by rememberSaveable { mutableStateOf(false) }
    val fields = listOf("Tên bài hát", "Nghệ sĩ", "Album", "Thời lượng")
    val scope = rememberCoroutineScope()
    val searching = music.searching
    val list = rememberLazyListState()
    LaunchedEffect(tab,group,filter,query,searching) { list.scrollToItem(0) }
    BackHandler(enabled = activePage && (searching || group != null || filter.isNotEmpty())) {
        when {
            searching -> music.searching = false
            group != null -> group = null
            else -> filter = ""
        }
    }
    val rows = remember(music.songs, music.favorites, music.playlist,filter,query,searching) {
        val all = when(filter) {
            "Yêu thích" -> music.songs.filter { it.id in music.favorites }
            "Playlist" -> music.songs.associateBy { it.id }.let { index -> music.playlist.mapNotNull(index::get) }
            else -> music.songs
        }
        if (!searching || query.isBlank()) all else all.filter {
            it.title.contains(query,true) || it.artist.contains(query,true) || it.album.contains(query,true) || it.folder.contains(query,true)
        }
    }
    val groups = remember(rows,tab) {
        if (tab==0) emptyMap() else rows.groupBy { when(tab) { 1->it.album; 2->it.artist; else->it.folder } }
    }
    val tracks = if (tab == 0) rows else groups[group].orEmpty()
    val visible = remember(tracks, sortField, descending, filter) {
        val collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("vi"))
        val ordering = Comparator<Song> { first, second ->
            val result = when (sortField) {
                1 -> collator.compare(first.artist, second.artist)
                2 -> collator.compare(first.album, second.album)
                3 -> first.duration.compareTo(second.duration)
                else -> collator.compare(first.title, second.title)
            }
            if (result == 0) collator.compare(first.title, second.title) else result
        }
        if (filter == "Playlist") tracks else tracks.sortedWith(if (descending) ordering.reversed() else ordering)
    }
    val colors = MiuixTheme.colorScheme
    ReaderPullToRefresh(scrollBehavior=scroll, busy=music.loading, enabled=music.granted,
        headerInset=padding.calculateTopPadding(),onRefresh=music::refresh) {
        val bar = if (visible.size >= 30) Modifier.verticalScrollBar(
            adapter = rememberScrollBarAdapter(list),
            trackPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = LocalBottomBarInset.current),
        ) else Modifier
        LazyColumn(state=list,modifier=Modifier.fillMaxSize().consumeWindowInsets(padding).then(bar),
            contentPadding=PaddingValues(top=padding.calculateTopPadding(),bottom=LocalBottomBarInset.current+24.dp)) {
            if (!music.granted) {
                item {
                    ReaderBasicComponent(title="Chọn nhạc trên thiết bị",summary="Chạm để cấp quyền đọc âm thanh. Nhạc được phát trực tiếp trên máy.",
                        onClick={ ask.launch(audioPermission) })
                }
            }
            item {
                ReaderFilterTabs(listOf("Bài hát","Album","Nghệ sĩ","Thư mục"),tab,
                    { tab=it; group=null; filter="" },Modifier.padding(horizontal=ReaderPageGutter).fillMaxWidth(),minWidth=60.dp)
                if (searching) ReaderThemedTextField(query,{ query=it },Modifier.fillMaxWidth().padding(16.dp),
                    label="Tìm nhạc trên máy",singleLine=true)
                Row(Modifier.padding(horizontal=ReaderPageGutter,vertical=14.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    for (label in listOf("Yêu thích","Playlist")) {
                        Row(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(colors.primary.copy(alpha=if (filter==label) .18f else .065f))
                            .readerPressClick(onClick={ filter=if(filter==label) "" else label;group=null;tab=0 })
                            .padding(16.dp), verticalAlignment=Alignment.CenterVertically) {
                            if (label=="Playlist") Icon(ReaderIcons.Playlist,null) else Text("♥",color=colors.primary)
                            Text(label,Modifier.padding(start=8.dp),maxLines=1)
                        }
                    }
                }
            }
            if (tab!=0 && group==null) {
                items(groups.keys.toList(),key={ "group:$it" }) { name ->
                    val tracks=groups.getValue(name)
                    ReaderBasicComponent(title=name,summary="${tracks.size} bài hát",
                        startAction={ AlbumArt(tracks.first(),Modifier.padding(end=12.dp).size(48.dp)) },
                        onClick={ group=name })
                }
            } else {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal=ReaderPageGutter),verticalAlignment=Alignment.CenterVertically) {
                        if (group!=null) ReaderIconButton(onClick={group=null}) { Icon(ReaderIcons.Back,"Trở lại") }
                        Column(Modifier.weight(1f)) {
                            Text(group ?: "${visible.size} bài hát", maxLines=1, overflow=TextOverflow.Ellipsis)
                            if (group == null && filter != "Playlist") Text(fields[sortField],
                                style = MiuixTheme.textStyles.footnote2, color = colors.onSurfaceVariantSummary)
                        }
                        if (visible.any { it.id == music.current?.id }) {
                            ReaderIconButton(onClick = {
                                val index = visible.indexOfFirst { it.id == music.current?.id }
                                if (index >= 0) scope.launch { list.scrollToItem(index + if (music.granted) 2 else 3) }
                            }) { Icon(ReaderIcons.SoundWave, "Đến bài đang phát") }
                        }
                        ReaderIconButton(enabled=visible.isNotEmpty(), onClick = {
                            visible.firstOrNull()?.let { music.play(it, visible, open = false) }
                        }) { Icon(ReaderIcons.MusicPlay, "Phát tất cả") }
                        ReaderIconButton(enabled=visible.isNotEmpty(),onClick={
                            val shuffled = visible.shuffled()
                            shuffled.firstOrNull()?.let { music.play(it, shuffled, open = false) }
                        }) {
                            Icon(ReaderIcons.Sort1,"Phát ngẫu nhiên")
                        }
                        if (filter != "Playlist") ReaderIconButton(onClick = { sortMenu = true }) {
                            Icon(ReaderIcons.Tune, "Sắp xếp bài hát")
                        }
                    }
                }
                items(visible, key = { it.id }, contentType = { "song" }) { song ->
                    Row(Modifier.fillMaxWidth().readerPressClick(onClick={music.play(song,visible,open=false)})
                        .padding(horizontal=ReaderPageGutter,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                        AlbumArt(song,Modifier.size(48.dp),8.dp)
                        val active=music.current?.id==song.id
                        Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                            Text(song.title,color=if(active) colors.primary else colors.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(listOf(song.artist, song.album).filter(String::isNotBlank).joinToString(" · "),
                                style=MiuixTheme.textStyles.footnote2,color=colors.onSurfaceVariantSummary,
                                maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                        if(active && music.playing) Icon(ReaderIcons.SoundWave,"Đang phát",tint=colors.primary)
                        else if (song.duration > 0) Text(musicTime(song.duration),
                            style = MiuixTheme.textStyles.footnote2, color = colors.onSurfaceVariantSummary)
                        ReaderIconButton(onClick={ menu=song }) { Icon(ReaderIcons.More,"Tùy chọn") }
                    }
                }
            }
            if (rows.isEmpty() && !music.loading) item {
                Text(if(filter=="Playlist") "Nhấn ⋯ ở bài hát để thêm vào Playlist" else "Không tìm thấy bài hát",
                    Modifier.padding(20.dp))
            }
        }
    }
    ReaderBottomSheet(show = sortMenu, title = "Sắp xếp bài hát", onDismissRequest = { sortMenu = false }) {
        fields.forEachIndexed { index, title ->
            ReaderBasicComponent(title = title, summary = if (index == sortField) "Đang dùng" else null,
                onClick = { sortField = index; sortMenu = false })
        }
        ReaderBasicComponent(title = if (descending) "Thứ tự giảm dần" else "Thứ tự tăng dần",
            onClick = { descending = !descending })
    }
    ReaderBottomSheet(show=menu!=null,title=menu?.title.orEmpty(),onDismissRequest={menu=null}) {
        menu?.let { song ->
            ReaderBasicComponent(title=if(song.id in music.favorites) "Bỏ yêu thích" else "Yêu thích",
                onClick={music.toggleSaved(song,true);menu=null})
            ReaderBasicComponent(title=if(song.id in music.playlist) "Xóa khỏi Playlist" else "Thêm vào Playlist",
                onClick={music.toggleSaved(song,false);menu=null})
        }
    }
}

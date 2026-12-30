package com.novel.book.app.presentation

import android.widget.Toast
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
internal fun MusicShuffleAction(music: LocalMusic) {
    ReaderGlassHeaderButton(onClick = { music.shuffleRequest++ }) { ShuffleIcon("Phát ngẫu nhiên") }
}

@Composable
internal fun MusicActions(music: LocalMusic) {
    ReaderGlassHeaderButton(onClick = { music.searching = !music.searching }) { Icon(ReaderIcons.Search, "Tìm bài hát") }
    ReaderGlassHeaderButton(onClick = { music.libraryMenu = true }) { Icon(ReaderIcons.Tune, "Thư viện và sắp xếp") }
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
    val reveal = music.reveal
    val openPlayer = { reveal.fromDock = true; music.pane = ""; music.expanded = true }
    CompositionLocalProvider(LocalPlayerReveal provides reveal) {
        ReaderSessionMiniPlayer(sessionKey = song.id, title = song.title, subtitle = song.artist, wide = wide,
        compact = compact, interactive = interactive, smooth = ui.smoothAnimations, openLabel = "Mở nhạc",
        open = openPlayer, previous = music::previous, next = music::next,
        revealModifier = Modifier.swipeUpToOpen(interactive && !music.expanded, true, openPlayer),
        labelBounds = { reveal.dockLabels = it },
        canGoBack = music.queue.isNotEmpty(),canGoForward = music.queue.size > 1,
        previousLabel = "Bài trước", nextLabel = "Bài tiếp",listLabel = "Hàng đợi",
        openList = { openPlayer(); music.pane = "Hàng đợi" },
        artwork = { modifier, size, corner -> AlbumArt(song, modifier.size(size).onGloballyPositioned { reveal.dockCover = it.readerBounds() }, corner) },
        mainAction = { size ->
            ReaderPlayPauseButton(music.playing, false, ui.smoothAnimations, 44.dp, size,
                MiuixTheme.colorScheme.onSurface, interactive, music::toggle)
        })
    }
}

@Composable
internal fun MusicLibrary(music: LocalMusic, padding: PaddingValues, scroll: ScrollBehavior, activePage: Boolean) {
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { music.refresh() }
    var tab by remember { mutableIntStateOf(0) }
    var group by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf<Song?>(null) }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), music::importAudio)
    val tabs = listOf("Bài hát", "Album", "Nghệ sĩ", "Thư mục", "Yêu thích", "Playlist")
    var sortField by rememberSaveable { mutableIntStateOf(0) }
    var descending by rememberSaveable { mutableStateOf(false) }
    val fields = listOf("Tên bài hát", "Nghệ sĩ", "Album", "Thời lượng")
    val scope = rememberCoroutineScope()
    val searching = music.searching
    val list = rememberLazyListState()
    LaunchedEffect(tab,group,filter,query,searching,sortField,descending) { list.scrollToItem(0) }
    BackHandler(enabled = activePage && (searching || group != null || filter.isNotEmpty() || tab != 0)) {
        when {
            searching -> music.searching = false
            group != null -> group = null
            else -> { filter = ""; tab = 0 }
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
    val shuffleRequest = music.shuffleRequest
    LaunchedEffect(shuffleRequest, activePage) {
        if (activePage && shuffleRequest > 0) {
            music.shuffleRequest = 0
            val shuffled = (if (tab != 0 && group == null) rows else visible).shuffled()
            shuffled.firstOrNull()?.let { music.play(it, shuffled, open = false) }
        }
    }
    val index = remember(visible, sortField, filter) {
        val map = linkedMapOf<String, Int>()
        if (sortField == 0 && filter != "Playlist") visible.forEachIndexed { i, song ->
            map.putIfAbsent(musicInitial(song.title), i)
        }
        map
    }
    val headerCount = (if (music.granted) 0 else 1) + (if (searching || tab != 0 || filter.isNotEmpty()) 1 else 0)
    val bottom = LocalBottomBarInset.current
    val top = padding.calculateTopPadding()
    Box(Modifier.fillMaxSize()) {
    ReaderPullToRefresh(scrollBehavior = scroll, busy = music.loading, enabled = music.granted,
        headerInset = top, onRefresh = music::refresh) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
            contentPadding = PaddingValues(top = top, bottom = bottom + 24.dp)) {
            if (!music.granted) {
                item {
                    ReaderBasicComponent(title="Chọn nhạc trên thiết bị",summary="Chạm để cấp quyền đọc âm thanh. Nhạc được phát trực tiếp trên máy.",
                        onClick={ ask.launch(audioPermission) })
                }
            }
            if (searching || tab != 0 || filter.isNotEmpty()) item {
                if (searching) ReaderThemedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(16.dp),
                    label = "Tìm nhạc trên máy", singleLine = true)
                if (tab != 0 || filter.isNotEmpty()) Row(Modifier.padding(horizontal = ReaderPageGutter),
                    verticalAlignment = Alignment.CenterVertically) {
                    ReaderIconButton(onClick = {
                        if (group != null) group = null else { tab = 0; filter = "" }
                    }) { Icon(ReaderIcons.Back, "Trở lại") }
                    Text(group ?: filter.ifEmpty { tabs[tab] }, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                items(visible, key = { it.id }, contentType = { "song" }) { song ->
                    Row(Modifier.fillMaxWidth().readerPressClick(onClick={music.play(song,visible,open=false)})
                        .padding(start = 16.dp, end = 19.dp, top = 8.dp, bottom = 8.dp),verticalAlignment=Alignment.CenterVertically) {
                        AlbumArt(song,Modifier.size(48.dp),6.dp)
                        val active=music.current?.id==song.id
                        Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                            Text(song.title,color=if(active) colors.primary else colors.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val quality = musicQuality(song.filename, song.bitrate)
                                if (quality != null) {
                                    val ink = if (quality == "SQ") Color(0xFF8864D6) else colors.primary
                                    Text(quality, Modifier.background(ink.copy(alpha = .15f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp), color = ink, fontSize = 10.sp)
                                    Spacer(Modifier.width(5.dp))
                                }
                                Text(song.artist, style = MiuixTheme.textStyles.footnote2,
                                    color = colors.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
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
        if (index.size > 1) {
            Column(Modifier.align(Alignment.CenterEnd).padding(top = top, bottom = bottom)
                .width(22.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                val positions = index.values.toList()
                Column(Modifier.fillMaxWidth().heightIn(max = (index.size * 16).dp).fillMaxHeight()
                    .pointerInput(positions, headerCount) {
                        detectTapGestures { point ->
                            val i = (point.y * positions.size / size.height).toInt().coerceIn(positions.indices)
                            scope.launch { list.scrollToItem(positions[i] + headerCount) }
                        }
                    }.pointerInput(positions, headerCount) {
                        var last = -1
                        detectDragGestures(onDragStart = { last = -1 }) { change, _ ->
                            change.consume()
                            val i = (change.position.y * positions.size / size.height).toInt().coerceIn(positions.indices)
                            if (i != last) scope.launch { list.scrollToItem(positions[i] + headerCount) }
                            last = i
                        }
                    }, horizontalAlignment = Alignment.CenterHorizontally) {
                    index.keys.forEach { letter ->
                        Text(letter, Modifier.weight(1f), fontSize = 10.sp, lineHeight = 11.sp,
                            color = colors.onSurfaceVariantSummary)
                    }
                }
            }
        }
        val currentIndex = remember(visible, music.current) { visible.indexOfFirst { it.id == music.current?.id } }
        if (currentIndex >= 0) ReaderIconButton(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 26.dp, bottom = bottom + 10.dp),
            backgroundColor = colors.surface.copy(alpha = .9f),
            onClick = { scope.launch { list.animateScrollToItem(currentIndex + headerCount) } },
        ) { Icon(ReaderIcons.SoundWave, "Đến bài đang phát") }
    }
    ReaderBottomSheet(show = activePage && music.libraryMenu, title = "Thư viện và sắp xếp",
        onDismissRequest = { music.libraryMenu = false }) {
        Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState())) {
            ReaderBasicComponent(title = "Thêm tệp nhạc", onClick = {
                music.libraryMenu = false
                pickAudio.launch(arrayOf("*/*"))
            })
            ReaderBasicComponent(title = "Quét lại nhạc", onClick = { music.refresh(); music.libraryMenu = false })
            tabs.forEachIndexed { i, name ->
                ReaderBasicComponent(title = name, onClick = {
                    group = null
                    filter = if (i > 3) name else ""
                    tab = if (i > 3) 0 else i
                    music.libraryMenu = false
                })
            }
            fields.forEachIndexed { i, title ->
                ReaderBasicComponent(title = "Sắp theo " + title.lowercase(),
                    summary = if (i == sortField) "Đang dùng" else null,
                    onClick = { sortField = i; music.libraryMenu = false })
            }
            ReaderBasicComponent(title = if (descending) "Thứ tự giảm dần" else "Thứ tự tăng dần",
                onClick = { descending = !descending })
        }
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

internal fun musicInitial(title: String): String {
    val letter = java.text.Normalizer.normalize(title.trimStart(), java.text.Normalizer.Form.NFD)
        .firstOrNull()?.uppercaseChar()
    return when (letter) {
        'Đ' -> "D"
        in 'A'..'Z' -> letter.toString()
        else -> "#"
    }
}

internal fun musicQuality(filename: String, bitrate: Int): String? = when {
    filename.substringAfterLast('.').lowercase() in setOf("flac", "alac") -> "SQ"
    bitrate >= 256_000 -> "HQ"
    else -> null
}

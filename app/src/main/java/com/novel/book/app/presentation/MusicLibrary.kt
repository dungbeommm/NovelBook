package com.novel.book.app.presentation

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import com.novel.book.app.presentation.melox.*
import coil.request.ImageRequest
import android.widget.Toast
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextAlign
import androidx.core.app.ActivityCompat
import com.novel.book.app.presentation.screens.findActivity
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.novel.book.app.R
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.VerticalSlider
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.Stroke
import com.novel.book.app.presentation.components.miniPlayerHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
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
import kotlinx.coroutines.delay
import com.novel.book.app.presentation.components.*
import com.novel.book.app.video.VideoViewModel
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MusicEffects(vm: PlayerViewModel, video: VideoViewModel) {
    val music = vm.music
    MusicLyricSession(music)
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

internal enum class MusicSort(val label: String) {
    TITLE("Tên bài hát"), ARTIST("Nghệ sĩ"), ALBUM("Album"), FILE("Tên tệp"),
    SIZE("Dung lượng"), ADDED("Ngày thêm"), DURATION("Thời lượng"), COUNT("Số bài hát"),
}

private val musicTabs = listOf("Bài hát", "Album", "Nghệ sĩ", "Thư mục")

@Composable
internal fun MusicActions(music: LocalMusic) {
    MusicShuffleAction(music)
    MusicSortMenu(music)
}

@Composable
internal fun MusicHeader(music: LocalMusic, header: ReaderSearchHeaderState, searchOpen: Boolean, onCloseSearch: () -> Unit) {
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter)) {
        ReaderFilterTabs(musicTabs, music.category, { index ->
            focus.clearFocus()
            music.playlistFilter = null
            music.category = index
            music.group = null
        }, Modifier.fillMaxWidth().padding(vertical = 6.dp), minWidth = 60.dp)
        if (searchOpen) {
            ReaderSearchField(
                query = music.query, onQueryChange = { music.query = it.take(160) },
                label = "Tìm bài hát, nghệ sĩ, album hoặc thư mục",
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                headerState = header, onSearch = { focus.clearFocus() }, onCancel = onCloseSearch,
            )
        }
    }
}

@Composable
internal fun AlbumArt(
    song: Song, modifier: Modifier, corner: androidx.compose.ui.unit.Dp = 10.dp,
    fit: Boolean = false,
    onArtwork: ((Bitmap?) -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    Box(modifier.clip(RoundedCornerShape(corner)).background(colors.primary.copy(alpha=.12f)),
        contentAlignment = Alignment.Center) {
        Icon(ReaderIcons.Audio,null,Modifier.fillMaxSize(.42f),tint=colors.primary)
        val context = LocalContext.current
        var readEmbedded by remember(song.id, song.artwork) { mutableStateOf(song.artwork.isBlank()) }
        val data: Any? = if (!readEmbedded) song.artwork else key(song.id) {
            val image by produceState<ByteArray?>(null) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, song.id.toUri())
                            retriever.embeddedPicture
                        } finally {
                            retriever.release()
                        }
                    }.getOrNull()
                }
                if (value == null) onArtwork?.invoke(null)
            }
            image
        }
        if (data != null) {
            val model = remember(data, onArtwork != null, context) {
                if (onArtwork == null) data
                else ImageRequest.Builder(context).data(data).size(256).allowHardware(false).build()
            }
            AsyncImage(model = model, contentDescription = null, modifier = Modifier.matchParentSize(),
                contentScale = if (fit) ContentScale.Fit else ContentScale.Crop, onError = { if (readEmbedded) onArtwork?.invoke(null) else readEmbedded = true },
                onSuccess = { result ->
                    onArtwork?.invoke((result.result.drawable as? BitmapDrawable)?.bitmap)
                })
        }
    }
}

/** Keep the 48dp slot while insetting the active artwork into its highlight.
 * The row already has 8dp start and 6dp vertical padding: a 44dp image
 * aligned to start and centered vertically gives matching 8dp top/bottom/start.
 */
@Composable
internal fun MusicSongRowCover(music: LocalMusic, song: Song, active: Boolean, faded: Boolean = false) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.CenterStart) {
        AlbumArt(
            song, Modifier.size(if (active) 44.dp else 48.dp)
                .then(if (faded) Modifier.graphicsLayer { alpha = .10f } else Modifier),
            6.dp, fit = music.optionEnabled("rect"),
        )
    }
}

@Composable
internal fun MusicMini(music: LocalMusic, ui: UiState, wide: Boolean, compact: Boolean, interactive: Boolean,
    roundSong: Song? = null,
) {
    val song = roundSong ?: music.current ?: return
    val reveal = music.reveal
    val openPlayer = { reveal.fromDock = true; music.pane = ""; music.expanded = true }
    if (roundSong != null) {
        val diameter = miniPlayerHeight(wide)
        val tint = MiuixTheme.colorScheme.primary
        var progress by remember(song.id) { mutableFloatStateOf(0f) }
        LaunchedEffect(song.id, interactive, music.playing, music.expanded) {
            if (!interactive || music.expanded) return@LaunchedEffect
            while (true) {
                val duration = music.duration
                progress = if (duration > 0) (music.position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                delay(if (music.playing) 250L else 1000L)
            }
        }
        CompositionLocalProvider(LocalPlayerReveal provides reveal) {
            Box(Modifier.size(diameter)
                .then(if (interactive) Modifier.swipeUpToOpen(!music.expanded, true, openPlayer) else Modifier)
                .semantics { contentDescription = "Mở nhạc, ${song.title}" }
                .clickable(enabled = interactive, onClick = openPlayer)
                .padding(2.dp).drawWithContent {
                    drawContent()
                    val stroke = Stroke(2.dp.toPx())
                    drawArc(tint.copy(alpha = 0.2f), -90f, 360f, false, style = stroke)
                    drawArc(tint, -90f, 360f * progress, false, style = stroke)
                }.padding(3.dp)) {
                AlbumArt(song, Modifier.fillMaxSize().onGloballyPositioned {
                    if (interactive) {
                        reveal.roundDock = true
                        reveal.dockCover = it.readerBounds()
                        reveal.dockLabels = null
                    }
                }, diameter / 2)
            }
        }
        return
    }
    CompositionLocalProvider(LocalPlayerReveal provides reveal) {
        ReaderSessionMiniPlayer(sessionKey = song.id, title = song.title, subtitle = song.artist, wide = wide,
        subtitleContent = if (compactLyricsDocument(music.lyricState, song.id) == null || !music.miniLyrics || !interactive || music.expanded) null else ({
            key(song.id) {
                MiniPlayerLyrics(compactLyricsDocument(music.lyricState, song.id), music.lyricClock,
                    song.artist, MiuixTheme.textStyles.footnote1, MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = .74f),
                    true, music.animationMode(ui.smoothAnimations), lyricAdvanceEnabled = music.advanceLyrics)
            }
        }),
        compact = compact, interactive = interactive, smooth = ui.smoothAnimations, openLabel = "Mở nhạc",
        open = openPlayer, previous = music::previous, next = music::next,
        revealModifier = Modifier.then(if (music.optionEnabled("progress")) {
            val tint = MiuixTheme.colorScheme.primary
            var fraction by remember(song.id) { mutableFloatStateOf(0f) }
            LaunchedEffect(song.id, music.playing, music.expanded, interactive) {
                while (interactive && !music.expanded) {
                    fraction = (music.position.toFloat() / music.duration.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    if (!music.playing) break
                    delay(250)
                }
            }
            Modifier.drawWithContent {
                drawContent()
                drawLine(tint, androidx.compose.ui.geometry.Offset(0f, size.height - 2.dp.toPx()),
                    androidx.compose.ui.geometry.Offset(size.width * fraction, size.height - 2.dp.toPx()), 2.dp.toPx())
            }
        } else Modifier).swipeUpToOpen(interactive && !music.expanded, true, openPlayer),
        labelBounds = { reveal.dockLabels = it },
        canGoBack = music.queue.isNotEmpty(),canGoForward = music.queue.size > 1,
        previousLabel = "Bài trước", nextLabel = "Bài tiếp",listLabel = "Hàng đợi",
        openList = { music.queueVisible = true },
        artwork = { modifier, size, corner -> AlbumArt(song, modifier.size(size).onGloballyPositioned {
            reveal.roundDock = false
            reveal.dockCover = it.readerBounds()
            if (compact) reveal.dockLabels = null
        }, corner) },
        mainAction = { size ->
            ReaderPlayPauseButton(music.playing, false, ui.smoothAnimations, 44.dp, size,
                MiuixTheme.colorScheme.onSurface, interactive, music::toggle)
        })
    }
}

internal fun sortMusic(tracks: List<Song>, sort: MusicSort, descending: Boolean): List<Song> {
    val collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("vi"))
    val comparator = Comparator<Song> { a, b ->
        val result = when (sort) {
            MusicSort.ARTIST -> collator.compare(a.artist, b.artist)
            MusicSort.ALBUM -> collator.compare(a.album, b.album)
            MusicSort.FILE -> collator.compare(a.filename, b.filename)
            MusicSort.DURATION -> a.duration.compareTo(b.duration)
            MusicSort.SIZE -> a.sizeBytes.compareTo(b.sizeBytes)
            MusicSort.ADDED -> a.added.compareTo(b.added)
            else -> 0
        }
        if (result == 0) collator.compare(a.title, b.title) else result
    }
    return tracks.sortedWith(if (descending) comparator.reversed() else comparator)
}

internal enum class MusicAccess { REQUEST, SETTINGS, LIBRARY }

internal fun musicAccess(granted: Boolean, deniedPermanently: Boolean, importedOnly: Boolean): MusicAccess = when {
    granted || importedOnly -> MusicAccess.LIBRARY
    deniedPermanently -> MusicAccess.SETTINGS
    else -> MusicAccess.REQUEST
}

@Composable
internal fun MusicLibrary(
    music: LocalMusic, padding: PaddingValues, header: ReaderSearchHeaderState,
    list: LazyListState, albumGrid: LazyGridState, artistList: LazyListState, activePage: Boolean,
    searchOpen: Boolean, onCloseSearch: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val category = music.category
    val group = music.playlistFilter ?: music.group
    val query = music.query.trim()
    val grouping = music.browsingGroups
    val sort = if (grouping) music.groupSort else music.songSort
    val descending = music.descending
    val colors = MiuixTheme.colorScheme
    var importedOnly by rememberSaveable(music.granted) { mutableStateOf(false) }
    var deniedPermanently by rememberSaveable(music.granted) { mutableStateOf(false) }
    val access = musicAccess(music.granted, deniedPermanently, importedOnly && music.songs.isNotEmpty())
    LaunchedEffect(category, group, query, sort, descending) {
        if (category !in 1..2 || !grouping) list.scrollToItem(0)
    }
    BackHandler(activePage && music.detailRoutes.isEmpty() && !music.expanded && !music.queueVisible &&
        (searchOpen || query.isNotEmpty() || group != null || importedOnly)) {
        when {
            searchOpen -> onCloseSearch()
            query.isNotEmpty() -> music.query = ""
            group != null -> { music.group = null; music.playlistFilter = null }
            else -> importedOnly = false
        }
    }
    val bottom = LocalBottomBarInset.current
    val top = padding.calculateTopPadding()
    if (access != MusicAccess.LIBRARY) {
        val context = LocalContext.current
        val settings = access == MusicAccess.SETTINGS
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            deniedPermanently = !granted && context.findActivity()?.let {
                !ActivityCompat.shouldShowRequestPermissionRationale(it, audioPermission)
            } == true
            music.refresh()
        }
        Column(
            Modifier.fillMaxSize().padding(top = top, bottom = bottom)
                .verticalScroll(rememberScrollState()).padding(horizontal = ReaderPageGutter, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(ReaderIcons.Folder, null, Modifier.size(56.dp), colors.primary)
            Spacer(Modifier.height(16.dp))
            Text("Truy cập nhạc", style = MiuixTheme.textStyles.title3)
            Spacer(Modifier.height(8.dp))
            Text("Cho phép NovelBook truy cập tệp âm thanh để hiển thị nhạc có trên thiết bị.",
                Modifier.widthIn(max = 320.dp), textAlign = TextAlign.Center,
                style = MiuixTheme.textStyles.body2, color = colors.onSurfaceVariantSummary)
            if (settings) {
                Text("Trong Cài đặt, chọn Quyền rồi cho phép truy cập nhạc và âm thanh.",
                    Modifier.widthIn(max = 320.dp).padding(top = 8.dp), textAlign = TextAlign.Center,
                    style = MiuixTheme.textStyles.footnote1)
            }
            Spacer(Modifier.height(20.dp))
            Button(onClick = {
                if (!settings) ask.launch(audioPermission)
                else runCatching {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        "package:${context.packageName}".toUri()))
                }.onFailure { Toast.makeText(context, "Hãy mở Cài đặt ứng dụng NovelBook", Toast.LENGTH_LONG).show() }
            }, colors = ButtonDefaults.buttonColorsPrimary()) {
                Text(if (settings) "Mở Cài đặt" else "Cấp quyền")
            }
            // Files chosen through Android's document picker have their own URI grants.
            if (music.songs.isNotEmpty()) {
                ReaderTextButton("Xem tệp đã thêm", { importedOnly = true }, Modifier.padding(top = 8.dp))
            }
        }
        return
    }
    val rows = remember(music.songs, query, music.hiddenIds, music.playlistFilter, music.playlistRevision, grouping, category) {
        val all = music.songs.filterNot { it.id in music.hiddenIds }
        val library = music.playlistFilter?.let { name ->
            val index = all.associateBy { it.id }
            music.playlist(name).mapNotNull(index::get)
        } ?: all
        if (query.isEmpty() || grouping && category in 1..2) library else library.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) ||
                it.album.contains(query, true) || it.albumArtist?.contains(query, true) == true ||
                it.folder.contains(query, true) || it.filename.contains(query, true)
        }
    }
    // Album and artist libraries follow Melox's own grouping and independent sort state.
    // Do not compute all album and artist rows for the song or folder tab.
    if (grouping && category in 1..2) {
        MusicGroupedLibrary(music, rows, category, query, padding, header, albumGrid, artistList, activePage)
        return
    }
    val groups = remember(rows, category) {
        if (category == 0) emptyMap() else rows.groupBy {
            when (category) { 1 -> it.album; 2 -> it.artist; else -> it.folder }
        }
    }
    val names = remember(groups, sort, descending) {
        val collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("vi"))
        val order = Comparator<String> { a, b ->
            val count = if (sort == MusicSort.COUNT) groups.getValue(a).size.compareTo(groups.getValue(b).size) else 0
            if (count == 0) collator.compare(a, b) else count
        }
        groups.keys.sortedWith(if (descending) order.reversed() else order)
    }
    val tracks = if (category == 0) rows else groups[group].orEmpty()
    val visible = remember(tracks, sort, descending) { sortMusic(tracks, sort, descending) }
    val shuffleRequest = music.shuffleRequest
    LaunchedEffect(shuffleRequest, activePage) {
        if (activePage && shuffleRequest > 0) {
            music.shuffleRequest = 0
            val shuffled = (if (grouping) rows else visible).shuffled()
            shuffled.firstOrNull()?.let { music.play(it, shuffled, open = false) }
        }
    }
    val index = remember(names, visible, sort, grouping) {
        val map = linkedMapOf<String, Int>()
        if (grouping && sort == MusicSort.TITLE) names.forEachIndexed { i, name ->
            map.putIfAbsent(musicInitial(name), i)
        } else if (!grouping) visible.forEachIndexed { i, song ->
            val key = when (sort) {
                MusicSort.TITLE -> song.title
                MusicSort.ARTIST -> song.artist
                MusicSort.ALBUM -> song.album
                MusicSort.FILE -> song.filename
                else -> return@forEachIndexed
            }
            map.putIfAbsent(musicInitial(key), i)
        }
        map
    }
    val headerCount = if (group == null) 0 else 1
    Box(Modifier.fillMaxSize()) {
        ReaderPullToRefresh(scrollBehavior = header.scrollBehavior, busy = music.loading, enabled = music.granted,
            headerInset = top, onRefresh = music::pullRefresh) {
            LazyColumn(state = list, modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
                contentPadding = PaddingValues(top = top, bottom = bottom + 24.dp)) {
                if (group != null) item {
                    Row(Modifier.padding(horizontal = ReaderPageGutter), verticalAlignment = Alignment.CenterVertically) {
                        ReaderIconButton(onClick = { music.group = null; music.playlistFilter = null }) { Icon(ReaderIcons.Back, "Trở lại") }
                        Text(group, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (grouping) {
                    items(names, key = { "group:$it" }) { name ->
                        val members = groups.getValue(name)
                        ReaderBasicComponent(modifier = Modifier.padding(end = 20.dp), title = name,
                            summary = "${members.size} bài hát",
                            startAction = { if (music.optionEnabled("covers", true)) AlbumArt(members.first(), Modifier.padding(end = 12.dp).size(48.dp), fit = music.optionEnabled("rect")) },
                            onClick = { music.group = name })
                    }
                } else {
                    items(visible, key = { it.id }, contentType = { "song" }) { song ->
                        val active = music.current?.id == song.id
                        val highlight = if (active) Modifier.readerCardMaterial(colors.surfaceContainerHigh, 16.dp)
                            else Modifier
                        Row(
                            Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 2.dp, bottom = 2.dp)
                                .then(highlight).semantics { selected = active }
                                .readerPressClick(onClick = { music.play(song, visible, open = false) })
                                .padding(start = 8.dp, end = 3.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (music.optionEnabled("covers", true)) MusicSongRowCover(music, song, active)
                            Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                                Text(song.title,color=if(active) colors.primary else colors.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MusicQualityBadge(song)
                                    Text(song.artist, style = MiuixTheme.textStyles.footnote2,
                                        color = colors.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (song.duration > 0) Text(musicTime(song.duration),
                                style = MiuixTheme.textStyles.footnote2, color = colors.onSurfaceVariantSummary)
                            ReaderIconButton(onClick = {
                                music.actionSong = song
                            }, backgroundColor = Color.Transparent) {
                                Icon(ReaderIcons.More, "Tùy chọn")
                            }
                        }
                    }
                }
                if (music.granted && visible.isEmpty() && (!grouping || names.isEmpty()) && !music.loading) item {
                    Text("Không tìm thấy bài hát", Modifier.padding(20.dp))
                }
            }
        }
        if (index.size > 1) {
            Box(Modifier.align(Alignment.CenterEnd).padding(top = top, bottom = bottom)) {
                MusicIndex(index, headerCount, { list.firstVisibleItemIndex }, { list.requestScrollToItem(it) })
            }
        }
        val currentIndex = remember(visible, music.current) { visible.indexOfFirst { it.id == music.current?.id } }
        if (currentIndex >= 0) ReaderIconButton(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 26.dp, bottom = bottom + 10.dp)
                .readerCardMaterial(colors.surface, androidx.compose.foundation.shape.CircleShape),
            backgroundColor = androidx.compose.ui.graphics.Color.Transparent,
            onClick = { scope.launch { list.animateScrollToItem(currentIndex + headerCount) } },
        ) {
            Icon(painterResource(R.drawable.music_locate), "Đến bài đang phát", Modifier.size(24.dp), colors.onSurface)
        }
    }
}

// Melox SortScrollPosition.kt (d19d5a1, GPL-3.0): keep the numeric viewport
// on reorder instead of letting LazyLayout follow the old first item's key.
private class RenderedMusicGroupSort(var key: Any)

@Composable
private fun MusicGroupedLibrary(
    music: LocalMusic, rows: List<Song>, category: Int, query: String,
    padding: PaddingValues, header: ReaderSearchHeaderState,
    albumGrid: LazyGridState, artistList: LazyListState, activePage: Boolean,
) {
    val top = padding.calculateTopPadding()
    val bottom = LocalBottomBarInset.current
    val album = category == 1
    val albumConfig = music.albumSortConfig
    val artistConfig = music.artistSortConfig
    val albumGroups = remember(rows, album) { if (album) groupMusicAlbums(rows) else emptyList() }
    val artistGroups = remember(rows, album) { if (!album) groupMusicArtists(rows) else emptyList() }
    val albums = remember(albumGroups, albumConfig.field, albumConfig.descending, query) {
        sortMusicAlbums(albumGroups.filter {
            query.isBlank() || it.name.contains(query, true) || it.albumArtist.contains(query, true)
        }, albumConfig)
    }
    val artists = remember(artistGroups, artistConfig, query) {
        sortMusicArtists(artistGroups.filter { query.isBlank() || it.name.contains(query, true) }, artistConfig)
    }
    val sortKey: Any = if (album) albumConfig.field to albumConfig.descending else artistConfig
    val itemCount = if (album) albums.size else artists.size
    val layoutKey: Any = if (album) albumConfig.gridStyle else Unit
    val renderedSort = remember(category, query, itemCount, layoutKey) { RenderedMusicGroupSort(sortKey) }
    SideEffect {
        if (renderedSort.key != sortKey) {
            // requestScrollToItem takes precedence over stable-key anchoring in
            // the next measure. At the top, reversing A→Z therefore stays at
            // (0, 0), rather than scrolling to the previous first artist/album.
            if (album) {
                albumGrid.requestScrollToItem(albumGrid.firstVisibleItemIndex.coerceIn(0, (itemCount - 1).coerceAtLeast(0)),
                    albumGrid.firstVisibleItemScrollOffset)
            } else {
                artistList.requestScrollToItem(artistList.firstVisibleItemIndex.coerceIn(0, (itemCount - 1).coerceAtLeast(0)),
                    artistList.firstVisibleItemScrollOffset)
            }
            renderedSort.key = sortKey
        }
    }
    val index = remember(album, albums, artists, albumConfig.field, artistConfig.field, query) {
        val map = linkedMapOf<String, Int>()
        if (query.isBlank()) {
            if (album && albumConfig.field in setOf(MusicAlbumSortField.ALBUM, MusicAlbumSortField.ALBUM_ARTIST)) {
                albums.forEachIndexed { i, group ->
                    map.putIfAbsent(albumAlphabetInitial(if (albumConfig.field == MusicAlbumSortField.ALBUM_ARTIST) group.albumArtist else group.name), i)
                }
            } else if (!album && artistConfig.field == MusicArtistSortField.NAME) {
                artists.forEachIndexed { i, group -> map.putIfAbsent(musicInitial(group.name), i) }
            }
        }
        map
    }
    val shuffleRequest = music.shuffleRequest
    LaunchedEffect(shuffleRequest, activePage) {
        if (activePage && shuffleRequest > 0) {
            music.shuffleRequest = 0
            val groupedTracks = if (album) albums.flatMap { it.tracks } else artists.flatMap { it.tracks }
            val shuffled = groupedTracks.distinctBy(Song::id).shuffled()
            shuffled.firstOrNull()?.let { music.play(it, shuffled, open = false) }
        }
    }
    var lastQuery by rememberSaveable(category) { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (lastQuery != query) {
            if (album) albumGrid.requestScrollToItem(0) else artistList.requestScrollToItem(0)
            lastQuery = query
        }
    }
    val showIndex = if (album) index.isNotEmpty() else index.size > 1
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Melox keeps album gutters symmetric; the narrow alphabet bar overlays
        // the trailing margin rather than taking width from the final column.
        val columns = if (album) musicAlbumGridColumns(albumConfig.gridStyle, maxWidth, useReaderWideLayout()) else 1
        ReaderPullToRefresh(scrollBehavior = header.scrollBehavior, busy = music.loading,
            enabled = music.granted, headerInset = top, onRefresh = music::pullRefresh) {
            if (album) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = albumGrid,
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 12.dp, bottom = bottom + 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(albums, key = { it.key }, contentType = { albumConfig.gridStyle }) { group ->
                        MusicAlbumGridItem(group, albumConfig.gridStyle, onClick = {
                            music.detailRoutes = listOf(MusicDetailRoute.Album(group.key))
                        })
                    }
                }
            } else {
                LazyColumn(
                    state = artistList,
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
                    contentPadding = PaddingValues(end = if (showIndex) MusicIndexContentEndPadding - 28.dp else 0.dp, top = top + 12.dp, bottom = bottom + 24.dp),
                ) {
                    items(artists, key = { it.key }, contentType = { "artist" }) { group ->
                        MusicArtistListItem(group, onClick = {
                            music.detailRoutes = listOf(MusicDetailRoute.Artist(group.key))
                        })
                    }
                }
            }
        }
        if (!music.loading && (if (album) albums.isEmpty() else artists.isEmpty())) {
            Text(if (album) "Không tìm thấy album" else "Không tìm thấy nghệ sĩ",
                Modifier.align(Alignment.Center).padding(horizontal = 20.dp))
        }
        if (showIndex && album) {
            MusicAlbumAlphabetSideBar(
                sectionIndexMap = index,
                itemCount = albums.size,
                scrollStateKey = albumGrid,
                isAtTarget = { target -> albumGrid.firstVisibleItemIndex == target && albumGrid.firstVisibleItemScrollOffset == 0 },
                canScrollBackward = { albumGrid.canScrollBackward },
                scrollToItem = { albumGrid.scrollToItem(it) },
                scrollBehavior = header.scrollBehavior,
                contentPadding = PaddingValues(top = top, bottom = bottom),
                modifier = Modifier.align(Alignment.TopEnd),
                sections = if (albumConfig.descending) AlbumAlphabetSections.asReversed() else AlbumAlphabetSections,
            )
        } else if (showIndex) {
            Box(Modifier.align(Alignment.CenterEnd).padding(top = top, bottom = bottom)) {
                MusicIndex(index, 0,
                    firstVisibleIndex = { artistList.firstVisibleItemIndex },
                    requestScroll = { artistList.requestScrollToItem(it) })
            }
        }
    }
}

// Reserve the actual 26dp draggable lane plus 8dp breathing room.
internal val MusicIndexLaneWidth = 26.dp
internal val MusicIndexContentEndPadding = MusicIndexLaneWidth + 8.dp

@Composable
internal fun MusicIndex(index: Map<String, Int>, headerCount: Int,
    firstVisibleIndex: () -> Int, requestScroll: (Int) -> Unit,
) {
    if (index.size < 2) return
    val entries = remember(index) { index.entries.toList() }
    val colors = MiuixTheme.colorScheme
    var touched by remember(entries) { mutableIntStateOf(-1) }
    val currentIndex by rememberUpdatedState(firstVisibleIndex)
    val current by remember(entries, headerCount) {
        derivedStateOf {
            entries.indexOfLast { it.value + headerCount <= currentIndex() }.coerceAtLeast(0)
        }
    }
    val selected = (if (touched >= 0) touched else current).coerceIn(entries.indices)
    BoxWithConstraints(Modifier.width(MusicIndexLaneWidth).heightIn(max = (entries.size * 17).dp).fillMaxHeight()) {
        val cell = maxHeight / entries.size
        if (touched in entries.indices) {
            Box(Modifier.offset {
                IntOffset((-58).dp.roundToPx(), (cell * touched + cell / 2 - 23.dp).roundToPx())
            }.requiredSize(46.dp).background(colors.primary, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Text(entries[touched].key, color = colors.onPrimary, style = MiuixTheme.textStyles.title3)
            }
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            entries.forEachIndexed { i, entry ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(entry.key, fontSize = minOf(11f, cell.value * .8f).sp, maxLines = 1,
                        lineHeight = minOf(13f, cell.value).sp,
                        color = if (selected == i) colors.primary else colors.onSurfaceVariantSummary)
                }
            }
        }
        VerticalSlider(
            value = selected.toFloat(),
            onValueChange = { position ->
                val next = position.roundToInt().coerceIn(entries.indices)
                if (next != touched) {
                    touched = next
                    requestScroll(entries[next].value + headerCount)
                }
            },
            onValueChangeFinished = { touched = -1 },
            valueRange = 0f..entries.lastIndex.toFloat(), steps = entries.size - 2,
            reverseDirection = true, width = MusicIndexLaneWidth,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0f }
                .semantics { contentDescription = "Chuyển tới chữ cái"; stateDescription = entries[selected].key },
        )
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

private val losslessExtensions = setOf("aif", "aiff", "ape", "flac", "alac", "wav", "wave")

internal fun musicQuality(filename: String, bitrate: Int, depth: Int = 0, rate: Int = 0, mime: String = ""): String? {
    val lossless = filename.substringAfterLast('.', "").lowercase() in losslessExtensions ||
        mime.lowercase().removePrefix("audio/").removePrefix("x-") in losslessExtensions
    return when {
        !lossless -> if (bitrate >= 320_000) "HQ" else null
        depth >= 32 && rate >= 192_000 -> "RAW"
        depth >= 24 && rate >= 44_100 -> "Hi-Res"
        else -> "SQ"
    }
}

private val qualityCache by lazy { android.util.LruCache<Song, String>(512) }
private val qualityIo by lazy { Dispatchers.IO.limitedParallelism(2) }

@Composable
internal fun musicQualityLabel(song: Song): String? {
    val context = LocalContext.current
    val base = remember(song) { musicQuality(song.filename, song.bitrate, mime = song.mime) }
    val label by key(song) { produceState(qualityCache.get(song) ?: base, song) {
        if (android.os.Build.VERSION.SDK_INT >= 31 && qualityCache.get(song) == null &&
            (base == "SQ" || song.bitrate == 0 || song.filename.endsWith(".m4a", true))) {
            value = withContext(qualityIo) {
                runCatching {
                    val reader = MediaMetadataRetriever()
                    try {
                        reader.setDataSource(context, song.id.toUri())
                        fun number(key: Int) = reader.extractMetadata(key)?.toIntOrNull() ?: 0
                        musicQuality(song.filename, song.bitrate.takeIf { it > 0 }
                            ?: number(MediaMetadataRetriever.METADATA_KEY_BITRATE),
                            number(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE),
                            number(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE),
                            reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: song.mime)
                    } finally { reader.release() }
                }.getOrNull() ?: base
            }
            qualityCache.put(song, value.orEmpty())
        }
    } }
    return label
}

@Composable
internal fun musicQualityColors(label: String): Pair<Color, Color>? {
    val dark = MiuixTheme.colorScheme.surface.luminance() < .5f
    val (ink, fill) = when (label) {
        "RAW" -> if (dark) 0xFFFF858D to 0xFF43191D else 0xFFE24D4D to 0xFFFFD6DA
        "Hi-Res" -> if (dark) 0xFFE8C34A to 0xFF3A3010 else 0xFFB88600 to 0xFFFFE1A8
        "SQ" -> if (dark) 0xFFC294F4 to 0xFF30203F else 0xFF8A5ED3 to 0xFFE3D6FB
        "HQ" -> if (dark) 0xFF79B8FF to 0xFF102A43 else 0xFF3A7DDE to 0xFFD2E4FF
        else -> return null
    }
    return Color(ink) to Color(fill)
}

@Composable
internal fun MusicQualityBadge(song: Song) {
    val label = musicQualityLabel(song) ?: return
    val (ink, fill) = musicQualityColors(label) ?: return
    Text(label, Modifier.background(fill, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp),
        color = ink, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 1)
    Spacer(Modifier.width(5.dp))
}

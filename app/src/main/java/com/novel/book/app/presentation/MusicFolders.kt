package com.novel.book.app.presentation

// Adapted from Melox FolderGroups, InternalStorageHierarchy and FolderDetailScreen
// (Inefy-03/Melox ed483a6, GPL-3.0). Only index media already visible to LocalMusic.
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.net.URI
import java.text.Collator
import java.util.Locale

internal const val StorageRoot = "/storage/emulated/0"
internal fun Song.folderPath(): String {
    if (folder.startsWith('/')) return folder.trimEnd('/').ifEmpty { "/" }
    if (!id.startsWith("content://media/") && volume.isBlank()) {
        val uri = runCatching { URI(id) }.getOrNull()
        if (uri?.scheme == "file" && !uri.path.isNullOrBlank()) return uri.path.substringBeforeLast('/')
        val doc = uri?.path?.substringAfterLast("/document/", "").orEmpty()
        if (uri?.host == "com.android.externalstorage.documents" && ':' in doc) {
            val disk = doc.substringBefore(':')
            val root = if (disk.equals("primary", true)) StorageRoot else "/storage/$disk"
            return (root + "/" + doc.substringAfter(':').substringBeforeLast('/', "")).trimEnd('/')
        }
        return "Tệp đã thêm/" + (uri?.authority ?: "Khác") + "/" + folder
    }
    val root = when (volume) {
        "", "external", "external_primary" -> StorageRoot
        else -> "/storage/" + volume.uppercase(Locale.ROOT)
    }
    return if (folder == "Bộ nhớ" || folder.isBlank()) root else root + "/" + folder.trim('/')
}

internal fun folderName(path: String) = if (path == StorageRoot) "Bộ nhớ trong" else path.substringAfterLast('/')
internal fun folderTrail(path: String): List<String> {
    if (!path.startsWith("$StorageRoot/")) return listOf(path)
    return path.removePrefix("$StorageRoot/").split('/').runningFold(StorageRoot) { parent, segment -> "$parent/$segment" }
}

internal class MusicDirectory {
    val tracks = mutableListOf<Song>()
    val children = linkedSetOf<String>()
    var count = 0
}

internal fun musicDirectories(songs: List<Song>): Map<String, MusicDirectory> {
    val nodes = linkedMapOf(StorageRoot to MusicDirectory())
    songs.groupBy { it.folderPath() }.forEach { (path, tracks) ->
        var parent: MusicDirectory? = null
        for (key in folderTrail(path)) {
            parent?.children?.add(key)
            val node = nodes.getOrPut(key) { MusicDirectory() }
            node.count += tracks.size
            parent = node
        }
        nodes.getValue(path).tracks.addAll(tracks)
    }
    return nodes
}

internal fun sortedFolders(paths: Collection<String>, byCount: Boolean, descending: Boolean, count: (String) -> Int): List<String> {
    val locale = Collator.getInstance(Locale.forLanguageTag("vi"))
    val order = Comparator<String> { a, b ->
        val result = if (byCount) count(a).compareTo(count(b)) else 0
        if (result != 0) result else locale.compare(folderName(a), folderName(b)).takeIf { it != 0 } ?: a.compareTo(b)
    }
    return paths.sortedWith(if (descending) order.reversed() else order)
}

@Composable
internal fun MusicFolderRow(path: String, count: Int, disambiguate: Boolean = false, open: () -> Unit) {
    ReaderBasicComponent(
        modifier = Modifier.padding(end = 20.dp), title = folderName(path),
        summary = "$count bài hát" + if (disambiguate) " · $path" else "",
        startAction = { Icon(ReaderIcons.FolderFill, null, Modifier.padding(end = 8.dp).size(32.dp),
            tint = MiuixTheme.colorScheme.primary) },
        onClick = open,
    )
}

@Composable
internal fun MusicFolderPage(music: LocalMusic, path: String, close: () -> Unit, open: (MusicDetailRoute) -> Unit) {
    val nodes = music.directories
    val directory = nodes[path]
    val trail = remember(path) { folderTrail(path) }
    val list = rememberLazyListState()
    val bar = MiuixScrollBehavior()
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    fun cancel() { query = ""; searching = false }
    BackHandler(searching && !music.expanded) { cancel() }
    val folders = remember(nodes, directory, query, music.groupSort, music.descending) {
        sortedFolders(directory?.children.orEmpty().filter { folderName(it).contains(query, true) },
            music.groupSort == MusicSort.COUNT, music.descending) { nodes.getValue(it).count }
    }
    val tracks = remember(directory, query, music.songSort, music.descending) {
        sortMusic(directory?.tracks.orEmpty().filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.filename.contains(query, true)
        }, music.songSort, music.descending)
    }
    val index = remember(folders, tracks, music.songSort, music.groupSort) {
        linkedMapOf<String, Int>().apply {
            if (folders.isNotEmpty() && music.groupSort == MusicSort.TITLE)
                folders.forEachIndexed { i, key -> putIfAbsent(musicInitial(folderName(key)), i) }
            else if (folders.isEmpty() && music.songSort == MusicSort.TITLE)
                tracks.forEachIndexed { i, song -> putIfAbsent(musicInitial(song.title), i) }
        }
    }
    LaunchedEffect(query, music.groupSort, music.songSort, music.descending) {
        if (list.firstVisibleItemIndex >= folders.size + tracks.size && list.firstVisibleItemIndex > 0) list.scrollToItem(0)
    }
    ReaderPageBackdrop(trackPagerMotion = false) { capture ->
        Scaffold(modifier = Modifier.fillMaxSize(), containerColor = wallpaperSurfaceColor(MiuixTheme.colorScheme.surface),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(title = folderName(path), expandable = false, scrollBehavior = bar,
                    navigationIcon = { ReaderGlassHeaderButton(onClick = { if (searching) cancel() else close() }) {
                        Icon(ReaderIcons.Back, "Quay lại")
                    } },
                    actions = {
                        ReaderGlassHeaderButton(onClick = { if (searching) cancel() else searching = true }) {
                            Icon(ReaderIcons.Search, "Tìm kiếm")
                        }
                        if (tracks.isNotEmpty()) ReaderGlassHeaderButton(onClick = {
                            val queue = tracks.shuffled()
                            music.play(queue.first(), queue, open = false)
                        }) { ShuffleIcon("Phát ngẫu nhiên") }
                        MusicSortMenu(music, folderTracks = folders.isEmpty(), detail = true)
                    },
                    bottomContent = {
                        Column(Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter)) {
                            if (trail.first() == StorageRoot) BreadcrumbBar(
                                items = trail.map { BreadcrumbItem(path = if (it == StorageRoot) it else folderName(it), text = folderName(it)) },
                                onItemClick = { i -> if (i in trail.indices && i != trail.lastIndex) open(MusicDetailRoute.Folder(trail[i])) },
                            )
                            if (searching) ReaderSearchField(query, { query = it.take(160) }, "Tìm trong thư mục",
                                Modifier.fillMaxWidth().padding(vertical = 6.dp), onCancel = ::cancel)
                        }
                    })
            }) { padding ->
            val bottom = maxOf(padding.calculateBottomPadding(), LocalBottomBarInset.current, WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding())
            val insets = PaddingValues(top = padding.calculateTopPadding(), bottom = bottom + 12.dp)
            Box(Modifier.fillMaxSize().then(capture).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                LazyColumn(Modifier.fillMaxSize().nestedScroll(bar.nestedScrollConnection), state = list, contentPadding = insets) {
                    items(folders, key = { "dir:$it" }) { key ->
                        MusicFolderRow(key, nodes.getValue(key).count) { open(MusicDetailRoute.Folder(key)) }
                    }
                    items(tracks, key = { it.id }) { song -> MusicDetailTrackRow(music, song, tracks, true) }
                    if (folders.isEmpty() && tracks.isEmpty()) item { Text("Không tìm thấy bài hát", Modifier.padding(20.dp)) }
                }
                if (index.isNotEmpty() && query.isBlank()) MusicListAlphabetSideBar(
                    index, folders.size + tracks.size, list, bar, insets, Modifier.align(Alignment.TopEnd), music.descending)
            }
        }
    }
}

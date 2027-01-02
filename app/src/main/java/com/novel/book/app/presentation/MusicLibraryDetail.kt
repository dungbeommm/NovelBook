package com.novel.book.app.presentation

// Adapted from Melox LibraryDetailScreens.kt (Inefy-03/Melox d19d5a1, GPL-3.0).
// Retain NovelBook's single LocalMusic session, native Miuix chrome and glass.
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novel.book.app.presentation.components.*
import com.novel.book.app.presentation.motion.rememberHaptics
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal sealed interface MusicDetailRoute {
    val key: String
    data class Folder(override val key: String) : MusicDetailRoute
    data class Album(override val key: String) : MusicDetailRoute
    data class Artist(override val key: String) : MusicDetailRoute
}

private data class MusicAlbumDiscSection(val discNumber: Int?, val tracks: List<Song>)

// Same disc/track ordering as Melox (unidentified metadata precedes numbered tracks).
private fun musicAlbumDiscSections(tracks: List<Song>): List<MusicAlbumDiscSection> {
    val collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("vi"))
    val trackComparator = compareBy<Song> { it.trackNumber?.takeIf { value -> value > 0 } != null }
        .thenBy { it.trackNumber?.takeIf { value -> value > 0 } ?: 0 }
        .then(Comparator { a, b -> collator.compare(a.title, b.title) })
        .thenBy(Song::id)
    return tracks.groupBy { it.discNumber?.takeIf { value -> value > 0 } }
        .map { (disc, songs) -> MusicAlbumDiscSection(disc, songs.sortedWith(trackComparator)) }
        .sortedWith(compareBy<MusicAlbumDiscSection> { it.discNumber != null }.thenBy { it.discNumber ?: 0 })
}

@Composable
internal fun MusicLibraryDetailPage(
    music: LocalMusic,
    route: MusicDetailRoute,
    onBack: () -> Unit,
    smoothAnimations: Boolean,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val all = remember(music.songs, music.hiddenIds) { music.songs.filterNot { it.id in music.hiddenIds } }
    val albums = remember(all) { groupMusicAlbums(all) }
    val artists = remember(all) { groupMusicArtists(all) }
    val album = remember(route, albums) {
        (route as? MusicDetailRoute.Album)?.let { target -> albums.firstOrNull { it.key == target.key } }
    }
    val artist = remember(route, artists) {
        (route as? MusicDetailRoute.Artist)?.let { target -> artists.firstOrNull { it.key == target.key } }
    }
    val discSections = remember(album) { musicAlbumDiscSections(album?.tracks.orEmpty()) }
    val orderedTracks = remember(discSections, artist) {
        artist?.let { sortMusic(it.tracks, MusicSort.TITLE, descending = false) }
            ?: discSections.flatMap { it.tracks }
    }
    val participatingArtists = remember(album, artists) {
        val participatingKeys = groupMusicArtists(album?.tracks.orEmpty())
            .map { it.key }.filter { it.isNotBlank() }
        val byKey = artists.associateBy { it.key }
        participatingKeys.mapNotNull(byKey::get)
    }
    val albumConfig = music.albumSortConfig
    val artistAlbums = remember(artist, albums, albumConfig) {
        val albumKeys = artist?.tracks.orEmpty().mapTo(HashSet()) { musicAlbumGroupKey(it.album, it.albumArtist) }
        sortMusicAlbums(albums.filter { it.key in albumKeys }, albumConfig)
    }
    // Artist songs are alphabetically ordered; preserve disc/track order
    // inside an album. Reuse the shared music index.
    val artistTrackIndex = remember(artist, orderedTracks) {
        linkedMapOf<String, Int>().apply {
            if (artist != null) orderedTracks.forEachIndexed { i, song ->
                putIfAbsent(musicInitial(song.title), i)
            }
        }
    }
    val artistAlbumIndex = remember(artistAlbums, albumConfig.field) {
        linkedMapOf<String, Int>().apply {
            if (albumConfig.field == MusicAlbumSortField.ALBUM || albumConfig.field == MusicAlbumSortField.ALBUM_ARTIST) {
                artistAlbums.forEachIndexed { i, group ->
                    putIfAbsent(musicInitial(if (albumConfig.field == MusicAlbumSortField.ALBUM_ARTIST) group.albumArtist else group.name), i)
                }
            }
        }
    }
    val title = album?.name ?: artist?.name ?: when (route) {
        is MusicDetailRoute.Folder -> folderName(route.key)
        is MusicDetailRoute.Album -> "Album"
        is MusicDetailRoute.Artist -> "Nghệ sĩ"
    }
    val tabs = if (route is MusicDetailRoute.Album) listOf("Bài hát", "Nghệ sĩ tham gia")
        else listOf("Bài hát", "Album")
    val pager = key(route) { rememberPagerState { tabs.size } }
    val selection = rememberReaderTabSelection(pager, smoothAnimations)
    val trackList = rememberLazyListState()
    val artistList = rememberLazyListState()
    val albumGrid = rememberLazyGridState()
    // Matching Melox's visible-list driven TopBarScrollContent, use lazy state
    // rather than a scroll delta. An alphabet scrollToItem does not dispatch
    // nested scroll deltas, so its content overlap must come from the list.
    val contentScrolled by remember(trackList, artistList, albumGrid, route, pager) {
        derivedStateOf {
            when {
                pager.currentPage == 0 -> trackList.canScrollBackward
                route is MusicDetailRoute.Artist -> albumGrid.canScrollBackward
                else -> artistList.canScrollBackward
            }
        }
    }
    val colors = MiuixTheme.colorScheme
    val scrollBehavior = MiuixScrollBehavior()
    val indexTopBarHeight = remember(route, LocalDensity.current, LocalWindowInfo.current.containerSize) { mutableIntStateOf(0) }
    val haptics = rememberHaptics()
    val bottomInset = LocalBottomBarInset.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val exists = album != null || artist != null

    ReaderPageBackdrop(trackPagerMotion = false) { backdropModifier ->
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = wallpaperSurfaceColor(colors.surface),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ReaderTopAppBar(
                    title = title,
                    expandable = false,
                    scrollBehavior = scrollBehavior,
                    contentScrolled = contentScrolled,
                    navigationIcon = {
                        ReaderGlassHeaderButton(onClick = { haptics.back(); onBack() }) {
                            Icon(ReaderIcons.Back, "Quay lại", tint = colors.onSurface)
                        }
                    },
                    // Melox LibraryDetailScreens: expandedContent is the actual
                    // collapsible hero. The small title fades/slides into its center;
                    // only tabs belong in the fixed bottomContent.
                    expandedContent = if (exists) {
                        {
                            if (album != null) MusicAlbumDetailHeader(album)
                            if (artist != null) MusicArtistDetailHeader(artist)
                        }
                    } else null,
                    bottomContent = {
                        if (exists) MusicAlphabetIndexHeader(
                            scrollBehavior, indexTopBarHeight, compactExpandedContent = true,
                        ) {
                            ReaderFilterTabs(
                                tabs, selection.selectedIndex, selection.onSelect,
                                Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter, vertical = 6.dp),
                            )
                        }
                    },
                )
            },
        ) { pagePadding ->
            HorizontalPager(
                state = pager,
                userScrollEnabled = exists,
                modifier = Modifier.fillMaxSize().then(backdropModifier)
                    .consumeWindowInsets(pagePadding)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .clipToBounds(),
            ) { tab ->
                BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
                    val index = if (artist != null) {
                        if (tab == 0) artistTrackIndex else artistAlbumIndex
                    } else emptyMap()
                    val showIndex = index.isNotEmpty()
                    // Use the expanded hero+tabs height for the stationary index;
                    // the list continues to receive the live collapsing padding.
                    val indexPadding = rememberMusicAlphabetIndexPadding(
                        pagePadding, indexTopBarHeight, maxOf(pagePadding.calculateBottomPadding(), bottomInset, navInset),
                    )
                    val visiblePadding = PaddingValues(
                        top = pagePadding.calculateTopPadding() + 6.dp,
                        bottom = maxOf(pagePadding.calculateBottomPadding(), bottomInset, navInset) + 12.dp,
                        end = if (showIndex && tab == 0) 4.dp else 0.dp,
                    )
                    if (!exists) {
                        MusicDetailEmptyState("Không còn nội dung này", visiblePadding)
                    } else if (tab == 0) {
                        LazyColumn(
                            state = trackList,
                            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = visiblePadding,
                        ) {
                            if (album != null) {
                                discSections.forEach { section ->
                                    section.discNumber?.let { disc ->
                                        item(key = "disc:$disc", contentType = "disc") {
                                            val duration = remember(section) { section.tracks.sumOf { it.duration.coerceAtLeast(0L) } }
                                            Row(
                                                Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("Đĩa $disc", style = MiuixTheme.textStyles.subtitle)
                                                Spacer(Modifier.weight(1f))
                                                Text(
                                                    "${section.tracks.size} bài hát · ${musicTime(duration)}",
                                                    color = colors.onSurfaceVariantSummary,
                                                    style = MiuixTheme.textStyles.footnote1,
                                                )
                                            }
                                        }
                                    }
                                    items(section.tracks, key = Song::id, contentType = { "song" }) { song ->
                                        MusicDetailTrackRow(music, song, orderedTracks, showAlbum = false)
                                    }
                                }
                            } else {
                                items(orderedTracks, key = Song::id, contentType = { "song" }) { song ->
                                    MusicDetailTrackRow(music, song, orderedTracks, showAlbum = true)
                                }
                            }
                        }
                    } else if (artist != null) {
                        if (artistAlbums.isEmpty()) MusicDetailEmptyState("Không có album", visiblePadding)
                        else LazyVerticalGrid(
                            state = albumGrid,
                            columns = GridCells.Fixed(musicAlbumGridColumns(albumConfig.gridStyle, maxWidth, useReaderWideLayout())),
                            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                start = ReaderPageGutter,
                                end = ReaderPageGutter,
                                top = visiblePadding.calculateTopPadding(),
                                bottom = visiblePadding.calculateBottomPadding(),
                            ),
                            horizontalArrangement = Arrangement.spacedBy(MusicAlbumGridSpacing),
                            verticalArrangement = Arrangement.spacedBy(MusicAlbumGridSpacing),
                        ) {
                            items(artistAlbums, key = MusicAlbumGroup::key, contentType = { "album" }) { item ->
                                MusicAlbumGridItem(item, albumConfig.gridStyle, { onOpenAlbum(item.key) })
                            }
                        }
                    } else {
                        if (participatingArtists.isEmpty()) MusicDetailEmptyState("Không rõ nghệ sĩ tham gia", visiblePadding)
                        else LazyColumn(
                            state = artistList,
                            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = visiblePadding,
                        ) {
                            items(participatingArtists, key = MusicArtistGroup::key, contentType = { "artist" }) { item ->
                                MusicArtistListItem(item, { onOpenArtist(item.key) })
                            }
                        }
                    }
                    if (showIndex && tab == 1) {
                        MusicAlphabetSideBar(
                            sectionIndexMap = index,
                            itemCount = artistAlbums.size,
                            scrollStateKey = albumGrid,
                            isAtTarget = { target -> albumGrid.firstVisibleItemIndex == target && albumGrid.firstVisibleItemScrollOffset == 0 },
                            canScrollBackward = { albumGrid.canScrollBackward },
                            scrollToItem = { albumGrid.scrollToItem(it) },
                            scrollBehavior = scrollBehavior,
                            contentPadding = indexPadding,
                            modifier = Modifier.align(Alignment.TopEnd),
                            sections = musicAlphabetSections(albumConfig.descending),
                        )
                    } else if (showIndex) {
                        MusicListAlphabetSideBar(
                            index = index,
                            itemCount = orderedTracks.size,
                            listState = trackList,
                            scrollBehavior = scrollBehavior,
                            contentPadding = indexPadding,
                            modifier = Modifier.align(Alignment.TopEnd),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicDetailArtwork(song: Song?, modifier: Modifier) {
    val colors = MiuixTheme.colorScheme
    val corner = 14.dp
    if (song != null) AlbumArt(song, modifier, corner)
    else Box(
        modifier.clip(RoundedCornerShape(corner)).background(colors.primary.copy(alpha = .12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(ReaderIcons.Audio, null, Modifier.fillMaxSize(.42f), tint = colors.primary)
    }
}

@Composable
private fun MusicAlbumDetailHeader(album: MusicAlbumGroup) {
    val total = remember(album.tracks) { album.tracks.sumOf { it.duration.coerceAtLeast(0L) } }
    val cover = remember(album.tracks) { album.tracks.firstOrNull { it.artwork.isNotBlank() } ?: album.coverTrack }
    val count = if (album.year != null) "${album.tracks.size} bài hát · ${album.year}" else "${album.tracks.size} bài hát"
    Row(
        Modifier.fillMaxWidth().padding(start = ReaderPageGutter, top = 12.dp, end = ReaderPageGutter, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicDetailArtwork(cover, Modifier.size(96.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(album.name, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(album.albumArtist, style = MiuixTheme.textStyles.body1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            MusicDetailMetadata(count)
            MusicDetailMetadata(musicTime(total))
        }
    }
}

@Composable
private fun MusicArtistDetailHeader(artist: MusicArtistGroup) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ReaderPageGutter, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicArtistArtwork(artist, 72.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(artist.name, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            MusicDetailMetadata("${artist.tracks.size} bài hát")
            MusicDetailMetadata("${artist.albumCount} album")
        }
    }
}

@Composable
private fun MusicDetailMetadata(text: String) {
    Text(text, style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
        color = MiuixTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun MusicDetailTrackRow(music: LocalMusic, song: Song, queue: List<Song>, showAlbum: Boolean) {
    val colors = MiuixTheme.colorScheme
    val active = music.current?.id == song.id
    val highlight = if (active) Modifier.readerCardMaterial(colors.surfaceContainerHigh, MusicMaterialCardCorner) else Modifier
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 2.dp, bottom = 2.dp)
            .then(highlight).semantics { selected = active }
            .readerPressClick(onClick = { music.play(song, queue, open = false) })
            .padding(start = 8.dp, end = 3.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val trackNumber = song.trackNumber?.takeIf { !showAlbum && it > 0 }
        if (trackNumber != null) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (music.optionEnabled("covers", true)) {
                    MusicSongRowCover(music, song, active, faded = true)
                }
                Text(trackNumber.toString(), style = MiuixTheme.textStyles.headline1,
                    fontWeight = FontWeight.Medium, color = colors.onSurface, maxLines = 1)
            }
        } else if (music.optionEnabled("covers", true)) {
            MusicSongRowCover(music, song, active)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(song.title, color = if (active) colors.primary else colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                MusicQualityBadge(song)
                Text(if (showAlbum) song.album else song.artist, style = MiuixTheme.textStyles.footnote2,
                    color = colors.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (song.duration > 0) Text(musicTime(song.duration), style = MiuixTheme.textStyles.footnote2,
            color = colors.onSurfaceVariantSummary)
        ReaderIconButton(onClick = { music.actionSong = song }, backgroundColor = Color.Transparent) {
            Icon(ReaderIcons.More, "Tùy chọn")
        }
    }
}

@Composable
private fun MusicDetailEmptyState(message: String, padding: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        Text(message, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

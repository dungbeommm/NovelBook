// Grouping and independent sort configuration adapted from Melox LibraryGroups.kt
// (Inefy-03/Melox d19d5a1, GPL-3.0), using NovelBook's Vietnamese collation.
package com.novel.book.app.presentation

import java.text.Collator
import java.util.Locale

internal data class MusicAlbumGroup(
    val key: String,
    val name: String,
    val albumArtist: String,
    val year: Int?,
    val tracks: List<Song>,
) {
    val coverTrack get() = tracks.firstOrNull()
}

internal data class MusicArtistGroup(
    val key: String,
    val name: String,
    val tracks: List<Song>,
    val albumCount: Int,
) {
    val coverTrack get() = tracks.firstOrNull()
}

internal enum class MusicAlbumSortField { ALBUM, ALBUM_ARTIST, SONG_COUNT, YEAR }
internal enum class MusicArtistSortField { NAME, SONG_COUNT, ALBUM_COUNT }
internal enum class MusicAlbumGridStyle(val columns: Int) { THREE(3), TWO_SMALL(2) }

internal data class MusicAlbumSortConfig(
    val field: MusicAlbumSortField = MusicAlbumSortField.ALBUM,
    val descending: Boolean = false,
    val gridStyle: MusicAlbumGridStyle = MusicAlbumGridStyle.THREE,
)

internal data class MusicArtistSortConfig(
    val field: MusicArtistSortField = MusicArtistSortField.NAME,
    val descending: Boolean = false,
)

private const val UnknownAlbum = "Không rõ album"
internal const val UnknownArtist = "Chưa rõ nghệ sĩ"
private val ArtistNameSeparatorRegex = Regex("""[，,、/&]+""")
private val WhitespaceRegex = Regex("""\s+""")

internal fun musicMetadataName(value: String?): String? =
    value?.trim()?.replace(WhitespaceRegex, " ")
        ?.takeUnless { it.isEmpty() || it.equals("<unknown>", ignoreCase = true) }

internal fun musicMetadataYear(value: String?): Int? =
    value?.trim()?.take(4)?.toIntOrNull()?.takeIf { it in 1..9999 }

internal fun musicMetadataNumber(value: String?): Int? =
    value?.substringBefore('/')?.trim()?.toIntOrNull()?.takeIf { it > 0 }

private fun String?.normalizedGroupValue(): String = musicMetadataName(this)
    ?.lowercase(Locale.ROOT).orEmpty()

private fun albumName(value: String?): String? =
    musicMetadataName(value)?.takeUnless { it.equals(UnknownAlbum, ignoreCase = true) }

private fun artistName(value: String?): String? =
    musicMetadataName(value)?.takeUnless { it.equals(UnknownArtist, ignoreCase = true) }

internal fun musicAlbumGroupKey(album: String?, albumArtist: String?): String =
    "${albumName(album).normalizedGroupValue()}\u0000${artistName(albumArtist).normalizedGroupValue()}"

internal fun splitMusicArtistNames(artist: String?): List<String> = artistName(artist)
    ?.split(ArtistNameSeparatorRegex)
    ?.mapNotNull(::artistName)
    ?.distinctBy { it.normalizedGroupValue() }
    .orEmpty()

internal fun groupMusicAlbums(tracks: List<Song>): List<MusicAlbumGroup> =
    tracks.groupBy { musicAlbumGroupKey(it.album, it.albumArtist) }
        .map { (key, albumTracks) ->
            MusicAlbumGroup(
                key = key,
                name = albumTracks.firstNotNullOfOrNull { albumName(it.album) } ?: UnknownAlbum,
                albumArtist = albumTracks.firstNotNullOfOrNull { artistName(it.albumArtist) } ?: UnknownArtist,
                year = albumTracks.firstNotNullOfOrNull { it.year?.takeIf { year -> year > 0 } },
                tracks = albumTracks,
            )
        }

internal fun groupMusicArtists(tracks: List<Song>): List<MusicArtistGroup> {
    val groups = LinkedHashMap<String, Pair<String, MutableList<Song>>>()
    for (track in tracks) {
        val names = splitMusicArtistNames(track.artist).ifEmpty { listOf(UnknownArtist) }
        for (name in names) {
            groups.getOrPut(artistName(name).normalizedGroupValue()) { name to mutableListOf() }
                .second.add(track)
        }
    }
    return groups.map { (key, group) ->
        val artistTracks = group.second.distinctBy(Song::id)
        MusicArtistGroup(
            key = key, name = group.first, tracks = artistTracks,
            albumCount = artistTracks.mapTo(HashSet()) { musicAlbumGroupKey(it.album, it.albumArtist) }.size,
        )
    }
}

// Group keys break ties consistently, independent of the original library order.
// Keep collation local to each sort invocation (Collator is mutable).
private fun <T> groupNameComparator(name: (T) -> String, key: (T) -> String): Comparator<T> {
    val collator = Collator.getInstance(Locale.forLanguageTag("vi")).apply { strength = Collator.PRIMARY }
    return Comparator<T> { first, second ->
        val left = name(first)
        val right = name(second)
        val category = { value: String ->
            when {
                value.isBlank() || value == UnknownAlbum || value == UnknownArtist -> 2
                value.first().isDigit() -> 0
                else -> 1
            }
        }
        category(left).compareTo(category(right)).takeIf { it != 0 }
            ?: collator.compare(left, right).takeIf { it != 0 }
            ?: key(first).compareTo(key(second))
    }
}

internal fun sortMusicAlbums(albums: List<MusicAlbumGroup>, config: MusicAlbumSortConfig): List<MusicAlbumGroup> {
    val albumNameComparator = groupNameComparator(MusicAlbumGroup::name, MusicAlbumGroup::key)
    val comparator = when (config.field) {
        MusicAlbumSortField.ALBUM -> albumNameComparator
        MusicAlbumSortField.ALBUM_ARTIST ->
            groupNameComparator(MusicAlbumGroup::albumArtist) { "" }.then(albumNameComparator)
        MusicAlbumSortField.SONG_COUNT -> compareBy<MusicAlbumGroup> { it.tracks.size }.then(albumNameComparator)
        MusicAlbumSortField.YEAR -> compareBy<MusicAlbumGroup> { it.year ?: 0 }.then(albumNameComparator)
    }
    return albums.sortedWith(if (config.descending) comparator.reversed() else comparator)
}

internal fun sortMusicArtists(artists: List<MusicArtistGroup>, config: MusicArtistSortConfig): List<MusicArtistGroup> {
    val nameComparator = groupNameComparator(MusicArtistGroup::name, MusicArtistGroup::key)
    val comparator = when (config.field) {
        MusicArtistSortField.NAME -> nameComparator
        MusicArtistSortField.SONG_COUNT -> compareBy<MusicArtistGroup> { it.tracks.size }.then(nameComparator)
        MusicArtistSortField.ALBUM_COUNT -> compareBy<MusicArtistGroup> { it.albumCount }.then(nameComparator)
    }
    return artists.sortedWith(if (config.descending) comparator.reversed() else comparator)
}

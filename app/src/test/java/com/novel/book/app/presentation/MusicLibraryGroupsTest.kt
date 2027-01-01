package com.novel.book.app.presentation

import org.junit.Assert.*
import org.junit.Test

class MusicLibraryGroupsTest {
    private fun song(
        id: String,
        artist: String = "A",
        album: String = "Album",
        albumArtist: String? = null,
        year: Int? = null,
    ) = Song(id, id, artist, album, "", "", 1000L, albumArtist = albumArtist, year = year)

    @Test fun albumIdentityIncludesNormalizedAlbumArtist() {
        val first = song("1", artist = "Solo", albumArtist = "Band A")
        val duplicateAlbum = song("2", artist = "Guest", album = " ALBUM ", albumArtist = "band  a", year = 2000)
        val other = song("3", albumArtist = "Band B", year = 2002)
        val albums = groupMusicAlbums(listOf(first, duplicateAlbum, other))
        assertEquals(2, albums.size)
        val a = albums.first { it.key == musicAlbumGroupKey("album", "band a") }
        assertEquals(listOf(first, duplicateAlbum), a.tracks)
        assertEquals(2000, a.year)
        assertEquals("Band A", a.albumArtist)
        assertEquals(first, a.coverTrack)
    }

    @Test fun collaborationsAppearOnceForEachArtistAndCountDistinctAlbums() {
        val a = song("1", " A & B / a，C、D, B ", albumArtist = "Composer")
        val b = song("2", "B", albumArtist = "Composer")
        val c = song("3", "B", albumArtist = "Other")
        val groups = groupMusicArtists(listOf(a, a, b, c))
        assertEquals(listOf("A", "B", "C", "D"), groups.map { it.name })
        val groupB = groups.first { it.name == "B" }
        assertEquals(listOf(a, b, c), groupB.tracks)
        assertEquals(2, groupB.albumCount)
    }

    @Test fun missingMetadataGroupsTogetherWithoutInventingAlbumArtist() {
        val a = song("1", "Chưa rõ nghệ sĩ", "Không rõ album")
        val b = song("2", "<unknown>", "", "<unknown>")
        val albums = groupMusicAlbums(listOf(a, b))
        assertEquals(1, albums.size)
        assertEquals("Không rõ album", albums.single().name)
        assertEquals("Chưa rõ nghệ sĩ", albums.single().albumArtist)
        assertNull(albums.single().year)
        assertEquals(1, groupMusicArtists(listOf(a, b)).size)
    }

    @Test fun independentSortConfigurationsFollowFieldAndDirection() {
        val tracks = listOf(
            song("1", "A", "Beta", "Y", 2020),
            song("2", "A", "Beta", "Y", 2020),
            song("3", "Z", "Alpha", "Z", 1999),
            song("4", "Z", "Gamma", "X", 2022),
        )
        val albums = groupMusicAlbums(tracks)
        val artists = groupMusicArtists(tracks)
        fun sortedAlbums(field: MusicAlbumSortField, descending: Boolean = false) =
            sortMusicAlbums(albums, MusicAlbumSortConfig(field, descending)).map { it.name }
        assertEquals(listOf("Alpha", "Beta", "Gamma"), sortedAlbums(MusicAlbumSortField.ALBUM))
        assertEquals(listOf("Gamma", "Beta", "Alpha"), sortedAlbums(MusicAlbumSortField.ALBUM_ARTIST))
        assertEquals(listOf("Beta", "Gamma", "Alpha"), sortedAlbums(MusicAlbumSortField.SONG_COUNT, true))
        assertEquals(listOf("Alpha", "Beta", "Gamma"), sortedAlbums(MusicAlbumSortField.YEAR))
        assertEquals(listOf("A", "Z"), sortMusicArtists(artists, MusicArtistSortConfig()).map { it.name })
        assertEquals(listOf("Z", "A"), sortMusicArtists(artists, MusicArtistSortConfig(MusicArtistSortField.ALBUM_COUNT, true)).map { it.name })
        assertEquals(3, MusicAlbumGridStyle.THREE.columns)
        assertEquals(2, MusicAlbumGridStyle.TWO_SMALL.columns)
    }

    @Test fun metadataParsersIgnoreUnknownTagsAndSupportImportedTrackFormats() {
        assertNull(musicMetadataName(" <unknown> "))
        assertEquals("Band A", musicMetadataName(" Band   A "))
        assertEquals(2024, musicMetadataYear("2024-06-01"))
        assertNull(musicMetadataYear("0"))
        assertEquals(3, musicMetadataNumber("03/20"))
        assertNull(musicMetadataNumber("0/20"))
    }
}

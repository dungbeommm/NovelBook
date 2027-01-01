package com.novel.book.app.presentation

import org.junit.Assert.*
import org.junit.Test

class MusicFolderTest {
    private fun song(path: String, volume: String = "external_primary", id: String = "content://media/external/audio/media/1") =
        Song(id, "Song", "Artist", "Album", path, "", 1000L, volume = volume)

    @Test fun distinctDirectoriesAndVolumes() {
        val songs = listOf(song("A/Live"), song("B/Live"), song("A/Live", "af13-9cd2"), song("A"))
        val tree = musicDirectories(songs)
        assertEquals(3, tree.getValue(StorageRoot).count)
        assertEquals(2, tree.getValue("$StorageRoot/A").count)
        assertEquals(listOf(songs.last()), tree.getValue("$StorageRoot/A").tracks)
        assertEquals(listOf(songs[2]), tree.getValue("/storage/AF13-9CD2/A/Live").tracks)
        assertEquals(listOf(songs[1]), tree.getValue("$StorageRoot/B/Live").tracks)
        assertEquals(listOf(StorageRoot, "$StorageRoot/B", "$StorageRoot/B/Live"), folderTrail(songs[1].folderPath()))
    }

    @Test fun documentPathsAndRoot() {
        val saf = song("Tệp đã thêm", "", "content://com.android.externalstorage.documents/document/primary%3AMusic%2FMix%2Fa.mp3")
        assertEquals("$StorageRoot/Music/Mix", saf.folderPath())
        assertEquals(StorageRoot, song("Bộ nhớ").folderPath())
        assertTrue(musicDirectories(emptyList()).getValue(StorageRoot).children.isEmpty())
    }

    @Test fun sortByLeafAndCount() {
        val paths = listOf("B/Alpha", "A/Zulu")
        fun sort(count: Boolean, reverse: Boolean) = sortedFolders(paths, count, reverse) { if (it == paths[0]) 5 else 2 }
        assertEquals(paths, sort(false, false))
        assertEquals(paths.reversed(), sort(false, true))
        assertEquals(paths.reversed(), sort(true, false))
        assertEquals(paths, sort(true, true))
    }
}

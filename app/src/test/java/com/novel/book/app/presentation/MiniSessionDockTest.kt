package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class MiniSessionDockTest {
    private val song = MiniSession(MiniKind.MUSIC, "song")
    private val text = MiniSession.reading("book", comic = false, text = true)
    private val comic = MiniSession.reading("comic", comic = true, text = false)

    @Test fun readingInEitherOrderSurvivesTrackChangesAndClosingMusic() {
        for (reader in listOf(text, comic)) {
            assertEquals(MusicDock.HIDDEN, reader.musicDock(reader, false))
            for (owner in listOf(song.ownerAfter(reader), reader.ownerAfter(song))) {
                assertEquals(MusicDock.COVER, owner.musicDock(reader, true))
                val next = owner.ownerAfter(song.copy(id = "next"))
                assertEquals(reader, next)
                assertEquals(MusicDock.COVER, next.musicDock(reader, true))
                assertEquals(MusicDock.HIDDEN, next.musicDock(reader, false))
            }
        }
    }

    @Test fun hiddenReaderOrPassiveHistoryDoesNotShareMusic() {
        assertEquals(MusicDock.FULL, text.musicDock(null, true))
        assertEquals(MusicDock.FULL, text.musicDock(comic, true))
        assertEquals(MusicDock.FULL, song.musicDock(text, true))
        assertEquals(MusicDock.HIDDEN, song.musicDock(null, false))
    }

    @Test fun filmAndTtsKeepExclusiveOwnership() {
        for (other in listOf(MiniSession(MiniKind.AUDIO, "book"), MiniSession(MiniKind.FILM, "film"))) {
            assertEquals(other, text.ownerAfter(other))
            assertEquals(MusicDock.HIDDEN, other.musicDock(text, true))
            assertEquals(song, other.ownerAfter(song))
        }
    }
}

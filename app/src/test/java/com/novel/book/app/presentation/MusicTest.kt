package com.novel.book.app.presentation

import androidx.media3.common.Player
import com.novel.book.app.model.Tab
import org.junit.Assert.*
import org.junit.Test

class MusicTest {
    @Test fun movingDockItemsInsertsAtDropPositionAndKeepsLockedVideo() {
        val order = listOf(Tab.HOME, Tab.LIBRARY, Tab.MUSIC, Tab.VIDEO, Tab.SETTINGS)
        val moved = reorderDock(order, Tab.SETTINGS, Tab.LIBRARY)
        assertEquals(listOf(Tab.HOME, Tab.SETTINGS, Tab.LIBRARY, Tab.MUSIC, Tab.VIDEO), moved)
        assertEquals(order, reorderDock(moved, Tab.SETTINGS, Tab.VIDEO))
        assertEquals(listOf(Tab.HOME, Tab.SETTINGS, Tab.MUSIC),
            orderedRoots(moved, setOf(Tab.LIBRARY), false, Tab.SETTINGS))
        assertEquals(moved, reorderDock(moved, Tab.SEARCH, Tab.HOME))
    }

    @Test fun sortingUsesTrackMetadataAndKeepsOriginalQueue() {
        val a = Song("a", "Ánh", "Minh", "B", "", "", 900, 100, "02.flac", added = 2)
        val b = Song("b", "Đêm", "An", "A", "", "", 800, 200, "01.mp3", added = 1)
        val songs = listOf(a, b)
        assertEquals(songs, sortMusic(songs, MusicSort.TITLE, false))
        for (field in listOf(MusicSort.ARTIST, MusicSort.ALBUM, MusicSort.FILE, MusicSort.DURATION, MusicSort.ADDED)) {
            assertEquals(listOf(b, a), sortMusic(songs, field, false))
            assertEquals(songs, sortMusic(songs, field, true))
        }
        assertEquals(listOf(b, a), sortMusic(songs, MusicSort.SIZE, true))
        assertEquals(listOf(a, b), songs)
    }

    @Test fun modesCycleWithoutCombiningShuffleAndRepeat() {
        var mode = false to Player.REPEAT_MODE_OFF
        val expected = listOf(true to Player.REPEAT_MODE_OFF, false to Player.REPEAT_MODE_ONE,
            false to Player.REPEAT_MODE_ALL, false to Player.REPEAT_MODE_OFF)
        for (next in expected) {
            mode = nextMusicMode(mode.first, mode.second)
            assertEquals(next, mode)
        }
    }

    @Test fun embeddedLyricsPreferTimedMetadata() {
        val values = mapOf("USLT" to arrayOf("Plain"), "TXXX:SYNCED_LYRICS" to arrayOf("[00:02]Timed"))
        assertEquals("[00:02]Timed", chooseLyrics(values))
        assertNull(chooseLyrics(mapOf("TITLE" to arrayOf("Track"))))
    }

    @Test fun ttmlReadsWordTimesAndSortsLines() {
        val result = parseMusicLyrics("""<tt xmlns="http://www.w3.org/ns/ttml"><body><div>
            <p begin="00:01:10.12">B</p>
            <p><span begin="1.25s">A </span><span begin="2s">&amp; C</span></p>
            </div></body></tt>""")
        assertEquals(listOf(1250L, 70120L), result.map { it.first })
        assertEquals(listOf(1250L to "A ", 2000L to "& C"), timedLyricWords(result.first().second))
    }

    @Test fun ttmlRejectsDocumentTypes() {
        assertTrue(parseMusicLyrics("""<!DOCTYPE tt><tt><p begin="1s">X</p></tt>""").isEmpty())
    }

    @Test fun vietnameseInitialsAndQuality() {
        assertEquals("D", musicInitial(" Đêm"))
        assertEquals("A", musicInitial("Ấm"))
        assertEquals("#", musicInitial("123"))
        assertEquals("SQ", musicQuality("music.FLAC", 0))
        assertEquals("HQ", musicQuality("music.mp3", 320000))
        assertNull(musicQuality("unknown.m4a", 0))
    }
}

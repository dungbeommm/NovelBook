package com.novel.book.app.presentation

import androidx.media3.common.Player
import com.novel.book.app.model.Tab
import com.novel.book.app.model.PlayerBackdropStyle
import com.novel.book.app.presentation.components.ReaderIcons
import org.junit.Assert.*
import org.junit.Test

class MusicTest {
    @Test fun libraryListingKeepsGroupsShuffleAndAlphabetInSync() {
        val a = Song("a", "Ánh", "Minh", "Live", "A", "", 300)
        val b = Song("b", "Đêm", "An", "Live", "B", "", 200)
        val c = Song("c", "Mưa", "An", "Studio", "A", "", 100)
        val songs = listOf(c, b, a)
        val albums = MusicFilter(1, null, "", MusicSort.COUNT, true)
        val grouped = buildMusicListing(songs, albums)
        assertEquals(listOf("Live", "Studio"), grouped.names)
        assertEquals(songs, grouped.rows)
        assertEquals(listOf(b, a), grouped.groups["Live"])
        assertTrue(grouped.visible.isEmpty())
        val tracks = buildMusicListing(songs, albums.copy(group = "Live", sort = MusicSort.TITLE))
        assertEquals(listOf(b, a), tracks.visible)
        assertEquals(mapOf("D" to 0, "A" to 1), tracks.index)
        val filtered = buildMusicListing(songs, MusicFilter(0, null, "MINH", MusicSort.ARTIST, false))
        assertEquals(listOf(a), filtered.visible)
        assertEquals(mapOf("M" to 0), filtered.index)
    }

    @Test fun replacingLibraryRebuildsPositionsForSameFilter() {
        val songs = List(5000) { Song("$it", "Track $it", "Artist", "Album", "", "", it.toLong()) }
        val filter = MusicFilter(0, null, "", MusicSort.DURATION, true)
        val before = buildMusicListing(songs, filter)
        val after = buildMusicListing(songs.dropLast(1), filter)
        assertEquals("4999", before.visible.first().id)
        assertEquals("4998", after.visible.first().id)
        assertTrue(after.index.isEmpty())
    }

    @Test fun musicVolumeAndBackdropAreIndependentOfReaderPreferences() {
        assertEquals(0f, musicVolume(-1f), 0f)
        assertEquals(1f, musicVolume(1.5f), 0f)
        assertEquals(.37f, musicVolume(.37f), .0001f)
        assertEquals(1f, musicVolume(Float.NaN), 0f)
        for (initial in PlayerBackdropStyle.entries) {
            val inherited = musicBackground(null, initial)
            assertEquals(initial, inherited)
            for (reader in PlayerBackdropStyle.entries) {
                assertEquals(initial, musicBackground(inherited.id, reader))
            }
        }
        assertTrue(ReaderIcons.VolumeHigh.root.size > 0)
        assertEquals("PlaybackSpeedFill", ReaderIcons.PlaybackSpeedFill.name)
    }

    @Test fun permissionPromptOnlyBlocksDeviceMusicWithoutAccess() {
        assertEquals(MusicAccess.REQUEST, musicAccess(false, false, false))
        assertEquals(MusicAccess.SETTINGS, musicAccess(false, true, false))
        assertEquals(MusicAccess.LIBRARY, musicAccess(true, true, false))
        assertEquals(MusicAccess.LIBRARY, musicAccess(true, false, false))
        assertEquals(MusicAccess.LIBRARY, musicAccess(false, true, true))
    }

    @Test fun recentCardNeverPausesAnActiveOrBufferingSong() {
        assertFalse(needsMusicResume(true, Player.STATE_READY))
        assertFalse(needsMusicResume(true, Player.STATE_BUFFERING))
        assertTrue(needsMusicResume(false, Player.STATE_READY))
        assertTrue(needsMusicResume(false, Player.STATE_BUFFERING))
        assertTrue(needsMusicResume(true, Player.STATE_ENDED))
        assertTrue(needsMusicResume(true, Player.STATE_IDLE))
    }

    @Test fun sustainedWordsGlowOnlyWithNativeTiming() {
        assertFalse(lyricWordEffects("ngân", 999).glow)
        assertTrue(lyricWordEffects("ngân", 1200).glow)
        assertFalse(lyricWordEffects("ngân", 1200, false).glow)
        assertFalse(lyricWordEffects("...", 1800).glow)
        val pulse = PreparedLyricGlyphPulse(2000, 4000, 0, 1)
        assertEquals(0f, pulse.valueAt(2000), .001f)
        assertEquals(.52f, pulse.glowAlpha(pulse.valueAt(3000)), .001f)
        assertEquals(1.09f, pulse.scale(pulse.valueAt(3000)), .001f)
        assertEquals(0f, pulse.valueAt(4000), .001f)
        assertEquals(1, lyricGraphemeRanges("a\u0301").size)
    }

    @Test fun coverGradientFollowsCaptionHeight() {
        val start = com.novel.book.app.presentation.screens.coverClearFraction(200, 50)
        assertEquals(.705f, start, .001f)
        assertTrue(com.novel.book.app.presentation.screens.coverClearFraction(200, 70) < start)
    }

    @Test fun lyricSourceAndEstimatedMotionRespectSettings() {
        val tags = mapOf("LYRICS" to arrayOf("[00:01]abc", "<tt>abc</tt>"))
        assertEquals("[00:01]abc", chooseLyrics(tags))
        assertEquals("<tt>abc</tt>", chooseLyrics(tags, ttmlFirst = true))
        assertEquals(2f, lyricSweep("abcd", 1000, 2000, estimate = true).cursor(1500), .001f)
        assertFalse(lyricSweep("abcd", -1, -1, estimate = true).timed)
    }

    @Test fun queueNextHandlesMovesOnEitherSide() {
        assertEquals(3, nextQueueIndex(1, 3, 5))
        assertEquals(2, nextQueueIndex(4, 1, 5))
        assertNull(nextQueueIndex(2, 1, 5))
        assertNull(nextQueueIndex(1, 1, 5))
        assertNull(nextQueueIndex(0, -1, 5))
    }

    @Test fun ttmlRecognizesAlternatingSingersAndMillisecondTimes() {
        val annotations = MusicLyricAnnotations()
        val lines = parseMusicLyrics("""<tt xmlns:ttm="http://www.w3.org/ns/ttml#metadata"><body>
            <p begin="500ms" ttm:agent="a">A</p><p begin="2s" ttm:agent="b">B<span ttm:role="x-roman">Bee</span></p>
            </body></tt>""", annotations)
        assertEquals(500L, lines.first().first)
        assertEquals(setOf(2000L to "B"), annotations.alternate)
        assertEquals("Bee", annotations.readings[lines.last()])
    }

    @Test fun musicUiClassesLoadWithoutInvalidBytecode() {
        for (name in listOf("MusicLibraryKt", "MusicPlayerKt", "MusicSheetsKt", "MusicTrackActionsKt", "MusicWordSweepKt")) {
            Class.forName("com.novel.book.app.presentation." + name, false, javaClass.classLoader)
        }
    }

    @Test fun meloxQualityRequiresBothResolutionThresholds() {
        assertEquals("RAW", musicQuality("a.wav", 0, 32, 192000))
        assertEquals("Hi-Res", musicQuality("a.flac", 0, 24, 44100))
        assertEquals("SQ", musicQuality("a.aiff", 0, 16, 96000))
        assertEquals("SQ", musicQuality("a.m4a", 0, mime = "audio/alac"))
        assertNull(musicQuality("a.mp3", 256000, 32, 192000))
    }

    @Test fun wordSweepFollowsTimestampsAndExplicitEnds() {
        val line = lyricSweep("<00:01.00>Xin <00:02.00>chào<00:02.50>", 0, 5000)
        assertEquals("Xin chào", line.text)
        assertEquals(0f, line.cursor(500), .001f)
        assertEquals(2f, line.cursor(1500), .001f)
        assertEquals(6f, line.cursor(2250), .001f)
        assertEquals(8f, line.cursor(2500), .001f)
        assertEquals(0f, line.cursor(1000), .001f)
        assertFalse(lyricSweep("plain", 0, 5000).timed)
    }

    @Test fun queueDragFindsTracksByIdWhenLibraryAndPlayerDiffer() {
        val player = listOf("missing", "a", "b", "c")
        assertEquals(1, queueMediaIndex(0, "a", player.size, player::get))
        assertEquals(3, queueMediaIndex(2, "c", player.size, player::get))
        assertEquals(-1, queueMediaIndex(4, "gone", player.size, player::get))
    }

    @Test fun sleepClockRoundsUpAndStopsAtDeadline() {
        assertEquals(2, remainingSleepSeconds(2001, 1000))
        assertEquals(1, remainingSleepSeconds(2001, 1001))
        assertEquals(0, remainingSleepSeconds(2001, 3000))
        assertEquals("01:02:03", sleepClock(3723))
    }

    @Test fun hidingTabsKeepsSettingsAtValidPage() {
        val tabs = readerTabs(true)
        val visible = orderedRoots(tabs, tabs.toSet(), true, Tab.SETTINGS)
        assertEquals(listOf(Tab.HOME, Tab.SETTINGS), visible)
        assertEquals(Tab.SETTINGS, visible[tabs.lastIndex.coerceIn(visible.indices)])
        assertEquals(tabs, orderedRoots(tabs, emptySet(), true, Tab.SETTINGS))
    }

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

    @Test fun ttmlRetainsEndOfSustainedWord() {
        val line = parseMusicLyrics("""<tt><body><p begin="1s"><span begin="1s" end="3s">Lâu</span></p></body></tt>""").single()
        assertEquals(1.5f, lyricSweep(line.second, line.first, 9000).cursor(2000), .001f)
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

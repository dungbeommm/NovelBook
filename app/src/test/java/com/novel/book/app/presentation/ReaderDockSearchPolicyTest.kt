package com.novel.book.app.presentation

import com.novel.book.app.model.Tab
import com.novel.book.app.video.VideoShelf
import org.junit.Assert.*
import org.junit.Test

class ReaderDockSearchPolicyTest {
    @Test fun musicAndVideoFollowTheSameDockOrderInBothLayouts() {
        val defaults = listOf(Tab.HOME, Tab.LIBRARY, Tab.MUSIC, Tab.VIDEO, Tab.SETTINGS)
        assertEquals(defaults, readerTabs(true))
        assertEquals(defaults - Tab.VIDEO, readerTabs(false))
        assertEquals(ReaderDockSearchTarget.MUSIC, readerDockSearchTarget(Tab.MUSIC, false))
        val order = listOf(Tab.MUSIC, Tab.VIDEO, Tab.HOME, Tab.SEARCH, Tab.MUSIC)
        assertEquals(listOf(Tab.MUSIC, Tab.HOME, Tab.SETTINGS),
            orderedRoots(order, setOf(Tab.LIBRARY, Tab.SETTINGS), false, Tab.HOME))
        assertTrue(Tab.MUSIC in orderedRoots(order, setOf(Tab.MUSIC), false, Tab.MUSIC))
        assertFalse(Tab.VIDEO in orderedRoots(order, emptySet(), false, Tab.VIDEO))
    }

    @Test fun timedLyricsSortMultipleTimestampsAndIgnoreMetadata() {
        val actual = parseLrc("[ar:Artist]\n[01:02.34][00:05.1]One\n[00:01.005]Two\n[00:04]")
        assertEquals(listOf(1005L to "Two", 5100L to "One", 62340L to "One"), actual)
    }

    @Test fun musicLyricsReadSubtitleCuesAndUntimedText() {
        val subtitles = "WEBVTT\n\n00:01.200 --> 00:03.000\nLời đầu\n\n00:05.100 --> 00:07.000\nLời sau"
        assertEquals(listOf(1200L to "Lời đầu", 5100L to "Lời sau"), parseMusicLyrics(subtitles))
        assertEquals(listOf(250L to "Lời LRC"), parseMusicLyrics("[offset:750]\n[00:01.000]Lời LRC"))
        assertEquals(listOf(-1L to "Lời thường"), parseMusicLyrics("Lời thường"))
        assertEquals(listOf(1250L to "Một ", 1750L to "hai"), timedLyricWords("<00:01.25>Một <00:01.75>hai"))
    }

    @Test fun rootSearchIsContextualAndSettingsHasNoTrailingAction() {
        assertEquals(ReaderDockSearchTarget.STORY, readerDockSearchTarget(Tab.HOME, false))
        assertEquals(ReaderDockSearchTarget.STORY, readerDockSearchTarget(Tab.LIBRARY, true))
        assertEquals(ReaderDockSearchTarget.STORY, readerDockSearchTarget(Tab.SEARCH, false))
        assertEquals(ReaderDockSearchTarget.FILM, readerDockSearchTarget(Tab.VIDEO, true))
        assertEquals(ReaderDockSearchTarget.NONE, readerDockSearchTarget(Tab.VIDEO, false))
        assertEquals(ReaderDockSearchTarget.NONE, readerDockSearchTarget(Tab.SETTINGS, true))
    }

    @Test fun filmOnlySearchesApplicableCurrentShelf() {
        assertTrue(filmShelfSearchAvailable(VideoShelf.HOME, true, false, false))
        assertFalse(filmShelfSearchAvailable(VideoShelf.HOME, false, true, true))
        assertTrue(filmShelfSearchAvailable(VideoShelf.SAVED, false, true, false))
        assertFalse(filmShelfSearchAvailable(VideoShelf.SAVED, true, false, true))
        assertTrue(filmShelfSearchAvailable(VideoShelf.HISTORY, false, false, true))
        assertFalse(filmShelfSearchAvailable(VideoShelf.HISTORY, true, true, false))
    }

    @Test fun filmAndStoryHaveDistinctOpenAndCloseLabels() {
        assertEquals("Tìm kiếm phim", ReaderDockSearchAction(ReaderDockSearchTarget.FILM, false, onClick = {}).description)
        assertEquals("Thoát tìm kiếm phim", ReaderDockSearchAction(ReaderDockSearchTarget.FILM, true, onClick = {}).description)
        assertEquals("Thoát tìm kiếm", ReaderDockSearchAction(ReaderDockSearchTarget.STORY, true, onClick = {}).description)
        assertFalse(ReaderDockSearchAction(ReaderDockSearchTarget.NONE, false, onClick = {}).visible)
    }

    @Test fun trailingSearchFollowsIndicatorWhileClicksWaitForActualSettle() {
        assertFalse(readerPagerSettled(2, 2, 1, false)) // optimistic dock selection
        assertFalse(readerPagerSettled(-1, 1, 1, true)) // user swipe in progress
        assertFalse(readerPagerSettled(-1, 1, 2, false)) // gesture settled before VM selection
        assertEquals(ReaderDockSearchTarget.NONE, readerDockSearchPresentation(
            Tab.HOME, Tab.SETTINGS, true, false).target)
        assertEquals(ReaderDockSearchTarget.FILM, readerDockSearchPresentation(
            Tab.LIBRARY, Tab.VIDEO, true, false).target)
        assertTrue(readerPagerSettled(-1, 2, 2, false))
        assertTrue(readerPagerSettled(-1, -1, 2, false)) // global search route over stable root
        assertEquals(ReaderDockSearchPresentation(ReaderDockSearchTarget.STORY, true),
            readerDockSearchPresentation(Tab.SEARCH, Tab.SETTINGS, true, false))
    }
}

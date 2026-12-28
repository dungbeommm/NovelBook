package com.novel.book.app.presentation

import com.novel.book.app.model.Tab
import com.novel.book.app.video.VideoShelf
import org.junit.Assert.*
import org.junit.Test

class ReaderDockSearchPolicyTest {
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

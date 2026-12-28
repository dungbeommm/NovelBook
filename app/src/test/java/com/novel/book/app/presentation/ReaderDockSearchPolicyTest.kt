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
}

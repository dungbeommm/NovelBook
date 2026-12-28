package com.novel.book.app.presentation

import com.novel.book.app.model.Tab
import com.novel.book.app.video.VideoShelf

/** Search is contextual to the selected root; the global story search is
 * still a route, while Film uses its original in-page search header. */
internal enum class ReaderDockSearchTarget { NONE, STORY, FILM }

internal fun readerDockSearchTarget(tab: Tab, filmSearchAvailable: Boolean): ReaderDockSearchTarget = when (tab) {
    Tab.HOME, Tab.LIBRARY, Tab.SEARCH -> ReaderDockSearchTarget.STORY
    Tab.VIDEO -> if (filmSearchAvailable) ReaderDockSearchTarget.FILM else ReaderDockSearchTarget.NONE
    Tab.SETTINGS -> ReaderDockSearchTarget.NONE
}

internal fun filmShelfSearchAvailable(shelf: VideoShelf, hasSources: Boolean, hasSaved: Boolean, hasHistory: Boolean): Boolean =
    when (shelf) {
        VideoShelf.HOME -> hasSources
        VideoShelf.SAVED -> hasSaved
        VideoShelf.HISTORY -> hasHistory
    }

internal data class ReaderDockSearchAction(
    val target: ReaderDockSearchTarget,
    val open: Boolean,
    val onClick: () -> Unit,
) {
    val visible: Boolean get() = target != ReaderDockSearchTarget.NONE
    val description: String get() = when {
        target == ReaderDockSearchTarget.FILM && open -> "Thoát tìm kiếm phim"
        target == ReaderDockSearchTarget.FILM -> "Tìm kiếm phim"
        open -> "Thoát tìm kiếm"
        else -> "Tìm kiếm"
    }
}

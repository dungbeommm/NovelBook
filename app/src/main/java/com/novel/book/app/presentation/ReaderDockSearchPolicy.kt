package com.novel.book.app.presentation

import com.novel.book.app.model.Tab
import com.novel.book.app.video.VideoShelf

/** Search is contextual to the selected root; the global story search is
 * still a route, while Film uses its original in-page search header. */
internal enum class ReaderDockSearchTarget { NONE, STORY, FILM, MUSIC }

internal fun readerDockSearchTarget(tab: Tab, filmSearchAvailable: Boolean): ReaderDockSearchTarget = when (tab) {
    Tab.HOME, Tab.LIBRARY, Tab.SEARCH -> ReaderDockSearchTarget.STORY
    Tab.VIDEO -> if (filmSearchAvailable) ReaderDockSearchTarget.FILM else ReaderDockSearchTarget.NONE
    Tab.MUSIC -> ReaderDockSearchTarget.MUSIC
    Tab.SETTINGS -> ReaderDockSearchTarget.NONE
}

internal fun filmShelfSearchAvailable(shelf: VideoShelf, hasSources: Boolean, hasSaved: Boolean, hasHistory: Boolean): Boolean =
    when (shelf) {
        VideoShelf.HOME -> hasSources
        VideoShelf.SAVED -> hasSaved
        VideoShelf.HISTORY -> hasHistory
    }

internal data class ReaderDockSearchPresentation(val target: ReaderDockSearchTarget, val open: Boolean)

/** The current root must be the actually settled page; global search overlays it. */
internal fun readerPagerSettled(
    navigationTarget: Int, activePage: Int, settledPage: Int, scrolling: Boolean,
): Boolean = !scrolling && navigationTarget < 0 && (activePage < 0 || activePage == settledPage)

/** Match Miuix's navIndex-based action visibility; click eligibility is separate. */
internal fun readerDockSearchPresentation(
    activeTab: Tab, indicatedTab: Tab, filmSearchAvailable: Boolean, filmSearchOpen: Boolean,
): ReaderDockSearchPresentation {
    val visualTab = if (activeTab == Tab.SEARCH) Tab.SEARCH else indicatedTab
    return ReaderDockSearchPresentation(
        readerDockSearchTarget(visualTab, filmSearchAvailable),
        visualTab == Tab.SEARCH || (visualTab == Tab.VIDEO && filmSearchOpen),
    )
}

internal data class ReaderDockSearchAction(
    val target: ReaderDockSearchTarget,
    val open: Boolean,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
) {
    val visible: Boolean get() = target != ReaderDockSearchTarget.NONE
    val description: String get() = when {
        target == ReaderDockSearchTarget.MUSIC -> if (open) "Thoát tìm nhạc" else "Tìm nhạc"
        target == ReaderDockSearchTarget.FILM && open -> "Thoát tìm kiếm phim"
        target == ReaderDockSearchTarget.FILM -> "Tìm kiếm phim"
        open -> "Thoát tìm kiếm"
        else -> "Tìm kiếm"
    }
}

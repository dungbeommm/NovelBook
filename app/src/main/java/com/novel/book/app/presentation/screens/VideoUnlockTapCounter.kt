package com.novel.book.app.presentation.screens

/** Counts deliberate taps on the visible, still-locked About logo. */
internal class VideoUnlockTapCounter {
    private var taps = 0
    val remaining get() = 10 - taps

    fun tap(eligible: Boolean): Boolean {
        if (!eligible) return false
        taps += 1
        if (taps < 10) return false
        // Permit a new attempt if saving the unlock failed.
        taps = 0
        return true
    }
}

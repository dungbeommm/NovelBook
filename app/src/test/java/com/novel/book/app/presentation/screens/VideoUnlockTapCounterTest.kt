package com.novel.book.app.presentation.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoUnlockTapCounterTest {
    @Test
    fun unlocksOnlyOnTheTenthEligibleTap() {
        val counter = VideoUnlockTapCounter()
        repeat(9) { assertFalse(counter.tap(eligible = true)) }
        assertTrue(counter.tap(eligible = true))
    }

    @Test
    fun ignoresTapsWhileHiddenOrAlreadyUnlocked() {
        val counter = VideoUnlockTapCounter()
        repeat(10) { assertFalse(counter.tap(eligible = false)) }
        repeat(9) { assertFalse(counter.tap(eligible = true)) }
        repeat(5) { assertFalse(counter.tap(eligible = false)) }
        assertTrue(counter.tap(eligible = true))
    }

    @Test
    fun allowsRetryAfterAFailedUnlockWithoutReusingTaps() {
        val counter = VideoUnlockTapCounter()
        repeat(2) {
            repeat(9) { assertFalse(counter.tap(eligible = true)) }
            assertTrue(counter.tap(eligible = true))
        }
    }
}

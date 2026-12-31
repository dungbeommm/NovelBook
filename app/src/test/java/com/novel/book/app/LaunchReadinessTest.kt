package com.novel.book.app

import com.novel.book.app.presentation.screens.HomeLaunchFrame
import org.junit.Assert.*
import org.junit.Test

class LaunchReadinessTest {
    @Test fun onlyVisibleCardsGateTheFirstFrame() {
        for (stories in 0..2) for (song in listOf(false, true)) {
            val frame = HomeLaunchFrame(stories, song)
            assertFalse(frame.complete)
            frame.placed = true
            val split = stories == 2 || stories == 1 && song
            assertEquals(!split, frame.leftReady)
            assertEquals(stories == 0 || stories == 1 && song, frame.storyReady)
            assertEquals(!song, frame.musicReady)
            if (split) {
                assertFalse(frame.complete)
                frame.leftReady = true
            }
            if (stories == 2 || stories == 1 && !song) {
                assertFalse(frame.complete)
                frame.storyReady = true
            }
            if (song) {
                assertFalse(frame.complete)
                frame.musicReady = true
            }
            assertTrue(frame.complete)
        }
    }

    @Test fun replacementDoesNotInheritCompletedFrames() {
        val original = HomeLaunchFrame(2, true).apply {
            placed = true
            leftReady = true
            storyReady = true
            musicReady = true
        }
        assertTrue(original.complete)
        original.musicReady = false
        assertFalse(original.complete)
        val next = HomeLaunchFrame(2, true).apply { placed = true }
        assertFalse(next.complete)
    }
}

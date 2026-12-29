package com.novel.book.app.presentation.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderBackMotionTest {
    @Test
    fun defaultFollowsGestureProgressExactly() {
        for (step in 0..100) {
            val progress = step / 100f
            assertEquals(progress, miuixBackTravel(progress, 100), 0f)
        }
    }

    @Test
    fun adjustableTravelRemainsMonotonicAndReachesBothEnds() {
        for (ratio in listOf(70, 100, 130)) {
            assertEquals(0f, miuixBackTravel(0f, ratio), 0f)
            assertEquals(1f, miuixBackTravel(1f, ratio), 0f)
            for (step in 1..100) {
                assertTrue(miuixBackTravel(step / 100f, ratio) > miuixBackTravel((step - 1) / 100f, ratio))
            }
        }
        assertEquals(0.4f, miuixBackTravel(0.5f, 80), 0.0001f)
        assertEquals(0.6f, miuixBackTravel(0.5f, 120), 0.0001f)
    }
}

package com.novel.book.app.presentation.melox

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackSkipMotionTest {
    private class Clock : MonotonicFrameClock {
        var time = 0L
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            time += 4_000_000L
            return onFrame(time)
        }
    }

    @Test fun repeatedSkipContinuesThenSettles() = runBlocking(Clock()) {
        val motion = TrackSkipIconMotion()
        repeat(3) {
            val job = launch { motion.play() }
            repeat(10) { yield() }
            job.cancelAndJoin()
            assertTrue(motion.triangle.value > 0f)
        }
        motion.play()
        assertEquals(0f, motion.triangle.value, .001f)
        assertEquals(0f, motion.bar.value, .001f)
        assertEquals(1f, motion.barHeight.value, .001f)
        assertEquals(1f, motion.scale.value, .001f)
    }
}

package com.novel.book.app.engine.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadSpeedTest {
    @Test
    fun usesElapsedTimeAndByteDeltas() {
        val speed = DownloadSpeed()
        assertNull(speed.sample(8_000, 1_000))
        assertNull(speed.sample(8_000, 1_400))
        assertEquals(2_000L, speed.sample(10_000, 2_000))
        assertEquals(0L, speed.sample(10_000, 4_000))
    }

    @Test
    fun startsFromFreshBaselineAfterPauseOrRestart() {
        val speed = DownloadSpeed()
        speed.sample(2_000, 1_000)
        speed.reset()
        assertNull(speed.sample(4_000, 20_000))
        assertEquals(1_000L, speed.sample(5_000, 21_000))
        assertNull(speed.sample(0, 21_500))
        assertEquals(3_000L, speed.sample(3_000, 22_500))
    }
}

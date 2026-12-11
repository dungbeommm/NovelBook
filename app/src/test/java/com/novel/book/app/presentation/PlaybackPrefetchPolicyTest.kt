package com.novel.book.app.presentation

import com.novel.book.app.engine.extensions.NovelBookTtsPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPrefetchPolicyTest {
    @Test
    fun capcutNowPrefetchesInParallelMatchingProviderLanes() {
        // Provider CapCut chạy 3 task song song (semaphore) -> cửa sổ khớp 3.
        assertEquals(3, PlaybackPrefetchPolicy.parallelPrefetchCount("capcut:BV421_vivn_streaming"))
        assertEquals(4, PlaybackPrefetchPolicy.parallelPrefetchCount("edge:vi-VN-HoaiMyNeural"))
    }

    @Test
    fun nextAudioWarmsOnlyWithAFullSafetyBuffer() {
        val voice = "capcut:BV421_vivn_streaming"
        assertFalse(PlaybackPrefetchPolicy.shouldWarmSerializedNext(voice, 3, 4, true, false))
        assertTrue(PlaybackPrefetchPolicy.shouldWarmSerializedNext(voice, 4, 4, true, false))
        assertFalse(PlaybackPrefetchPolicy.shouldWarmSerializedNext(voice, 4, 4, false, false))
        assertFalse(PlaybackPrefetchPolicy.shouldWarmSerializedNext(voice, 4, 4, true, true))
    }
    @Test
    fun extensionSettingsControlWindowAndNeighborAudio() {
        val voice = "exttts:demo:vi"
        val sequential = NovelBookTtsPolicy(preloadParallel = false, preloadSize = 16)
        assertEquals(10, PlaybackPrefetchPolicy.parallelPrefetchCount(voice, sequential))
        assertFalse(PlaybackPrefetchPolicy.isParallelPrefetch(sequential))
        assertTrue(PlaybackPrefetchPolicy.defersNeighborAudio(voice, sequential))

        val parallel = NovelBookTtsPolicy(preloadSize = 2)
        assertEquals(2, PlaybackPrefetchPolicy.parallelPrefetchCount(voice, parallel))
        assertTrue(PlaybackPrefetchPolicy.isParallelPrefetch(parallel))
        assertFalse(PlaybackPrefetchPolicy.defersNeighborAudio(voice, parallel))
    }
}

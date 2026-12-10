package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPrefetchPolicyTest {
    @Test
    fun allProvidersPrefetchInParallel() {
        assertEquals(4, PlaybackPrefetchPolicy.parallelPrefetchCount("exttts:demo:vi"))
        assertEquals(4, PlaybackPrefetchPolicy.parallelPrefetchCount("android:default"))
    }

    @Test
    fun serializedNextWarmIsDisabled() {
        val voice = "exttts:demo:vi"
        assertFalse(PlaybackPrefetchPolicy.shouldWarmSerializedNext(voice, 4, 4, true, false))
    }
}

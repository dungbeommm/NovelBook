package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPrefetchPolicyTest {
    @Test
    fun extensionAndAndroidVoicesPrefetchFourAheadByDefault() {
        assertTrue(PlaybackPrefetchPolicy.isExtensionVoice("exttts:demo_tts:vi_female"))
        assertTrue(PlaybackPrefetchPolicy.isAndroidVoice("android:default"))
        assertEquals(4, PlaybackPrefetchPolicy.parallelPrefetchCount("exttts:demo_tts:vi_female"))
        assertEquals(4, PlaybackPrefetchPolicy.parallelPrefetchCount("android:default"))
        assertEquals(3, PlaybackPrefetchPolicy.parallelPrefetchCount("novelbook:default"))
    }

    @Test
    fun serializedNextCheckHandlesAndroidAndNonSerializedVoices() {
        assertTrue(PlaybackPrefetchPolicy.isSerializedProvider("android:default"))
        assertTrue(PlaybackPrefetchPolicy.shouldWarmSerializedNext("android:default", 6, 6, true, false))
        assertFalse(PlaybackPrefetchPolicy.shouldWarmSerializedNext("android:default", 2, 6, true, false))
        assertFalse(PlaybackPrefetchPolicy.isSerializedProvider("novelbook:default"))
        assertFalse(PlaybackPrefetchPolicy.shouldWarmSerializedNext("novelbook:default", 4, 4, true, false))
    }
}

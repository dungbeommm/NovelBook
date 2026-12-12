package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPrefetchPolicyTest {
    @Test
    fun extensionVoicePrefetchesFourAheadByDefault() {
        assertTrue(PlaybackPrefetchPolicy.isExtensionVoice("exttts:demo_tts:vi_female"))
        assertEquals(4, PlaybackPrefetchPolicy.parallelPrefetchCount("exttts:demo_tts:vi_female"))
        assertEquals(3, PlaybackPrefetchPolicy.parallelPrefetchCount("android:default"))
    }

    @Test
    fun serializedNextCheckRejectsNonSerializedVoices() {
        assertFalse(PlaybackPrefetchPolicy.isSerializedProvider("android:default"))
        assertFalse(PlaybackPrefetchPolicy.shouldWarmSerializedNext("android:default", 4, 4, true, false))
    }
}

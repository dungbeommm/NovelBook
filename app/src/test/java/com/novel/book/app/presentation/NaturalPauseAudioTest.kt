package com.novel.book.app.presentation

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class NaturalPauseAudioTest {
    @Test
    fun insertsSilenceInsideOnePlaybackChunk() = runBlocking {
        val sampleRate = 8_000
        val tone = ByteArray(1_600) { 23 }
        val wav = encodeSpeechWav(tone, sampleRate, 1)
        val calls = mutableListOf<String>()
        val joined = synthesizeWithNaturalPauses("Chào, tôi về; hẹn mai.", true) {
            calls += it
            wav
        }
        val pcm = checkNotNull(PcmDecoder.decode(joined, tailSilenceMs = 360))
        assertEquals(listOf("Chào,", "tôi về;", "hẹn mai."), calls)
        assertEquals(1_040L, pcm.durationMs)
        assertArrayEquals(ByteArray(2_560), pcm.pcm.copyOfRange(1_600, 4_160))
        assertArrayEquals(ByteArray(3_520), pcm.pcm.copyOfRange(5_760, 9_280))
    }

    @Test
    fun keepsNumbersAndAbbreviationsTogether() {
        assertEquals(
            listOf("TS. An đến lúc 12:30,", "mang 1.200 đồng.", "Về thôi!"),
            SentenceSegments.splitAtPauses("TS. An đến lúc 12:30, mang 1.200 đồng. Về thôi!"),
        )
    }

    @Test
    fun disabledSendsOneRequest() = runBlocking {
        val calls = mutableListOf<String>()
        synthesizeWithNaturalPauses("Chào, tôi về.", false) {
            calls += it
            byteArrayOf()
        }
        assertEquals(listOf("Chào, tôi về."), calls)
    }
}

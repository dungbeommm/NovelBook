package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechAudioPolicyTest {
    @Test
    fun appliesUpstreamPausesAtChunkAndParagraphEnds() {
        assertEquals(250, SpeechAudioPolicy.tailSilenceMs("“Chào,”"))
        assertEquals(450, SpeechAudioPolicy.tailSilenceMs("Câu thứ nhất."))
        assertEquals(450, SpeechAudioPolicy.tailSilenceMs("“Ai đó?”"))
        assertEquals(450, SpeechAudioPolicy.tailSilenceMs("Một đoạn"))
        assertEquals(600, SpeechAudioPolicy.tailSilenceMs("Hết đoạn,", isParagraphEnd = true))
    }

    @Test
    fun findsParagraphEndsWithRepeatedSentencesAndCrLf() {
        val content = "Câu lặp. Câu lặp.  \r\nCâu lặp.\nCâu cuối."
        val chunks = splitIntoChunks(content)
        assertEquals(listOf("Câu lặp.", "Câu lặp.", "Câu lặp.", "Câu cuối."), chunks)
        assertEquals(setOf(1, 2), SpeechAudioPolicy.paragraphEndIndices(content, chunks))
    }
}

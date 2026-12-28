package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextChapterTest {
    @Test
    fun repeatedSentencesAndWindowsLineBreaksRetainSourceOffsets() {
        val text = "  Câu lặp.  Câu lặp.\r\n\r\nCâu lặp.\nCâu cuối."
        val (chapter, parts) = TextChapter.prepare(text, "default")
        assertEquals(4, parts.size)
        assertEquals(text.lastIndexOf("Câu lặp."), chapter.startOf(2))
        assertEquals(1, chapter.chunkAt(text.indexOf('\r')))
        assertEquals(3, chapter.chunkAt(text.lastIndex))
        assertEquals(0, chapter.chunkAt(-1))
    }

    @Test
    fun changingVoiceAndResumingAtVisibleWordDoesNotRestartTheBatch() {
        val text = "Ngày xưa. Có một người lữ khách.\nTrời tối dần."
        val target = text.indexOf("lữ khách")
        val (normal, _) = TextChapter.prepare(text, "default")
        val (batched, _) = TextChapter.prepare(text, "voice1")
        assertEquals(1, normal.chunkAt(target))
        assertEquals(0, batched.chunkAt(target))
        val (resumed, parts) = TextChapter.prepare(text, "voice1", target)
        assertEquals(target, resumed.startOf(resumed.chunkAt(target)))
        assertTrue(parts[resumed.chunkAt(target)].startsWith("lữ khách"))
    }

    @Test
    fun seekSnapsToWordAcrossSpacesAndUnicode() {
        val text = "Mưa 🌧️.\r\n  Trời quang."
        assertEquals(text.indexOf("Trời"), TextChapter.wordAt(text, text.indexOf('\r')))
        assertEquals(text.indexOf("🌧️"), TextChapter.wordAt(text, text.indexOf("🌧️") + 1))
        assertEquals(text.indexOf("quang"), TextChapter.wordAt(text, Int.MAX_VALUE))
        assertEquals(0, TextChapter.wordAt("", 0))
    }

    @Test
    fun returningFromAudioUsesEstimatedSentenceWithinTheCurrentBatch() {
        val text = "Một câu. Hai câu. Ba câu."
        val chapter = TextChapter(text, intArrayOf(0, text.indexOf("Ba")))
        assertEquals(0, chapter.spokenOffset(0, 0, 1000))
        assertEquals(text.indexOf("Hai"), chapter.spokenOffset(0, 800, 1000))
        assertEquals(text.indexOf("Ba"), chapter.spokenOffset(1, 300, 0))
    }

    @Test
    fun longChapterDoesNotLoseOrDuplicateTextWhenForcingABoundary() {
        val text = "Trời xanh. ".repeat(400).trim()
        val cut = text.indexOf("Trời", 1750)
        val (chapter, parts) = TextChapter.prepare(text, "voice1", cut)
        assertEquals(text, parts.joinToString(" "))
        assertEquals(cut, chapter.startOf(chapter.chunkAt(cut)))
        for (index in parts.indices) assertEquals(index, chapter.chunkAt(chapter.startOf(index)))
    }
}

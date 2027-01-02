package com.novel.book.app.presentation.melox

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsTranslationPreferenceTest {
    private fun line(vararg captions: LyricAuxiliaryText) = LyricLine(
        agent = "test", startTimeMs = 0, endTimeMs = 1000,
        text = "Original", words = emptyList(), translation = null,
        translations = captions.toList(),
    )

    @Test fun vietnamesePreferenceUsesTaggedTranslation() {
        val line = line(
            LyricAuxiliaryText("English example", "en"),
            LyricAuxiliaryText("Ví dụ tiếng Việt", "vi-VN"),
            LyricAuxiliaryText("中文示例", "zh"),
        )
        assertEquals("Ví dụ tiếng Việt", line.translationFor(LyricsTranslationLanguage.VIETNAMESE, "en"))
        assertEquals("Ví dụ tiếng Việt", line.translationFor(LyricsTranslationLanguage.AUTO, "vi-VN"))
        assertEquals("English example", line.translationFor(LyricsTranslationLanguage.ENGLISH, "vi"))
        assertEquals("English example\nVí dụ tiếng Việt\n中文示例", line.translationFor(LyricsTranslationLanguage.ALL, "vi"))
    }

    @Test fun vietnamesePreferenceRecognizesUntaggedLatinCaptions() {
        val line = line(LyricAuxiliaryText("English example"), LyricAuxiliaryText("Đây là một ví dụ"))
        assertEquals("Đây là một ví dụ", line.translationFor(LyricsTranslationLanguage.VIETNAMESE, "en"))
        assertEquals("English example", line.translationFor(LyricsTranslationLanguage.ENGLISH, "vi"))
    }

    @Test fun vietnamesePreferenceCanUseUntaggedCaptionAlongsideTaggedEnglish() {
        val line = line(LyricAuxiliaryText("English example", "en"), LyricAuxiliaryText("Xin chào"))
        assertEquals("Xin chào", line.translationFor(LyricsTranslationLanguage.VIETNAMESE, "en"))
    }

    @Test fun enumOrdinalRemainsCompatibleAndMissingVietnameseFallsBack() {
        assertEquals(LyricsTranslationLanguage.VIETNAMESE, LyricsTranslationLanguage.entries[2])
        val line = line(LyricAuxiliaryText("English example", "en"), LyricAuxiliaryText("中文示例", "zh"))
        assertEquals("English example", line.translationFor(LyricsTranslationLanguage.VIETNAMESE, "vi"))
    }
}

package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechAudioPolicyTest {
    @Test
    fun naturalPauseUsesPunctuationAndDialogue() {
        assertEquals(0, SpeechAudioPolicy.tailSilenceMs("   ", naturalPause = true))
        assertEquals(160, SpeechAudioPolicy.tailSilenceMs("Chào,", naturalPause = true))
        assertEquals(360, SpeechAudioPolicy.tailSilenceMs("Xin chào.", naturalPause = true))
        assertEquals(460, SpeechAudioPolicy.tailSilenceMs("“Ai đó?”", naturalPause = true))
        assertEquals(540, SpeechAudioPolicy.tailSilenceMs("Đợi đã...", naturalPause = true))
    }

    @Test
    fun disabledKeepsShortPauses() {
        assertEquals(10, SpeechAudioPolicy.tailSilenceMs("Chào,"))
        assertEquals(24, SpeechAudioPolicy.tailSilenceMs("“Ai đó?”"))
        assertEquals(0, SpeechAudioPolicy.tailSilenceMs("Một đoạn"))
    }
}

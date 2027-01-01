package com.novel.book.app.presentation

import com.novel.book.app.presentation.melox.*
import com.novel.book.app.presentation.screens.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class MusicSyncTest {
    @Test fun layoutsAndLaunchGates() {
        val expected = listOf(BannerLayout.EMPTY, BannerLayout.STORY, BannerLayout.STORY, BannerLayout.STORIES,
            BannerLayout.SONG, BannerLayout.PAIR, BannerLayout.PAIR, BannerLayout.FULL)
        for (bits in 0..7) {
            val count = Integer.bitCount(bits and 3)
            val music = bits >= 4
            assertEquals(expected[bits], bannerLayout(count, music))
            val frame = HomeLaunchFrame(count, music)
            assertFalse(frame.complete)
            frame.placed = true
            if (count == 2 || (count == 1 && music)) frame.leftReady = true
            if (count == 2 || (count == 1 && !music)) frame.storyReady = true
            assertEquals(!music, frame.complete)
            frame.musicReady = true
            assertTrue(frame.complete)
        }
    }

    @Test fun lyricPriorityAndNewFormats() {
        val order = LyricsOrder.restore(null, "SIDECAR", "TTML")
        assertEquals(LyricsPriority.TTML, order.items.first())
        assertEquals(LyricsPriority.EMBEDDED, order.items.last())
        assertEquals(0, order.move(3, 0).embeddedIndex)
        for ((format, raw) in mapOf(
            LyricsFormat.YRC to "[1000,1000](1000,500,0)Xin (1500,500,0)chào",
            LyricsFormat.KRC to "[1000,1000]<0,500,0>Xin <500,500,0>chào",
            LyricsFormat.QRC to "[1000,1000]Xin (1000,500)chào(1500,500)",
            LyricsFormat.LYS to "[0]Xin (1000,500)chào(1500,500)"
        )) {
            val document = (musicDocument(raw, 4000) as LyricsUiState.Available).document
            assertEquals(format, document.format)
            assertEquals(2, document.lines.first().words.size)
        }
        assertEquals(LyricsUiState.Unavailable, musicDocument("", 4000))
    }

    @Test fun spectrumConsumesPcmWithoutAdvancingIt() {
        val pcm = ByteBuffer.allocate(8192).order(ByteOrder.nativeOrder())
        repeat(4096) { pcm.putShort((12000 * kotlin.math.sin(it * .1)).toInt().toShort()) }
        pcm.flip()
        val analyzer = Spectrum()
        val clock = SpectrumClock { true }
        clock.advance(4096, 44100)
        clock.positionUs = clock.endUs
        analyzer.capture(clock, pcm, 1, false, 44100)
        assertEquals(0, pcm.position())
        assertTrue(analyzer.analyze())
        val bands = FloatArray(Spectrum.Bands)
        assertNotNull(analyzer.read(bands))
        assertTrue(bands.any { it > 0 })
    }
}

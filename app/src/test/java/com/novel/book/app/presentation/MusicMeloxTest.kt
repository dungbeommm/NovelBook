package com.novel.book.app.presentation

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.melox.*
import org.junit.Assert.*
import org.junit.Test

class MusicMeloxTest {
    @Test fun flipDirectionAndFaceBoundary() {
        assertEquals(-1, musicQueueDirection(4, 1))
        assertEquals(1, musicQueueDirection(1, 4))
        assertEquals(1, musicQueueDirection(-1, 0))
        val previous = artworkFlipFrame(.25f, -1)
        val next = artworkFlipFrame(.25f, 1)
        assertEquals(-next.rotationY, previous.rotationY, .001f)
        assertFalse(next.showBack)
        assertTrue(artworkFlipFrame(.5f, 1).showBack)
    }

    private fun parse(text: String) = (musicDocument(text, 16000) as LyricsUiState.Available).document

    @Test fun duetSpacingAndClocks() {
        val doc = parse("""
            [00:01.00]v1: <00:01.00>Mây    <00:01.55>cam<00:02.00>
            [00:01.00]v2: Bút xanh
            [00:03.00]v1: Mực tím
        """.trimIndent())
        assertTrue(doc.isDuet)
        assertEquals(listOf("Mây cam", "Bút xanh", "Mực tím"), doc.lines.map { it.displayText })
        assertEquals(listOf(1000L, 1550L), doc.lines.first().words.map { it.startTimeMs })
        assertNotEquals(doc.lineAlignment(0), doc.lineAlignment(1))
    }

    @Test fun captionsAndSplitStamps() {
        val doc = parse("[00:01.00]Một [00:01.50]chai[00:02.00]\n[00:01.00]One bottle\n[00:04.00]Dòng hai\nSecond line")
        assertEquals(2, doc.lines.size)
        assertEquals("One bottle", doc.lines.first().translation)
        assertEquals("Second line", doc.lines.last().translation)
        assertEquals(1500L, doc.lines.first().words.last().startTimeMs)
        assertEquals("Một chai", doc.lines.first().displayText)
    }

    @Test fun ttmlAuxiliaryTracks() {
        val doc = parse("""<tt xmlns:ttm="http://www.w3.org/ns/ttml#metadata"><body><div>
            <p begin="1s" end="4s" ttm:agent="v1"><span begin="1s" end="2s">Kệ</span> <span begin="2s" end="4s">sách</span>
            <span ttm:role="x-translation">Shelf</span><span ttm:role="x-roman">Ke sach</span>
            <span ttm:role="x-bg" begin="2s" end="3s">Nền</span></p>
        </div></body></tt>""")
        val line = doc.lines.first { !it.isBackground }
        assertEquals("Shelf", line.translation)
        assertEquals("Ke sach", line.romanization)
        assertTrue(doc.lines.any { it.isBackground })
        assertEquals("Kệ sách", line.displayText)
        assertNull(compactLyricsDocument(LyricsUiState.Available(doc, "old"), "new"))
        assertEquals("A B", compactLyricSingleLine(line.copy(text = "A\nB")).displayText)
    }

    @Test fun layoutAndHeader() {
        assertEquals(PlayerLayout.PORTRAIT, playerLayout(380.dp, 840.dp))
        assertEquals(PlayerLayout.COMPACT_LANDSCAPE, playerLayout(840.dp, 380.dp))
        assertEquals(PlayerLayout.WIDE_TWO_PANE, playerLayout(1100.dp, 760.dp))
        assertEquals(360.dp, compactLandscapeArtworkPaneWidth(800.dp))
        assertEquals(100f, playerLyricsHeaderTextOffset(300f, 100f, 68, 0f, 1f), .001f)
        assertEquals(0f, playerLyricsHeaderTextOffset(232f, 100f, 68, 1f, 1f), .001f)
        assertEquals(Rect(0f, 25f, 100f, 75f), fittedArtworkRect(Rect(0f,0f,100f,100f), 160,80))
    }

    @Test fun wholeLibraryChanges() {
        val song = Song("a", "A", "", "", "", "", 20)
        val old = mapOf("a" to song)
        assertEquals("Không có gì thay đổi", musicScanMessage(old, old))
        assertEquals("Quét được 1 bài hát mới", musicScanMessage(emptyMap(), old))
        assertEquals("Đã xóa 1 bài hát", musicScanMessage(old, emptyMap()))
        assertEquals("Đã cập nhật 1 bài hát", musicScanMessage(old, mapOf("a" to song.copy(title = "B"))))
    }
}

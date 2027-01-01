package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicAlbumAlphabetSideBarTest {
    @Test fun keepsAllSectionsAndVietnameseInitials() {
        assertEquals(listOf("0") + ('A'..'Z').map(Char::toString) + "#", AlbumAlphabetSections)
        assertEquals("0", albumAlphabetInitial("2027 Demo"))
        assertEquals("D", albumAlphabetInitial("Đêm"))
        assertEquals("A", albumAlphabetInitial("Ánh"))
        assertEquals("#", albumAlphabetInitial("☆ Demo"))
    }

    @Test fun missingLetterMovesToNextSectionInEitherDirection() {
        val ascending = mapOf("A" to 0, "D" to 1, "Z" to 2)
        assertEquals(1, findAlbumAlphabetTargetIndex("B", ascending))
        val descending = mapOf("Z" to 0, "D" to 1, "A" to 2)
        assertEquals(1, findAlbumAlphabetTargetIndex("X", descending, AlbumAlphabetSections.asReversed()))
    }

    @Test fun compactHeightStillMapsAllSections() {
        val ranges = albumAlphabetSectionRanges(AlbumAlphabetSections.size, 8)
        assertEquals(AlbumAlphabetSections.indices.toList(), ranges.flatMap { it.toList() })
        assertEquals(0, albumAlphabetItemIndexAt(0f, 300, ranges))
        assertEquals(AlbumAlphabetSections.lastIndex, albumAlphabetItemIndexAt(300f, 300, ranges))
    }
}

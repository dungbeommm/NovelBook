package com.novel.book.app.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicAlphabetSideBarTest {
    @Test fun keepsAllSectionsAndVietnameseInitials() {
        assertEquals(listOf("0") + ('A'..'Z').map(Char::toString) + "#", MusicAlphabetSections)
        assertEquals("0", musicInitial("2027 Demo"))
        assertEquals("D", musicInitial("Đêm"))
        assertEquals("A", musicInitial("Ánh"))
        assertEquals("#", musicInitial("☆ Demo"))
    }

    @Test fun missingLetterMovesToNextSectionInEitherDirection() {
        val ascending = mapOf("A" to 0, "D" to 1, "Z" to 2)
        assertEquals(1, findMusicAlphabetTargetIndex("B", ascending))
        val descending = mapOf("Z" to 0, "D" to 1, "A" to 2)
        assertEquals(1, findMusicAlphabetTargetIndex("X", descending, MusicAlphabetSections.asReversed()))
    }

    @Test fun listHeaderOffsetAndDescendingMatchGrid() {
        val map = mapOf("0" to 0, "A" to 1, "D" to 3)
        assertEquals(map, offsetMusicAlphabetIndices(map, 0))
        val withHeader = offsetMusicAlphabetIndices(map, 1)
        assertEquals(1, findMusicAlphabetTargetIndex("0", withHeader))
        assertEquals(4, findMusicAlphabetTargetIndex("B", withHeader))
        assertEquals(MusicAlphabetSections.asReversed(), musicAlphabetSections(true))
    }

    @Test fun expandedHeaderUsesCollapseLimitNotCurrentScrollOffset() {
        // Status + 52dp collapsed title + full expanded title + 4dp
        // bottom padding + measured tabs, expressed in pixels.
        assertEquals(198, expandedMusicIndexHeaderHeight(24, 52, 4, 48, -70f))
        assertEquals(128, expandedMusicIndexHeaderHeight(24, 52, 4, 48, 0f))
        assertNull(expandedMusicIndexHeaderHeight(24, 52, 4, 48, -Float.MAX_VALUE))
        assertNull(expandedMusicIndexHeaderHeight(24, 52, 4, 48, Float.NaN))
    }

    @Test fun compactHeightStillMapsAllSections() {
        val ranges = musicAlphabetSectionRanges(MusicAlphabetSections.size, 8)
        assertEquals(MusicAlphabetSections.indices.toList(), ranges.flatMap { it.toList() })
        assertEquals(0, musicAlphabetItemIndexAt(0f, 300, ranges))
        assertEquals(MusicAlphabetSections.lastIndex, musicAlphabetItemIndexAt(300f, 300, ranges))
    }
}
